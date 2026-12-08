package com.example.ui.screens

import com.example.data.model.UserRole
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import com.example.ui.components.QrScannerDialog
import androidx.compose.material3.Button
import com.example.data.model.Announcement
import com.example.data.model.AnnouncementPoll
import com.example.data.model.AnnouncementTargetType
import com.example.data.model.BirizNotification
import com.example.data.model.ChatMessage
import com.example.ui.components.NotificationCenterDialog
import com.example.ui.components.SmartBoardCastSection
import com.example.ui.components.SmartBoardDailyNoteCard
import com.example.ui.components.UserAvatarCircle
import com.example.ui.components.UserProfileMenuDialog
import com.example.ui.viewmodel.AuthenticatedUser
import com.example.util.CommunicationBadgeHelper
import com.example.util.CommunicationPersistenceHelper
import com.example.util.TeacherMessageInboxHelper
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.ArchivedSeatingPlan
import com.example.data.model.ClassRoom
import com.example.data.model.GroupColorTheme
import com.example.data.model.GroupDistributionConfig
import com.example.data.model.GroupMakerState
import com.example.data.model.NotificationType
import com.example.data.model.ScheduleConfig
import com.example.data.model.ScheduleLesson
import com.example.data.model.SeatingConfig
import com.example.data.model.SeatingPlacementMode
import com.example.data.model.SeatingPlanState
import com.example.data.model.Student
import com.example.ui.components.DockNavItem
import com.example.ui.components.FloatingDockBar
import com.example.ui.components.ThemeToggleIconButton
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizBorder
import com.example.ui.theme.BirizDarkBackground
import com.example.ui.theme.BirizDarkBgBottom
import com.example.ui.theme.BirizDarkBgTop
import com.example.ui.theme.BirizDarkCardBorder
import com.example.ui.theme.BirizDarkCardGlass
import com.example.ui.theme.BirizDarkSurfaceGlass
import com.example.ui.theme.BirizDarkTextMuted
import com.example.ui.theme.BirizDarkTextPrimary
import com.example.ui.theme.BirizDarkTextSecondary
import com.example.ui.theme.BirizError
import com.example.ui.theme.BirizNavyDark
import com.example.ui.theme.BirizNavyLight
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizTextPrimary
import com.example.ui.theme.BirizTextSecondary
import com.example.ui.theme.BirizTurquoise
import com.example.ui.viewmodel.DashboardSubPage
import com.example.util.NotificationCategory
import com.example.util.NotificationPreferencesHelper
import com.example.util.SmartBoardHelper

@Composable
fun TeacherDashboardScreen(
    classRoom: ClassRoom,
    students: List<Student>,
    currentSubPage: DashboardSubPage,
    isAddStudentDialogOpen: Boolean,
    isDeleting: Boolean,
    isDarkTheme: Boolean = false,
    scheduleConfig: ScheduleConfig = ScheduleConfig(),
    scheduleLessons: List<ScheduleLesson> = emptyList(),
    isScheduleSettingsActive: Boolean = false,
    activeScheduleDay: String = com.example.util.ScheduleHelper.getDefaultScheduleDayKey(),
    seatingPlanState: SeatingPlanState = SeatingPlanState(),
    isSeatingConfigOpen: Boolean = false,
    groupMakerState: GroupMakerState = GroupMakerState(),
    onToggleTheme: () -> Unit = {},
    onSelectSubPage: (DashboardSubPage) -> Unit,
    onOpenAddStudentDialog: () -> Unit,
    onDismissAddStudentDialog: () -> Unit,
    onAddStudent: (Int, String, String) -> Unit,
    onEditStudent: (String, Int, String, String) -> Unit = { _, _, _, _ -> },
    onImportStudents: (List<Triple<Int, String, String>>) -> Unit = {},
    onUpdateStudentParent: (String, String?, String?, String?, String?) -> Unit = { _, _, _, _, _ -> },
    onSaveScheduleConfig: (ScheduleConfig) -> Unit = {},
    onSaveScheduleLesson: (ScheduleLesson) -> Unit = {},
    onToggleScheduleSettings: (Boolean) -> Unit = {},
    onSelectScheduleDay: (String) -> Unit = {},
    onOpenSeatingConfig: () -> Unit = {},
    onCloseSeatingConfig: () -> Unit = {},
    onSaveSeatingConfig: (SeatingConfig) -> Unit = {},
    onAutoAssignSeating: (SeatingPlacementMode) -> Unit = {},
    onApplyPlannedSeating: (SeatingPlanState) -> Unit = {},
    onApplyArchivedPlan: (ArchivedSeatingPlan) -> Unit = {},
    onAssignStudentToSeat: (String, String?) -> Unit = { _, _ -> },
    onSwapSeats: (String, String) -> Unit = { _, _ -> },
    onTogglePinStudent: (String) -> Unit = {},
    onTogglePriorityStudent: (String) -> Unit = {},
    onClearSeatingPlan: (Boolean) -> Unit = {},
    onOpenGroupWizard: () -> Unit = {},
    onCloseGroupWizard: () -> Unit = {},
    onSaveGroupConfig: (GroupDistributionConfig) -> Unit = {},
    onDistributeGroups: (GroupDistributionConfig?) -> Unit = {},
    onReshuffleGroups: () -> Unit = {},
    onDistributeUnassignedGroups: () -> Unit = {},
    onPickRandomLeadersForAllGroups: () -> Unit = {},
    onPickRandomLeaderForGroup: (String) -> Unit = {},
    onToggleGroupLeader: (String, String) -> Unit = { _, _ -> },
    onRenameGroup: (String, String) -> Unit = { _, _ -> },
    onChangeGroupColor: (String, GroupColorTheme) -> Unit = { _, _ -> },
    onAddNewGroup: () -> Unit = {},
    onDeleteGroup: (String) -> Unit = {},
    onOpenGroupSwapModal: (String) -> Unit = {},
    onCloseGroupSwapModal: () -> Unit = {},
    onSwapGroupStudents: (String, String) -> Unit = { _, _ -> },
    onMoveGroupStudent: (String, String) -> Unit = { _, _ -> },
    onRemoveGroupStudent: (String) -> Unit = {},
    onResetGroups: () -> Unit = {},
    onToggleGroupPresenterMode: () -> Unit = {},
    announcements: List<Announcement> = emptyList(),
    chatMessages: List<ChatMessage> = emptyList(),
    notifications: List<BirizNotification> = emptyList(),
    activeChatStudentId: String? = null,
    isNotificationCenterOpen: Boolean = false,
    onSaveAnnouncement: (Announcement) -> Unit = {},
    onEditAnnouncement: (String, String, String, AnnouncementPoll?, AnnouncementTargetType, List<String>, List<String>) -> Unit = { _, _, _, _, _, _, _ -> },
    onDeleteAnnouncement: (String) -> Unit = {},
    onVotePollOption: (String, String, String) -> Unit = { _, _, _ -> },
    onSendChatMessage: (String, String, Boolean, String, String, ChatMessage?, Long?) -> Unit = { _, _, _, _, _, _, _ -> },
    onSendBulkChatMessage: (List<com.example.util.BulkMessageRecipient>, String, Long?) -> Unit = { _, _, _ -> },
    onToggleChatReaction: (String, String) -> Unit = { _, _ -> },
    onDeliverScheduledMessageNow: (String) -> Unit = {},
    onUpdateScheduledMessage: (String, String, Long) -> Unit = { _, _, _ -> },
    onCancelScheduledMessage: (String) -> Unit = {},
    onSimulateParentReply: (String, String) -> Unit = { _, _ -> },
    onMarkChatAsRead: (String, String) -> Unit = { _, _ -> },
    onDeleteChatMessagesForMe: (Set<String>) -> Unit = {},
    onDeleteChatMessagesForEveryone: (Set<String>) -> Unit = {},
    onClearChatHistoryForMe: (String, String) -> Unit = { _, _ -> },
    onOpenNotificationCenter: () -> Unit = {},
    onCloseNotificationCenter: () -> Unit = {},
    onMarkNotificationAsRead: (String) -> Unit = {},
    onMarkAllNotificationsAsRead: () -> Unit = {},
    onSetActiveChatStudent: (String?) -> Unit = {},
    onOpenUpdateDialog: () -> Unit = {},
    connectedBoardSessionCode: String? = null,
    isLiveBoardMirrorActive: Boolean = true,
    isSmartBoardDialogOpen: Boolean = false,
    isConnectingBoard: Boolean = false,
    smartBoardMessage: String? = null,
    activeBoardCastTitle: String? = null,
    activeBoardCastType: String? = null,
    isBroadcastingToBoard: Boolean = false,
    boardCastProgress: Float = 0f,
    isScreenMirrorPaused: Boolean = false,
    screenMirrorPauseReason: String? = null,
    screenMirrorPackageName: String? = null,
    smartBoardDailyNote: String = "",
    smartBoardDailyNoteLabel: String = SmartBoardHelper.DEFAULT_DAILY_NOTE_LABEL,
    onOpenSmartBoardDialog: () -> Unit = {},
    onDismissSmartBoardDialog: () -> Unit = {},
    onConnectSmartBoard: (String) -> Unit = {},
    onToggleLiveBoardMirror: (Boolean) -> Unit = {},
    onDisconnectSmartBoard: () -> Unit = {},
    onSaveSmartBoardDailyNote: (String, String) -> Unit = { _, _ -> },
    onClearSmartBoardDailyNote: () -> Unit = {},
    onCastFileToBoard: (Uri) -> Unit = {},
    onCastUrlOrProgramToBoard: (String, String, Boolean) -> Unit = { _, _, _ -> },
    onStartAppMirror: (String, String, Int, Intent) -> Unit = { _, _, _, _ -> },
    onStopBoardCast: () -> Unit = {},
    onDeleteStudent: (Student) -> Unit,
    onDeleteTeacherRoleAndClass: () -> Unit,
    onDeleteEntireAccount: () -> Unit,
    onLogout: () -> Unit,
    currentUser: AuthenticatedUser = AuthenticatedUser(),
    notificationPreferences: Map<String, Boolean> = NotificationPreferencesHelper.defaultPreferences(),
    onToggleNotificationCategory: (NotificationCategory, Boolean) -> Unit = { _, _ -> },
    onSetAllNotificationCategories: (Boolean) -> Unit = {},
    quietHoursConfig: com.example.util.QuietHoursConfig = com.example.util.QuietHoursConfig(),
    deferredQuietCount: Int = 0,
    onToggleQuietHours: (Boolean) -> Unit = {},
    onUpdateQuietHoursWindow: (Int, Int, Int, Int) -> Unit = { _, _, _, _ -> },
    teacherParentDeferralConfig: com.example.util.ParentNotificationDeferralConfig = classRoom.parentNotificationDeferral,
    onToggleTeacherParentDeferral: (Boolean) -> Unit = {},
    onUpdateTeacherParentDeferralWindow: (Int, Int, Int, Int) -> Unit = { _, _, _, _ -> },
    onSyncWebMigrationData: (String?) -> Unit = {},
    pendingLibraryRequestsCount: Int = 0
) {
    val context = LocalContext.current
    var studentToDelete by remember { mutableStateOf<Student?>(null) }
    var showDeleteRoleDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var showProfileMenuDialog by remember { mutableStateOf(false) }
    var showCommunicationInfoBubble by remember { mutableStateOf(false) }
    var communicationFontOffset by remember {
        mutableIntStateOf(CommunicationPersistenceHelper.loadFontOffset(context))
    }
    val teacherCommBadges = remember(chatMessages, notifications) {
        CommunicationBadgeHelper.computeTeacherBadgeCounts(
            chatMessages = chatMessages,
            notifications = notifications
        )
    }
    val unreadParentMessagesCount = teacherCommBadges.unreadMessages
    val unreadTeacherAnnouncementsCount = teacherCommBadges.unreadAnnouncements
    val totalTeacherCommUnreadCount = teacherCommBadges.total

    val hasStudents = students.isNotEmpty()

    val copyCodeToClipboard: (String) -> Unit = { code ->
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("BİRİZ Kodu", code))
        Toast.makeText(context, "Kod kopyalandı: $code", Toast.LENGTH_SHORT).show()
    }

    // 5 Ana Dock Öğesi
    val dockItems = remember(totalTeacherCommUnreadCount) {
        listOf(
            DockNavItem("SINIF", "Sınıf", Icons.Default.School, "dock_item_sinif"),
            DockNavItem("DERS", "Ders", Icons.Default.AutoAwesome, "dock_item_ders"),
            DockNavItem("KITAPLIK", "Kitaplık", Icons.Default.MenuBook, "dock_item_kitaplik"),
            DockNavItem("TURNUVA", "Turnuva", Icons.Default.EmojiEvents, "dock_item_turnuva"),
            DockNavItem(
                id = "ILETISIM",
                title = "İletişim",
                icon = Icons.Default.ChatBubble,
                testTag = "dock_item_iletisim",
                badgeCount = totalTeacherCommUnreadCount
            )
        )
    }

    val selectedDockId = when (currentSubPage) {
        DashboardSubPage.ANA_SAYFA,
        DashboardSubPage.SINIF_LISTESI,
        DashboardSubPage.DERS_PROGRAMI,
        DashboardSubPage.OTURMA_PLANI -> "SINIF"

        DashboardSubPage.GRUP_OLUSTURMA,
        DashboardSubPage.SANSLI_OGRENCI,
        DashboardSubPage.YILDIZLAR_SINIFI,
        DashboardSubPage.GUNUN_SORULARI,
        DashboardSubPage.ZAMANLAYICI -> "DERS"

        DashboardSubPage.ILETISIM_DUYURULAR,
        DashboardSubPage.ILETISIM_MESAJLAR -> "ILETISIM"

        DashboardSubPage.KITAPLIK_LISTE,
        DashboardSubPage.KITAPLIK_GUNCEL_DURUM,
        DashboardSubPage.KITAPLIK_KAYITLAR,
        DashboardSubPage.KITAPLIK_DEGERLENDIRME,
        DashboardSubPage.KITAPLIK_ISTEKLER -> "KITAPLIK"

        DashboardSubPage.TURNUVA_DEVAM_EDENLER,
        DashboardSubPage.TURNUVA_TAMAMLANANLAR -> "TURNUVA"

        DashboardSubPage.PROFIL_AYARLARI -> "PROFIL"

        else -> "SINIF"
    }

    val backgroundBrush = if (isDarkTheme) {
        Brush.verticalGradient(listOf(BirizDarkBgTop, BirizDarkBgBottom))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFF8FAFC), Color(0xFFF1F5F9)))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundBrush)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {

            // --- 1. ÜST HEADER: BENTO GLASSMORPHISM ---
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = if (isDarkTheme) BirizDarkSurfaceGlass else BirizNavyPrimary,
                shadowElevation = if (isDarkTheme) 0.dp else 6.dp,
                border = BorderStroke(
                    1.dp,
                    if (isDarkTheme) BirizDarkCardBorder else Color.Transparent
                )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (isDarkTheme) {
                                Brush.verticalGradient(
                                    listOf(BirizDarkSurfaceGlass, Color(0xCC0E1A38))
                                )
                            } else {
                                Brush.verticalGradient(
                                    listOf(BirizNavyPrimary, BirizNavyLight)
                                )
                            }
                        )
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Sol: BİRİZ Amblem + Kullanıcı İsmi (Tek Satır - Tıklanınca Öğretmen Ana Sayfasına Yönlendirir)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable {
                                    onToggleScheduleSettings(false)
                                    onCloseSeatingConfig()
                                    onCloseGroupWizard()
                                    onCloseGroupSwapModal()
                                    onSelectSubPage(DashboardSubPage.ANA_SAYFA)
                                }
                                .testTag("teacher_header_home_logo")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                                    .padding(3.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_biriz_emblem),
                                    contentDescription = "BİRİZ Ana Sayfa",
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${classRoom.teacherName} 👋",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.5.sp,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Sağ İkon Butonları: Akıllı Tahta (sol) + Bildirim (orta) + Kullanıcı Avatarı (sağ başta)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // 🖥️ Akıllı Tahta Kumandası Butonu (Daire zemin içinde tek simge)
                            Surface(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .clickable { onOpenSmartBoardDialog() }
                                    .testTag("dashboard_smart_board_button"),
                                shape = CircleShape,
                                color = if (!connectedBoardSessionCode.isNullOrBlank()) {
                                    if (isLiveBoardMirrorActive) Color(0xFF059669) else Color(0xFFD97706)
                                } else {
                                    if (isDarkTheme) Color(0x35334E68) else Color(0x20FFFFFF)
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (!connectedBoardSessionCode.isNullOrBlank()) {
                                        Color.White.copy(alpha = 0.6f)
                                    } else {
                                        if (isDarkTheme) Color(0x4064748B) else Color(0x30FFFFFF)
                                    }
                                )
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(text = "🖥️", fontSize = 16.sp)
                                }
                            }

                            // 🔔 Bildirim Rozeti (Profil Avatarının solunda)
                            val unreadNotificationsCount = notifications.count { !it.isRead }
                            Surface(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .clickable { onOpenNotificationCenter() }
                                    .testTag("dashboard_notification_bell"),
                                shape = CircleShape,
                                color = if (isDarkTheme) Color(0x35334E68) else Color(0x20FFFFFF),
                                border = BorderStroke(1.dp, if (isDarkTheme) Color(0x4064748B) else Color(0x30FFFFFF))
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Notifications,
                                        contentDescription = "Bildirimler",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    if (unreadNotificationsCount > 0) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(top = 3.dp, end = 3.dp)
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(BirizAmber)
                                        )
                                    }
                                }
                            }

                            // 👤 Sağ Başta Kullanıcı Avatarı (Google profil fotosu / baş harfler)
                            UserAvatarCircle(
                                user = currentUser,
                                isDarkTheme = isDarkTheme,
                                onClick = { showProfileMenuDialog = true },
                                size = 34.dp
                            )
                        }
                    }
                }
            }

            // --- 1.1 SABİT AKILLI TAHTA CANLI YANSITMA / PAYLAŞIM / GİZLİLİK MODU BARI ---
            if (!connectedBoardSessionCode.isNullOrBlank()) {
                val hasActiveCast = !activeBoardCastTitle.isNullOrBlank()
                val isMirrorCast = hasActiveCast && activeBoardCastType == "SCREEN_MIRROR"
                val barColor = when {
                    !isLiveBoardMirrorActive -> Color(0xFF78350F)
                    isMirrorCast && isScreenMirrorPaused -> Color(0xFF92400E)
                    hasActiveCast -> Color(0xFF0C4A6E)
                    else -> Color(0xFF064E3B)
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = barColor,
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onOpenSmartBoardDialog() }
                        ) {
                            Text(
                                text = when {
                                    !isLiveBoardMirrorActive -> "🔒"
                                    isMirrorCast && isScreenMirrorPaused -> "⏸️"
                                    hasActiveCast -> "📡"
                                    else -> "🟢"
                                },
                                fontSize = 13.sp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text(
                                    text = when {
                                        !isLiveBoardMirrorActive -> "Gizlilik Modu (Yayın Duraklatıldı)"
                                        isMirrorCast && isScreenMirrorPaused -> "Paylaşım Sabitlendi: $activeBoardCastTitle"
                                        hasActiveCast -> "Paylaşım Aktif: $activeBoardCastTitle"
                                        else -> "Canlı Yansıtma Açık"
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = when {
                                        !isLiveBoardMirrorActive || (isMirrorCast && isScreenMirrorPaused) -> Color(0xFFFDE68A)
                                        hasActiveCast -> Color(0xFF7DD3FC)
                                        else -> Color(0xFF6EE7B7)
                                    }
                                )
                                Text(
                                    text = if (hasActiveCast && isLiveBoardMirrorActive) {
                                        "Tahta 'Paylaşım' sayfasında • Durdurunca ${currentSubPage.title} açılır"
                                    } else {
                                        "Tahta: $connectedBoardSessionCode • Sayfa: ${currentSubPage.title}"
                                    },
                                    fontSize = 10.5.sp,
                                    color = Color.White.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (hasActiveCast && isLiveBoardMirrorActive) {
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onStopBoardCast() }
                                    .testTag("smart_board_bar_stop_cast"),
                                color = Color(0xFFDC2626),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "⏹️ Durdur",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        } else {
                            // Canlı / Gizlilik Modu Toggle Butonu
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onToggleLiveBoardMirror(!isLiveBoardMirrorActive) }
                                    .testTag("smart_board_mirror_toggle"),
                                color = if (isLiveBoardMirrorActive) Color(0xFF047857) else Color(0xFFB45309),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.4f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isLiveBoardMirrorActive) "🔒 Gizle" else "🟢 Yansıt",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // --- 2. ALT KATEGORİ PİLL ÇUBUĞU (Aktif Kategoriye Göre Hızlı Geçiş) ---
            val activeCategorySubPages = when (selectedDockId) {
                "SINIF" -> listOf(
                    DashboardSubPage.ANA_SAYFA,
                    DashboardSubPage.SINIF_LISTESI,
                    DashboardSubPage.DERS_PROGRAMI,
                    DashboardSubPage.OTURMA_PLANI
                )
                "DERS" -> listOf(
                    DashboardSubPage.GRUP_OLUSTURMA,
                    DashboardSubPage.SANSLI_OGRENCI,
                    DashboardSubPage.YILDIZLAR_SINIFI,
                    DashboardSubPage.GUNUN_SORULARI,
                    DashboardSubPage.ZAMANLAYICI
                )
                "ILETISIM" -> listOf(
                    DashboardSubPage.ILETISIM_DUYURULAR,
                    DashboardSubPage.ILETISIM_MESAJLAR
                )
                "KITAPLIK" -> listOf(
                    DashboardSubPage.KITAPLIK_LISTE,
                    DashboardSubPage.KITAPLIK_GUNCEL_DURUM,
                    DashboardSubPage.KITAPLIK_KAYITLAR,
                    DashboardSubPage.KITAPLIK_DEGERLENDIRME,
                    DashboardSubPage.KITAPLIK_ISTEKLER
                )
                "TURNUVA" -> listOf(
                    DashboardSubPage.TURNUVA_DEVAM_EDENLER,
                    DashboardSubPage.TURNUVA_TAMAMLANANLAR
                )
                else -> listOf(DashboardSubPage.PROFIL_AYARLARI)
            }

            val subPageScrollState = rememberScrollState()
            val subPageCoroutineScope = rememberCoroutineScope()
            val stripSurfaceColor = if (isDarkTheme) Color(0xFF0A1428) else Color(0xFFF1F5F9)

            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = stripSurfaceColor,
                shadowElevation = if (isDarkTheme) 0.dp else 1.dp,
                border = BorderStroke(0.8.dp, if (isDarkTheme) BirizDarkCardBorder else Color(0xFFDCE4EE))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(subPageScrollState)
                                .padding(
                                    start = if (subPageScrollState.canScrollBackward) 18.dp else 0.dp,
                                    end = if (subPageScrollState.canScrollForward) 20.dp else 0.dp
                                ),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            activeCategorySubPages.forEach { subPage ->
                                val isSelected = currentSubPage == subPage
                                val isLocked = !hasStudents &&
                                        subPage != DashboardSubPage.ANA_SAYFA &&
                                        subPage != DashboardSubPage.SINIF_LISTESI &&
                                        subPage != DashboardSubPage.PROFIL_AYARLARI

                                Surface(
                                    onClick = { onSelectSubPage(subPage) },
                                    shape = RoundedCornerShape(9.dp),
                                    color = when {
                                        isSelected -> if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                                        isLocked -> if (isDarkTheme) Color(0x35334E68) else Color(0xFFE2E8F0)
                                        else -> if (isDarkTheme) Color(0xFF152542) else Color.White
                                    },
                                    shadowElevation = when {
                                        isSelected -> if (isDarkTheme) 0.dp else 2.dp
                                        isLocked -> 0.dp
                                        else -> if (isDarkTheme) 0.dp else 1.dp
                                    },
                                    border = BorderStroke(
                                        width = if (isSelected) 1.dp else 0.9.dp,
                                        color = when {
                                            isSelected -> if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                                            isLocked -> if (isDarkTheme) Color(0x3564748B) else Color(0xFFCBD5E1)
                                            else -> if (isDarkTheme) Color(0x6564748B) else Color(0xFFCBD5E1)
                                        }
                                    ),
                                    modifier = Modifier.testTag("menu_tab_${subPage.name.lowercase()}")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.5.dp)
                                    ) {
                                        if (isLocked) {
                                            Icon(
                                                imageVector = Icons.Default.Lock,
                                                contentDescription = "Kilitli",
                                                tint = if (isDarkTheme) Color(0xFFCBD5E1) else Color(0xFF475569),
                                                modifier = Modifier.size(11.dp)
                                            )
                                            Spacer(modifier = Modifier.width(3.dp))
                                        }
                                        Text(
                                            text = subPage.title,
                                            fontSize = 11.5.sp,
                                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Bold,
                                            color = when {
                                                isSelected -> if (isDarkTheme) BirizNavyDark else Color.White
                                                isLocked -> if (isDarkTheme) Color(0xFFCBD5E1) else Color(0xFF475569)
                                                else -> if (isDarkTheme) Color.White else BirizNavyPrimary
                                            }
                                        )
                                        if (subPage == DashboardSubPage.KITAPLIK_ISTEKLER && pendingLibraryRequestsCount > 0) {
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Surface(
                                                shape = CircleShape,
                                                color = BirizError
                                            ) {
                                                Text(
                                                    text = if (pendingLibraryRequestsCount > 99) "99+" else pendingLibraryRequestsCount.toString(),
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 0.5.dp)
                                                )
                                            }
                                        }
                                        if (subPage == DashboardSubPage.ILETISIM_DUYURULAR && unreadTeacherAnnouncementsCount > 0) {
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Surface(
                                                shape = CircleShape,
                                                color = BirizAmber
                                            ) {
                                                Text(
                                                    text = CommunicationBadgeHelper.formatBadgeLabel(unreadTeacherAnnouncementsCount),
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 0.5.dp)
                                                )
                                            }
                                        }
                                        if (subPage == DashboardSubPage.ILETISIM_MESAJLAR && unreadParentMessagesCount > 0) {
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Surface(
                                                shape = CircleShape,
                                                color = Color(0xFF10B981)
                                            ) {
                                                Text(
                                                    text = CommunicationBadgeHelper.formatBadgeLabel(unreadParentMessagesCount),
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 0.5.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Sol kaydırma göstergesi (şerit sola kaydırılabiliyorsa belirir)
                        if (subPageScrollState.canScrollBackward) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(stripSurfaceColor, stripSurfaceColor.copy(alpha = 0.85f), Color.Transparent)
                                        )
                                    )
                                    .padding(end = 6.dp)
                            ) {
                                Surface(
                                    onClick = {
                                        subPageCoroutineScope.launch {
                                            subPageScrollState.animateScrollBy(-220f)
                                        }
                                    },
                                    shape = CircleShape,
                                    color = if (isDarkTheme) Color(0xFF1E3A5F) else Color.White,
                                    border = BorderStroke(1.dp, if (isDarkTheme) BirizTurquoise.copy(alpha = 0.5f) else Color(0xFF94A3B8)),
                                    shadowElevation = if (isDarkTheme) 0.dp else 2.dp,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .testTag("subpage_strip_scroll_left")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.ChevronLeft,
                                            contentDescription = "Sola Kaydır",
                                            tint = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Sağ kaydırma göstergesi (şerit sağa kaydırılabiliyorsa belirir)
                        if (subPageScrollState.canScrollForward) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(Color.Transparent, stripSurfaceColor.copy(alpha = 0.85f), stripSurfaceColor)
                                        )
                                    )
                                    .padding(start = 8.dp)
                            ) {
                                Surface(
                                    onClick = {
                                        subPageCoroutineScope.launch {
                                            subPageScrollState.animateScrollBy(220f)
                                        }
                                    },
                                    shape = CircleShape,
                                    color = if (isDarkTheme) Color(0xFF1E3A5F) else Color.White,
                                    border = BorderStroke(1.dp, if (isDarkTheme) BirizTurquoise.copy(alpha = 0.5f) else Color(0xFF94A3B8)),
                                    shadowElevation = if (isDarkTheme) 0.dp else 2.dp,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .testTag("subpage_strip_scroll_right")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.ChevronRight,
                                            contentDescription = "Sağa Kaydır",
                                            tint = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                        // İletişim sekmesinde Duyurular/Mesajlar butonlarının hemen yanında:
                        // Bilgi baloncuğu ikonu (ⓘ) + Kompakt Punto (A⁻ / A⁺) kontrolü
                        if (selectedDockId == "ILETISIM") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {

                            // Güvenli İletişim Hattı ve Renk Rehberi Bilgi İkonu + Baloncuk
                            Box {
                                Surface(
                                    onClick = { showCommunicationInfoBubble = true },
                                    shape = CircleShape,
                                    color = if (showCommunicationInfoBubble) {
                                        Color(0xFF10B981).copy(alpha = 0.22f)
                                    } else if (isDarkTheme) {
                                        Color(0x350369A1)
                                    } else {
                                        Color(0xFFECFDF5)
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (isDarkTheme) Color(0x7038BDF8) else Color(0xFF86EFAC)
                                    ),
                                    modifier = Modifier
                                        .size(34.dp)
                                        .testTag("btn_communication_info_bubble")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.Info,
                                            contentDescription = "Güvenli İletişim Hattı ve Renk Rehberi",
                                            tint = if (isDarkTheme) Color(0xFF38BDF8) else Color(0xFF059669),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                DropdownMenu(
                                    expanded = showCommunicationInfoBubble,
                                    onDismissRequest = { showCommunicationInfoBubble = false },
                                    containerColor = if (isDarkTheme) Color(0xFF0F1D36) else Color.White,
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .widthIn(min = 260.dp, max = 310.dp)
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Security,
                                                contentDescription = null,
                                                tint = if (isDarkTheme) Color(0xFF34D399) else Color(0xFF059669),
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "Öğretmen ↔ Veli Güvenli Özel İletişim Hattı",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                                            )
                                        }
                                        Text(
                                            text = "Öğrenci kartına veya veli ikonuna dokunarak doğrudan mesajlaşabilirsiniz. Veli ikonuna uzun basarak ad ve e-posta bilgisini görebilirsiniz.",
                                            fontSize = 11.sp,
                                            lineHeight = 15.sp,
                                            color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (isDarkTheme) Color(0x281E293B) else Color(0xFFF8FAFC),
                                            border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder)
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                verticalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(10.dp)
                                                            .clip(CircleShape)
                                                            .background(Color(0xFF10B981))
                                                    )
                                                    Spacer(modifier = Modifier.width(7.dp))
                                                    Text(
                                                        text = "Yeşil: Okunmamış yeni mesaj (en eski en üstte)",
                                                        fontSize = 10.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = if (isDarkTheme) Color(0xFFA7F3D0) else Color(0xFF065F46)
                                                    )
                                                }
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(10.dp)
                                                            .clip(CircleShape)
                                                            .background(Color(0xFFF59E0B))
                                                    )
                                                    Spacer(modifier = Modifier.width(7.dp))
                                                    Text(
                                                        text = "Sarı: Okunmuş aktif veli sohbeti",
                                                        fontSize = 10.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF92400E)
                                                    )
                                                }
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(10.dp)
                                                            .clip(CircleShape)
                                                            .background(if (isDarkTheme) Color(0xFF64748B) else Color(0xFFCBD5E1))
                                                    )
                                                    Spacer(modifier = Modifier.width(7.dp))
                                                    Text(
                                                        text = "Standart: Henüz mesaj yok veya sohbet temizlendi",
                                                        fontSize = 10.5.sp,
                                                        color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Kompakt Punto (A⁻ / A⁺) Kontrol Kapsülü
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isDarkTheme) Color(0x350F243E) else Color(0xFFF1F5F9),
                                border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 3.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Surface(
                                        onClick = {
                                            if (communicationFontOffset > -2) {
                                                val next = communicationFontOffset - 2
                                                communicationFontOffset = next
                                                CommunicationPersistenceHelper.saveFontOffset(context, next)
                                            }
                                        },
                                        enabled = communicationFontOffset > -2,
                                        shape = RoundedCornerShape(7.dp),
                                        color = if (communicationFontOffset > -2) {
                                            if (isDarkTheme) Color(0x551E293B) else Color.White
                                        } else Color.Transparent,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .testTag("btn_font_decrease")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "A⁻",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (communicationFontOffset > -2) {
                                                    if (isDarkTheme) Color.White else BirizNavyPrimary
                                                } else Color.Gray
                                            )
                                        }
                                    }

                                    Text(
                                        text = when {
                                            communicationFontOffset == 0 -> "A"
                                            communicationFontOffset > 0 -> "+$communicationFontOffset"
                                            else -> "$communicationFontOffset"
                                        },
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDarkTheme) Color(0xFF38BDF8) else Color(0xFF0369A1),
                                        modifier = Modifier
                                            .padding(horizontal = 3.dp)
                                            .testTag("badge_font_level")
                                    )

                                    Surface(
                                        onClick = {
                                            if (communicationFontOffset < 6) {
                                                val next = communicationFontOffset + 2
                                                communicationFontOffset = next
                                                CommunicationPersistenceHelper.saveFontOffset(context, next)
                                            }
                                        },
                                        enabled = communicationFontOffset < 6,
                                        shape = RoundedCornerShape(7.dp),
                                        color = if (communicationFontOffset < 6) {
                                            if (isDarkTheme) Color(0x551E293B) else Color.White
                                        } else Color.Transparent,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .testTag("btn_font_increase")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "A⁺",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Black,
                                                color = if (communicationFontOffset < 6) {
                                                    if (isDarkTheme) Color.White else BirizNavyPrimary
                                                } else Color.Gray
                                            )
                                        }
                                    }
                                }
                            }
                            }
                        }
                    }
                }

            // --- 3. ANA İÇERİK ALANI (Modüler Sayfalar) ---
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when (currentSubPage) {
                    DashboardSubPage.ANA_SAYFA -> {
                        TeacherHomeSubScreen(
                            classRoom = classRoom,
                            students = students,
                            scheduleConfig = scheduleConfig,
                            scheduleLessons = scheduleLessons,
                            seatingPlanState = seatingPlanState,
                            groupMakerState = groupMakerState,
                            announcements = announcements,
                            chatMessages = chatMessages,
                            isDarkTheme = isDarkTheme,
                            onSelectSubPage = onSelectSubPage,
                            onOpenAddStudentDialog = onOpenAddStudentDialog
                        )
                    }

                    DashboardSubPage.SINIF_LISTESI -> {
                        ClassListSubScreen(
                            classRoom = classRoom,
                            students = students,
                            isDarkTheme = isDarkTheme,
                            onAddStudent = onAddStudent,
                            onEditStudent = onEditStudent,
                            onDeleteStudent = { studentToDelete = it },
                            onImportStudents = onImportStudents,
                            onCopyParentCode = copyCodeToClipboard,
                            onUpdateParentInfo = onUpdateStudentParent,
                            onTogglePriority = onTogglePriorityStudent
                        )
                    }

                    DashboardSubPage.DERS_PROGRAMI -> {
                        ScheduleSubScreen(
                            classRoom = classRoom,
                            scheduleConfig = scheduleConfig,
                            scheduleLessons = scheduleLessons,
                            isSettingsActive = isScheduleSettingsActive,
                            activeDay = activeScheduleDay,
                            isDarkTheme = isDarkTheme,
                            onSaveConfig = onSaveScheduleConfig,
                            onSaveLesson = onSaveScheduleLesson,
                            onToggleSettingsView = onToggleScheduleSettings,
                            onSelectDay = onSelectScheduleDay
                        )
                    }

                    DashboardSubPage.OTURMA_PLANI -> {
                        SeatingPlanSubScreen(
                            classRoom = classRoom,
                            students = students,
                            seatingPlanState = seatingPlanState,
                            isConfigDialogOpen = isSeatingConfigOpen,
                            isDarkTheme = isDarkTheme,
                            onOpenConfigDialog = onOpenSeatingConfig,
                            onCloseConfigDialog = onCloseSeatingConfig,
                            onSaveConfig = onSaveSeatingConfig,
                            onAutoAssign = onAutoAssignSeating,
                            onApplyPlannedSeating = onApplyPlannedSeating,
                            onApplyArchivedPlan = onApplyArchivedPlan,
                            onAssignStudentToSeat = onAssignStudentToSeat,
                            onSwapSeats = onSwapSeats,
                            onTogglePin = onTogglePinStudent,
                            onTogglePriority = onTogglePriorityStudent,
                            onClearPlan = onClearSeatingPlan,
                            onBackToClassList = { onSelectSubPage(DashboardSubPage.SINIF_LISTESI) }
                        )
                    }

                    DashboardSubPage.GRUP_OLUSTURMA -> {
                        GroupMakerSubScreen(
                            classRoom = classRoom,
                            students = students,
                            groupMakerState = groupMakerState,
                            isDarkTheme = isDarkTheme,
                            onOpenWizard = onOpenGroupWizard,
                            onCloseWizard = onCloseGroupWizard,
                            onSaveConfig = onSaveGroupConfig,
                            onDistribute = onDistributeGroups,
                            onReshuffle = onReshuffleGroups,
                            onDistributeUnassigned = onDistributeUnassignedGroups,
                            onPickRandomLeadersForAll = onPickRandomLeadersForAllGroups,
                            onPickRandomLeaderForGroup = onPickRandomLeaderForGroup,
                            onToggleLeader = onToggleGroupLeader,
                            onRenameGroup = onRenameGroup,
                            onChangeGroupColor = onChangeGroupColor,
                            onAddNewGroup = onAddNewGroup,
                            onDeleteGroup = onDeleteGroup,
                            onOpenSwapModal = onOpenGroupSwapModal,
                            onCloseSwapModal = onCloseGroupSwapModal,
                            onSwapStudents = onSwapGroupStudents,
                            onMoveStudent = onMoveGroupStudent,
                            onRemoveStudent = onRemoveGroupStudent,
                            onResetGroups = onResetGroups,
                            onBackToClassList = { onSelectSubPage(DashboardSubPage.SINIF_LISTESI) }
                        )
                    }

                    DashboardSubPage.SANSLI_OGRENCI -> {
                        LuckyStudentSubScreen(
                            classRoom = classRoom,
                            students = students,
                            isDarkTheme = isDarkTheme,
                            onBackToClassList = { onSelectSubPage(DashboardSubPage.SINIF_LISTESI) }
                        )
                    }

                    DashboardSubPage.YILDIZLAR_SINIFI -> {
                        StarsClassroomSubScreen(
                            classRoom = classRoom,
                            students = students,
                            isDarkTheme = isDarkTheme,
                            onBackToClassList = { onSelectSubPage(DashboardSubPage.SINIF_LISTESI) }
                        )
                    }

                    DashboardSubPage.GUNUN_SORULARI -> {
                        TeacherDailyQuizSubScreen(
                            classId = classRoom.id,
                            teacherName = classRoom.teacherName.ifBlank { currentUser.fullName },
                            students = students,
                            isDarkTheme = isDarkTheme
                        )
                    }

                    DashboardSubPage.ILETISIM_DUYURULAR,
                    DashboardSubPage.ILETISIM_MESAJLAR -> {
                        CommunicationSubScreen(
                            classRoom = classRoom,
                            students = students,
                            announcements = announcements,
                            chatMessages = chatMessages,
                            activeSubPageName = currentSubPage.name,
                            initialActiveStudentId = activeChatStudentId,
                            isDarkTheme = isDarkTheme,
                            externalFontOffset = communicationFontOffset,
                            onExternalFontOffsetChange = { next ->
                                communicationFontOffset = next
                                CommunicationPersistenceHelper.saveFontOffset(context, next)
                            },
                            onSaveAnnouncement = onSaveAnnouncement,
                            onEditAnnouncement = onEditAnnouncement,
                            onDeleteAnnouncement = onDeleteAnnouncement,
                            onVotePollOption = onVotePollOption,
                            onSendMessage = onSendChatMessage,
                            onSendBulkMessage = onSendBulkChatMessage,
                            onToggleChatReaction = onToggleChatReaction,
                            onDeliverScheduledMessageNow = onDeliverScheduledMessageNow,
                            onUpdateScheduledMessage = onUpdateScheduledMessage,
                            onCancelScheduledMessage = onCancelScheduledMessage,
                            onSimulateParentReply = onSimulateParentReply,
                            onMarkChatAsRead = onMarkChatAsRead,
                            onActiveChatStudentChange = onSetActiveChatStudent,
                            onDeleteMessagesForMe = onDeleteChatMessagesForMe,
                            onDeleteMessagesForEveryone = onDeleteChatMessagesForEveryone,
                            onClearChatHistoryForMe = onClearChatHistoryForMe
                        )
                    }

                    DashboardSubPage.PROFIL_AYARLARI -> {
                        ProfileSettingsSubScreen(
                            classRoom = classRoom,
                            studentCount = students.size,
                            isDarkTheme = isDarkTheme,
                            notificationPreferences = notificationPreferences,
                            onToggleNotificationCategory = onToggleNotificationCategory,
                            onSetAllNotificationCategories = onSetAllNotificationCategories,
                            quietHoursConfig = quietHoursConfig,
                            deferredQuietCount = deferredQuietCount,
                            onToggleQuietHours = onToggleQuietHours,
                            onUpdateQuietHoursWindow = onUpdateQuietHoursWindow,
                            teacherParentDeferralConfig = teacherParentDeferralConfig,
                            onToggleTeacherParentDeferral = onToggleTeacherParentDeferral,
                            onUpdateTeacherParentDeferralWindow = onUpdateTeacherParentDeferralWindow,
                            onDeleteTeacherRoleAndClass = { showDeleteRoleDialog = true },
                            onDeleteEntireAccount = { showDeleteAccountDialog = true },
                            onBackToClassList = { onSelectSubPage(DashboardSubPage.SINIF_LISTESI) },
                            onCopyCode = copyCodeToClipboard,
                            onOpenUpdateDialog = onOpenUpdateDialog,
                            onSyncWebMigrationData = onSyncWebMigrationData
                        )
                    }

                    DashboardSubPage.ZAMANLAYICI -> {
                        TimerSubScreen(
                            classRoom = classRoom,
                            isDarkTheme = isDarkTheme,
                            onBackToClassList = { onSelectSubPage(DashboardSubPage.SINIF_LISTESI) }
                        )
                    }

                    DashboardSubPage.KITAPLIK_LISTE,
                    DashboardSubPage.KITAPLIK_GUNCEL_DURUM,
                    DashboardSubPage.KITAPLIK_KAYITLAR,
                    DashboardSubPage.KITAPLIK_DEGERLENDIRME,
                    DashboardSubPage.KITAPLIK_ISTEKLER -> {
                        LibrarySubScreen(
                            classRoom = classRoom,
                            students = students,
                            currentSubPage = currentSubPage,
                            isDarkTheme = isDarkTheme,
                            onSelectSubPage = onSelectSubPage,
                            onBackToClassList = { onSelectSubPage(DashboardSubPage.SINIF_LISTESI) }
                        )
                    }

                    DashboardSubPage.TURNUVA_DEVAM_EDENLER,
                    DashboardSubPage.TURNUVA_TAMAMLANANLAR -> {
                        TournamentSubScreen(
                            classRoom = classRoom,
                            students = students,
                            currentSubPage = currentSubPage,
                            isDarkTheme = isDarkTheme,
                            onSelectSubPage = onSelectSubPage,
                            onBackToClassList = { onSelectSubPage(DashboardSubPage.SINIF_LISTESI) }
                        )
                    }

                    else -> {
                        // Diğer Alt Sayfalar (Zengin Bento Mikro-Önizleme)
                        ModulePreviewsSubScreen(
                            subPage = currentSubPage,
                            isDarkTheme = isDarkTheme,
                            onBackToClassList = { onSelectSubPage(DashboardSubPage.SINIF_LISTESI) }
                        )
                    }
                }

                // Havada Süzülen Gezinti Çubuğu (Birebir veli sohbeti açıkken gizlenir ki mesaj giriş alanı kapanmasın)
                val isInsideTeacherChat = currentSubPage == DashboardSubPage.ILETISIM_MESAJLAR &&
                    !activeChatStudentId.isNullOrBlank()
                if (!isInsideTeacherChat) {
                    FloatingDockBar(
                        items = dockItems,
                        selectedId = selectedDockId,
                        onItemSelected = { dockId ->
                            when (dockId) {
                                "SINIF" -> onSelectSubPage(DashboardSubPage.ANA_SAYFA)
                                "DERS" -> onSelectSubPage(DashboardSubPage.GRUP_OLUSTURMA)
                                "ILETISIM" -> onSelectSubPage(
                                    if (unreadParentMessagesCount > 0 && unreadTeacherAnnouncementsCount == 0) {
                                        DashboardSubPage.ILETISIM_MESAJLAR
                                    } else {
                                        DashboardSubPage.ILETISIM_DUYURULAR
                                    }
                                )
                                "KITAPLIK" -> onSelectSubPage(DashboardSubPage.KITAPLIK_LISTE)
                                "TURNUVA" -> onSelectSubPage(DashboardSubPage.TURNUVA_DEVAM_EDENLER)
                                "PROFIL" -> onSelectSubPage(DashboardSubPage.PROFIL_AYARLARI)
                            }
                        },
                        isDark = isDarkTheme,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        }

        // --- DİYALOGLAR ---

        // 0. Bildirim Merkezi Diyaloğu
        if (isNotificationCenterOpen) {
            NotificationCenterDialog(
                notifications = notifications,
                isDarkTheme = isDarkTheme,
                onDismiss = onCloseNotificationCenter,
                onNotificationClick = { notif ->
                    onMarkNotificationAsRead(notif.id)
                    if (notif.type == NotificationType.APP_UPDATE) {
                        onOpenUpdateDialog()
                    } else {
                        val targetPage = try {
                            DashboardSubPage.valueOf(notif.targetSubPageName)
                        } catch (_: Exception) {
                            when (notif.type) {
                                NotificationType.MESSAGE -> DashboardSubPage.ILETISIM_MESAJLAR
                                NotificationType.PARENT_REGISTRATION -> DashboardSubPage.SINIF_LISTESI
                                NotificationType.STAR_REWARD -> DashboardSubPage.YILDIZLAR_SINIFI
                                NotificationType.LIBRARY -> DashboardSubPage.KITAPLIK_LISTE
                                NotificationType.TOURNAMENT -> DashboardSubPage.TURNUVA_DEVAM_EDENLER
                                NotificationType.SCHEDULE -> DashboardSubPage.DERS_PROGRAMI
                                NotificationType.SEATING -> DashboardSubPage.OTURMA_PLANI
                                NotificationType.GROUP -> DashboardSubPage.GRUP_OLUSTURMA
                                NotificationType.ANNOUNCEMENT,
                                NotificationType.APP_UPDATE -> DashboardSubPage.ILETISIM_DUYURULAR
                            }
                        }
                        onSelectSubPage(targetPage)
                        if (notif.targetId != null && targetPage == DashboardSubPage.ILETISIM_MESAJLAR) {
                            onSetActiveChatStudent(notif.targetId)
                        }
                    }
                },
                onMarkAllAsRead = onMarkAllNotificationsAsRead
            )
        }

        // 1. Yeni Öğrenci Ekleme Diyaloğu
        if (isAddStudentDialogOpen) {
            AddStudentDialog(
                gradeLevel = classRoom.gradeLevel,
                section = classRoom.section,
                isDarkTheme = isDarkTheme,
                onDismiss = onDismissAddStudentDialog,
                onConfirm = { no, name, gender ->
                    onAddStudent(no, name, gender)
                }
            )
        }

        // 2. Öğrenci Silme Onay Diyaloğu
        studentToDelete?.let { student ->
            AlertDialog(
                onDismissRequest = { studentToDelete = null },
                containerColor = if (isDarkTheme) BirizDarkSurfaceGlass else Color.White,
                icon = {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = BirizError,
                        modifier = Modifier.size(32.dp)
                    )
                },
                title = {
                    Text(
                        text = "Öğrenciyi Sil",
                        fontWeight = FontWeight.Bold,
                        color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                    )
                },
                text = {
                    Text(
                        text = "${student.studentNumber} numaralı '${student.fullName}' adlı öğrenciyi sınıftan ve veritabanından kalıcı olarak silmek istediğinize emin misiniz?",
                        fontSize = 14.sp,
                        color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            onDeleteStudent(student)
                            studentToDelete = null
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BirizError,
                            contentColor = Color.White
                        ),
                        modifier = Modifier.testTag("confirm_delete_student_button")
                    ) {
                        Text("Evet, Sil", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                },
                dismissButton = {
                    OutlinedButton(onClick = { studentToDelete = null }) {
                        Text(
                            "Vazgeç",
                            color = if (isDarkTheme) Color.White else BirizNavyPrimary
                        )
                    }
                }
            )
        }

        // 3. Öğretmen Rolü ve Sınıfı Silme Diyaloğu
        if (showDeleteRoleDialog) {
            AlertDialog(
                onDismissRequest = { showDeleteRoleDialog = false },
                containerColor = if (isDarkTheme) BirizDarkSurfaceGlass else Color.White,
                icon = {
                    Icon(
                        imageVector = Icons.Default.PersonRemove,
                        contentDescription = null,
                        tint = BirizAmber,
                        modifier = Modifier.size(36.dp)
                    )
                },
                title = {
                    Text(
                        text = "Öğretmen Rolünü ve Sınıfı Sil",
                        fontWeight = FontWeight.Bold,
                        color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                    )
                },
                text = {
                    Text(
                        text = "Öğretmen rolünüz, '${classRoom.schoolName}' ${classRoom.gradeLevel}/${classRoom.section} sınıfınız ve sınıfa eklediğiniz TÜM ÖĞRENCİLER (${students.size} öğrenci) veritabanından kalıcı olarak silinecektir.\n\nBoşalan ${classRoom.gradeLevel}/${classRoom.section} şubesi diğer öğretmenler için tekrar seçilebilir hale gelecektir. Rolünüz 'Üye' statüsüne dönecektir.",
                        fontSize = 13.sp,
                        color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary,
                        lineHeight = 18.sp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showDeleteRoleDialog = false
                            onDeleteTeacherRoleAndClass()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BirizAmber,
                            contentColor = Color.White
                        ),
                        modifier = Modifier.testTag("confirm_delete_role_button")
                    ) {
                        Text("Rolü ve Sınıfı Sil", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                },
                dismissButton = {
                    OutlinedButton(onClick = { showDeleteRoleDialog = false }) {
                        Text(
                            "Vazgeç",
                            color = if (isDarkTheme) Color.White else BirizNavyPrimary
                        )
                    }
                }
            )
        }

        // 4. Hesabı Tamamen Silme Diyaloğu
        if (showDeleteAccountDialog) {
            AlertDialog(
                onDismissRequest = { showDeleteAccountDialog = false },
                containerColor = if (isDarkTheme) BirizDarkSurfaceGlass else Color.White,
                icon = {
                    Icon(
                        imageVector = Icons.Default.DeleteForever,
                        contentDescription = null,
                        tint = BirizError,
                        modifier = Modifier.size(40.dp)
                    )
                },
                title = {
                    Text(
                        text = "Hesabımı Tamamen Sil",
                        fontWeight = FontWeight.Bold,
                        color = BirizError
                    )
                },
                text = {
                    Text(
                        text = "DİKKAT: Hesabınız, kimlik bilgileriniz, sınıfınız, öğrenci listeleriniz ve tüm KVKK onay kayıtlarınız kalıcı olarak veritabanından silinecektir!\n\nBu işlem kesinlikle geri alınamaz. Devam etmek istiyor musunuz?",
                        fontSize = 13.sp,
                        color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary,
                        lineHeight = 18.sp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showDeleteAccountDialog = false
                            onDeleteEntireAccount()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BirizError,
                            contentColor = Color.White
                        ),
                        modifier = Modifier.testTag("confirm_delete_account_button")
                    ) {
                        Text("Hesabımı Kalıcı Olarak Sil", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                },
                dismissButton = {
                    OutlinedButton(onClick = { showDeleteAccountDialog = false }) {
                        Text(
                            "Vazgeç",
                            color = if (isDarkTheme) Color.White else BirizNavyPrimary
                        )
                    }
                }
            )
        }

        // 5. Kullanıcı Profil & Hesap Ayarları Açılır Menüsü
        if (showProfileMenuDialog) {
            UserProfileMenuDialog(
                currentUser = currentUser,
                currentRole = UserRole.TEACHER,
                classRoom = classRoom,
                linkedStudents = students,
                isDarkTheme = isDarkTheme,
                notificationPreferences = notificationPreferences,
                onToggleNotificationCategory = onToggleNotificationCategory,
                onSetAllNotificationCategories = onSetAllNotificationCategories,
                quietHoursConfig = quietHoursConfig,
                deferredQuietCount = deferredQuietCount,
                onToggleQuietHours = onToggleQuietHours,
                onUpdateQuietHoursWindow = onUpdateQuietHoursWindow,
                teacherParentDeferralConfig = teacherParentDeferralConfig,
                onToggleTeacherParentDeferral = onToggleTeacherParentDeferral,
                onUpdateTeacherParentDeferralWindow = onUpdateTeacherParentDeferralWindow,
                onToggleTheme = onToggleTheme,
                onDeleteRole = onDeleteTeacherRoleAndClass,
                onDeleteEntireAccount = onDeleteEntireAccount,
                onCheckUpdate = onOpenUpdateDialog,
                onLogout = onLogout,
                onDismissRequest = { showProfileMenuDialog = false }
            )
        }

        // Silme yükleme göstergesi
        if (isDeleting) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = Color.Black.copy(alpha = 0.6f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isDarkTheme) BirizDarkSurfaceGlass else Color.White
                        ),
                        border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(26.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(color = BirizTurquoise)
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Veriler temizleniyor...",
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                            )
                        }
                    }
                }
            }
        }

        // 5. Akıllı Tahta Eşleştirme ve Kumanda Diyaloğu
        if (isSmartBoardDialogOpen) {
            SmartBoardDialog(
                connectedBoardSessionCode = connectedBoardSessionCode,
                isLiveBoardMirrorActive = isLiveBoardMirrorActive,
                isConnecting = isConnectingBoard,
                statusMessage = smartBoardMessage,
                activeBoardCastTitle = activeBoardCastTitle,
                activeBoardCastType = activeBoardCastType,
                isBroadcastingToBoard = isBroadcastingToBoard,
                boardCastProgress = boardCastProgress,
                isScreenMirrorPaused = isScreenMirrorPaused,
                screenMirrorPauseReason = screenMirrorPauseReason,
                screenMirrorPackageName = screenMirrorPackageName,
                dailyNote = smartBoardDailyNote,
                dailyNoteLabel = smartBoardDailyNoteLabel,
                isDarkTheme = isDarkTheme,
                onDismiss = onDismissSmartBoardDialog,
                onConnect = onConnectSmartBoard,
                onToggleMirror = onToggleLiveBoardMirror,
                onDisconnect = onDisconnectSmartBoard,
                onSaveDailyNote = onSaveSmartBoardDailyNote,
                onClearDailyNote = onClearSmartBoardDailyNote,
                onCastFile = onCastFileToBoard,
                onCastUrlOrProgram = onCastUrlOrProgramToBoard,
                onStartAppMirror = onStartAppMirror,
                onStopCast = onStopBoardCast
            )
        }
    }
}

@Composable
fun SmartBoardDialog(
    connectedBoardSessionCode: String?,
    isLiveBoardMirrorActive: Boolean,
    isConnecting: Boolean,
    statusMessage: String?,
    activeBoardCastTitle: String?,
    activeBoardCastType: String?,
    isBroadcastingToBoard: Boolean,
    boardCastProgress: Float,
    isScreenMirrorPaused: Boolean = false,
    screenMirrorPauseReason: String? = null,
    screenMirrorPackageName: String? = null,
    dailyNote: String = "",
    dailyNoteLabel: String = SmartBoardHelper.DEFAULT_DAILY_NOTE_LABEL,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onConnect: (String) -> Unit,
    onToggleMirror: (Boolean) -> Unit,
    onDisconnect: () -> Unit,
    onSaveDailyNote: (String, String) -> Unit = { _, _ -> },
    onClearDailyNote: () -> Unit = {},
    onCastFile: (Uri) -> Unit,
    onCastUrlOrProgram: (String, String, Boolean) -> Unit,
    onStartAppMirror: (String, String, Int, Intent) -> Unit = { _, _, _, _ -> },
    onStopCast: () -> Unit
) {
    var codeInput by remember { mutableStateOf("") }
    var isScannerOpen by remember { mutableStateOf(false) }
    val isConnected = !connectedBoardSessionCode.isNullOrBlank()

    AlertDialog(
        onDismissRequest = { if (!isConnecting) onDismiss() },
        containerColor = if (isDarkTheme) BirizDarkSurfaceGlass else Color.White,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = "🖥️", fontSize = 22.sp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Akıllı Tahta Kumandası",
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Kapat",
                        tint = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 540.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                if (isConnected) {
                    // Bağlı Durum
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF059669).copy(alpha = 0.15f),
                        border = BorderStroke(1.dp, Color(0xFF059669).copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = "🟢", fontSize = 16.sp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Akıllı Tahta Bağlı!",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp,
                                    color = if (isDarkTheme) Color(0xFF6EE7B7) else Color(0xFF065F46)
                                )
                                Text(
                                    text = "Eşleşme Kodu: $connectedBoardSessionCode",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (isDarkTheme) Color(0xFFD1FAE5) else Color(0xFF047857)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Canlı Yansıtma Anahtarı (Toggle)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isDarkTheme) BirizDarkCardGlass else Color(0xFFF8FAFC)
                        ),
                        border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = if (isLiveBoardMirrorActive) "🟢 Canlı Yansıtma Açık" else "🔒 Gizlilik Modu",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                                )
                                Text(
                                    text = if (isLiveBoardMirrorActive) {
                                        "Telefonda gezindiğiniz sayfalar anında tahtada gösterilir."
                                    } else {
                                        "Yayın duraklatıldı. Tahtada gizlilik perdesi gösterilir."
                                    },
                                    fontSize = 11.5.sp,
                                    color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary,
                                    lineHeight = 15.sp
                                )
                            }
                            Switch(
                                checked = isLiveBoardMirrorActive,
                                onCheckedChange = { onToggleMirror(it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = Color(0xFF059669),
                                    uncheckedThumbColor = Color.White,
                                    uncheckedTrackColor = Color(0xFFD97706)
                                ),
                                modifier = Modifier.testTag("smart_board_mirror_switch")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    SmartBoardDailyNoteCard(
                        savedNote = dailyNote,
                        savedLabel = dailyNoteLabel,
                        isConnected = true,
                        isDarkTheme = isDarkTheme,
                        onSave = onSaveDailyNote,
                        onClear = onClearDailyNote
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    SmartBoardCastSection(
                        isDarkTheme = isDarkTheme,
                        activeCastTitle = activeBoardCastTitle,
                        activeCastType = activeBoardCastType,
                        isBroadcasting = isBroadcastingToBoard,
                        uploadProgress = boardCastProgress,
                        statusMessage = statusMessage,
                        isScreenMirrorPaused = isScreenMirrorPaused,
                        screenMirrorPauseReason = screenMirrorPauseReason,
                        screenMirrorPackageName = screenMirrorPackageName,
                        onCastFile = onCastFile,
                        onCastUrlOrProgram = onCastUrlOrProgram,
                        onStartAppMirror = onStartAppMirror,
                        onStopCast = onStopCast
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Bağlantıyı Kes Butonu
                    OutlinedButton(
                        onClick = onDisconnect,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("smart_board_disconnect_button"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = BirizError
                        ),
                        border = BorderStroke(1.dp, BirizError.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = "Tahta Bağlantısını Kes",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp
                        )
                    }
                } else {
                    // 📷 Karekod Tara Butonu (Kamera ile anında bağlan)
                    Button(
                        onClick = { if (!isConnecting) isScannerOpen = true },
                        enabled = !isConnecting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("smart_board_scan_qr_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isDarkTheme) Color(0x3500B4D8) else Color(0x1500B4D8),
                            contentColor = BirizTurquoise
                        ),
                        border = BorderStroke(1.5.dp, BirizTurquoise)
                    ) {
                        Icon(
                            imageVector = Icons.Default.QrCodeScanner,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = BirizTurquoise
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "📷 Karekod Tara (Kamera ile)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
                            color = BirizTurquoise
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(1.dp)
                                .background(if (isDarkTheme) Color(0x30FFFFFF) else Color(0x20000000))
                        )
                        Text(
                            text = "  VEYA ELLE KOD GİRİN  ",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(1.dp)
                                .background(if (isDarkTheme) Color(0x30FFFFFF) else Color(0x20000000))
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    val normalizedPreview = SmartBoardHelper.normalizeCode(codeInput)

                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = { newValue ->
                            if (!isConnecting && newValue.length <= 14) {
                                codeInput = newValue.uppercase()
                            }
                        },
                        enabled = !isConnecting,
                        label = { Text("Eşleştirme Kodu") },
                        placeholder = { Text("Örn: K9X2P7M4") },
                        singleLine = true,
                        supportingText = {
                            if (normalizedPreview.isNotEmpty() && normalizedPreview != codeInput.trim()) {
                                Text("Algılanan Temiz Kod: $normalizedPreview", color = BirizTurquoise, fontSize = 11.sp)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("smart_board_code_input"),
                        shape = RoundedCornerShape(12.dp)
                    )

                    if (!statusMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = statusMessage,
                            fontSize = 11.5.sp,
                            color = if (statusMessage.startsWith("✅")) Color(0xFF059669) else BirizError,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = {
                            if (normalizedPreview.isNotBlank()) {
                                onConnect(normalizedPreview)
                            }
                        },
                        enabled = normalizedPreview.length >= 4 && !isConnecting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("smart_board_connect_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BirizTurquoise,
                            contentColor = Color.White
                        )
                    ) {
                        if (isConnecting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Bağlanıyor...", fontWeight = FontWeight.Bold)
                        } else {
                            Text("Tahtaya Bağlan 🚀", fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    SmartBoardDailyNoteCard(
                        savedNote = dailyNote,
                        savedLabel = dailyNoteLabel,
                        isConnected = false,
                        isDarkTheme = isDarkTheme,
                        onSave = onSaveDailyNote,
                        onClear = onClearDailyNote
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                val context = LocalContext.current

                // 🌐 Akıllı Tahta Web Ekranı Adresi (cihanogretmen.com/tahta)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = if (isDarkTheme) Color(0x2000B4D8) else Color(0x1000B4D8),
                    border = BorderStroke(1.dp, BirizTurquoise.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("🌐", fontSize = 16.sp)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Akıllı Tahta Web Ekranı",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = if (isDarkTheme) Color.White else BirizNavyPrimary
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clickable { SmartBoardHelper.copySmartBoardUrl(context) }
                                    .background(
                                        color = if (isDarkTheme) Color(0x3000B4D8) else Color(0x1500B4D8),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text("📋 Kopyala", fontSize = 11.sp, color = BirizTurquoise, fontWeight = FontWeight.Bold)
                            }
                        }
                        Text(
                            text = "cihanogretmen.com/tahta",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = BirizTurquoise
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Okuldaki akıllı tahta tarayıcısında bu adresi açabilirsiniz.",
                            fontSize = 10.5.sp,
                            color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
                        )
                    }
                }
            }
        },
        confirmButton = {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = "Kapat",
                    color = if (isDarkTheme) Color.White else BirizNavyPrimary
                )
            }
        }
    )

    if (isScannerOpen && !isConnecting) {
        QrScannerDialog(
            onDismiss = { isScannerOpen = false },
            onQrCodeScanned = { scannedCode ->
                isScannerOpen = false
                codeInput = scannedCode
                onConnect(scannedCode)
            }
        )
    }
}

