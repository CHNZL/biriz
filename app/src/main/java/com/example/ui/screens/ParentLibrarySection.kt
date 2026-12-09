package com.example.ui.screens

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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import android.widget.Toast
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Brush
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
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizBorder
import com.example.ui.theme.BirizDarkCardBorder
import com.example.ui.theme.BirizDarkCardGlass
import com.example.ui.theme.BirizDarkTextMuted
import com.example.ui.theme.BirizDarkTextPrimary
import com.example.ui.theme.BirizDarkTextSecondary
import com.example.ui.theme.BirizError
import com.example.ui.theme.BirizGold
import com.example.ui.theme.BirizNavyDark
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizSuccess
import com.example.ui.theme.BirizTextMuted
import com.example.ui.theme.BirizTextPrimary
import com.example.ui.theme.BirizTextSecondary
import com.example.ui.theme.BirizTurquoise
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

private val LibraryPurpleAccent = Color(0xFF7C3AED)
private val LibraryPurpleSoft = Color(0xFF8B5CF6)

/**
 * Veli Portalı > Kitaplık ekranı.
 * Okuyor, Okuma Geçmişi ve Sınıf Kitaplığı sekmeleriyle çok sayıda kayıtta bile
 * aranan kitaba anında ulaşılmasını sağlar (KVKK uyumlu anonim gösterim).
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
    val primaryText = if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
    val mutedText = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted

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
        // Sabit Üst Alan: Kompakt Okuma Karnesi + 3 Sekmeli Geçiş Çubuğu
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Okuma Karnesi Hero Kartı
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.Transparent,
                border = BorderStroke(
                    1.dp,
                    if (isDarkTheme) LibraryPurpleSoft.copy(alpha = 0.5f) else LibraryPurpleSoft.copy(alpha = 0.38f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            brush = Brush.horizontalGradient(
                                colors = if (isDarkTheme) {
                                    listOf(Color(0x367C3AED), Color(0x2228B8C2))
                                } else {
                                    listOf(Color(0x187C3AED), Color(0x1428B8C2))
                                }
                            )
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "📚 Okuma Karnesi",
                                    fontSize = 12.sp,
                                    color = if (isDarkTheme) Color(0xFFC4B5FD) else LibraryPurpleAccent,
                                    fontWeight = FontWeight.Bold
                                )
                                if (activeReadingBooks.isNotEmpty()) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isDarkTheme) Color(0x45D97706) else Color(0xFFFEF3C7),
                                        border = BorderStroke(0.8.dp, Color(0xFFF59E0B))
                                    ) {
                                        Text(
                                            text = "📖 ${activeReadingBooks.size} Okuyor",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isDarkTheme) Color(0xFFFCD34D) else Color(0xFF92400E),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "$totalBooksRead Kitap Tamamlandı",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Black,
                                color = primaryText
                            )
                            Text(
                                text = "Toplam $totalPagesRead sayfa • +$totalReadingStars ⭐ kazanıldı",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = secondaryText
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isDarkTheme) Color(0x28FFFFFF) else Color.White.copy(alpha = 0.85f),
                            border = BorderStroke(
                                1.dp,
                                if (isDarkTheme) Color(0x30FFFFFF) else LibraryPurpleSoft.copy(alpha = 0.25f)
                            ),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("📖", fontSize = 24.sp)
                            }
                        }
                    }
                }
            }

            // Veli Kitap Girişi Hızlı İşlem Butonu
            if (classId.isNotBlank()) {
                Button(
                    onClick = { showAddBookRequestDialog = true },
                    shape = RoundedCornerShape(13.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("parent_add_book_request_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Yeni Kitap Girişi Yap",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (pendingRequestCount > 0) {
                            "Yeni Kitap Girişi Yap ($pendingRequestCount Onay Bekliyor)"
                        } else {
                            "Yeni Kitap Girişi Yap (Öğretmen Onaylı)"
                        },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                }
            }

            // 3 Sekmeli Geçiş Çubuğu: Okuyor | Okuma Geçmişi | Sınıf Kitaplığı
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
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) {
                                if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                            } else {
                                Color.Transparent
                            },
                            shadowElevation = if (isSelected) 2.dp else 0.dp,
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
                                        shape = RoundedCornerShape(8.dp),
                                        color = when {
                                            isSelected && isDarkTheme -> BirizNavyDark.copy(alpha = 0.25f)
                                            isSelected -> Color.White.copy(alpha = 0.2f)
                                            isDarkTheme -> Color(0x35475569)
                                            else -> Color(0xFFE2E8F0)
                                        }
                                    ) {
                                        Text(
                                            text = count.toString(),
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = when {
                                                isSelected -> if (isDarkTheme) BirizNavyDark else Color.White
                                                else -> primaryText
                                            },
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = tab.title,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = when {
                                        isSelected -> if (isDarkTheme) BirizNavyDark else Color.White
                                        else -> secondaryText
                                    },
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
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "📖 Şu An Okuduğu Kitaplar",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                    color = primaryText
                )
                if (activeReadingBooks.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isDarkTheme) Color(0x35D97706) else Color(0xFFFEF3C7),
                        border = BorderStroke(1.dp, Color(0xFFFCD34D))
                    ) {
                        Text(
                            text = "${activeReadingBooks.size} Kitap Ödünçte",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkTheme) Color(0xFFFCD34D) else Color(0xFF92400E),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }

        if (activeReadingBooks.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isDarkTheme) BirizDarkCardGlass else Color.White,
                    border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("📗", fontSize = 32.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Şu an ödünç alınmış aktif bir kitap bulunmuyor.",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryText,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Öğretmeniniz sınıftan kitap verdiğinde veriliş tarihi ve kazanılacak yıldız bilgisi burada anlık görünür.",
                            fontSize = 11.5.sp,
                            color = secondaryText,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (canSendRequests) {
                                Button(
                                    onClick = onOpenAddBookRequest,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                                    ),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(
                                        text = "➕ Kitap Girişi Yap",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = onBrowseClassLibrary,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("parent_library_browse_inventory_button")
                            ) {
                                Text(
                                    text = "📚 Sınıf Kitaplığı",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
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
                    shape = RoundedCornerShape(14.dp),
                    color = if (isDarkTheme) Color(0x3578350F) else Color(0xFFFEF3C7),
                    border = BorderStroke(1.2.dp, Color(0xFFF59E0B)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(13.dp)) {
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
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color(0xFFD97706)
                                ) {
                                    Text(
                                        text = "#${book.registrationNo}",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = TurkishTextHelper.toTurkishTitleCase(book.name),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.sp,
                                    color = primaryText,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFFD97706)
                            ) {
                                Text(
                                    text = "$daysAgo. Gününde",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }

                        if (book.author.isNotBlank()) {
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "Yazar: ${book.author}",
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
                                text = "📄 ${book.pageCount} Sayfa • Başlama: ${dateFmt.format(Date(assignDateMs))}",
                                fontSize = 11.5.sp,
                                color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF92400E),
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )

                            Spacer(modifier = Modifier.width(6.dp))

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isRepeatRead) {
                                    if (isDarkTheme) Color(0x3564748B) else Color(0xFFE2E8F0)
                                } else {
                                    BirizGold.copy(alpha = 0.2f)
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isRepeatRead) {
                                        if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF94A3B8)
                                    } else BirizGold
                                )
                            ) {
                                Text(
                                    text = if (isRepeatRead) "Tekrar • 0 ⭐" else "Tamamlanınca +$targetStars ⭐",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isRepeatRead) {
                                        if (isDarkTheme) BirizDarkTextPrimary else Color(0xFF334155)
                                    } else {
                                        if (isDarkTheme) Color(0xFFFCD34D) else Color(0xFFB45309)
                                    },
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        if (isRepeatRead) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "🔁 Daha önce ${previousReadCount}x okudu • Sevdiği kitabı tekrar okuyabilir; yıldız ödülü yalnızca ilk okumada verilir (0 ⭐).",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 14.sp,
                                color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF9A3412)
                            )
                        }

                        // Her aktif kitap için ayrı 'Kitap Bitti' butonu veya bekleyen onay bilgisi
                        if (canSendRequests) {
                            Spacer(modifier = Modifier.height(10.dp))
                            if (pendingFinishReq != null) {
                                val endText = pendingFinishReq.endDate?.takeIf { it > 0L }?.let { dateFmt.format(Date(it)) } ?: "-"
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isDarkTheme) Color(0x401E293B) else Color.White.copy(alpha = 0.85f),
                                    border = BorderStroke(1.dp, Color(0xFFD97706)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "⏳ Kitap Bitti talebi öğretmen onayında (Bitiş: $endText)",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isDarkTheme) Color(0xFFFCD34D) else Color(0xFF92400E),
                                            modifier = Modifier.weight(1f)
                                        )
                                        TextButton(
                                            onClick = { onCancelPendingRequest(pendingFinishReq.id) },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                        ) {
                                            Text(
                                                text = "İptal",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = BirizError
                                            )
                                        }
                                    }
                                }
                            } else {
                                Button(
                                    onClick = { onRequestFinishBook(book, assignDateMs) },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = BirizSuccess),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("parent_finish_book_button_${book.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Kitap Bitti",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Kitap Bitti • Öğretmene Bildir",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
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
                Text(
                    text = "📬 Kitap Taleplerim (${studentRequests.count { it.status == LibraryRequestStatus.PENDING }} Bekleyen)",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.5.sp,
                    color = primaryText
                )
            }
            items(recentRequests, key = { "req_${it.id}" }) { req ->
                val dateFmt = remember { SimpleDateFormat("dd.MM.yyyy", Locale("tr")) }
                val isFinish = req.requestType == LibraryRequestType.FINISH_BOOK
                val (badgeBg, badgeFg, badgeText) = when (req.status) {
                    LibraryRequestStatus.PENDING -> Triple(
                        if (isDarkTheme) Color(0x35F59E0B) else Color(0xFFFEF3C7),
                        if (isDarkTheme) Color(0xFFFCD34D) else Color(0xFFB45309),
                        "⏳ Onay Bekliyor"
                    )
                    LibraryRequestStatus.APPROVED -> Triple(
                        if (isDarkTheme) Color(0x3510B981) else Color(0xFFECFDF5),
                        if (isDarkTheme) Color(0xFF6EE7B7) else Color(0xFF047857),
                        "✅ Onaylandı"
                    )
                    LibraryRequestStatus.REJECTED -> Triple(
                        if (isDarkTheme) Color(0x35EF4444) else Color(0xFFFEF2F2),
                        if (isDarkTheme) Color(0xFFFCA5A5) else Color(0xFFB91C1C),
                        "❌ Reddedildi"
                    )
                }

                Surface(
                    shape = RoundedCornerShape(13.dp),
                    color = if (isDarkTheme) BirizDarkCardGlass else Color.White,
                    border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("parent_library_request_item_${req.id}")
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isFinish) "🏁 Kitap Bitti Talebi" else "📘 Kitap Girişi Talebi",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = secondaryText
                            )
                            Surface(shape = RoundedCornerShape(8.dp), color = badgeBg) {
                                Text(
                                    text = badgeText,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = badgeFg,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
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
                            "📄 ${req.pageCount} Sayfa • Bitiş: $endStr"
                        } else {
                            val startStr = if (req.startDate > 0L) dateFmt.format(Date(req.startDate)) else "-"
                            "📄 ${req.pageCount} Sayfa • Başlama: $startStr"
                        }
                        Text(
                            text = dateInfo,
                            fontSize = 11.5.sp,
                            color = secondaryText
                        )

                        if (req.status == LibraryRequestStatus.REJECTED && req.rejectionReason.isNotBlank()) {
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(
                                text = "Öğretmen Notu: ${req.rejectionReason}",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isDarkTheme) Color(0xFFFCA5A5) else Color(0xFFB91C1C)
                            )
                        }

                        if (req.status == LibraryRequestStatus.PENDING && canSendRequests) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    onClick = { onCancelPendingRequest(req.id) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                ) {
                                    Text(
                                        text = "Talebi Geri Çek",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = BirizError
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
                    placeholder = "Okunan kitap adı ara...",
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
                            val isSelected = sortOrder == order
                            Surface(
                                onClick = { onSortOrderChange(order) },
                                shape = RoundedCornerShape(18.dp),
                                color = if (isSelected) {
                                    if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                                } else if (isDarkTheme) {
                                    Color(0x30334E68)
                                } else {
                                    Color(0xFFF1F5F9)
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) {
                                        if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                                    } else if (isDarkTheme) {
                                        BirizDarkCardBorder
                                    } else {
                                        BirizBorder
                                    }
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .heightIn(min = 36.dp)
                                    .testTag("history_sort_${order.name.lowercase(Locale.ROOT)}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = order.label,
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) {
                                            if (isDarkTheme) BirizNavyDark else Color.White
                                        } else {
                                            primaryText
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when {
                            searchQuery.isNotBlank() -> "${filteredRecords.size}/$loadedRecordsCount"
                            hasMoreOlderRecords -> "Son $loadedRecordsCount / $totalBooksCount"
                            else -> "$totalBooksCount Kitap"
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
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
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (totalBooksCount == 0) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isDarkTheme) BirizDarkCardGlass else Color.White,
                        border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("📕", fontSize = 32.sp)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Henüz tamamlanmış kitap okuma kaydı bulunmuyor.",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = primaryText,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Öğretmeniniz okunan kitap iadesini onayladığında tamamlama tarihleri ve kazanılan yıldızlar burada listelenir.",
                                fontSize = 11.5.sp,
                                color = secondaryText,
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
                            "Aranan kitap geçmişte bulunamadı"
                        },
                        subtitle = if (hasMoreOlderRecords) {
                            "\"$searchQuery\" daha eski kayıtlarda olabilir. Aşağıdan tüm $totalBooksCount kaydı yükleyebilirsiniz."
                        } else {
                            "\"$searchQuery\" ile eşleşen bir okuma kaydı yok."
                        },
                        isDarkTheme = isDarkTheme,
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        onClear = { onSearchQueryChange("") }
                    )
                }
            } else {
                items(filteredRecords, key = { "record_${it.id}" }) { rec ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isDarkTheme) BirizDarkCardGlass else Color.White,
                        border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = TurkishTextHelper.toTurkishTitleCase(rec.bookName),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = primaryText
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                val safeEnd = if (rec.endDate > 0L) rec.endDate else System.currentTimeMillis()
                                val safeStart = if (rec.startDate in 1L..safeEnd) rec.startDate else safeEnd
                                val readingDays = ((safeEnd - safeStart) / (1000L * 60L * 60L * 24L)).coerceIn(1L, 3650L).toInt()
                                val endStr = SimpleDateFormat("dd.MM.yyyy", Locale("tr")).format(Date(safeEnd))
                                Text(
                                    text = "${rec.pageCount} Sayfa • $readingDays günde okundu • Bitiş: $endStr",
                                    fontSize = 11.5.sp,
                                    color = secondaryText
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            val isRepeatRecord = rec.earnedStars <= 0
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isRepeatRecord) {
                                    if (isDarkTheme) Color(0x3064748B) else Color(0xFFF1F5F9)
                                } else {
                                    BirizAmber.copy(alpha = 0.18f)
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isRepeatRecord) {
                                        if (isDarkTheme) Color(0xFF64748B) else Color(0xFFCBD5E1)
                                    } else BirizAmber.copy(alpha = 0.5f)
                                )
                            ) {
                                Text(
                                    text = if (isRepeatRecord) "Tekrar • 0 ⭐" else "+${rec.earnedStars} ⭐",
                                    fontSize = if (isRepeatRecord) 11.sp else 13.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (isRepeatRecord) {
                                        if (isDarkTheme) BirizDarkTextSecondary else Color(0xFF475569)
                                    } else BirizAmber,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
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
                                color = BirizError,
                                textAlign = TextAlign.Center
                            )
                        }
                        OutlinedButton(
                            onClick = onLoadOlderRecords,
                            enabled = !isLoadingOlderRecords,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isDarkTheme) BirizTurquoise.copy(alpha = 0.65f) else BirizNavyPrimary.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("parent_load_older_reading_records_button")
                        ) {
                            if (isLoadingOlderRecords) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Eski okumalar yükleniyor...",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                                )
                            } else {
                                Text(
                                    text = if (remainingOlderCount > 0) {
                                        "📚 Daha Eski Okumaları Yükle (+$remainingOlderCount Kitap)"
                                    } else {
                                        "📚 Daha Eski Okumaları Yükle"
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
                    placeholder = "Kitap adı, yazar veya #no ara...",
                    isDarkTheme = isDarkTheme,
                    primaryText = primaryText,
                    mutedText = mutedText,
                    testTag = "parent_class_library_search",
                    onQueryChange = onSearchQueryChange
                )

                val chipItems = listOf(
                    Triple(ParentInventoryFilter.ALL, "Tümü (${counts.all})", Color(0xFF475569)),
                    Triple(ParentInventoryFilter.ON_SHELF, "🟢 Rafta (${counts.onShelf})", Color(0xFF059669)),
                    Triple(ParentInventoryFilter.COMPLETED_BY_CHILD, "✓ Okundu (${counts.completedByChild})", Color(0xFF0284C7)),
                    Triple(ParentInventoryFilter.BORROWED, "🟠 Ödünçte (${counts.borrowed})", Color(0xFFD97706))
                )

                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(chipItems, key = { it.first.name }) { (filterKey, label, activeColor) ->
                        val isSelected = activeFilter == filterKey
                        Surface(
                            onClick = { onFilterChange(filterKey) },
                            shape = RoundedCornerShape(18.dp),
                            color = if (isSelected) {
                                activeColor
                            } else if (isDarkTheme) {
                                Color(0x30334E68)
                            } else {
                                Color(0xFFF1F5F9)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) activeColor else if (isDarkTheme) BirizDarkCardBorder else BirizBorder
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .heightIn(min = 36.dp)
                                .testTag("inventory_filter_${filterKey.name.lowercase(Locale.ROOT)}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) Color.White else primaryText
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("parent_library_inventory_list"),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (counts.all == 0) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isDarkTheme) BirizDarkCardGlass else Color.White,
                        border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("📚", fontSize = 32.sp)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Sınıf kitaplığına henüz kitap eklenmedi.",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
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
                        subtitle = "Arama kelimesini veya seçili durum filtresini değiştirerek tekrar deneyebilirsiniz.",
                        isDarkTheme = isDarkTheme,
                        primaryText = primaryText,
                        secondaryText = secondaryText,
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

                    // Durum etiketi (KVKK kurallarına uygun: Başka bir öğrencinin adı ASLA veliye gösterilmez)
                    val (statusText, statusColor, statusBg) = when (status) {
                        ParentBookStatus.MY_CHILD_READING -> Triple("Çocuğunuzda 📖", Color(0xFF92400E), Color(0xFFFDE68A))
                        ParentBookStatus.COMPLETED_BY_CHILD -> Triple("Okundu ✓", Color(0xFF047857), Color(0xFFD1FAE5))
                        ParentBookStatus.BORROWED_BY_OTHER -> Triple("Ödünçte", Color(0xFFB45309), Color(0xFFFEF3C7))
                        ParentBookStatus.ON_SHELF -> Triple("Rafta", Color(0xFF065F46), Color(0xFFD1FAE5))
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isMyChildReading) {
                            if (isDarkTheme) Color(0x30D97706) else Color(0xFFFEF3C7)
                        } else if (isDarkTheme) {
                            BirizDarkCardGlass
                        } else {
                            Color.White
                        },
                        border = BorderStroke(
                            if (isMyChildReading) 1.2.dp else 1.dp,
                            if (isMyChildReading) Color(0xFFF59E0B) else (if (isDarkTheme) BirizDarkCardBorder else BirizBorder)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (isDarkTheme) Color(0x40334E68) else Color(0xFFE2E8F0)
                                ) {
                                    Text(
                                        text = "#${book.registrationNo}",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = TurkishTextHelper.toTurkishTitleCase(book.name),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = primaryText,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${book.pageCount} Sayfa" + if (book.author.isNotBlank()) " • ${book.author}" else "",
                                        fontSize = 11.sp,
                                        color = secondaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = statusBg
                            ) {
                                Text(
                                    text = statusText,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = statusColor,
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
                tint = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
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
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = primaryText,
            unfocusedTextColor = primaryText,
            focusedBorderColor = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
            unfocusedBorderColor = if (isDarkTheme) BirizDarkCardBorder else BirizBorder,
            focusedContainerColor = if (isDarkTheme) Color(0x281E293B) else Color.White,
            unfocusedContainerColor = if (isDarkTheme) Color(0x201E293B) else Color.White
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    )
}

@Composable
private fun ParentLibraryEmptySearchCard(
    title: String,
    subtitle: String,
    isDarkTheme: Boolean,
    primaryText: Color,
    secondaryText: Color,
    buttonText: String = "Aramayı Temizle",
    onClear: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isDarkTheme) BirizDarkCardGlass else Color.White,
        border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("🔍", fontSize = 28.sp)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = primaryText,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = subtitle,
                fontSize = 11.5.sp,
                color = secondaryText,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(
                onClick = onClear,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(
                    text = buttonText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                )
            }
        }
    }
}
