package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Book
import com.example.data.model.ClassRoom
import com.example.data.model.LibraryBookRequest
import com.example.data.model.LibraryRequestStatus
import com.example.data.model.ReadingRecord
import com.example.data.model.Student
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizDarkBgBottom
import com.example.ui.theme.BirizDarkBgTop
import com.example.ui.theme.BirizError
import com.example.ui.theme.BirizGold
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizSuccess
import com.example.ui.theme.BirizTurquoise
import com.example.ui.viewmodel.DashboardSubPage
import com.example.util.FirestoreQuotaGuard
import com.example.util.LibraryPersistenceHelper
import com.example.util.LibraryRequestPersistenceHelper
import com.example.util.OverdueBookReminderHelper
import com.example.util.ReadingPaceAnalysisHelper
import com.example.util.TurkishTextHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LibrarySubScreen(
    classRoom: ClassRoom,
    students: List<Student>,
    currentSubPage: DashboardSubPage = DashboardSubPage.KITAPLIK_LISTE,
    isDarkTheme: Boolean = false,
    onSelectSubPage: (DashboardSubPage) -> Unit = {},
    onBackToClassList: () -> Unit
) {
    BackHandler { onBackToClassList() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var books by remember { mutableStateOf<List<Book>>(emptyList()) }
    var records by remember { mutableStateOf<List<ReadingRecord>>(emptyList()) }
    var libraryRequests by remember { mutableStateOf<List<LibraryBookRequest>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    // 0: Envanter, 1: Ödünç & İade Geçmişi, 2: Okuma Analitiği, 3: Veli Kitap İstekleri, 4: Güncel Okuma Durumları
    var selectedTab by remember {
        mutableIntStateOf(
            when (currentSubPage) {
                DashboardSubPage.KITAPLIK_KAYITLAR -> 1
                DashboardSubPage.KITAPLIK_DEGERLENDIRME -> 2
                DashboardSubPage.KITAPLIK_ISTEKLER -> 3
                DashboardSubPage.KITAPLIK_GUNCEL_DURUM -> 4
                else -> 0
            }
        )
    }

    LaunchedEffect(currentSubPage) {
        val targetTab = when (currentSubPage) {
            DashboardSubPage.KITAPLIK_KAYITLAR -> 1
            DashboardSubPage.KITAPLIK_DEGERLENDIRME -> 2
            DashboardSubPage.KITAPLIK_ISTEKLER -> 3
            DashboardSubPage.KITAPLIK_GUNCEL_DURUM -> 4
            else -> 0
        }
        if (selectedTab != targetTab) {
            selectedTab = targetTab
        }
    }

    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("TÜMÜ") }
    var viewMode by remember { mutableStateOf("GRID") }
    var selectedStudentFilterId by remember { mutableStateOf<String?>(null) }

    var showAddEditDialog by remember { mutableStateOf(false) }
    var bookToEdit by remember { mutableStateOf<Book?>(null) }
    var showBorrowDialog by remember { mutableStateOf(false) }
    var bookToBorrow by remember { mutableStateOf<Book?>(null) }
    var showReturnDialog by remember { mutableStateOf(false) }
    var bookToReturn by remember { mutableStateOf<Book?>(null) }
    var showBatchClassReadDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showReadingPaceReportDialog by remember { mutableStateOf(false) }
    var paceDialogInitialStudentId by remember { mutableStateOf<String?>(null) }
    var paceApprovalRevision by remember { mutableIntStateOf(0) }
    var bookToDelete by remember { mutableStateOf<Book?>(null) }
    var recordToDelete by remember { mutableStateOf<ReadingRecord?>(null) }

    var isSelectionMode by remember { mutableStateOf(false) }
    var selectedBookIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showBulkDeleteConfirmDialog by remember { mutableStateOf(false) }
    var showClearReadingHistoryDialog by remember { mutableStateOf(false) }
    var showOverdueReminderDialog by remember { mutableStateOf(false) }
    var overdueThresholdDays by remember { mutableIntStateOf(OverdueBookReminderHelper.DEFAULT_OVERDUE_DAYS) }

    var isSyncingRequests by remember { mutableStateOf(false) }
    var pendingOutboxCount by remember(classRoom.id) {
        mutableIntStateOf(LibraryRequestPersistenceHelper.getPendingOutboxCount(context, classRoom.id))
    }
    var needsQuotaRecovery by remember(classRoom.id) {
        mutableStateOf(
            FirestoreQuotaGuard.hasDomainNeedsRecovery(
                context,
                classRoom.id,
                LibraryRequestPersistenceHelper.DOMAIN_LIBRARY_REQUESTS
            )
        )
    }
    var isQuotaCoolingDown by remember {
        mutableStateOf(FirestoreQuotaGuard.isForegroundCoolingDown())
    }
    var requestSyncBannerMsg by remember(classRoom.id) { mutableStateOf<String?>(null) }
    var requestActionFeedback by remember(classRoom.id) { mutableStateOf<Pair<Boolean, String>?>(null) }

    fun refreshSyncIndicators() {
        pendingOutboxCount = LibraryRequestPersistenceHelper.getPendingOutboxCount(context, classRoom.id)
        needsQuotaRecovery = FirestoreQuotaGuard.hasDomainNeedsRecovery(
            context,
            classRoom.id,
            LibraryRequestPersistenceHelper.DOMAIN_LIBRARY_REQUESTS
        )
        isQuotaCoolingDown = FirestoreQuotaGuard.isForegroundCoolingDown()
    }

    fun refreshData() {
        books = LibraryPersistenceHelper.loadBooks(context, classRoom.id)
        records = LibraryPersistenceHelper.loadReadingRecords(context, classRoom.id)
        libraryRequests = LibraryRequestPersistenceHelper.loadRequests(context, classRoom.id)
        refreshSyncIndicators()
        isLoading = false
    }

    LaunchedEffect(classRoom.id, students.size) {
        if (classRoom.id.isNotBlank()) {
            val report = LibraryPersistenceHelper.cleanupStaleAndOrphanedLibraryData(
                context = context,
                classId = classRoom.id,
                validStudents = students,
                resequenceNumbers = false
            )
            if (report.hasChanges) {
                refreshData()
            }
        }
    }

    DisposableEffect(classRoom.id) {
        refreshData()
        val booksListener = LibraryPersistenceHelper.observeFirestoreBooksSummaryForParent(context, classRoom.id) { updatedBooks ->
            books = updatedBooks
            isLoading = false
        }
        val recordsListener = LibraryPersistenceHelper.observeFirestoreReadingRecords(context, classRoom.id) { updatedRecords ->
            records = updatedRecords
        }
        val localRequestsListener = LibraryRequestPersistenceHelper.observeLocalRequests(context, classRoom.id) { updatedRequests ->
            libraryRequests = updatedRequests
            refreshSyncIndicators()
        }
        val requestsListener = LibraryRequestPersistenceHelper.observeFirestoreRequests(context, classRoom.id) { updatedRequests ->
            libraryRequests = updatedRequests
            refreshSyncIndicators()
        }
        onDispose {
            booksListener?.remove()
            recordsListener?.remove()
            localRequestsListener.remove()
            requestsListener?.remove()
        }
    }

    LaunchedEffect(classRoom.id, selectedTab) {
        if (classRoom.id.isBlank() || classRoom.id == "default") return@LaunchedEffect
        refreshSyncIndicators()
        if (selectedTab == 3 || pendingOutboxCount > 0 || needsQuotaRecovery) {
            isSyncingRequests = true
            val result = LibraryRequestPersistenceHelper.syncPendingAndRecoverIfNeeded(
                context = context,
                classId = classRoom.id,
                force = false
            )
            isSyncingRequests = false
            refreshData()
            if (result.succeeded && result.newPendingFetchedCount > 0) {
                requestSyncBannerMsg = result.statusMessage
            } else if (result.succeeded && result.statusMessage.isNotBlank()) {
                requestSyncBannerMsg = null
            }

            while (selectedTab == 3 && (pendingOutboxCount > 0 || needsQuotaRecovery || isQuotaCoolingDown)) {
                delay(30_000L)
                refreshSyncIndicators()
                if (!FirestoreQuotaGuard.isForegroundCoolingDown() &&
                    (pendingOutboxCount > 0 || needsQuotaRecovery)
                ) {
                    isSyncingRequests = true
                    val retryRes = LibraryRequestPersistenceHelper.syncPendingAndRecoverIfNeeded(
                        context = context,
                        classId = classRoom.id,
                        force = false
                    )
                    isSyncingRequests = false
                    refreshData()
                    if (retryRes.succeeded && retryRes.statusMessage.isNotBlank()) {
                        requestSyncBannerMsg = retryRes.statusMessage
                    }
                }
            }
        }
    }

    val pendingRequestsCount = remember(libraryRequests) {
        libraryRequests.count { it.status == LibraryRequestStatus.PENDING }
    }

    val overdueLoans = remember(books, students, overdueThresholdDays) {
        OverdueBookReminderHelper.findOverdueLoans(
            books = books,
            students = students,
            thresholdDays = overdueThresholdDays
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = if (isDarkTheme) {
                        listOf(BirizDarkBgTop, BirizDarkBgBottom)
                    } else {
                        listOf(Color(0xFFF4F8FC), Color(0xFFEDF3F9))
                    }
                )
            )
            .testTag("library_screen_root")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 68.dp)
        ) {
            if (overdueLoans.isNotEmpty() && selectedTab in listOf(0, 1, 4)) {
                Surface(
                    onClick = { showOverdueReminderDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isDarkTheme) Color(0xFF28121B) else Color(0xFFFFF1F2),
                    border = BorderStroke(1.dp, CommDesignTokens.Rose.copy(alpha = if (isDarkTheme) 0.55f else 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .heightIn(min = 48.dp)
                        .testTag("library_overdue_reminder_banner_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .fillMaxHeight()
                                .background(CommDesignTokens.Rose)
                        )
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = CommDesignTokens.Rose.copy(alpha = 0.16f),
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Schedule,
                                            contentDescription = null,
                                            tint = CommDesignTokens.Rose,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(9.dp))
                                Text(
                                    text = "${overdueLoans.size} kitap $overdueThresholdDays+ gündür öğrencide",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDarkTheme) Color(0xFFFDA4AF) else Color(0xFF9F1239),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = CommDesignTokens.Rose
                            ) {
                                Text(
                                    text = "Bildirim Gönder",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }

            when (selectedTab) {
                0 -> {
                    LibraryInventoryView(
                        classRoom = classRoom,
                        books = books,
                        searchQuery = searchQuery,
                        statusFilter = statusFilter,
                        viewMode = viewMode,
                        isSelectionMode = isSelectionMode,
                        selectedBookIds = selectedBookIds,
                        isDarkTheme = isDarkTheme,
                        onSearchChange = { searchQuery = it },
                        onStatusFilterChange = { statusFilter = it },
                        onViewModeToggle = { viewMode = if (viewMode == "GRID") "LIST" else "GRID" },
                        onToggleSelectionMode = {
                            isSelectionMode = !isSelectionMode
                            if (!isSelectionMode) selectedBookIds = emptySet()
                        },
                        onToggleSelectBook = { bookId ->
                            selectedBookIds = if (bookId in selectedBookIds) selectedBookIds - bookId else selectedBookIds + bookId
                        },
                        onSelectAllBooks = { ids ->
                            selectedBookIds = if (selectedBookIds.size == ids.size) emptySet() else ids.toSet()
                        },
                        onBulkDeleteSelected = {
                            if (selectedBookIds.isNotEmpty()) showBulkDeleteConfirmDialog = true
                        },
                        onExportClick = { showExportDialog = true },
                        onAddBookClick = {
                            bookToEdit = null
                            showAddEditDialog = true
                        },
                        onBorrowClick = { book ->
                            bookToBorrow = book
                            showBorrowDialog = true
                        },
                        onReturnClick = { book ->
                            bookToReturn = book
                            showReturnDialog = true
                        },
                        onEditClick = { book ->
                            bookToEdit = book
                            showAddEditDialog = true
                        },
                        onDeleteClick = { book -> bookToDelete = book },
                        onCancelAssignment = { book, studentId ->
                            LibraryPersistenceHelper.cancelAssignment(context, classRoom.id, book.id, studentId)
                            refreshData()
                            Toast.makeText(context, "Ödünç kaydı iptal edildi, kitap rafa döndü.", Toast.LENGTH_SHORT).show()
                        },
                        pendingRequestsCount = pendingRequestsCount,
                        onOpenRequestsTab = {
                            selectedTab = 3
                            onSelectSubPage(DashboardSubPage.KITAPLIK_ISTEKLER)
                        }
                    )
                }

                1 -> {
                    ReadingMovementsTableView(
                        books = books,
                        records = records,
                        students = students,
                        isDarkTheme = isDarkTheme,
                        onReturnBook = { book ->
                            bookToReturn = book
                            showReturnDialog = true
                        },
                        onCancelAssignment = { book, studentId ->
                            LibraryPersistenceHelper.cancelAssignment(context, classRoom.id, book.id, studentId)
                            refreshData()
                            Toast.makeText(context, "Ödünç kaydı iptal edildi.", Toast.LENGTH_SHORT).show()
                        },
                        onDeleteSingleRecord = { record -> recordToDelete = record },
                        onDeleteMultipleMovements = { selectedRows ->
                            var deletedRecordsCount = 0
                            var cancelledActiveCount = 0
                            var totalRevokedStars = 0
                            selectedRows.forEach { row ->
                                if (row.isActive && row.sourceBook != null) {
                                    LibraryPersistenceHelper.cancelAssignment(context, classRoom.id, row.sourceBook.id, row.studentId)
                                    cancelledActiveCount++
                                } else if (row.sourceRecord != null) {
                                    totalRevokedStars += LibraryPersistenceHelper.deleteReadingRecord(
                                        context,
                                        classRoom.id,
                                        row.sourceRecord.id
                                    )
                                    deletedRecordsCount++
                                }
                            }
                            refreshData()
                            val totalProcessed = deletedRecordsCount + cancelledActiveCount
                            val starNote = if (totalRevokedStars > 0) " (-$totalRevokedStars ⭐ geri alındı)" else ""
                            Toast.makeText(context, "🗑️ $totalProcessed okuma kaydı temizlendi$starNote.", Toast.LENGTH_LONG).show()
                        },
                        onClearAllReadingHistory = { showClearReadingHistoryDialog = true }
                    )
                }

                2 -> {
                    ReadingAnalyticsView(
                        classRoomId = classRoom.id,
                        books = books,
                        records = records,
                        students = students,
                        selectedStudentId = selectedStudentFilterId,
                        paceApprovalRevision = paceApprovalRevision,
                        isDarkTheme = isDarkTheme,
                        onSelectStudent = { selectedStudentFilterId = it },
                        onOpenReadingPaceReport = { studentId ->
                            paceDialogInitialStudentId = studentId
                            showReadingPaceReportDialog = true
                        }
                    )
                }

                3 -> {
                    LibraryRequestsManagementView(
                        requests = libraryRequests,
                        books = books,
                        students = students,
                        records = records,
                        isDarkTheme = isDarkTheme,
                        pendingOutboxCount = pendingOutboxCount,
                        needsQuotaRecovery = needsQuotaRecovery,
                        isQuotaCoolingDown = isQuotaCoolingDown,
                        isSyncing = isSyncingRequests,
                        syncStatusBanner = requestSyncBannerMsg,
                        lastActionFeedback = requestActionFeedback,
                        onSyncNowClick = {
                            if (isSyncingRequests) return@LibraryRequestsManagementView
                            scope.launch {
                                isSyncingRequests = true
                                val status = LibraryRequestPersistenceHelper.syncPendingAndRecoverIfNeeded(
                                    context = context,
                                    classId = classRoom.id,
                                    force = true
                                )
                                isSyncingRequests = false
                                refreshData()
                                if (status.statusMessage.isNotBlank()) {
                                    requestSyncBannerMsg = if (status.succeeded && status.newPendingFetchedCount == 0 && status.pendingOutboxCount == 0) {
                                        null
                                    } else {
                                        status.statusMessage
                                    }
                                    Toast.makeText(context, status.statusMessage, Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                        onDismissFeedback = { requestActionFeedback = null },
                        onApprove = { req ->
                            val result = LibraryRequestPersistenceHelper.approveRequest(
                                context = context,
                                classId = classRoom.id,
                                request = req,
                                students = students
                            )
                            requestActionFeedback = result.success to result.message
                            refreshData()
                            Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                        },
                        onReject = { req, reason ->
                            val result = LibraryRequestPersistenceHelper.rejectRequest(
                                context = context,
                                classId = classRoom.id,
                                request = req,
                                reason = reason
                            )
                            requestActionFeedback = result.success to result.message
                            refreshData()
                            Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                        }
                    )
                }

                4 -> {
                    LibraryCurrentReadingStatusView(
                        books = books,
                        records = records,
                        students = students,
                        isDarkTheme = isDarkTheme,
                        onReturnBook = { book ->
                            bookToReturn = book
                            showReturnDialog = true
                        }
                    )
                }
            }
        }

        // --- DİYALOGLAR (LibraryDialogs.kt) ---
        if (showOverdueReminderDialog) {
            OverdueReminderDialog(
                overdueLoans = overdueLoans,
                thresholdDays = overdueThresholdDays,
                isDarkTheme = isDarkTheme,
                onThresholdChange = { overdueThresholdDays = it },
                onDismiss = { showOverdueReminderDialog = false },
                onConfirmSend = {
                    val summary = OverdueBookReminderHelper.sendPoliteRemindersToOverdueParents(
                        context = context,
                        classId = classRoom.id,
                        overdueLoans = overdueLoans
                    )
                    showOverdueReminderDialog = false
                    val msg = when {
                        summary.notifiedStudentCount > 0 ->
                            "📚 ${summary.notifiedStudentCount} veliye nazik kitaplık hatırlatması gönderildi."
                        summary.alreadyRemindedTodayCount > 0 ->
                            "Bu velilere bugün zaten hatırlatma gönderildi."
                        else ->
                            "Bağlı veli hesabı bulunamadı."
                    }
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                }
            )
        }

        if (showAddEditDialog) {
            AddEditBookDialog(
                existingBooks = books,
                students = students,
                bookToEdit = bookToEdit,
                isDarkTheme = isDarkTheme,
                onDismiss = { showAddEditDialog = false },
                onSave = { name, author, pageCount, registrationNo, assignStudentId, assignDate ->
                    val titleCasedName = TurkishTextHelper.toTurkishTitleCase(name)
                    val titleCasedAuthor = TurkishTextHelper.toTurkishTitleCase(author)
                    if (bookToEdit == null) {
                        LibraryPersistenceHelper.addBook(
                            context = context,
                            classRoomId = classRoom.id,
                            name = titleCasedName,
                            author = titleCasedAuthor,
                            pageCount = pageCount,
                            registrationNo = registrationNo,
                            initialStudentId = assignStudentId,
                            initialStudentName = students.firstOrNull { it.id == assignStudentId }?.fullName,
                            assignmentDate = assignDate
                        )
                        Toast.makeText(context, "✨ Kitap başarıyla kaydedildi.", Toast.LENGTH_SHORT).show()
                    } else {
                        val updated = bookToEdit!!.copy(
                            name = titleCasedName,
                            author = titleCasedAuthor,
                            pageCount = pageCount,
                            registrationNo = registrationNo
                        )
                        LibraryPersistenceHelper.updateBook(context, classRoom.id, updated)
                        Toast.makeText(context, "Kitap bilgileri güncellendi.", Toast.LENGTH_SHORT).show()
                    }
                    refreshData()
                    showAddEditDialog = false
                },
                onAssignExistingBook = { existingBook, assignStudentId, assignDateStr ->
                    val targetStudent = students.firstOrNull { it.id == assignStudentId }
                    if (targetStudent != null) {
                        val assignDateMs = if (assignDateStr.isNotBlank()) {
                            try {
                                SimpleDateFormat("dd.MM.yyyy", Locale("tr")).parse(assignDateStr)?.time
                                    ?: System.currentTimeMillis()
                            } catch (_: Exception) {
                                System.currentTimeMillis()
                            }
                        } else System.currentTimeMillis()

                        LibraryPersistenceHelper.borrowBook(
                            context = context,
                            classId = classRoom.id,
                            bookId = existingBook.id,
                            students = listOf(targetStudent),
                            assignmentDate = assignDateMs
                        )
                        refreshData()
                        showAddEditDialog = false
                        Toast.makeText(
                            context,
                            "📖 \"${existingBook.name}\" ${targetStudent.fullName} adına ödünç verildi.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            )
        }

        if (showBorrowDialog && bookToBorrow != null) {
            val targetBook = bookToBorrow!!
            BorrowBookDialog(
                book = targetBook,
                students = students,
                records = records,
                isDarkTheme = isDarkTheme,
                onDismiss = {
                    showBorrowDialog = false
                    bookToBorrow = null
                },
                onConfirm = { selectedStudents, dateStr ->
                    val assignDateMs = if (dateStr.isNotBlank()) {
                        try {
                            SimpleDateFormat("dd.MM.yyyy", Locale("tr")).parse(dateStr)?.time ?: System.currentTimeMillis()
                        } catch (_: Exception) { System.currentTimeMillis() }
                    } else System.currentTimeMillis()

                    LibraryPersistenceHelper.borrowBook(
                        context = context,
                        classId = classRoom.id,
                        bookId = targetBook.id,
                        students = selectedStudents,
                        assignmentDate = assignDateMs
                    )
                    val repeatBorrowedCount = selectedStudents.count { st ->
                        LibraryPersistenceHelper.hasStudentPreviouslyReadBook(
                            records = records,
                            studentId = st.id,
                            bookId = targetBook.id,
                            bookName = targetBook.name
                        )
                    }
                    refreshData()
                    showBorrowDialog = false
                    bookToBorrow = null
                    val borrowToast = if (repeatBorrowedCount > 0) {
                        "📖 Kitap ödünç verildi ($repeatBorrowedCount öğrenci daha önce okuduğu için iadede yıldız eklenmez)."
                    } else {
                        "📖 Kitap başarıyla ödünç verildi."
                    }
                    Toast.makeText(context, borrowToast, Toast.LENGTH_LONG).show()
                }
            )
        }

        if (showReturnDialog && bookToReturn != null) {
            ReturnBookDialog(
                book = bookToReturn!!,
                students = students,
                records = records,
                isDarkTheme = isDarkTheme,
                onDismiss = {
                    showReturnDialog = false
                    bookToReturn = null
                },
                onConfirm = { selectedStudentIds, returnDateStr ->
                    val returnDateMs = try {
                        SimpleDateFormat("dd.MM.yyyy", Locale("tr")).parse(returnDateStr)?.time ?: System.currentTimeMillis()
                    } catch (_: Exception) { System.currentTimeMillis() }
                    val result = LibraryPersistenceHelper.returnBookForStudents(
                        context = context,
                        classRoomId = classRoom.id,
                        bookId = bookToReturn!!.id,
                        selectedStudentIds = selectedStudentIds,
                        students = students,
                        returnDate = returnDateMs
                    )
                    refreshData()
                    showReturnDialog = false
                    bookToReturn = null
                    if (result.returnedCount == 1) {
                        val name = result.returnedStudentNames.firstOrNull() ?: "Öğrenci"
                        val toastMsg = if (result.totalStarsAwarded > 0) {
                            "🎉 Kitap iade alındı! $name +${result.totalStarsAwarded} ⭐ kazandı!"
                        } else {
                            "✅ Kitap iade alındı! $name bu kitabı daha önce okuduğu için tekrar yıldız eklenmedi (0 ⭐)."
                        }
                        Toast.makeText(context, toastMsg, Toast.LENGTH_LONG).show()
                    } else if (result.returnedCount > 1) {
                        val shelfNote = if (result.remainingReaderCount == 0) " (Kitap rafa döndü)" else ""
                        val toastMsg = when {
                            result.repeatReadCount == 0 ->
                                "🎉 ${result.returnedCount} öğrenciden iade alındı! Her biri +${result.starsPerStudent} ⭐ (Toplam +${result.totalStarsAwarded} ⭐)$shelfNote"
                            result.firstTimeReadCount == 0 ->
                                "✅ ${result.returnedCount} öğrenciden iade alındı (tümü tekrar okuma • 0 ⭐)$shelfNote"
                            else ->
                                "🎉 ${result.returnedCount} öğrenciden iade alındı! ${result.firstTimeReadCount} ilk okuma (+${result.totalStarsAwarded} ⭐), ${result.repeatReadCount} tekrar okuma (0 ⭐)$shelfNote"
                        }
                        Toast.makeText(context, toastMsg, Toast.LENGTH_LONG).show()
                    }
                }
            )
        }

        if (showBatchClassReadDialog) {
            BatchClassReadDialog(
                books = books,
                students = students,
                records = records,
                isDarkTheme = isDarkTheme,
                onDismiss = { showBatchClassReadDialog = false },
                onConfirm = { selectedBook, dateStr ->
                    val alreadyReadBeforeCount = students.count { st ->
                        LibraryPersistenceHelper.hasStudentPreviouslyReadBook(
                            records = records,
                            studentId = st.id,
                            bookId = selectedBook.id,
                            bookName = selectedBook.name
                        )
                    }
                    val totalAwarded = LibraryPersistenceHelper.recordBatchClassReading(
                        context = context,
                        classRoomId = classRoom.id,
                        book = selectedBook,
                        students = students,
                        date = dateStr
                    )
                    refreshData()
                    showBatchClassReadDialog = false
                    val batchToast = if (alreadyReadBeforeCount > 0) {
                        "👏 ${students.size} öğrenciye okuma işlendi! İlk kez okuyanlara toplam +$totalAwarded ⭐ verildi ($alreadyReadBeforeCount tekrar okuma • 0 ⭐)."
                    } else {
                        "👏 Tüm sınıfa (${students.size} öğrenci) $totalAwarded yıldız dağıtıldı!"
                    }
                    Toast.makeText(context, batchToast, Toast.LENGTH_LONG).show()
                }
            )
        }

        if (bookToDelete != null) {
            val book = bookToDelete!!
            DeleteBookConfirmDialog(
                book = book,
                records = records,
                isDarkTheme = isDarkTheme,
                onDismiss = { bookToDelete = null },
                onConfirm = {
                    val summary = LibraryPersistenceHelper.deleteBook(context, classRoom.id, book.id)
                    refreshData()
                    bookToDelete = null
                    val starMsg = if (summary.revokedStarsCount > 0) " ve ${summary.revokedStarsCount} ⭐ yıldız silindi." else "."
                    Toast.makeText(
                        context,
                        "🗑️ \"${summary.deletedBookName}\" kitabı, ${summary.deletedRecordsCount} okuma kaydı$starMsg",
                        Toast.LENGTH_LONG
                    ).show()
                }
            )
        }

        if (recordToDelete != null) {
            val record = recordToDelete!!
            DeleteRecordConfirmDialog(
                record = record,
                isDarkTheme = isDarkTheme,
                onDismiss = { recordToDelete = null },
                onConfirm = {
                    val revoked = LibraryPersistenceHelper.deleteReadingRecord(context, classRoom.id, record.id)
                    refreshData()
                    recordToDelete = null
                    val deletedMsg = if (revoked > 0) {
                        "Kayıt ve ilgili $revoked ⭐ yıldız silindi."
                    } else {
                        "Tekrar okuma kaydı silindi (yıldızlar etkilenmedi)."
                    }
                    Toast.makeText(context, deletedMsg, Toast.LENGTH_SHORT).show()
                }
            )
        }

        if (showExportDialog) {
            ExportLibraryDialog(
                classRoom = classRoom,
                books = books,
                records = records,
                students = students,
                isDarkTheme = isDarkTheme,
                onOpenReadingPaceReport = {
                    showExportDialog = false
                    paceDialogInitialStudentId = null
                    showReadingPaceReportDialog = true
                },
                onDismiss = { showExportDialog = false }
            )
        }

        if (showReadingPaceReportDialog) {
            com.example.ui.components.ReadingPaceReportDialog(
                classRoom = classRoom,
                books = books,
                records = records,
                students = students,
                isDarkTheme = isDarkTheme,
                initialExpandedStudentId = paceDialogInitialStudentId,
                onApprovalsChanged = { paceApprovalRevision++ },
                onDismiss = { showReadingPaceReportDialog = false }
            )
        }

        if (showBulkDeleteConfirmDialog && selectedBookIds.isNotEmpty()) {
            BulkDeleteBooksConfirmDialog(
                selectedCount = selectedBookIds.size,
                isDarkTheme = isDarkTheme,
                onDismiss = { showBulkDeleteConfirmDialog = false },
                onConfirm = {
                    val summary = LibraryPersistenceHelper.deleteBooksBatch(context, classRoom.id, selectedBookIds)
                    selectedBookIds = emptySet()
                    isSelectionMode = false
                    showBulkDeleteConfirmDialog = false
                    refreshData()
                    Toast.makeText(
                        context,
                        "🗑️ ${summary.deletedBookName} ve ${summary.deletedRecordsCount} okuma kaydı temizlendi.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            )
        }

        if (showClearReadingHistoryDialog) {
            ClearReadingHistoryConfirmDialog(
                classRoom = classRoom,
                books = books,
                records = records,
                isDarkTheme = isDarkTheme,
                onDismiss = { showClearReadingHistoryDialog = false },
                onConfirm = { alsoCancelActiveLoans ->
                    val summary = LibraryPersistenceHelper.deleteAllReadingRecords(
                        context = context,
                        classRoomId = classRoom.id,
                        alsoCancelActiveLoans = alsoCancelActiveLoans
                    )
                    showClearReadingHistoryDialog = false
                    refreshData()
                    Toast.makeText(
                        context,
                        "🔒 ${summary.deletedRecordsCount} okuma kaydı ve ${summary.revokedStarsCount} ⭐ Kitap Kurdu yıldızı güvenle silindi.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            )
        }
    }
}

// -------------------------------------------------------------
// TAB 0: KİTAPLIK ENVANTERİ (STÜDYO HERO + 3D KİTAPLAR)
// -------------------------------------------------------------
@Composable
private fun LibraryInventoryView(
    classRoom: ClassRoom,
    books: List<Book>,
    searchQuery: String,
    statusFilter: String,
    viewMode: String,
    isSelectionMode: Boolean,
    selectedBookIds: Set<String>,
    isDarkTheme: Boolean,
    onSearchChange: (String) -> Unit,
    onStatusFilterChange: (String) -> Unit,
    onViewModeToggle: () -> Unit,
    onToggleSelectionMode: () -> Unit,
    onToggleSelectBook: (String) -> Unit,
    onSelectAllBooks: (List<String>) -> Unit,
    onBulkDeleteSelected: () -> Unit,
    onExportClick: () -> Unit,
    onAddBookClick: () -> Unit,
    onBorrowClick: (Book) -> Unit,
    onReturnClick: (Book) -> Unit,
    onEditClick: (Book) -> Unit,
    onDeleteClick: (Book) -> Unit,
    onCancelAssignment: (Book, String) -> Unit,
    pendingRequestsCount: Int = 0,
    onOpenRequestsTab: () -> Unit = {}
) {
    val filteredBooks = remember(books, searchQuery, statusFilter) {
        books.filter { book ->
            val matchesSearch = searchQuery.isBlank() ||
                book.name.contains(searchQuery, ignoreCase = true) ||
                book.author.contains(searchQuery, ignoreCase = true) ||
                book.registrationNo.toString() == searchQuery.trim()

            val isReading = book.activeAssignments.isNotEmpty()
            val matchesStatus = when (statusFilter) {
                "RAFTA" -> !isReading
                "OKUNUYOR" -> isReading
                else -> true
            }
            matchesSearch && matchesStatus
        }.sortedBy { it.registrationNo }
    }

    val shelfCount = remember(books) { books.count { it.activeAssignments.isEmpty() } }
    val readingCount = remember(books) { books.size - shelfCount }

    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)
    val accent = if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanTeal

    var showSearchDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        // 1. CANLI KİTAPLIK STÜDYO HERO KARTI (İkonlar konuşur, sıfır gereksiz metin)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.Transparent,
            shadowElevation = if (isDarkTheme) 2.dp else 5.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CommDesignTokens.heroGradient(isDarkTheme))
                    .drawBehind {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.08f),
                            radius = size.height * 0.95f,
                            center = Offset(size.width * 0.90f, size.height * 0.15f)
                        )
                        drawCircle(
                            color = CommDesignTokens.TurquoiseGlow.copy(alpha = 0.09f),
                            radius = size.height * 0.65f,
                            center = Offset(size.width * 0.10f, size.height * 1.1f)
                        )
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(13.dp),
                                color = Color.White.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.26f)),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "${classRoom.gradeLevel}/${classRoom.section} Kitaplığı",
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${books.size} kitap • $shelfCount rafta • $readingCount öğrencide",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White.copy(alpha = 0.82f),
                                    maxLines = 1
                                )
                            }
                        }

                        // Canlı "+ Ekle" Ana Düğmesi
                        Surface(
                            onClick = onAddBookClick,
                            shape = RoundedCornerShape(13.dp),
                            color = Color.White,
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("library_add_book_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Kitap Ekle",
                                    tint = CommDesignTokens.OceanDeep,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Ekle",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = CommDesignTokens.OceanDeep
                                )
                            }
                        }
                    }

                    // Hızlı İkon Araç Çubuğu (Ara • Rapor • Görünüm • Çoklu Sil)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val isSearchActive = searchQuery.isNotBlank()
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CommIconActionButton(
                                icon = Icons.Default.Search,
                                contentDescription = "Kitap Ara",
                                onClick = { showSearchDialog = true },
                                tint = if (isSearchActive) CommDesignTokens.OceanDeep else Color.White,
                                containerColor = if (isSearchActive) CommDesignTokens.TurquoiseGlow else Color.White.copy(alpha = 0.16f),
                                borderColor = Color.White.copy(alpha = 0.25f),
                                visualSize = 38.dp,
                                modifier = Modifier.testTag("library_search_button")
                            )
                            CommIconActionButton(
                                icon = Icons.Default.FileDownload,
                                contentDescription = "Raporlar",
                                onClick = onExportClick,
                                tint = Color.White,
                                containerColor = Color.White.copy(alpha = 0.16f),
                                borderColor = Color.White.copy(alpha = 0.25f),
                                visualSize = 38.dp,
                                modifier = Modifier.testTag("library_export_button")
                            )
                            CommIconActionButton(
                                icon = if (viewMode == "GRID") Icons.Default.ViewList else Icons.Default.GridView,
                                contentDescription = "Görünüm Değiştir",
                                onClick = onViewModeToggle,
                                tint = Color.White,
                                containerColor = Color.White.copy(alpha = 0.16f),
                                borderColor = Color.White.copy(alpha = 0.25f),
                                visualSize = 38.dp,
                                modifier = Modifier.testTag("library_view_mode_toggle")
                            )
                            CommIconActionButton(
                                icon = if (isSelectionMode) Icons.Default.Close else Icons.Default.Delete,
                                contentDescription = if (isSelectionMode) "Seçimi Kapat" else "Çoklu Sil",
                                onClick = { if (books.isNotEmpty()) onToggleSelectionMode() },
                                enabled = books.isNotEmpty(),
                                tint = Color.White,
                                containerColor = if (isSelectionMode) CommDesignTokens.Rose else Color.White.copy(alpha = 0.16f),
                                borderColor = if (isSelectionMode) Color.Transparent else Color.White.copy(alpha = 0.25f),
                                visualSize = 38.dp,
                                modifier = Modifier.testTag("library_multi_select_button")
                            )
                        }

                        if (pendingRequestsCount > 0) {
                            Surface(
                                onClick = onOpenRequestsTab,
                                shape = RoundedCornerShape(12.dp),
                                color = CommDesignTokens.AmberGold,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("library_pending_requests_banner")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.NotificationsActive,
                                        contentDescription = "Bekleyen veli isteği",
                                        tint = Color(0xFF451A03),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "$pendingRequestsCount İstek",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF451A03)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 2. CANLI DURUM FİLTRE HAPI SATIRI
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val filters = listOf(
                Triple("TÜMÜ", Pair("Tümü", books.size), if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanNavy),
                Triple("RAFTA", Pair("Rafta", shelfCount), CommDesignTokens.Emerald),
                Triple("OKUNUYOR", Pair("Öğrencide", readingCount), CommDesignTokens.Amber)
            )

            filters.forEach { (key, titleAndCount, color) ->
                val (label, count) = titleAndCount
                CommFilterPill(
                    label = label,
                    count = count,
                    selected = statusFilter == key,
                    isDark = isDarkTheme,
                    accentColor = color,
                    onClick = { onStatusFilterChange(key) },
                    modifier = Modifier.testTag("library_filter_${key.lowercase()}")
                )
            }
        }

        // Aktif Arama Filtresi Şeridi
        if (searchQuery.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(13.dp),
                color = if (isDarkTheme) Color(0x2806B6D4) else CommDesignTokens.SkySoftLight,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("library_active_search_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Search, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "\"$searchQuery\" (${filteredBooks.size})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    CommIconActionButton(
                        icon = Icons.Default.Close,
                        contentDescription = "Aramayı Temizle",
                        onClick = { onSearchChange("") },
                        tint = CommDesignTokens.Rose,
                        containerColor = CommDesignTokens.Rose.copy(alpha = 0.14f),
                        visualSize = 32.dp,
                        iconSize = 16.dp,
                        modifier = Modifier.testTag("library_clear_search_banner")
                    )
                }
            }
        }

        if (showSearchDialog) {
            LibraryBookSearchDialog(
                books = books,
                initialQuery = searchQuery,
                isDarkTheme = isDarkTheme,
                onDismiss = { showSearchDialog = false },
                onApplyFilter = { query ->
                    onSearchChange(query)
                    showSearchDialog = false
                },
                onBorrowBook = { book ->
                    showSearchDialog = false
                    onBorrowClick(book)
                },
                onReturnBook = { book ->
                    showSearchDialog = false
                    onReturnClick(book)
                }
            )
        }

        // Çoklu Seçim Çubuğu
        if (isSelectionMode && filteredBooks.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isDarkTheme) Color(0x35DC2626) else CommDesignTokens.RoseSoftLight,
                border = BorderStroke(1.dp, CommDesignTokens.Rose.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val allIds = filteredBooks.map { it.id }
                    val allSelected = selectedBookIds.size == allIds.size && allIds.isNotEmpty()
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSelectAllBooks(allIds) }
                            .padding(end = 6.dp)
                    ) {
                        Checkbox(
                            checked = allSelected,
                            onCheckedChange = { onSelectAllBooks(allIds) }
                        )
                        Text(
                            text = if (allSelected) "Kaldır" else "Tümü (${allIds.size})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = primaryText
                        )
                    }

                    CommGradientActionButton(
                        text = "Sil (${selectedBookIds.size})",
                        icon = Icons.Default.Delete,
                        gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                        enabled = selectedBookIds.isNotEmpty(),
                        onClick = onBulkDeleteSelected
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 3. KİTAPLAR LİSTESİ / 3D KİTAP RAFI
        if (filteredBooks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = CommDesignTokens.cardSurface(isDarkTheme),
                    border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                    shadowElevation = if (isDarkTheme) 0.dp else 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = accent.copy(alpha = 0.14f),
                            modifier = Modifier.size(60.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                        Text(
                            text = if (searchQuery.isNotEmpty()) "Kitap Bulunamadı" else "Kitaplık Henüz Boş",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.5.sp,
                            color = primaryText
                        )
                        CommGradientActionButton(
                            text = if (searchQuery.isNotEmpty()) "Aramayı Temizle" else "İlk Kitabı Ekle",
                            icon = if (searchQuery.isNotEmpty()) Icons.Default.Close else Icons.Default.Add,
                            gradient = CommDesignTokens.primaryActionGradient(isDarkTheme),
                            onClick = { if (searchQuery.isNotEmpty()) onSearchChange("") else onAddBookClick() }
                        )
                    }
                }
            }
        } else if (viewMode == "GRID") {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 162.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredBooks, key = { it.id }) { book ->
                    BookCardGridItem(
                        book = book,
                        isDarkTheme = isDarkTheme,
                        isSelectionMode = isSelectionMode,
                        isSelected = book.id in selectedBookIds,
                        onToggleSelect = { onToggleSelectBook(book.id) },
                        onBorrowClick = { onBorrowClick(book) },
                        onReturnClick = { onReturnClick(book) },
                        onEditClick = { onEditClick(book) },
                        onDeleteClick = { onDeleteClick(book) },
                        onCancelAssignment = { studentId -> onCancelAssignment(book, studentId) }
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredBooks, key = { it.id }) { book ->
                    BookListItem(
                        book = book,
                        isDarkTheme = isDarkTheme,
                        isSelectionMode = isSelectionMode,
                        isSelected = book.id in selectedBookIds,
                        onToggleSelect = { onToggleSelectBook(book.id) },
                        onBorrowClick = { onBorrowClick(book) },
                        onReturnClick = { onReturnClick(book) },
                        onEditClick = { onEditClick(book) },
                        onDeleteClick = { onDeleteClick(book) },
                        onCancelAssignment = { studentId -> onCancelAssignment(book, studentId) }
                    )
                }
            }
        }
    }
}

// -------------------------------------------------------------
// GRID CARD BİLEŞENİ (3D CİLTLİ KİTAP KARTI — CANLI & ERİŞİLEBİLİR)
// -------------------------------------------------------------
@Composable
private fun BookCardGridItem(
    book: Book,
    isDarkTheme: Boolean,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onToggleSelect: () -> Unit = {},
    onBorrowClick: () -> Unit,
    onReturnClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onCancelAssignment: (String) -> Unit
) {
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)
    val accent = if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanTeal

    val isReading = book.activeAssignments.isNotEmpty()
    var showMenu by remember { mutableStateOf(false) }

    val coverAccent = remember(book.registrationNo, book.id) {
        val bookSpinePalette = listOf(
            Color(0xFF1E3A8A),
            Color(0xFF047857),
            Color(0xFFB45309),
            Color(0xFF0F766E),
            Color(0xFF6D28D9),
            Color(0xFFBE123C)
        )
        val seed = if (book.registrationNo > 0) book.registrationNo else kotlin.math.abs(book.id.hashCode())
        bookSpinePalette[seed % bookSpinePalette.size]
    }
    val spineDark = remember(coverAccent) { lerp(coverAccent, Color.Black, 0.34f) }
    val spineHighlight = remember(coverAccent) { lerp(coverAccent, Color.White, 0.24f) }
    val ribbonColor = if (isReading) CommDesignTokens.Amber else coverAccent

    val bookCoverShape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 13.dp, bottomEnd = 13.dp)
    val pageBlockShape = RoundedCornerShape(topStart = 3.dp, bottomStart = 3.dp, topEnd = 12.dp, bottomEnd = 12.dp)

    val coverGradient = if (isSelected) {
        Brush.linearGradient(
            listOf(
                if (isDarkTheme) Color(0xFF3B151B) else Color(0xFFFEF2F2),
                if (isDarkTheme) Color(0xFF281116) else Color(0xFFFEE2E2)
            )
        )
    } else if (isDarkTheme) {
        Brush.linearGradient(
            listOf(
                lerp(Color(0xFF132238), coverAccent, 0.25f),
                lerp(Color(0xFF0C1628), coverAccent, 0.14f)
            )
        )
    } else {
        Brush.linearGradient(
            listOf(
                lerp(Color(0xFFFFFEFB), coverAccent, 0.05f),
                lerp(Color(0xFFF8F4EC), coverAccent, 0.12f)
            )
        )
    }

    val pagePaperBg = if (isDarkTheme) Color(0xFF334155) else Color(0xFFF4ECDA)
    val pagePaperBorder = if (isDarkTheme) Color(0xFF475569) else Color(0xFFD6CBB3)
    val pageLineColor = if (isDarkTheme) Color(0xFF64748B).copy(alpha = 0.55f) else Color(0xFFC8B99B).copy(alpha = 0.8f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isSelectionMode) Modifier.clickable { onToggleSelect() } else Modifier)
            .testTag("book_card_${book.registrationNo}")
    ) {
        // 3D Sayfa Bloğu
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(start = 6.dp, top = 5.dp)
                .clip(pageBlockShape)
                .background(pagePaperBg)
                .border(1.dp, pagePaperBorder, pageBlockShape)
                .drawBehind {
                    val lineStroke = 0.8.dp.toPx()
                    drawLine(
                        color = pageLineColor,
                        start = Offset(size.width - 2.4.dp.toPx(), 4.dp.toPx()),
                        end = Offset(size.width - 2.4.dp.toPx(), size.height - 4.dp.toPx()),
                        strokeWidth = lineStroke
                    )
                    drawLine(
                        color = pageLineColor,
                        start = Offset(4.dp.toPx(), size.height - 2.4.dp.toPx()),
                        end = Offset(size.width - 4.dp.toPx(), size.height - 2.4.dp.toPx()),
                        strokeWidth = lineStroke
                    )
                }
        )

        // Kitap Kapağı ve Cilt Sırtı
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 5.dp, bottom = 5.dp),
            shape = bookCoverShape,
            color = Color.Transparent,
            border = BorderStroke(
                if (isSelected) 1.6.dp else 1.1.dp,
                when {
                    isSelected -> BirizError
                    isReading -> CommDesignTokens.AmberGold.copy(alpha = 0.72f)
                    else -> coverAccent.copy(alpha = if (isDarkTheme) 0.55f else 0.35f)
                }
            ),
            shadowElevation = if (isDarkTheme) 2.dp else 4.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(coverGradient)
                    .drawBehind {
                        val spineW = 13.dp.toPx()
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(spineDark, coverAccent, spineHighlight, spineDark),
                                startX = 0f,
                                endX = spineW
                            ),
                            topLeft = Offset.Zero,
                            size = Size(spineW, size.height)
                        )
                        val bandColor = Color.White.copy(alpha = 0.48f)
                        val bandH = 2.dp.toPx()
                        drawRect(
                            color = bandColor,
                            topLeft = Offset(1.5.dp.toPx(), size.height * 0.12f),
                            size = Size(spineW - 3.dp.toPx(), bandH)
                        )
                        drawRect(
                            color = bandColor,
                            topLeft = Offset(1.5.dp.toPx(), size.height * 0.86f),
                            size = Size(spineW - 3.dp.toPx(), bandH)
                        )
                        drawLine(
                            color = Color.Black.copy(alpha = if (isDarkTheme) 0.45f else 0.20f),
                            start = Offset(spineW, 0f),
                            end = Offset(spineW, size.height),
                            strokeWidth = 1.5.dp.toPx()
                        )
                        drawLine(
                            color = Color.White.copy(alpha = if (isDarkTheme) 0.14f else 0.65f),
                            start = Offset(spineW + 1.5.dp.toPx(), 0f),
                            end = Offset(spineW + 1.5.dp.toPx(), size.height),
                            strokeWidth = 1.dp.toPx()
                        )
                        val insetLeft = spineW + 5.dp.toPx()
                        val insetMargin = 5.dp.toPx()
                        val frameW = (size.width - insetLeft - insetMargin).coerceAtLeast(10f)
                        val frameH = (size.height - insetMargin * 2f).coerceAtLeast(10f)
                        drawRoundRect(
                            color = coverAccent.copy(alpha = if (isDarkTheme) 0.34f else 0.18f),
                            topLeft = Offset(insetLeft, insetMargin),
                            size = Size(frameW, frameH),
                            cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx()),
                            style = Stroke(width = 0.9.dp.toPx())
                        )
                        val ribbonW = 11.dp.toPx()
                        val ribbonH = 14.dp.toPx()
                        val ribbonX = (size.width - 48.dp.toPx()).coerceAtLeast(spineW + 40.dp.toPx())
                        if (ribbonX + ribbonW < size.width - 30.dp.toPx()) {
                            val ribbonPath = Path().apply {
                                moveTo(ribbonX, 0f)
                                lineTo(ribbonX + ribbonW, 0f)
                                lineTo(ribbonX + ribbonW, ribbonH)
                                lineTo(ribbonX + ribbonW / 2f, ribbonH - 4.dp.toPx())
                                lineTo(ribbonX, ribbonH)
                                close()
                            }
                            drawPath(path = ribbonPath, color = ribbonColor)
                        }
                    }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 6.dp, top = 4.dp, bottom = 8.dp)
                ) {
                    // Üst Satır: Demirbaş No + 48.dp Erişilebilir Menü
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isSelectionMode) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { onToggleSelect() }
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = coverAccent.copy(alpha = if (isDarkTheme) 0.36f else 0.14f),
                                border = BorderStroke(0.7.dp, coverAccent.copy(alpha = 0.35f))
                            ) {
                                Text(
                                    text = "#${book.registrationNo}",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDarkTheme) Color.White else coverAccent,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Box {
                            IconButton(onClick = { showMenu = true }) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "Kitap Seçenekleri",
                                    tint = secondaryText,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = showMenu,
                                onDismissRequest = { showMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Düzenle") },
                                    onClick = {
                                        showMenu = false
                                        onEditClick()
                                    },
                                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                )
                                if (isReading && book.activeAssignments.isNotEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text("Ödünç İptal (Rafa Al)") },
                                        onClick = {
                                            showMenu = false
                                            val firstStudentId = book.activeAssignments.firstOrNull()?.studentId ?: book.currentStudentId.orEmpty()
                                            onCancelAssignment(firstStudentId)
                                        }
                                    )
                                }
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Kitabı Sil", color = BirizError) },
                                    onClick = {
                                        showMenu = false
                                        onDeleteClick()
                                    },
                                    leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = BirizError, modifier = Modifier.size(16.dp)) }
                                )
                            }
                        }
                    }

                    // Kitap Adı, Yazar, Sayfa & Yıldız
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 4.dp)
                            .heightIn(min = 60.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = TurkishTextHelper.toTurkishTitleCase(book.name),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp,
                                color = primaryText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                lineHeight = 16.5.sp
                            )
                            if (book.author.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = book.author,
                                    fontSize = 11.sp,
                                    fontStyle = FontStyle.Italic,
                                    color = secondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (book.pageCount > 0) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = "${book.pageCount} s.",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = secondaryText
                                )
                                Text(
                                    text = "• +${LibraryPersistenceHelper.calculateReadingStars(book.pageCount)} ⭐",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = BirizGold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(7.dp))

                    // Durum Rozeti
                    val readers = book.activeAssignments
                    if (readers.isNotEmpty()) {
                        val displayText = when {
                            readers.size > 1 -> "${readers.size} kişide okunuyor"
                            else -> {
                                val first = readers.first()
                                "${first.studentName} (${calculateDaysAgo(first.assignmentDate)}. gün)"
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 4.dp),
                            shape = RoundedCornerShape(8.dp),
                            color = if (isDarkTheme) CommDesignTokens.AmberSoftDark else Color(0xFFFEF3C7),
                            border = BorderStroke(1.dp, CommDesignTokens.AmberGold.copy(alpha = 0.65f))
                        ) {
                            Text(
                                text = displayText,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF92400E),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp)
                            )
                        }
                    } else {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 4.dp),
                            shape = RoundedCornerShape(8.dp),
                            color = if (isDarkTheme) CommDesignTokens.EmeraldSoftDark else CommDesignTokens.EmeraldSoftLight,
                            border = BorderStroke(1.dp, CommDesignTokens.Emerald.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = "Rafta",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDarkTheme) Color(0xFF6EE7B7) else Color(0xFF065F46),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 5.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Erişilebilir 48.dp Aksiyon Butonları
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = onBorrowClick,
                            shape = RoundedCornerShape(9.dp),
                            color = accent.copy(alpha = if (isDarkTheme) 0.22f else 0.10f),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .heightIn(min = 36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                                Text(
                                    text = "Ödünç Ver",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = accent,
                                    maxLines = 1
                                )
                            }
                        }

                        Surface(
                            onClick = onReturnClick,
                            enabled = isReading,
                            shape = RoundedCornerShape(9.dp),
                            color = if (isReading) CommDesignTokens.Amber else CommDesignTokens.subtleSurface(isDarkTheme),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .heightIn(min = 36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                                Text(
                                    text = "İade Al",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isReading) Color.White else CommDesignTokens.mutedText(isDarkTheme),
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

// -------------------------------------------------------------
// LIST ROW BİLEŞENİ (4.dp CİLT ŞERİTLİ + 48.dp ERİŞİLEBİLİR)
// -------------------------------------------------------------
@Composable
private fun BookListItem(
    book: Book,
    isDarkTheme: Boolean,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onToggleSelect: () -> Unit = {},
    onBorrowClick: () -> Unit,
    onReturnClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onCancelAssignment: (String) -> Unit
) {
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)
    val accent = if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanTeal
    val isReading = book.activeAssignments.isNotEmpty()
    val ribbonColor = when {
        isSelected -> CommDesignTokens.Rose
        isReading -> CommDesignTokens.Amber
        else -> CommDesignTokens.Emerald
    }

    var showMenu by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) {
            if (isDarkTheme) Color(0x35DC2626) else CommDesignTokens.RoseSoftLight
        } else {
            CommDesignTokens.cardSurface(isDarkTheme)
        },
        border = BorderStroke(
            1.dp,
            if (isSelected) CommDesignTokens.Rose else CommDesignTokens.cardBorder(isDarkTheme)
        ),
        shadowElevation = if (isDarkTheme) 0.dp else 1.5.dp,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isSelectionMode) Modifier.clickable { onToggleSelect() } else Modifier)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(ribbonColor)
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isSelectionMode) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = { onToggleSelect() }
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accent.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "#${book.registrationNo}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.width(9.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = TurkishTextHelper.toTurkishTitleCase(book.name),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        color = primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = buildString {
                        if (book.author.isNotBlank()) append("${book.author} • ")
                        if (book.pageCount > 0) append("${book.pageCount} s. (+${LibraryPersistenceHelper.calculateReadingStars(book.pageCount)} ⭐)")
                    }
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            fontSize = 11.sp,
                            color = secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val readers = book.activeAssignments
                    val statusLine = when {
                        readers.size > 1 -> "${readers.size} kişide okunuyor"
                        readers.size == 1 -> "${readers.first().studentName} (${calculateDaysAgo(readers.first().assignmentDate)}. gün)"
                        !book.currentStudentName.isNullOrBlank() -> "${book.currentStudentName} (${calculateDaysAgo(book.assignmentDate)}. gün)"
                        else -> "Rafta"
                    }
                    Text(
                        text = statusLine,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isReading) CommDesignTokens.Amber else CommDesignTokens.Emerald,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                CommIconActionButton(
                    icon = Icons.Default.BookmarkAdd,
                    contentDescription = "Ödünç Ver",
                    onClick = onBorrowClick,
                    tint = accent,
                    containerColor = accent.copy(alpha = 0.13f),
                    visualSize = 36.dp,
                    iconSize = 18.dp
                )

                CommIconActionButton(
                    icon = Icons.Default.SwapHoriz,
                    contentDescription = "İade Al",
                    onClick = onReturnClick,
                    enabled = isReading,
                    tint = if (isReading) Color.White else CommDesignTokens.mutedText(isDarkTheme),
                    containerColor = if (isReading) CommDesignTokens.Amber else CommDesignTokens.subtleSurface(isDarkTheme),
                    visualSize = 36.dp,
                    iconSize = 18.dp
                )

                Box {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Diğer İşlemler",
                            tint = secondaryText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Düzenle") },
                            onClick = {
                                showMenu = false
                                onEditClick()
                            },
                            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                        if (isReading && book.activeAssignments.isNotEmpty()) {
                            DropdownMenuItem(
                                text = { Text("Ödünç İptal (Rafa Al)") },
                                onClick = {
                                    showMenu = false
                                    onCancelAssignment(book.activeAssignments.first().studentId)
                                }
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Kitabı Sil", color = BirizError) },
                            onClick = {
                                showMenu = false
                                onDeleteClick()
                            },
                            leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = BirizError, modifier = Modifier.size(16.dp)) }
                        )
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------
// TAB 2: OKUMA ANALİTİĞİ & ÖĞRENCİ KARNESİ (CANLI STÜDYO)
// -------------------------------------------------------------
@Composable
private fun ReadingAnalyticsView(
    classRoomId: String,
    books: List<Book>,
    records: List<ReadingRecord>,
    students: List<Student>,
    selectedStudentId: String?,
    paceApprovalRevision: Int,
    isDarkTheme: Boolean,
    onSelectStudent: (String?) -> Unit,
    onOpenReadingPaceReport: (String?) -> Unit = {}
) {
    val context = LocalContext.current
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)
    val accent = if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanTeal

    val displayRecords = remember(records, selectedStudentId) {
        if (selectedStudentId == null) records else records.filter { it.studentId == selectedStudentId }
    }

    val totalBooksRead = displayRecords.size
    val totalPagesRead = displayRecords.sumOf { it.pageCount }
    val totalReadingDays = remember(displayRecords) {
        displayRecords.sumOf { rec -> calculateDateDiffDays(rec.startDate, rec.endDate).coerceAtLeast(1) }
    }
    val avgPagesPerDay = remember(totalPagesRead, totalReadingDays) {
        if (totalReadingDays > 0) totalPagesRead / totalReadingDays else 0
    }

    val readerRankings = remember(records, students, books) {
        students.map { student ->
            val stRecords = records.filter { it.studentId == student.id }
            val readCount = stRecords.size
            val pages = stRecords.sumOf { it.pageCount }
            val stars = stRecords.sumOf { it.earnedStars.coerceAtLeast(0) }
            val isCurrentlyReading = books.any { b -> b.activeAssignments.any { it.studentId == student.id } }
            Triple(student, readCount, Pair(pages, stars)) to isCurrentlyReading
        }.sortedWith(
            compareByDescending<Pair<Triple<Student, Int, Pair<Int, Int>>, Boolean>> { it.first.second }
                .thenByDescending { it.first.third.first }
                .thenBy { it.first.first.studentNumber.trim().toIntOrNull() ?: Int.MAX_VALUE }
                .thenBy { it.first.first.studentNumber.trim() }
                .thenBy { it.first.first.fullName.lowercase(Locale("tr")) }
        )
    }

    val sortedStudents = remember(students) { students.sortedWith(studentNumberComparator) }
    val selectedStudentObj = remember(students, selectedStudentId) {
        students.firstOrNull { it.id == selectedStudentId }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. ÖĞRENCİ SEÇİM HAPI ŞERİDİ
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CommFilterPill(
                label = "Tüm Sınıf",
                count = students.size,
                selected = selectedStudentId == null,
                isDark = isDarkTheme,
                accentColor = accent,
                onClick = { onSelectStudent(null) }
            )
            sortedStudents.forEach { student ->
                val isSelected = selectedStudentId == student.id
                val readCount = records.count { it.studentId == student.id }
                val isCurrentlyReading = books.any { b -> b.activeAssignments.any { it.studentId == student.id } }
                CommFilterPill(
                    label = "${student.studentNumber} ${student.fullName}",
                    count = readCount,
                    selected = isSelected,
                    isDark = isDarkTheme,
                    accentColor = if (isCurrentlyReading && !isSelected) CommDesignTokens.Amber else accent,
                    showLiveDot = isCurrentlyReading && !isSelected,
                    onClick = { onSelectStudent(student.id) }
                )
            }
        }

        // 2. CANLI GRADİENT KARNE HERO + 2x2 KPI BENTO
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.Transparent,
            shadowElevation = if (isDarkTheme) 2.dp else 4.dp,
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
                            center = Offset(size.width * 0.92f, size.height * 0.1f)
                        )
                    }
                    .padding(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = selectedStudentObj?.fullName ?: "Sınıf Okuma Karnesi",
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AnalyticsHeroStatTile(
                            label = "Kitap",
                            value = "$totalBooksRead",
                            accent = CommDesignTokens.TurquoiseGlow,
                            modifier = Modifier.weight(1f)
                        )
                        AnalyticsHeroStatTile(
                            label = "Sayfa",
                            value = "$totalPagesRead",
                            accent = Color(0xFFA78BFA),
                            modifier = Modifier.weight(1f)
                        )
                        AnalyticsHeroStatTile(
                            label = "Gün",
                            value = "$totalReadingDays",
                            accent = Color(0xFF34D399),
                            modifier = Modifier.weight(1f)
                        )
                        AnalyticsHeroStatTile(
                            label = "Syf/Gün",
                            value = "$avgPagesPerDay",
                            accent = Color(0xFFFBBF24),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 3. GÜNLÜK ORTALAMA OKUMA GRAFİĞİ
        DailyReadingPaceChartCard(
            records = records,
            students = students,
            selectedStudentId = selectedStudentId,
            isDarkTheme = isDarkTheme,
            onSelectStudent = onSelectStudent
        )

        // 4. OKUMA HIZLARI & DOĞRULUK RAPORU KARTI
        val approvedPaceKeys = remember(classRoomId, paceApprovalRevision) {
            ReadingPaceAnalysisHelper.getApprovedDayKeys(context, classRoomId)
        }
        val paceSummaryQuick = remember(students, records, books, approvedPaceKeys) {
            ReadingPaceAnalysisHelper.analyzeClass(
                students = students,
                records = records,
                books = books,
                approvedDayKeys = approvedPaceKeys
            )
        }
        val paceAccent = when {
            paceSummaryQuick.suspiciousStudentsCount > 0 -> CommDesignTokens.Rose
            paceSummaryQuick.elevatedStudentsCount > 0 -> CommDesignTokens.Amber
            else -> CommDesignTokens.OceanTeal
        }
        val paceStatusLine = when {
            paceSummaryQuick.suspiciousStudentsCount > 0 ->
                "${paceSummaryQuick.suspiciousStudentsCount} şüpheli • ${paceSummaryQuick.elevatedStudentsCount} dikkat"
            paceSummaryQuick.elevatedStudentsCount > 0 ->
                "${paceSummaryQuick.elevatedStudentsCount} yüksek tempo kaydı"
            else ->
                "Çakışmalı gün dökümü ve A4 PDF"
        }

        Surface(
            onClick = { onOpenReadingPaceReport(selectedStudentId) },
            shape = RoundedCornerShape(18.dp),
            color = CommDesignTokens.cardSurface(isDarkTheme),
            border = BorderStroke(1.2.dp, paceAccent.copy(alpha = 0.45f)),
            shadowElevation = if (isDarkTheme) 0.dp else 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .testTag("analytics_open_reading_pace_report_card")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(5.dp)
                        .fillMaxHeight()
                        .background(paceAccent)
                )
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 13.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = paceAccent.copy(alpha = if (isDarkTheme) 0.24f else 0.13f),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Speed,
                                contentDescription = null,
                                tint = paceAccent,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(11.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Okuma Hızları & Doğruluk",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = primaryText
                        )
                        Text(
                            text = paceStatusLine,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = paceAccent
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = paceAccent
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("İncele", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
        }

        // 5. SINIF KİTAP KURDU LİDERLERİ
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = CommDesignTokens.cardSurface(isDarkTheme),
            border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
            shadowElevation = if (isDarkTheme) 0.dp else 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Kitap Kurdu Liderleri",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = primaryText
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = BirizGold.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "İlk 8",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFB45309),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                readerRankings.take(8).forEachIndexed { index, (data, isReading) ->
                    val (student, count, pageStar) = data
                    val (pages, stars) = pageStar
                    val medalAccent = when (index) {
                        0 -> Color(0xFFF59E0B)
                        1 -> Color(0xFF64748B)
                        2 -> Color(0xFFEA580C)
                        else -> accent
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectStudent(if (selectedStudentId == student.id) null else student.id) }
                            .padding(vertical = 7.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = medalAccent.copy(alpha = if (index < 3) 0.20f else 0.10f),
                                modifier = Modifier.size(30.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = when (index) {
                                            0 -> "🥇"
                                            1 -> "🥈"
                                            2 -> "🥉"
                                            else -> "${index + 1}"
                                        },
                                        fontSize = if (index < 3) 14.sp else 11.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = medalAccent
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = student.fullName,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 12.5.sp,
                                        color = primaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (isReading) {
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(CommDesignTokens.AmberGold)
                                        )
                                    }
                                }
                                Text(
                                    text = "No: ${student.studentNumber} • $pages s.",
                                    fontSize = 11.sp,
                                    color = secondaryText
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = CommDesignTokens.Emerald.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = "$count Kitap",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = CommDesignTokens.Emerald,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = BirizGold.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = "+$stars ⭐",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFB45309),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    if (index < 7 && index < readerRankings.size - 1) {
                        HorizontalDivider(color = CommDesignTokens.cardBorder(isDarkTheme).copy(alpha = 0.5f))
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticsHeroStatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                fontSize = 16.sp,
                fontWeight = FontWeight.Black,
                color = accent,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.85f),
                maxLines = 1
            )
        }
    }
}

// -------------------------------------------------------------
// YARDIMCI TARİH & SIRALAMA FONKSİYONLARI
// -------------------------------------------------------------
private fun calculateDaysAgo(timestamp: Long?): Long {
    if (timestamp == null || timestamp <= 0L) return 1
    val diffMs = System.currentTimeMillis() - timestamp
    return (diffMs / (1000 * 60 * 60 * 24)).coerceAtLeast(1)
}

private fun calculateDateDiffDays(startDate: Long, endDate: Long): Int {
    val diffMs = endDate - startDate
    return ((diffMs / (1000 * 60 * 60 * 24)).toInt()).coerceAtLeast(1)
}

private val studentNumberComparator = compareBy<Student>(
    { it.studentNumber.trim().toIntOrNull() ?: Int.MAX_VALUE },
    { it.studentNumber.trim() },
    { it.fullName.lowercase(Locale("tr")) }
)
