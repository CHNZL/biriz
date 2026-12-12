package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.filled.Warning
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ActiveAssignment
import com.example.data.model.Book
import com.example.data.model.ClassRoom
import com.example.data.model.LibraryBookRequest
import com.example.data.model.LibraryRequestStatus
import com.example.data.model.ReadingRecord
import com.example.data.model.Student
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizBorder
import com.example.ui.theme.BirizDarkBgBottom
import com.example.ui.theme.BirizDarkBgTop
import com.example.ui.theme.BirizDarkCardBorder
import com.example.ui.theme.BirizDarkCardGlass
import com.example.ui.theme.BirizDarkTextMuted
import com.example.ui.theme.BirizDarkTextPrimary
import com.example.ui.theme.BirizDarkTextSecondary
import com.example.ui.theme.BirizError
import com.example.ui.theme.BirizNavyDark
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizSuccess
import com.example.ui.theme.BirizTextPrimary
import com.example.ui.theme.BirizTextSecondary
import com.example.ui.theme.BirizTurquoise
import com.example.ui.viewmodel.DashboardSubPage
import com.example.util.ExcelPdfHelper
import com.example.util.FirestoreQuotaGuard
import com.example.util.LibraryPdfReportsHelper
import com.example.util.LibraryPersistenceHelper
import com.example.util.LibraryRequestPersistenceHelper
import com.example.util.TurkishTextHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val BirizCardBg = Color.White
private val BirizGold = Color(0xFFF59E0B)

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

    // State
    var books by remember { mutableStateOf<List<Book>>(emptyList()) }
    var records by remember { mutableStateOf<List<ReadingRecord>>(emptyList()) }
    var libraryRequests by remember { mutableStateOf<List<LibraryBookRequest>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    // Active tab (0: Envanter, 1: Ödünç & İade Geçmişi, 2: Okuma Analitiği, 3: Veli Kitap İstekleri, 4: Güncel Okuma Durumları)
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

    // Sync tab with external subpage selection if provided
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

    // Filters and search
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("TÜMÜ") } // TÜMÜ, RAFTA, OKUNUYOR
    var viewMode by remember { mutableStateOf("GRID") } // GRID, LIST
    var selectedStudentFilterId by remember { mutableStateOf<String?>(null) } // null = Tüm Sınıf

    // Dialog states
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

    // Çoklu seçim ve toplu / tam silme durumu
    var isSelectionMode by remember { mutableStateOf(false) }
    var selectedBookIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showBulkDeleteConfirmDialog by remember { mutableStateOf(false) }
    var showClearReadingHistoryDialog by remember { mutableStateOf(false) }
    var showOverdueReminderDialog by remember { mutableStateOf(false) }
    var overdueThresholdDays by remember { mutableIntStateOf(com.example.util.OverdueBookReminderHelper.DEFAULT_OVERDUE_DAYS) }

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

    // Load data
    fun refreshData() {
        books = LibraryPersistenceHelper.loadBooks(context, classRoom.id)
        records = LibraryPersistenceHelper.loadReadingRecords(context, classRoom.id)
        libraryRequests = LibraryRequestPersistenceHelper.loadRequests(context, classRoom.id)
        refreshSyncIndicators()
        isLoading = false
    }

    // Sınıf değiştiğinde veya öğrenci listesi yüklendiğinde sahte/eski/bozuk kitaplık kayıtlarını otomatik temizle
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

    // Veli Kitap İstekleri sekmesi açıldığında (veya kota geri kazanımı beklerken) otomatik kurtarma eşitlemesi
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

    // Colors
    val cardBg = if (isDarkTheme) BirizDarkCardGlass else BirizCardBg
    val cardBorder = if (isDarkTheme) BirizDarkCardBorder else BirizBorder
    val primaryText = if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = if (isDarkTheme) {
                        listOf(BirizDarkBgTop, BirizDarkBgBottom)
                    } else {
                        listOf(Color(0xFFF8FAFC), Color(0xFFF1F5F9))
                    }
                )
            )
            .testTag("library_screen_root")
    ) {
        val overdueLoans = remember(books, students, overdueThresholdDays) {
            com.example.util.OverdueBookReminderHelper.findOverdueLoans(
                books = books,
                students = students,
                thresholdDays = overdueThresholdDays
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 68.dp) // space for floating dock
        ) {
            if (overdueLoans.isNotEmpty() && selectedTab in listOf(0, 1, 4)) {
                Surface(
                    onClick = { showOverdueReminderDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isDarkTheme) Color(0x35B91C1C) else Color(0xFFFEF2F2),
                    border = BorderStroke(1.dp, if (isDarkTheme) Color(0xFFF87171) else Color(0xFFFECACA)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .testTag("library_overdue_reminder_banner_button")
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
                            Text("⏰", fontSize = 16.sp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "${overdueLoans.size} kitap $overdueThresholdDays+ gündür öğrencide",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDarkTheme) Color(0xFFFCA5A5) else Color(0xFFB91C1C)
                                )
                                Text(
                                    text = "Velilere tek dokunuşla nazik bildirim gönderin (kotasız)",
                                    fontSize = 10.5.sp,
                                    color = if (isDarkTheme) Color(0xFFFECACA) else Color(0xFF991B1B)
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFDC2626)
                        ) {
                            Text(
                                text = "Hatırlat",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            // İçerik: currentSubPage'e göre gösterilir (Envanter, Ödünç & İade, Analitik)
            when (selectedTab) {
                0 -> {
                    // TAB 0: KİTAPLIK ENVANTERİ
                    LibraryInventoryView(
                        books = books,
                        students = students,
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
                            selectedBookIds = if (selectedBookIds.contains(bookId)) {
                                selectedBookIds - bookId
                            } else {
                                selectedBookIds + bookId
                            }
                        },
                        onSelectAllBooks = { ids ->
                            selectedBookIds = if (selectedBookIds.size == ids.size) emptySet() else ids.toSet()
                        },
                        onBulkDeleteSelected = {
                            if (selectedBookIds.isNotEmpty()) {
                                showBulkDeleteConfirmDialog = true
                            }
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
                        onDeleteClick = { book ->
                            bookToDelete = book
                        },
                        onCancelAssignment = { book, studentId ->
                            LibraryPersistenceHelper.cancelAssignment(context, classRoom.id, book.id, studentId)
                            refreshData()
                            Toast.makeText(context, "Ödünç kaydı iptal edildi, kitap rafa döndü.", Toast.LENGTH_SHORT).show()
                        },
                        onBatchClassReadClick = {
                            showBatchClassReadDialog = true
                        },
                        pendingRequestsCount = pendingRequestsCount,
                        onOpenRequestsTab = {
                            selectedTab = 3
                            onSelectSubPage(DashboardSubPage.KITAPLIK_ISTEKLER)
                        }
                    )
                }

                1 -> {
                    // TAB 1: ÖDÜNÇ & İADE GEÇMİŞİ (Birleşik Excel Tarzı Tablo + Ara/Sil Modalları)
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
                        onDeleteSingleRecord = { record ->
                            recordToDelete = record
                        },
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
                            Toast.makeText(
                                context,
                                "🗑️ $totalProcessed okuma kaydı temizlendi$starNote.",
                                Toast.LENGTH_LONG
                            ).show()
                        },
                        onClearAllReadingHistory = {
                            showClearReadingHistoryDialog = true
                        }
                    )
                }

                2 -> {
                    // TAB 2: OKUMA ANALİTİĞİ & ÖĞRENCİ KARNESİ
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
                    // TAB 3: VELİ KİTAP İSTEKLERİ ONAY MERKEZİ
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
                    // TAB 4: GÜNCEL KİTAP OKUMA DURUMLARI (Öğrenci No Sıralı — Her Zaman Son Kitap)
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

        // --- DİYALOGLAR ---

        // 0. Geciken Kitaplar İçin Tek Dokunuşla Nazik Hatırlatma Diyaloğu
        if (showOverdueReminderDialog) {
            val linkedCount = overdueLoans.map { it.studentId to it.isParentLinked }.distinctBy { it.first }.count { it.second }
            val uniqueStudents = overdueLoans.map { it.studentId }.distinct().size
            AlertDialog(
                onDismissRequest = { showOverdueReminderDialog = false },
                title = {
                    Text(
                        text = "📚 Geciken Kitaplar ($overdueThresholdDays+ Gün)",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Süre eşiği:", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = secondaryText)
                            listOf(7, 14, 21).forEach { daysOpt ->
                                val sel = overdueThresholdDays == daysOpt
                                Surface(
                                    onClick = { overdueThresholdDays = daysOpt },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (sel) BirizTurquoise else if (isDarkTheme) Color(0x30334E68) else Color(0xFFF1F5F9)
                                ) {
                                    Text(
                                        text = "$daysOpt gün",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (sel) Color.White else primaryText,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        if (overdueLoans.isEmpty()) {
                            Text(
                                text = "$overdueThresholdDays günü aşan aktif kitap ödüncü bulunmuyor.",
                                fontSize = 12.5.sp,
                                color = secondaryText
                            )
                        } else {
                            Text(
                                text = "$uniqueStudents öğrencide toplam ${overdueLoans.size} geciken kitap var ($linkedCount bağlı veli). Tek dokunuşla nazik bildirim gönderilir; Firestore kotası harcamaz.",
                                fontSize = 12.sp,
                                color = secondaryText
                            )
                            overdueLoans.take(12).forEach { loan ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isDarkTheme) Color(0x28DC2626) else Color(0xFFFEF2F2),
                                    border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${loan.studentName} ${if (loan.isParentLinked) "✓ Veli Bağlı" else "• Veli Bağlı Değil"}",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = primaryText
                                            )
                                            Text(
                                                text = "📖 ${loan.bookName}",
                                                fontSize = 11.sp,
                                                color = secondaryText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = Color(0xFFDC2626)
                                        ) {
                                            Text(
                                                text = "${loan.daysElapsed} gün",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        enabled = overdueLoans.isNotEmpty() && linkedCount > 0,
                        onClick = {
                            val summary = com.example.util.OverdueBookReminderHelper.sendPoliteRemindersToOverdueParents(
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
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BirizTurquoise),
                        modifier = Modifier.testTag("library_send_overdue_reminders_confirm")
                    ) {
                        Text("Nazik Hatırlatma Gönder", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                },
                dismissButton = {
                    OutlinedButton(onClick = { showOverdueReminderDialog = false }) {
                        Text("Kapat")
                    }
                }
            )
        }

        // 1. Kitap Ekle / Düzenle Diyaloğu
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
                        } else {
                            System.currentTimeMillis()
                        }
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

        // 2. Kitap Ödünç Verme Diyaloğu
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

        // 3. Kitap İade Alma ve Motivasyon Yıldızı Diyaloğu (Tekli veya Toplu Çoklu Seçim)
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

        // 4. Tüm Sınıf Okudu Toplu İşlem Diyaloğu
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

        // 5. Kitap Silme Onay Diyaloğu (Kapsamlı Uyarı ve Yıldızların Silinmesi)
        if (bookToDelete != null) {
            val book = bookToDelete!!
            val bookRecords = remember(records, book.id) {
                records.filter { it.bookId == book.id }
            }
            val activeReaders = book.activeAssignments
            val totalStarsRevoked = remember(bookRecords) {
                bookRecords.sumOf { it.earnedStars.coerceAtLeast(0) }
            }
            val affectedStudentNames = remember(bookRecords) {
                bookRecords.map { it.studentName }.distinct()
            }

            AlertDialog(
                onDismissRequest = { bookToDelete = null },
                icon = {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFFEE2E2),
                        border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Delete, contentDescription = null, tint = BirizError, modifier = Modifier.size(24.dp))
                        }
                    }
                },
                title = {
                    Text(
                        text = "Kitabı Sil?",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp,
                        textAlign = TextAlign.Center
                    )
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "\"${book.name}\" adlı kitabı kitaplık listesinden silmek üzeresiniz.",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = primaryText
                        )

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isDarkTheme) Color(0x35DC2626) else Color(0xFFFEF2F2),
                            border = BorderStroke(1.dp, if (isDarkTheme) Color(0xFFEF4444) else Color(0xFFFCA5A5)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("⚠️", fontSize = 14.sp)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "DİKKAT: Kalıcı Silme ve Yıldız İptali",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDarkTheme) Color(0xFFFCA5A5) else Color(0xFFB91C1C)
                                    )
                                }

                                Text(
                                    text = "Bu kitabı sildiğinizde kitaba bağlı tüm veriler de otomatik olarak silinecektir:",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (isDarkTheme) Color(0xFFFEE2E2) else Color(0xFF7F1D1D)
                                )

                                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(start = 4.dp)) {
                                    Text(
                                        text = "• ${bookRecords.size} adet tamamlanmış okuma geçmişi kaydı silinecektir.",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDarkTheme) Color(0xFFFEE2E2) else Color(0xFF991B1B)
                                    )
                                    if (totalStarsRevoked > 0) {
                                        Text(
                                            text = "• Bu kitabı okuyan öğrencilerin kazandığı toplam $totalStarsRevoked ⭐ Kitap Kurdu yıldızı öğrenci hanelerinden geri silinecektir.",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFB45309)
                                        )
                                    }
                                    if (activeReaders.isNotEmpty()) {
                                        Text(
                                            text = "• Şu an kitabı okumakta olan ${activeReaders.size} öğrencinin aktif ödünç kaydı iptal edilecektir.",
                                            fontSize = 11.5.sp,
                                            color = if (isDarkTheme) Color(0xFFFEE2E2) else Color(0xFF991B1B)
                                        )
                                    }
                                }

                                if (affectedStudentNames.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Etkilenen Öğrenciler (${affectedStudentNames.size}): ${affectedStudentNames.take(4).joinToString(", ")}${if (affectedStudentNames.size > 4) "..." else ""}",
                                        fontSize = 10.5.sp,
                                        color = if (isDarkTheme) Color(0xFFCBD5E1) else Color(0xFF475569)
                                    )
                                }
                            }
                        }

                        Text(
                            text = "Bu işlem geri alınamaz. Onaylıyor musunuz?",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = secondaryText
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val summary = LibraryPersistenceHelper.deleteBook(context, classRoom.id, book.id)
                            refreshData()
                            bookToDelete = null
                            val starMsg = if (summary.revokedStarsCount > 0) " ve ${summary.revokedStarsCount} ⭐ yıldız silindi." else "."
                            Toast.makeText(
                                context,
                                "🗑️ \"${summary.deletedBookName}\" kitabı, ${summary.deletedRecordsCount} okuma kaydı$starMsg",
                                Toast.LENGTH_LONG
                            ).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BirizError)
                    ) {
                        Text("Evet, Kitabı ve Yıldızları Sil", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { bookToDelete = null }) {
                        Text("Vazgeç", fontWeight = FontWeight.Bold)
                    }
                }
            )
        }

        // 6. Okuma Kaydı Silme Onay Diyaloğu
        if (recordToDelete != null) {
            val record = recordToDelete!!
            val starsEarned = record.earnedStars.coerceAtLeast(0)

            AlertDialog(
                onDismissRequest = { recordToDelete = null },
                title = { Text("Okuma Kaydını Sil?", fontWeight = FontWeight.Bold) },
                text = {
                    val starImpactNote = if (starsEarned > 0) {
                        "⚠️ Bu kayıt silindiğinde öğrencinin kazandığı +$starsEarned ⭐ Kitap Kurdu yıldızı da geri alınacaktır."
                    } else {
                        "ℹ️ Bu kayıt tekrar okuma kaydıdır (0 ⭐). Silindiğinde öğrencinin mevcut yıldızları etkilenmez."
                    }
                    Text(
                        "${record.studentName} öğrencisinin \"${record.bookName}\" okuma kaydını silmek istediğinize emin misiniz?\n\n$starImpactNote",
                        fontSize = 13.5.sp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val revoked = LibraryPersistenceHelper.deleteReadingRecord(context, classRoom.id, record.id)
                            refreshData()
                            recordToDelete = null
                            val deletedMsg = if (revoked > 0) {
                                "Kayıt ve ilgili $revoked ⭐ yıldız silindi."
                            } else {
                                "Tekrar okuma kaydı silindi (yıldızlar etkilenmedi)."
                            }
                            Toast.makeText(context, deletedMsg, Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BirizError)
                    ) {
                        Text("Sil", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { recordToDelete = null }) {
                        Text("İptal")
                    }
                }
            )
        }

        // 7. Raporlama ve Dışa Aktarma Diyaloğu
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

        // 7b. Okuma Hızları & Sahte Okuma Doğruluk Raporu Diyaloğu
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

        // 8. Çoklu Kitap Silme Onay Diyaloğu
        if (showBulkDeleteConfirmDialog && selectedBookIds.isNotEmpty()) {
            AlertDialog(
                onDismissRequest = { showBulkDeleteConfirmDialog = false },
                title = {
                    Text(
                        text = "🗑️ Seçili ${selectedBookIds.size} Kitabı Sil?",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.5.sp
                    )
                },
                text = {
                    Text(
                        text = "Seçtiğiniz ${selectedBookIds.size} adet kitap, bu kitaplara ait okuma geçmişi kayıtları ve kazanılan Kitap Kurdu yıldızları hem cihazdan hem buluttan kalıcı olarak silinecektir. Onaylıyor musunuz?",
                        fontSize = 13.sp,
                        color = primaryText
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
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
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BirizError)
                    ) {
                        Text("Evet, Seçilenleri Sil", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showBulkDeleteConfirmDialog = false }) {
                        Text("Vazgeç", fontWeight = FontWeight.Bold)
                    }
                }
            )
        }

        // 9. Tüm Sınıfın Okuma Geçmişini Güvenlikli Silme Diyaloğu
        if (showClearReadingHistoryDialog) {
            val totalStarsToRevoke = remember(records) {
                records.sumOf { it.earnedStars.coerceAtLeast(0) }
            }
            val affectedStudentsCount = remember(records) { records.map { it.studentId }.distinct().size }
            val activeLoansCount = remember(books) { books.sumOf { it.activeAssignments.size } }

            var isAcknowledged by remember { mutableStateOf(false) }
            var alsoCancelActiveLoans by remember { mutableStateOf(activeLoansCount > 0) }
            var confirmWordInput by remember { mutableStateOf("") }
            val trimmedConfirm = confirmWordInput.trim()
            val isConfirmWordValid = trimmedConfirm.equals("SİL", ignoreCase = true) ||
                trimmedConfirm.equals("SIL", ignoreCase = true)
            val canConfirmDelete = isAcknowledged && isConfirmWordValid

            AlertDialog(
                onDismissRequest = { showClearReadingHistoryDialog = false },
                icon = {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFFEE2E2),
                        border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
                        modifier = Modifier.size(50.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                tint = BirizError,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                },
                title = {
                    Text(
                        text = "Güvenlikli Okuma Geçmişi Sıfırlama",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.5.sp,
                        textAlign = TextAlign.Center
                    )
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isDarkTheme) Color(0x35DC2626) else Color(0xFFFEF2F2),
                            border = BorderStroke(1.dp, if (isDarkTheme) Color(0xFFEF4444) else Color(0xFFFCA5A5)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(11.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "⚠️ Silinecek Sınıf Verileri (${classRoom.gradeLevel}/${classRoom.section})",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDarkTheme) Color(0xFFFCA5A5) else Color(0xFFB91C1C)
                                )
                                Text(
                                    text = "• ${records.size} adet tamamlanmış okuma geçmişi kaydı silinecektir.",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDarkTheme) Color(0xFFFEE2E2) else Color(0xFF991B1B)
                                )
                                Text(
                                    text = "• $affectedStudentsCount öğrencinin kazandığı $totalStarsToRevoke ⭐ Kitap Kurdu yıldızı geri alınacaktır.",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFB45309)
                                )
                                Text(
                                    text = "• Not: Kitaplıktaki kitap listeniz silinmez, sadece okuma geçmişi sıfırlanır.",
                                    fontSize = 11.sp,
                                    color = if (isDarkTheme) Color(0xFFCBD5E1) else Color(0xFF475569)
                                )
                            }
                        }

                        if (activeLoansCount > 0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { alsoCancelActiveLoans = !alsoCancelActiveLoans }
                                    .padding(vertical = 2.dp)
                            ) {
                                Checkbox(
                                    checked = alsoCancelActiveLoans,
                                    onCheckedChange = { alsoCancelActiveLoans = it }
                                )
                                Text(
                                    text = "Aktif okunmakta olan $activeLoansCount ödünç kaydını da iptal edip kitapları rafa döndür",
                                    fontSize = 11.5.sp,
                                    color = primaryText
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { isAcknowledged = !isAcknowledged }
                                .padding(vertical = 2.dp)
                        ) {
                            Checkbox(
                                checked = isAcknowledged,
                                onCheckedChange = { isAcknowledged = it },
                                modifier = Modifier.testTag("clear_history_ack_checkbox")
                            )
                            Text(
                                text = "Tüm sınıfın okuma geçmişinin ve kazanılan Kitap Kurdu yıldızlarının kalıcı olarak silineceğini onaylıyorum.",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = primaryText
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Güvenlik Onayı: Devam etmek için kutuya SİL yazın:",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkTheme) Color(0xFFFCA5A5) else Color(0xFFB91C1C)
                            )
                            OutlinedTextField(
                                value = confirmWordInput,
                                onValueChange = { confirmWordInput = it },
                                placeholder = { Text("SİL", fontSize = 13.sp) },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = BirizError,
                                    unfocusedBorderColor = if (isConfirmWordValid) BirizSuccess else BirizBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("clear_history_confirm_input")
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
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
                        },
                        enabled = canConfirmDelete,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BirizError,
                            disabledContainerColor = BirizError.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier.testTag("confirm_clear_reading_history_button")
                    ) {
                        Icon(Icons.Default.DeleteForever, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tüm Geçmişi Kalıcı Sil", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showClearReadingHistoryDialog = false }) {
                        Text("Vazgeç", fontWeight = FontWeight.Bold)
                    }
                }
            )
        }
    }
}

// -------------------------------------------------------------
// TAB 0: KİTAPLIK ENVANTERİ BİLEŞENİ
// -------------------------------------------------------------
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LibraryInventoryView(
    books: List<Book>,
    students: List<Student>,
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
    onBatchClassReadClick: () -> Unit,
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

    val primaryText = if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary

    var showSearchDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        // Bekleyen Veli Kitap İstekleri Hızlı Uyarı Bandı
        if (pendingRequestsCount > 0) {
            Surface(
                onClick = onOpenRequestsTab,
                shape = RoundedCornerShape(12.dp),
                color = if (isDarkTheme) Color(0x35F59E0B) else Color(0xFFFFFBEB),
                border = BorderStroke(1.2.dp, Color(0xFFF59E0B)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .testTag("library_pending_requests_banner")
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
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = "Bekleyen veli isteği",
                            tint = if (isDarkTheme) Color(0xFFFCD34D) else Color(0xFFD97706),
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "$pendingRequestsCount veli kitap isteği onayınızı bekliyor",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF92400E)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFD97706)
                    ) {
                        Text(
                            text = "İncele",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // 1. SATIR: Ara, Rapor, Ekle ve Görünüm (4 Eşit Boyutlu Kompakt Buton - 38.dp)
        val accentColor = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
        val neutralBg = if (isDarkTheme) Color(0x30334E68) else Color(0xFFF1F5F9)
        val neutralBorder = if (isDarkTheme) Color(0x5064748B) else BirizBorder
        val isSearchActive = searchQuery.isNotBlank()

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Ara Butonu (Arama Penceresini Açar)
            Surface(
                onClick = { showSearchDialog = true },
                shape = RoundedCornerShape(10.dp),
                color = if (isSearchActive) {
                    if (isDarkTheme) BirizTurquoise.copy(alpha = 0.25f) else BirizNavyPrimary.copy(alpha = 0.12f)
                } else neutralBg,
                border = BorderStroke(
                    width = if (isSearchActive) 1.4.dp else 1.dp,
                    color = if (isSearchActive) accentColor else neutralBorder
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .testTag("library_search_button")
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Kitap Ara",
                        tint = if (isSearchActive) accentColor else primaryText,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "Ara",
                        fontSize = 11.sp,
                        fontWeight = if (isSearchActive) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = if (isSearchActive) accentColor else primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Rapor Butonu
            Surface(
                onClick = onExportClick,
                shape = RoundedCornerShape(10.dp),
                color = neutralBg,
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.7f)),
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .testTag("library_export_button")
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.FileDownload,
                        contentDescription = "Rapor",
                        tint = accentColor,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "Rapor",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Ekle Butonu
            Surface(
                onClick = onAddBookClick,
                shape = RoundedCornerShape(10.dp),
                color = accentColor,
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .testTag("library_add_book_button")
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Kitap Ekle",
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "Ekle",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Görünüm Butonu (Kart / Liste Değiştir)
            Surface(
                onClick = onViewModeToggle,
                shape = RoundedCornerShape(10.dp),
                color = neutralBg,
                border = BorderStroke(1.dp, neutralBorder),
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .testTag("library_view_mode_toggle")
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (viewMode == "GRID") Icons.Default.ViewList else Icons.Default.GridView,
                        contentDescription = "Görünüm Değiştir",
                        tint = primaryText,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "Görünüm",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // 2. SATIR: Tümü, Rafta, Öğrencide ve Çoklu Sil (4 Eşit Boyutlu Buton - Tek Satır)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val filters = listOf(
                Triple("TÜMÜ", Pair("Tümü", books.size), Color(0xFF475569)),
                Triple("RAFTA", Pair("Rafta", shelfCount), BirizSuccess),
                Triple("OKUNUYOR", Pair("Öğrencide", readingCount), Color(0xFFD97706))
            )

            filters.forEach { (key, titleAndCount, color) ->
                val isSelected = statusFilter == key
                val (label, count) = titleAndCount
                Surface(
                    onClick = { onStatusFilterChange(key) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) color else neutralBg,
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) color else neutralBorder
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .testTag("library_filter_${key.lowercase()}")
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = label,
                            fontSize = 10.5.sp,
                            lineHeight = 12.sp,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = if (isSelected) Color.White else primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$count",
                            fontSize = 9.5.sp,
                            lineHeight = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) Color.White.copy(alpha = 0.9f) else color,
                            maxLines = 1
                        )
                    }
                }
            }

            // Çoklu Sil Butonu (Aynı Boyutta, Satırın Sonunda ve Kırmızı)
            Surface(
                onClick = { if (books.isNotEmpty()) onToggleSelectionMode() },
                enabled = books.isNotEmpty(),
                shape = RoundedCornerShape(10.dp),
                color = when {
                    books.isEmpty() -> neutralBg.copy(alpha = 0.5f)
                    isSelectionMode -> BirizError
                    isDarkTheme -> Color(0x30DC2626)
                    else -> Color(0xFFFEF2F2)
                },
                border = BorderStroke(
                    1.dp,
                    if (books.isEmpty()) neutralBorder else BirizError.copy(alpha = 0.8f)
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .testTag("library_multi_select_button")
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (isSelectionMode) Icons.Default.Close else Icons.Default.Delete,
                        contentDescription = if (isSelectionMode) "Seçimi Kapat" else "Çoklu Sil",
                        tint = when {
                            books.isEmpty() -> secondaryText.copy(alpha = 0.5f)
                            isSelectionMode -> Color.White
                            else -> BirizError
                        },
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = if (isSelectionMode) "Kapat" else "Çoklu Sil",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            books.isEmpty() -> secondaryText.copy(alpha = 0.5f)
                            isSelectionMode -> Color.White
                            else -> BirizError
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Aktif Arama Filtresi Şeridi (Sadece arama yapılmışsa görünür)
        if (searchQuery.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = if (isDarkTheme) Color(0x2806B6D4) else Color(0xFFE0F2FE),
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("library_active_search_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "\"$searchQuery\" (${filteredBooks.size} kitap)",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        onClick = { onSearchChange("") },
                        shape = RoundedCornerShape(6.dp),
                        color = if (isDarkTheme) Color(0x35EF4444) else Color(0xFFFEE2E2),
                        modifier = Modifier.testTag("library_clear_search_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Aramayı Temizle",
                                tint = BirizError,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = "Temizle",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = BirizError
                            )
                        }
                    }
                }
            }
        }

        // Kitap Arama Penceresi (Ara Butonuna Basılınca Açılır)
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

        // Çoklu Seçim Aktifse Üst Aksiyon Çubuğu
        if (isSelectionMode && filteredBooks.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isDarkTheme) Color(0x35DC2626) else Color(0xFFFEF2F2),
                border = BorderStroke(1.dp, BirizError.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val allIds = filteredBooks.map { it.id }
                    val allSelected = selectedBookIds.size == allIds.size && allIds.isNotEmpty()
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { onSelectAllBooks(allIds) }
                    ) {
                        Checkbox(
                            checked = allSelected,
                            onCheckedChange = { onSelectAllBooks(allIds) },
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (allSelected) "Tüm Seçimi Kaldır" else "Tümünü Seç (${allIds.size})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryText
                        )
                    }

                    Button(
                        onClick = onBulkDeleteSelected,
                        enabled = selectedBookIds.isNotEmpty(),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BirizError),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Seçilenleri Sil (${selectedBookIds.size})",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Kitaplar Listesi
        if (filteredBooks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isDarkTheme) Color(0x25334E68) else Color.White,
                    border = BorderStroke(1.dp, if (isDarkTheme) Color(0x40334E68) else BirizBorder),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (isDarkTheme) Color(0x3506B6D4) else Color(0xFFE0F2FE),
                            modifier = Modifier.size(64.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = "📚", fontSize = 30.sp)
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = if (searchQuery.isNotEmpty()) "Arama kriterine uygun kitap bulunamadı" else "Kitaplıkta Henüz Kitap Yok",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = primaryText
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (searchQuery.isNotEmpty())
                                "Farklı bir kitap adı, yazar veya demirbaş numarası ile tekrar arayabilirsiniz."
                            else
                                "Sınıf kitaplığınızı oluşturmak için ilk kitabınızı ekleyin. Sıra numarası otomatik atanır ve sayfa hacmine göre yıldızlar hazır!",
                            fontSize = 12.sp,
                            color = secondaryText,
                            textAlign = TextAlign.Center,
                            lineHeight = 17.sp
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = onAddBookClick,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                            )
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("İlk Kitabı Ekle", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            }
        } else if (viewMode == "GRID") {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 160.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredBooks, key = { it.id }) { book ->
                    BookCardGridItem(
                        book = book,
                        isDarkTheme = isDarkTheme,
                        isSelectionMode = isSelectionMode,
                        isSelected = selectedBookIds.contains(book.id),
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
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredBooks, key = { it.id }) { book ->
                    BookListItem(
                        book = book,
                        isDarkTheme = isDarkTheme,
                        isSelectionMode = isSelectionMode,
                        isSelected = selectedBookIds.contains(book.id),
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
// GRID CARD BİLEŞENİ (3D KİTAP ŞEKLİNDE KART)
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
    val primaryText = if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary

    val isReading = book.activeAssignments.isNotEmpty()
    var showMenu by remember { mutableStateOf(false) }

    // Her kitaba demirbaş/kimliğe göre klasik cilt rengi
    val coverAccent = remember(book.registrationNo, book.id) {
        val bookSpinePalette = listOf(
            Color(0xFF1E3A8A), // Klasik Lacivert Cilt
            Color(0xFF047857), // Zümrüt Yeşili Cilt
            Color(0xFFB45309), // Kehribar / Tarçın Cilt
            Color(0xFF0F766E), // Turkuaz / Petrol Cilt
            Color(0xFF6D28D9), // Mürdüm / Mor Cilt
            Color(0xFFBE123C)  // Bordo / Yakut Cilt
        )
        val seed = if (book.registrationNo > 0) book.registrationNo else kotlin.math.abs(book.id.hashCode())
        bookSpinePalette[seed % bookSpinePalette.size]
    }
    val spineDark = remember(coverAccent) { lerp(coverAccent, Color.Black, 0.34f) }
    val spineHighlight = remember(coverAccent) { lerp(coverAccent, Color.White, 0.24f) }
    val ribbonColor = if (isReading) Color(0xFFD97706) else coverAccent

    val bookCoverShape = RoundedCornerShape(
        topStart = 4.dp,
        bottomStart = 4.dp,
        topEnd = 11.dp,
        bottomEnd = 11.dp
    )
    val pageBlockShape = RoundedCornerShape(
        topStart = 3.dp,
        bottomStart = 3.dp,
        topEnd = 10.dp,
        bottomEnd = 10.dp
    )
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
                lerp(Color(0xFF132238), coverAccent, 0.24f),
                lerp(Color(0xFF0D1728), coverAccent, 0.14f)
            )
        )
    } else {
        Brush.linearGradient(
            listOf(
                lerp(Color(0xFFFFFEFA), coverAccent, 0.05f),
                lerp(Color(0xFFF8F5EE), coverAccent, 0.12f)
            )
        )
    }

    val pagePaperBg = if (isDarkTheme) Color(0xFF334155) else Color(0xFFF4ECDA)
    val pagePaperBorder = if (isDarkTheme) Color(0xFF475569) else Color(0xFFD6CBB3)
    val pageLineColor = if (isDarkTheme) Color(0xFF64748B).copy(alpha = 0.55f) else Color(0xFFC8B99B).copy(alpha = 0.8f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isSelectionMode) {
                    Modifier.clickable { onToggleSelect() }
                } else Modifier
            )
            .testTag("book_card_${book.registrationNo}")
    ) {
        // 1. ARKA KATMAN: KİTABIN SAĞ VE ALT SAYFA KENARLARI (3D SAYFA BLOĞU)
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(start = 6.dp, top = 5.dp)
                .clip(pageBlockShape)
                .background(pagePaperBg)
                .border(1.dp, pagePaperBorder, pageBlockShape)
                .drawBehind {
                    val lineStroke = 0.8.dp.toPx()
                    // Sağ kenarda sayfa katman çizgileri
                    drawLine(
                        color = pageLineColor,
                        start = Offset(size.width - 2.4.dp.toPx(), 4.dp.toPx()),
                        end = Offset(size.width - 2.4.dp.toPx(), size.height - 4.dp.toPx()),
                        strokeWidth = lineStroke
                    )
                    // Alt kenarda sayfa katman çizgileri
                    drawLine(
                        color = pageLineColor,
                        start = Offset(4.dp.toPx(), size.height - 2.4.dp.toPx()),
                        end = Offset(size.width - 4.dp.toPx(), size.height - 2.4.dp.toPx()),
                        strokeWidth = lineStroke
                    )
                }
        )

        // 2. ÖN KATMAN: KİTAP KAPAĞI VE CİLT SIRTI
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
                    isReading -> Color(0xFFF59E0B).copy(alpha = 0.72f)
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
                        // Sol Cilt Sırtı (Silindirik gölgelendirme)
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(spineDark, coverAccent, spineHighlight, spineDark),
                                startX = 0f,
                                endX = spineW
                            ),
                            topLeft = Offset.Zero,
                            size = Size(spineW, size.height)
                        )

                        // Sırt üzerindeki yatay dekoratif altın/beyaz şeritler
                        val bandColor = Color.White.copy(alpha = 0.45f)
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

                        // Sırt - Kapak birleşim oluğu (Menteşe gölgesi)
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

                        // Kapak içi zarif çerçeve çizgisi
                        val insetLeft = spineW + 5.dp.toPx()
                        val insetMargin = 5.dp.toPx()
                        val frameW = (size.width - insetLeft - insetMargin).coerceAtLeast(10f)
                        val frameH = (size.height - insetMargin * 2f).coerceAtLeast(10f)
                        drawRoundRect(
                            color = coverAccent.copy(alpha = if (isDarkTheme) 0.34f else 0.18f),
                            topLeft = Offset(insetLeft, insetMargin),
                            size = Size(frameW, frameH),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                            style = Stroke(width = 0.9.dp.toPx())
                        )

                        // Üst kenardan sarkan çentikli Kitap Ayracı Şeridi
                        val ribbonW = 11.dp.toPx()
                        val ribbonH = 14.dp.toPx()
                        val ribbonX = (size.width - 46.dp.toPx()).coerceAtLeast(spineW + 40.dp.toPx())
                        if (ribbonX + ribbonW < size.width - 26.dp.toPx()) {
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
                        .padding(start = 20.dp, end = 9.dp, top = 8.dp, bottom = 9.dp)
                ) {
                    // Üst Satır: Demirbaş No + Menü / Seçim Kutusu
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isSelectionMode) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { onToggleSelect() },
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = coverAccent.copy(alpha = if (isDarkTheme) 0.35f else 0.14f),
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
                            IconButton(
                                onClick = { showMenu = true },
                                modifier = Modifier.size(26.dp)
                            ) {
                                Text("⋮", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = secondaryText)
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
                                    leadingIcon = {
                                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                )
                                if (isReading && book.activeAssignments.isNotEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text("Ödünç Kaydını İptal Et (Rafa Al)") },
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
                                    leadingIcon = {
                                        Icon(Icons.Default.Delete, contentDescription = null, tint = BirizError, modifier = Modifier.size(16.dp))
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Kapak İsimlik Alanı (Kitap Adı + Yazar + Sayfa/Yıldız)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 64.dp),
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
                            Spacer(modifier = Modifier.height(5.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = "📄 ${book.pageCount} s.",
                                    fontSize = 10.5.sp,
                                    color = secondaryText
                                )
                                Text(
                                    text = "• +${LibraryPersistenceHelper.calculateReadingStars(book.pageCount)} ⭐",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BirizGold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(7.dp))

                    // Durum Rozeti (Ödünçte ise okuyan(lar), değilse Rafta)
                    val readers = book.activeAssignments
                    val isGivenToStudents = readers.isNotEmpty()

                    if (isGivenToStudents) {
                        val isMultiple = readers.size > 1
                        val displayText = when {
                            isMultiple -> "👥 ${readers.size} Kişide Okunuyor"
                            readers.size == 1 -> {
                                val first = readers.first()
                                val days = calculateDaysAgo(first.assignmentDate)
                                "👤 ${first.studentName} ($days. gün)"
                            }
                            else -> {
                                val days = calculateDaysAgo(book.assignmentDate)
                                "👤 ${book.currentStudentName} ($days. gün)"
                            }
                        }

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(7.dp),
                            color = if (isDarkTheme) Color(0x3878350F) else Color(0xFFFEF3C7),
                            border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.7f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = displayText,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF92400E),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(7.dp),
                            color = if (isDarkTheme) Color(0x30059669) else Color(0xFFD1FAE5),
                            border = BorderStroke(1.dp, if (isDarkTheme) Color(0x5010B981) else Color(0xFFA7F3D0))
                        ) {
                            Text(
                                text = "🟢 Rafta",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkTheme) Color(0xFF6EE7B7) else Color(0xFF065F46),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 5.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Aksiyon Butonları: Yan yana "Ödünç Ver" ve "İade Al"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onBorrowClick,
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp),
                            shape = RoundedCornerShape(7.dp),
                            border = BorderStroke(1.dp, if (isDarkTheme) BirizTurquoise else BirizNavyPrimary),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text(
                                text = "Ödünç Ver",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                            )
                        }

                        Button(
                            onClick = onReturnClick,
                            enabled = isReading,
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp),
                            shape = RoundedCornerShape(7.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFD97706),
                                disabledContainerColor = if (isDarkTheme) Color(0x3064748B) else Color(0xFFE2E8F0)
                            ),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text(
                                text = "İade Al",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isReading) Color.White else Color.Gray
                            )
                        }
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------
// LIST ROW BİLEŞENİ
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
    val cardBg = if (isDarkTheme) BirizDarkCardGlass else BirizCardBg
    val cardBorder = if (isDarkTheme) BirizDarkCardBorder else BirizBorder
    val primaryText = if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary

    val isReading = book.activeAssignments.isNotEmpty()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isSelectionMode) {
                    Modifier.clickable { onToggleSelect() }
                } else Modifier
            ),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) BirizError.copy(alpha = 0.12f) else cardBg
        ),
        border = BorderStroke(
            if (isSelected) 1.5.dp else 1.dp,
            if (isSelected) BirizError else cardBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Demirbaş & Detaylar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                if (isSelectionMode) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = { onToggleSelect() },
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isDarkTheme) Color(0x40334E68) else Color(0xFFE2E8F0)
                ) {
                    Text(
                        text = "#${book.registrationNo}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = TurkishTextHelper.toTurkishTitleCase(book.name),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (book.author.isNotBlank()) {
                            Text(
                                text = book.author,
                                fontSize = 11.sp,
                                color = secondaryText
                            )
                            Text(" • ", fontSize = 11.sp, color = secondaryText)
                        }
                        if (book.pageCount > 0) {
                            Text(
                                text = "${book.pageCount} s. (+${LibraryPersistenceHelper.calculateReadingStars(book.pageCount)} ⭐)",
                                fontSize = 11.sp,
                                color = secondaryText
                            )
                        }
                    }
                    val readers = book.activeAssignments
                    val isGivenToStudents = readers.isNotEmpty() || !book.currentStudentName.isNullOrBlank()

                    if (isGivenToStudents) {
                        val isMultiple = readers.size > 1
                        val (icon, readerText) = when {
                            isMultiple -> "👥 " to "${readers.size} Kişide Okunuyor"
                            readers.size == 1 -> {
                                val first = readers.first()
                                val days = calculateDaysAgo(first.assignmentDate)
                                "👤 " to "${first.studentName} ($days. gün)"
                            }
                            else -> {
                                val days = calculateDaysAgo(book.assignmentDate)
                                "👤 " to "${book.currentStudentName} ($days. gün)"
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            Text(icon, fontSize = 11.sp)
                            Text(
                                text = readerText,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFD97706),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            Text("🟢 ", fontSize = 10.sp)
                            Text(
                                text = "Rafta",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isDarkTheme) Color(0xFF6EE7B7) else Color(0xFF059669)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Aksiyon Butonları: Yan yana "Ödünç Ver" ve "İade Al"
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // 1. Ödünç Ver Butonu (Her zaman mevcut; kitap birden fazla öğrenciye de verilebilir)
                OutlinedButton(
                    onClick = onBorrowClick,
                    modifier = Modifier.height(30.dp),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, if (isDarkTheme) BirizTurquoise else BirizNavyPrimary),
                    contentPadding = PaddingValues(horizontal = 7.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = "Ödünç Ver",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                    )
                }

                // 2. İade Al Butonu (Rafta ise pasif/disabled, öğrencide ise aktif)
                Button(
                    onClick = onReturnClick,
                    enabled = isReading,
                    modifier = Modifier.height(30.dp),
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFD97706),
                        disabledContainerColor = if (isDarkTheme) Color(0x3064748B) else Color(0xFFE2E8F0)
                    ),
                    contentPadding = PaddingValues(horizontal = 7.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = "İade Al",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isReading) Color.White else Color.Gray
                    )
                }

                IconButton(
                    onClick = onEditClick,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(imageVector = Icons.Default.Edit, contentDescription = "Düzenle", modifier = Modifier.size(15.dp), tint = secondaryText)
                }

                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(imageVector = Icons.Default.Delete, contentDescription = "Sil", modifier = Modifier.size(15.dp), tint = BirizError)
                }
            }
        }
    }
}

// -------------------------------------------------------------
// TAB 1: ÖDÜNÇ & İADE HAREKETLERİ LİSTESİ
// -------------------------------------------------------------
@Composable
private fun ReadingMovementsView(
    books: List<Book>,
    records: List<ReadingRecord>,
    students: List<Student>,
    isDarkTheme: Boolean,
    onReturnBook: (Book) -> Unit,
    onCancelAssignment: (Book, String) -> Unit,
    onDeleteRecord: (ReadingRecord) -> Unit,
    onClearAllReadingHistory: () -> Unit
) {
    var subTab by remember { mutableStateOf("TUMU") } // TUMU, AKTIF, TAMAMLANAN
    var movementSearch by remember { mutableStateOf("") }

    val primaryText = if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary

    // Aktif Okumalar (Kitaplar üzerinden)
    val activeAssignmentsList = remember(books) {
        books.flatMap { book ->
            book.activeAssignments.map { assignment ->
                Pair(book, assignment)
            }
        }
    }

    val filteredRecords = remember(records, movementSearch) {
        if (movementSearch.isBlank()) records else {
            records.filter {
                it.studentName.contains(movementSearch, ignoreCase = true) ||
                        it.bookName.contains(movementSearch, ignoreCase = true)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        // Arama ve Alt Filtreler
        OutlinedTextField(
            value = movementSearch,
            onValueChange = { movementSearch = it },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            placeholder = { Text("Öğrenci veya kitap adı ara...", fontSize = 12.5.sp) },
            leadingIcon = {
                Icon(imageVector = Icons.Default.Search, contentDescription = "Ara", modifier = Modifier.size(18.dp))
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp)
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val tabs = listOf(
                Pair("TUMU", "Tüm Hareketler (${activeAssignmentsList.size + records.size})"),
                Pair("AKTIF", "🟠 Okunuyor (${activeAssignmentsList.size})"),
                Pair("TAMAMLANAN", "🟢 İade Edilen (${records.size})")
            )

            tabs.forEach { (key, title) ->
                val isSelected = subTab == key
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { subTab = key },
                    color = if (isSelected) {
                        if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                    } else if (isDarkTheme) Color(0x30334E68) else Color(0xFFF1F5F9),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = title,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) Color.White else primaryText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 7.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Tüm Sınıfın Okuma Geçmişini Güvenlikli Silme Butonu
        if (records.isNotEmpty() || activeAssignmentsList.isNotEmpty()) {
            Surface(
                onClick = onClearAllReadingHistory,
                shape = RoundedCornerShape(10.dp),
                color = if (isDarkTheme) Color(0x35DC2626) else Color(0xFFFEF2F2),
                border = BorderStroke(1.dp, BirizError.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("library_clear_reading_history_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Security,
                        contentDescription = null,
                        tint = if (isDarkTheme) Color(0xFFFCA5A5) else Color(0xFFB91C1C),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Tüm Sınıfın Okuma Geçmişini Güvenle Sil",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDarkTheme) Color(0xFFFCA5A5) else Color(0xFFB91C1C)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 1. Aktif Okumalar
            if (subTab == "TUMU" || subTab == "AKTIF") {
                if (activeAssignmentsList.isNotEmpty()) {
                    item {
                        Text(
                            text = "🟠 ŞU AN OKUNMAKTA OLAN KİTAPLAR",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFD97706)
                        )
                    }

                    items(activeAssignmentsList) { (book, assignment) ->
                        val days = calculateDaysAgo(assignment.assignmentDate)
                        val isOverdue = days >= com.example.util.OverdueBookReminderHelper.DEFAULT_OVERDUE_DAYS
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isOverdue) {
                                    if (isDarkTheme) Color(0x457F1D1D) else Color(0xFFFEF2F2)
                                } else {
                                    if (isDarkTheme) Color(0x4078350F) else Color(0xFFFEF3C7)
                                }
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (isOverdue) Color(0xFFEF4444).copy(alpha = 0.65f) else Color(0xFFF59E0B).copy(alpha = 0.5f)
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = assignment.studentName,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = primaryText
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = if (isOverdue) Color(0xFFDC2626) else Color(0xFFD97706)
                                        ) {
                                            Text(
                                                text = if (isOverdue) "⚠️ $days gün • Gecikti" else "$days. gün",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "📖 ${book.name} (#${book.registrationNo})",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                                    )
                                    Text(
                                        text = "Veriliş: ${formatTimestamp(assignment.assignmentDate)}",
                                        fontSize = 10.5.sp,
                                        color = secondaryText
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Button(
                                        onClick = { onReturnBook(book) },
                                        shape = RoundedCornerShape(6.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        modifier = Modifier.height(30.dp)
                                    ) {
                                        Text("İade Al", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    }

                                    OutlinedButton(
                                        onClick = { onCancelAssignment(book, assignment.studentId) },
                                        shape = RoundedCornerShape(6.dp),
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                        modifier = Modifier.height(30.dp)
                                    ) {
                                        Text("İptal", fontSize = 11.sp, color = BirizError)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Tamamlanan Okumalar
            if (subTab == "TUMU" || subTab == "TAMAMLANAN") {
                if (filteredRecords.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "🟢 TAMAMLANAN OKUMA VE İADE KAYITLARI",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = BirizSuccess
                        )
                    }

                    items(filteredRecords, key = { it.id }) { record ->
                        val stars = record.earnedStars.coerceAtLeast(0)
                        val isRepeatReadRecord = stars == 0
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isDarkTheme) BirizDarkCardGlass else BirizCardBg
                            ),
                            border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = record.studentName,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = primaryText
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = if (isRepeatReadRecord) {
                                                if (isDarkTheme) Color(0x3064748B) else Color(0xFFF1F5F9)
                                            } else {
                                                BirizGold.copy(alpha = 0.2f)
                                            },
                                            border = BorderStroke(
                                                1.dp,
                                                if (isRepeatReadRecord) {
                                                    if (isDarkTheme) Color(0xFF64748B) else Color(0xFFCBD5E1)
                                                } else BirizGold
                                            )
                                        ) {
                                            Text(
                                                text = if (isRepeatReadRecord) "Tekrar • 0 ⭐" else "+$stars ⭐",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isRepeatReadRecord) {
                                                    if (isDarkTheme) BirizDarkTextSecondary else Color(0xFF475569)
                                                } else BirizGold,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "📘 ${record.bookName} (${record.pageCount} Sayfa)",
                                        fontSize = 12.sp,
                                        color = primaryText
                                    )
                                    Text(
                                        text = "Süreç: ${formatTimestamp(record.startDate)} ➔ ${formatTimestamp(record.endDate)}",
                                        fontSize = 10.5.sp,
                                        color = secondaryText
                                    )
                                }

                                IconButton(
                                    onClick = { onDeleteRecord(record) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Kaydı Sil",
                                        tint = BirizError.copy(alpha = 0.8f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (activeAssignmentsList.isEmpty() && filteredRecords.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Henüz bir okuma hareketi gerçekleşmedi.",
                            fontSize = 13.sp,
                            color = secondaryText
                        )
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------
// TAB 2: OKUMA ANALİTİĞİ & ÖĞRENCİ KARNESİ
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
    val primaryText = if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary

    // Filtrelenmiş veya Tüm Sınıf Kayıtları
    val displayRecords = remember(records, selectedStudentId) {
        if (selectedStudentId == null) records else records.filter { it.studentId == selectedStudentId }
    }

    // 4 Bento KPI
    val totalBooksRead = displayRecords.size
    val totalPagesRead = displayRecords.sumOf { it.pageCount }
    val totalReadingDays = remember(displayRecords) {
        displayRecords.sumOf { rec ->
            calculateDateDiffDays(rec.startDate, rec.endDate).coerceAtLeast(1)
        }
    }
    val avgPagesPerDay = remember(totalPagesRead, totalReadingDays) {
        if (totalReadingDays > 0) totalPagesRead / totalReadingDays else 0
    }

    // En Çok Okuyan Öğrenciler Sıralaması (Leaderboard)
    val readerRankings = remember(records, students) {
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

    val sortedStudents = remember(students) {
        students.sortedWith(studentNumberComparator)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        // Öğrenci Filtreleme Şeridi
        Text(
            text = "👤 ÖĞRENCİ SEÇİMİ VE ANALİZ FİLTRESİ",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = secondaryText
        )
        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Tüm Sınıf Seçeneği
            val isAllSelected = selectedStudentId == null
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelectStudent(null) },
                color = if (isAllSelected) {
                    if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                } else if (isDarkTheme) Color(0x35334E68) else Color(0xFFE2E8F0),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = "🏫 Tüm Sınıf (${students.size})",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isAllSelected) Color.White else primaryText,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }

            // Öğrenci Butonları (Öğrenci numarasına göre sayısal sıralı)
            sortedStudents.forEach { student ->
                val isSelected = selectedStudentId == student.id
                val readCount = records.count { it.studentId == student.id }
                val isCurrentlyReading = books.any { b -> b.activeAssignments.any { it.studentId == student.id } }

                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectStudent(student.id) },
                    color = if (isSelected) {
                        if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                    } else if (isDarkTheme) Color(0x25334E68) else Color(0xFFF1F5F9),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) Color.Transparent else if (isDarkTheme) Color(0x4064748B) else BirizBorder
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isCurrentlyReading) {
                            Text("🟡", fontSize = 9.sp)
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = "${student.studentNumber} ${student.fullName}",
                            fontSize = 11.5.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) Color.White else primaryText
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = CircleShape,
                            color = if (isSelected) Color.White.copy(alpha = 0.25f) else BirizSuccess.copy(alpha = 0.15f)
                        ) {
                            Text(
                                text = "$readCount",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) Color.White else BirizSuccess,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 4 Bento KPI Kartı (2x2 Grid)
        val selectedStudentObj = students.firstOrNull { it.id == selectedStudentId }
        Text(
            text = if (selectedStudentObj != null) "📊 ${selectedStudentObj.fullName} - Okuma Karnesi" else "📊 SINIF GENEL OKUMA PERFORMANSI",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            KpiBentoCard(
                title = "Okunan Kitap",
                value = "$totalBooksRead",
                subtext = "Tamamlanan eser",
                icon = "📚",
                accentColor = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                isDark = isDarkTheme,
                modifier = Modifier.weight(1f)
            )
            KpiBentoCard(
                title = "Okunan Sayfa",
                value = "$totalPagesRead",
                subtext = "Toplam hacim",
                icon = "📄",
                accentColor = Color(0xFF7C3AED),
                isDark = isDarkTheme,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            KpiBentoCard(
                title = "Toplam Süre",
                value = "$totalReadingDays Gün",
                subtext = "Kitap başında geçen",
                icon = "⏱️",
                accentColor = Color(0xFF059669),
                isDark = isDarkTheme,
                modifier = Modifier.weight(1f)
            )
            KpiBentoCard(
                title = "Günlük Hacim",
                value = "$avgPagesPerDay s/gün",
                subtext = "Ortalama tempo",
                icon = "📈",
                accentColor = Color(0xFFD97706),
                isDark = isDarkTheme,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Günlük Ortalama Sayfa Grafiği (Sağda Bugün, Sola Doğru Geçmişe Kaydırılabilir + Anomali Tespiti)
        DailyReadingPaceChartCard(
            records = records,
            students = students,
            selectedStudentId = selectedStudentId,
            isDarkTheme = isDarkTheme,
            onSelectStudent = onSelectStudent
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Okuma Hızları & Doğruluk Analizi Raporu Hızlı Erişim Kartı
        val approvedPaceKeys = remember(classRoomId, paceApprovalRevision) {
            com.example.util.ReadingPaceAnalysisHelper.getApprovedDayKeys(context, classRoomId)
        }
        val paceSummaryQuick = remember(students, records, books, approvedPaceKeys) {
            com.example.util.ReadingPaceAnalysisHelper.analyzeClass(
                students = students,
                records = records,
                books = books,
                approvedDayKeys = approvedPaceKeys
            )
        }
        val paceAccent = when {
            paceSummaryQuick.suspiciousStudentsCount > 0 -> Color(0xFFDC2626)
            paceSummaryQuick.elevatedStudentsCount > 0 -> Color(0xFFD97706)
            else -> Color(0xFF0D9488)
        }
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable { onOpenReadingPaceReport(selectedStudentId) }
                .testTag("analytics_open_reading_pace_report_card"),
            shape = RoundedCornerShape(14.dp),
            color = if (isDarkTheme) paceAccent.copy(alpha = 0.14f) else paceAccent.copy(alpha = 0.08f),
            border = BorderStroke(1.dp, paceAccent.copy(alpha = 0.35f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = "🚀", fontSize = 20.sp)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Okuma Hızları & Doğruluk Raporu",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = primaryText
                    )
                    val quickStatusText = when {
                        paceSummaryQuick.suspiciousStudentsCount > 0 ->
                            "${paceSummaryQuick.suspiciousStudentsCount} şüpheli, ${paceSummaryQuick.elevatedStudentsCount} dikkat kaydı • Çakışmalı gün dökümü ve PDF"
                        paceSummaryQuick.elevatedStudentsCount > 0 ->
                            "${paceSummaryQuick.elevatedStudentsCount} yüksek tempo kaydı • Çakışmalı gün dökümü ve PDF"
                        else ->
                            "Kişi kişi çakışmalı tarih aralığı sayfa yükü ve A4 PDF raporu"
                    }
                    Text(
                        text = quickStatusText,
                        fontSize = 11.sp,
                        color = secondaryText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = paceAccent
                ) {
                    Text(
                        text = "İncele",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Sınıf Kitap Kurdu Liderlik Sıralaması
        Text(
            text = "🏆 SINIF KİTAP KURDU LİDERLERİ",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = primaryText
        )
        Spacer(modifier = Modifier.height(6.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (isDarkTheme) BirizDarkCardGlass else BirizCardBg
            ),
            border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder)
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                readerRankings.take(8).forEachIndexed { index, (data, isReading) ->
                    val (student, count, pageStar) = data
                    val (pages, stars) = pageStar

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = when (index) {
                                    0 -> "🥇"
                                    1 -> "🥈"
                                    2 -> "🥉"
                                    else -> "  ${index + 1}."
                                },
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = student.fullName,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp,
                                        color = primaryText
                                    )
                                    if (isReading) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("🟡", fontSize = 8.sp)
                                    }
                                }
                                Text(
                                    text = "No: ${student.studentNumber} • $pages Sayfa",
                                    fontSize = 10.5.sp,
                                    color = secondaryText
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = BirizSuccess.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = "$count Kitap",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BirizSuccess,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = BirizGold.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = "+$stars ⭐",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BirizGold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    if (index < 7 && index < readerRankings.size - 1) {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 2.dp),
                            color = if (isDarkTheme) Color(0x20FFFFFF) else Color(0xFFF1F5F9)
                        )
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------
// BENTO KPI KART BİLEŞENİ
// -------------------------------------------------------------
@Composable
private fun KpiBentoCard(
    title: String,
    value: String,
    subtext: String,
    icon: String,
    accentColor: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isDark) BirizDarkCardGlass else BirizCardBg
        ),
        border = BorderStroke(1.dp, if (isDark) BirizDarkCardBorder else BirizBorder)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    fontSize = 11.sp,
                    color = if (isDark) BirizDarkTextSecondary else BirizTextSecondary
                )
                Text(text = icon, fontSize = 16.sp)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
                color = accentColor
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtext,
                fontSize = 10.sp,
                color = if (isDark) BirizDarkTextMuted else BirizTextSecondary
            )
        }
    }
}

// -------------------------------------------------------------
// BİLEŞEN: KULLANIŞLI & ŞIK TARİH SEÇİCİ (BUGÜN / DÜN / TAKVİM)
// -------------------------------------------------------------
@Composable
internal fun BirizDatePickerField(
    label: String,
    dateStr: String,
    onDateChange: (String) -> Unit,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val todayStr = remember { SimpleDateFormat("dd.MM.yyyy", Locale("tr")).format(Date()) }
    val yesterdayStr = remember {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_MONTH, -1)
        SimpleDateFormat("dd.MM.yyyy", Locale("tr")).format(cal.time)
    }

    val openCalendar = {
        val cal = Calendar.getInstance()
        try {
            val parsed = SimpleDateFormat("dd.MM.yyyy", Locale("tr")).parse(dateStr)
            if (parsed != null) cal.time = parsed
        } catch (_: Exception) {}
        android.app.DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                val selectedCal = Calendar.getInstance()
                selectedCal.set(year, month, dayOfMonth)
                onDateChange(SimpleDateFormat("dd.MM.yyyy", Locale("tr")).format(selectedCal.time))
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
            value = dateStr,
            onValueChange = onDateChange,
            label = { Text(label, fontSize = 12.sp) },
            trailingIcon = {
                IconButton(onClick = openCalendar) {
                    Icon(
                        imageVector = Icons.Default.CalendarToday,
                        contentDescription = "Takvimden Seç",
                        tint = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        )

        // Hızlı Tarih Seçim Butonları
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val isToday = dateStr == todayStr
            val isYesterday = dateStr == yesterdayStr

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isToday) (if (isDarkTheme) BirizTurquoise else BirizNavyPrimary) else (if (isDarkTheme) Color(0x35334E68) else Color(0xFFF1F5F9)),
                border = BorderStroke(1.dp, if (isToday) Color.Transparent else if (isDarkTheme) Color(0x5064748B) else BirizBorder),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onDateChange(todayStr) }
            ) {
                Text(
                    text = "📍 Bugün",
                    fontSize = 11.5.sp,
                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                    color = if (isToday) Color.White else if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isYesterday) (if (isDarkTheme) BirizTurquoise else BirizNavyPrimary) else (if (isDarkTheme) Color(0x35334E68) else Color(0xFFF1F5F9)),
                border = BorderStroke(1.dp, if (isYesterday) Color.Transparent else if (isDarkTheme) Color(0x5064748B) else BirizBorder),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onDateChange(yesterdayStr) }
            ) {
                Text(
                    text = "⏪ Dün",
                    fontSize = 11.5.sp,
                    fontWeight = if (isYesterday) FontWeight.Bold else FontWeight.Medium,
                    color = if (isYesterday) Color.White else if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isDarkTheme) Color(0x2506B6D4) else Color(0xFFE0F2FE),
                border = BorderStroke(1.dp, if (isDarkTheme) BirizTurquoise.copy(alpha = 0.5f) else Color(0xFFBAE6FD)),
                modifier = Modifier
                    .weight(1.2f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = openCalendar)
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                        tint = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "🗓️ Takvim",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                    )
                }
            }
        }
    }
}

// -------------------------------------------------------------
// DİYALOG: KİTAP EKLE / DÜZENLE
// -------------------------------------------------------------
@Composable
private fun AddEditBookDialog(
    existingBooks: List<Book>,
    students: List<Student>,
    bookToEdit: Book?,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onSave: (name: String, author: String, pageCount: Int, registrationNo: Int, assignStudentId: String?, assignDate: String?) -> Unit,
    onAssignExistingBook: (existingBook: Book, studentId: String, assignDate: String) -> Unit = { _, _, _ -> }
) {
    var name by remember { mutableStateOf(bookToEdit?.name ?: "") }
    var author by remember { mutableStateOf(bookToEdit?.author ?: "") }
    var pageCountStr by remember { mutableStateOf(if ((bookToEdit?.pageCount ?: 0) > 0) bookToEdit!!.pageCount.toString() else "") }

    // Otomatik Demirbaş No (Boşlukları arar ve en küçük boştaki numarayı atar)
    val autoRegNo = remember(existingBooks, bookToEdit) {
        bookToEdit?.registrationNo ?: LibraryPersistenceHelper.findNextAvailableRegistrationNo(existingBooks)
    }

    // Öğrenciye Hemen Ver Seçeneği
    var assignImmediately by remember { mutableStateOf(false) }
    var selectedStudentId by remember { mutableStateOf<String?>(null) }
    val todayDateStr = remember { SimpleDateFormat("dd.MM.yyyy", Locale("tr")).format(Date()) }
    var assignmentDateStr by remember { mutableStateOf(todayDateStr) }

    // Kitap ekleme modunda kitaplıkta zaten kayıtlı olan kitabı yakala -> doğrudan öğrenciye ödünç verme modu
    val matchedExistingBook = remember(name, bookToEdit, existingBooks) {
        if (bookToEdit != null) null
        else LibraryRequestPersistenceHelper.findMatchingLibraryBook(existingBooks, name)
    }

    // Düzenleme modunda başka bir kitapla isim çakışması kontrolü (sadece düzenleme modunda hata olarak engeller)
    val isEditDuplicate = remember(name, bookToEdit, existingBooks) {
        if (bookToEdit == null) false else {
            val trimmedUpper = TurkishTextHelper.toTurkishUpperCase(name.trim())
            trimmedUpper.isNotEmpty() && existingBooks.any { b ->
                b.id != bookToEdit.id && TurkishTextHelper.toTurkishUpperCase(b.name.trim()) == trimmedUpper
            }
        }
    }

    // Kayıtlı kitap eşleştiğinde yazar/sayfa bilgilerini otomatik doldur ve hemen ödünç verme panelini aç
    LaunchedEffect(matchedExistingBook?.id) {
        if (matchedExistingBook != null) {
            author = matchedExistingBook.author
            pageCountStr = matchedExistingBook.pageCount.toString()
            if (students.isNotEmpty()) {
                assignImmediately = true
            }
            val alreadyReadingIds = matchedExistingBook.activeAssignments.map { it.studentId }.toSet()
            if (selectedStudentId != null && selectedStudentId in alreadyReadingIds) {
                selectedStudentId = null
            }
        }
    }

    // Sayfa sayısı zorunlu kontrolü
    val effectivePageCount = matchedExistingBook?.pageCount ?: (pageCountStr.toIntOrNull() ?: 0)
    val isPageValid = effectivePageCount > 0

    // Akıllı Tamamlama Önerileri (Kitap nesnesi olarak — dokununca bilgiler dolar ve hemen ödünç verilebilir)
    val bookSuggestions = remember(name, bookToEdit, existingBooks, matchedExistingBook) {
        val query = name.trim()
        if (bookToEdit != null || query.length < 2) emptyList() else {
            val upperQuery = TurkishTextHelper.toTurkishUpperCase(query)
            existingBooks
                .filter { b ->
                    b.id != matchedExistingBook?.id &&
                        TurkishTextHelper.toTurkishUpperCase(b.name).contains(upperQuery)
                }
                .distinctBy { TurkishTextHelper.toTurkishUpperCase(it.name.trim()) }
                .take(4)
        }
    }

    val alreadyReadingStudentIds = remember(matchedExistingBook) {
        matchedExistingBook?.activeAssignments?.map { it.studentId }?.toSet().orEmpty()
    }

    val primaryText = if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .padding(horizontal = 14.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            val maxDialogHeight = maxHeight * 0.90f

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxDialogHeight),
                shape = RoundedCornerShape(22.dp),
                color = if (isDarkTheme) Color(0xFF0F1E38) else Color.White,
                border = BorderStroke(1.2.dp, if (isDarkTheme) BirizDarkCardBorder else Color(0xFFE2E8F0)),
                shadowElevation = 8.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                ) {
                    // 1. SABİT BAŞLIK (Her zaman en üstte sabit)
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
                                shape = RoundedCornerShape(12.dp),
                                color = if (isDarkTheme) Color(0x350D9488) else Color(0xFFCCFBF1),
                                border = BorderStroke(1.dp, if (isDarkTheme) BirizTurquoise else Color(0xFF5EEAD4)),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.MenuBook,
                                        contentDescription = null,
                                        tint = if (isDarkTheme) BirizTurquoise else Color(0xFF0F766E),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            Column {
                                Text(
                                    text = when {
                                        bookToEdit != null -> "Kitabı Düzenle"
                                        matchedExistingBook != null -> "Kayıtlı Kitabı Hemen Ödünç Ver"
                                        else -> "Yeni Kitap Ekle"
                                    },
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = primaryText
                                )
                                Text(
                                    text = when {
                                        bookToEdit != null -> "Kitap bilgilerini güncelleyin"
                                        matchedExistingBook != null -> "Kitaplık #${matchedExistingBook.registrationNo} • Aşağıdan öğrenci seçin"
                                        else -> "Yeni eser ekleyin veya kayıtlı kitabı seçip hemen ödünç verin"
                                    },
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = secondaryText
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Kapat",
                                tint = secondaryText,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    HorizontalDivider(
                        color = if (isDarkTheme) Color(0x3064748B) else Color(0xFFF1F5F9),
                        thickness = 1.dp,
                        modifier = Modifier.padding(vertical = 10.dp)
                    )

                    // 2. KAYDIRILABİLİR FORM GÖVDESİ (Daha derli toplu ve bütüncül boşluklar)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        // Kitap Adı
                        Column {
                            OutlinedTextField(
                                value = name,
                                onValueChange = { name = it },
                                label = { Text("Kitap Adı * (Zorunlu)", fontWeight = FontWeight.SemiBold) },
                                placeholder = { Text("Örn: Küçük Prens, Momo, Nutuk", fontSize = 12.sp) },
                                leadingIcon = {
                                    Icon(Icons.Default.Book, contentDescription = null, tint = BirizTurquoise, modifier = Modifier.size(19.dp))
                                },
                                isError = isEditDuplicate,
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = BirizTurquoise,
                                    unfocusedBorderColor = if (isDarkTheme) Color(0xFF334155) else Color(0xFFCBD5E1),
                                    focusedLabelColor = BirizTurquoise
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("add_edit_book_name_input")
                            )

                            if (isEditDuplicate) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "⚠️ Bu isimde başka bir kitap kitaplığınızda zaten kayıtlı!",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BirizError,
                                    modifier = Modifier.padding(start = 6.dp)
                                )
                            }

                            if (matchedExistingBook != null) {
                                Spacer(modifier = Modifier.height(5.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isDarkTheme) Color(0x300D9488) else Color(0xFFF0FDFA),
                                    border = BorderStroke(1.dp, BirizTurquoise),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("existing_book_quick_assign_banner")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.BookmarkAdd,
                                            contentDescription = null,
                                            tint = if (isDarkTheme) BirizTurquoise else Color(0xFF0F766E),
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(modifier = Modifier.width(7.dp))
                                        Text(
                                            text = "Bu kitap kitaplığınızda zaten kayıtlı (#${matchedExistingBook.registrationNo}). Bilgileri otomatik getirildi; aşağıdan öğrenci seçerek hemen ödünç verebilirsiniz.",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isDarkTheme) Color(0xFF99F6E4) else Color(0xFF115E59),
                                            lineHeight = 14.5.sp
                                        )
                                    }
                                }
                            }

                            // Öneri çipleri (seçilince tüm kitap bilgileri dolar ve hemen öğrenci ataması açılır)
                            if (bookSuggestions.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    bookSuggestions.forEach { suggestedBook ->
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (isDarkTheme) Color(0x3038BDF8) else Color(0xFFE0F2FE),
                                            border = BorderStroke(1.dp, if (isDarkTheme) Color(0x4038BDF8) else Color(0xFFBAE6FD)),
                                            modifier = Modifier.clickable {
                                                name = suggestedBook.name
                                                author = suggestedBook.author
                                                pageCountStr = suggestedBook.pageCount.toString()
                                                if (students.isNotEmpty()) {
                                                    assignImmediately = true
                                                }
                                            }
                                        ) {
                                            Text(
                                                text = "💡 ${suggestedBook.name} • ${suggestedBook.pageCount} s.",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (isDarkTheme) Color(0xFF7DD3FC) else Color(0xFF0369A1),
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        val isExistingBookLocked = matchedExistingBook != null

                        // Yazar Adı
                        OutlinedTextField(
                            value = if (isExistingBookLocked) matchedExistingBook!!.author else author,
                            onValueChange = { if (!isExistingBookLocked) author = it },
                            readOnly = isExistingBookLocked,
                            label = {
                                Text(
                                    text = if (isExistingBookLocked) "Yazar Adı (Kitaplıktan Alındı)" else "Yazar Adı (İsteğe bağlı)",
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            placeholder = { Text("Örn: Antoine de Saint-Exupéry", fontSize = 12.sp) },
                            leadingIcon = {
                                Icon(Icons.Default.PersonOutline, contentDescription = null, tint = Color(0xFF94A3B8), modifier = Modifier.size(19.dp))
                            },
                            trailingIcon = if (isExistingBookLocked) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = "Kayıtlı kitap bilgisi",
                                        tint = BirizTurquoise,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = BirizTurquoise,
                                unfocusedBorderColor = if (isDarkTheme) Color(0xFF334155) else Color(0xFFCBD5E1),
                                focusedLabelColor = BirizTurquoise
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Sayfa Sayısı (ZORUNLU)
                        Column {
                            OutlinedTextField(
                                value = if (isExistingBookLocked) matchedExistingBook!!.pageCount.toString() else pageCountStr,
                                onValueChange = { if (!isExistingBookLocked) pageCountStr = it.filter { ch -> ch.isDigit() } },
                                readOnly = isExistingBookLocked,
                                label = {
                                    Text(
                                        text = if (isExistingBookLocked) "Sayfa Sayısı (Kitaplıktan Alındı)" else "Sayfa Sayısı * (Zorunlu)",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                },
                                placeholder = { Text("Örn: 41", fontSize = 12.sp) },
                                leadingIcon = {
                                    Icon(Icons.Default.AutoStories, contentDescription = null, tint = BirizAmber, modifier = Modifier.size(19.dp))
                                },
                                trailingIcon = if (isExistingBookLocked) {
                                    {
                                        Icon(
                                            imageVector = Icons.Default.Lock,
                                            contentDescription = "Kayıtlı kitap sayfa sayısı",
                                            tint = BirizTurquoise,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null,
                                isError = !isExistingBookLocked && pageCountStr.isNotBlank() && !isPageValid,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = BirizTurquoise,
                                    unfocusedBorderColor = if (isDarkTheme) Color(0xFF334155) else Color(0xFFCBD5E1),
                                    focusedLabelColor = BirizTurquoise
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(modifier = Modifier.height(3.dp))

                            if (isPageValid) {
                                val stars = LibraryPersistenceHelper.calculateReadingStars(effectivePageCount)
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isDarkTheme) Color(0x35F59E0B) else Color(0xFFFFFBEB),
                                    border = BorderStroke(1.dp, if (isDarkTheme) Color(0x60F59E0B) else Color(0xFFFDE68A)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("⭐", fontSize = 13.sp)
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = "$effectivePageCount sayfa için +$stars Kitap Kurdu yıldızı verilecektir.",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFB45309)
                                        )
                                    }
                                }
                            } else if (pageCountStr.isNotBlank()) {
                                Text(
                                    text = "⚠️ Sayfa sayısı 0'dan büyük bir tam sayı olmalıdır.",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BirizError,
                                    modifier = Modifier.padding(start = 6.dp)
                                )
                            } else {
                                Text(
                                    text = "Zorunlu alan • Her 10 sayfaya 1 yıldız yukarı yuvarlanarak hesaplanır.",
                                    fontSize = 10.5.sp,
                                    color = secondaryText,
                                    modifier = Modifier.padding(start = 6.dp)
                                )
                            }
                        }

                        // Kitap Ekleme Anında Öğrenciye Hemen Ver (Ödünç Başlat)
                        if (bookToEdit == null && students.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (assignImmediately) {
                                    if (isDarkTheme) Color(0x300D9488) else Color(0xFFF0FDFA)
                                } else {
                                    if (isDarkTheme) Color(0x18FFFFFF) else Color(0xFFF8FAFC)
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (assignImmediately) BirizTurquoise else (if (isDarkTheme) Color(0xFF334155) else Color(0xFFE2E8F0))
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(9.dp)) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { assignImmediately = !assignImmediately },
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = if (assignImmediately) BirizTurquoise else Color(0xFF94A3B8).copy(alpha = 0.2f),
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Default.BookmarkAdd,
                                                        contentDescription = null,
                                                        tint = if (assignImmediately) Color.White else Color.Gray,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                }
                                            }

                                            Spacer(modifier = Modifier.width(8.dp))

                                            Column {
                                                Text(
                                                    text = "Öğrenciye Hemen Ödünç Ver",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = primaryText
                                                )
                                                Text(
                                                    text = "Kitap eklenirken ilk teslim kaydını başlatın",
                                                    fontSize = 10.sp,
                                                    color = secondaryText
                                                )
                                            }
                                        }

                                        Switch(
                                            checked = assignImmediately,
                                            onCheckedChange = { assignImmediately = it },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = Color.White,
                                                checkedTrackColor = BirizTurquoise
                                            )
                                        )
                                    }

                                    if (assignImmediately) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        HorizontalDivider(
                                            color = if (isDarkTheme) Color(0x2564748B) else Color(0xFFE2E8F0),
                                            thickness = 0.8.dp
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))

                                        val selectedStudent = students.firstOrNull { it.id == selectedStudentId }

                                        if (selectedStudent != null) {
                                            // Seçilmiş Öğrenci Kartı (Kompakt ve şık görünüm)
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (isDarkTheme) Color(0x350D9488) else Color(0xFFCCFBF1),
                                                border = BorderStroke(1.dp, BirizTurquoise),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        val isGirl = selectedStudent.gender.equals("KIZ", ignoreCase = true)
                                                        Surface(
                                                            shape = CircleShape,
                                                            color = if (isGirl) Color(0xFFFCE7F3) else Color(0xFFE0F2FE),
                                                            modifier = Modifier.size(24.dp)
                                                        ) {
                                                            Box(contentAlignment = Alignment.Center) {
                                                                Text(
                                                                    text = selectedStudent.studentNumber,
                                                                    fontSize = 9.5.sp,
                                                                    fontWeight = FontWeight.Bold,
                                                                    color = if (isGirl) Color(0xFFDB2777) else Color(0xFF0284C7)
                                                                )
                                                            }
                                                        }
                                                        Spacer(modifier = Modifier.width(8.dp))
                                                        Column {
                                                            Text(
                                                                text = selectedStudent.fullName,
                                                                fontSize = 12.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = primaryText
                                                            )
                                                            Text(
                                                                text = "Ödünç verilecek öğrenci",
                                                                fontSize = 10.sp,
                                                                color = if (isDarkTheme) BirizTurquoise else Color(0xFF0F766E)
                                                            )
                                                        }
                                                    }

                                                    TextButton(
                                                        onClick = { selectedStudentId = null },
                                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                                    ) {
                                                        Text("Değiştir", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = BirizTurquoise)
                                                    }
                                                }
                                            }
                                        } else {
                                            // Öğrenci Arama ve Seçim Listesi
                                            var studentFilterText by remember { mutableStateOf("") }
                                            OutlinedTextField(
                                                value = studentFilterText,
                                                onValueChange = { studentFilterText = it },
                                                placeholder = { Text("Öğrenci adı veya no ara...", fontSize = 11.5.sp) },
                                                leadingIcon = {
                                                    Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp), tint = secondaryText)
                                                },
                                                singleLine = true,
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            )

                                            val filteredSt = students
                                                .filter {
                                                    studentFilterText.isBlank() ||
                                                            it.fullName.contains(studentFilterText, ignoreCase = true) ||
                                                            it.studentNumber.trim() == studentFilterText.trim()
                                                }
                                                .sortedWith(studentNumberComparator)

                                            Spacer(modifier = Modifier.height(4.dp))

                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (isDarkTheme) Color(0x20000000) else Color.White,
                                                border = BorderStroke(1.dp, if (isDarkTheme) Color(0xFF334155) else Color(0xFFE2E8F0)),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 50.dp, max = 120.dp)
                                            ) {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .verticalScroll(rememberScrollState())
                                                ) {
                                                    filteredSt.forEachIndexed { stIndex, st ->
                                                        val isSelected = selectedStudentId == st.id
                                                        val isAlreadyReadingThisBook = st.id in alreadyReadingStudentIds
                                                        val isGirl = st.gender.equals("KIZ", ignoreCase = true)

                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .background(
                                                                    when {
                                                                        isAlreadyReadingThisBook -> if (isDarkTheme) Color(0x2064748B) else Color(0xFFF8FAFC)
                                                                        isSelected -> BirizTurquoise.copy(alpha = 0.15f)
                                                                        else -> Color.Transparent
                                                                    }
                                                                )
                                                                .clickable(enabled = !isAlreadyReadingThisBook) {
                                                                    selectedStudentId = st.id
                                                                }
                                                                .padding(horizontal = 8.dp, vertical = 5.dp)
                                                        ) {
                                                            Row(
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                                modifier = Modifier.fillMaxWidth()
                                                            ) {
                                                                Row(
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    modifier = Modifier.weight(1f)
                                                                ) {
                                                                    Surface(
                                                                        shape = CircleShape,
                                                                        color = if (isGirl) Color(0xFFFCE7F3) else Color(0xFFE0F2FE),
                                                                        modifier = Modifier.size(22.dp)
                                                                    ) {
                                                                        Box(contentAlignment = Alignment.Center) {
                                                                            Text(
                                                                                text = st.studentNumber,
                                                                                fontSize = 9.sp,
                                                                                fontWeight = FontWeight.Bold,
                                                                                color = if (isGirl) Color(0xFFDB2777) else Color(0xFF0284C7)
                                                                            )
                                                                        }
                                                                    }
                                                                    Spacer(modifier = Modifier.width(7.dp))
                                                                    Text(
                                                                        text = st.fullName,
                                                                        fontSize = 11.5.sp,
                                                                        fontWeight = FontWeight.Medium,
                                                                        color = if (isAlreadyReadingThisBook) secondaryText else primaryText,
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis
                                                                    )
                                                                }

                                                                Text(
                                                                    text = if (isAlreadyReadingThisBook) "Zaten okuyor" else "Seç",
                                                                    fontSize = 10.5.sp,
                                                                    fontWeight = FontWeight.Bold,
                                                                    color = if (isAlreadyReadingThisBook) BirizAmber else BirizTurquoise
                                                                )
                                                            }
                                                        }

                                                        if (stIndex < filteredSt.size - 1) {
                                                            HorizontalDivider(
                                                                color = if (isDarkTheme) Color(0x15FFFFFF) else Color(0xFFF1F5F9),
                                                                thickness = 0.6.dp
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(3.dp))
                                            Text(
                                                text = "👆 Listeden kitabı teslim edeceğiniz öğrenciye dokunun.",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = BirizAmber,
                                                modifier = Modifier.padding(start = 4.dp)
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(6.dp))

                                        // Ödünç Veriliş Tarihi Seçici
                                        BirizDatePickerField(
                                            label = "Ödünç Veriliş Tarihi",
                                            dateStr = assignmentDateStr,
                                            onDateChange = { assignmentDateStr = it },
                                            isDarkTheme = isDarkTheme
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 3. HER ZAMAN GÖRÜNÜR SABİT ALT BUTON ŞERİDİ (Pinned Bottom Actions)
                    HorizontalDivider(
                        color = if (isDarkTheme) Color(0x3064748B) else Color(0xFFF1F5F9),
                        thickness = 1.dp,
                        modifier = Modifier.padding(top = 8.dp, bottom = 8.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                        ) {
                            Text(
                                text = "Vazgeç",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = secondaryText
                            )
                        }

                        val canSave = if (matchedExistingBook != null) {
                            selectedStudentId != null && selectedStudentId !in alreadyReadingStudentIds
                        } else {
                            name.isNotBlank() && !isEditDuplicate && isPageValid && (!assignImmediately || selectedStudentId != null)
                        }

                        Button(
                            onClick = {
                                if (matchedExistingBook != null && selectedStudentId != null) {
                                    onAssignExistingBook(matchedExistingBook, selectedStudentId!!, assignmentDateStr)
                                } else {
                                    val assignId = if (assignImmediately) selectedStudentId else null
                                    val assignDate = if (assignImmediately && assignId != null) assignmentDateStr else null
                                    onSave(name.trim(), author.trim(), effectivePageCount, autoRegNo, assignId, assignDate)
                                }
                            },
                            enabled = canSave,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (matchedExistingBook != null) BirizSuccess else if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                                disabledContainerColor = if (isDarkTheme) Color(0xFF334155) else Color(0xFFCBD5E1)
                            ),
                            modifier = Modifier
                                .weight(1.55f)
                                .heightIn(min = 48.dp)
                                .testTag("add_edit_book_confirm_button")
                        ) {
                            Icon(
                                imageVector = if (matchedExistingBook != null) Icons.Default.BookmarkAdd else Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = when {
                                    bookToEdit != null -> "Güncelle"
                                    matchedExistingBook != null -> "Seçili Öğrenciye Ödünç Ver"
                                    else -> "Kitabı Kaydet"
                                },
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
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

// -------------------------------------------------------------
// DİYALOG: KİTAP ÖDÜNÇ VER
// -------------------------------------------------------------
@Composable
private fun BorrowBookDialog(
    book: Book,
    students: List<Student>,
    records: List<ReadingRecord> = emptyList(),
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (selectedStudents: List<Student>, date: String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val selectedStudents = remember { mutableStateOf<Set<String>>(emptySet()) }
    val todayDateStr = remember { SimpleDateFormat("dd.MM.yyyy", Locale("tr")).format(Date()) }
    var assignmentDate by remember { mutableStateOf(todayDateStr) }

    val earnedStars = LibraryPersistenceHelper.calculateReadingStars(book.pageCount)
    val previousReadsByStudent = remember(records, book.id, book.name, students) {
        students.associate { st ->
            st.id to LibraryPersistenceHelper.countPreviousReadsForBook(
                records = records,
                studentId = st.id,
                bookId = book.id,
                bookName = book.name
            )
        }
    }
    val selectedRepeatCount = remember(selectedStudents.value, previousReadsByStudent) {
        selectedStudents.value.count { (previousReadsByStudent[it] ?: 0) > 0 }
    }

    val filteredStudents = remember(students, searchQuery) {
        val base = if (searchQuery.isBlank()) students else {
            students.filter {
                it.fullName.contains(searchQuery, ignoreCase = true) ||
                        it.studentNumber.trim() == searchQuery.trim()
            }
        }
        base.sortedWith(studentNumberComparator)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "📤 Kitap Ödünç Ver", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(
                        text = "${TurkishTextHelper.toTurkishTitleCase(book.name)} (${book.pageCount} Sayfa)",
                        fontSize = 12.sp,
                        color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isDarkTheme) Color(0x40334E68) else Color(0xFFE2E8F0)
                ) {
                    Text(
                        text = "#${book.registrationNo}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Ödünç Veriliş Tarihi Seçici Bileşeni
                BirizDatePickerField(
                    label = "Ödünç Veriliş Tarihi",
                    dateStr = assignmentDate,
                    onDateChange = { assignmentDate = it },
                    isDarkTheme = isDarkTheme
                )

                // Canlı Motivasyon & İlk Okuma Yıldız Kuralı Kartı
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = BirizGold.copy(alpha = if (isDarkTheme) 0.16f else 0.12f),
                    border = BorderStroke(1.dp, BirizGold)
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("⭐", fontSize = 24.sp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Kitap Kurdu Yıldız Kuralı",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                                color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFB45309)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "İlk kez okuyan öğrenci iadede +$earnedStars ⭐ kazanır. Sevdiği kitabı tekrar okuyabilir; ancak 2. ve sonraki okumalarda yıldız verilmez (0 ⭐).",
                                fontSize = 11.sp,
                                lineHeight = 14.5.sp,
                                color = if (isDarkTheme) Color(0xFFFEF3C7) else Color(0xFF92400E)
                            )
                        }
                    }
                }

                // Seçili öğrenciler arasında kitabı daha önce okumuş olan varsa belirgin bilgilendirme bandı
                if (selectedRepeatCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isDarkTheme) Color(0x30D97706) else Color(0xFFFFF7ED),
                        border = BorderStroke(1.dp, if (isDarkTheme) Color(0xFFF59E0B) else Color(0xFFFDBA74)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("borrow_repeat_read_notice")
                    ) {
                        Text(
                            text = if (selectedRepeatCount == 1 && selectedStudents.value.size == 1) {
                                "ℹ️ Seçilen öğrenci bu kitabı daha önce okudu. Tekrar ödünç verebilirsiniz; ancak yıldız yalnızca ilk okumada verilir (0 ⭐)."
                            } else {
                                "ℹ️ Seçili $selectedRepeatCount öğrenci bu kitabı daha önce okudu. Tekrar ödünç verebilirsiniz; ancak bu öğrencilere iadede yıldız eklenmez (0 ⭐)."
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 15.sp,
                            color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF9A3412),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }

                val borrowSelectableIds = remember(filteredStudents, book.activeAssignments) {
                    val notReadingIds = filteredStudents
                        .filter { st -> book.activeAssignments.none { it.studentId == st.id } }
                        .map { it.id }
                        .toSet()
                    if (notReadingIds.isNotEmpty()) notReadingIds else filteredStudents.map { it.id }.toSet()
                }
                val allBorrowTargetSelected = borrowSelectableIds.isNotEmpty() &&
                    borrowSelectableIds.all { it in selectedStudents.value }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Öğrenci seçin (${selectedStudents.value.size}/${students.size}):",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    if (borrowSelectableIds.isNotEmpty()) {
                        Surface(
                            onClick = {
                                selectedStudents.value = if (allBorrowTargetSelected) {
                                    selectedStudents.value - borrowSelectableIds
                                } else {
                                    selectedStudents.value + borrowSelectableIds
                                }
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = if (allBorrowTargetSelected) {
                                if (isDarkTheme) Color(0x35EF4444) else Color(0xFFFEE2E2)
                            } else {
                                if (isDarkTheme) Color(0x35007A78) else Color(0xFFE0F2FE)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (allBorrowTargetSelected) {
                                    BirizError.copy(alpha = 0.7f)
                                } else {
                                    if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                                }
                            ),
                            modifier = Modifier.testTag("btn_borrow_select_all_class")
                        ) {
                            Text(
                                text = if (allBorrowTargetSelected) {
                                    "Seçimi Temizle"
                                } else if (searchQuery.isBlank()) {
                                    "👥 Tüm Sınıf (${borrowSelectableIds.size})"
                                } else {
                                    "Tümünü Seç (${borrowSelectableIds.size})"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (allBorrowTargetSelected) {
                                    if (isDarkTheme) Color(0xFFFCA5A5) else BirizError
                                } else {
                                    if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                                },
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Öğrenci adı veya numarası ile ara...", fontSize = 12.sp) },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color.Gray)
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(20.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Temizle", modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // Bütüncül ve Aralıksız Öğrenci Listesi (Kompakt Tablo Görünümü)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 200.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (isDarkTheme) Color(0x5064748B) else Color(0xFFCBD5E1)),
                    color = if (isDarkTheme) Color(0x18334E68) else Color(0xFFF8FAFC)
                ) {
                    if (filteredStudents.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Arama kriterine uygun öğrenci bulunamadı",
                                fontSize = 12.sp,
                                color = Color.Gray
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(filteredStudents, key = { it.id }) { st ->
                                val isChecked = selectedStudents.value.contains(st.id)
                                val isAlreadyReading = book.activeAssignments.any { it.studentId == st.id }
                                val previousReadCount = previousReadsByStudent[st.id] ?: 0

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            if (isChecked) {
                                                if (isDarkTheme) BirizTurquoise.copy(alpha = 0.22f) else Color(0xFFE0F2FE)
                                            } else Color.Transparent
                                        )
                                        .clickable {
                                            val current = selectedStudents.value.toMutableSet()
                                            if (isChecked) current.remove(st.id) else current.add(st.id)
                                            selectedStudents.value = current
                                        }
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Özel Kompakt Checkbox
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .background(
                                                color = if (isChecked) (if (isDarkTheme) BirizTurquoise else BirizNavyPrimary) else Color.Transparent,
                                                shape = RoundedCornerShape(4.dp)
                                            )
                                            .border(
                                                width = 1.5.dp,
                                                color = if (isChecked) (if (isDarkTheme) BirizTurquoise else BirizNavyPrimary) else (if (isDarkTheme) Color(0xFF64748B) else Color(0xFF94A3B8)),
                                                shape = RoundedCornerShape(4.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isChecked) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(9.dp))

                                    // Numara Rozeti
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = if (isDarkTheme) Color(0x3564748B) else Color(0xFFE2E8F0),
                                        modifier = Modifier.widthIn(min = 34.dp)
                                    ) {
                                        Text(
                                            text = st.studentNumber,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isChecked) (if (isDarkTheme) BirizTurquoise else BirizNavyPrimary) else Color.Gray,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    // Öğrenci Adı ve Daha Önce Okudu Bilgisi
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = st.fullName,
                                            fontSize = 12.5.sp,
                                            fontWeight = if (isChecked) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isDarkTheme) {
                                                if (isChecked) Color.White else BirizDarkTextPrimary
                                            } else {
                                                if (isChecked) BirizNavyPrimary else BirizTextPrimary
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (previousReadCount > 0) {
                                            Text(
                                                text = "Daha önce ${previousReadCount}x okudu • 0 ⭐",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (isDarkTheme) Color(0xFFFBBF24) else Color(0xFFB45309),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    if (isAlreadyReading) {
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = Color(0xFFFEF3C7)
                                        ) {
                                            Text(
                                                text = "Şu an okuyor",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color(0xFFB45309),
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        }
                                    } else if (previousReadCount > 0) {
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = if (isDarkTheme) Color(0x35F59E0B) else Color(0xFFFFF7ED),
                                            border = BorderStroke(0.6.dp, if (isDarkTheme) Color(0x80F59E0B) else Color(0xFFFDBA74))
                                        ) {
                                            Text(
                                                text = "Okudu",
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFC2410C),
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    } else if (isChecked) {
                                        Text("✓", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary)
                                    }
                                }

                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = if (isDarkTheme) Color(0x2064748B) else Color(0xFFE2E8F0)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val chosen = students.filter { selectedStudents.value.contains(it.id) }
                    onConfirm(chosen, assignmentDate)
                },
                enabled = selectedStudents.value.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                    disabledContainerColor = if (isDarkTheme) Color(0x3064748B) else Color(0xFFCBD5E1)
                ),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = if (selectedStudents.value.isEmpty()) "Ödünç Ver (0)" else "Ödünç Ver (${selectedStudents.value.size})",
                    fontWeight = FontWeight.Bold,
                    color = if (selectedStudents.value.isEmpty()) Color.Gray else Color.White
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Vazgeç")
            }
        }
    )
}

// -------------------------------------------------------------
// DİYALOG: KİTAP İADE ALMA (TEKLİ & TOPLU ÇOKLU SEÇİM) VE YILDIZ KAZANDIRMA
// -------------------------------------------------------------
@Composable
private fun ReturnBookDialog(
    book: Book,
    students: List<Student>,
    records: List<ReadingRecord> = emptyList(),
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (selectedStudentIds: Set<String>, returnDate: String) -> Unit
) {
    val studentsById = remember(students) { students.associateBy { it.id } }
    val activeList = remember(book, studentsById) {
        val raw = when {
            book.activeAssignments.isNotEmpty() -> book.activeAssignments
            !book.currentStudentId.isNullOrBlank() -> listOf(
                ActiveAssignment(
                    studentId = book.currentStudentId,
                    studentName = book.currentStudentName ?: studentsById[book.currentStudentId]?.fullName ?: "Öğrenci",
                    assignmentDate = book.assignmentDate ?: System.currentTimeMillis()
                )
            )
            else -> emptyList()
        }
        raw.distinctBy { it.studentId }.sortedWith(
            compareBy<ActiveAssignment>(
                { studentsById[it.studentId]?.studentNumber?.trim()?.toIntOrNull() ?: Int.MAX_VALUE },
                { it.studentName.lowercase(Locale("tr")) }
            )
        )
    }

    val isMultiReader = activeList.size > 1
    var searchQuery by remember { mutableStateOf("") }
    var selectedStudentIds by remember(book.id, activeList) {
        mutableStateOf(
            if (activeList.size == 1) setOf(activeList.first().studentId) else emptySet()
        )
    }

    val todayDateStr = remember { SimpleDateFormat("dd.MM.yyyy", Locale("tr")).format(Date()) }
    var returnDateStr by remember { mutableStateOf(todayDateStr) }

    val pageCount = book.pageCount
    val earnedStars = LibraryPersistenceHelper.calculateReadingStars(pageCount)

    val previousReadsByStudent = remember(records, book.id, book.name, activeList) {
        activeList.associate { item ->
            item.studentId to LibraryPersistenceHelper.countPreviousReadsForBook(
                records = records,
                studentId = item.studentId,
                bookId = book.id,
                bookName = book.name
            )
        }
    }

    val returnDateMs = remember(returnDateStr) {
        try {
            SimpleDateFormat("dd.MM.yyyy", Locale("tr")).parse(returnDateStr)?.time ?: System.currentTimeMillis()
        } catch (_: Exception) { System.currentTimeMillis() }
    }

    val filteredAssignments = remember(activeList, searchQuery, studentsById) {
        if (searchQuery.isBlank()) {
            activeList
        } else {
            val q = searchQuery.trim()
            activeList.filter { item ->
                val studentNo = studentsById[item.studentId]?.studentNumber.orEmpty()
                item.studentName.contains(q, ignoreCase = true) ||
                    studentNo.contains(q, ignoreCase = true)
            }
        }
    }

    val selectedCount = selectedStudentIds.size
    val selectedRepeatCount = remember(selectedStudentIds, previousReadsByStudent) {
        selectedStudentIds.count { (previousReadsByStudent[it] ?: 0) > 0 }
    }
    val selectedFirstTimeCount = (selectedCount - selectedRepeatCount).coerceAtLeast(0)
    val totalStarsToAward = selectedFirstTimeCount * earnedStars
    val filteredIds = remember(filteredAssignments) { filteredAssignments.map { it.studentId }.toSet() }
    val allFilteredSelected = filteredIds.isNotEmpty() && filteredIds.all { it in selectedStudentIds }

    val singleSelectedItem = remember(activeList, selectedStudentIds) {
        if (selectedStudentIds.size == 1) {
            val targetId = selectedStudentIds.first()
            activeList.firstOrNull { it.studentId == targetId }
        } else null
    }
    val singleSelectedPrevReads = singleSelectedItem?.let { previousReadsByStudent[it.studentId] ?: 0 } ?: 0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "📥 Kitap İade Al", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(
                        text = "${TurkishTextHelper.toTurkishTitleCase(book.name)} (${book.pageCount} Sayfa)",
                        fontSize = 12.sp,
                        color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (isMultiReader) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isDarkTheme) Color(0x35F59E0B) else Color(0xFFFEF3C7)
                        ) {
                            Text(
                                text = "${activeList.size} Okuyan",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFB45309),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (isDarkTheme) Color(0x40334E68) else Color(0xFFE2E8F0)
                    ) {
                        Text(
                            text = "#${book.registrationNo}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1. Ortak İade Alınış Tarihi Seçici
                BirizDatePickerField(
                    label = "İade Alınış Tarihi",
                    dateStr = returnDateStr,
                    onDateChange = { returnDateStr = it },
                    isDarkTheme = isDarkTheme
                )

                // 2. Canlı Süreç ve Motivasyon Yıldızı Özet Kutusu
                val isAllSelectedRepeat = selectedCount > 0 && selectedFirstTimeCount == 0
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isAllSelectedRepeat) {
                        if (isDarkTheme) Color(0x2864748B) else Color(0xFFF1F5F9)
                    } else {
                        BirizGold.copy(alpha = if (isDarkTheme) 0.16f else 0.12f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isAllSelectedRepeat) {
                            if (isDarkTheme) Color(0xFF64748B) else Color(0xFFCBD5E1)
                        } else BirizGold
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (isAllSelectedRepeat) "🔁" else "⭐", fontSize = 24.sp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = when {
                                    isAllSelectedRepeat -> "Tekrar Okuma İadesi • 0 ⭐"
                                    selectedCount > 1 -> "Toplu İade • $selectedCount Öğrenci Seçildi"
                                    else -> "Kitap Kurdu Motivasyon Yıldızı"
                                },
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                                color = if (isAllSelectedRepeat) {
                                    if (isDarkTheme) BirizDarkTextPrimary else Color(0xFF334155)
                                } else {
                                    if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFB45309)
                                }
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            when {
                                singleSelectedItem != null -> {
                                    val days = calculateDateDiffDays(singleSelectedItem.assignmentDate, returnDateMs).coerceAtLeast(1)
                                    Text(
                                        text = "Süreç: ${formatTimestamp(singleSelectedItem.assignmentDate)} ➔ $returnDateStr ($days gün)",
                                        fontSize = 11.sp,
                                        color = if (isAllSelectedRepeat) {
                                            if (isDarkTheme) BirizDarkTextSecondary else Color(0xFF475569)
                                        } else {
                                            if (isDarkTheme) Color(0xFFFEF3C7) else Color(0xFF92400E)
                                        }
                                    )
                                    Text(
                                        text = if (singleSelectedPrevReads > 0) {
                                            "${singleSelectedItem.studentName} bu kitabı daha önce ${singleSelectedPrevReads}x okudu. Okuma geçmişine eklenir; yıldız yalnızca ilk okumada verilir (0 ⭐)."
                                        } else {
                                            "${singleSelectedItem.studentName} hanesine +$earnedStars ⭐ eklenecektir."
                                        },
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        lineHeight = 14.5.sp,
                                        color = if (singleSelectedPrevReads > 0) {
                                            if (isDarkTheme) Color(0xFFFBBF24) else Color(0xFF9A3412)
                                        } else {
                                            if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFB45309)
                                        }
                                    )
                                }
                                selectedCount > 1 -> {
                                    Text(
                                        text = "Her öğrencinin kendi başlangıç tarihi korunur, iade tarihi $returnDateStr işlenir.",
                                        fontSize = 11.sp,
                                        color = if (isAllSelectedRepeat) {
                                            if (isDarkTheme) BirizDarkTextSecondary else Color(0xFF475569)
                                        } else {
                                            if (isDarkTheme) Color(0xFFFEF3C7) else Color(0xFF92400E)
                                        }
                                    )
                                    Text(
                                        text = when {
                                            selectedRepeatCount == 0 ->
                                                "Her öğrenci +$earnedStars ⭐ kazanır (Toplam +$totalStarsToAward ⭐)."
                                            selectedFirstTimeCount == 0 ->
                                                "Seçili $selectedRepeatCount öğrenci de bu kitabı daha önce okudu; tekrar okumalarda yıldız eklenmez (0 ⭐)."
                                            else ->
                                                "$selectedFirstTimeCount ilk okuma (+$totalStarsToAward ⭐) • $selectedRepeatCount tekrar okuma (0 ⭐)."
                                        },
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        lineHeight = 14.5.sp,
                                        color = if (isAllSelectedRepeat) {
                                            if (isDarkTheme) Color(0xFFFBBF24) else Color(0xFF9A3412)
                                        } else {
                                            if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFB45309)
                                        }
                                    )
                                }
                                else -> {
                                    Text(
                                        text = "Aşağıdan iade eden öğrencileri seçin. İlk okumada +$earnedStars ⭐ verilir; daha önce okuyanlara 0 ⭐ işlenir.",
                                        fontSize = 11.sp,
                                        lineHeight = 14.5.sp,
                                        color = if (isDarkTheme) Color(0xFFFEF3C7) else Color(0xFF92400E)
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Öğrenci Seçim Alanı (Tekli veya Çoklu Toplu Seçim)
                if (isMultiReader) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "İade eden öğrenciler ($selectedCount/${activeList.size}):",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            onClick = {
                                selectedStudentIds = if (allFilteredSelected) {
                                    selectedStudentIds - filteredIds
                                } else {
                                    selectedStudentIds + filteredIds
                                }
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = if (allFilteredSelected) {
                                if (isDarkTheme) Color(0x35EF4444) else Color(0xFFFEE2E2)
                            } else {
                                if (isDarkTheme) Color(0x35F59E0B) else Color(0xFFFEF3C7)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (allFilteredSelected) BirizError.copy(alpha = 0.65f) else Color(0xFFD97706).copy(alpha = 0.65f)
                            ),
                            modifier = Modifier.testTag(
                                if (allFilteredSelected) "btn_return_clear_all" else "btn_return_select_all"
                            )
                        ) {
                            Text(
                                text = if (allFilteredSelected) {
                                    "Seçimi Temizle"
                                } else if (searchQuery.isBlank()) {
                                    "👥 Tüm Sınıf (${filteredAssignments.size})"
                                } else {
                                    "Tümünü Seç (${filteredAssignments.size})"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (allFilteredSelected) {
                                    if (isDarkTheme) Color(0xFFFCA5A5) else BirizError
                                } else {
                                    if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFB45309)
                                },
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }

                    // 5 ve üzeri okuyan varsa anlık arama kutusu göster
                    if (activeList.size >= 5) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Öğrenci adı veya numarası ile ara...", fontSize = 12.sp) },
                            leadingIcon = {
                                Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color.Gray)
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(24.dp)) {
                                        Icon(Icons.Default.Close, contentDescription = "Temizle", modifier = Modifier.size(16.dp))
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_return_search_students")
                        )
                    }

                    // Kaydırılabilir Kompakt Çoklu Öğrenci Listesi (Ödünç Ver ile aynı ergonomi)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 210.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (isDarkTheme) Color(0x5064748B) else Color(0xFFCBD5E1)),
                        color = if (isDarkTheme) Color(0x18334E68) else Color(0xFFF8FAFC)
                    ) {
                        if (filteredAssignments.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Aramaya uygun okuyan öğrenci bulunamadı",
                                    fontSize = 12.sp,
                                    color = Color.Gray
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("list_return_book_students")
                            ) {
                                items(filteredAssignments, key = { it.studentId }) { item ->
                                    val isChecked = item.studentId in selectedStudentIds
                                    val studentNo = studentsById[item.studentId]?.studentNumber.orEmpty()
                                    val daysRead = calculateDateDiffDays(item.assignmentDate, returnDateMs).coerceAtLeast(1)
                                    val prevReads = previousReadsByStudent[item.studentId] ?: 0

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(
                                                if (isChecked) {
                                                    if (isDarkTheme) Color(0x38D97706) else Color(0xFFFEF3C7)
                                                } else Color.Transparent
                                            )
                                            .clickable {
                                                selectedStudentIds = if (isChecked) {
                                                    selectedStudentIds - item.studentId
                                                } else {
                                                    selectedStudentIds + item.studentId
                                                }
                                            }
                                            .padding(horizontal = 10.dp, vertical = 8.dp)
                                            .testTag("return_student_row_${item.studentId}"),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Özel Kompakt Onay Kutusu
                                        Box(
                                            modifier = Modifier
                                                .size(18.dp)
                                                .background(
                                                    color = if (isChecked) Color(0xFFD97706) else Color.Transparent,
                                                    shape = RoundedCornerShape(4.dp)
                                                )
                                                .border(
                                                    width = 1.5.dp,
                                                    color = if (isChecked) Color(0xFFD97706) else (if (isDarkTheme) Color(0xFF64748B) else Color(0xFF94A3B8)),
                                                    shape = RoundedCornerShape(4.dp)
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isChecked) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(8.dp))

                                        if (studentNo.isNotBlank()) {
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = if (isDarkTheme) Color(0x3564748B) else Color(0xFFE2E8F0),
                                                modifier = Modifier.widthIn(min = 32.dp)
                                            ) {
                                                Text(
                                                    text = studentNo,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isChecked) {
                                                        if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFB45309)
                                                    } else Color.Gray,
                                                    textAlign = TextAlign.Center,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(7.dp))
                                        }

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.studentName,
                                                fontSize = 12.sp,
                                                fontWeight = if (isChecked) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isDarkTheme) {
                                                    if (isChecked) Color.White else BirizDarkTextPrimary
                                                } else {
                                                    if (isChecked) Color(0xFF78350F) else BirizTextPrimary
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (prevReads > 0) {
                                                Text(
                                                    text = "Daha önce ${prevReads}x okudu • 0 ⭐",
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (isDarkTheme) Color(0xFFFBBF24) else Color(0xFFB45309),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(6.dp))

                                        Surface(
                                            shape = RoundedCornerShape(5.dp),
                                            color = if (prevReads > 0) {
                                                if (isDarkTheme) Color(0x3064748B) else Color(0xFFE2E8F0)
                                            } else {
                                                if (isDarkTheme) Color(0x301E293B) else Color(0xFFE2E8F0)
                                            }
                                        ) {
                                            Text(
                                                text = if (prevReads > 0) "0 ⭐ • $daysRead g" else "+$earnedStars ⭐ • $daysRead g",
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (prevReads > 0) {
                                                    if (isDarkTheme) BirizDarkTextSecondary else Color(0xFF475569)
                                                } else {
                                                    if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFB45309)
                                                },
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    HorizontalDivider(
                                        thickness = 0.5.dp,
                                        color = if (isDarkTheme) Color(0x2064748B) else Color(0xFFE2E8F0)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    val onlyReader = activeList.firstOrNull()
                    val onlyNo = onlyReader?.let { studentsById[it.studentId]?.studentNumber }.orEmpty()
                    val onlyPrevReads = onlyReader?.let { previousReadsByStudent[it.studentId] ?: 0 } ?: 0
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isDarkTheme) Color(0x30334E68) else Color(0xFFF1F5F9),
                        border = BorderStroke(1.dp, if (isDarkTheme) Color(0x4564748B) else Color(0xFFE2E8F0)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("👤", fontSize = 15.sp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = onlyReader?.studentName ?: book.currentStudentName ?: "Öğrenci",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                                )
                                if (onlyNo.isNotBlank()) {
                                    Text(
                                        text = "Öğrenci No: $onlyNo",
                                        fontSize = 11.sp,
                                        color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
                                    )
                                }
                            }
                            if (onlyPrevReads > 0) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (isDarkTheme) Color(0x35F59E0B) else Color(0xFFFFF7ED),
                                    border = BorderStroke(0.8.dp, if (isDarkTheme) Color(0xFFF59E0B) else Color(0xFFFDBA74))
                                ) {
                                    Text(
                                        text = "Tekrar (${onlyPrevReads}x) • 0 ⭐",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF9A3412),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (selectedStudentIds.isNotEmpty()) {
                        onConfirm(selectedStudentIds, returnDateStr)
                    }
                },
                enabled = selectedStudentIds.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFD97706),
                    disabledContainerColor = if (isDarkTheme) Color(0x3064748B) else Color(0xFFCBD5E1)
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.testTag("btn_confirm_return_book")
            ) {
                Text(
                    text = when {
                        selectedCount == 0 -> "Öğrenci Seçin (0)"
                        selectedCount == 1 && totalStarsToAward == 0 -> "İade Al (Tekrar • 0 ⭐)"
                        selectedCount == 1 -> "İade Al (+$totalStarsToAward ⭐)"
                        totalStarsToAward == 0 -> "$selectedCount İade Al (0 ⭐)"
                        else -> "$selectedCount İade Al (+$totalStarsToAward ⭐)"
                    },
                    fontWeight = FontWeight.Bold,
                    color = if (selectedCount == 0) Color.Gray else Color.White
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Vazgeç")
            }
        }
    )
}

// -------------------------------------------------------------
// DİYALOG: TÜM SINIF OKUDU TOPLU OKUMA İŞLEMİ
// -------------------------------------------------------------
@Composable
private fun BatchClassReadDialog(
    books: List<Book>,
    students: List<Student>,
    records: List<ReadingRecord> = emptyList(),
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Book, String) -> Unit
) {
    var selectedBookId by remember { mutableStateOf(books.firstOrNull()?.id.orEmpty()) }
    val todayDateStr = remember { SimpleDateFormat("dd.MM.yyyy", Locale("tr")).format(Date()) }
    var readingDate by remember { mutableStateOf(todayDateStr) }

    val selectedBook = books.firstOrNull { it.id == selectedBookId }
    val earnedStars = LibraryPersistenceHelper.calculateReadingStars(selectedBook?.pageCount ?: 0)
    val alreadyReadCount = remember(selectedBook?.id, selectedBook?.name, students, records) {
        if (selectedBook == null) 0 else students.count { st ->
            LibraryPersistenceHelper.hasStudentPreviouslyReadBook(
                records = records,
                studentId = st.id,
                bookId = selectedBook.id,
                bookName = selectedBook.name
            )
        }
    }
    val firstTimeReadersCount = (students.size - alreadyReadCount).coerceAtLeast(0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = "👥 Sınıfça Okuma Kaydı", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Bütün sınıfın birlikte okuduğu bir eseri tek tıkla tüm öğrencilerin (${students.size} öğrenci) karnesine işleyebilirsiniz.",
                    fontSize = 12.sp
                )

                Text(text = "Okunan Kitap:", fontSize = 12.sp, fontWeight = FontWeight.Bold)

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(books) { book ->
                        val isSelected = selectedBookId == book.id
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { selectedBookId = book.id },
                            color = if (isSelected) BirizTurquoise.copy(alpha = 0.2f) else Color.Transparent,
                            border = BorderStroke(1.dp, if (isSelected) BirizTurquoise else Color(0x3064748B))
                        ) {
                            Text(
                                text = "#${book.registrationNo} - ${book.name} (${book.pageCount} Sayfa)",
                                fontSize = 12.sp,
                                modifier = Modifier.padding(8.dp),
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }

                // Tarih Seçici Bileşeni
                BirizDatePickerField(
                    label = "Okunma Tarihi",
                    dateStr = readingDate,
                    onDateChange = { readingDate = it },
                    isDarkTheme = isDarkTheme
                )

                if (selectedBook != null) {
                    Text(
                        text = if (alreadyReadCount > 0) {
                            "💡 İlk kez okuyan $firstTimeReadersCount öğrenci +$earnedStars ⭐ kazanır. Daha önce okuyan $alreadyReadCount öğrenciye tekrar yıldız eklenmez (0 ⭐)."
                        } else {
                            "💡 Her öğrenci +$earnedStars ⭐ kazanacaktır (yıldız yalnızca ilk okumada verilir)."
                        },
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = BirizGold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (selectedBook != null) {
                        onConfirm(selectedBook, readingDate)
                    }
                },
                enabled = selectedBook != null,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                )
            ) {
                Text("Tüm Sınıfa Dağıt")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("İptal")
            }
        }
    )
}

// -------------------------------------------------------------
// DİYALOG: RAPORLAMA VE DIŞA AKTARMA (EXCEL / PDF)
// -------------------------------------------------------------
@Composable
private fun ExportLibraryDialog(
    classRoom: ClassRoom,
    books: List<Book>,
    records: List<ReadingRecord>,
    students: List<Student>,
    isDarkTheme: Boolean,
    onOpenReadingPaceReport: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = "📑 Kitaplık ve Okuma Raporları", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = "Aşağıdaki resmi ve analiz raporlarını doğrudan A4 PDF belgesi olarak oluşturup görüntüleyebilir veya paylaşabilirsiniz:",
                    fontSize = 12.sp,
                    color = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF475569)
                )

                // Kategori: Takip Defterleri (A4 Şablon)
                Text(
                    text = "📋 Okuma Takip Defterleri (A4 Şablon)",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                    modifier = Modifier.padding(top = 2.dp, bottom = 1.dp)
                )

                // 1. Sınıf Kitap Okuma Takip Defteri (PDF)
                ReportOptionCard(
                    icon = "📖",
                    title = "Sınıf Kitap Okuma Takip Defteri (PDF)",
                    subtitle = "İsimsiz 20 satırlı boş sınıf defteri şablonu",
                    themeColor = Color(0xFF0D9488), // Teal
                    isDarkTheme = isDarkTheme,
                    onClick = {
                        val uri = LibraryPdfReportsHelper.exportClassroomReadingTrackerSheetPdf(context, classRoom)
                        ExcelPdfHelper.shareFile(context, uri, "application/pdf", "Sınıf Kitap Okuma Takip Defteri")
                        onDismiss()
                    }
                )

                // 2. Bireysel Kitap Okuma Takip Defteri (PDF)
                ReportOptionCard(
                    icon = "👤",
                    title = "Bireysel Kitap Okuma Takip Defteri (PDF)",
                    subtitle = "Sınıftaki tüm öğrencilerin adına özel A4 sayfaları",
                    themeColor = Color(0xFF0284C7), // Sky Blue
                    isDarkTheme = isDarkTheme,
                    onClick = {
                        val uri = LibraryPdfReportsHelper.exportIndividualReadingTrackerDefterPdf(context, classRoom, students)
                        ExcelPdfHelper.shareFile(context, uri, "application/pdf", "Bireysel Kitap Okuma Takip Defteri")
                        onDismiss()
                    }
                )

                // Kategori: Envanter & Hareket Listeleri
                Text(
                    text = "📚 Envanter ve Okuma Hareketleri",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                    modifier = Modifier.padding(top = 4.dp, bottom = 1.dp)
                )

                // 3. Kitaplık Listesi (PDF ve Kitap No Sıralı)
                ReportOptionCard(
                    icon = "📚",
                    title = "Kitaplık Listesi (PDF)",
                    subtitle = "Demirbaş sıra no sıralı tam sınıf envanteri",
                    themeColor = Color(0xFF6366F1), // Indigo
                    isDarkTheme = isDarkTheme,
                    onClick = {
                        val uri = LibraryPdfReportsHelper.exportBooksListPdf(context, classRoom, books)
                        ExcelPdfHelper.shareFile(context, uri, "application/pdf", "Kitaplık Listesi")
                        onDismiss()
                    }
                )

                // 4. Okuma & İade Listesi (PDF ve Tarihsel Sıralı)
                ReportOptionCard(
                    icon = "⏳",
                    title = "Okuma & İade Listesi (PDF)",
                    subtitle = "Tüm ödünç ve iade hareketlerinin kronolojik dökümü",
                    themeColor = Color(0xFFD97706), // Amber
                    isDarkTheme = isDarkTheme,
                    onClick = {
                        val uri = LibraryPdfReportsHelper.exportReadAndReturnHistoryPdf(context, classRoom, records)
                        ExcelPdfHelper.shareFile(context, uri, "application/pdf", "Okuma ve İade Listesi")
                        onDismiss()
                    }
                )

                // 5. Öğrencinin Okuduğu Kitaplar Listesi (PDF)
                ReportOptionCard(
                    icon = "🧒",
                    title = "Öğrencinin Okuduğu Kitaplar Listesi (PDF)",
                    subtitle = "Öğrenci bazında okumakta olduğu ve tamamladığı kitapların arşivi",
                    themeColor = Color(0xFF8B5CF6), // Purple
                    isDarkTheme = isDarkTheme,
                    onClick = {
                        val uri = LibraryPdfReportsHelper.exportStudentReadingLogsPdf(context, classRoom, records, students, books)
                        ExcelPdfHelper.shareFile(context, uri, "application/pdf", "Öğrencinin Okuduğu Kitaplar Listesi")
                        onDismiss()
                    }
                )

                // 6. Kitabı Okuyan Öğrenciler Listesi (PDF)
                ReportOptionCard(
                    icon = "📖",
                    title = "Kitabı Okuyan Öğrenciler Listesi (PDF)",
                    subtitle = "Kitap bazında o kitabı okumuş öğrencilerin listesi",
                    themeColor = Color(0xFF059669), // Emerald
                    isDarkTheme = isDarkTheme,
                    onClick = {
                        val uri = LibraryPdfReportsHelper.exportBookReadersLogPdf(context, classRoom, books, records, students)
                        ExcelPdfHelper.shareFile(context, uri, "application/pdf", "Kitabı Okuyan Öğrenciler Listesi")
                        onDismiss()
                    }
                )

                // Kategori: Başarı & Analitik Raporları
                Text(
                    text = "🏆 Başarı ve Analitik Raporları",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                    modifier = Modifier.padding(top = 4.dp, bottom = 1.dp)
                )

                // 7. En Çok Kitap Okuyan Öğrenciler Listesi (PDF)
                ReportOptionCard(
                    icon = "🥇",
                    title = "En Çok Kitap Okuyan Öğrenciler (PDF)",
                    subtitle = "Sınıfın kitap okuma liderlik sıralaması",
                    themeColor = Color(0xFFEA580C), // Orange
                    isDarkTheme = isDarkTheme,
                    onClick = {
                        val uri = LibraryPdfReportsHelper.exportTopBookReadersPdf(context, classRoom, records, students)
                        ExcelPdfHelper.shareFile(context, uri, "application/pdf", "En Çok Kitap Okuyan Öğrenciler")
                        onDismiss()
                    }
                )

                // 8. En Çok Sayfa Okuyan Öğrenciler Listesi (PDF)
                ReportOptionCard(
                    icon = "📑",
                    title = "En Çok Sayfa Okuyan Öğrenciler (PDF)",
                    subtitle = "Okunan toplam sayfa sayısına göre başarı sıralaması",
                    themeColor = Color(0xFFE11D48), // Rose
                    isDarkTheme = isDarkTheme,
                    onClick = {
                        val uri = LibraryPdfReportsHelper.exportTopPageReadersPdf(context, classRoom, records, students)
                        ExcelPdfHelper.shareFile(context, uri, "application/pdf", "En Çok Sayfa Okuyan Öğrenciler")
                        onDismiss()
                    }
                )

                // 9. Günlük Ortalama Okunan Sayfa Sayısı Listesi (PDF)
                ReportOptionCard(
                    icon = "⚡",
                    title = "Günlük Ortalama Okunan Sayfa (PDF)",
                    subtitle = "Öğrenci okuma hızı ve günlük sayfa performans analizi",
                    themeColor = Color(0xFF2563EB), // Royal Blue
                    isDarkTheme = isDarkTheme,
                    onClick = {
                        val uri = LibraryPdfReportsHelper.exportDailyAveragePagesPdf(context, classRoom, records, students)
                        ExcelPdfHelper.shareFile(context, uri, "application/pdf", "Günlük Ortalama Okunan Sayfa Sayısı")
                        onDismiss()
                    }
                )

                // 10. Okuma Hızları & Doğruluk Analizi (Çakışmalı Tarih Aralığı + Sahte Okuma Denetimi)
                ReportOptionCard(
                    icon = "🚀",
                    title = "Okuma Hızları & Doğruluk Analizi (İncele + PDF)",
                    subtitle = "Kişi kişi çakışmalı tarih aralıklarında günlük sayfa toplamı ve sahte okuma denetimi",
                    themeColor = Color(0xFFDC2626), // Crimson
                    isDarkTheme = isDarkTheme,
                    onClick = {
                        onOpenReadingPaceReport()
                    }
                )

                // Kategori: Excel Çıktıları
                Text(
                    text = "📊 Excel Dosyaları",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                    modifier = Modifier.padding(top = 4.dp, bottom = 1.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val uri = ExcelPdfHelper.exportBooksExcel(context, classRoom, books)
                            ExcelPdfHelper.shareFile(context, uri, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "Kitaplık Listesi Excel Tablosu")
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f).height(42.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.2.dp, Color(0xFF10B981)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (isDarkTheme) Color(0x2210B981) else Color(0xFFECFDF5)
                        ),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Text("📗", fontSize = 13.sp)
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Kitaplık (.xlsx)", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = if (isDarkTheme) Color(0xFF34D399) else Color(0xFF047857), maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = {
                            val uri = ExcelPdfHelper.exportReadingRecordsExcel(context, classRoom, records)
                            ExcelPdfHelper.shareFile(context, uri, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "Okuma Geçmişi Excel Tablosu")
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f).height(42.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.2.dp, Color(0xFF0EA5E9)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (isDarkTheme) Color(0x220EA5E9) else Color(0xFFF0F9FF)
                        ),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Text("📘", fontSize = 13.sp)
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Okumalar (.xlsx)", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = if (isDarkTheme) Color(0xFF38BDF8) else Color(0xFF0369A1), maxLines = 1)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Kapat", fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun ReportOptionCard(
    icon: String,
    title: String,
    subtitle: String,
    themeColor: Color,
    isDarkTheme: Boolean,
    onClick: () -> Unit
) {
    val bgColor = if (isDarkTheme) themeColor.copy(alpha = 0.16f) else themeColor.copy(alpha = 0.08f)
    val borderColor = if (isDarkTheme) themeColor.copy(alpha = 0.55f) else themeColor.copy(alpha = 0.35f)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(themeColor.copy(alpha = if (isDarkTheme) 0.30f else 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Text(text = icon, fontSize = 15.sp)
            }
            Spacer(modifier = Modifier.width(9.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isDarkTheme) themeColor.copy(alpha = 0.95f) else themeColor,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    fontSize = 10.sp,
                    color = if (isDarkTheme) Color(0xFFCBD5E1) else Color(0xFF64748B),
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = themeColor.copy(alpha = if (isDarkTheme) 0.25f else 0.14f),
                border = BorderStroke(0.7.dp, themeColor.copy(alpha = 0.4f))
            ) {
                Text(
                    text = "PDF ›",
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = themeColor,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

// -------------------------------------------------------------
// DİYALOG: KİTAP ARAMA PENCERESİ (ANLIK FİLTRELEME + HIZLI İŞLEM)
// -------------------------------------------------------------
@Composable
private fun LibraryBookSearchDialog(
    books: List<Book>,
    initialQuery: String,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onApplyFilter: (String) -> Unit,
    onBorrowBook: (Book) -> Unit,
    onReturnBook: (Book) -> Unit
) {
    var query by remember { mutableStateOf(initialQuery) }
    val primaryText = if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
    val accentColor = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary

    val matchingBooks = remember(books, query) {
        val q = query.trim()
        val filtered = if (q.isEmpty()) {
            books
        } else {
            val qLower = q.lowercase(Locale("tr"))
            books.filter { book ->
                book.name.lowercase(Locale("tr")).contains(qLower) ||
                    book.author.lowercase(Locale("tr")).contains(qLower) ||
                    book.registrationNo.toString() == q
            }
        }
        filtered.sortedBy { it.registrationNo }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Kitap Ara",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = primaryText
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isDarkTheme) Color(0x35334E68) else Color(0xFFE2E8F0)
                ) {
                    Text(
                        text = "${matchingBooks.size} kitap",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Kitap adı, yazar veya demirbaş no...", fontSize = 12.sp, maxLines = 1) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Ara",
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(
                                onClick = { query = "" },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Temizle",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = if (isDarkTheme) Color(0x5064748B) else BirizBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("library_search_dialog_input")
                )

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 300.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (isDarkTheme) Color(0x4564748B) else Color(0xFFCBD5E1)),
                    color = if (isDarkTheme) Color(0x18334E68) else Color(0xFFF8FAFC)
                ) {
                    if (matchingBooks.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Aramanıza uygun kitap bulunamadı",
                                fontSize = 12.sp,
                                color = secondaryText,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(matchingBooks, key = { it.id }) { book ->
                                val activeCount = book.activeAssignments.size
                                val isAtStudent = activeCount > 0
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onApplyFilter(book.name) }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(5.dp),
                                        color = if (isDarkTheme) Color(0x3564748B) else Color(0xFFE2E8F0),
                                        modifier = Modifier.widthIn(min = 32.dp)
                                    ) {
                                        Text(
                                            text = "#${book.registrationNo}",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = accentColor,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = TurkishTextHelper.toTurkishTitleCase(book.name),
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = primaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val metaLine = buildString {
                                            if (book.author.isNotBlank()) {
                                                append(TurkishTextHelper.toTurkishTitleCase(book.author))
                                                append(" • ")
                                            }
                                            append("${book.pageCount} syf")
                                            append(" • ")
                                            append(if (isAtStudent) "Öğrencide ($activeCount)" else "Rafta")
                                        }
                                        Text(
                                            text = metaLine,
                                            fontSize = 10.5.sp,
                                            color = if (isAtStudent) {
                                                if (isDarkTheme) Color(0xFFFBBF24) else Color(0xFFB45309)
                                            } else secondaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Surface(
                                            onClick = { onBorrowBook(book) },
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (isDarkTheme) BirizTurquoise.copy(alpha = 0.22f) else BirizNavyPrimary.copy(alpha = 0.1f),
                                            border = BorderStroke(0.8.dp, accentColor.copy(alpha = 0.55f))
                                        ) {
                                            Text(
                                                text = "Ödünç",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = accentColor,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                                            )
                                        }
                                        if (isAtStudent) {
                                            Surface(
                                                onClick = { onReturnBook(book) },
                                                shape = RoundedCornerShape(6.dp),
                                                color = if (isDarkTheme) Color(0x35F59E0B) else Color(0xFFFEF3C7),
                                                border = BorderStroke(0.8.dp, Color(0xFFD97706).copy(alpha = 0.6f))
                                            ) {
                                                Text(
                                                    text = "İade",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFB45309),
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = if (isDarkTheme) Color(0x2564748B) else Color(0xFFE2E8F0)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onApplyFilter(query.trim()) },
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                modifier = Modifier.testTag("library_search_dialog_apply")
            ) {
                Text(
                    text = if (query.isBlank()) "Tümünü Göster" else "Listede Göster (${matchingBooks.size})",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    if (initialQuery.isNotBlank() && query.isBlank()) {
                        onApplyFilter("")
                    } else {
                        onDismiss()
                    }
                }
            ) {
                Text(text = "Kapat")
            }
        }
    )
}

// -------------------------------------------------------------
// YARDIMCI TARİH FONKSİYONLARI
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

private fun formatTimestamp(timestamp: Long?): String {
    if (timestamp == null || timestamp <= 0L) return "-"
    return SimpleDateFormat("dd.MM.yyyy", Locale("tr")).format(Date(timestamp))
}
