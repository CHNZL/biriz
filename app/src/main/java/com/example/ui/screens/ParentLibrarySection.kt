package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Book
import com.example.data.model.LibraryBookRequest
import com.example.data.model.LibraryRequestStatus
import com.example.data.model.LibraryRequestType
import com.example.data.model.ReadingRecord
import com.example.data.model.Student
import com.example.data.model.StudentReadingSummary
import com.example.ui.theme.BirizGold
import com.example.util.LibraryPersistenceHelper
import com.example.util.LibraryRequestPersistenceHelper
import com.example.util.ParentBookStatus
import com.example.util.ParentHistorySortOrder
import com.example.util.ParentInventoryCounts
import com.example.util.ParentInventoryFilter
import com.example.util.ParentLibraryHelper
import com.example.util.ParentLibraryTab
import com.example.util.TurkishTextHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Veli Portalı > Kitaplık ekranı.
 * Okuyor, Okuma Geçmişi ve Sınıf Kitaplığı sekmeleriyle (KVKK uyumlu anonim gösterim).
 */
@Composable
fun ParentReadingDetailView(
    student: Student,
    records: List<ReadingRecord>,
    classBooks: List<Book>,
    isDarkTheme: Boolean,
    readingSummary: StudentReadingSummary? = null,
    hasMoreOlderRecords: Boolean = false,
    isLoadingOlderRecords: Boolean = false,
    olderRecordsError: String? = null,
    onLoadOlderRecords: () -> Unit = {},
    classId: String = "",
    parentName: String = "",
    parentEmail: String = "",
    studentRequests: List<LibraryBookRequest> = emptyList(),
    onRequestsChanged: () -> Unit = {}
) {
    val context = LocalContext.current
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)
    val mutedText = CommDesignTokens.mutedText(isDarkTheme)
    val cardBorder = CommDesignTokens.cardBorder(isDarkTheme)
    val subtleBg = CommDesignTokens.subtleSurface(isDarkTheme)
    val brandAccent = if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanTeal

    var selectedTab by remember { mutableStateOf(ParentLibraryTab.READING) }
    var historySearchQuery by remember { mutableStateOf("") }
    var historySortOrder by remember { mutableStateOf(ParentHistorySortOrder.NEWEST) }
    var inventorySearchQuery by remember { mutableStateOf("") }
    var inventoryFilter by remember { mutableStateOf(ParentInventoryFilter.ALL) }

    var showAddBookRequestDialog by remember { mutableStateOf(false) }
    var finishBookTarget by remember { mutableStateOf<Pair<Book, Long>?>(null) }

    val activeReadingBooks = remember(classBooks, student.id) {
        ParentLibraryHelper.resolveActiveReadingBooks(classBooks, student.id)
    }
    val pendingRequestCount = remember(studentRequests) {
        studentRequests.count { it.status == LibraryRequestStatus.PENDING }
    }
    val loadedUniqueRecordsCount = remember(records) { records.distinctBy { it.id }.size }
    val totalBooksRead = remember(readingSummary, loadedUniqueRecordsCount) {
        readingSummary?.takeIf { it.initializedByTeacher }?.totalBooksRead
            ?: maxOf(readingSummary?.totalBooksRead ?: 0, loadedUniqueRecordsCount)
    }
    val totalPagesRead = remember(readingSummary, records) {
        readingSummary?.takeIf { it.initializedByTeacher }?.totalPagesRead
            ?: maxOf(readingSummary?.totalPagesRead ?: 0, records.sumOf { it.pageCount })
    }
    val totalReadingStars = remember(readingSummary, records) {
        readingSummary?.takeIf { it.initializedByTeacher }?.totalReadingStars
            ?: maxOf(readingSummary?.totalReadingStars ?: 0, records.sumOf { it.earnedStars })
    }
    val uniqueInventoryCount = remember(classBooks) { classBooks.distinctBy { it.id }.size }

    val filteredRecords = remember(records, historySearchQuery, historySortOrder) {
        ParentLibraryHelper.filterAndSortHistory(records, historySearchQuery, historySortOrder)
    }
    val inventoryCounts = remember(classBooks, student.id, records, readingSummary) {
        ParentLibraryHelper.computeInventoryCounts(classBooks, student.id, records, readingSummary)
    }
    val filteredInventoryBooks = remember(classBooks, student.id, records, readingSummary, inventorySearchQuery, inventoryFilter) {
        ParentLibraryHelper.filterInventoryBooks(
            classBooks = classBooks,
            studentId = student.id,
            studentRecords = records,
            query = inventorySearchQuery,
            filter = inventoryFilter,
            readingSummary = readingSummary
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("parent_library_root")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Canlı Ocean-Teal Okuma Karnesi Hero Kartı + Yeni Kitap Girişi CTA
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color.Transparent,
                shadowElevation = if (isDarkTheme) 0.dp else 5.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CommDesignTokens.heroGradient(isDarkTheme))
                        .drawBehind {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.08f),
                                radius = size.height * 0.72f,
                                center = Offset(size.width * 0.90f, size.height * 0.12f)
                            )
                            drawCircle(
                                color = CommDesignTokens.TurquoiseGlow.copy(alpha = 0.10f),
                                radius = size.height * 0.50f,
                                center = Offset(size.width * 0.10f, size.height * 0.96f)
                            )
                        }
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(11.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Okuma Karnesi",
                                    fontSize = 12.sp,
                                    color = CommDesignTokens.TurquoiseGlow,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                if (activeReadingBooks.isNotEmpty()) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = CommDesignTokens.AmberGold.copy(alpha = 0.25f),
                                        border = BorderStroke(1.dp, Color(0xFFFCD34D).copy(alpha = 0.65f))
                                    ) {
                                        Text(
                                            text = "${activeReadingBooks.size} Okuyor",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFFFDE68A),
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "$totalBooksRead Kitap Tamamlandı",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White
                            )
                            Text(
                                text = "$totalPagesRead sayfa • +$totalReadingStars ★",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(15.dp),
                            color = Color.White.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                    contentDescription = "Okuma Karnesi",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }

                    if (classId.isNotBlank()) {
                        Surface(
                            onClick = { showAddBookRequestDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White,
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("parent_add_book_request_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Yeni Kitap Girişi",
                                    tint = CommDesignTokens.OceanNavy,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (pendingRequestCount > 0) {
                                        "Yeni Kitap Girişi ($pendingRequestCount Bekliyor)"
                                    } else {
                                        "Yeni Kitap Girişi"
                                    },
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = CommDesignTokens.OceanNavy
                                )
                            }
                        }
                    }
                }
            }

            // 3 Sekmeli Geçiş Çubuğu
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = subtleBg,
                border = BorderStroke(1.dp, cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val tabCounts = mapOf(
                        ParentLibraryTab.READING to activeReadingBooks.size,
                        ParentLibraryTab.HISTORY to totalBooksRead,
                        ParentLibraryTab.CLASS_LIBRARY to uniqueInventoryCount
                    )

                    ParentLibraryTab.entries.forEach { tab ->
                        val isSelected = selectedTab == tab
                        val count = tabCounts[tab] ?: 0
                        Surface(
                            onClick = { selectedTab = tab },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) brandAccent else Color.Transparent,
                            shadowElevation = if (isSelected && !isDarkTheme) 2.dp else 0.dp,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag(tab.testTag)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(text = tab.emoji, fontSize = 12.sp)
                                    Surface(
                                        shape = CircleShape,
                                        color = if (isSelected) {
                                            Color.White.copy(alpha = 0.24f)
                                        } else {
                                            cardBorder.copy(alpha = 0.65f)
                                        }
                                    ) {
                                        Text(
                                            text = count.toString(),
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Black,
                                            color = if (isSelected) Color.White else primaryText,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = tab.title,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (isSelected) Color.White else secondaryText,
                                    maxLines = 1,
                                    softWrap = false,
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
        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = {
                fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(120))
            },
            label = "ParentLibraryTabTransition",
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) { currentTab ->
            when (currentTab) {
                ParentLibraryTab.READING -> {
                    ParentActiveReadingTabContent(
                        student = student,
                        activeReadingBooks = activeReadingBooks,
                        studentRecords = records,
                        readingSummary = readingSummary,
                        studentRequests = studentRequests,
                        canSendRequests = classId.isNotBlank(),
                        isDarkTheme = isDarkTheme,
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        onBrowseClassLibrary = { selectedTab = ParentLibraryTab.CLASS_LIBRARY },
                        onOpenAddBookRequest = { showAddBookRequestDialog = true },
                        onRequestFinishBook = { book, startMs ->
                            finishBookTarget = book to startMs
                        },
                        onCancelPendingRequest = { reqId ->
                            if (classId.isNotBlank()) {
                                LibraryRequestPersistenceHelper.cancelPendingRequest(context, classId, reqId)
                                onRequestsChanged()
                                Toast.makeText(context, "Bekleyen kitap talebi geri çekildi.", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }

                ParentLibraryTab.HISTORY -> {
                    ParentReadingHistoryTabContent(
                        totalBooksCount = totalBooksRead,
                        loadedRecordsCount = loadedUniqueRecordsCount,
                        filteredRecords = filteredRecords,
                        searchQuery = historySearchQuery,
                        sortOrder = historySortOrder,
                        hasMoreOlderRecords = hasMoreOlderRecords,
                        isLoadingOlderRecords = isLoadingOlderRecords,
                        olderRecordsError = olderRecordsError,
                        onLoadOlderRecords = onLoadOlderRecords,
                        isDarkTheme = isDarkTheme,
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        mutedText = mutedText,
                        onSearchQueryChange = { historySearchQuery = it },
                        onSortOrderChange = { historySortOrder = it }
                    )
                }

                ParentLibraryTab.CLASS_LIBRARY -> {
                    ParentClassLibraryTabContent(
                        studentId = student.id,
                        studentRecords = records,
                        readingSummary = readingSummary,
                        counts = inventoryCounts,
                        filteredBooks = filteredInventoryBooks,
                        searchQuery = inventorySearchQuery,
                        activeFilter = inventoryFilter,
                        isDarkTheme = isDarkTheme,
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        mutedText = mutedText,
                        onSearchQueryChange = { inventorySearchQuery = it },
                        onFilterChange = { inventoryFilter = it }
                    )
                }
            }
        }
    }

    // Veli Yeni Kitap Girişi Diyaloğu
    if (showAddBookRequestDialog && classId.isNotBlank()) {
        ParentAddBookRequestDialog(
            student = student,
            classBooks = classBooks,
            studentRecords = records,
            readingSummary = readingSummary,
            existingRequests = studentRequests,
            isDarkTheme = isDarkTheme,
            onDismiss = { showAddBookRequestDialog = false },
            onSubmit = { bName, bAuthor, pages, startMs ->
                val result = LibraryRequestPersistenceHelper.submitStartBookRequest(
                    context = context,
                    classId = classId,
                    student = student,
                    parentName = parentName,
                    parentEmail = parentEmail,
                    rawBookName = bName,
                    rawAuthor = bAuthor,
                    enteredPageCount = pages,
                    startDateMs = startMs,
                    classBooks = classBooks
                )
                Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                if (result.success) {
                    showAddBookRequestDialog = false
                    onRequestsChanged()
                }
            }
        )
    }

    // Veli 'Kitap Bitti' Diyaloğu
    if (finishBookTarget != null && classId.isNotBlank()) {
        val (targetBook, startDateMs) = finishBookTarget!!
        ParentFinishBookRequestDialog(
            student = student,
            book = targetBook,
            startDateMs = startDateMs,
            studentRecords = records,
            readingSummary = readingSummary,
            existingRequests = studentRequests,
            isDarkTheme = isDarkTheme,
            onDismiss = { finishBookTarget = null },
            onSubmit = { endDateMs ->
                val result = LibraryRequestPersistenceHelper.submitFinishBookRequest(
                    context = context,
                    classId = classId,
                    student = student,
                    parentName = parentName,
                    parentEmail = parentEmail,
                    book = targetBook,
                    startDateMs = startDateMs,
                    endDateMs = endDateMs
                )
                Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                if (result.success) {
                    finishBookTarget = null
                    onRequestsChanged()
                }
            }
        )
    }
}

@Composable
private fun ParentActiveReadingTabContent(
    student: Student,
    activeReadingBooks: List<Book>,
    studentRecords: List<ReadingRecord> = emptyList(),
    readingSummary: StudentReadingSummary? = null,
    studentRequests: List<LibraryBookRequest>,
    canSendRequests: Boolean,
    isDarkTheme: Boolean,
    primaryText: Color,
    secondaryText: Color,
    onBrowseClassLibrary: () -> Unit,
    onOpenAddBookRequest: () -> Unit,
    onRequestFinishBook: (Book, Long) -> Unit,
    onCancelPendingRequest: (String) -> Unit
) {
    val cardBg = CommDesignTokens.cardSurface(isDarkTheme)
    val cardBorder = CommDesignTokens.cardBorder(isDarkTheme)
    val brandAccent = if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanTeal

    val recentRequests = remember(studentRequests) {
        studentRequests
            .sortedWith(
                compareBy<LibraryBookRequest> {
                    if (it.status == LibraryRequestStatus.PENDING) 0 else 1
                }.thenByDescending { it.reviewedAt ?: it.createdAt }
            )
            .take(8)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("parent_library_reading_list"),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Şu An Okuduğu Kitaplar",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                    color = primaryText
                )
                if (activeReadingBooks.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = CommDesignTokens.AmberGold.copy(alpha = if (isDarkTheme) 0.22f else 0.14f),
                        border = BorderStroke(1.dp, CommDesignTokens.AmberGold.copy(alpha = 0.50f))
                    ) {
                        Text(
                            text = "${activeReadingBooks.size} Ödünçte",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkTheme) Color(0xFFFCD34D) else Color(0xFFB45309),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }

        if (activeReadingBooks.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = brandAccent.copy(alpha = 0.14f),
                            modifier = Modifier.size(54.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.MenuBook,
                                    contentDescription = null,
                                    tint = brandAccent,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                        Text(
                            text = "Şu an aktif okunan kitap yok",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = primaryText,
                            textAlign = TextAlign.Center
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (canSendRequests) {
                                CommGradientActionButton(
                                    text = "Kitap Girişi",
                                    icon = Icons.Default.Add,
                                    gradient = CommDesignTokens.primaryActionGradient(isDarkTheme),
                                    onClick = onOpenAddBookRequest
                                )
                            }
                            OutlinedButton(
                                onClick = onBrowseClassLibrary,
                                shape = RoundedCornerShape(13.dp),
                                border = BorderStroke(1.dp, brandAccent.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("parent_library_browse_inventory_button")
                            ) {
                                Text(
                                    text = "Sınıf Kitaplığı",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = brandAccent
                                )
                            }
                        }
                    }
                }
            }
        } else {
            items(activeReadingBooks, key = { "active_${it.id}" }) { book ->
                val dateFmt = remember { SimpleDateFormat("dd.MM.yyyy", Locale("tr")) }
                val myAssignment = book.activeAssignments.firstOrNull { it.studentId == student.id }
                val rawAssignMs = myAssignment?.assignmentDate ?: book.assignmentDate ?: System.currentTimeMillis()
                val assignDateMs = if (rawAssignMs > 0L) rawAssignMs else System.currentTimeMillis()
                val daysAgo = ((System.currentTimeMillis() - assignDateMs) / (1000L * 60L * 60L * 24L)).coerceAtLeast(1L)
                val targetStars = LibraryPersistenceHelper.calculateReadingStars(book.pageCount)

                val pendingFinishReq = remember(studentRequests, book.id, book.name) {
                    val upperName = TurkishTextHelper.toTurkishUpperCase(book.name.trim())
                    studentRequests.firstOrNull { req ->
                        req.status == LibraryRequestStatus.PENDING &&
                            req.requestType == LibraryRequestType.FINISH_BOOK &&
                            (req.existingBookId == book.id ||
                                TurkishTextHelper.toTurkishUpperCase(req.bookName.trim()) == upperName)
                    }
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (isDarkTheme) Color(0xFF231C0E) else Color(0xFFFFFBEB),
                    border = BorderStroke(1.2.dp, CommDesignTokens.AmberGold.copy(alpha = 0.55f)),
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
                                .background(CommDesignTokens.AmberGold)
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(7.dp),
                                        color = CommDesignTokens.CoralAmber
                                    ) {
                                        Text(
                                            text = "#${book.registrationNo}",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Black,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = TurkishTextHelper.toTurkishTitleCase(book.name),
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 14.5.sp,
                                        color = primaryText,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = CommDesignTokens.CoralAmber
                                ) {
                                    Text(
                                        text = "$daysAgo. gün",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            if (book.author.isNotBlank()) {
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = TurkishTextHelper.toTurkishTitleCase(book.author),
                                    fontSize = 11.5.sp,
                                    color = secondaryText
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            val previousReadCount = remember(readingSummary, studentRecords, student.id, book.id, book.name) {
                                LibraryPersistenceHelper.countPreviousReadsForBookWithSummary(
                                    summary = readingSummary,
                                    records = studentRecords,
                                    studentId = student.id,
                                    bookId = book.id,
                                    bookName = book.name
                                )
                            }
                            val isRepeatRead = previousReadCount > 0

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${book.pageCount} syf • ${dateFmt.format(Date(assignDateMs))}",
                                    fontSize = 11.5.sp,
                                    color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF92400E),
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (isRepeatRead) cardBorder.copy(alpha = 0.55f) else BirizGold.copy(alpha = 0.20f),
                                    border = BorderStroke(1.dp, if (isRepeatRead) secondaryText.copy(alpha = 0.4f) else BirizGold)
                                ) {
                                    Text(
                                        text = if (isRepeatRead) "Tekrar • 0 ★" else "+$targetStars ★",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isRepeatRead) secondaryText else (if (isDarkTheme) Color(0xFFFCD34D) else Color(0xFFB45309)),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            if (isRepeatRead) {
                                Spacer(modifier = Modifier.height(5.dp))
                                Text(
                                    text = "Daha önce ${previousReadCount}x okudu • Tekrar okumada 0 ★ verilir",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF9A3412)
                                )
                            }

                            if (canSendRequests) {
                                Spacer(modifier = Modifier.height(10.dp))
                                if (pendingFinishReq != null) {
                                    val endText = pendingFinishReq.endDate?.takeIf { it > 0L }?.let { dateFmt.format(Date(it)) } ?: "-"
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = cardBg.copy(alpha = 0.90f),
                                        border = BorderStroke(1.dp, CommDesignTokens.CoralAmber.copy(alpha = 0.55f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 11.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Kitap Bitti onayda • $endText",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (isDarkTheme) Color(0xFFFCD34D) else Color(0xFF92400E),
                                                modifier = Modifier.weight(1f)
                                            )
                                            TextButton(
                                                onClick = { onCancelPendingRequest(pendingFinishReq.id) },
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Text(
                                                    text = "İptal",
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = CommDesignTokens.Rose
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    CommGradientActionButton(
                                        text = "Kitap Bitti • Bildir",
                                        icon = Icons.Default.CheckCircle,
                                        gradient = CommDesignTokens.emeraldGradient(isDarkTheme),
                                        onClick = { onRequestFinishBook(book, assignDateMs) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("parent_finish_book_button_${book.id}")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Öğretmene Gönderilen Kitap Talepleri Durum Listesi
        if (recentRequests.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(6.dp))
                val pendingReqCnt = studentRequests.count { it.status == LibraryRequestStatus.PENDING }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Kitap Taleplerim",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        color = primaryText
                    )
                    if (pendingReqCnt > 0) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = CommDesignTokens.Amber.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "$pendingReqCnt Bekleyen",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = CommDesignTokens.Amber,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
            items(recentRequests, key = { "req_${it.id}" }) { req ->
                val dateFmt = remember { SimpleDateFormat("dd.MM.yyyy", Locale("tr")) }
                val isFinish = req.requestType == LibraryRequestType.FINISH_BOOK
                val (statusColor, badgeText) = when (req.status) {
                    LibraryRequestStatus.PENDING -> CommDesignTokens.Amber to "Onay Bekliyor"
                    LibraryRequestStatus.APPROVED -> CommDesignTokens.Emerald to "Onaylandı"
                    LibraryRequestStatus.REJECTED -> CommDesignTokens.Rose to "Reddedildi"
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, cardBorder),
                    shadowElevation = if (isDarkTheme) 0.dp else 1.5.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("parent_library_request_item_${req.id}")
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
                                .background(statusColor)
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isFinish) "Kitap Bitti Talebi" else "Kitap Girişi Talebi",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = secondaryText
                                )
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = statusColor.copy(alpha = if (isDarkTheme) 0.22f else 0.12f)
                                ) {
                                    Text(
                                        text = badgeText,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = statusColor,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = TurkishTextHelper.toTurkishTitleCase(req.bookName),
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = primaryText
                            )

                            val dateInfo = if (isFinish) {
                                val endStr = req.endDate?.takeIf { it > 0L }?.let { dateFmt.format(Date(it)) } ?: "-"
                                "${req.pageCount} syf • Bitiş: $endStr"
                            } else {
                                val startStr = if (req.startDate > 0L) dateFmt.format(Date(req.startDate)) else "-"
                                "${req.pageCount} syf • Başlama: $startStr"
                            }
                            Text(
                                text = dateInfo,
                                fontSize = 11.5.sp,
                                color = secondaryText
                            )

                            if (req.status == LibraryRequestStatus.REJECTED && req.rejectionReason.isNotBlank()) {
                                Spacer(modifier = Modifier.height(5.dp))
                                Text(
                                    text = "Not: ${req.rejectionReason}",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CommDesignTokens.Rose
                                )
                            }

                            if (req.status == LibraryRequestStatus.PENDING && canSendRequests) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = { onCancelPendingRequest(req.id) },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text(
                                            text = "Geri Çek",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = CommDesignTokens.Rose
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

@Composable
private fun ParentReadingHistoryTabContent(
    totalBooksCount: Int,
    loadedRecordsCount: Int,
    filteredRecords: List<ReadingRecord>,
    searchQuery: String,
    sortOrder: ParentHistorySortOrder,
    hasMoreOlderRecords: Boolean,
    isLoadingOlderRecords: Boolean,
    olderRecordsError: String?,
    onLoadOlderRecords: () -> Unit,
    isDarkTheme: Boolean,
    primaryText: Color,
    secondaryText: Color,
    mutedText: Color,
    onSearchQueryChange: (String) -> Unit,
    onSortOrderChange: (ParentHistorySortOrder) -> Unit
) {
    val cardBg = CommDesignTokens.cardSurface(isDarkTheme)
    val cardBorder = CommDesignTokens.cardBorder(isDarkTheme)
    val brandAccent = if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanTeal
    val remainingOlderCount = (totalBooksCount - loadedRecordsCount).coerceAtLeast(0)

    Column(modifier = Modifier.fillMaxSize()) {
        if (totalBooksCount > 0) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ParentLibrarySearchBar(
                    query = searchQuery,
                    placeholder = "Okunan kitap ara...",
                    isDarkTheme = isDarkTheme,
                    primaryText = primaryText,
                    mutedText = mutedText,
                    testTag = "parent_reading_history_search",
                    onQueryChange = onSearchQueryChange
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(ParentHistorySortOrder.entries, key = { it.name }) { order ->
                            CommFilterPill(
                                label = order.label,
                                selected = sortOrder == order,
                                isDark = isDarkTheme,
                                accentColor = brandAccent,
                                onClick = { onSortOrderChange(order) },
                                modifier = Modifier.testTag("history_sort_${order.name.lowercase(Locale.ROOT)}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when {
                            searchQuery.isNotBlank() -> "${filteredRecords.size}/$loadedRecordsCount"
                            hasMoreOlderRecords -> "$loadedRecordsCount/$totalBooksCount"
                            else -> "$totalBooksCount"
                        },
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = secondaryText
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("parent_library_history_list"),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (totalBooksCount == 0) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = cardBg,
                        border = BorderStroke(1.dp, cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = brandAccent.copy(alpha = 0.14f),
                                modifier = Modifier.size(54.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.MenuBook,
                                        contentDescription = null,
                                        tint = brandAccent,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Henüz tamamlanmış kitap yok",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = primaryText,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else if (filteredRecords.isEmpty()) {
                item {
                    ParentLibraryEmptySearchCard(
                        title = if (hasMoreOlderRecords) {
                            "Son $loadedRecordsCount kitapta bulunamadı"
                        } else {
                            "Eşleşen okuma kaydı yok"
                        },
                        isDarkTheme = isDarkTheme,
                        primaryText = primaryText,
                        onClear = { onSearchQueryChange("") }
                    )
                }
            } else {
                items(filteredRecords, key = { "record_${it.id}" }) { rec ->
                    val isRepeatRecord = rec.earnedStars <= 0
                    val ribbonColor = if (isRepeatRecord) Color(0xFF64748B) else CommDesignTokens.Emerald
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = cardBg,
                        border = BorderStroke(1.dp, cardBorder),
                        shadowElevation = if (isDarkTheme) 0.dp else 1.5.dp,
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
                                    .background(ribbonColor)
                            )
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = TurkishTextHelper.toTurkishTitleCase(rec.bookName),
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 14.sp,
                                        color = primaryText
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    val safeEnd = if (rec.endDate > 0L) rec.endDate else System.currentTimeMillis()
                                    val safeStart = if (rec.startDate in 1L..safeEnd) rec.startDate else safeEnd
                                    val readingDays = ((safeEnd - safeStart) / (1000L * 60L * 60L * 24L)).coerceIn(1L, 3650L).toInt()
                                    val endStr = SimpleDateFormat("dd.MM.yyyy", Locale("tr")).format(Date(safeEnd))
                                    Text(
                                        text = "${rec.pageCount} syf • $readingDays gün • $endStr",
                                        fontSize = 11.5.sp,
                                        color = secondaryText
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isRepeatRecord) cardBorder.copy(alpha = 0.55f) else BirizGold.copy(alpha = 0.18f),
                                    border = BorderStroke(1.dp, if (isRepeatRecord) mutedText.copy(alpha = 0.4f) else BirizGold.copy(alpha = 0.65f))
                                ) {
                                    Text(
                                        text = if (isRepeatRecord) "Tekrar • 0 ★" else "+${rec.earnedStars} ★",
                                        fontSize = if (isRepeatRecord) 10.5.sp else 12.5.sp,
                                        fontWeight = FontWeight.Black,
                                        color = if (isRepeatRecord) secondaryText else (if (isDarkTheme) Color(0xFFFCD34D) else Color(0xFFB45309)),
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (hasMoreOlderRecords) {
                item(key = "load_older_reading_records_footer") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (!olderRecordsError.isNullOrBlank()) {
                            Text(
                                text = olderRecordsError,
                                fontSize = 11.5.sp,
                                color = CommDesignTokens.Rose,
                                textAlign = TextAlign.Center
                            )
                        }
                        OutlinedButton(
                            onClick = onLoadOlderRecords,
                            enabled = !isLoadingOlderRecords,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.2.dp, brandAccent.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("parent_load_older_reading_records_button")
                        ) {
                            if (isLoadingOlderRecords) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = brandAccent
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Yükleniyor...",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = brandAccent
                                )
                            } else {
                                Text(
                                    text = if (remainingOlderCount > 0) {
                                        "Daha Eski Okumalar (+$remainingOlderCount)"
                                    } else {
                                        "Daha Eski Okumaları Yükle"
                                    },
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = brandAccent
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ParentClassLibraryTabContent(
    studentId: String,
    studentRecords: List<ReadingRecord>,
    readingSummary: StudentReadingSummary? = null,
    counts: ParentInventoryCounts,
    filteredBooks: List<Book>,
    searchQuery: String,
    activeFilter: ParentInventoryFilter,
    isDarkTheme: Boolean,
    primaryText: Color,
    secondaryText: Color,
    mutedText: Color,
    onSearchQueryChange: (String) -> Unit,
    onFilterChange: (ParentInventoryFilter) -> Unit
) {
    val cardBg = CommDesignTokens.cardSurface(isDarkTheme)
    val cardBorder = CommDesignTokens.cardBorder(isDarkTheme)
    val brandAccent = if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanTeal

    Column(modifier = Modifier.fillMaxSize()) {
        if (counts.all > 0) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ParentLibrarySearchBar(
                    query = searchQuery,
                    placeholder = "Kitap, yazar veya #no...",
                    isDarkTheme = isDarkTheme,
                    primaryText = primaryText,
                    mutedText = mutedText,
                    testTag = "parent_class_library_search",
                    onQueryChange = onSearchQueryChange
                )

                val chipItems = listOf(
                    Triple(ParentInventoryFilter.ALL, "Tümü" to counts.all, brandAccent),
                    Triple(ParentInventoryFilter.ON_SHELF, "Rafta" to counts.onShelf, CommDesignTokens.Emerald),
                    Triple(ParentInventoryFilter.COMPLETED_BY_CHILD, "Okundu" to counts.completedByChild, CommDesignTokens.Sky),
                    Triple(ParentInventoryFilter.BORROWED, "Ödünçte" to counts.borrowed, CommDesignTokens.CoralAmber)
                )

                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(chipItems, key = { it.first.name }) { (filterKey, labelCount, activeColor) ->
                        CommFilterPill(
                            label = labelCount.first,
                            selected = activeFilter == filterKey,
                            isDark = isDarkTheme,
                            accentColor = activeColor,
                            count = labelCount.second,
                            onClick = { onFilterChange(filterKey) },
                            modifier = Modifier.testTag("inventory_filter_${filterKey.name.lowercase(Locale.ROOT)}")
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("parent_library_inventory_list"),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (counts.all == 0) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = cardBg,
                        border = BorderStroke(1.dp, cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = brandAccent.copy(alpha = 0.14f),
                                modifier = Modifier.size(54.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.MenuBook,
                                        contentDescription = null,
                                        tint = brandAccent,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Sınıf kitaplığında kitap yok",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = primaryText,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else if (filteredBooks.isEmpty()) {
                item {
                    ParentLibraryEmptySearchCard(
                        title = "Eşleşen kitap bulunamadı",
                        isDarkTheme = isDarkTheme,
                        primaryText = primaryText,
                        buttonText = "Filtreleri Sıfırla",
                        onClear = {
                            onSearchQueryChange("")
                            onFilterChange(ParentInventoryFilter.ALL)
                        }
                    )
                }
            } else {
                items(filteredBooks, key = { "inventory_${it.id}" }) { book ->
                    val status = ParentLibraryHelper.resolveBookStatus(
                        book = book,
                        studentId = studentId,
                        studentRecords = studentRecords,
                        readingSummary = readingSummary
                    )
                    val isMyChildReading = status == ParentBookStatus.MY_CHILD_READING

                    // KVKK uyumlu anonim durum etiketi (başka öğrencinin adı ASLA gösterilmez)
                    val (statusText, statusColor) = when (status) {
                        ParentBookStatus.MY_CHILD_READING -> "Çocuğunuzda" to CommDesignTokens.CoralAmber
                        ParentBookStatus.COMPLETED_BY_CHILD -> "Okundu ✓" to CommDesignTokens.Sky
                        ParentBookStatus.BORROWED_BY_OTHER -> "Ödünçte" to CommDesignTokens.Amber
                        ParentBookStatus.ON_SHELF -> "Rafta" to CommDesignTokens.Emerald
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isMyChildReading) {
                            if (isDarkTheme) Color(0xFF231C0E) else Color(0xFFFFFBEB)
                        } else cardBg,
                        border = BorderStroke(
                            if (isMyChildReading) 1.2.dp else 1.dp,
                            if (isMyChildReading) CommDesignTokens.AmberGold.copy(alpha = 0.55f) else cardBorder
                        ),
                        shadowElevation = if (isDarkTheme) 0.dp else 1.5.dp,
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
                                    .background(statusColor)
                            )
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 12.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = statusColor.copy(alpha = if (isDarkTheme) 0.22f else 0.12f)
                                    ) {
                                        Text(
                                            text = "#${book.registrationNo}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Black,
                                            color = statusColor,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(9.dp))
                                    Column {
                                        Text(
                                            text = TurkishTextHelper.toTurkishTitleCase(book.name),
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = primaryText,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${book.pageCount} syf" + if (book.author.isNotBlank()) " • ${TurkishTextHelper.toTurkishTitleCase(book.author)}" else "",
                                            fontSize = 11.sp,
                                            color = secondaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = statusColor.copy(alpha = if (isDarkTheme) 0.22f else 0.12f)
                                ) {
                                    Text(
                                        text = statusText,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = statusColor,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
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

@Composable
private fun ParentLibrarySearchBar(
    query: String,
    placeholder: String,
    isDarkTheme: Boolean,
    primaryText: Color,
    mutedText: Color,
    testTag: String,
    onQueryChange: (String) -> Unit
) {
    val brandAccent = if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanTeal
    val cardBg = CommDesignTokens.cardSurface(isDarkTheme)
    val cardBorder = CommDesignTokens.cardBorder(isDarkTheme)

    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = {
            Text(
                text = placeholder,
                fontSize = 12.5.sp,
                color = mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = "Ara",
                tint = brandAccent,
                modifier = Modifier.size(18.dp)
            )
        },
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.testTag("${testTag}_clear")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Aramayı Temizle",
                        tint = mutedText,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        } else {
            null
        },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = primaryText,
            unfocusedTextColor = primaryText,
            focusedBorderColor = brandAccent,
            unfocusedBorderColor = cardBorder,
            focusedContainerColor = cardBg,
            unfocusedContainerColor = cardBg
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    )
}

@Composable
private fun ParentLibraryEmptySearchCard(
    title: String,
    isDarkTheme: Boolean,
    primaryText: Color,
    buttonText: String = "Aramayı Temizle",
    onClear: () -> Unit
) {
    val brandAccent = if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanTeal
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = CommDesignTokens.cardSurface(isDarkTheme),
        border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = brandAccent.copy(alpha = 0.14f),
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = brandAccent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Text(
                text = title,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = primaryText,
                textAlign = TextAlign.Center
            )
            Surface(
                onClick = onClear,
                shape = RoundedCornerShape(11.dp),
                color = brandAccent.copy(alpha = if (isDarkTheme) 0.22f else 0.12f),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(
                    text = buttonText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = brandAccent,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                )
            }
        }
    }
}
