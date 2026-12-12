package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
        AlertDialog(
            onDismissRequest = { announcementToDelete = null },
            containerColor = if (isDarkTheme) BirizDarkSurfaceGlass else Color.White,
            title = {
                Text(
                    text = "Duyuruyu Sil",
                    fontWeight = FontWeight.Bold,
                    color = BirizError
                )
            },
            text = {
                Text(
                    text = "'${ann.title}' başlıklı duyuruyu silmek istediğinize emin misiniz? Bu işlem geri alınamaz.",
                    fontSize = 13.sp,
                    color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteAnnouncement(ann.id)
                        announcementToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BirizError)
                ) {
                    Text("Sil", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { announcementToDelete = null }) {
                    Text("Vazgeç", color = if (isDarkTheme) Color.White else BirizNavyPrimary)
                }
            }
        )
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
    var selectedFilter by remember { mutableStateOf("Tümü") } // Tümü, Tüm Sınıf, Özel, Anketli
    val filters = listOf("Tümü", "Tüm Sınıf", "Özel", "Anketli")

    val filteredList = announcements.filter { ann ->
        when (selectedFilter) {
            "Tüm Sınıf" -> ann.targetType == AnnouncementTargetType.ALL_CLASS
            "Özel" -> ann.targetType == AnnouncementTargetType.SPECIFIC_STUDENTS
            "Anketli" -> ann.poll != null
            else -> true
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 120.dp), // Dock bar altında kalmayı önler
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Hero Eylem Kartı
        item {
            BentoCard(
                isDark = isDarkTheme,
                glowColor = BirizAmber,
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "📢 Sınıf Duyuru Portalı",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Detay, anket ve raporları açmak için duyuru satırına dokunun.",
                                fontSize = 11.5.sp,
                                color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Button(
                            onClick = onNewAnnouncementClick,
                            colors = ButtonDefaults.buttonColors(containerColor = BirizNavyPrimary),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("btn_create_announcement")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Yeni Duyuru", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }

                    // Tek Dokunuşla Haftalık Sınıf Özeti (Veli Bülteni) Çubuğu
                    Surface(
                        onClick = onWeeklySummaryClick,
                        shape = RoundedCornerShape(12.dp),
                        color = BirizTurquoise.copy(alpha = if (isDarkTheme) 0.16f else 0.10f),
                        border = BorderStroke(1.dp, BirizTurquoise.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_weekly_summary_bulletin")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "✨ Tek Dokunuşla Haftalık Sınıf Özeti",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                                )
                                Text(
                                    text = "Kitap, Günün Soruları ve yıldız özetinden hazır Cuma bülteni oluştur",
                                    fontSize = 10.5.sp,
                                    color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Hazırla ›",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = BirizTurquoise
                            )
                        }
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
                        )
                    ) {
                        Text(
                            text = filter,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = when {
                                isSelected -> if (isDarkTheme) BirizNavyDark else Color.White
                                else -> if (isDarkTheme) Color.White else BirizNavyPrimary
                            },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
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
                        .padding(vertical = 40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Campaign,
                            contentDescription = null,
                            tint = BirizTextMuted,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Bu filtreye uygun duyuru bulunmuyor.",
                            fontSize = 13.sp,
                            color = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted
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
                            .testTag("btn_load_older_announcements")
                    ) {
                        Text(
                            text = if (isLoadingOlderAnnouncements) {
                                "Daha eski duyurular yükleniyor..."
                            } else {
                                "⬇️ Daha Eski Duyuruları Yükle (+5)"
                            },
                            fontSize = 12.5.sp,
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

    val accentColor = when {
        hasPoll -> Color(0xFF10B981)
        isAll -> BirizTurquoise
        else -> BirizAmber
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(15.dp),
        color = if (isDarkTheme) Color(0x30101F36) else Color.White,
        border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else accentColor.copy(alpha = 0.35f)),
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("announcement_row_${announcement.id}")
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
                // Üst satır: Hedef + Anket rozeti + Tarih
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
                            shape = RoundedCornerShape(5.dp),
                            color = if (isAll) {
                                if (isDarkTheme) Color(0x300284C7) else Color(0xFFE0F2FE)
                            } else {
                                if (isDarkTheme) Color(0x30D97706) else Color(0xFFFEF3C7)
                            }
                        ) {
                            Text(
                                text = if (isAll) "Tüm Sınıf" else "Özel (${announcement.targetStudentNames.size})",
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
                                    text = "Anketli",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF059669),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        if (announcement.isEdited) {
                            Text(
                                text = "✏️ Düzenlendi",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFEA580C),
                                maxLines = 1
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
                    fontSize = (14.5 + (fontOffset / 2)).sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = (19 + (fontOffset / 2)).sp
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Alt özet satırı: Okundu + Oy sayısı
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.DoneAll,
                            contentDescription = null,
                            tint = if (readCount > 0) Color(0xFF0284C7) else Color.Gray,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "$readCount / $deliveredCount Okudu",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
                        )
                    }

                    announcement.poll?.let { poll ->
                        Text(
                            text = "• 🗳️ ${poll.totalVotes} Oy",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF059669)
                        )
                    }

                    if (!isAll && announcement.targetStudentNames.isNotEmpty()) {
                        val suffix = if (announcement.targetStudentNames.size > 1) {
                            " +${announcement.targetStudentNames.size - 1}"
                        } else ""
                        Text(
                            text = "• ${announcement.targetStudentNames.first()}$suffix",
                            fontSize = 10.sp,
                            color = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            Icon(
                imageVector = Icons.Default.KeyboardArrowRight,
                contentDescription = "Duyuru Detayını Aç",
                tint = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted,
                modifier = Modifier.size(22.dp)
            )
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
                            .testTag("btn_back_announcement_list")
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
                    onClick = onReportClick,
                    shape = RoundedCornerShape(8.dp),
                    color = if (isDarkTheme) Color(0x40334E68) else Color(0xFFEFF6FF),
                    border = BorderStroke(0.8.dp, if (isDarkTheme) Color(0xFF38BDF8) else Color(0xFF93C5FD)),
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .testTag("btn_announcement_report_top")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Visibility,
                            contentDescription = null,
                            tint = if (isDarkTheme) Color(0xFF38BDF8) else Color(0xFF1D4ED8),
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Rapor",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkTheme) Color(0xFF38BDF8) else Color(0xFF1D4ED8)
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
                .padding(horizontal = 16.dp, vertical = 14.dp)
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
    BentoCard(
        isDark = isDarkTheme,
        glowColor = if (announcement.targetType == AnnouncementTargetType.ALL_CLASS) BirizTurquoise else BirizAmber,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // 1. Üst Başlık: Hedef Rozeti + Tarih (Tek satırda hizalı, sıkışma veya dikey taşma olmaz)
            val isAll = announcement.targetType == AnnouncementTargetType.ALL_CLASS
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Icon(
                                imageVector = if (isAll) Icons.Default.Group else Icons.Default.Person,
                                contentDescription = null,
                                tint = if (isAll) Color(0xFF0284C7) else Color(0xFFD97706),
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isAll) "Tüm Sınıf (${resolvedDeliveredCount} Veli)" else "Özel (${announcement.targetStudentNames.size} Öğrenci)",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isAll) Color(0xFF0284C7) else Color(0xFFD97706),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Text(
                    text = CommunicationPersistenceHelper.formatDateTime(announcement.createdAt),
                    fontSize = 10.sp,
                    color = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted,
                    maxLines = 1,
                    softWrap = false
                )
            }

            // Düzenlendi Rozeti (Ayrı kompakt satır — tarihi sıkıştırmaz ve boşluk oluşturmaz)
            if (announcement.isEdited) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isDarkTheme) Color(0x30F97316) else Color(0xFFFFEDD5),
                    border = BorderStroke(0.8.dp, Color(0xFFF97316))
                ) {
                    Text(
                        text = "✏️ Düzenlendi (Okuma Sıfırlandı)",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDarkTheme) Color(0xFFFDBA74) else Color(0xFFC2410C),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            // Özel Hedef Öğrenci İsimleri
            if (announcement.targetType == AnnouncementTargetType.SPECIFIC_STUDENTS && announcement.targetStudentNames.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "🎯 Hedef: ${announcement.targetStudentNames.joinToString(", ")}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFB45309)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 2. Duyuru Başlığı
            Text(
                text = announcement.title,
                fontSize = (15 + fontOffset).sp,
                fontWeight = FontWeight.Black,
                color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary,
                lineHeight = (20 + fontOffset).sp
            )

            Spacer(modifier = Modifier.height(6.dp))

            // 3. Duyuru Metni
            Text(
                text = announcement.content,
                fontSize = (12.5 + fontOffset).sp,
                color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary,
                lineHeight = (18 + fontOffset).sp
            )

            // 4. Anket Bölümü (Eğer varsa)
            announcement.poll?.let { poll ->
                Spacer(modifier = Modifier.height(12.dp))
                PollCardComponent(
                    poll = poll,
                    students = students,
                    totalDelivered = resolvedDeliveredCount,
                    isDarkTheme = isDarkTheme,
                    fontOffset = fontOffset,
                    onVote = onVotePollOption
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 5. EYLEM BUTONLARI: WhatsApp Paylaş + Düzenle + Sil
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // WhatsApp ile Paylaş Butonu (Yeşil WhatsApp Stili)
                Button(
                    onClick = onShareWhatsApp,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("btn_share_announcement_whatsapp")
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "WhatsApp",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "WhatsApp'ta Paylaş",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Düzenle Butonu
                    Surface(
                        onClick = onEditClick,
                        shape = RoundedCornerShape(8.dp),
                        color = if (isDarkTheme) Color(0x35334E68) else Color(0xFFF1F5F9),
                        border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Düzenle",
                                tint = BirizTurquoise,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Düzenle",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isDarkTheme) Color.White else BirizNavyPrimary
                            )
                        }
                    }

                    // Sil Butonu
                    Surface(
                        onClick = onDeleteClick,
                        shape = RoundedCornerShape(8.dp),
                        color = if (isDarkTheme) Color(0x30EF4444) else Color(0xFFFEE2E2),
                        border = BorderStroke(1.dp, Color(0xFFF87171))
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Sil",
                                tint = BirizError,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Anket Bileşeni (Seçenekler, yüzdeler ve oy veren veli listesi genişleticisi)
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
        shape = RoundedCornerShape(14.dp),
        color = if (isDarkTheme) Color(0x40132238) else Color(0xFFF0FDF4),
        border = BorderStroke(1.dp, if (isDarkTheme) Color(0x5010B981) else Color(0xFF86EFAC)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Poll,
                    contentDescription = null,
                    tint = Color(0xFF10B981),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "📊 ANKET (VELİ SONUÇLARI)",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF10B981)
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = poll.question,
                fontSize = (12.5 + fontOffset).sp,
                fontWeight = FontWeight.Bold,
                color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Seçenekler (Öğretmen görünümünde yalnızca sonuç özeti — veli oylarını kirletmez)
            poll.options.forEach { option ->
                val percent = if (poll.totalVotes > 0) {
                    (option.voteCount * 100) / poll.totalVotes
                } else 0

                val isExpanded = expandedOptionId == option.id

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isDarkTheme) Color(0x301E293B) else Color.White,
                        border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = option.text,
                                    fontSize = (12 + fontOffset).sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "%$percent (${option.voteCount} Oy)",
                                    fontSize = (11 + (fontOffset / 2)).sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF10B981)
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            // İlerleme çubuğu
                            LinearProgressIndicator(
                                progress = { if (poll.totalVotes > 0) option.voteCount.toFloat() / poll.totalVotes else 0f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = Color(0xFF10B981),
                                trackColor = if (isDarkTheme) Color(0x3064748B) else Color(0xFFE2E8F0)
                            )
                        }
                    }

                    // Oy Veren Velileri Görme
                    if (option.voterParentNames.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    expandedOptionId = if (isExpanded) null else option.id
                                }
                                .padding(top = 2.dp, bottom = 4.dp, start = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isExpanded) "▾ Oy Verenleri Gizle" else "▸ Oy Veren Velileri Gör (${option.voterParentNames.size} Veli)",
                                fontSize = 10.sp,
                                color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (isExpanded) {
                            val resolvedVoters = option.voterParentNames.map { rawVoter ->
                                AnnouncementIdentityHelper.resolveDisplayLabelForTeacher(rawVoter, students)
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isDarkTheme) Color(0x300F243E) else Color(0xFFF1F5F9),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 6.dp, end = 6.dp, bottom = 6.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    resolvedVoters.forEach { voterLabel ->
                                        Text(
                                            text = "• $voterLabel",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Toplam ${poll.totalVotes} veli oy kullandı (${totalDelivered} teslim edildi)",
                fontSize = 10.sp,
                color = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted
            )
        }
    }
}

// =========================================================================
// 2. OKUNMA & TESLİM RAPORU DİYALOĞU (WHATSAPP TARZI)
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

    val reportRows = remember(announcement, students) {
        AnnouncementIdentityHelper.buildReadReportRows(announcement, students)
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = if (isDarkTheme) BirizDarkSurfaceGlass else Color.White,
            border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder),
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                // Başlık
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF38BDF8).copy(alpha = 0.15f),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.DoneAll,
                                    contentDescription = null,
                                    tint = Color(0xFF0284C7),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Okunma ve Teslim Raporu",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                            )
                            Text(
                                text = announcement.title,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted
                            )
                        }
                    }

                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Kapat",
                            tint = if (isDarkTheme) Color.White.copy(alpha = 0.7f) else BirizTextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Özet İstatistik Çubukları
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isDarkTheme) Color(0x3010B981) else Color(0xFFDCFCE7),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("Okuyan Veliler", fontSize = 10.sp, color = Color(0xFF15803D))
                            Text(
                                "$resolvedReadCount",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFF15803D)
                            )
                        }
                    }

                    val unreadCount = (resolvedDeliveredCount - resolvedReadCount).coerceAtLeast(0)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isDarkTheme) Color(0x3064748B) else Color(0xFFF1F5F9),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("Henüz Okumayan", fontSize = 10.sp, color = if (isDarkTheme) Color(0xFFCBD5E1) else Color(0xFF475569))
                            Text(
                                "$unreadCount",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black,
                                color = if (isDarkTheme) Color(0xFFCBD5E1) else Color(0xFF475569)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Veli Listesi (Okuyanlar üstte yeşil çift tik ile, okumayanlar gri ile)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 340.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(reportRows) { (displayName, isRead, readTimestamp) ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isRead) {
                                if (isDarkTheme) Color(0x25064E3B) else Color(0xFFF0FDF4)
                            } else {
                                if (isDarkTheme) Color(0x201E293B) else Color(0xFFF8FAFC)
                            },
                            border = BorderStroke(
                                0.8.dp,
                                if (isRead) Color(0xFF86EFAC) else (if (isDarkTheme) BirizDarkCardBorder else BirizBorder)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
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
                                        tint = if (isRead) Color(0xFF0284C7) else Color.Gray,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = displayName,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                                    )
                                }

                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isRead && readTimestamp != null) {
                                        CommunicationPersistenceHelper.formatCompactDateTime(readTimestamp)
                                    } else {
                                        "İletildi"
                                    },
                                    fontSize = 10.5.sp,
                                    fontWeight = if (isRead) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isRead) Color(0xFF15803D) else Color.Gray
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = BirizNavyPrimary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Kapat", fontWeight = FontWeight.Bold, color = Color.White)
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

    // Anket Alanları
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

    // Belirli Öğrencileri Seçme Modal Alt Bölümü Açık/Kapalı
    var isStudentSelectorOpen by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = if (isDarkTheme) BirizDarkSurfaceGlass else Color.White,
            border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder),
            shadowElevation = 16.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                // Başlık
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (announcementToEdit != null) "Duyuruyu Düzenle ✏️" else "Yeni Sınıf Duyurusu 📢",
                        fontSize = (15.5 + (fontOffset / 2)).sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Modal içi Punto Küçült
                        Surface(
                            onClick = { if (fontOffset > -2) onFontOffsetChange(fontOffset - 2) },
                            enabled = fontOffset > -2,
                            shape = RoundedCornerShape(8.dp),
                            color = if (fontOffset > -2) (if (isDarkTheme) Color(0x501E293B) else Color(0xFFF1F5F9)) else Color.Transparent,
                            border = BorderStroke(0.8.dp, if (fontOffset > -2) (if (isDarkTheme) BirizDarkCardBorder else BirizBorder) else Color.Transparent),
                            modifier = Modifier
                                .size(28.dp)
                                .testTag("dialog_font_decrease")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "A⁻",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (fontOffset > -2) (if (isDarkTheme) Color.White else BirizNavyPrimary) else Color.Gray
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(4.dp))

                        // Modal içi Punto Büyüt
                        Surface(
                            onClick = { if (fontOffset < 6) onFontOffsetChange(fontOffset + 2) },
                            enabled = fontOffset < 6,
                            shape = RoundedCornerShape(8.dp),
                            color = if (fontOffset < 6) (if (isDarkTheme) Color(0x501E293B) else Color(0xFFF1F5F9)) else Color.Transparent,
                            border = BorderStroke(0.8.dp, if (fontOffset < 6) (if (isDarkTheme) BirizDarkCardBorder else BirizBorder) else Color.Transparent),
                            modifier = Modifier
                                .size(28.dp)
                                .testTag("dialog_font_increase")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "A⁺",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (fontOffset < 6) (if (isDarkTheme) Color.White else BirizNavyPrimary) else Color.Gray
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Kapat",
                                tint = if (isDarkTheme) Color.White.copy(alpha = 0.7f) else BirizTextSecondary
                            )
                        }
                    }
                }

                if (announcementToEdit != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isDarkTheme) Color(0x30F97316) else Color(0xFFFFEDD5),
                        border = BorderStroke(0.8.dp, Color(0xFFF97316)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "⚠️ Düzenleme yapıldığında okundu/görüldü sayaçları sıfırlanır ve velilere yeni bildirim iletilir.",
                            fontSize = 10.5.sp,
                            color = Color(0xFFC2410C),
                            lineHeight = 14.sp,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 1. Hedef Kitle Seçimi
                    item {
                        Text(
                            text = "Hedef Kitle",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                onClick = { targetType = AnnouncementTargetType.ALL_CLASS },
                                shape = RoundedCornerShape(10.dp),
                                color = if (targetType == AnnouncementTargetType.ALL_CLASS) {
                                    if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                                } else {
                                    if (isDarkTheme) Color(0x301E293B) else Color(0xFFF1F5F9)
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "👥 Tüm Sınıf",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (targetType == AnnouncementTargetType.ALL_CLASS) {
                                        if (isDarkTheme) BirizNavyDark else Color.White
                                    } else {
                                        if (isDarkTheme) Color.White else BirizNavyPrimary
                                    },
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp)
                                )
                            }

                            Surface(
                                onClick = { targetType = AnnouncementTargetType.SPECIFIC_STUDENTS },
                                shape = RoundedCornerShape(10.dp),
                                color = if (targetType == AnnouncementTargetType.SPECIFIC_STUDENTS) {
                                    if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                                } else {
                                    if (isDarkTheme) Color(0x301E293B) else Color(0xFFF1F5F9)
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "🎯 Özel (${selectedStudentIds.size})",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (targetType == AnnouncementTargetType.SPECIFIC_STUDENTS) {
                                        if (isDarkTheme) BirizNavyDark else Color.White
                                    } else {
                                        if (isDarkTheme) Color.White else BirizNavyPrimary
                                    },
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp)
                                )
                            }
                        }

                        // Eğer özel seçildiyse öğrenci seçme butonu
                        if (targetType == AnnouncementTargetType.SPECIFIC_STUDENTS) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(
                                onClick = { isStudentSelectorOpen = !isStudentSelectorOpen },
                                shape = RoundedCornerShape(8.dp),
                                color = if (isDarkTheme) Color(0x30334E68) else Color(0xFFEFF6FF),
                                border = BorderStroke(1.dp, if (isDarkTheme) Color(0xFF38BDF8) else Color(0xFF93C5FD)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (selectedStudentIds.isEmpty()) "Öğrenci Seçiniz (Şu an boş)" else "${selectedStudentIds.size} Öğrenci Seçildi",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDarkTheme) Color(0xFF38BDF8) else Color(0xFF1D4ED8)
                                    )
                                    Icon(
                                        imageVector = if (isStudentSelectorOpen) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = null,
                                        tint = if (isDarkTheme) Color(0xFF38BDF8) else Color(0xFF1D4ED8),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            if (isStudentSelectorOpen) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 140.dp)
                                        .background(if (isDarkTheme) Color(0x400B162C) else Color(0xFFF8FAFC), RoundedCornerShape(8.dp))
                                        .padding(6.dp)
                                ) {
                                    LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        items(students) { student ->
                                            val isChecked = selectedStudentIds.contains(student.id)
                                            val isKiz = student.gender.equals("Kız", ignoreCase = true)
                                            Surface(
                                                onClick = {
                                                    if (isChecked) selectedStudentIds.remove(student.id)
                                                    else selectedStudentIds.add(student.id)
                                                },
                                                shape = RoundedCornerShape(8.dp),
                                                color = when {
                                                    isKiz -> if (isDarkTheme) Color(0x30F472B6) else Color.White
                                                    else -> if (isDarkTheme) Color(0x3038BDF8) else Color.White
                                                },
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (isChecked) BirizTurquoise else when {
                                                        isKiz -> if (isDarkTheme) Color(0xFFF472B6) else Color(0xFFFCE7F3)
                                                        else -> if (isDarkTheme) Color(0xFF38BDF8) else Color(0xFFE0F2FE)
                                                    }
                                                ),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 8.dp, vertical = 5.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Checkbox(
                                                        checked = isChecked,
                                                        onCheckedChange = { check ->
                                                            if (check) selectedStudentIds.add(student.id)
                                                            else selectedStudentIds.remove(student.id)
                                                        },
                                                        colors = CheckboxDefaults.colors(checkedColor = BirizTurquoise),
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Surface(
                                                        shape = RoundedCornerShape(4.dp),
                                                        color = if (isKiz) Color(0xFFFCE7F3) else Color(0xFFE0F2FE)
                                                    ) {
                                                        Text(
                                                            text = student.studentNumber,
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (isKiz) Color(0xFFDB2777) else Color(0xFF0284C7),
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = student.fullName,
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = if (isDarkTheme) Color.White else Color(0xFF1E293B),
                                                        modifier = Modifier.weight(1f),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = if (isKiz) "♀" else "♂",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isKiz) Color(0xFFEC4899) else Color(0xFF0EA5E9)
                                                    )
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
                            label = { Text("Duyuru Başlığı", fontSize = (12 + (fontOffset / 2)).sp) },
                            placeholder = { Text("Örn: Müze Gezisi & İzin Formları", fontSize = (12 + (fontOffset / 2)).sp) },
                            textStyle = TextStyle(
                                fontSize = (14 + fontOffset).sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                            ),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_announcement_title"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = BirizTurquoise,
                                unfocusedBorderColor = if (isDarkTheme) BirizDarkCardBorder else BirizBorder
                            )
                        )
                    }

                    // 3. Duyuru Metni
                    item {
                        OutlinedTextField(
                            value = content,
                            onValueChange = { content = it },
                            label = { Text("Duyuru Metni", fontSize = (12 + (fontOffset / 2)).sp) },
                            placeholder = { Text("Duyuru detaylarını ve açıklamaları buraya yazınız...", fontSize = (12 + (fontOffset / 2)).sp) },
                            textStyle = TextStyle(
                                fontSize = (13 + fontOffset).sp,
                                lineHeight = (18 + fontOffset).sp,
                                color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                            ),
                            minLines = 3,
                            maxLines = 6,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_announcement_content"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = BirizTurquoise,
                                unfocusedBorderColor = if (isDarkTheme) BirizDarkCardBorder else BirizBorder
                            )
                        )
                    }

                    // 4. Anket Ekleme Alanı
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isDarkTheme) Color(0x3010B981) else Color(0xFFF0FDF4),
                            border = BorderStroke(1.dp, if (isDarkTheme) Color(0x5010B981) else Color(0xFF86EFAC)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.HowToVote,
                                            contentDescription = null,
                                            tint = Color(0xFF10B981),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Bu Duyuruya Anket Ekle",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF10B981)
                                        )
                                    }

                                    Switch(
                                        checked = isPollEnabled,
                                        onCheckedChange = { isPollEnabled = it },
                                        colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF10B981))
                                    )
                                }

                                if (isPollEnabled) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = pollQuestion,
                                        onValueChange = { pollQuestion = it },
                                        label = { Text("Anket Sorusu", fontSize = (11 + (fontOffset / 2)).sp) },
                                        placeholder = { Text("Örn: Geziye katılım durumunuz nedir?", fontSize = (11 + (fontOffset / 2)).sp) },
                                        textStyle = TextStyle(
                                            fontSize = (12.5 + fontOffset).sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                                        ),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = Color(0xFF10B981)
                                        )
                                    )

                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text("Seçenekler:", fontSize = (11 + (fontOffset / 2)).sp, fontWeight = FontWeight.Bold)

                                    pollOptions.forEachIndexed { index, opt ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 3.dp),
                                             verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            OutlinedTextField(
                                                value = opt,
                                                onValueChange = { pollOptions[index] = it },
                                                placeholder = { Text("Seçenek ${index + 1}", fontSize = (11 + (fontOffset / 2)).sp) },
                                                textStyle = TextStyle(
                                                    fontSize = (12 + fontOffset).sp,
                                                    color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                                                ),
                                                singleLine = true,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (pollOptions.size > 2) {
                                                IconButton(
                                                    onClick = { pollOptions.removeAt(index) },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Close,
                                                        contentDescription = "Sil",
                                                        tint = BirizError,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (pollOptions.size < 5) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        OutlinedButton(
                                            onClick = { pollOptions.add("") },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Add,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("+ Yeni Seçenek Ekle", fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Alt Butonlar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Vazgeç", color = if (isDarkTheme) Color.White else BirizNavyPrimary)
                    }

                    Button(
                        onClick = {
                            if (title.isBlank() || content.isBlank()) return@Button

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
                        enabled = title.isNotBlank() && content.isNotBlank() && (targetType == AnnouncementTargetType.ALL_CLASS || selectedStudentIds.isNotEmpty()),
                        colors = ButtonDefaults.buttonColors(containerColor = BirizNavyPrimary),
                        modifier = Modifier
                            .weight(1.3f)
                            .testTag("btn_save_announcement")
                    ) {
                        Text(
                            text = if (announcementToEdit != null) "Değişiklikleri Kaydet" else "Duyuruyu Yayınla",
                            fontWeight = FontWeight.Bold,
                            color = Color.White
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

            // Tek Satırda: Arama Kutusu + Toplu Mesaj Gönder Butonu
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
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Ara",
                            tint = BirizTurquoise,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = if (searchQuery.isNotBlank()) {
                        {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Aramayı temizle",
                                    tint = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    } else null,
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("input_search_parent_messages"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BirizTurquoise,
                        unfocusedBorderColor = if (isDarkTheme) BirizDarkCardBorder else BirizBorder,
                        focusedContainerColor = if (isDarkTheme) Color(0x280B162C) else Color.White,
                        unfocusedContainerColor = if (isDarkTheme) Color(0x1E0B162C) else Color.White
                    ),
                    shape = RoundedCornerShape(12.dp)
                )

                Surface(
                    onClick = onOpenBulkMessage,
                    shape = RoundedCornerShape(12.dp),
                    color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .heightIn(min = 52.dp)
                        .testTag("btn_open_bulk_message")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Groups,
                            contentDescription = "Toplu Mesaj Gönder",
                            tint = if (isDarkTheme) BirizNavyDark else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(verticalArrangement = Arrangement.Center) {
                            Text(
                                text = "Toplu Mesaj",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDarkTheme) BirizNavyDark else Color.White,
                                maxLines = 1
                            )
                            Text(
                                text = "$linkedRecipientCount Veli",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isDarkTheme) BirizNavyDark.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.82f),
                                maxLines = 1
                            )
                        }
                    }
                }

                // Çoklu / Toplu Kalıcı Mesaj Temizleme Butonu
                Surface(
                    onClick = onOpenBulkClearChats,
                    shape = RoundedCornerShape(12.dp),
                    color = if (isDarkTheme) Color(0x33EF4444) else Color(0xFFFEF2F2),
                    border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.45f)),
                    modifier = Modifier
                        .heightIn(min = 52.dp)
                        .testTag("btn_open_bulk_clear_chats")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = "Mesajları Temizle",
                            tint = Color(0xFFEF4444),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Temizle",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFEF4444),
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // 24 Saat Otomatik Silinme Bilgilendirme Şeridi
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isDarkTheme) Color(0x2838BDF8) else Color(0xFFEFF6FF),
                border = BorderStroke(
                    0.8.dp,
                    if (isDarkTheme) Color(0x5538BDF8) else Color(0xFFBFDBFE)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("banner_teacher_chat_24h_policy")
            ) {
                Text(
                    text = "⏱️ Gizlilik ve hız için tüm veli mesajları 24 saat sonra otomatik olarak silinir. İsterseniz 'Temizle' ile seçili veya tüm sohbetleri anında kalıcı olarak temizleyebilirsiniz.",
                    fontSize = 10.5.sp,
                    lineHeight = 14.5.sp,
                    color = if (isDarkTheme) Color(0xFFBAE6FD) else Color(0xFF1E3A8A),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Filtre Sekmeleri (Tümü / Okunmamış / Bağlı Veliler / Bağlı Olmayan)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val filterChips = listOf(
                    Triple(0, "Tümü (${students.size})", false),
                    Triple(1, "Okunmamış ($unreadStudentsCount)", true),
                    Triple(2, "Bağlı Veliler ($activeCount)", false),
                    Triple(3, "Bağlı Olmayan ($inactiveCount)", false)
                )
                filterChips.forEach { (index, label, isUnreadChip) ->
                    val isSelected = selectedFilterIndex == index
                    val highlightGreen = isUnreadChip && unreadStudentsCount > 0
                    Surface(
                        onClick = { selectedFilterIndex = index },
                        shape = RoundedCornerShape(20.dp),
                        color = when {
                            isSelected && isUnreadChip -> Color(0xFF059669)
                            isSelected -> if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                            highlightGreen -> if (isDarkTheme) Color(0x3510B981) else Color(0xFFECFDF5)
                            else -> if (isDarkTheme) Color(0x250B162C) else Color(0xFFF1F5F9)
                        },
                        border = BorderStroke(
                            1.dp,
                            when {
                                isSelected && isUnreadChip -> Color(0xFF10B981)
                                isSelected -> if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                                highlightGreen -> Color(0xFF34D399)
                                else -> if (isDarkTheme) BirizDarkCardBorder else BirizBorder
                            }
                        ),
                        modifier = Modifier.testTag("filter_messages_chip_$index")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (highlightGreen && !isSelected) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF10B981))
                                )
                            }
                            Text(
                                text = label,
                                fontSize = 11.5.sp,
                                fontWeight = if (isSelected || highlightGreen) FontWeight.Bold else FontWeight.Medium,
                                color = when {
                                    isSelected && isUnreadChip -> Color.White
                                    isSelected -> if (isDarkTheme) BirizNavyDark else Color.White
                                    highlightGreen -> if (isDarkTheme) Color(0xFF6EE7B7) else Color(0xFF047857)
                                    else -> if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
                                }
                            )
                        }
                    }
                }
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
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (activeFilterMode == TeacherMessageInboxHelper.InboxFilterMode.UNREAD_ONLY) {
                                    "Harika! Okunmamış veli mesajınız bulunmuyor."
                                } else {
                                    "Aramanıza uygun öğrenci veya veli hesabı bulunamadı."
                                },
                                fontSize = 12.5.sp,
                                color = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted
                            )
                        }
                    }
                } else {
                    if (unreadItems.isNotEmpty()) {
                        item(key = "header_unread_queue") {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isDarkTheme) Color(0x2810B981) else Color(0xFFD1FAE5),
                                border = BorderStroke(
                                    1.dp,
                                    if (isDarkTheme) Color(0x6034D399) else Color(0xFF6EE7B7)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFF10B981))
                                        )
                                        Text(
                                            text = "Okunmamış Mesajlar (${unreadItems.size} Öğrenci • $totalUnreadMessagesCount Mesaj)",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isDarkTheme) Color(0xFFA7F3D0) else Color(0xFF065F46)
                                        )
                                    }
                                    Text(
                                        text = "En eski üstte",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDarkTheme) Color(0xFF6EE7B7) else Color(0xFF047857)
                                    )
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
                                    .padding(top = 4.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HorizontalDivider(
                                    modifier = Modifier.weight(1f),
                                    color = if (isDarkTheme) BirizDarkCardBorder else BirizBorder
                                )
                                Text(
                                    text = "Sınıf Listesi",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted
                                )
                                HorizontalDivider(
                                    modifier = Modifier.weight(1f),
                                    color = if (isDarkTheme) BirizDarkCardBorder else BirizBorder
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
        shape = RoundedCornerShape(14.dp),
        color = if (isDarkTheme) Color(0x181E293B) else Color(0xFFF8FAFC),
        border = BorderStroke(1.dp, if (isDarkTheme) Color(0x35334155) else Color(0xFFE2E8F0)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Pasif Profil Rozeti (Muted Gri)
            Surface(
                shape = CircleShape,
                color = if (isDarkTheme) Color(0x30334155) else Color(0xFFE2E8F0),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = student.studentNumber,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                // Öğrenci Adı Soyadı (Tam genişlik, sıkışmaz)
                Text(
                    text = student.fullName,
                    fontSize = (13.5 + (fontOffset / 2)).sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isDarkTheme) BirizDarkTextSecondary else Color(0xFF334155),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(3.dp))

                // İsmin Altında: Bağlı Veli Yok (Pasif) Rozeti ve Bilgisi
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (isDarkTheme) Color(0x2564748B) else Color(0xFFF1F5F9),
                        border = BorderStroke(0.8.dp, if (isDarkTheme) Color(0x4064748B) else Color(0xFFCBD5E1))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.LinkOff,
                                contentDescription = null,
                                tint = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B),
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Bağlı Veli Yok (Pasif)",
                                fontSize = (10 + (fontOffset / 2)).sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)
                            )
                        }
                    }

                    Text(
                        text = "• Katılım kodu bekliyor",
                        fontSize = (10 + (fontOffset / 2)).sp,
                        color = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Kodu Gör Butonu
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isDarkTheme) Color(0x300284C7) else Color(0xFFEFF6FF),
                border = BorderStroke(1.dp, if (isDarkTheme) Color(0x500284C7) else Color(0xFFBFDBFE))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = null,
                        tint = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Kodu Gör",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                    )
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

    val cardContainerColor = when (visualState) {
        TeacherMessageInboxHelper.StudentChatVisualState.HAS_UNREAD ->
            if (isDarkTheme) Color(0xFF0D2E25) else Color(0xFFECFDF5)
        TeacherMessageInboxHelper.StudentChatVisualState.READ_CONVERSATION ->
            if (isDarkTheme) Color(0xFF2B230E) else Color(0xFFFEF7C3)
        TeacherMessageInboxHelper.StudentChatVisualState.NO_MESSAGES ->
            if (isDarkTheme) Color(0x250B162C) else Color.White
    }

    val cardBorderColor = when (visualState) {
        TeacherMessageInboxHelper.StudentChatVisualState.HAS_UNREAD ->
            if (isDarkTheme) Color(0xFF34D399) else Color(0xFF10B981)
        TeacherMessageInboxHelper.StudentChatVisualState.READ_CONVERSATION ->
            if (isDarkTheme) Color(0xAAF59E0B) else Color(0xFFEAB308)
        TeacherMessageInboxHelper.StudentChatVisualState.NO_MESSAGES ->
            if (isDarkTheme) BirizDarkCardBorder else BirizBorder
    }

    val cardBorderWidth = when (visualState) {
        TeacherMessageInboxHelper.StudentChatVisualState.HAS_UNREAD -> 1.6.dp
        TeacherMessageInboxHelper.StudentChatVisualState.READ_CONVERSATION -> 1.2.dp
        TeacherMessageInboxHelper.StudentChatVisualState.NO_MESSAGES -> 1.dp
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
        border = BorderStroke(cardBorderWidth, cardBorderColor),
        shadowElevation = when (visualState) {
            TeacherMessageInboxHelper.StudentChatVisualState.HAS_UNREAD -> 3.dp
            TeacherMessageInboxHelper.StudentChatVisualState.READ_CONVERSATION -> 1.5.dp
            TeacherMessageInboxHelper.StudentChatVisualState.NO_MESSAGES -> 1.dp
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("student_chat_card_${student.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Öğrenci Profil Numarası
            Surface(
                shape = CircleShape,
                color = when (visualState) {
                    TeacherMessageInboxHelper.StudentChatVisualState.HAS_UNREAD ->
                        if (isDarkTheme) Color(0xFF065F46) else Color(0xFFD1FAE5)
                    TeacherMessageInboxHelper.StudentChatVisualState.READ_CONVERSATION ->
                        if (isDarkTheme) Color(0x45B45309) else Color(0xFFFDE68A)
                    TeacherMessageInboxHelper.StudentChatVisualState.NO_MESSAGES ->
                        if (isDarkTheme) {
                            if (isKiz) Color(0x30DB2777) else Color(0x300284C7)
                        } else {
                            if (isKiz) Color(0xFFFCE7F3) else Color(0xFFE0F2FE)
                        }
                },
                border = BorderStroke(
                    1.2.dp,
                    when (visualState) {
                        TeacherMessageInboxHelper.StudentChatVisualState.HAS_UNREAD -> Color(0xFF10B981)
                        TeacherMessageInboxHelper.StudentChatVisualState.READ_CONVERSATION -> Color(0xFFD97706)
                        TeacherMessageInboxHelper.StudentChatVisualState.NO_MESSAGES ->
                            if (isKiz) Color(0xFFF472B6) else Color(0xFF38BDF8)
                    }
                ),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = student.studentNumber,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Black,
                        color = when (visualState) {
                            TeacherMessageInboxHelper.StudentChatVisualState.HAS_UNREAD ->
                                if (isDarkTheme) Color(0xFFECFDF5) else Color(0xFF065F46)
                            TeacherMessageInboxHelper.StudentChatVisualState.READ_CONVERSATION ->
                                if (isDarkTheme) Color(0xFFFEF3C7) else Color(0xFF92400E)
                            TeacherMessageInboxHelper.StudentChatVisualState.NO_MESSAGES ->
                                if (isKiz) Color(0xFFDB2777) else Color(0xFF0284C7)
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
                                if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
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
                                    if (isDarkTheme) Color(0xFF6EE7B7) else Color(0xFF047857)
                                TeacherMessageInboxHelper.StudentChatVisualState.READ_CONVERSATION ->
                                    if (isDarkTheme) Color(0xFFFCD34D) else Color(0xFF92400E)
                                TeacherMessageInboxHelper.StudentChatVisualState.NO_MESSAGES ->
                                    if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(3.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (totalUnread > 0) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isDarkTheme) Color(0xFF10B981) else Color(0xFF059669)
                        ) {
                            Text(
                                text = "$totalUnread Yeni",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Black,
                                color = if (isDarkTheme) Color(0xFF022C22) else Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    } else if (visualState == TeacherMessageInboxHelper.StudentChatVisualState.READ_CONVERSATION) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isDarkTheme) Color(0x40F59E0B) else Color(0xFFFDE68A)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DoneAll,
                                    contentDescription = "Okundu",
                                    tint = if (isDarkTheme) Color(0xFFFCD34D) else Color(0xFF92400E),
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
                            shape = RoundedCornerShape(6.dp),
                            color = if (isDarkTheme) Color(0x300284C7) else Color(0xFFE0F2FE)
                        ) {
                            Text(
                                text = "${parents.size} Veli",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Text(
                        text = latestStudentMessage?.text ?: "Sohbet başlatmak için dokunun",
                        fontSize = (10.5 + (fontOffset / 2)).sp,
                        fontWeight = if (totalUnread > 0) FontWeight.SemiBold else FontWeight.Normal,
                        color = when (visualState) {
                            TeacherMessageInboxHelper.StudentChatVisualState.HAS_UNREAD ->
                                if (isDarkTheme) Color(0xFFA7F3D0) else Color(0xFF065F46)
                            TeacherMessageInboxHelper.StudentChatVisualState.READ_CONVERSATION ->
                                if (isDarkTheme) Color(0xFFFDE68A).copy(alpha = 0.88f) else Color(0xFF78350F)
                            TeacherMessageInboxHelper.StudentChatVisualState.NO_MESSAGES ->
                                if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Sağda: Bağlı Veli Sayısı Kadar İkon (doğrudan o velinin sohbetini açar; uzun basma ile detay balonu)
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

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = if (isDarkTheme) BirizDarkSurfaceGlass else Color.White,
            border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder),
            shadowElevation = 8.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isDarkTheme) Color(0x30D97706) else Color(0xFFFEF3C7),
                    modifier = Modifier.size(52.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.LinkOff,
                            contentDescription = null,
                            tint = BirizAmber,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Bağlı Veli Hesabı Yok (Pasif)",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "${student.studentNumber} ${student.fullName}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isDarkTheme) BirizTurquoise else Color(0xFF0284C7)
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Bu öğrenci adına sisteme henüz bir veli Google hesabı bağlanmamıştır. Öğretmen-veli mesajlaşması resmi tarafı belirli olan Google hesapları ile yapılır. Velinizin sisteme katılabilmesi için katılım kodunu paylaşabilirsiniz.",
                    fontSize = 12.sp,
                    color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary,
                    textAlign = TextAlign.Center,
                    lineHeight = 16.sp
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Veli Katılım Kodu Kutusu
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isDarkTheme) Color(0x35D97706) else Color(0xFFFEF9C3),
                    border = BorderStroke(1.2.dp, Color(0xFFFBBF24)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp, horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "VELİ KATILIM KODU",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFB45309)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = cleanCode,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFF92400E)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Kodu Kopyala & Veliye Paylaş Butonu
                Button(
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
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                        contentColor = if (isDarkTheme) BirizNavyDark else Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "Kodu Kopyala & Veliye Paylaş", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(text = "Kapat", fontSize = 12.sp)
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
            .background(if (isDarkTheme) Color(0xFF091427) else Color(0xFFEFEAE2))
            .imePadding()
            .navigationBarsPadding()
    ) {
        // WhatsApp Tarzı Üst Başlık Barı (veya Seçim Modu İşlem Barı)
        Surface(
            color = if (isSelectionMode) {
                if (isDarkTheme) Color(0xFF0F2F3C) else BirizNavyDark
            } else {
                if (isDarkTheme) BirizDarkSurfaceGlass else BirizNavyPrimary
            },
            modifier = Modifier.fillMaxWidth(),
            shadowElevation = 4.dp
        ) {
            if (isSelectionMode) {
                val selectedMsgs = messages.filter { it.id in selectedMessageIds }
                val copyableText = selectedMsgs
                    .filter { !it.isDeletedForEveryone && it.text.isNotBlank() }
                    .joinToString("\n") { it.text }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            selectedMessageIds = emptySet()
                            isSelectionMode = false
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Seçimi Kapat",
                            tint = Color.White
                        )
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
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("btn_teacher_delete_selected_messages")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Seçilenleri Sil",
                            tint = Color(0xFFFCA5A5)
                        )
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Geri",
                                tint = Color.White
                            )
                        }

                        Surface(
                            shape = CircleShape,
                            color = if (isKiz) Color(0xFFF472B6) else Color(0xFF38BDF8),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = student.studentNumber,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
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
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (isParentOnline) Color(0x3010B981) else Color(0x30FFFFFF),
                                    modifier = Modifier.testTag("badge_teacher_parent_presence")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(if (isParentOnline) Color(0xFF34D399) else Color(0xFFCBD5E1))
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (isParentOnline) "Bağlı" else "Bağlı değil",
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isParentOnline) Color(0xFF6EE7B7) else Color.White.copy(alpha = 0.85f),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "${parentAccount.email} • ${student.studentNumber} ${student.fullName}",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = Color.White.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Arama Butonu
                        IconButton(
                            onClick = {
                                isSearchOpen = !isSearchOpen
                                if (!isSearchOpen) searchQuery = ""
                            },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Sohbette Ara",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // Punto Boyutu Küçült (A⁻)
                        Surface(
                            onClick = { if (fontOffset > -2) onFontOffsetChange(fontOffset - 2) },
                            enabled = fontOffset > -2,
                            shape = RoundedCornerShape(8.dp),
                            color = if (fontOffset > -2) Color(0x35FFFFFF) else Color(0x15FFFFFF),
                            modifier = Modifier
                                .size(28.dp)
                                .testTag("chat_font_decrease")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "A⁻",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (fontOffset > -2) Color.White else Color.White.copy(alpha = 0.4f)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(3.dp))

                        // Punto Boyutu Büyüt (A⁺)
                        Surface(
                            onClick = { if (fontOffset < 6) onFontOffsetChange(fontOffset + 2) },
                            enabled = fontOffset < 6,
                            shape = RoundedCornerShape(8.dp),
                            color = if (fontOffset < 6) Color(0x35FFFFFF) else Color(0x15FFFFFF),
                            modifier = Modifier
                                .size(28.dp)
                                .testTag("chat_font_increase")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "A⁺",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (fontOffset < 6) Color.White else Color.White.copy(alpha = 0.4f)
                                )
                            }
                        }

                        // Sohbet Seçenekleri Menüsü (⋮)
                        Box {
                            IconButton(
                                onClick = { showOverflowMenu = true },
                                modifier = Modifier
                                    .size(40.dp)
                                    .testTag("btn_teacher_chat_menu")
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
                                        Toast.makeText(context, "Silmek istediğiniz mesajlara dokunun veya uzun basın", Toast.LENGTH_SHORT).show()
                                    }
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Sohbet Geçmişini Temizle", color = Color(0xFFEF4444)) },
                                    leadingIcon = { Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = Color(0xFFEF4444)) },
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
                                    Text("Mesajlarda ara...", fontSize = 12.5.sp, color = Color.White.copy(alpha = 0.7f))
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
                                                fontWeight = FontWeight.Bold,
                                                color = BirizTurquoise,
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
                                    focusedBorderColor = BirizTurquoise,
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.35f),
                                    cursorColor = BirizTurquoise
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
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
            // Şifreleme ve 24 Saat Otomatik Silinme Bilgi Kartı
            item {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isDarkTheme) Color(0x401E293B) else Color(0x90FFFBEB),
                        modifier = Modifier
                            .padding(vertical = 4.dp)
                            .testTag("banner_teacher_thread_24h_policy")
                    ) {
                        Text(
                            text = "⏱️ Bu görüşme yalnızca sınıf öğretmeni ve veli (${parentAccount.email}) arasındadır. Mesajlar 24 saat sonra otomatik olarak silinir. Yanıtlamak için sağa kaydırın; tepki ve bilgi için basılı tutun.",
                            fontSize = 10.sp,
                            color = if (isDarkTheme) BirizDarkTextMuted else Color(0xFF92400E),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            textAlign = TextAlign.Center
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
                            color = if (isDarkTheme) Color(0x401E293B) else Color.White.copy(alpha = 0.9f),
                            border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder)
                        ) {
                            Text(
                                text = if (isSearchOpen && searchQuery.isNotBlank()) {
                                    "🔍 \"$searchQuery\" ile eşleşen mesaj bulunamadı."
                                } else {
                                    "💬 Gösterilecek mesaj bulunmuyor.\nAşağıdan mesaj yazarak veli ile anlık sohbeti başlatabilirsiniz."
                                },
                                fontSize = 12.sp,
                                color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary,
                                textAlign = TextAlign.Center,
                                lineHeight = 18.sp,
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
                                    fontSize = 10.5.sp,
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
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isDarkTheme) Color(0x33F59E0B) else Color(0xFFFEF3C7),
                                border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.45f)),
                                modifier = Modifier.testTag("teacher_cleared_notice_pill")
                            ) {
                                Text(
                                    text = "🧹 Bu sohbetin mesaj geçmişi tarafınızdan kalıcı olarak temizlendi • ${CommunicationPersistenceHelper.formatTime(msg.timestamp)}",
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
                            "Mesajları yalnızca kendi ekranınızdan silebilirsiniz (velideki mesaj kalır) veya her iki taraftan da kaldırabilirsiniz."
                        } else {
                            "Seçilen mesajlar yalnızca sizin öğretmen sohbet geçmişinizden silinecek. Velinin sohbet geçmişi silinmez."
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
            containerColor = if (isDarkTheme) BirizDarkSurfaceGlass else Color.White,
            title = { Text("Sohbet Geçmişini Temizle", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Bu sohbeti nasıl temizlemek istersiniz?",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Button(
                        onClick = {
                            showClearHistoryDialog = false
                            selectedMessageIds = emptySet()
                            isSelectionMode = false
                            onPermanentlyClearThisChat()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_permanently_clear_single_chat")
                    ) {
                        Text("Kalıcı Temizle (Veliye Bildir)", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = "Mesajlar veritabanından kalıcı olarak silinir ve veliye 'Bu sohbetin mesaj geçmişi öğretmeniniz tarafından temizlendi.' bilgisi gösterilir.",
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
                    )
                    OutlinedButton(
                        onClick = {
                            showClearHistoryDialog = false
                            selectedMessageIds = emptySet()
                            isSelectionMode = false
                            onClearChatHistoryForMe()
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Yalnızca Benden Gizle", fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) { Text("Vazgeç") }
            }
        )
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

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (isDarkTheme) BirizDarkSurfaceGlass else Color.White,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteSweep,
                    contentDescription = null,
                    tint = Color(0xFFEF4444)
                )
                Text(
                    text = if (confirmClearAllStep) "Tüm Mesajları Temizle?" else "Mesajları Kalıcı Temizle",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp
                )
            }
        },
        text = {
            if (confirmClearAllStep) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Sınıftaki tüm veli sohbet içerikleri ($totalRealMessages aktif mesaj ve varsa eski kayıtlar) veritabanından kalıcı olarak silinecektir.",
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isDarkTheme) Color(0x33F59E0B) else Color(0xFFFEF3C7)
                    ) {
                        Text(
                            text = "ℹ️ Mesajı silinen her velinin sohbet ekranında 'Bu sohbetin mesaj geçmişi öğretmeniniz tarafından temizlendi.' bilgisi görünecektir.",
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF92400E),
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isDarkTheme) Color(0x25EF4444) else Color(0xFFFEF2F2),
                        border = BorderStroke(0.8.dp, Color(0xFFEF4444).copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = "Seçilen sohbetler veritabanından kalıcı olarak silinir ve ilgili velilere mesajların öğretmenleri tarafından temizlendiği bilgisi gösterilir.",
                            fontSize = 11.sp,
                            lineHeight = 15.5.sp,
                            color = if (isDarkTheme) Color(0xFFFECACA) else Color(0xFF991B1B),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }

                    // Hızlı İşlem Satırı: Tümünü Seç / Tüm Sınıfı Temizle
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
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_bulk_clear_select_all")
                        ) {
                            Text(
                                text = if (selectedIds.isNotEmpty() && selectedIds.size >= studentsWithMessages.size && studentsWithMessages.isNotEmpty()) {
                                    "Seçimi Kaldır"
                                } else {
                                    "Mesajlıları Seç (${studentsWithMessages.size})"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            onClick = { confirmClearAllStep = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_bulk_clear_all_class")
                        ) {
                            Text(
                                text = "Tüm Sınıfı Temizle",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (sortedStudents.isEmpty()) {
                        Text(
                            text = "Sınıfta kayıtlı öğrenci bulunmuyor.",
                            fontSize = 12.sp,
                            color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(sortedStudents, key = { it.id }) { student ->
                                val msgCount = realMessagesByStudent[student.id]?.size ?: 0
                                val isChecked = student.id in selectedIds
                                Surface(
                                    onClick = {
                                        selectedIds = if (isChecked) selectedIds - student.id else selectedIds + student.id
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isChecked) {
                                        if (isDarkTheme) Color(0x30EF4444) else Color(0xFFFEF2F2)
                                    } else {
                                        if (isDarkTheme) Color(0x201E293B) else Color(0xFFF8FAFC)
                                    },
                                    border = BorderStroke(
                                        0.8.dp,
                                        if (isChecked) Color(0xFFEF4444).copy(alpha = 0.55f)
                                        else if (isDarkTheme) BirizDarkCardBorder else BirizBorder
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
                                            colors = CheckboxDefaults.colors(checkedColor = Color(0xFFEF4444))
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${student.studentNumber}. ${student.fullName}",
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val parentLabel = student.parentName?.takeIf { it.isNotBlank() }
                                                ?: student.allLinkedParents.firstOrNull()?.name?.takeIf { it.isNotBlank() }
                                                ?: "Veli"
                                            Text(
                                                text = parentLabel,
                                                fontSize = 10.5.sp,
                                                color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (msgCount > 0) Color(0x22EF4444) else if (isDarkTheme) Color(0x331E293B) else Color(0xFFE2E8F0)
                                        ) {
                                            Text(
                                                text = if (msgCount > 0) "$msgCount mesaj" else "Boş",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (msgCount > 0) Color(0xFFEF4444) else if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (confirmClearAllStep) {
                Button(
                    onClick = onConfirmClearAll,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("btn_confirm_clear_all_chats")
                ) {
                    Text("Evet, Tümünü Sil", color = Color.White, fontWeight = FontWeight.ExtraBold)
                }
            } else {
                Button(
                    onClick = { onConfirmClearSelected(selectedIds) },
                    enabled = selectedIds.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("btn_confirm_clear_selected_chats")
                ) {
                    Text(
                        text = if (selectedIds.isEmpty()) {
                            "Seçilenleri Temizle"
                        } else {
                            "Temizle (${selectedIds.size} kişi / $selectedMessageCount)"
                        },
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    if (confirmClearAllStep) confirmClearAllStep = false else onDismiss()
                }
            ) {
                Text(if (confirmClearAllStep) "Geri" else "Vazgeç")
            }
        }
    )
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
        shape = RoundedCornerShape(12.dp),
        color = if (isDarkTheme) Color(0x350F243E) else Color(0xFFF1F5F9),
        border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "🔍 Punto (Yazı Boyutu):",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Küçült Tuşu (A⁻)
                Surface(
                    onClick = onDecrease,
                    enabled = fontOffset > -2,
                    shape = RoundedCornerShape(8.dp),
                    color = if (fontOffset > -2) {
                        if (isDarkTheme) Color(0x501E293B) else Color.White
                    } else {
                        if (isDarkTheme) Color(0x201E293B) else Color(0xFFE2E8F0)
                    },
                    border = BorderStroke(
                        0.8.dp,
                        if (fontOffset > -2) (if (isDarkTheme) BirizDarkCardBorder else BirizBorder) else Color.Transparent
                    ),
                    modifier = Modifier
                        .size(32.dp)
                        .testTag("btn_font_decrease")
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

                // Seviye Göstergesi
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isDarkTheme) Color(0x400284C7) else Color(0xFFE0F2FE),
                    border = BorderStroke(0.8.dp, if (isDarkTheme) Color(0xFF38BDF8) else Color(0xFF7DD3FC)),
                    modifier = Modifier.testTag("badge_font_level")
                ) {
                    Text(
                        text = when (fontOffset) {
                            -2 -> "Küçük (-2)"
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

                // Büyüt Tuşu (A⁺)
                Surface(
                    onClick = onIncrease,
                    enabled = fontOffset < 6,
                    shape = RoundedCornerShape(8.dp),
                    color = if (fontOffset < 6) {
                        if (isDarkTheme) Color(0x501E293B) else Color.White
                    } else {
                        if (isDarkTheme) Color(0x201E293B) else Color(0xFFE2E8F0)
                    },
                    border = BorderStroke(
                        0.8.dp,
                        if (fontOffset < 6) (if (isDarkTheme) BirizDarkCardBorder else BirizBorder) else Color.Transparent
                    ),
                    modifier = Modifier
                        .size(32.dp)
                        .testTag("btn_font_increase")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "A⁺",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Black,
                            color = if (fontOffset < 6) (if (isDarkTheme) Color.White else BirizNavyPrimary) else Color.Gray
                        )
                    }
                }
            }
        }
    }
}
