package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.Book
import com.example.data.model.ReadingRecord
import com.example.data.model.Student
import com.example.ui.theme.BirizGold
import com.example.util.LibraryReadingAnalyticsHelper
import com.example.util.LibraryReadingAnalyticsHelper.DatePresetFilter
import com.example.util.LibraryReadingAnalyticsHelper.EndDateFilterMode
import com.example.util.LibraryReadingAnalyticsHelper.MovementSortColumn
import com.example.util.LibraryReadingAnalyticsHelper.MovementTableQuery
import com.example.util.LibraryReadingAnalyticsHelper.UnifiedMovementRow
import com.example.util.TurkishTextHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// =========================================================================
// TAB 1: ÖDÜNÇ & İADE GEÇMİŞİ — EXCEL TARZI BİRLEŞİK TABLO + ARA/SİL MODAL
// =========================================================================

@Composable
internal fun ReadingMovementsTableView(
    books: List<Book>,
    records: List<ReadingRecord>,
    students: List<Student>,
    isDarkTheme: Boolean,
    onReturnBook: (Book) -> Unit,
    onCancelAssignment: (Book, String) -> Unit,
    onDeleteSingleRecord: (ReadingRecord) -> Unit,
    onDeleteMultipleMovements: (selectedRows: List<UnifiedMovementRow>) -> Unit,
    onClearAllReadingHistory: () -> Unit
) {
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)
    val cardBg = CommDesignTokens.cardSurface(isDarkTheme)
    val cardBorder = CommDesignTokens.cardBorder(isDarkTheme)
    val brandAccent = if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanTeal

    var tableQuery by remember { mutableStateOf(MovementTableQuery()) }
    var showSearchDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var activeColumnDialog by remember { mutableStateOf<MovementSortColumn?>(null) }

    val allRows = remember(books, records, students) {
        LibraryReadingAnalyticsHelper.buildUnifiedRows(books, records, students)
    }
    val visibleRows = remember(allRows, tableQuery) {
        LibraryReadingAnalyticsHelper.applyFiltersAndSort(allRows, tableQuery)
    }
    val activeCount = remember(visibleRows) { visibleRows.count { it.isActive } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        // CANLI OCEAN-TEAL ÜST AKSİYON ŞERİDİ
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color.Transparent,
            shadowElevation = if (isDarkTheme) 0.dp else 3.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CommDesignTokens.heroGradient(isDarkTheme))
                    .drawBehind {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.08f),
                            radius = size.height * 0.85f,
                            center = Offset(size.width * 0.90f, size.height * 0.15f)
                        )
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val isSearchActive = tableQuery.searchQuery.isNotBlank()
                // Ara Butonu (48.dp)
                Surface(
                    onClick = { showSearchDialog = true },
                    shape = RoundedCornerShape(13.dp),
                    color = if (isSearchActive) Color.White else Color.White.copy(alpha = 0.16f),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isSearchActive) Color.White else Color.White.copy(alpha = 0.28f)
                    ),
                    modifier = Modifier
                        .weight(0.95f)
                        .heightIn(min = 48.dp)
                        .testTag("movements_search_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Geçmişte Ara",
                            tint = if (isSearchActive) CommDesignTokens.OceanNavy else Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Ara",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isSearchActive) CommDesignTokens.OceanNavy else Color.White,
                            maxLines = 1
                        )
                    }
                }

                // Orta Durum / Filtre Sıfırlama Pill (48.dp)
                Surface(
                    onClick = {
                        if (tableQuery.hasActiveFilters) {
                            tableQuery = tableQuery.copy(
                                searchQuery = "",
                                selectedStudentIds = emptySet(),
                                selectedBookNamesUpper = emptySet(),
                                startDateFilter = DatePresetFilter.ALL,
                                endDateFilter = EndDateFilterMode.ALL
                            )
                        }
                    },
                    enabled = tableQuery.hasActiveFilters,
                    shape = RoundedCornerShape(13.dp),
                    color = if (tableQuery.hasActiveFilters) {
                        CommDesignTokens.TurquoiseGlow.copy(alpha = 0.24f)
                    } else {
                        Color.White.copy(alpha = 0.10f)
                    },
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (tableQuery.hasActiveFilters) {
                            CommDesignTokens.TurquoiseGlow.copy(alpha = 0.70f)
                        } else {
                            Color.White.copy(alpha = 0.20f)
                        }
                    ),
                    modifier = Modifier
                        .weight(1.45f)
                        .heightIn(min = 48.dp)
                        .testTag("movements_summary_or_reset_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (tableQuery.hasActiveFilters) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Filtreleri Temizle",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Sıfırla (${visibleRows.size})",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = null,
                                tint = CommDesignTokens.TurquoiseGlow,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "${visibleRows.size} Kayıt • $activeCount Aktif",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White.copy(alpha = 0.94f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Kırmızı Sil Butonu (48.dp)
                Surface(
                    onClick = { if (allRows.isNotEmpty()) showDeleteDialog = true },
                    enabled = allRows.isNotEmpty(),
                    shape = RoundedCornerShape(13.dp),
                    color = if (allRows.isEmpty()) {
                        Color.White.copy(alpha = 0.08f)
                    } else {
                        CommDesignTokens.Rose.copy(alpha = 0.88f)
                    },
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (allRows.isEmpty()) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.28f)
                    ),
                    modifier = Modifier
                        .weight(0.90f)
                        .heightIn(min = 48.dp)
                        .testTag("movements_delete_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Geçmişten Sil",
                            tint = if (allRows.isEmpty()) Color.White.copy(alpha = 0.45f) else Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Sil",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (allRows.isEmpty()) Color.White.copy(alpha = 0.45f) else Color.White,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Aktif Filtre Hapları
        if (tableQuery.hasActiveFilters) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (tableQuery.searchQuery.isNotBlank()) {
                    ActiveMovementFilterPill(
                        label = "\"${tableQuery.searchQuery}\"",
                        accentColor = brandAccent,
                        isDarkTheme = isDarkTheme,
                        onClear = { tableQuery = tableQuery.copy(searchQuery = "") }
                    )
                }
                if (tableQuery.selectedStudentIds.isNotEmpty()) {
                    ActiveMovementFilterPill(
                        label = "Öğrenci: ${tableQuery.selectedStudentIds.size}",
                        accentColor = brandAccent,
                        isDarkTheme = isDarkTheme,
                        onClear = { tableQuery = tableQuery.copy(selectedStudentIds = emptySet()) }
                    )
                }
                if (tableQuery.selectedBookNamesUpper.isNotEmpty()) {
                    ActiveMovementFilterPill(
                        label = "Kitap: ${tableQuery.selectedBookNamesUpper.size}",
                        accentColor = brandAccent,
                        isDarkTheme = isDarkTheme,
                        onClear = { tableQuery = tableQuery.copy(selectedBookNamesUpper = emptySet()) }
                    )
                }
                if (tableQuery.startDateFilter != DatePresetFilter.ALL) {
                    ActiveMovementFilterPill(
                        label = "Başlama: ${tableQuery.startDateFilter.label}",
                        accentColor = brandAccent,
                        isDarkTheme = isDarkTheme,
                        onClear = { tableQuery = tableQuery.copy(startDateFilter = DatePresetFilter.ALL) }
                    )
                }
                if (tableQuery.endDateFilter != EndDateFilterMode.ALL) {
                    ActiveMovementFilterPill(
                        label = "Bitiş: ${tableQuery.endDateFilter.label}",
                        accentColor = brandAccent,
                        isDarkTheme = isDarkTheme,
                        onClear = { tableQuery = tableQuery.copy(endDateFilter = EndDateFilterMode.ALL) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // EXCEL TARZI 4 SÜTUNLU CANLI BAŞLIK ÇUBUĞU (48.dp Dokunma Alanı)
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color.Transparent,
            shadowElevation = if (isDarkTheme) 0.dp else 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            if (isDarkTheme) {
                                listOf(Color(0xFF13294B), Color(0xFF163A59))
                            } else {
                                listOf(CommDesignTokens.OceanNavy, CommDesignTokens.OceanTeal)
                            }
                        )
                    )
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MovementColumnHeaderCell(
                    column = MovementSortColumn.STUDENT,
                    isSorted = tableQuery.sortColumn == MovementSortColumn.STUDENT,
                    sortAscending = tableQuery.sortAscending,
                    hasFilter = tableQuery.selectedStudentIds.isNotEmpty(),
                    modifier = Modifier
                        .weight(1.18f)
                        .testTag("col_header_student"),
                    onClick = { activeColumnDialog = MovementSortColumn.STUDENT }
                )
                VerticalHeaderDivider()
                MovementColumnHeaderCell(
                    column = MovementSortColumn.BOOK,
                    isSorted = tableQuery.sortColumn == MovementSortColumn.BOOK,
                    sortAscending = tableQuery.sortAscending,
                    hasFilter = tableQuery.selectedBookNamesUpper.isNotEmpty(),
                    modifier = Modifier
                        .weight(1.22f)
                        .testTag("col_header_book"),
                    onClick = { activeColumnDialog = MovementSortColumn.BOOK }
                )
                VerticalHeaderDivider()
                MovementColumnHeaderCell(
                    column = MovementSortColumn.START_DATE,
                    isSorted = tableQuery.sortColumn == MovementSortColumn.START_DATE,
                    sortAscending = tableQuery.sortAscending,
                    hasFilter = tableQuery.startDateFilter != DatePresetFilter.ALL,
                    modifier = Modifier
                        .weight(0.80f)
                        .testTag("col_header_start_date"),
                    onClick = { activeColumnDialog = MovementSortColumn.START_DATE }
                )
                VerticalHeaderDivider()
                MovementColumnHeaderCell(
                    column = MovementSortColumn.END_DATE,
                    isSorted = tableQuery.sortColumn == MovementSortColumn.END_DATE,
                    sortAscending = tableQuery.sortAscending,
                    hasFilter = tableQuery.endDateFilter != EndDateFilterMode.ALL,
                    modifier = Modifier
                        .weight(0.80f)
                        .testTag("col_header_end_date"),
                    onClick = { activeColumnDialog = MovementSortColumn.END_DATE }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (visibleRows.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = brandAccent.copy(alpha = 0.14f),
                            modifier = Modifier.size(56.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (tableQuery.hasActiveFilters) Icons.Default.Search else Icons.Default.MenuBook,
                                    contentDescription = null,
                                    tint = brandAccent,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                        Text(
                            text = if (tableQuery.hasActiveFilters) {
                                "Filtreye uygun kayıt bulunamadı"
                            } else {
                                "Henüz okuma hareketi yok"
                            },
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryText,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(7.dp),
                contentPadding = PaddingValues(bottom = 20.dp)
            ) {
                items(visibleRows, key = { it.id }) { row ->
                    UnifiedMovementTableRowCard(
                        row = row,
                        isDarkTheme = isDarkTheme,
                        accentColor = brandAccent,
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        onReturnBook = onReturnBook,
                        onCancelAssignment = onCancelAssignment
                    )
                }
            }
        }
    }

    // 1. ARAMA PENCERESİ
    if (showSearchDialog) {
        MovementSearchDialog(
            allRows = allRows,
            initialQuery = tableQuery.searchQuery,
            isDarkTheme = isDarkTheme,
            onDismiss = { showSearchDialog = false },
            onApplySearch = { q ->
                tableQuery = tableQuery.copy(searchQuery = q)
                showSearchDialog = false
            },
            onReturnBook = { book ->
                showSearchDialog = false
                onReturnBook(book)
            }
        )
    }

    // 2. SİLME PENCERESİ
    if (showDeleteDialog) {
        MovementDeleteDialog(
            allRows = allRows,
            isDarkTheme = isDarkTheme,
            onDismiss = { showDeleteDialog = false },
            onDeleteSingle = { row ->
                if (row.isActive && row.sourceBook != null) {
                    onCancelAssignment(row.sourceBook, row.studentId)
                } else if (row.sourceRecord != null) {
                    onDeleteSingleRecord(row.sourceRecord)
                }
            },
            onDeleteMultiple = { selected ->
                showDeleteDialog = false
                onDeleteMultipleMovements(selected)
            },
            onDeleteAll = {
                showDeleteDialog = false
                onClearAllReadingHistory()
            }
        )
    }

    // 3. SÜTUN SIRALAMA & FİLTRELEME PENCERESİ
    activeColumnDialog?.let { col ->
        MovementColumnSortFilterDialog(
            column = col,
            allRows = allRows,
            currentQuery = tableQuery,
            isDarkTheme = isDarkTheme,
            onDismiss = { activeColumnDialog = null },
            onApply = { updatedQuery ->
                tableQuery = updatedQuery
                activeColumnDialog = null
            }
        )
    }
}

@Composable
private fun VerticalHeaderDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(22.dp)
            .background(Color.White.copy(alpha = 0.22f))
    )
}

@Composable
private fun MovementColumnHeaderCell(
    column: MovementSortColumn,
    isSorted: Boolean,
    sortAscending: Boolean,
    hasFilter: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val activeTint = if (isSorted || hasFilter) Color(0xFF67E8F9) else Color.White
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Text(
            text = column.label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = activeTint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        Spacer(modifier = Modifier.width(2.dp))
        if (isSorted) {
            Icon(
                imageVector = if (sortAscending) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                contentDescription = "Sıralı",
                tint = Color(0xFF67E8F9),
                modifier = Modifier.size(12.dp)
            )
        }
        Icon(
            imageVector = Icons.Default.FilterList,
            contentDescription = "${column.label} filtrele",
            tint = if (hasFilter) Color(0xFF67E8F9) else Color.White.copy(alpha = 0.60f),
            modifier = Modifier.size(12.dp)
        )
    }
}

@Composable
private fun ActiveMovementFilterPill(
    label: String,
    accentColor: Color,
    isDarkTheme: Boolean,
    onClear: () -> Unit
) {
    Surface(
        onClick = onClear,
        shape = RoundedCornerShape(18.dp),
        color = accentColor.copy(alpha = if (isDarkTheme) 0.22f else 0.12f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.50f)),
        modifier = Modifier.minimumInteractiveComponentSize()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = accentColor,
                maxLines = 1
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Filtreyi Kaldır",
                tint = accentColor,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

@Composable
private fun UnifiedMovementTableRowCard(
    row: UnifiedMovementRow,
    isDarkTheme: Boolean,
    accentColor: Color,
    primaryText: Color,
    secondaryText: Color,
    onReturnBook: (Book) -> Unit,
    onCancelAssignment: (Book, String) -> Unit
) {
    val ribbonColor = if (row.isActive) CommDesignTokens.AmberGold else CommDesignTokens.Emerald
    val cardBg = if (row.isActive) {
        if (isDarkTheme) Color(0xFF241D0E) else Color(0xFFFFFBEB)
    } else {
        CommDesignTokens.cardSurface(isDarkTheme)
    }
    val cardBorder = if (row.isActive) {
        CommDesignTokens.AmberGold.copy(alpha = 0.55f)
    } else {
        CommDesignTokens.cardBorder(isDarkTheme)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = cardBg,
        border = BorderStroke(if (row.isActive) 1.2.dp else 1.dp, cardBorder),
        shadowElevation = if (isDarkTheme) 0.dp else 1.5.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            // 4.dp Sol Semantik Durum Şeridi
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(ribbonColor)
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 9.dp, vertical = 9.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // 1. Öğrenci Adı
                    Column(
                        modifier = Modifier
                            .weight(1.18f)
                            .padding(end = 4.dp)
                    ) {
                        Text(
                            text = row.studentName,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = primaryText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 14.sp
                        )
                        if (row.isActive) {
                            val days = computeElapsedDays(row.startDate)
                            Text(
                                text = "${if (row.studentNumber.isNotBlank()) "#${row.studentNumber} • " else ""}$days. gün",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkTheme) Color(0xFFFCD34D) else Color(0xFFB45309),
                                maxLines = 1
                            )
                        } else {
                            val starText = if (row.earnedStars > 0) "+${row.earnedStars} ★" else "Tekrar • 0 ★"
                            Text(
                                text = "${if (row.studentNumber.isNotBlank()) "#${row.studentNumber} • " else ""}$starText",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (row.earnedStars > 0) BirizGold else secondaryText,
                                maxLines = 1
                            )
                        }
                    }

                    // 2. Kitap Adı
                    Column(
                        modifier = Modifier
                            .weight(1.22f)
                            .padding(horizontal = 4.dp)
                    ) {
                        Text(
                            text = TurkishTextHelper.toTurkishTitleCase(row.bookName),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (row.isActive) accentColor else primaryText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 14.sp
                        )
                        val bookSub = buildString {
                            if (row.bookAuthor.isNotBlank()) {
                                append(TurkishTextHelper.toTurkishTitleCase(row.bookAuthor))
                                append(" • ")
                            }
                            append("${row.pageCount} syf")
                        }
                        Text(
                            text = bookSub,
                            fontSize = 9.5.sp,
                            color = secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // 3. Başlama Tarihi
                    Text(
                        text = formatCompactDate(row.startDate),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = primaryText,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier
                            .weight(0.80f)
                            .padding(horizontal = 2.dp)
                    )

                    // 4. Bitiş Tarihi / Okuyor
                    Box(
                        modifier = Modifier
                            .weight(0.80f)
                            .padding(start = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (row.isActive) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = CommDesignTokens.CoralAmber
                            ) {
                                Text(
                                    text = "Okuyor",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        } else {
                            Text(
                                text = formatCompactDate(row.endDate),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = CommDesignTokens.Emerald,
                                textAlign = TextAlign.Center,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Aktif Okuma Satırında Hızlı İade Al / İptal Tuşları
                if (row.isActive && row.sourceBook != null) {
                    Spacer(modifier = Modifier.height(7.dp))
                    HorizontalDivider(
                        thickness = 0.6.dp,
                        color = CommDesignTokens.AmberGold.copy(alpha = 0.35f)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = { onCancelAssignment(row.sourceBook, row.studentId) },
                            shape = RoundedCornerShape(10.dp),
                            color = CommDesignTokens.Rose.copy(alpha = if (isDarkTheme) 0.18f else 0.08f),
                            border = BorderStroke(1.dp, CommDesignTokens.Rose.copy(alpha = 0.50f)),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(
                                text = "İptal",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = CommDesignTokens.Rose,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            onClick = { onReturnBook(row.sourceBook) },
                            shape = RoundedCornerShape(10.dp),
                            color = CommDesignTokens.CoralAmber,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(
                                text = "İade Al",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------------------
// ARAMA PENCERESİ (FULL-BLEED DEGRADE BAŞLIKLI)
// -------------------------------------------------------------------------
@Composable
private fun MovementSearchDialog(
    allRows: List<UnifiedMovementRow>,
    initialQuery: String,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onApplySearch: (String) -> Unit,
    onReturnBook: (Book) -> Unit
) {
    var query by remember { mutableStateOf(initialQuery) }
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)
    val cardBorder = CommDesignTokens.cardBorder(isDarkTheme)
    val subtleBg = CommDesignTokens.subtleSurface(isDarkTheme)
    val brandAccent = if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanTeal

    val matching = remember(allRows, query) {
        allRows.filter { LibraryReadingAnalyticsHelper.matchesSearch(it, query) }
            .sortedByDescending { it.startDate }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.93f)
                .widthIn(max = 520.dp),
            shape = RoundedCornerShape(24.dp),
            color = CommDesignTokens.dialogSurface(isDarkTheme),
            border = BorderStroke(1.dp, cardBorder),
            shadowElevation = 10.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = "Geçmişte Ara",
                    icon = Icons.Default.Search,
                    gradient = CommDesignTokens.heroGradient(isDarkTheme),
                    badgeText = "${matching.size} kayıt",
                    onDismiss = onDismiss
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Öğrenci, kitap veya yazar...", fontSize = 12.5.sp, maxLines = 1) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = brandAccent, modifier = Modifier.size(18.dp)) },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Temizle", modifier = Modifier.size(17.dp))
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = brandAccent,
                            unfocusedBorderColor = cardBorder,
                            focusedTextColor = primaryText,
                            unfocusedTextColor = primaryText
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("movements_search_dialog_input")
                    )

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 300.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, cardBorder),
                        color = subtleBg
                    ) {
                        if (matching.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Eşleşen okuma kaydı yok", fontSize = 12.5.sp, color = secondaryText)
                            }
                        } else {
                            LazyColumn(modifier = Modifier.fillMaxWidth()) {
                                items(matching, key = { it.id }) { row ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 52.dp)
                                            .background(
                                                if (row.isActive) {
                                                    if (isDarkTheme) Color(0x3078350F) else Color(0xFFFFFBEB)
                                                } else Color.Transparent
                                            )
                                            .clickable { onApplySearch(row.bookName) }
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${row.studentName} • ${TurkishTextHelper.toTurkishTitleCase(row.bookName)}",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = primaryText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val sub = buildString {
                                                if (row.bookAuthor.isNotBlank()) {
                                                    append(TurkishTextHelper.toTurkishTitleCase(row.bookAuthor))
                                                    append(" • ")
                                                }
                                                append(formatCompactDate(row.startDate))
                                                append(" → ")
                                                append(if (row.isActive) "Okuyor" else formatCompactDate(row.endDate))
                                            }
                                            Text(
                                                text = sub,
                                                fontSize = 10.5.sp,
                                                color = if (row.isActive) CommDesignTokens.CoralAmber else secondaryText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (row.isActive && row.sourceBook != null) {
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Surface(
                                                onClick = { onReturnBook(row.sourceBook) },
                                                shape = RoundedCornerShape(9.dp),
                                                color = CommDesignTokens.CoralAmber,
                                                modifier = Modifier.minimumInteractiveComponentSize()
                                            ) {
                                                Text(
                                                    text = "İade",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                    HorizontalDivider(thickness = 0.6.dp, color = cardBorder.copy(alpha = 0.5f))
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
                            border = BorderStroke(1.dp, cardBorder),
                            modifier = Modifier
                                .weight(0.8f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Kapat", fontWeight = FontWeight.Bold, color = secondaryText)
                        }
                        CommGradientActionButton(
                            text = if (query.isBlank()) "Tümünü Göster" else "Filtrele (${matching.size})",
                            icon = Icons.Default.FilterList,
                            gradient = CommDesignTokens.primaryActionGradient(isDarkTheme),
                            onClick = { onApplySearch(query.trim()) },
                            modifier = Modifier.weight(1.3f)
                        )
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------------------
// SİLME PENCERESİ (TEK TEK • ÇOKLU SEÇİM • TÜMÜ)
// -------------------------------------------------------------------------
@Composable
private fun MovementDeleteDialog(
    allRows: List<UnifiedMovementRow>,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onDeleteSingle: (UnifiedMovementRow) -> Unit,
    onDeleteMultiple: (List<UnifiedMovementRow>) -> Unit,
    onDeleteAll: () -> Unit
) {
    var mode by remember { mutableStateOf("MULTI") } // SINGLE, MULTI, ALL
    var searchQuery by remember { mutableStateOf("") }
    var selectedRowIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)
    val cardBorder = CommDesignTokens.cardBorder(isDarkTheme)
    val subtleBg = CommDesignTokens.subtleSurface(isDarkTheme)

    val filtered = remember(allRows, searchQuery) {
        allRows.filter { LibraryReadingAnalyticsHelper.matchesSearch(it, searchQuery) }
            .sortedByDescending { it.startDate }
    }
    val filteredIds = remember(filtered) { filtered.map { it.id }.toSet() }
    val allFilteredSelected = filteredIds.isNotEmpty() && filteredIds.all { it in selectedRowIds }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.93f)
                .widthIn(max = 520.dp),
            shape = RoundedCornerShape(24.dp),
            color = CommDesignTokens.dialogSurface(isDarkTheme),
            border = BorderStroke(1.dp, cardBorder),
            shadowElevation = 10.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = "Geçmişten Sil",
                    icon = Icons.Default.Delete,
                    gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                    badgeText = "${allRows.size} kayıt",
                    onDismiss = onDismiss
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 3 Mod Sekmesi: Tek Tek | Çoklu | Tümü
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val modes = listOf(
                            "SINGLE" to "Tek Tek",
                            "MULTI" to "Çoklu",
                            "ALL" to "Tümü"
                        )
                        modes.forEach { (key, title) ->
                            val active = mode == key
                            Surface(
                                onClick = { mode = key },
                                shape = RoundedCornerShape(12.dp),
                                color = if (active) CommDesignTokens.Rose else subtleBg,
                                border = BorderStroke(
                                    1.dp,
                                    if (active) CommDesignTokens.Rose else CommDesignTokens.Rose.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("delete_mode_${key.lowercase()}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = title,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (active) Color.White else primaryText
                                    )
                                }
                            }
                        }
                    }

                    if (mode == "ALL") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = CommDesignTokens.Rose.copy(alpha = if (isDarkTheme) 0.16f else 0.08f),
                            border = BorderStroke(1.dp, CommDesignTokens.Rose.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Security,
                                    contentDescription = null,
                                    tint = CommDesignTokens.Rose,
                                    modifier = Modifier.size(30.dp)
                                )
                                Text(
                                    text = "Tüm Sınıfın Okuma Geçmişini Sil",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.5.sp,
                                    color = if (isDarkTheme) Color(0xFFFCA5A5) else Color(0xFFB91C1C),
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "${allRows.size} kayıt ve ilişkili yıldızlar güvenlik onayıyla kalıcı silinir.",
                                    fontSize = 11.5.sp,
                                    color = secondaryText,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Öğrenci, kitap veya yazar...", fontSize = 12.sp, maxLines = 1) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = CommDesignTokens.Rose, modifier = Modifier.size(18.dp)) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Default.Clear, contentDescription = "Temizle", modifier = Modifier.size(16.dp))
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(13.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CommDesignTokens.Rose,
                                unfocusedBorderColor = cardBorder,
                                focusedTextColor = primaryText,
                                unfocusedTextColor = primaryText
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("movements_delete_search_input")
                        )

                        if (mode == "MULTI" && filtered.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Seçilen: ${selectedRowIds.size} / ${filtered.size}",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = secondaryText
                                )
                                Surface(
                                    onClick = {
                                        selectedRowIds = if (allFilteredSelected) {
                                            selectedRowIds - filteredIds
                                        } else {
                                            selectedRowIds + filteredIds
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = CommDesignTokens.Rose.copy(alpha = if (isDarkTheme) 0.22f else 0.10f),
                                    border = BorderStroke(1.dp, CommDesignTokens.Rose.copy(alpha = 0.50f)),
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Text(
                                        text = if (allFilteredSelected) "Temizle" else "Tümünü Seç (${filtered.size})",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = CommDesignTokens.Rose,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp, max = 270.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, cardBorder),
                            color = subtleBg
                        ) {
                            if (filtered.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(22.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("Kayıt bulunamadı", fontSize = 12.5.sp, color = secondaryText)
                                }
                            } else {
                                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                                    items(filtered, key = { it.id }) { row ->
                                        val isChecked = row.id in selectedRowIds
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 50.dp)
                                                .background(
                                                    when {
                                                        mode == "MULTI" && isChecked -> CommDesignTokens.Rose.copy(alpha = if (isDarkTheme) 0.22f else 0.10f)
                                                        row.isActive -> if (isDarkTheme) Color(0x2878350F) else Color(0xFFFFFBEB)
                                                        else -> Color.Transparent
                                                    }
                                                )
                                                .clickable {
                                                    if (mode == "MULTI") {
                                                        selectedRowIds = if (isChecked) selectedRowIds - row.id else selectedRowIds + row.id
                                                    }
                                                }
                                                .padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (mode == "MULTI") {
                                                Box(
                                                    modifier = Modifier
                                                        .size(20.dp)
                                                        .background(
                                                            color = if (isChecked) CommDesignTokens.Rose else Color.Transparent,
                                                            shape = RoundedCornerShape(6.dp)
                                                        )
                                                        .border(
                                                            width = 1.5.dp,
                                                            color = if (isChecked) CommDesignTokens.Rose else Color(0xFF94A3B8),
                                                            shape = RoundedCornerShape(6.dp)
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (isChecked) {
                                                        Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                                    }
                                                }
                                                Spacer(modifier = Modifier.width(9.dp))
                                            }

                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${row.studentName} • ${TurkishTextHelper.toTurkishTitleCase(row.bookName)}",
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = primaryText,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                val detail = buildString {
                                                    if (row.bookAuthor.isNotBlank()) {
                                                        append(TurkishTextHelper.toTurkishTitleCase(row.bookAuthor))
                                                        append(" • ")
                                                    }
                                                    append(formatCompactDate(row.startDate))
                                                    append(" → ")
                                                    append(if (row.isActive) "Okuyor (İptal)" else formatCompactDate(row.endDate))
                                                }
                                                Text(
                                                    text = detail,
                                                    fontSize = 10.sp,
                                                    color = secondaryText,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }

                                            if (mode == "SINGLE") {
                                                IconButton(onClick = { onDeleteSingle(row) }) {
                                                    Icon(
                                                        imageVector = Icons.Default.Delete,
                                                        contentDescription = "Sil",
                                                        tint = CommDesignTokens.Rose,
                                                        modifier = Modifier.size(19.dp)
                                                    )
                                                }
                                            }
                                        }
                                        HorizontalDivider(thickness = 0.5.dp, color = cardBorder.copy(alpha = 0.5f))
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
                        if (mode != "SINGLE") {
                            OutlinedButton(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(13.dp),
                                border = BorderStroke(1.dp, cardBorder),
                                modifier = Modifier
                                    .weight(0.8f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Vazgeç", fontWeight = FontWeight.Bold, color = secondaryText)
                            }
                        }
                        when (mode) {
                            "ALL" -> {
                                CommGradientActionButton(
                                    text = "Tümünü Güvenle Sil",
                                    icon = Icons.Default.Delete,
                                    gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                                    onClick = onDeleteAll,
                                    modifier = Modifier.weight(1.3f)
                                )
                            }
                            "MULTI" -> {
                                CommGradientActionButton(
                                    text = "Seçilenleri Sil (${selectedRowIds.size})",
                                    icon = Icons.Default.Delete,
                                    gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                                    enabled = selectedRowIds.isNotEmpty(),
                                    onClick = {
                                        val chosen = allRows.filter { it.id in selectedRowIds }
                                        if (chosen.isNotEmpty()) onDeleteMultiple(chosen)
                                    },
                                    modifier = Modifier.weight(1.3f)
                                )
                            }
                            else -> {
                                CommGradientActionButton(
                                    text = "Tamam",
                                    icon = Icons.Default.Check,
                                    gradient = CommDesignTokens.primaryActionGradient(isDarkTheme),
                                    onClick = onDismiss,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------------------
// EXCEL TARZI SÜTUN SIRALAMA & FİLTRELEME PENCERESİ
// -------------------------------------------------------------------------
@Composable
private fun MovementColumnSortFilterDialog(
    column: MovementSortColumn,
    allRows: List<UnifiedMovementRow>,
    currentQuery: MovementTableQuery,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onApply: (MovementTableQuery) -> Unit
) {
    var draftQuery by remember(currentQuery) { mutableStateOf(currentQuery) }
    var filterSearch by remember { mutableStateOf("") }

    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)
    val cardBorder = CommDesignTokens.cardBorder(isDarkTheme)
    val subtleBg = CommDesignTokens.subtleSurface(isDarkTheme)
    val brandAccent = if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanTeal
    val tr = Locale("tr")

    val isDateCol = column == MovementSortColumn.START_DATE || column == MovementSortColumn.END_DATE
    val ascLabel = if (isDateCol) "Eskiden Yeniye" else "A → Z"
    val descLabel = if (isDateCol) "Yeniden Eskiye" else "Z → A"

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.93f)
                .widthIn(max = 500.dp),
            shape = RoundedCornerShape(24.dp),
            color = CommDesignTokens.dialogSurface(isDarkTheme),
            border = BorderStroke(1.dp, cardBorder),
            shadowElevation = 10.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = "${column.label} • Filtrele",
                    icon = Icons.Default.FilterList,
                    gradient = CommDesignTokens.heroGradient(isDarkTheme),
                    onDismiss = onDismiss
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "SIRALAMA",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = secondaryText
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val isAscSelected = draftQuery.sortColumn == column && draftQuery.sortAscending
                        val isDescSelected = draftQuery.sortColumn == column && !draftQuery.sortAscending
                        Surface(
                            onClick = { draftQuery = draftQuery.copy(sortColumn = column, sortAscending = true) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isAscSelected) brandAccent else subtleBg,
                            border = BorderStroke(1.dp, if (isAscSelected) brandAccent else cardBorder),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ArrowUpward,
                                    contentDescription = null,
                                    tint = if (isAscSelected) Color.White else primaryText,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = ascLabel,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isAscSelected) Color.White else primaryText
                                )
                            }
                        }
                        Surface(
                            onClick = { draftQuery = draftQuery.copy(sortColumn = column, sortAscending = false) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isDescSelected) brandAccent else subtleBg,
                            border = BorderStroke(1.dp, if (isDescSelected) brandAccent else cardBorder),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ArrowDownward,
                                    contentDescription = null,
                                    tint = if (isDescSelected) Color.White else primaryText,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = descLabel,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDescSelected) Color.White else primaryText
                                )
                            }
                        }
                    }

                    HorizontalDivider(thickness = 0.6.dp, color = cardBorder.copy(alpha = 0.7f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "FİLTRELEME",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = secondaryText
                        )
                        val hasThisColFilter = when (column) {
                            MovementSortColumn.STUDENT -> draftQuery.selectedStudentIds.isNotEmpty()
                            MovementSortColumn.BOOK -> draftQuery.selectedBookNamesUpper.isNotEmpty()
                            MovementSortColumn.START_DATE -> draftQuery.startDateFilter != DatePresetFilter.ALL
                            MovementSortColumn.END_DATE -> draftQuery.endDateFilter != EndDateFilterMode.ALL
                        }
                        if (hasThisColFilter) {
                            Surface(
                                onClick = {
                                    draftQuery = when (column) {
                                        MovementSortColumn.STUDENT -> draftQuery.copy(selectedStudentIds = emptySet())
                                        MovementSortColumn.BOOK -> draftQuery.copy(selectedBookNamesUpper = emptySet())
                                        MovementSortColumn.START_DATE -> draftQuery.copy(startDateFilter = DatePresetFilter.ALL)
                                        MovementSortColumn.END_DATE -> draftQuery.copy(endDateFilter = EndDateFilterMode.ALL)
                                    }
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = CommDesignTokens.Rose.copy(alpha = 0.12f),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text(
                                    text = "Temizle",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = CommDesignTokens.Rose,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    when (column) {
                        MovementSortColumn.STUDENT -> {
                            val studentOptions = remember(allRows) {
                                allRows.groupBy { it.studentId }
                                    .map { (id, list) -> Triple(id, list.first().studentName, list.size) }
                                    .sortedBy { it.second.lowercase(tr) }
                            }
                            val filteredOptions = remember(studentOptions, filterSearch) {
                                if (filterSearch.isBlank()) studentOptions else {
                                    val q = filterSearch.trim().lowercase(tr)
                                    studentOptions.filter { it.second.lowercase(tr).contains(q) }
                                }
                            }
                            OutlinedTextField(
                                value = filterSearch,
                                onValueChange = { filterSearch = it },
                                placeholder = { Text("Öğrenci ara...", fontSize = 12.sp) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = brandAccent,
                                    unfocusedBorderColor = cardBorder,
                                    focusedTextColor = primaryText,
                                    unfocusedTextColor = primaryText
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 220.dp),
                                shape = RoundedCornerShape(13.dp),
                                color = subtleBg,
                                border = BorderStroke(1.dp, cardBorder)
                            ) {
                                LazyColumn {
                                    items(filteredOptions, key = { it.first }) { (stId, name, count) ->
                                        val checked = stId in draftQuery.selectedStudentIds
                                        FilterCheckRow(
                                            title = name,
                                            count = count,
                                            checked = checked,
                                            accentColor = brandAccent,
                                            primaryText = primaryText,
                                            secondaryText = secondaryText,
                                            isDarkTheme = isDarkTheme,
                                            onToggle = {
                                                val next = if (checked) draftQuery.selectedStudentIds - stId else draftQuery.selectedStudentIds + stId
                                                draftQuery = draftQuery.copy(selectedStudentIds = next)
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        MovementSortColumn.BOOK -> {
                            val bookOptions = remember(allRows) {
                                allRows.groupBy { TurkishTextHelper.toTurkishUpperCase(it.bookName.trim()) }
                                    .map { (upperKey, list) ->
                                        val first = list.first()
                                        val display = TurkishTextHelper.toTurkishTitleCase(first.bookName)
                                        val author = TurkishTextHelper.toTurkishTitleCase(first.bookAuthor)
                                        Pair(upperKey, Triple(display, author, list.size))
                                    }
                                    .sortedBy { it.second.first.lowercase(tr) }
                            }
                            val filteredBooks = remember(bookOptions, filterSearch) {
                                if (filterSearch.isBlank()) bookOptions else {
                                    val q = filterSearch.trim().lowercase(tr)
                                    bookOptions.filter {
                                        it.second.first.lowercase(tr).contains(q) ||
                                            it.second.second.lowercase(tr).contains(q)
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = filterSearch,
                                onValueChange = { filterSearch = it },
                                placeholder = { Text("Kitap veya yazar ara...", fontSize = 12.sp) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = brandAccent,
                                    unfocusedBorderColor = cardBorder,
                                    focusedTextColor = primaryText,
                                    unfocusedTextColor = primaryText
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 220.dp),
                                shape = RoundedCornerShape(13.dp),
                                color = subtleBg,
                                border = BorderStroke(1.dp, cardBorder)
                            ) {
                                LazyColumn {
                                    items(filteredBooks, key = { it.first }) { (upperKey, info) ->
                                        val (title, author, count) = info
                                        val checked = upperKey in draftQuery.selectedBookNamesUpper
                                        FilterCheckRow(
                                            title = title,
                                            subtitle = author.takeIf { it.isNotBlank() },
                                            count = count,
                                            checked = checked,
                                            accentColor = brandAccent,
                                            primaryText = primaryText,
                                            secondaryText = secondaryText,
                                            isDarkTheme = isDarkTheme,
                                            onToggle = {
                                                val next = if (checked) draftQuery.selectedBookNamesUpper - upperKey else draftQuery.selectedBookNamesUpper + upperKey
                                                draftQuery = draftQuery.copy(selectedBookNamesUpper = next)
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        MovementSortColumn.START_DATE -> {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                DatePresetFilter.entries.forEach { preset ->
                                    val selected = draftQuery.startDateFilter == preset
                                    Surface(
                                        onClick = { draftQuery = draftQuery.copy(startDateFilter = preset) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) brandAccent.copy(alpha = if (isDarkTheme) 0.26f else 0.12f) else subtleBg,
                                        border = BorderStroke(1.dp, if (selected) brandAccent else cardBorder),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = preset.label,
                                                fontSize = 12.5.sp,
                                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                                color = if (selected) brandAccent else primaryText
                                            )
                                            if (selected) {
                                                Icon(Icons.Default.Check, contentDescription = null, tint = brandAccent, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        MovementSortColumn.END_DATE -> {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                EndDateFilterMode.entries.forEach { mode ->
                                    val selected = draftQuery.endDateFilter == mode
                                    Surface(
                                        onClick = { draftQuery = draftQuery.copy(endDateFilter = mode) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) brandAccent.copy(alpha = if (isDarkTheme) 0.26f else 0.12f) else subtleBg,
                                        border = BorderStroke(1.dp, if (selected) brandAccent else cardBorder),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = mode.label,
                                                fontSize = 12.5.sp,
                                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                                color = if (selected) brandAccent else primaryText
                                            )
                                            if (selected) {
                                                Icon(Icons.Default.Check, contentDescription = null, tint = brandAccent, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(13.dp),
                            border = BorderStroke(1.dp, cardBorder),
                            modifier = Modifier
                                .weight(0.85f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("İptal", fontWeight = FontWeight.Bold, color = secondaryText)
                        }
                        CommGradientActionButton(
                            text = "Uygula",
                            icon = Icons.Default.Check,
                            gradient = CommDesignTokens.primaryActionGradient(isDarkTheme),
                            onClick = { onApply(draftQuery) },
                            modifier = Modifier.weight(1.25f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterCheckRow(
    title: String,
    subtitle: String? = null,
    count: Int,
    checked: Boolean,
    accentColor: Color,
    primaryText: Color,
    secondaryText: Color,
    isDarkTheme: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .background(if (checked) accentColor.copy(alpha = if (isDarkTheme) 0.22f else 0.10f) else Color.Transparent)
            .clickable { onToggle() }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(19.dp)
                .background(if (checked) accentColor else Color.Transparent, RoundedCornerShape(5.dp))
                .border(1.4.dp, if (checked) accentColor else Color(0xFF94A3B8), RoundedCornerShape(5.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 12.sp,
                fontWeight = if (checked) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontSize = 10.sp,
                    color = secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Surface(
            shape = CircleShape,
            color = accentColor.copy(alpha = 0.14f)
        ) {
            Text(
                text = "$count",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = accentColor,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
            )
        }
    }
    HorizontalDivider(thickness = 0.5.dp, color = CommDesignTokens.cardBorder(isDarkTheme).copy(alpha = 0.5f))
}

// =========================================================================
// TAB 2: OKUMA İSTATİSTİKLERİ — KAYDIRILABİLİR GÜNLÜK ORTALAMA SAYFA GRAFİĞİ
// =========================================================================

@Composable
internal fun DailyReadingPaceChartCard(
    records: List<ReadingRecord>,
    students: List<Student>,
    selectedStudentId: String?,
    isDarkTheme: Boolean,
    onSelectStudent: (String?) -> Unit
) {
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)
    val cardBg = CommDesignTokens.cardSurface(isDarkTheme)
    val cardBorder = CommDesignTokens.cardBorder(isDarkTheme)
    val subtleBg = CommDesignTokens.subtleSurface(isDarkTheme)
    val brandAccent = if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanTeal
    val anomalyThreshold = LibraryReadingAnalyticsHelper.DEFAULT_ANOMALY_THRESHOLD_PAGES_PER_DAY

    val series = remember(records, selectedStudentId) {
        LibraryReadingAnalyticsHelper.buildDailyReadingPaceSeries(
            records = records,
            selectedStudentId = selectedStudentId,
            totalDaysBack = 90,
            anomalyThresholdPages = anomalyThreshold
        )
    }

    val highPaceAlerts = remember(records, students) {
        LibraryReadingAnalyticsHelper.findHighPaceStudents(
            records = records,
            students = students,
            lookbackDays = 90,
            anomalyThresholdPages = anomalyThreshold
        )
    }

    var selectedDateKey by remember(selectedStudentId) {
        mutableStateOf(series.firstOrNull()?.dateKey.orEmpty())
    }
    LaunchedEffect(series) {
        if (series.none { it.dateKey == selectedDateKey }) {
            selectedDateKey = series.firstOrNull()?.dateKey.orEmpty()
        }
    }

    val selectedPoint = remember(series, selectedDateKey) {
        series.firstOrNull { it.dateKey == selectedDateKey } ?: series.firstOrNull()
    }
    val maxPages = remember(series) {
        (series.maxOfOrNull { it.avgPagesPerDay } ?: 0).coerceAtLeast(40)
    }
    val selectedStudentObj = remember(students, selectedStudentId) {
        students.firstOrNull { it.id == selectedStudentId }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("daily_reading_pace_chart_card"),
        shape = RoundedCornerShape(18.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        shadowElevation = if (isDarkTheme) 0.dp else 2.dp
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Başlık & Kaydırma Rozeti
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = brandAccent.copy(alpha = if (isDarkTheme) 0.22f else 0.12f),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                                contentDescription = null,
                                tint = brandAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Günlük Okuma Grafiği",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (selectedStudentObj != null) {
                                selectedStudentObj.fullName
                            } else {
                                "Sınıf ortalaması • sayfa / gün"
                            },
                            fontSize = 11.sp,
                            color = secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = brandAccent.copy(alpha = if (isDarkTheme) 0.20f else 0.10f)
                ) {
                    Text(
                        text = "← 90 gün",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = brandAccent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Yüksek Günlük Yoğunluk Şeridi
            if (highPaceAlerts.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(13.dp),
                    color = CommDesignTokens.CoralAmber.copy(alpha = if (isDarkTheme) 0.18f else 0.09f),
                    border = BorderStroke(1.dp, CommDesignTokens.CoralAmber.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = CommDesignTokens.CoralAmber,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Yüksek yoğunluk (≥$anomalyThreshold syf/g)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF9A3412)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            highPaceAlerts.forEach { alert ->
                                val isSelectedAlert = selectedStudentId == alert.studentId
                                Surface(
                                    onClick = { onSelectStudent(alert.studentId) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSelectedAlert) CommDesignTokens.Rose else CommDesignTokens.Rose.copy(alpha = if (isDarkTheme) 0.25f else 0.12f),
                                    border = BorderStroke(1.dp, CommDesignTokens.Rose.copy(alpha = 0.55f)),
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Text(
                                        text = "${alert.studentName} • ${alert.peakPagesPerDay} s/g",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isSelectedAlert) Color.White else (if (isDarkTheme) Color(0xFFFCA5A5) else Color(0xFFB91C1C)),
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // KAYDIRILABİLİR SÜTUN GRAFİĞİ
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(color = subtleBg, shape = RoundedCornerShape(14.dp))
                    .border(width = 1.dp, color = cardBorder.copy(alpha = 0.7f), shape = RoundedCornerShape(14.dp))
                    .padding(vertical = 10.dp, horizontal = 6.dp)
            ) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    reverseLayout = true,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(series, key = { it.dateKey }) { point ->
                        val isSelected = point.dateKey == selectedDateKey
                        val barFraction = if (point.avgPagesPerDay <= 0) {
                            0f
                        } else {
                            (point.avgPagesPerDay.toFloat() / maxPages.toFloat()).coerceIn(0.08f, 1f)
                        }
                        val barHeightDp = (98f * barFraction).dp

                        Column(
                            modifier = Modifier
                                .width(46.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    when {
                                        isSelected -> brandAccent.copy(alpha = if (isDarkTheme) 0.24f else 0.13f)
                                        point.isToday -> brandAccent.copy(alpha = if (isDarkTheme) 0.10f else 0.05f)
                                        else -> Color.Transparent
                                    }
                                )
                                .clickable { selectedDateKey = point.dateKey }
                                .padding(vertical = 5.dp, horizontal = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (point.avgPagesPerDay > 0) "${point.avgPagesPerDay}" else "·",
                                fontSize = 9.5.sp,
                                fontWeight = if (point.isAnomaly || isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = when {
                                    point.isAnomaly -> CommDesignTokens.Rose
                                    point.avgPagesPerDay > 0 -> primaryText
                                    else -> secondaryText.copy(alpha = 0.45f)
                                },
                                maxLines = 1
                            )

                            Spacer(modifier = Modifier.height(3.dp))

                            Box(
                                modifier = Modifier
                                    .height(100.dp)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                if (point.avgPagesPerDay > 0) {
                                    val barBrush = when {
                                        point.isAnomaly -> Brush.verticalGradient(
                                            listOf(CommDesignTokens.Rose, CommDesignTokens.AmberGold)
                                        )
                                        point.isToday -> Brush.verticalGradient(
                                            listOf(CommDesignTokens.TurquoiseGlow, CommDesignTokens.OceanNavy)
                                        )
                                        else -> Brush.verticalGradient(
                                            listOf(CommDesignTokens.Turquoise, CommDesignTokens.OceanTeal)
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .width(22.dp)
                                            .height(barHeightDp)
                                            .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp))
                                            .background(barBrush)
                                            .then(
                                                if (isSelected) {
                                                    Modifier.border(
                                                        1.4.dp,
                                                        if (point.isAnomaly) CommDesignTokens.Rose else brandAccent,
                                                        RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp)
                                                    )
                                                } else Modifier
                                            )
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .width(16.dp)
                                            .height(3.dp)
                                            .clip(CircleShape)
                                            .background(cardBorder)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = if (point.isToday) "Bugün" else "${point.dayOfMonth} ${point.shortMonth}",
                                fontSize = 9.sp,
                                fontWeight = if (point.isToday || isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                color = if (point.isToday || isSelected) brandAccent else primaryText,
                                maxLines = 1
                            )
                            Text(
                                text = point.weekdayShort,
                                fontSize = 8.5.sp,
                                color = secondaryText,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // SEÇİLİ GÜN ÖZETİ
            if (selectedPoint != null) {
                Spacer(modifier = Modifier.height(9.dp))
                Surface(
                    shape = RoundedCornerShape(13.dp),
                    color = if (selectedPoint.isAnomaly) {
                        CommDesignTokens.Rose.copy(alpha = if (isDarkTheme) 0.18f else 0.08f)
                    } else {
                        subtleBg
                    },
                    border = BorderStroke(
                        1.dp,
                        if (selectedPoint.isAnomaly) CommDesignTokens.Rose.copy(alpha = 0.55f) else cardBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (selectedPoint.isToday) "Bugün • ${selectedPoint.fullDisplayDate}" else selectedPoint.fullDisplayDate,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = primaryText,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (selectedPoint.isAnomaly) CommDesignTokens.Rose else brandAccent
                            ) {
                                Text(
                                    text = "${selectedPoint.avgPagesPerDay} syf/g",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        if (selectedPoint.avgPagesPerDay == 0) {
                            Text(
                                text = "Bu günde tamamlanmış okuma yok",
                                fontSize = 11.sp,
                                color = secondaryText
                            )
                        } else {
                            val summaryLine = if (selectedStudentId == null) {
                                "${selectedPoint.activeReaderCount} öğrenci • ~${selectedPoint.totalPagesOnDay} sayfa"
                            } else {
                                selectedPoint.contributingBooks.take(3).joinToString(", ")
                            }
                            Text(
                                text = summaryLine,
                                fontSize = 11.sp,
                                color = secondaryText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (selectedPoint.isAnomaly) {
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "≥$anomalyThreshold syf/gün — okuma temposu incelenebilir",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDarkTheme) Color(0xFFFCA5A5) else Color(0xFFB91C1C)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatCompactDate(timestamp: Long?): String {
    if (timestamp == null || timestamp <= 0L) return "-"
    return SimpleDateFormat("dd.MM.yy", Locale("tr")).format(Date(timestamp))
}

private fun computeElapsedDays(startDateMs: Long): Long {
    if (startDateMs <= 0L) return 1L
    val diff = System.currentTimeMillis() - startDateMs
    return (diff / 86_400_000L).coerceAtLeast(0L) + 1L
}
