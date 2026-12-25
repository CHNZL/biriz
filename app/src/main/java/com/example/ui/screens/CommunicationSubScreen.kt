package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HowToVote
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.data.model.Announcement
import com.example.data.model.AnnouncementPoll
import com.example.data.model.AnnouncementTargetType
import com.example.data.model.ChatMessage
import com.example.data.model.ClassRoom
import com.example.data.model.LinkedParentAccount
import com.example.data.model.MessageStatus
import com.example.data.model.ParentChatSummary
import com.example.data.model.PollOption
import com.example.data.model.Student
import com.example.ui.components.BentoCard
import com.example.ui.components.BulkMessageDialog
import com.example.ui.components.MessageInfoDialog
import com.example.ui.components.MessageLongPressActionDialog
import com.example.ui.components.QuietHoursHintBanner
import com.example.ui.components.ReactionDetailsDialog
import com.example.ui.components.ReplyComposerBanner
import com.example.ui.components.ScheduleDeliveryDialog
import com.example.ui.components.WhatsAppChatBubble
import com.example.ui.components.WhatsAppChatComposer
import com.example.util.BulkMessageHelper
import com.example.util.BulkMessageRecipient
import com.example.util.ChatFeatureHelper
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizBorder
import com.example.ui.theme.BirizDarkCardBorder
import com.example.ui.theme.BirizDarkSurfaceGlass
import com.example.ui.theme.BirizDarkTextMuted
import com.example.ui.theme.BirizDarkTextPrimary
import com.example.ui.theme.BirizDarkTextSecondary
import com.example.ui.theme.BirizError
import com.example.ui.theme.BirizNavyDark
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizTextMuted
import com.example.ui.theme.BirizTextPrimary
import com.example.ui.theme.BirizTextSecondary
import com.example.ui.theme.BirizTurquoise
import com.example.util.AnnouncementIdentityHelper
import com.example.util.ChatVisibilityHelper
import com.example.util.CommunicationPersistenceHelper
import com.example.util.TeacherMessageInboxHelper
import java.util.UUID

@Composable
fun CommunicationSubScreen(
    classRoom: ClassRoom,
    students: List<Student>,
    announcements: List<Announcement>,
    chatMessages: List<ChatMessage>,
    activeSubPageName: String, // "ILETISIM_DUYURULAR" veya "ILETISIM_MESAJLAR"
    initialActiveStudentId: String? = null,
    isDarkTheme: Boolean,
    externalFontOffset: Int? = null,
    onExternalFontOffsetChange: ((Int) -> Unit)? = null,
    onSaveAnnouncement: (Announcement) -> Unit,
    onEditAnnouncement: (String, String, String, AnnouncementPoll?, AnnouncementTargetType, List<String>, List<String>) -> Unit,
    onDeleteAnnouncement: (String) -> Unit,
    onVotePollOption: (String, String, String) -> Unit,
    onSendMessage: (String, String, Boolean, String, String, ChatMessage?, Long?) -> Unit,
    onSendBulkMessage: (List<BulkMessageRecipient>, String, Long?) -> Unit = { _, _, _ -> },
    onToggleChatReaction: (String, String) -> Unit = { _, _ -> },
    onDeliverScheduledMessageNow: (String) -> Unit = {},
    onUpdateScheduledMessage: (String, String, Long) -> Unit = { _, _, _ -> },
    onCancelScheduledMessage: (String) -> Unit = {},
    onSimulateParentReply: (String, String) -> Unit,
    onMarkChatAsRead: (String, String) -> Unit,
    onActiveChatStudentChange: (String?) -> Unit = {},
    onDeleteMessagesForMe: (Set<String>) -> Unit = {},
    onDeleteMessagesForEveryone: (Set<String>) -> Unit = {},
    onClearChatHistoryForMe: (String, String) -> Unit = { _, _ -> },
    onPermanentlyClearChats: (Set<String>, Boolean) -> Unit = { _, _ -> },
    hasMoreOlderAnnouncements: Boolean = false,
    isLoadingOlderAnnouncements: Boolean = false,
    onLoadOlderAnnouncements: () -> Unit = {}
) {
    val context = LocalContext.current

    // Punto Boyut Değişimi: Üst başlık çubuğundan geliyorsa oradan senkronize edilir, yoksa yerel yüklenir
    var internalFontOffset by remember {
        mutableIntStateOf(CommunicationPersistenceHelper.loadFontOffset(context))
    }
    val fontOffset = externalFontOffset ?: internalFontOffset
    val updateFontOffset: (Int) -> Unit = { next ->
        val clamped = next.coerceIn(-2, 6)
        internalFontOffset = clamped
        if (onExternalFontOffsetChange != null) {
            onExternalFontOffsetChange(clamped)
        } else {
            CommunicationPersistenceHelper.saveFontOffset(context, clamped)
        }
    }

    // 0 = Duyurular, 1 = Bireysel Mesajlar
    var activeTab by remember(activeSubPageName) {
        mutableIntStateOf(if (activeSubPageName == "ILETISIM_MESAJLAR") 1 else 0)
    }

    // Aktif Sohbet Edilen Öğrenci ve Veli Google Hesabı (null ise sohbet listesi gösterilir)
    var selectedChatTarget by remember {
        val initStudent = students.find { it.id == initialActiveStudentId }
        val initParent = initStudent?.allLinkedParents?.firstOrNull()
        mutableStateOf(if (initStudent != null && initParent != null) Pair(initStudent, initParent) else null)
    }

    LaunchedEffect(initialActiveStudentId, students) {
        if (initialActiveStudentId == null) {
            if (selectedChatTarget != null) {
                selectedChatTarget = null
            }
        } else if (selectedChatTarget?.first?.id != initialActiveStudentId) {
            val s = students.find { it.id == initialActiveStudentId }
            val p = s?.allLinkedParents?.firstOrNull()
            if (s != null && p != null) {
                selectedChatTarget = Pair(s, p)
                onMarkChatAsRead(s.id, p.email)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            onActiveChatStudentChange(null)
        }
    }

    // Modal Durumları
    var isCreateOrEditDialogOpen by remember { mutableStateOf(false) }
    var prefillAnnouncementTitle by remember { mutableStateOf("") }
    var prefillAnnouncementContent by remember { mutableStateOf("") }
    var weeklySummaryPreview by remember {
        mutableStateOf<com.example.util.WeeklyClassroomSummaryHelper.WeeklyClassroomSummary?>(null)
    }
    var isSyncingWeeklySummary by remember { mutableStateOf(false) }
    var isBulkMessageDialogOpen by remember { mutableStateOf(false) }
    var isBulkClearChatsDialogOpen by remember { mutableStateOf(false) }
    var editingAnnouncement by remember { mutableStateOf<Announcement?>(null) }
    var reportAnnouncement by remember { mutableStateOf<Announcement?>(null) }
    var announcementToDelete by remember { mutableStateOf<Announcement?>(null) }
    var selectedAnnouncementId by remember { mutableStateOf<String?>(null) }

    val selectedAnnouncement = remember(announcements, selectedAnnouncementId) {
        selectedAnnouncementId?.let { id -> announcements.firstOrNull { it.id == id } }
    }

    LaunchedEffect(activeSubPageName) {
        if (activeSubPageName != "ILETISIM_DUYURULAR") {
            selectedAnnouncementId = null
        }
    }

    LaunchedEffect(selectedAnnouncementId, selectedAnnouncement) {
        if (selectedAnnouncementId != null && selectedAnnouncement == null) {
            selectedAnnouncementId = null
        }
    }

    // Geri tuşu: Sohbet veya duyuru detayı açıksa listeye döner
    BackHandler(enabled = selectedChatTarget != null) {
        selectedChatTarget = null
        onActiveChatStudentChange(null)
    }
    BackHandler(enabled = selectedChatTarget == null && activeTab == 0 && selectedAnnouncement != null) {
        selectedAnnouncementId = null
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .testTag("screen_communication")
        ) {
            // --- 1. PUNTO (YAZI BOYUTU) KONTROL ÇUBUĞU (Yalnızca üst çubukta yoksa göster) ---
            if (externalFontOffset == null && selectedChatTarget == null && !(activeTab == 0 && selectedAnnouncement != null)) {
                CommunicationPuntoBar(
                    fontOffset = fontOffset,
                    isDarkTheme = isDarkTheme,
                    onDecrease = {
                        if (fontOffset > -2) updateFontOffset(fontOffset - 2)
                    },
                    onIncrease = {
                        if (fontOffset < 6) updateFontOffset(fontOffset + 2)
                    }
                )
            }

            // --- 2. İÇERİK: DUYURULAR VEYA MESAJLAR ---
            if (selectedChatTarget != null) {
                val (chatStudent, chatParent) = selectedChatTarget!!
                val parentsCount = chatStudent.allLinkedParents.size
                val allScheduledMessages = remember(chatMessages) {
                    ChatFeatureHelper.sortScheduledMessagesChronologically(
                        chatMessages.filter { it.isFromTeacher }
                    )
                }
                // Veli ile Bireysel Sohbet Ekranı (WhatsApp Stili)
                OneOnOneChatView(
                    student = chatStudent,
                    parentAccount = chatParent,
                    teacherName = classRoom.teacherName,
                    messages = chatMessages.filter {
                        it.studentId == chatStudent.id &&
                            (parentsCount <= 1 || it.parentEmail.isBlank() || chatParent.email.isBlank() || it.parentEmail.trim().equals(chatParent.email.trim(), ignoreCase = true))
                    },
                    allScheduledMessages = allScheduledMessages,
                    isDarkTheme = isDarkTheme,
                    fontOffset = fontOffset,
                    onFontOffsetChange = { next ->
                        updateFontOffset(next)
                    },
                    onBack = {
                        selectedChatTarget = null
                        onActiveChatStudentChange(null)
                    },
                    onMarkAsRead = {
                        onMarkChatAsRead(chatStudent.id, chatParent.email)
                    },
                    onSendMessage = { text, replyTo, scheduledFor ->
                        onSendMessage(chatStudent.id, text, true, chatParent.email, chatParent.name, replyTo, scheduledFor)
                    },
                    onToggleReaction = onToggleChatReaction,
                    onDeliverScheduledNow = onDeliverScheduledMessageNow,
                    onUpdateScheduledMessage = onUpdateScheduledMessage,
                    onCancelScheduledMessage = onCancelScheduledMessage,
                    onSimulateParentReply = { text ->
                        onSimulateParentReply(chatStudent.id, text)
                    },
                    onDeleteMessagesForMe = onDeleteMessagesForMe,
                    onDeleteMessagesForEveryone = onDeleteMessagesForEveryone,
                    onClearChatHistoryForMe = {
                        onClearChatHistoryForMe(chatStudent.id, chatParent.email)
                    },
                    onPermanentlyClearThisChat = {
                        onPermanentlyClearChats(setOf(chatStudent.id), false)
                    }
                )
            } else if (activeTab == 0) {
                if (selectedAnnouncement != null) {
                    AnnouncementDetailView(
                        announcement = selectedAnnouncement,
                        classRoom = classRoom,
                        students = students,
                        isDarkTheme = isDarkTheme,
                        fontOffset = fontOffset,
                        onBack = { selectedAnnouncementId = null },
                        onEditClick = {
                            editingAnnouncement = selectedAnnouncement
                            isCreateOrEditDialogOpen = true
                        },
                        onDeleteClick = { announcementToDelete = selectedAnnouncement },
                        onReportClick = { reportAnnouncement = selectedAnnouncement },
                        onVotePollOption = onVotePollOption
                    )
                } else {
                    // DUYURULAR SATIR LİSTESİ GÖRÜNÜMÜ
                    AnnouncementsListView(
                        students = students,
                        announcements = announcements,
                        isDarkTheme = isDarkTheme,
                        fontOffset = fontOffset,
                        hasMoreOlderAnnouncements = hasMoreOlderAnnouncements,
                        isLoadingOlderAnnouncements = isLoadingOlderAnnouncements,
                        onLoadOlderAnnouncements = onLoadOlderAnnouncements,
                        onNewAnnouncementClick = {
                            editingAnnouncement = null
                            prefillAnnouncementTitle = ""
                            prefillAnnouncementContent = ""
                            isCreateOrEditDialogOpen = true
                        },
                        onWeeklySummaryClick = {
                            weeklySummaryPreview = com.example.util.WeeklyClassroomSummaryHelper.buildFromLocalCaches(
                                context = context,
                                classRoom = classRoom,
                                students = students
                            )
                        },
                        onAnnouncementClick = { ann ->
                            selectedAnnouncementId = ann.id
                        }
                    )
                }
            } else {
                // VELİ MESAJLARI LİSTESİ (Öğrenci & Bağlı Veli Hesapları)
                ParentMessagesListView(
                    students = students,
                    chatMessages = chatMessages,
                    isDarkTheme = isDarkTheme,
                    fontOffset = fontOffset,
                    onOpenBulkMessage = { isBulkMessageDialogOpen = true },
                    onOpenBulkClearChats = { isBulkClearChatsDialogOpen = true },
                    onSelectParentChat = { student, parentAccount ->
                        selectedChatTarget = Pair(student, parentAccount)
                        onActiveChatStudentChange(student.id)
                        onMarkChatAsRead(student.id, parentAccount.email)
                    }
                )
            }
        }
    }

    // --- MODAL DİYALOGLAR ---

    // 1. Yeni Duyuru / Duyuru Düzenle Modal
    if (isCreateOrEditDialogOpen) {
        CreateOrEditAnnouncementDialog(
            classRoom = classRoom,
            students = students,
            announcementToEdit = editingAnnouncement,
            initialTitle = prefillAnnouncementTitle,
            initialContent = prefillAnnouncementContent,
            isDarkTheme = isDarkTheme,
            fontOffset = fontOffset,
            onFontOffsetChange = { next ->
                updateFontOffset(next)
            },
            onDismiss = {
                isCreateOrEditDialogOpen = false
                prefillAnnouncementTitle = ""
                prefillAnnouncementContent = ""
            },
            onSave = { targetType, targetStudentIds, targetStudentNames, title, content, poll ->
                if (editingAnnouncement != null) {
                    onEditAnnouncement(
                        editingAnnouncement!!.id,
                        title,
                        content,
                        poll,
                        targetType,
                        targetStudentIds,
                        targetStudentNames
                    )
                } else {
                    val allParentNames = AnnouncementIdentityHelper.formatExpectedRecipientsForAnnouncement(
                        targetType = targetType,
                        targetStudentIds = targetStudentIds,
                        allStudents = students
                    )

                    val newAnn = Announcement(
                        id = UUID.randomUUID().toString(),
                        classId = classRoom.id,
                        title = title,
                        content = content,
                        targetType = targetType,
                        targetStudentIds = targetStudentIds,
                        targetStudentNames = targetStudentNames,
                        poll = poll,
                        createdAt = System.currentTimeMillis(),
                        updatedAt = System.currentTimeMillis(),
                        isEdited = false,
                        deliveredToParentNames = allParentNames,
                        readReceipts = emptyMap()
                    )
                    onSaveAnnouncement(newAnn)
                }
                isCreateOrEditDialogOpen = false
                prefillAnnouncementTitle = ""
                prefillAnnouncementContent = ""
            }
        )
    }

    // 1b. Tek Dokunuşla Haftalık Sınıf Özeti (Veli Bülteni) Önizleme & Yayınlama Modalı
    LaunchedEffect(weeklySummaryPreview != null, classRoom.id) {
        if (weeklySummaryPreview == null) {
            isSyncingWeeklySummary = false
            return@LaunchedEffect
        }
        val missingQuizIds = com.example.util.WeeklyClassroomSummaryHelper.findWeeklyQuizIdsNeedingCloudSync(
            context = context,
            classId = classRoom.id
        )
        if (missingQuizIds.isEmpty()) return@LaunchedEffect
        isSyncingWeeklySummary = true
        try {
            var fetchedAny = false
            missingQuizIds.forEach { qId ->
                val res = com.example.util.DailyQuizPersistenceHelper.fetchSubmissionsForQuizFromCloud(
                    context = context,
                    classId = classRoom.id,
                    quizId = qId,
                    force = false
                )
                if (res.isSuccess) fetchedAny = true
            }
            if (fetchedAny && weeklySummaryPreview != null) {
                weeklySummaryPreview = com.example.util.WeeklyClassroomSummaryHelper.buildFromLocalCaches(
                    context = context,
                    classRoom = classRoom,
                    students = students
                )
            }
        } finally {
            isSyncingWeeklySummary = false
        }
    }

    weeklySummaryPreview?.let { summary ->
        com.example.ui.components.WeeklyClassroomSummaryDialog(
            summary = summary,
            isDarkTheme = isDarkTheme,
            isSyncingWeeklyQuizzes = isSyncingWeeklySummary,
            onDismiss = { weeklySummaryPreview = null },
            onEditBeforePublish = { draftTitle, draftBody ->
                weeklySummaryPreview = null
                editingAnnouncement = null
                prefillAnnouncementTitle = draftTitle
                prefillAnnouncementContent = draftBody
                isCreateOrEditDialogOpen = true
            },
            onPublishImmediately = { draftTitle, draftBody ->
                val allParentNames = AnnouncementIdentityHelper.formatExpectedRecipientsForAnnouncement(
                    targetType = AnnouncementTargetType.ALL_CLASS,
                    targetStudentIds = emptyList(),
                    allStudents = students
                )
                val bulletinAnn = Announcement(
                    id = UUID.randomUUID().toString(),
                    classId = classRoom.id,
                    title = draftTitle,
                    content = draftBody,
                    targetType = AnnouncementTargetType.ALL_CLASS,
                    targetStudentIds = emptyList(),
                    targetStudentNames = emptyList(),
                    poll = null,
                    createdAt = System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis(),
                    isEdited = false,
                    deliveredToParentNames = allParentNames,
                    readReceipts = emptyMap()
                )
                onSaveAnnouncement(bulletinAnn)
                weeklySummaryPreview = null
                android.widget.Toast.makeText(
                    context,
                    "✨ Haftalık sınıf özeti duyuru olarak yayınlandı!",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }
        )
    }

    // 2. Okunma & Teslim Raporu Modalı (WhatsApp Tarzı)
    reportAnnouncement?.let { ann ->
        AnnouncementReadReportDialog(
            announcement = ann,
            students = students,
            isDarkTheme = isDarkTheme,
            onDismiss = { reportAnnouncement = null }
        )
    }

    // 2.5 Öğretmen Çoklu / Toplu Kalıcı Mesaj Temizleme Modalı
    if (isBulkClearChatsDialogOpen) {
        TeacherBulkClearChatsDialog(
            students = students,
            chatMessages = chatMessages,
            isDarkTheme = isDarkTheme,
            onDismiss = { isBulkClearChatsDialogOpen = false },
            onConfirmClearSelected = { selectedIds ->
                isBulkClearChatsDialogOpen = false
                onPermanentlyClearChats(selectedIds, false)
            },
            onConfirmClearAll = {
                isBulkClearChatsDialogOpen = false
                onPermanentlyClearChats(emptySet(), true)
            }
        )
    }

    // 3. Duyuru Silme Onayı
    announcementToDelete?.let { ann ->
        Dialog(
            onDismissRequest = { announcementToDelete = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = CommDesignTokens.dialogSurface(isDarkTheme),
                border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                shadowElevation = 14.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp)
                    .widthIn(max = 400.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    CommGradientDialogHeader(
                        title = "Duyuruyu Sil",
                        icon = Icons.Default.Delete,
                        gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                        onDismiss = { announcementToDelete = null }
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "'${ann.title}' başlıklı duyuru kalıcı olarak silinecek.",
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = CommDesignTokens.primaryText(isDarkTheme)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { announcementToDelete = null },
                                shape = RoundedCornerShape(13.dp),
                                border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Vazgeç", fontWeight = FontWeight.Bold)
                            }
                            CommGradientActionButton(
                                text = "Sil",
                                icon = Icons.Default.Delete,
                                gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                                onClick = {
                                    onDeleteAnnouncement(ann.id)
                                    announcementToDelete = null
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }

    // 4. Toplu Veli Mesajı Modalı
    if (isBulkMessageDialogOpen) {
        val scheduledTeacherMessages = remember(chatMessages) {
            ChatFeatureHelper.sortScheduledMessagesChronologically(
                chatMessages.filter { it.isFromTeacher }
            )
        }
        BulkMessageDialog(
            students = students,
            scheduledMessages = scheduledTeacherMessages,
            isDarkTheme = isDarkTheme,
            onDismiss = { isBulkMessageDialogOpen = false },
            onSendBulk = { recipients, text, scheduledFor ->
                onSendBulkMessage(recipients, text, scheduledFor)
                isBulkMessageDialogOpen = false
            },
            onUpdateScheduledMessage = onUpdateScheduledMessage,
            onDeleteScheduledMessage = onCancelScheduledMessage,
            onDeliverScheduledNow = onDeliverScheduledMessageNow
        )
    }
}

// =========================================================================
// 1. DUYURULAR LİSTESİ BÖLÜMÜ
// =========================================================================

@Composable
private fun AnnouncementsListView(
    students: List<Student>,
    announcements: List<Announcement>,
    isDarkTheme: Boolean,
    fontOffset: Int,
    hasMoreOlderAnnouncements: Boolean = false,
    isLoadingOlderAnnouncements: Boolean = false,
    onLoadOlderAnnouncements: () -> Unit = {},
    onNewAnnouncementClick: () -> Unit,
    onWeeklySummaryClick: () -> Unit = {},
    onAnnouncementClick: (Announcement) -> Unit
) {
    var selectedFilter by remember { mutableStateOf("Tümü") }
    val allClassCount = remember(announcements) {
        announcements.count { it.targetType == AnnouncementTargetType.ALL_CLASS }
    }
    val specificCount = remember(announcements) {
        announcements.count { it.targetType == AnnouncementTargetType.SPECIFIC_STUDENTS }
    }
    val pollCount = remember(announcements) {
        announcements.count { it.poll != null }
    }

    val filteredList = remember(announcements, selectedFilter) {
        announcements.filter { ann ->
            when (selectedFilter) {
                "Tüm Sınıf" -> ann.targetType == AnnouncementTargetType.ALL_CLASS
                "Özel" -> ann.targetType == AnnouncementTargetType.SPECIFIC_STUDENTS
                "Anketli" -> ann.poll != null
                else -> true
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Canlı Gradient Duyuru Stüdyosu Kartı (Sade, Şık, Gösterişli)
        item(key = "announcements_hero") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Transparent,
                shadowElevation = if (isDarkTheme) 2.dp else 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CommDesignTokens.heroGradient(isDarkTheme))
                        .drawBehind {
                            drawCircle(
                                color = Color(0xFF22D3EE).copy(alpha = 0.14f),
                                radius = size.height * 0.85f,
                                center = Offset(size.width * 0.94f, size.height * 0.12f)
                            )
                            drawCircle(
                                color = Color(0xFFF59E0B).copy(alpha = 0.10f),
                                radius = size.height * 0.65f,
                                center = Offset(size.width * 0.06f, size.height * 1.1f)
                            )
                        }
                        .padding(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(13.dp),
                                    color = Color.White.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                                    modifier = Modifier.size(42.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Campaign,
                                            contentDescription = null,
                                            tint = Color(0xFF67E8F9),
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Duyurular",
                                        fontSize = 16.5.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "${announcements.size} Duyuru • $pollCount Anket",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFFBAE6FD)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Surface(
                                onClick = onNewAnnouncementClick,
                                shape = RoundedCornerShape(13.dp),
                                color = Color.White,
                                shadowElevation = 3.dp,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_create_announcement")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = "Yeni Duyuru",
                                        tint = CommDesignTokens.OceanNavy,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Yeni Duyuru",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = CommDesignTokens.OceanNavy
                                    )
                                }
                            }
                        }

                        // Tek Dokunuşla Haftalık Sınıf Bülteni (Zarif Cam Şerit)
                        Surface(
                            onClick = onWeeklySummaryClick,
                            shape = RoundedCornerShape(13.dp),
                            color = Color.White.copy(alpha = 0.13f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_weekly_summary_bulletin")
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
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color(0xFFF59E0B).copy(alpha = 0.25f),
                                        modifier = Modifier.size(26.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.AutoAwesome,
                                                contentDescription = null,
                                                tint = Color(0xFFFDE68A),
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Haftalık Sınıf Bülteni",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFF22D3EE).copy(alpha = 0.22f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Hazırla",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFFA5F3FC)
                                        )
                                        Icon(
                                            imageVector = Icons.Default.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = Color(0xFFA5F3FC),
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Canlı Sayaçlı Filtre Çipleri
        item(key = "announcements_filters") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                CommFilterPill(
                    label = "Tümü",
                    count = announcements.size,
                    selected = selectedFilter == "Tümü",
                    isDark = isDarkTheme,
                    onClick = { selectedFilter = "Tümü" }
                )
                CommFilterPill(
                    label = "Tüm Sınıf",
                    count = allClassCount,
                    selected = selectedFilter == "Tüm Sınıf",
                    isDark = isDarkTheme,
                    accentColor = CommDesignTokens.Sky,
                    onClick = { selectedFilter = "Tüm Sınıf" }
                )
                CommFilterPill(
                    label = "Özel",
                    count = specificCount,
                    selected = selectedFilter == "Özel",
                    isDark = isDarkTheme,
                    accentColor = CommDesignTokens.CoralAmber,
                    onClick = { selectedFilter = "Özel" }
                )
                CommFilterPill(
                    label = "Anketli",
                    count = pollCount,
                    selected = selectedFilter == "Anketli",
                    isDark = isDarkTheme,
                    accentColor = CommDesignTokens.Emerald,
                    onClick = { selectedFilter = "Anketli" }
                )
            }
        }

        // 3. Duyuru Kartları
        if (filteredList.isEmpty()) {
            item(key = "announcements_empty") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = CommDesignTokens.cardSurface(isDarkTheme),
                    border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp, horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = CommDesignTokens.Turquoise.copy(alpha = if (isDarkTheme) 0.18f else 0.12f),
                            modifier = Modifier.size(56.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Campaign,
                                    contentDescription = null,
                                    tint = CommDesignTokens.Turquoise,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                        Text(
                            text = "Bu kategoride duyuru yok",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = CommDesignTokens.primaryText(isDarkTheme)
                        )
                    }
                }
            }
        } else {
            items(filteredList, key = { it.id }) { ann ->
                AnnouncementSummaryRowCard(
                    announcement = ann,
                    students = students,
                    isDarkTheme = isDarkTheme,
                    fontOffset = fontOffset,
                    onClick = { onAnnouncementClick(ann) }
                )
            }
        }

        if (hasMoreOlderAnnouncements || isLoadingOlderAnnouncements) {
            item(key = "announcements_load_more") {
                Surface(
                    onClick = { if (!isLoadingOlderAnnouncements) onLoadOlderAnnouncements() },
                    enabled = !isLoadingOlderAnnouncements,
                    shape = RoundedCornerShape(14.dp),
                    color = CommDesignTokens.Turquoise.copy(alpha = if (isDarkTheme) 0.15f else 0.09f),
                    border = BorderStroke(1.dp, CommDesignTokens.Turquoise.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_load_older_announcements")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = if (isDarkTheme) CommDesignTokens.TurquoiseGlow else CommDesignTokens.OceanTeal,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isLoadingOlderAnnouncements) {
                                "Yükleniyor..."
                            } else {
                                "Daha Eski Duyurular (+5)"
                            },
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkTheme) CommDesignTokens.TurquoiseGlow else CommDesignTokens.OceanTeal
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnnouncementSummaryRowCard(
    announcement: Announcement,
    students: List<Student>,
    isDarkTheme: Boolean,
    fontOffset: Int,
    onClick: () -> Unit
) {
    val isAll = announcement.targetType == AnnouncementTargetType.ALL_CLASS
    val hasPoll = announcement.poll != null
    val (readCount, deliveredCount) = remember(announcement, students) {
        AnnouncementIdentityHelper.resolveAnnouncementReadSummary(announcement, students)
    }
    val readRatio = if (deliveredCount > 0) (readCount.toFloat() / deliveredCount).coerceIn(0f, 1f) else 0f

    val accentColor = when {
        hasPoll -> CommDesignTokens.EmeraldBright
        isAll -> CommDesignTokens.Sky
        else -> CommDesignTokens.AmberGold
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = CommDesignTokens.cardSurface(isDarkTheme),
        border = BorderStroke(
            1.dp,
            if (isDarkTheme) accentColor.copy(alpha = 0.28f) else accentColor.copy(alpha = 0.24f)
        ),
        shadowElevation = if (isDarkTheme) 0.dp else 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("announcement_row_${announcement.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 78.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Sol Canlı Renk Şeridi
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(52.dp)
                    .clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                    .background(accentColor)
            )

            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 11.dp, end = 10.dp, top = 11.dp, bottom = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Sol Tür İkonu
                Surface(
                    shape = RoundedCornerShape(13.dp),
                    color = accentColor.copy(alpha = if (isDarkTheme) 0.20f else 0.12f),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.32f)),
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

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Üst Etiketler + Tarih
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
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (isAll) {
                                    CommDesignTokens.Sky.copy(alpha = if (isDarkTheme) 0.24f else 0.12f)
                                } else {
                                    CommDesignTokens.CoralAmber.copy(alpha = if (isDarkTheme) 0.24f else 0.13f)
                                }
                            ) {
                                Text(
                                    text = if (isAll) "Tüm Sınıf" else "Özel (${announcement.targetStudentNames.size})",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isAll) {
                                        if (isDarkTheme) CommDesignTokens.SkyBright else CommDesignTokens.Sky
                                    } else {
                                        if (isDarkTheme) Color(0xFFFBBF24) else CommDesignTokens.CoralAmber
                                    },
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }

                            if (hasPoll) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = CommDesignTokens.EmeraldBright.copy(alpha = if (isDarkTheme) 0.24f else 0.13f)
                                ) {
                                    Text(
                                        text = "Anket",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDarkTheme) Color(0xFF34D399) else CommDesignTokens.Emerald,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            if (announcement.isEdited) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Düzenlendi",
                                    tint = CommDesignTokens.CoralAmber,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = CommunicationPersistenceHelper.formatDateTime(announcement.createdAt),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = CommDesignTokens.mutedText(isDarkTheme),
                            maxLines = 1
                        )
                    }

                    // Başlık
                    Text(
                        text = announcement.title,
                        fontSize = (14.5 + (fontOffset / 2)).sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = CommDesignTokens.primaryText(isDarkTheme),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = (19 + (fontOffset / 2)).sp
                    )

                    // Alt Etkileşim Satırı: Okunma Mikro Çubuğu + Oy Rozeti
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DoneAll,
                                contentDescription = null,
                                tint = if (readCount > 0) CommDesignTokens.Sky else CommDesignTokens.mutedText(isDarkTheme),
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "$readCount/$deliveredCount",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = CommDesignTokens.secondaryText(isDarkTheme)
                            )
                            Box(
                                modifier = Modifier
                                    .width(34.dp)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(
                                        if (isDarkTheme) Color.White.copy(alpha = 0.10f) else Color(0xFFE2E8F0)
                                    )
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(readRatio)
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (readRatio >= 0.8f) CommDesignTokens.EmeraldBright else CommDesignTokens.Sky)
                                )
                            }
                        }

                        announcement.poll?.let { poll ->
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = CommDesignTokens.EmeraldBright.copy(alpha = if (isDarkTheme) 0.18f else 0.11f)
                            ) {
                                Text(
                                    text = "${poll.totalVotes} Oy",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDarkTheme) Color(0xFF34D399) else CommDesignTokens.Emerald,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }

                        if (!isAll && announcement.targetStudentNames.isNotEmpty()) {
                            val suffix = if (announcement.targetStudentNames.size > 1) {
                                " +${announcement.targetStudentNames.size - 1}"
                            } else ""
                            Text(
                                text = "${announcement.targetStudentNames.first()}$suffix",
                                fontSize = 10.sp,
                                color = CommDesignTokens.mutedText(isDarkTheme),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                    }
                }

                Icon(
                    imageVector = Icons.Default.KeyboardArrowRight,
                    contentDescription = "Duyuru Detayını Aç",
                    tint = accentColor.copy(alpha = 0.75f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun AnnouncementDetailView(
    announcement: Announcement,
    classRoom: ClassRoom,
    students: List<Student>,
    isDarkTheme: Boolean,
    fontOffset: Int,
    onBack: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onReportClick: () -> Unit,
    onVotePollOption: (String, String, String) -> Unit
) {
    val context = LocalContext.current
    val (readCount, deliveredCount) = remember(announcement, students) {
        AnnouncementIdentityHelper.resolveAnnouncementReadSummary(announcement, students)
    }
    Column(modifier = Modifier.fillMaxSize()) {
        // Temiz Modern Detay Üst Barı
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
                        modifier = Modifier.testTag("btn_back_announcement_list")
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
                        fontWeight = FontWeight.ExtraBold,
                        color = CommDesignTokens.primaryText(isDarkTheme),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    onClick = onReportClick,
                    shape = RoundedCornerShape(12.dp),
                    color = CommDesignTokens.Sky.copy(alpha = if (isDarkTheme) 0.22f else 0.11f),
                    border = BorderStroke(1.dp, CommDesignTokens.Sky.copy(alpha = 0.40f)),
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .heightIn(min = 48.dp)
                        .testTag("btn_announcement_report_top")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Visibility,
                            contentDescription = "Okunma Raporu",
                            tint = if (isDarkTheme) CommDesignTokens.SkyBright else CommDesignTokens.Sky,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Rapor • $readCount/$deliveredCount",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkTheme) CommDesignTokens.SkyBright else CommDesignTokens.Sky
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
                .padding(bottom = 110.dp)
        ) {
            AnnouncementItemCard(
                announcement = announcement,
                classRoom = classRoom,
                students = students,
                isDarkTheme = isDarkTheme,
                fontOffset = fontOffset,
                onEditClick = onEditClick,
                onDeleteClick = onDeleteClick,
                onShareWhatsApp = {
                    val shareText = CommunicationPersistenceHelper.generateAnnouncementWhatsAppShareText(
                        announcement = announcement,
                        className = "${classRoom.gradeLevel}/${classRoom.section} Sınıfı",
                        teacherName = classRoom.teacherName
                    )
                    CommunicationPersistenceHelper.shareText(
                        context = context,
                        text = shareText,
                        title = "Duyuruyu WhatsApp ile Paylaş"
                    )
                },
                onVotePollOption = { optionId ->
                    onVotePollOption(announcement.id, optionId, "Öğretmen (Test)")
                }
            )
        }
    }
}

@Composable
private fun AnnouncementItemCard(
    announcement: Announcement,
    classRoom: ClassRoom,
    students: List<Student>,
    isDarkTheme: Boolean,
    fontOffset: Int,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onShareWhatsApp: () -> Unit,
    onVotePollOption: (String) -> Unit
) {
    val (_, resolvedDeliveredCount) = remember(announcement, students) {
        AnnouncementIdentityHelper.resolveAnnouncementReadSummary(announcement, students)
    }
    val isAll = announcement.targetType == AnnouncementTargetType.ALL_CLASS
    val topAccentGradient = if (isAll) {
        CommDesignTokens.primaryActionGradient(isDarkTheme)
    } else {
        CommDesignTokens.amberGradient(isDarkTheme)
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CommDesignTokens.cardSurface(isDarkTheme),
        border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
        shadowElevation = if (isDarkTheme) 0.dp else 3.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Canlı Üst Vurgu Şeridi
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(topAccentGradient)
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                // 1. Hedef Rozeti + Tarih
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isAll) {
                                CommDesignTokens.Sky.copy(alpha = if (isDarkTheme) 0.24f else 0.12f)
                            } else {
                                CommDesignTokens.CoralAmber.copy(alpha = if (isDarkTheme) 0.24f else 0.13f)
                            },
                            border = BorderStroke(
                                0.8.dp,
                                if (isAll) CommDesignTokens.Sky.copy(alpha = 0.45f) else CommDesignTokens.AmberGold.copy(alpha = 0.55f)
                            )
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = if (isAll) Icons.Default.Group else Icons.Default.Person,
                                    contentDescription = null,
                                    tint = if (isAll) {
                                        if (isDarkTheme) CommDesignTokens.SkyBright else CommDesignTokens.Sky
                                    } else {
                                        if (isDarkTheme) Color(0xFFFBBF24) else CommDesignTokens.CoralAmber
                                    },
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (isAll) "Tüm Sınıf ($resolvedDeliveredCount Veli)" else "Özel (${announcement.targetStudentNames.size} Öğrenci)",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isAll) {
                                        if (isDarkTheme) CommDesignTokens.SkyBright else CommDesignTokens.Sky
                                    } else {
                                        if (isDarkTheme) Color(0xFFFBBF24) else CommDesignTokens.CoralAmber
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Text(
                        text = CommunicationPersistenceHelper.formatDateTime(announcement.createdAt),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = CommDesignTokens.mutedText(isDarkTheme),
                        maxLines = 1,
                        softWrap = false
                    )
                }

                if (announcement.isEdited) {
                    Spacer(modifier = Modifier.height(7.dp))
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = CommDesignTokens.CoralAmber.copy(alpha = if (isDarkTheme) 0.22f else 0.11f),
                        border = BorderStroke(0.8.dp, CommDesignTokens.CoralAmber.copy(alpha = 0.45f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                tint = CommDesignTokens.CoralAmber,
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Düzenlendi",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkTheme) Color(0xFFFDBA74) else CommDesignTokens.CoralAmber
                            )
                        }
                    }
                }

                if (!isAll && announcement.targetStudentNames.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(7.dp))
                    Text(
                        text = announcement.targetStudentNames.joinToString(", "),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isDarkTheme) Color(0xFFFDE68A) else CommDesignTokens.CoralAmber
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // 2. Duyuru Başlığı
                Text(
                    text = announcement.title,
                    fontSize = (16 + fontOffset).sp,
                    fontWeight = FontWeight.Black,
                    color = CommDesignTokens.primaryText(isDarkTheme),
                    lineHeight = (22 + fontOffset).sp
                )

                Spacer(modifier = Modifier.height(8.dp))

                // 3. Duyuru Metni
                Text(
                    text = announcement.content,
                    fontSize = (13.5 + fontOffset).sp,
                    color = CommDesignTokens.secondaryText(isDarkTheme),
                    lineHeight = (20 + fontOffset).sp
                )

                // 4. Anket Bölümü
                announcement.poll?.let { poll ->
                    Spacer(modifier = Modifier.height(14.dp))
                    PollCardComponent(
                        poll = poll,
                        students = students,
                        totalDelivered = resolvedDeliveredCount,
                        isDarkTheme = isDarkTheme,
                        fontOffset = fontOffset,
                        onVote = onVotePollOption
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = CommDesignTokens.cardBorder(isDarkTheme).copy(alpha = 0.7f))
                Spacer(modifier = Modifier.height(10.dp))

                // 5. Şık Aksiyon Satırı: WhatsApp + İkon Düzenle / Sil (48dp erişilebilir)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    CommGradientActionButton(
                        text = "WhatsApp'ta Paylaş",
                        icon = Icons.Default.Share,
                        gradient = Brush.horizontalGradient(listOf(Color(0xFF16A34A), Color(0xFF10B981))),
                        onClick = onShareWhatsApp,
                        modifier = Modifier.testTag("btn_share_announcement_whatsapp")
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        CommIconActionButton(
                            icon = Icons.Default.Edit,
                            contentDescription = "Duyuruyu Düzenle",
                            onClick = onEditClick,
                            tint = if (isDarkTheme) CommDesignTokens.TurquoiseGlow else CommDesignTokens.OceanTeal,
                            containerColor = CommDesignTokens.Turquoise.copy(alpha = if (isDarkTheme) 0.18f else 0.12f),
                            borderColor = CommDesignTokens.Turquoise.copy(alpha = 0.35f)
                        )
                        CommIconActionButton(
                            icon = Icons.Default.Delete,
                            contentDescription = "Duyuruyu Sil",
                            onClick = onDeleteClick,
                            tint = CommDesignTokens.Rose,
                            containerColor = CommDesignTokens.Rose.copy(alpha = if (isDarkTheme) 0.18f else 0.10f),
                            borderColor = CommDesignTokens.Rose.copy(alpha = 0.35f)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Canlı Anket Bileşeni (Zengin Dolgulu Yüzde Çubukları + Oy Veren Veli Listesi)
 */
@Composable
private fun PollCardComponent(
    poll: AnnouncementPoll,
    students: List<Student>,
    totalDelivered: Int,
    isDarkTheme: Boolean,
    fontOffset: Int,
    onVote: (String) -> Unit
) {
    var expandedOptionId by remember { mutableStateOf<String?>(null) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isDarkTheme) Color(0xFF0B2420) else Color(0xFFF0FDF9),
        border = BorderStroke(1.dp, CommDesignTokens.EmeraldBright.copy(alpha = if (isDarkTheme) 0.42f else 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = CommDesignTokens.EmeraldBright.copy(alpha = 0.20f),
                        modifier = Modifier.size(28.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Poll,
                                contentDescription = null,
                                tint = CommDesignTokens.EmeraldBright,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = "ANKET",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.8.sp,
                        color = if (isDarkTheme) Color(0xFF34D399) else CommDesignTokens.Emerald
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = CommDesignTokens.EmeraldBright.copy(alpha = if (isDarkTheme) 0.22f else 0.14f)
                ) {
                    Text(
                        text = "${poll.totalVotes} / $totalDelivered Oy",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDarkTheme) Color(0xFF6EE7B7) else CommDesignTokens.Emerald,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = poll.question,
                fontSize = (13.5 + fontOffset).sp,
                fontWeight = FontWeight.ExtraBold,
                color = CommDesignTokens.primaryText(isDarkTheme)
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                poll.options.forEach { option ->
                    val ratio = if (poll.totalVotes > 0) (option.voteCount.toFloat() / poll.totalVotes).coerceIn(0f, 1f) else 0f
                    val percent = (ratio * 100f).toInt()
                    val isExpanded = expandedOptionId == option.id
                    val hasVoters = option.voterParentNames.isNotEmpty()

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Surface(
                            onClick = {
                                if (hasVoters) {
                                    expandedOptionId = if (isExpanded) null else option.id
                                }
                            },
                            enabled = hasVoters,
                            shape = RoundedCornerShape(12.dp),
                            color = if (isDarkTheme) Color(0xFF102A33) else Color.White,
                            border = BorderStroke(
                                1.dp,
                                if (isExpanded) CommDesignTokens.EmeraldBright else CommDesignTokens.cardBorder(isDarkTheme)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                // Arka Plan Dolgulu Oy Yüzdesi
                                if (ratio > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .matchParentSize()
                                            .fillMaxWidth(ratio)
                                            .background(
                                                Brush.horizontalGradient(
                                                    listOf(
                                                        CommDesignTokens.EmeraldBright.copy(alpha = if (isDarkTheme) 0.28f else 0.16f),
                                                        CommDesignTokens.Turquoise.copy(alpha = if (isDarkTheme) 0.14f else 0.08f)
                                                    )
                                                )
                                            )
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = option.text,
                                        fontSize = (12.5 + fontOffset).sp,
                                        fontWeight = FontWeight.Bold,
                                        color = CommDesignTokens.primaryText(isDarkTheme),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "%$percent",
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Black,
                                            color = if (isDarkTheme) Color(0xFF34D399) else CommDesignTokens.Emerald
                                        )
                                        Text(
                                            text = "(${option.voteCount})",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = CommDesignTokens.mutedText(isDarkTheme)
                                        )
                                        if (hasVoters) {
                                            Icon(
                                                imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                                contentDescription = "Oy Verenler",
                                                tint = CommDesignTokens.EmeraldBright,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = isExpanded && hasVoters,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            val resolvedVoters = option.voterParentNames.map { rawVoter ->
                                AnnouncementIdentityHelper.resolveDisplayLabelForTeacher(rawVoter, students)
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isDarkTheme) Color(0xFF0D2030) else Color(0xFFF8FAFC),
                                border = BorderStroke(0.8.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    resolvedVoters.forEach { voterLabel ->
                                        Text(
                                            text = "• $voterLabel",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = CommDesignTokens.primaryText(isDarkTheme)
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

// =========================================================================
// 2. OKUNMA & TESLİM RAPORU DİYALOĞU
// =========================================================================

@Composable
private fun AnnouncementReadReportDialog(
    announcement: Announcement,
    students: List<Student>,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit
) {
    val (resolvedReadCount, resolvedDeliveredCount) = remember(announcement, students) {
        AnnouncementIdentityHelper.resolveAnnouncementReadSummary(announcement, students)
    }
    val unreadCount = (resolvedDeliveredCount - resolvedReadCount).coerceAtLeast(0)
    val readRatio = if (resolvedDeliveredCount > 0) {
        (resolvedReadCount.toFloat() / resolvedDeliveredCount).coerceIn(0f, 1f)
    } else 0f

    val reportRows = remember(announcement, students) {
        AnnouncementIdentityHelper.buildReadReportRows(announcement, students)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = CommDesignTokens.dialogSurface(isDarkTheme),
            border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
            shadowElevation = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp)
                .widthIn(max = 520.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = "Okunma Raporu",
                    subtitle = announcement.title,
                    badgeText = "$resolvedReadCount/$resolvedDeliveredCount",
                    icon = Icons.Default.DoneAll,
                    gradient = CommDesignTokens.heroGradient(isDarkTheme),
                    onDismiss = onDismiss
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Canlı İlerleme & 2 Özet Kutusu
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(13.dp),
                            color = CommDesignTokens.EmeraldBright.copy(alpha = if (isDarkTheme) 0.18f else 0.11f),
                            border = BorderStroke(1.dp, CommDesignTokens.EmeraldBright.copy(alpha = 0.35f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Okuyan",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDarkTheme) Color(0xFF6EE7B7) else CommDesignTokens.Emerald
                                )
                                Text(
                                    text = "$resolvedReadCount",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (isDarkTheme) Color(0xFF34D399) else CommDesignTokens.Emerald
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(13.dp),
                            color = CommDesignTokens.subtleSurface(isDarkTheme),
                            border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Bekleyen",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CommDesignTokens.secondaryText(isDarkTheme)
                                )
                                Text(
                                    text = "$unreadCount",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Black,
                                    color = CommDesignTokens.primaryText(isDarkTheme)
                                )
                            }
                        }
                    }

                    LinearProgressIndicator(
                        progress = { readRatio },
                        color = CommDesignTokens.EmeraldBright,
                        trackColor = if (isDarkTheme) Color.White.copy(alpha = 0.10f) else Color(0xFFE2E8F0),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 340.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(reportRows) { (displayName, isRead, readTimestamp) ->
                            Surface(
                                shape = RoundedCornerShape(11.dp),
                                color = if (isRead) {
                                    CommDesignTokens.EmeraldBright.copy(alpha = if (isDarkTheme) 0.14f else 0.08f)
                                } else {
                                    CommDesignTokens.subtleSurface(isDarkTheme)
                                },
                                border = BorderStroke(
                                    0.9.dp,
                                    if (isRead) CommDesignTokens.EmeraldBright.copy(alpha = 0.35f) else CommDesignTokens.cardBorder(isDarkTheme)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 11.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DoneAll,
                                            contentDescription = null,
                                            tint = if (isRead) CommDesignTokens.Sky else CommDesignTokens.mutedText(isDarkTheme),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = displayName,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = CommDesignTokens.primaryText(isDarkTheme),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (isRead && readTimestamp != null) {
                                            CommunicationPersistenceHelper.formatCompactDateTime(readTimestamp)
                                        } else {
                                            "İletildi"
                                        },
                                        fontSize = 10.5.sp,
                                        fontWeight = if (isRead) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isRead) {
                                            if (isDarkTheme) Color(0xFF34D399) else CommDesignTokens.Emerald
                                        } else {
                                            CommDesignTokens.mutedText(isDarkTheme)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    CommGradientActionButton(
                        text = "Kapat",
                        icon = null,
                        gradient = CommDesignTokens.primaryActionGradient(isDarkTheme),
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

// =========================================================================
// 3. YENİ DUYURU / DUYURU DÜZENLEME MODALI
// =========================================================================

@Composable
private fun CreateOrEditAnnouncementDialog(
    classRoom: ClassRoom,
    students: List<Student>,
    announcementToEdit: Announcement?,
    initialTitle: String = "",
    initialContent: String = "",
    isDarkTheme: Boolean,
    fontOffset: Int,
    onFontOffsetChange: (Int) -> Unit,
    onDismiss: () -> Unit,
    onSave: (AnnouncementTargetType, List<String>, List<String>, String, String, AnnouncementPoll?) -> Unit
) {
    var targetType by remember {
        mutableStateOf(announcementToEdit?.targetType ?: AnnouncementTargetType.ALL_CLASS)
    }

    val selectedStudentIds = remember {
        mutableStateListOf<String>().apply {
            if (announcementToEdit != null) {
                addAll(announcementToEdit.targetStudentIds)
            }
        }
    }

    var title by remember { mutableStateOf(announcementToEdit?.title ?: initialTitle) }
    var content by remember { mutableStateOf(announcementToEdit?.content ?: initialContent) }

    var isPollEnabled by remember { mutableStateOf(announcementToEdit?.poll != null) }
    var pollQuestion by remember { mutableStateOf(announcementToEdit?.poll?.question ?: "") }
    val pollOptions = remember {
        mutableStateListOf<String>().apply {
            if (announcementToEdit?.poll != null) {
                addAll(announcementToEdit.poll.options.map { it.text })
            } else {
                add("Evet, katılacağız")
                add("Hayır, katılamayacağız")
            }
        }
    }

    var isStudentSelectorOpen by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = CommDesignTokens.dialogSurface(isDarkTheme),
            border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
            shadowElevation = 16.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp)
                .widthIn(max = 560.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Canlı Gradient Üst Başlık + Punto Kontrolleri
                CommGradientDialogHeader(
                    title = if (announcementToEdit != null) "Duyuruyu Düzenle" else "Yeni Duyuru",
                    icon = if (announcementToEdit != null) Icons.Default.Edit else Icons.Default.Campaign,
                    gradient = if (announcementToEdit != null) {
                        CommDesignTokens.amberGradient(isDarkTheme)
                    } else {
                        CommDesignTokens.heroGradient(isDarkTheme)
                    },
                    trailingContent = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (fontOffset > -2) Color.White.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.08f))
                                    .clickable(enabled = fontOffset > -2) { onFontOffsetChange(fontOffset - 2) }
                                    .testTag("dialog_font_decrease")
                            ) {
                                Text(
                                    text = "A⁻",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (fontOffset > -2) Color.White else Color.White.copy(alpha = 0.4f)
                                )
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (fontOffset < 6) Color.White.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.08f))
                                    .clickable(enabled = fontOffset < 6) { onFontOffsetChange(fontOffset + 2) }
                                    .testTag("dialog_font_increase")
                            ) {
                                Text(
                                    text = "A⁺",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (fontOffset < 6) Color.White else Color.White.copy(alpha = 0.4f)
                                )
                            }
                        }
                    },
                    onDismiss = onDismiss
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    if (announcementToEdit != null) {
                        Surface(
                            shape = RoundedCornerShape(11.dp),
                            color = CommDesignTokens.CoralAmber.copy(alpha = if (isDarkTheme) 0.20f else 0.10f),
                            border = BorderStroke(0.9.dp, CommDesignTokens.CoralAmber.copy(alpha = 0.42f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Düzenlemede okunma sayaçları sıfırlanır ve velilere yeni bildirim gider.",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isDarkTheme) Color(0xFFFDBA74) else CommDesignTokens.CoralAmber,
                                lineHeight = 15.sp,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // 1. Hedef Kitle Seçimi (Segmented İkonlu)
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(13.dp),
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
                                        val isAllSelected = targetType == AnnouncementTargetType.ALL_CLASS
                                        Surface(
                                            onClick = { targetType = AnnouncementTargetType.ALL_CLASS },
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (isAllSelected) {
                                                if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanNavy
                                            } else Color.Transparent,
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Row(
                                                horizontalArrangement = Arrangement.Center,
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(horizontal = 8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Groups,
                                                    contentDescription = null,
                                                    tint = if (isAllSelected) {
                                                        if (isDarkTheme) BirizNavyDark else Color.White
                                                    } else CommDesignTokens.secondaryText(isDarkTheme),
                                                    modifier = Modifier.size(17.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "Tüm Sınıf",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = if (isAllSelected) {
                                                        if (isDarkTheme) BirizNavyDark else Color.White
                                                    } else CommDesignTokens.secondaryText(isDarkTheme)
                                                )
                                            }
                                        }

                                        Surface(
                                            onClick = { targetType = AnnouncementTargetType.SPECIFIC_STUDENTS },
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (!isAllSelected) CommDesignTokens.CoralAmber else Color.Transparent,
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Row(
                                                horizontalArrangement = Arrangement.Center,
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(horizontal = 8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Person,
                                                    contentDescription = null,
                                                    tint = if (!isAllSelected) Color.White else CommDesignTokens.secondaryText(isDarkTheme),
                                                    modifier = Modifier.size(17.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "Özel (${selectedStudentIds.size})",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = if (!isAllSelected) Color.White else CommDesignTokens.secondaryText(isDarkTheme)
                                                )
                                            }
                                        }
                                    }
                                }

                                if (targetType == AnnouncementTargetType.SPECIFIC_STUDENTS) {
                                    Surface(
                                        onClick = { isStudentSelectorOpen = !isStudentSelectorOpen },
                                        shape = RoundedCornerShape(12.dp),
                                        color = CommDesignTokens.CoralAmber.copy(alpha = if (isDarkTheme) 0.16f else 0.09f),
                                        border = BorderStroke(1.dp, CommDesignTokens.CoralAmber.copy(alpha = 0.42f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = if (selectedStudentIds.isEmpty()) "Öğrenci Seçiniz" else "${selectedStudentIds.size} Öğrenci Seçildi",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isDarkTheme) Color(0xFFFBBF24) else CommDesignTokens.CoralAmber
                                            )
                                            Icon(
                                                imageVector = if (isStudentSelectorOpen) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                                contentDescription = null,
                                                tint = if (isDarkTheme) Color(0xFFFBBF24) else CommDesignTokens.CoralAmber,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    AnimatedVisibility(visible = isStudentSelectorOpen) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(max = 160.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(CommDesignTokens.subtleSurface(isDarkTheme))
                                                .padding(6.dp)
                                        ) {
                                            LazyColumn(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                                items(students) { student ->
                                                    val isChecked = selectedStudentIds.contains(student.id)
                                                    val isKiz = student.gender.equals("Kız", ignoreCase = true)
                                                    Surface(
                                                        onClick = {
                                                            if (isChecked) selectedStudentIds.remove(student.id)
                                                            else selectedStudentIds.add(student.id)
                                                        },
                                                        shape = RoundedCornerShape(10.dp),
                                                        color = if (isChecked) {
                                                            CommDesignTokens.Turquoise.copy(alpha = if (isDarkTheme) 0.22f else 0.12f)
                                                        } else CommDesignTokens.cardSurface(isDarkTheme),
                                                        border = BorderStroke(
                                                            1.dp,
                                                            if (isChecked) CommDesignTokens.Turquoise else CommDesignTokens.cardBorder(isDarkTheme)
                                                        ),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .heightIn(min = 48.dp)
                                                    ) {
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Checkbox(
                                                                checked = isChecked,
                                                                onCheckedChange = { check ->
                                                                    if (check) selectedStudentIds.add(student.id)
                                                                    else selectedStudentIds.remove(student.id)
                                                                },
                                                                colors = CheckboxDefaults.colors(checkedColor = CommDesignTokens.Turquoise),
                                                                modifier = Modifier.size(22.dp)
                                                            )
                                                            Spacer(modifier = Modifier.width(8.dp))
                                                            Surface(
                                                                shape = RoundedCornerShape(6.dp),
                                                                color = if (isKiz) Color(0xFFFCE7F3) else Color(0xFFE0F2FE)
                                                            ) {
                                                                Text(
                                                                    text = student.studentNumber,
                                                                    fontSize = 10.5.sp,
                                                                    fontWeight = FontWeight.ExtraBold,
                                                                    color = if (isKiz) CommDesignTokens.PinkParent else CommDesignTokens.Sky,
                                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                                )
                                                            }
                                                            Spacer(modifier = Modifier.width(8.dp))
                                                            Text(
                                                                text = student.fullName,
                                                                fontSize = 12.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = CommDesignTokens.primaryText(isDarkTheme),
                                                                modifier = Modifier.weight(1f),
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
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

                        // 2. Duyuru Başlığı
                        item {
                            OutlinedTextField(
                                value = title,
                                onValueChange = { title = it },
                                label = { Text("Başlık", fontSize = (12 + (fontOffset / 2)).sp) },
                                placeholder = { Text("Örn: Müze Gezisi & İzin Formları", fontSize = (12 + (fontOffset / 2)).sp) },
                                textStyle = TextStyle(
                                    fontSize = (14 + fontOffset).sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CommDesignTokens.primaryText(isDarkTheme)
                                ),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("input_announcement_title"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CommDesignTokens.Turquoise,
                                    unfocusedBorderColor = CommDesignTokens.cardBorder(isDarkTheme),
                                    focusedLabelColor = CommDesignTokens.Turquoise
                                )
                            )
                        }

                        // 3. Duyuru Metni
                        item {
                            OutlinedTextField(
                                value = content,
                                onValueChange = { content = it },
                                label = { Text("İçerik", fontSize = (12 + (fontOffset / 2)).sp) },
                                placeholder = { Text("Duyuru metnini yazın...", fontSize = (12 + (fontOffset / 2)).sp) },
                                textStyle = TextStyle(
                                    fontSize = (13.5 + fontOffset).sp,
                                    lineHeight = (19 + fontOffset).sp,
                                    color = CommDesignTokens.primaryText(isDarkTheme)
                                ),
                                minLines = 3,
                                maxLines = 6,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("input_announcement_content"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CommDesignTokens.Turquoise,
                                    unfocusedBorderColor = CommDesignTokens.cardBorder(isDarkTheme),
                                    focusedLabelColor = CommDesignTokens.Turquoise
                                )
                            )
                        }

                        // 4. Canlı Anket Ekleme Kartı
                        item {
                            Surface(
                                shape = RoundedCornerShape(15.dp),
                                color = CommDesignTokens.EmeraldBright.copy(alpha = if (isDarkTheme) 0.14f else 0.08f),
                                border = BorderStroke(
                                    1.dp,
                                    CommDesignTokens.EmeraldBright.copy(alpha = if (isPollEnabled) 0.55f else 0.28f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(9.dp),
                                                color = CommDesignTokens.EmeraldBright.copy(alpha = 0.20f),
                                                modifier = Modifier.size(30.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Default.HowToVote,
                                                        contentDescription = null,
                                                        tint = CommDesignTokens.EmeraldBright,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "Anket Ekle",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (isDarkTheme) Color(0xFF34D399) else CommDesignTokens.Emerald
                                            )
                                        }

                                        Switch(
                                            checked = isPollEnabled,
                                            onCheckedChange = { isPollEnabled = it },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = Color.White,
                                                checkedTrackColor = CommDesignTokens.EmeraldBright
                                            )
                                        )
                                    }

                                    AnimatedVisibility(visible = isPollEnabled) {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            OutlinedTextField(
                                                value = pollQuestion,
                                                onValueChange = { pollQuestion = it },
                                                label = { Text("Anket Sorusu", fontSize = (11.5 + (fontOffset / 2)).sp) },
                                                placeholder = { Text("Örn: Geziye katılım durumunuz?", fontSize = (11.5 + (fontOffset / 2)).sp) },
                                                textStyle = TextStyle(
                                                    fontSize = (13 + fontOffset).sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = CommDesignTokens.primaryText(isDarkTheme)
                                                ),
                                                singleLine = true,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.fillMaxWidth(),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = CommDesignTokens.EmeraldBright,
                                                    focusedLabelColor = CommDesignTokens.EmeraldBright
                                                )
                                            )

                                            pollOptions.forEachIndexed { index, opt ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    OutlinedTextField(
                                                        value = opt,
                                                        onValueChange = { pollOptions[index] = it },
                                                        placeholder = { Text("Seçenek ${index + 1}", fontSize = (11.5 + (fontOffset / 2)).sp) },
                                                        textStyle = TextStyle(
                                                            fontSize = (12.5 + fontOffset).sp,
                                                            color = CommDesignTokens.primaryText(isDarkTheme)
                                                        ),
                                                        singleLine = true,
                                                        shape = RoundedCornerShape(11.dp),
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    if (pollOptions.size > 2) {
                                                        IconButton(
                                                            onClick = { pollOptions.removeAt(index) }
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.Close,
                                                                contentDescription = "Seçeneği Sil",
                                                                tint = CommDesignTokens.Rose,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            if (pollOptions.size < 5) {
                                                OutlinedButton(
                                                    onClick = { pollOptions.add("") },
                                                    shape = RoundedCornerShape(11.dp),
                                                    border = BorderStroke(1.dp, CommDesignTokens.EmeraldBright.copy(alpha = 0.5f)),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .heightIn(min = 48.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Add,
                                                        contentDescription = null,
                                                        tint = CommDesignTokens.EmeraldBright,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = "Seçenek Ekle",
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isDarkTheme) Color(0xFF34D399) else CommDesignTokens.Emerald
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    val canPublish = title.isNotBlank() && content.isNotBlank() &&
                        (targetType == AnnouncementTargetType.ALL_CLASS || selectedStudentIds.isNotEmpty())

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(13.dp),
                            border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                            modifier = Modifier
                                .weight(0.85f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = "Vazgeç",
                                fontWeight = FontWeight.Bold,
                                color = CommDesignTokens.secondaryText(isDarkTheme)
                            )
                        }

                        CommGradientActionButton(
                            text = if (announcementToEdit != null) "Kaydet" else "Yayınla",
                            icon = Icons.AutoMirrored.Filled.Send,
                            gradient = if (announcementToEdit != null) {
                                CommDesignTokens.amberGradient(isDarkTheme)
                            } else {
                                CommDesignTokens.emeraldGradient(isDarkTheme)
                            },
                            enabled = canPublish,
                            onClick = {
                                if (!canPublish) return@CommGradientActionButton

                                val targetStudentNames = if (targetType == AnnouncementTargetType.SPECIFIC_STUDENTS) {
                                    students.filter { selectedStudentIds.contains(it.id) }
                                        .map { "${it.studentNumber} ${it.fullName}" }
                                } else emptyList()

                                val poll = if (isPollEnabled && pollQuestion.isNotBlank()) {
                                    val cleanOptionTexts = pollOptions.filter { it.isNotBlank() }
                                    AnnouncementPoll(
                                        id = announcementToEdit?.poll?.id ?: UUID.randomUUID().toString(),
                                        question = pollQuestion,
                                        options = cleanOptionTexts.mapIndexed { idx, optText ->
                                            val existingOpt = announcementToEdit?.poll?.options?.find { it.text == optText }
                                                ?: announcementToEdit?.poll?.options?.getOrNull(idx)
                                            PollOption(
                                                id = existingOpt?.id ?: UUID.randomUUID().toString(),
                                                text = optText,
                                                voterParentNames = existingOpt?.voterParentNames ?: emptyList(),
                                                voterIds = existingOpt?.voterIds ?: emptyList()
                                            )
                                        }
                                    )
                                } else null

                                onSave(
                                    targetType,
                                    selectedStudentIds.toList(),
                                    targetStudentNames,
                                    title.trim(),
                                    content.trim(),
                                    poll
                                )
                            },
                            modifier = Modifier
                                .weight(1.35f)
                                .testTag("btn_save_announcement")
                        )
                    }
                }
            }
        }
    }
}

// =========================================================================
// 4. VELİ MESAJLARI LİSTESİ BÖLÜMÜ (MESAJLAR SEKMESİ)
// =========================================================================

private data class HoveredParentTooltipState(
    val student: Student,
    val parentAccount: LinkedParentAccount,
    val unreadCount: Int,
    val lastMessage: ChatMessage?,
    val anchorRectInWindow: Rect,
    val isPinned: Boolean = false
)

@Composable
private fun ParentMessagesListView(
    students: List<Student>,
    chatMessages: List<ChatMessage>,
    isDarkTheme: Boolean,
    fontOffset: Int,
    onOpenBulkMessage: () -> Unit = {},
    onOpenBulkClearChats: () -> Unit = {},
    onSelectParentChat: (Student, LinkedParentAccount) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    // 0 = Tümü, 1 = Bağlı Veliler (Aktif), 2 = Henüz Bağlanmayanlar (Pasif)
    var selectedFilterIndex by remember { mutableIntStateOf(0) }
    var inactiveStudentForDialog by remember { mutableStateOf<Student?>(null) }

    val listState = rememberLazyListState()
    var rootBoundsInWindow by remember { mutableStateOf(Rect.Zero) }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    var activeTooltip by remember { mutableStateOf<HoveredParentTooltipState?>(null) }
    var isAnchorHovered by remember { mutableStateOf(false) }
    var isBubbleHovered by remember { mutableStateOf(false) }
    var bubbleSize by remember { mutableStateOf(IntSize.Zero) }
    var presenceClockMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(3_000L)
            presenceClockMs = System.currentTimeMillis()
        }
    }

    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            activeTooltip = null
            isAnchorHovered = false
            isBubbleHovered = false
        }
    }

    LaunchedEffect(isAnchorHovered, isBubbleHovered, activeTooltip?.isPinned, activeTooltip?.parentAccount?.email) {
        val current = activeTooltip
        if (current != null && !current.isPinned && !isAnchorHovered && !isBubbleHovered) {
            delay(160)
            if (!isAnchorHovered && !isBubbleHovered) {
                activeTooltip = null
            }
        }
    }

    val activeCount = students.count { it.isParentLinked }
    val inactiveCount = students.count { !it.isParentLinked }

    val allInboxSummaries = remember(students, chatMessages) {
        TeacherMessageInboxHelper.buildSortedInboxItems(
            students = students,
            chatMessages = chatMessages,
            searchQuery = "",
            filterMode = TeacherMessageInboxHelper.InboxFilterMode.ALL
        )
    }
    val unreadStudentsCount = remember(allInboxSummaries) {
        allInboxSummaries.count { it.student.isParentLinked && it.unreadCount > 0 }
    }
    val totalUnreadMessagesCount = remember(allInboxSummaries) {
        allInboxSummaries.sumOf { if (it.student.isParentLinked) it.unreadCount else 0 }
    }

    // 0 = Tümü, 1 = Okunmamış, 2 = Bağlı Veliler, 3 = Bağlı Olmayan
    val activeFilterMode = when (selectedFilterIndex) {
        1 -> TeacherMessageInboxHelper.InboxFilterMode.UNREAD_ONLY
        2 -> TeacherMessageInboxHelper.InboxFilterMode.LINKED_ONLY
        3 -> TeacherMessageInboxHelper.InboxFilterMode.UNLINKED_ONLY
        else -> TeacherMessageInboxHelper.InboxFilterMode.ALL
    }

    val sortedInboxItems = remember(students, chatMessages, searchQuery, activeFilterMode) {
        TeacherMessageInboxHelper.buildSortedInboxItems(
            students = students,
            chatMessages = chatMessages,
            searchQuery = searchQuery,
            filterMode = activeFilterMode
        )
    }

    val unreadItems = remember(sortedInboxItems) {
        sortedInboxItems.filter { it.student.isParentLinked && it.unreadCount > 0 }
    }
    val regularItems = remember(sortedInboxItems) {
        sortedInboxItems.filterNot { it.student.isParentLinked && it.unreadCount > 0 }
    }

    val linkedRecipientCount = remember(students) {
        BulkMessageHelper.collectAllLinkedRecipients(students).size
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                rootBoundsInWindow = coords.boundsInWindow()
                rootSize = coords.size
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // Tek Satırda: Arama Kutusu + Canlı Toplu Mesaj + İkon Temizle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = "Öğrenci veya veli ara...",
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = CommDesignTokens.mutedText(isDarkTheme)
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Ara",
                            tint = if (isDarkTheme) CommDesignTokens.TurquoiseGlow else CommDesignTokens.OceanTeal,
                            modifier = Modifier.size(19.dp)
                        )
                    },
                    trailingIcon = if (searchQuery.isNotBlank()) {
                        {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Aramayı temizle",
                                    tint = CommDesignTokens.mutedText(isDarkTheme),
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    } else null,
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .testTag("input_search_parent_messages"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = if (isDarkTheme) CommDesignTokens.TurquoiseGlow else CommDesignTokens.OceanTeal,
                        unfocusedBorderColor = CommDesignTokens.cardBorder(isDarkTheme),
                        focusedContainerColor = CommDesignTokens.cardSurface(isDarkTheme),
                        unfocusedContainerColor = CommDesignTokens.cardSurface(isDarkTheme)
                    ),
                    shape = RoundedCornerShape(14.dp)
                )

                Surface(
                    onClick = onOpenBulkMessage,
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Transparent,
                    shadowElevation = 3.dp,
                    modifier = Modifier
                        .heightIn(min = 50.dp)
                        .testTag("btn_open_bulk_message")
                ) {
                    Box(
                        modifier = Modifier
                            .background(
                                brush = CommDesignTokens.emeraldGradient(isDarkTheme),
                                shape = RoundedCornerShape(14.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Groups,
                                contentDescription = "Toplu Mesaj Gönder",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(verticalArrangement = Arrangement.Center) {
                                Text(
                                    text = "Toplu",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 1
                                )
                                Text(
                                    text = "$linkedRecipientCount Veli",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White.copy(alpha = 0.86f),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // İkon Odaklı Kalıcı Mesaj Temizleme Düğmesi (48.dp dokunma alanı)
                CommIconActionButton(
                    icon = Icons.Default.DeleteSweep,
                    contentDescription = "Mesajları Temizle",
                    onClick = onOpenBulkClearChats,
                    tint = if (isDarkTheme) CommDesignTokens.RoseBright else CommDesignTokens.Rose,
                    containerColor = if (isDarkTheme) CommDesignTokens.Rose.copy(alpha = 0.20f) else CommDesignTokens.RoseSoftLight,
                    borderColor = CommDesignTokens.Rose.copy(alpha = if (isDarkTheme) 0.42f else 0.28f),
                    visualSize = 44.dp,
                    iconSize = 21.dp,
                    modifier = Modifier.testTag("btn_open_bulk_clear_chats")
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Zarif Tek Satır 24 Saat Gizlilik Şeridi
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isDarkTheme) CommDesignTokens.Sky.copy(alpha = 0.14f) else CommDesignTokens.SkySoftLight,
                border = BorderStroke(
                    0.8.dp,
                    CommDesignTokens.Sky.copy(alpha = if (isDarkTheme) 0.34f else 0.22f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("banner_teacher_chat_24h_policy")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = if (isDarkTheme) CommDesignTokens.SkyBright else CommDesignTokens.Sky,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Mesajlar 24 saat sonra otomatik silinir",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isDarkTheme) Color(0xFFBAE6FD) else Color(0xFF0369A1),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Canlı Filtre Hapları (Tümü / Okunmamış / Bağlı / Bekleyen)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CommFilterPill(
                    label = "Tümü",
                    count = students.size,
                    selected = selectedFilterIndex == 0,
                    isDark = isDarkTheme,
                    onClick = { selectedFilterIndex = 0 },
                    modifier = Modifier.testTag("filter_messages_chip_0")
                )
                CommFilterPill(
                    label = "Okunmamış",
                    count = unreadStudentsCount,
                    selected = selectedFilterIndex == 1,
                    isDark = isDarkTheme,
                    accentColor = CommDesignTokens.Emerald,
                    showLiveDot = unreadStudentsCount > 0,
                    onClick = { selectedFilterIndex = 1 },
                    modifier = Modifier.testTag("filter_messages_chip_1")
                )
                CommFilterPill(
                    label = "Bağlı",
                    count = activeCount,
                    selected = selectedFilterIndex == 2,
                    isDark = isDarkTheme,
                    accentColor = CommDesignTokens.Sky,
                    onClick = { selectedFilterIndex = 2 },
                    modifier = Modifier.testTag("filter_messages_chip_2")
                )
                CommFilterPill(
                    label = "Bekleyen",
                    count = inactiveCount,
                    selected = selectedFilterIndex == 3,
                    isDark = isDarkTheme,
                    accentColor = CommDesignTokens.Amber,
                    onClick = { selectedFilterIndex = 3 },
                    modifier = Modifier.testTag("filter_messages_chip_3")
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Öğrenci & Veli Listesi (Önce okunmamışlar en eskiden yeniye, sonra sınıf sırası)
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (sortedInboxItems.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = CommDesignTokens.cardSurface(isDarkTheme),
                            border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 20.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 28.dp, horizontal = 20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (activeFilterMode == TeacherMessageInboxHelper.InboxFilterMode.UNREAD_ONLY) {
                                        CommDesignTokens.Emerald.copy(alpha = if (isDarkTheme) 0.22f else 0.12f)
                                    } else {
                                        CommDesignTokens.OceanTeal.copy(alpha = if (isDarkTheme) 0.20f else 0.10f)
                                    },
                                    modifier = Modifier.size(50.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (activeFilterMode == TeacherMessageInboxHelper.InboxFilterMode.UNREAD_ONLY) {
                                                Icons.Default.DoneAll
                                            } else {
                                                Icons.Default.Search
                                            },
                                            contentDescription = null,
                                            tint = if (activeFilterMode == TeacherMessageInboxHelper.InboxFilterMode.UNREAD_ONLY) {
                                                CommDesignTokens.EmeraldBright
                                            } else {
                                                CommDesignTokens.OceanTeal
                                            },
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = if (activeFilterMode == TeacherMessageInboxHelper.InboxFilterMode.UNREAD_ONLY) {
                                        "Okunmamış mesaj yok"
                                    } else {
                                        "Eşleşen öğrenci bulunamadı"
                                    },
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = CommDesignTokens.primaryText(isDarkTheme)
                                )
                            }
                        }
                    }
                } else {
                    if (unreadItems.isNotEmpty()) {
                        item(key = "header_unread_queue") {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isDarkTheme) CommDesignTokens.EmeraldSoftDark else CommDesignTokens.EmeraldSoftLight,
                                border = BorderStroke(
                                    1.dp,
                                    CommDesignTokens.EmeraldBright.copy(alpha = if (isDarkTheme) 0.50f else 0.40f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(CommDesignTokens.EmeraldBright)
                                        )
                                        Text(
                                            text = "Okunmamış • ${unreadItems.size} öğrenci • $totalUnreadMessagesCount mesaj",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isDarkTheme) Color(0xFFA7F3D0) else Color(0xFF065F46)
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(7.dp),
                                        color = CommDesignTokens.EmeraldBright.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = "En eski üstte",
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isDarkTheme) Color(0xFF6EE7B7) else CommDesignTokens.Emerald,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }

                        items(unreadItems, key = { "unread_${it.student.id}" }) { summary ->
                            val student = summary.student
                            ActiveStudentChatCard(
                                summary = summary,
                                presenceClockMs = presenceClockMs,
                                isDarkTheme = isDarkTheme,
                                fontOffset = fontOffset,
                                activeTooltipEmail = if (activeTooltip?.student?.id == student.id) {
                                    activeTooltip?.parentAccount?.email
                                } else null,
                                onHoverParentIcon = { parentAccount, unread, lastMsg, hovered, anchorRect ->
                                    if (hovered) {
                                        isAnchorHovered = true
                                        activeTooltip = HoveredParentTooltipState(
                                            student = student,
                                            parentAccount = parentAccount,
                                            unreadCount = unread,
                                            lastMessage = lastMsg,
                                            anchorRectInWindow = anchorRect,
                                            isPinned = false
                                        )
                                    } else {
                                        if (activeTooltip?.student?.id == student.id &&
                                            activeTooltip?.parentAccount?.email.equals(parentAccount.email, ignoreCase = true)
                                        ) {
                                            isAnchorHovered = false
                                        }
                                    }
                                },
                                onPinParentTooltip = { parentAccount, unread, lastMsg, anchorRect ->
                                    isAnchorHovered = true
                                    activeTooltip = HoveredParentTooltipState(
                                        student = student,
                                        parentAccount = parentAccount,
                                        unreadCount = unread,
                                        lastMessage = lastMsg,
                                        anchorRectInWindow = anchorRect,
                                        isPinned = true
                                    )
                                },
                                onClearTooltip = {
                                    isAnchorHovered = false
                                    isBubbleHovered = false
                                    activeTooltip = null
                                },
                                onSelectParent = { parentAccount ->
                                    isAnchorHovered = false
                                    isBubbleHovered = false
                                    activeTooltip = null
                                    onSelectParentChat(student, parentAccount)
                                }
                            )
                        }
                    }

                    if (unreadItems.isNotEmpty() && regularItems.isNotEmpty()) {
                        item(key = "divider_class_list") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HorizontalDivider(
                                    modifier = Modifier.weight(1f),
                                    color = CommDesignTokens.cardBorder(isDarkTheme)
                                )
                                Text(
                                    text = "Sınıf Listesi",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = CommDesignTokens.mutedText(isDarkTheme)
                                )
                                HorizontalDivider(
                                    modifier = Modifier.weight(1f),
                                    color = CommDesignTokens.cardBorder(isDarkTheme)
                                )
                            }
                        }
                    }

                    items(regularItems, key = { it.student.id }) { summary ->
                        val student = summary.student
                        if (!student.isParentLinked) {
                            InactiveStudentRowItem(
                                student = student,
                                isDarkTheme = isDarkTheme,
                                fontOffset = fontOffset,
                                onClick = { inactiveStudentForDialog = student }
                            )
                        } else {
                            ActiveStudentChatCard(
                                summary = summary,
                                presenceClockMs = presenceClockMs,
                                isDarkTheme = isDarkTheme,
                                fontOffset = fontOffset,
                                activeTooltipEmail = if (activeTooltip?.student?.id == student.id) {
                                    activeTooltip?.parentAccount?.email
                                } else null,
                                onHoverParentIcon = { parentAccount, unread, lastMsg, hovered, anchorRect ->
                                    if (hovered) {
                                        isAnchorHovered = true
                                        activeTooltip = HoveredParentTooltipState(
                                            student = student,
                                            parentAccount = parentAccount,
                                            unreadCount = unread,
                                            lastMessage = lastMsg,
                                            anchorRectInWindow = anchorRect,
                                            isPinned = false
                                        )
                                    } else {
                                        if (activeTooltip?.student?.id == student.id &&
                                            activeTooltip?.parentAccount?.email.equals(parentAccount.email, ignoreCase = true)
                                        ) {
                                            isAnchorHovered = false
                                        }
                                    }
                                },
                                onPinParentTooltip = { parentAccount, unread, lastMsg, anchorRect ->
                                    isAnchorHovered = true
                                    activeTooltip = HoveredParentTooltipState(
                                        student = student,
                                        parentAccount = parentAccount,
                                        unreadCount = unread,
                                        lastMessage = lastMsg,
                                        anchorRectInWindow = anchorRect,
                                        isPinned = true
                                    )
                                },
                                onClearTooltip = {
                                    isAnchorHovered = false
                                    isBubbleHovered = false
                                    activeTooltip = null
                                },
                                onSelectParent = { parentAccount ->
                                    isAnchorHovered = false
                                    isBubbleHovered = false
                                    activeTooltip = null
                                    onSelectParentChat(student, parentAccount)
                                }
                            )
                        }
                    }
                }
            }
        }

        // Aynı Pencere İçi Yüzen Veli Bilgi Baloncuğu (Hover veya Uzun Basma İle)
        activeTooltip?.let { tooltip ->
            if (tooltip.isPinned) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(40f)
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) {
                            activeTooltip = null
                            isAnchorHovered = false
                            isBubbleHovered = false
                        }
                )
            }

            val density = LocalDensity.current
            val gapPx = with(density) { 8.dp.roundToPx() }
            val sidePadPx = with(density) { 10.dp.roundToPx() }
            val fallbackWidthPx = with(density) { 248.dp.roundToPx() }
            val fallbackHeightPx = with(density) { 112.dp.roundToPx() }

            val effectiveW = if (bubbleSize.width > 0) bubbleSize.width else fallbackWidthPx
            val effectiveH = if (bubbleSize.height > 0) bubbleSize.height else fallbackHeightPx

            val relRight = (tooltip.anchorRectInWindow.right - rootBoundsInWindow.left).toInt()
            val relTop = (tooltip.anchorRectInWindow.top - rootBoundsInWindow.top).toInt()
            val relBottom = (tooltip.anchorRectInWindow.bottom - rootBoundsInWindow.top).toInt()

            val maxX = (rootSize.width - effectiveW - sidePadPx).coerceAtLeast(sidePadPx)
            val x = (relRight - effectiveW).coerceIn(sidePadPx, maxX)
            val aboveY = relTop - effectiveH - gapPx
            val belowY = relBottom + gapPx
            val maxY = (rootSize.height - effectiveH - sidePadPx).coerceAtLeast(sidePadPx)
            val y = if (aboveY >= sidePadPx) aboveY else belowY.coerceAtMost(maxY)

            ParentHoverInfoBubble(
                tooltip = tooltip,
                presenceClockMs = presenceClockMs,
                isDarkTheme = isDarkTheme,
                modifier = Modifier
                    .zIndex(50f)
                    .offset { IntOffset(x, y) }
                    .onSizeChanged { bubbleSize = it },
                onBubbleHoverChange = { hovered ->
                    isBubbleHovered = hovered
                },
                onClick = {
                    val targetStudent = tooltip.student
                    val targetParent = tooltip.parentAccount
                    isAnchorHovered = false
                    isBubbleHovered = false
                    activeTooltip = null
                    onSelectParentChat(targetStudent, targetParent)
                }
            )
        }
    }

    // Pasif Öğrenci Veli Katılım Kodu Paylaşım Modalı
    if (inactiveStudentForDialog != null) {
        val student = inactiveStudentForDialog!!
        InactiveStudentCodeDialog(
            student = student,
            isDarkTheme = isDarkTheme,
            onDismiss = { inactiveStudentForDialog = null }
        )
    }
}

@Composable
private fun InactiveStudentRowItem(
    student: Student,
    isDarkTheme: Boolean,
    fontOffset: Int,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (isDarkTheme) Color(0xFF0E1B2F) else Color(0xFFF8FAFC),
        border = BorderStroke(1.dp, if (isDarkTheme) Color(0xFF22344D) else Color(0xFFE2E8F0)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Sol durum şeridi (Bekleyen)
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(CommDesignTokens.Amber.copy(alpha = 0.65f))
            )

            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isDarkTheme) Color(0xFF1A2B42) else Color(0xFFE2E8F0),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = student.studentNumber,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF475569)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = student.fullName,
                        fontSize = (13.5 + (fontOffset / 2)).sp,
                        fontWeight = FontWeight.Bold,
                        color = CommDesignTokens.secondaryText(isDarkTheme),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LinkOff,
                            contentDescription = null,
                            tint = CommDesignTokens.Amber,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "Veli bekleniyor",
                            fontSize = (10.5 + (fontOffset / 2)).sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CommDesignTokens.mutedText(isDarkTheme),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Canlı Davet Kodu Rozeti
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = CommDesignTokens.Amber.copy(alpha = if (isDarkTheme) 0.20f else 0.12f),
                    border = BorderStroke(1.dp, CommDesignTokens.Amber.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = null,
                            tint = if (isDarkTheme) CommDesignTokens.AmberGold else CommDesignTokens.CoralAmber,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Kod",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkTheme) CommDesignTokens.AmberGold else CommDesignTokens.CoralAmber
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveStudentChatCard(
    summary: TeacherMessageInboxHelper.StudentInboxSummary,
    presenceClockMs: Long,
    isDarkTheme: Boolean,
    fontOffset: Int,
    activeTooltipEmail: String?,
    onHoverParentIcon: (LinkedParentAccount, Int, ChatMessage?, Boolean, Rect) -> Unit,
    onPinParentTooltip: (LinkedParentAccount, Int, ChatMessage?, Rect) -> Unit,
    onClearTooltip: () -> Unit,
    onSelectParent: (LinkedParentAccount) -> Unit
) {
    val student = summary.student
    val studentMessages = summary.visibleMessages
    val totalUnread = summary.unreadCount
    val visualState = summary.visualState
    val isKiz = student.gender.equals("Kız", ignoreCase = true)
    val parents = student.allLinkedParents
    val latestStudentMessage = summary.latestMessage
    val primaryParentForTap = remember(student, studentMessages) {
        TeacherMessageInboxHelper.pickPrimaryParentForCardTap(student, studentMessages)
    }

    val ribbonColor = when (visualState) {
        TeacherMessageInboxHelper.StudentChatVisualState.HAS_UNREAD -> CommDesignTokens.EmeraldBright
        TeacherMessageInboxHelper.StudentChatVisualState.READ_CONVERSATION -> CommDesignTokens.AmberGold
        TeacherMessageInboxHelper.StudentChatVisualState.NO_MESSAGES ->
            if (isKiz) Color(0xFFF472B6) else CommDesignTokens.SkyBright
    }

    val cardContainerColor = when (visualState) {
        TeacherMessageInboxHelper.StudentChatVisualState.HAS_UNREAD ->
            if (isDarkTheme) CommDesignTokens.EmeraldSoftDark else Color(0xFFF0FDF8)
        TeacherMessageInboxHelper.StudentChatVisualState.READ_CONVERSATION ->
            if (isDarkTheme) Color(0xFF1F1B0E) else Color(0xFFFFFDF4)
        TeacherMessageInboxHelper.StudentChatVisualState.NO_MESSAGES ->
            CommDesignTokens.cardSurface(isDarkTheme)
    }

    val cardBorderColor = when (visualState) {
        TeacherMessageInboxHelper.StudentChatVisualState.HAS_UNREAD ->
            CommDesignTokens.EmeraldBright.copy(alpha = if (isDarkTheme) 0.65f else 0.55f)
        TeacherMessageInboxHelper.StudentChatVisualState.READ_CONVERSATION ->
            CommDesignTokens.AmberGold.copy(alpha = if (isDarkTheme) 0.45f else 0.40f)
        TeacherMessageInboxHelper.StudentChatVisualState.NO_MESSAGES ->
            CommDesignTokens.cardBorder(isDarkTheme)
    }

    val timeTimestamp = when (visualState) {
        TeacherMessageInboxHelper.StudentChatVisualState.HAS_UNREAD -> summary.oldestUnreadTimestamp ?: latestStudentMessage?.timestamp
        TeacherMessageInboxHelper.StudentChatVisualState.READ_CONVERSATION -> latestStudentMessage?.timestamp
        TeacherMessageInboxHelper.StudentChatVisualState.NO_MESSAGES -> null
    }
    val compactTimeLabel = remember(timeTimestamp, presenceClockMs) {
        timeTimestamp?.let { TeacherMessageInboxHelper.formatCompactInboxTime(it, presenceClockMs) }.orEmpty()
    }

    Surface(
        onClick = {
            primaryParentForTap?.let { onSelectParent(it) }
        },
        shape = RoundedCornerShape(16.dp),
        color = cardContainerColor,
        border = BorderStroke(
            width = if (visualState == TeacherMessageInboxHelper.StudentChatVisualState.HAS_UNREAD) 1.4.dp else 1.dp,
            color = cardBorderColor
        ),
        shadowElevation = when (visualState) {
            TeacherMessageInboxHelper.StudentChatVisualState.HAS_UNREAD -> if (isDarkTheme) 0.dp else 3.dp
            TeacherMessageInboxHelper.StudentChatVisualState.READ_CONVERSATION -> if (isDarkTheme) 0.dp else 1.5.dp
            TeacherMessageInboxHelper.StudentChatVisualState.NO_MESSAGES -> if (isDarkTheme) 0.dp else 1.dp
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("student_chat_card_${student.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 4.dp Canlı Sol Durum Şeridi
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(ribbonColor)
            )

            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 10.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Öğrenci Profil Numarası
                Surface(
                    shape = CircleShape,
                    color = ribbonColor.copy(alpha = if (isDarkTheme) 0.22f else 0.14f),
                    border = BorderStroke(1.2.dp, ribbonColor.copy(alpha = 0.55f)),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = student.studentNumber,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Black,
                            color = when (visualState) {
                                TeacherMessageInboxHelper.StudentChatVisualState.HAS_UNREAD ->
                                    if (isDarkTheme) Color(0xFFA7F3D0) else CommDesignTokens.Emerald
                                TeacherMessageInboxHelper.StudentChatVisualState.READ_CONVERSATION ->
                                    if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFB45309)
                                TeacherMessageInboxHelper.StudentChatVisualState.NO_MESSAGES ->
                                    if (isKiz) CommDesignTokens.PinkParent else CommDesignTokens.Sky
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                // Öğrenci Adı + Zaman + Durum Rozeti & Son Mesaj Özeti
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = student.fullName,
                            fontSize = (13.5 + (fontOffset / 2)).sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = when (visualState) {
                                TeacherMessageInboxHelper.StudentChatVisualState.HAS_UNREAD ->
                                    if (isDarkTheme) Color(0xFFECFDF5) else Color(0xFF064E3B)
                                TeacherMessageInboxHelper.StudentChatVisualState.READ_CONVERSATION ->
                                    if (isDarkTheme) Color(0xFFFEF3C7) else Color(0xFF78350F)
                                TeacherMessageInboxHelper.StudentChatVisualState.NO_MESSAGES ->
                                    CommDesignTokens.primaryText(isDarkTheme)
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )

                        if (compactTimeLabel.isNotBlank()) {
                            Text(
                                text = compactTimeLabel,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = when (visualState) {
                                    TeacherMessageInboxHelper.StudentChatVisualState.HAS_UNREAD ->
                                        if (isDarkTheme) Color(0xFF6EE7B7) else CommDesignTokens.Emerald
                                    TeacherMessageInboxHelper.StudentChatVisualState.READ_CONVERSATION ->
                                        if (isDarkTheme) Color(0xFFFCD34D) else Color(0xFFB45309)
                                    TeacherMessageInboxHelper.StudentChatVisualState.NO_MESSAGES ->
                                        CommDesignTokens.mutedText(isDarkTheme)
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (totalUnread > 0) {
                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = CommDesignTokens.Emerald
                            ) {
                                Text(
                                    text = "$totalUnread Yeni",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        } else if (visualState == TeacherMessageInboxHelper.StudentChatVisualState.READ_CONVERSATION) {
                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = CommDesignTokens.AmberGold.copy(alpha = if (isDarkTheme) 0.24f else 0.18f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DoneAll,
                                        contentDescription = "Okundu",
                                        tint = if (isDarkTheme) Color(0xFFFCD34D) else Color(0xFFB45309),
                                        modifier = Modifier.size(10.dp)
                                    )
                                    Text(
                                        text = "Okundu",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF92400E)
                                    )
                                }
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = CommDesignTokens.Sky.copy(alpha = if (isDarkTheme) 0.22f else 0.10f)
                            ) {
                                Text(
                                    text = "${parents.size} Veli",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDarkTheme) CommDesignTokens.SkyBright else CommDesignTokens.Sky,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Text(
                            text = latestStudentMessage?.text ?: "Sohbet başlat",
                            fontSize = (10.5 + (fontOffset / 2)).sp,
                            fontWeight = if (totalUnread > 0) FontWeight.SemiBold else FontWeight.Normal,
                            color = when (visualState) {
                                TeacherMessageInboxHelper.StudentChatVisualState.HAS_UNREAD ->
                                    if (isDarkTheme) Color(0xFFA7F3D0) else Color(0xFF065F46)
                                TeacherMessageInboxHelper.StudentChatVisualState.READ_CONVERSATION ->
                                    if (isDarkTheme) Color(0xFFFDE68A).copy(alpha = 0.85f) else Color(0xFF78350F)
                                TeacherMessageInboxHelper.StudentChatVisualState.NO_MESSAGES ->
                                    CommDesignTokens.mutedText(isDarkTheme)
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(4.dp))

                // Sağda: Bağlı Veli İkonları
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.widthIn(max = 152.dp)
                ) {
                    parents.forEach { parentAccount ->
                        val parentMessages = studentMessages.filter {
                            parents.size <= 1 ||
                                it.parentEmail.isBlank() ||
                                it.parentEmail.equals(parentAccount.email, ignoreCase = true)
                        }
                        val parentLastMsg = parentMessages.maxByOrNull { it.timestamp }
                        val parentUnread = parentMessages.count {
                            !it.isFromTeacher && it.status != MessageStatus.READ
                        }
                        val isThisTooltipOpen = activeTooltipEmail != null &&
                            activeTooltipEmail.equals(parentAccount.email, ignoreCase = true)

                        ParentQuickChatIcon(
                            parentAccount = parentAccount,
                            unreadCount = parentUnread,
                            lastMessage = parentLastMsg,
                            presenceClockMs = presenceClockMs,
                            isTooltipHighlighted = isThisTooltipOpen,
                            isDarkTheme = isDarkTheme,
                            onHoverChanged = { hovered, anchorRect ->
                                onHoverParentIcon(parentAccount, parentUnread, parentLastMsg, hovered, anchorRect)
                            },
                            onLongPressPin = { anchorRect ->
                                onPinParentTooltip(parentAccount, parentUnread, parentLastMsg, anchorRect)
                            },
                            onClearTooltip = onClearTooltip,
                            onOpenChat = { onSelectParent(parentAccount) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ParentQuickChatIcon(
    parentAccount: LinkedParentAccount,
    unreadCount: Int,
    lastMessage: ChatMessage?,
    presenceClockMs: Long,
    isTooltipHighlighted: Boolean,
    isDarkTheme: Boolean,
    onHoverChanged: (Boolean, Rect) -> Unit,
    onLongPressPin: (Rect) -> Unit,
    onClearTooltip: () -> Unit,
    onOpenChat: () -> Unit
) {
    val hoverInteractionSource = remember { MutableInteractionSource() }
    val isSystemHovered by hoverInteractionSource.collectIsHoveredAsState()
    var anchorBounds by remember { mutableStateOf(Rect.Zero) }

    LaunchedEffect(isSystemHovered, anchorBounds) {
        if (anchorBounds != Rect.Zero) {
            onHoverChanged(isSystemHovered, anchorBounds)
        }
    }

    val accentColor = when (parentAccount.relationship) {
        "Anne" -> Color(0xFFDB2777)
        "Baba" -> Color(0xFF0284C7)
        else -> Color(0xFF0D9488)
    }
    val fillColor = when (parentAccount.relationship) {
        "Anne" -> if (isDarkTheme) Color(0x35DB2777) else Color(0xFFFCE7F3)
        "Baba" -> if (isDarkTheme) Color(0x350284C7) else Color(0xFFE0F2FE)
        else -> if (isDarkTheme) Color(0x350D9488) else Color(0xFFCCFBF1)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .onGloballyPositioned { coords ->
                anchorBounds = coords.boundsInWindow()
            }
            .hoverable(hoverInteractionSource)
            .pointerInput(parentAccount.email, parentAccount.name) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        when (event.type) {
                            PointerEventType.Enter -> {
                                onHoverChanged(true, anchorBounds)
                            }
                            PointerEventType.Move -> {
                                if (event.changes.any { !it.pressed }) {
                                    onHoverChanged(true, anchorBounds)
                                }
                            }
                            PointerEventType.Exit -> {
                                onHoverChanged(false, anchorBounds)
                            }
                            else -> Unit
                        }
                    }
                }
            }
            .combinedClickable(
                onClick = {
                    onClearTooltip()
                    onOpenChat()
                },
                onLongClick = {
                    onLongPressPin(anchorBounds)
                }
            )
            .testTag("parent_icon_${parentAccount.email}")
    ) {
        // Veli Profil + Sohbet İkonu
        Surface(
            shape = CircleShape,
            color = fillColor,
            border = BorderStroke(
                width = if (isTooltipHighlighted || unreadCount > 0) 2.dp else 1.2.dp,
                color = if (unreadCount > 0) BirizAmber else accentColor
            ),
            modifier = Modifier.size(38.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = "${parentAccount.name} (${parentAccount.email}) ile mesajlaş",
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Sol alt köşede anlık bağlantı durumu noktası (Bağlı / Bağlı değil)
        val isParentOnline = parentAccount.isCurrentlyActive(presenceClockMs)
        Surface(
            shape = CircleShape,
            color = if (isParentOnline) Color(0xFF10B981) else Color(0xFF94A3B8),
            border = BorderStroke(1.5.dp, if (isDarkTheme) BirizNavyDark else Color.White),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 4.dp, bottom = 4.dp)
                .size(11.dp)
        ) {}

        // Sağ alt köşede sohbet simgesi
        Surface(
            shape = CircleShape,
            color = accentColor,
            border = BorderStroke(1.dp, if (isDarkTheme) BirizNavyDark else Color.White),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 4.dp, bottom = 4.dp)
                .size(16.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Chat,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(9.dp)
                )
            }
        }

        // Okunmamış mesaj sayısı rozeti
        if (unreadCount > 0) {
            Surface(
                shape = CircleShape,
                color = BirizAmber,
                border = BorderStroke(1.dp, if (isDarkTheme) BirizNavyDark else Color.White),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 3.dp, end = 3.dp)
                    .size(17.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = if (unreadCount > 9) "9+" else "$unreadCount",
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun ParentHoverInfoBubble(
    tooltip: HoveredParentTooltipState,
    presenceClockMs: Long,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
    onBubbleHoverChange: (Boolean) -> Unit,
    onClick: () -> Unit
) {
    val parentAccount = tooltip.parentAccount
    val unreadCount = tooltip.unreadCount
    val lastMessage = tooltip.lastMessage
    val emailTrimmed = parentAccount.email.trim()
    val gmailUsername = emailTrimmed.substringBefore("@").ifBlank { emailTrimmed }

    val accentColor = when (parentAccount.relationship) {
        "Anne" -> Color(0xFFDB2777)
        "Baba" -> Color(0xFF0284C7)
        else -> Color(0xFF0D9488)
    }

    val hoverSource = remember { MutableInteractionSource() }
    val isBubbleSystemHovered by hoverSource.collectIsHoveredAsState()
    LaunchedEffect(isBubbleSystemHovered) {
        onBubbleHoverChange(isBubbleSystemHovered)
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (isDarkTheme) Color(0xFF0F1E33) else Color.White,
        border = BorderStroke(1.4.dp, accentColor.copy(alpha = 0.8f)),
        shadowElevation = 12.dp,
        modifier = modifier
            .widthIn(min = 215.dp, max = 285.dp)
            .hoverable(hoverSource)
            .pointerInput(emailTrimmed) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        when (event.type) {
                            PointerEventType.Enter -> onBubbleHoverChange(true)
                            PointerEventType.Move -> {
                                if (event.changes.any { !it.pressed }) {
                                    onBubbleHoverChange(true)
                                }
                            }
                            PointerEventType.Exit -> onBubbleHoverChange(false)
                            else -> Unit
                        }
                    }
                }
            }
            .testTag("parent_hover_bubble_${emailTrimmed}")
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            // 1. Veli Adı Soyadı, Yakınlık Rozeti ve Anlık Bağlantı Durumu
            val isParentOnline = parentAccount.isCurrentlyActive(presenceClockMs)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = accentColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = parentAccount.relationship,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = parentAccount.name.ifBlank { "Doğrulanmış Veli" },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isParentOnline) Color(0xFF10B981).copy(alpha = 0.15f) else Color(0x2064748B)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (isParentOnline) Color(0xFF10B981) else Color(0xFF64748B))
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isParentOnline) "Bağlı" else "Bağlı değil",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isParentOnline) Color(0xFF059669) else Color(0xFF64748B)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // 2. Gmail Kullanıcı Adı & E-posta Kutusu
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isDarkTheme) Color(0x280284C7) else Color(0xFFF1F5F9),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Email,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (gmailUsername.isNotBlank()) gmailUsername else "E-posta kayıtlı değil",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace,
                            color = if (isDarkTheme) Color(0xFF38BDF8) else BirizNavyPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (emailTrimmed.contains("@")) {
                        Text(
                            text = emailTrimmed,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(5.dp))

            Text(
                text = when {
                    unreadCount > 0 -> "🔔 $unreadCount okunmamış mesaj • Açmak için tıklayın"
                    lastMessage != null && lastMessage.isPendingScheduled() ->
                        "⏰ Zamanlandı (${ChatFeatureHelper.formatScheduledLabel(lastMessage.scheduledFor!!)}): ${lastMessage.text}"
                    lastMessage != null && !lastMessage.isDeletedForEveryone -> "💬 Son: ${lastMessage.text}"
                    else -> "💬 Mesajlaşmak için tıklayın"
                },
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = if (unreadCount > 0) BirizAmber else accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun InactiveStudentCodeDialog(
    student: Student,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val cleanCode = student.parentInviteCode.filter { !it.isWhitespace() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = CommDesignTokens.dialogSurface(isDarkTheme),
            border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
            shadowElevation = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 420.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = "Veli Katılım Kodu",
                    subtitle = "${student.studentNumber} ${student.fullName}",
                    icon = Icons.Default.LinkOff,
                    gradient = CommDesignTokens.amberGradient(isDarkTheme),
                    onDismiss = onDismiss
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Veli Google hesabıyla giriş yapıp bu kodu girdiğinde mesajlaşma açılır.",
                        fontSize = 12.sp,
                        color = CommDesignTokens.secondaryText(isDarkTheme),
                        textAlign = TextAlign.Center,
                        lineHeight = 17.sp
                    )

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isDarkTheme) CommDesignTokens.AmberSoftDark else CommDesignTokens.AmberSoftLight,
                        border = BorderStroke(1.4.dp, CommDesignTokens.AmberGold.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp, horizontal = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "KATILIM KODU",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDarkTheme) CommDesignTokens.AmberGold else CommDesignTokens.CoralAmber,
                                letterSpacing = 1.sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = cleanCode,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace,
                                color = if (isDarkTheme) Color(0xFFFEF3C7) else Color(0xFF92400E),
                                letterSpacing = 2.sp
                            )
                        }
                    }

                    CommGradientActionButton(
                        text = "Kopyala & Paylaş",
                        icon = Icons.Default.Share,
                        gradient = CommDesignTokens.primaryActionGradient(isDarkTheme),
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Veli Katılım Kodu", student.parentInviteCode))

                            val shareText = "BİRİZ İlkokul Sınıf İletişim Sistemi\n\n" +
                                    "${student.studentNumber} numaralı öğrencimiz ${student.fullName} için Veli Katılım Kodunuz:\n" +
                                    "${student.parentInviteCode}\n\n" +
                                    "BİRİZ uygulamasına kendi Google hesabınızla giriş yaparak bu kod ile sınıfımıza katılabilir ve sınıf öğretmenimiz ile doğrudan mesajlaşabilirsiniz."

                            val sendIntent = Intent().apply {
                                action = Intent.ACTION_SEND
                                putExtra(Intent.EXTRA_TEXT, shareText)
                                type = "text/plain"
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Veli Katılım Kodunu Paylaş"))
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

// =========================================================================
// 5. BİREYSEL SOHBET GÖRÜNÜMÜ (WHATSAPP STİLİ DİYALOG EKRANI)
// =========================================================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OneOnOneChatView(
    student: Student,
    parentAccount: LinkedParentAccount,
    teacherName: String,
    messages: List<ChatMessage>,
    allScheduledMessages: List<ChatMessage> = emptyList(),
    isDarkTheme: Boolean,
    fontOffset: Int,
    onFontOffsetChange: (Int) -> Unit,
    onBack: () -> Unit,
    onMarkAsRead: () -> Unit,
    onSendMessage: (text: String, replyTo: ChatMessage?, scheduledFor: Long?) -> Unit,
    onToggleReaction: (messageId: String, emoji: String) -> Unit = { _, _ -> },
    onDeliverScheduledNow: (messageId: String) -> Unit = {},
    onUpdateScheduledMessage: (messageId: String, newText: String, newScheduledFor: Long) -> Unit = { _, _, _ -> },
    onCancelScheduledMessage: (messageId: String) -> Unit = {},
    onSimulateParentReply: (String) -> Unit,
    onDeleteMessagesForMe: (Set<String>) -> Unit = {},
    onDeleteMessagesForEveryone: (Set<String>) -> Unit = {},
    onClearChatHistoryForMe: () -> Unit = {},
    onPermanentlyClearThisChat: () -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var messageInput by remember { mutableStateOf(TextFieldValue("")) }
    val listState = rememberLazyListState()
    val isKiz = student.gender.equals("Kız", ignoreCase = true)
    var presenceClockMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(3_000L)
            presenceClockMs = System.currentTimeMillis()
        }
    }
    val isParentOnline = student.isParentAccountCurrentlyActive(parentAccount.email, presenceClockMs)

    var isSearchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var isSelectionMode by remember { mutableStateOf(false) }
    var selectedMessageIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var showDeleteChoiceDialog by remember { mutableStateOf(false) }

    var replyingToMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var actionMenuMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var infoDialogMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var reactionDetailsMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var showScheduleDialog by remember { mutableStateOf(false) }
    var highlightedMessageId by remember { mutableStateOf<String?>(null) }
    var isQuietBannerDismissed by remember { mutableStateOf(false) }

    val displayedMessages = remember(messages, isSearchOpen, searchQuery) {
        if (!isSearchOpen || searchQuery.isBlank()) {
            messages
        } else {
            val q = searchQuery.trim()
            messages.filter { !it.isDeletedForEveryone && it.text.contains(q, ignoreCase = true) }
        }
    }

    LaunchedEffect(student.id, parentAccount.email) {
        selectedMessageIds = emptySet()
        isSelectionMode = false
        isSearchOpen = false
        searchQuery = ""
        messageInput = TextFieldValue("")
        replyingToMessage = null
        actionMenuMessage = null
        infoDialogMessage = null
        reactionDetailsMessage = null
        showScheduleDialog = false
        highlightedMessageId = null
    }

    LaunchedEffect(highlightedMessageId) {
        if (highlightedMessageId != null) {
            delay(1600L)
            highlightedMessageId = null
        }
    }

    BackHandler(enabled = isSelectionMode || isSearchOpen || replyingToMessage != null) {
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

    val sendCurrentMessage: (Long?) -> Unit = { scheduledFor ->
        val trimmed = messageInput.text.trim()
        if (trimmed.isNotEmpty()) {
            onSendMessage(trimmed, replyingToMessage, scheduledFor)
            messageInput = TextFieldValue("")
            replyingToMessage = null
            showScheduleDialog = false
        }
    }

    val toggleSelection: (String) -> Unit = { msgId ->
        val next = if (msgId in selectedMessageIds) selectedMessageIds - msgId else selectedMessageIds + msgId
        selectedMessageIds = next
        if (next.isEmpty()) isSelectionMode = false
    }

    val scrollToQuotedMessage: (String) -> Unit = { quotedId ->
        val idx = displayedMessages.indexOfFirst { it.id == quotedId }
        if (idx >= 0) {
            highlightedMessageId = quotedId
            coroutineScope.launch {
                listState.animateScrollToItem(idx + 1)
            }
        } else {
            Toast.makeText(context, "Alıntılanan mesaj bu görünümde bulunamadı", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(student.id, messages.size, isSearchOpen) {
        onMarkAsRead()
        if (!isSearchOpen && displayedMessages.isNotEmpty()) {
            listState.animateScrollToItem(displayedMessages.size)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CommDesignTokens.chatCanvasBackground(isDarkTheme))
            .imePadding()
            .navigationBarsPadding()
    ) {
        // Canlı Degrade Üst Sohbet Barı (veya Seçim Modu İşlem Barı)
        Surface(
            color = Color.Transparent,
            modifier = Modifier.fillMaxWidth(),
            shadowElevation = 5.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        brush = if (isSelectionMode) {
                            CommDesignTokens.emeraldGradient(isDarkTheme)
                        } else {
                            CommDesignTokens.heroGradient(isDarkTheme)
                        }
                    )
                    .drawBehind {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.07f),
                            radius = size.height * 1.15f,
                            center = Offset(size.width * 0.90f, size.height * 0.10f)
                        )
                    }
            ) {
                if (isSelectionMode) {
                    val selectedMsgs = messages.filter { it.id in selectedMessageIds }
                    val copyableText = selectedMsgs
                        .filter { !it.isDeletedForEveryone && it.text.isNotBlank() }
                        .joinToString("\n") { it.text }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                selectedMessageIds = emptySet()
                                isSelectionMode = false
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Seçimi Kapat",
                                tint = Color.White
                            )
                        }

                        Text(
                            text = "${selectedMessageIds.size} seçildi",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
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
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = "Kopyala",
                                    tint = Color.White
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                if (selectedMessageIds.isNotEmpty()) {
                                    showDeleteChoiceDialog = true
                                }
                            },
                            modifier = Modifier.testTag("btn_teacher_delete_selected_messages")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Seçilenleri Sil",
                                tint = Color(0xFFFECACA)
                            )
                        }
                    }
                } else {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 2.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = onBack) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Geri",
                                    tint = Color.White
                                )
                            }

                            Box {
                                Surface(
                                    shape = CircleShape,
                                    color = if (isKiz) Color(0xFFF472B6) else CommDesignTokens.SkyBright,
                                    border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.45f)),
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = student.studentNumber,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Black,
                                            color = Color.White
                                        )
                                    }
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = if (isParentOnline) CommDesignTokens.EmeraldBright else Color(0xFF94A3B8),
                                    border = BorderStroke(1.5.dp, CommDesignTokens.OceanDeep),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(11.dp)
                                ) {}
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = "${parentAccount.name} (${parentAccount.relationship})",
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(7.dp),
                                        color = if (isParentOnline) Color(0x3810B981) else Color(0x28FFFFFF),
                                        modifier = Modifier.testTag("badge_teacher_parent_presence")
                                    ) {
                                        Text(
                                            text = if (isParentOnline) "Bağlı" else "Çevrimdışı",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isParentOnline) Color(0xFFA7F3D0) else Color.White.copy(alpha = 0.85f),
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "${student.studentNumber} ${student.fullName} • ${parentAccount.email}",
                                    fontSize = 10.sp,
                                    color = Color.White.copy(alpha = 0.80f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // Arama Butonu (48.dp dokunma alanı)
                            IconButton(
                                onClick = {
                                    isSearchOpen = !isSearchOpen
                                    if (!isSearchOpen) searchQuery = ""
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Sohbette Ara",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            // Punto Küçült (A⁻) — 48.dp erişilebilir dokunma alanı
                            Surface(
                                onClick = { if (fontOffset > -2) onFontOffsetChange(fontOffset - 2) },
                                enabled = fontOffset > -2,
                                shape = RoundedCornerShape(8.dp),
                                color = if (fontOffset > -2) Color.White.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.08f),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(28.dp)
                                    .testTag("chat_font_decrease")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "A⁻",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (fontOffset > -2) Color.White else Color.White.copy(alpha = 0.4f)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(3.dp))

                            // Punto Büyüt (A⁺) — 48.dp erişilebilir dokunma alanı
                            Surface(
                                onClick = { if (fontOffset < 6) onFontOffsetChange(fontOffset + 2) },
                                enabled = fontOffset < 6,
                                shape = RoundedCornerShape(8.dp),
                                color = if (fontOffset < 6) Color.White.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.08f),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(28.dp)
                                    .testTag("chat_font_increase")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "A⁺",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Black,
                                        color = if (fontOffset < 6) Color.White else Color.White.copy(alpha = 0.4f)
                                    )
                                }
                            }

                            // Sohbet Seçenekleri Menüsü (⋮) (48.dp dokunma alanı)
                            Box {
                                IconButton(
                                    onClick = { showOverflowMenu = true },
                                    modifier = Modifier.testTag("btn_teacher_chat_menu")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MoreVert,
                                        contentDescription = "Sohbet Seçenekleri",
                                        tint = Color.White,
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
                                        enabled = messages.isNotEmpty(),
                                        onClick = {
                                            showOverflowMenu = false
                                            isSelectionMode = true
                                            selectedMessageIds = emptySet()
                                            Toast.makeText(context, "Silmek istediğiniz mesajlara dokunun", Toast.LENGTH_SHORT).show()
                                        }
                                    )
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text("Sohbet Geçmişini Temizle", color = CommDesignTokens.Rose) },
                                        leadingIcon = { Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = CommDesignTokens.Rose) },
                                        enabled = messages.isNotEmpty(),
                                        onClick = {
                                            showOverflowMenu = false
                                            showClearHistoryDialog = true
                                        }
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = isSearchOpen) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
                            ) {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = {
                                        Text("Mesajlarda ara...", fontSize = 12.5.sp, color = Color.White.copy(alpha = 0.72f))
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.Search, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    },
                                    trailingIcon = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (searchQuery.isNotBlank()) {
                                                Text(
                                                    text = "${displayedMessages.size}",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = CommDesignTokens.TurquoiseGlow,
                                                    modifier = Modifier.padding(end = 4.dp)
                                                )
                                            }
                                            IconButton(onClick = {
                                                isSearchOpen = false
                                                searchQuery = ""
                                            }) {
                                                Icon(Icons.Default.Close, contentDescription = "Aramayı Kapat", tint = Color.White, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = CommDesignTokens.TurquoiseGlow,
                                        unfocusedBorderColor = Color.White.copy(alpha = 0.35f),
                                        focusedContainerColor = Color.White.copy(alpha = 0.10f),
                                        unfocusedContainerColor = Color.White.copy(alpha = 0.08f),
                                        cursorColor = CommDesignTokens.TurquoiseGlow
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }

        // Mesaj Listesi
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            contentPadding = PaddingValues(vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Zarif Tek Satır Gizlilik & 24 Saat Hapı
            item {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (isDarkTheme) Color(0xFF102038) else Color.White.copy(alpha = 0.88f),
                        border = BorderStroke(0.8.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                        modifier = Modifier
                            .padding(vertical = 4.dp)
                            .testTag("banner_teacher_thread_24h_policy")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = null,
                                tint = if (isDarkTheme) CommDesignTokens.SkyBright else CommDesignTokens.OceanTeal,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Özel sohbet • Mesajlar 24 saat sonra otomatik silinir",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CommDesignTokens.secondaryText(isDarkTheme),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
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
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = CommDesignTokens.cardSurface(isDarkTheme),
                            border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme))
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = CommDesignTokens.OceanTeal.copy(alpha = if (isDarkTheme) 0.22f else 0.12f),
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isSearchOpen && searchQuery.isNotBlank()) Icons.Default.Search else Icons.Default.Chat,
                                            contentDescription = null,
                                            tint = if (isDarkTheme) CommDesignTokens.TurquoiseGlow else CommDesignTokens.OceanTeal,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = if (isSearchOpen && searchQuery.isNotBlank()) {
                                        "\"$searchQuery\" ile eşleşen mesaj yok"
                                    } else {
                                        "Henüz mesaj yok"
                                    },
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = CommDesignTokens.primaryText(isDarkTheme),
                                    textAlign = TextAlign.Center
                                )
                            }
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
                                shape = RoundedCornerShape(12.dp),
                                color = if (isDarkTheme) Color(0xFF152640) else Color(0xFFE0EDF7),
                                border = BorderStroke(0.6.dp, CommDesignTokens.cardBorder(isDarkTheme))
                            ) {
                                Text(
                                    text = ChatVisibilityHelper.formatChatDateDivider(msg.timestamp),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CommDesignTokens.secondaryText(isDarkTheme),
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    if (msg.isTeacherClearedNotice()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isDarkTheme) CommDesignTokens.AmberSoftDark else CommDesignTokens.AmberSoftLight,
                                border = BorderStroke(1.dp, CommDesignTokens.AmberGold.copy(alpha = 0.45f)),
                                modifier = Modifier.testTag("teacher_cleared_notice_pill")
                            ) {
                                Text(
                                    text = "Sohbet geçmişi temizlendi • ${CommunicationPersistenceHelper.formatTime(msg.timestamp)}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF92400E),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    } else {
                        WhatsAppChatBubble(
                            message = msg,
                            isMe = msg.isFromTeacher,
                            isDarkTheme = isDarkTheme,
                            fontOffset = fontOffset,
                            isSelected = msg.id in selectedMessageIds,
                            isHighlighted = highlightedMessageId == msg.id,
                            isSelectionMode = isSelectionMode,
                            showEmailInHeader = true,
                            fallbackIncomingSenderName = parentAccount.name,
                            onClick = {
                                if (isSelectionMode) {
                                    toggleSelection(msg.id)
                                }
                            },
                            onLongClick = {
                                if (isSelectionMode) {
                                    toggleSelection(msg.id)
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

        // Mesaj Giriş Barı (WhatsApp Stili Alıntı, Emoji Çekmecesi & Sessiz Saat Zamanlama ile)
        val isQuietHoursNow = ChatFeatureHelper.isQuietHours()
        WhatsAppChatComposer(
            value = messageInput,
            onValueChange = { messageInput = it },
            placeholder = "Mesajınızı yazınız...",
            isDarkTheme = isDarkTheme,
            fontOffset = fontOffset,
            inputTestTag = "input_chat_message",
            sendTestTag = "btn_send_chat_message",
            emojiToggleTestTag = "btn_teacher_emoji_toggle",
            onSend = { sendCurrentMessage(null) },
            resetKey = "${student.id}_${parentAccount.email}",
            enableScheduledSend = true,
            scheduledMessageCount = allScheduledMessages.size,
            onOpenScheduleOptions = { showScheduleDialog = true },
            topBannerContent = if (isQuietHoursNow && !isQuietBannerDismissed) {
                {
                    QuietHoursHintBanner(
                        isDarkTheme = isDarkTheme,
                        hasText = messageInput.text.isNotBlank(),
                        onQuickScheduleMorning = {
                            val nextMorning = ChatFeatureHelper.nextTargetSlotMillis(8, 30)
                            sendCurrentMessage(nextMorning)
                        },
                        onDismiss = { isQuietBannerDismissed = true }
                    )
                }
            } else null,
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
        val myReaction = targetMsg.activeReactions()["teacher"]
        MessageLongPressActionDialog(
            message = targetMsg,
            currentReactionEmoji = myReaction,
            viewerIsTeacher = true,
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
            onDeliverNow = { onDeliverScheduledNow(targetMsg.id) },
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
        val latestMsg = messages.firstOrNull { it.id == infoMsg.id } ?: infoMsg
        MessageInfoDialog(
            message = latestMsg,
            viewerIsMe = latestMsg.isFromTeacher,
            isDarkTheme = isDarkTheme,
            onDismiss = { infoDialogMessage = null }
        )
    }

    reactionDetailsMessage?.let { reactMsg ->
        val latestMsg = messages.firstOrNull { it.id == reactMsg.id } ?: reactMsg
        ReactionDetailsDialog(
            message = latestMsg,
            currentParticipantKey = "teacher",
            teacherDisplayName = teacherName.ifBlank { "Sınıf Öğretmeni" },
            isDarkTheme = isDarkTheme,
            onDismiss = { reactionDetailsMessage = null },
            onSelectEmoji = { emoji -> onToggleReaction(latestMsg.id, emoji) }
        )
    }

    if (showScheduleDialog) {
        ScheduleDeliveryDialog(
            initialMessageText = messageInput.text.trim(),
            scheduledMessages = allScheduledMessages,
            activeStudentId = student.id,
            isDarkTheme = isDarkTheme,
            onDismiss = { showScheduleDialog = false },
            onSendNow = { textToSend ->
                val clean = textToSend.trim()
                if (clean.isNotEmpty()) {
                    val useReply = if (messageInput.text.trim() == clean || messageInput.text.isBlank()) replyingToMessage else null
                    onSendMessage(clean, useReply, null)
                    if (messageInput.text.trim() == clean || messageInput.text.isBlank()) {
                        messageInput = TextFieldValue("")
                        replyingToMessage = null
                    }
                    showScheduleDialog = false
                }
            },
            onScheduleAt = { textToSchedule, targetMillis ->
                val clean = textToSchedule.trim()
                if (clean.isNotEmpty()) {
                    val useReply = if (messageInput.text.trim() == clean || messageInput.text.isBlank()) replyingToMessage else null
                    onSendMessage(clean, useReply, targetMillis)
                    if (messageInput.text.trim() == clean || messageInput.text.isBlank()) {
                        messageInput = TextFieldValue("")
                        replyingToMessage = null
                    }
                    showScheduleDialog = false
                }
            },
            onUpdateScheduledMessage = { messageId, newText, newScheduledFor ->
                onUpdateScheduledMessage(messageId, newText, newScheduledFor)
                Toast.makeText(context, "Planlı mesaj güncellendi", Toast.LENGTH_SHORT).show()
            },
            onDeleteScheduledMessage = { messageId ->
                onCancelScheduledMessage(messageId)
                Toast.makeText(context, "Planlı mesaj silindi", Toast.LENGTH_SHORT).show()
            },
            onDeliverScheduledNow = { messageId ->
                onDeliverScheduledNow(messageId)
                Toast.makeText(context, "Mesaj şimdi iletildi", Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (showDeleteChoiceDialog && selectedMessageIds.isNotEmpty()) {
        val selectedMessages = messages.filter { it.id in selectedMessageIds }
        val allSelectedAreMine = selectedMessages.isNotEmpty() && selectedMessages.all { it.isFromTeacher && !it.isDeletedForEveryone }
        Dialog(
            onDismissRequest = { showDeleteChoiceDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = CommDesignTokens.dialogSurface(isDarkTheme),
                border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                shadowElevation = 14.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .widthIn(max = 420.dp)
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
                        CommGradientActionButton(
                            text = "Benden Sil",
                            icon = Icons.Default.Delete,
                            gradient = CommDesignTokens.primaryActionGradient(isDarkTheme),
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
                                icon = Icons.Default.DeleteSweep,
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
                            shape = RoundedCornerShape(13.dp),
                            border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Vazgeç", fontWeight = FontWeight.Bold)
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
                color = CommDesignTokens.dialogSurface(isDarkTheme),
                border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                shadowElevation = 14.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .widthIn(max = 420.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    CommGradientDialogHeader(
                        title = "Sohbeti Temizle",
                        subtitle = "${parentAccount.name} (${parentAccount.relationship})",
                        icon = Icons.Default.DeleteSweep,
                        gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                        onDismiss = { showClearHistoryDialog = false }
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CommGradientActionButton(
                            text = "Kalıcı Temizle (Veliye Bildir)",
                            icon = Icons.Default.DeleteSweep,
                            gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                            onClick = {
                                showClearHistoryDialog = false
                                selectedMessageIds = emptySet()
                                isSelectionMode = false
                                onPermanentlyClearThisChat()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("btn_permanently_clear_single_chat")
                        )
                        OutlinedButton(
                            onClick = {
                                showClearHistoryDialog = false
                                selectedMessageIds = emptySet()
                                isSelectionMode = false
                                onClearChatHistoryForMe()
                            },
                            shape = RoundedCornerShape(13.dp),
                            border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Yalnızca Benden Gizle", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Öğretmenin seçtiği velilerin veya tüm sınıfın mesaj içeriklerini tek tuşla kalıcı olarak temizlemesini sağlar.
 */
@Composable
private fun TeacherBulkClearChatsDialog(
    students: List<Student>,
    chatMessages: List<ChatMessage>,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onConfirmClearSelected: (Set<String>) -> Unit,
    onConfirmClearAll: () -> Unit
) {
    val realMessagesByStudent = remember(chatMessages) {
        chatMessages
            .filterNot { it.isTeacherClearedNotice() }
            .groupBy { it.studentId }
    }
    val totalRealMessages = remember(realMessagesByStudent) {
        realMessagesByStudent.values.sumOf { it.size }
    }
    val sortedStudents = remember(students, realMessagesByStudent) {
        students.sortedWith(
            compareByDescending<Student> { realMessagesByStudent[it.id]?.size ?: 0 }
                .thenBy { it.studentNumber.toIntOrNull() ?: Int.MAX_VALUE }
                .thenBy { it.fullName }
        )
    }
    val studentsWithMessages = remember(sortedStudents, realMessagesByStudent) {
        sortedStudents.filter { (realMessagesByStudent[it.id]?.size ?: 0) > 0 }
    }

    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var confirmClearAllStep by remember { mutableStateOf(false) }

    val selectedMessageCount = remember(selectedIds, realMessagesByStudent) {
        selectedIds.sumOf { sid -> realMessagesByStudent[sid]?.size ?: 0 }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = CommDesignTokens.dialogSurface(isDarkTheme),
            border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
            shadowElevation = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .widthIn(max = 520.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = if (confirmClearAllStep) "Tüm Mesajları Temizle" else "Sohbetleri Temizle",
                    subtitle = if (confirmClearAllStep) "Kalıcı silme onayı" else "Seçili veya tüm sınıf sohbetleri",
                    badgeText = "$totalRealMessages mesaj",
                    icon = Icons.Default.DeleteSweep,
                    gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                    onDismiss = onDismiss
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (confirmClearAllStep) {
                        Text(
                            text = "Sınıftaki tüm veli sohbetleri ($totalRealMessages aktif mesaj) kalıcı olarak silinecek ve velilere temizlendi bilgisi gösterilecek.",
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = CommDesignTokens.primaryText(isDarkTheme)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { confirmClearAllStep = false },
                                shape = RoundedCornerShape(13.dp),
                                border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                                modifier = Modifier
                                    .weight(0.9f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Geri", fontWeight = FontWeight.Bold)
                            }
                            CommGradientActionButton(
                                text = "Evet, Tümünü Sil",
                                icon = Icons.Default.DeleteSweep,
                                gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                                onClick = onConfirmClearAll,
                                modifier = Modifier
                                    .weight(1.3f)
                                    .testTag("btn_confirm_clear_all_chats")
                            )
                        }
                    } else {
                        // Hızlı İşlem Satırı: Mesajlıları Seç / Tüm Sınıf
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val targetPool = studentsWithMessages.ifEmpty { sortedStudents }
                                    selectedIds = if (selectedIds.size == targetPool.size && targetPool.isNotEmpty()) {
                                        emptySet()
                                    } else {
                                        targetPool.map { it.id }.toSet()
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_bulk_clear_select_all")
                            ) {
                                Text(
                                    text = if (selectedIds.isNotEmpty() && selectedIds.size >= studentsWithMessages.size && studentsWithMessages.isNotEmpty()) {
                                        "Seçimi Kaldır"
                                    } else {
                                        "Mesajlıları Seç (${studentsWithMessages.size})"
                                    },
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                onClick = { confirmClearAllStep = true },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isDarkTheme) CommDesignTokens.Rose.copy(alpha = 0.24f) else CommDesignTokens.RoseSoftLight,
                                border = BorderStroke(1.dp, CommDesignTokens.Rose.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_bulk_clear_all_class")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "Tüm Sınıf",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDarkTheme) CommDesignTokens.RoseBright else CommDesignTokens.Rose,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        if (sortedStudents.isEmpty()) {
                            Text(
                                text = "Kayıtlı öğrenci bulunmuyor.",
                                fontSize = 12.5.sp,
                                color = CommDesignTokens.mutedText(isDarkTheme),
                                modifier = Modifier.padding(vertical = 14.dp)
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 280.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(sortedStudents, key = { it.id }) { student ->
                                    val msgCount = realMessagesByStudent[student.id]?.size ?: 0
                                    val isChecked = student.id in selectedIds
                                    Surface(
                                        onClick = {
                                            selectedIds = if (isChecked) selectedIds - student.id else selectedIds + student.id
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isChecked) {
                                            if (isDarkTheme) CommDesignTokens.Rose.copy(alpha = 0.22f) else CommDesignTokens.RoseSoftLight
                                        } else {
                                            CommDesignTokens.subtleSurface(isDarkTheme)
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            if (isChecked) CommDesignTokens.Rose.copy(alpha = 0.55f)
                                            else CommDesignTokens.cardBorder(isDarkTheme)
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 8.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                checked = isChecked,
                                                onCheckedChange = { checked ->
                                                    selectedIds = if (checked) selectedIds + student.id else selectedIds - student.id
                                                },
                                                colors = CheckboxDefaults.colors(checkedColor = CommDesignTokens.Rose)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${student.studentNumber}. ${student.fullName}",
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = CommDesignTokens.primaryText(isDarkTheme),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                val parentLabel = student.parentName?.takeIf { it.isNotBlank() }
                                                    ?: student.allLinkedParents.firstOrNull()?.name?.takeIf { it.isNotBlank() }
                                                    ?: "Veli"
                                                Text(
                                                    text = parentLabel,
                                                    fontSize = 10.5.sp,
                                                    color = CommDesignTokens.secondaryText(isDarkTheme),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (msgCount > 0) CommDesignTokens.Rose.copy(alpha = 0.16f)
                                                else if (isDarkTheme) Color(0xFF1A2A42) else Color(0xFFE2E8F0)
                                            ) {
                                                Text(
                                                    text = if (msgCount > 0) "$msgCount" else "Boş",
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = if (msgCount > 0) CommDesignTokens.Rose else CommDesignTokens.mutedText(isDarkTheme),
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(13.dp),
                                border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                                modifier = Modifier
                                    .weight(0.85f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Vazgeç", fontWeight = FontWeight.Bold)
                            }
                            CommGradientActionButton(
                                text = if (selectedIds.isEmpty()) {
                                    "Seçilenleri Sil"
                                } else {
                                    "Temizle (${selectedIds.size} • $selectedMessageCount)"
                                },
                                icon = Icons.Default.DeleteSweep,
                                gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                                enabled = selectedIds.isNotEmpty(),
                                onClick = { onConfirmClearSelected(selectedIds) },
                                modifier = Modifier
                                    .weight(1.35f)
                                    .testTag("btn_confirm_clear_selected_chats")
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * İletişim sayfalarına özel Punto Büyütme/Küçültme kontrol çubuğu
 */
@Composable
private fun CommunicationPuntoBar(
    fontOffset: Int,
    isDarkTheme: Boolean,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(14.dp),
        color = CommDesignTokens.cardSurface(isDarkTheme),
        border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Yazı Boyutu",
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                color = CommDesignTokens.primaryText(isDarkTheme)
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    onClick = onDecrease,
                    enabled = fontOffset > -2,
                    shape = RoundedCornerShape(10.dp),
                    color = if (fontOffset > -2) CommDesignTokens.subtleSurface(isDarkTheme) else Color.Transparent,
                    border = BorderStroke(
                        1.dp,
                        if (fontOffset > -2) CommDesignTokens.cardBorder(isDarkTheme) else Color.Transparent
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(34.dp)
                        .testTag("btn_font_decrease")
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

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = CommDesignTokens.Sky.copy(alpha = if (isDarkTheme) 0.22f else 0.12f),
                    border = BorderStroke(0.8.dp, CommDesignTokens.Sky.copy(alpha = 0.4f)),
                    modifier = Modifier.testTag("badge_font_level")
                ) {
                    Text(
                        text = when (fontOffset) {
                            -2 -> "Küçük"
                            0 -> "Standart"
                            2 -> "Büyük"
                            4 -> "Çok Büyük"
                            else -> "+$fontOffset"
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDarkTheme) CommDesignTokens.SkyBright else CommDesignTokens.Sky,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }

                Surface(
                    onClick = onIncrease,
                    enabled = fontOffset < 6,
                    shape = RoundedCornerShape(10.dp),
                    color = if (fontOffset < 6) CommDesignTokens.subtleSurface(isDarkTheme) else Color.Transparent,
                    border = BorderStroke(
                        1.dp,
                        if (fontOffset < 6) CommDesignTokens.cardBorder(isDarkTheme) else Color.Transparent
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(34.dp)
                        .testTag("btn_font_increase")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "A⁺",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Black,
                            color = if (fontOffset < 6) CommDesignTokens.primaryText(isDarkTheme) else Color.Gray
                        )
                    }
                }
            }
        }
    }
}
