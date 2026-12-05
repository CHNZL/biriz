package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Book
import com.example.data.model.ReadingRecord
import com.example.data.model.Student
import com.example.ui.theme.BirizBorder
import com.example.ui.theme.BirizDarkCardBorder
import com.example.ui.theme.BirizDarkCardGlass
import com.example.ui.theme.BirizDarkTextPrimary
import com.example.ui.theme.BirizDarkTextSecondary
import com.example.ui.theme.BirizError
import com.example.ui.theme.BirizGold
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizSuccess
import com.example.ui.theme.BirizTextPrimary
import com.example.ui.theme.BirizTextSecondary
import com.example.ui.theme.BirizTurquoise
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
    val primaryText = if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
    val accentColor = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
    val neutralBg = if (isDarkTheme) Color(0x30334E68) else Color(0xFFF1F5F9)
    val neutralBorder = if (isDarkTheme) Color(0x5064748B) else BirizBorder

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
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        // ÜST KOMPAKT AKSİYON SATIRI (38.dp — Ara + Kayıt/Filtre Durumu + Kırmızı Sil)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val isSearchActive = tableQuery.searchQuery.isNotBlank()
            // Ara Butonu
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
                    .testTag("movements_search_button")
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Geçmişte Ara",
                        tint = if (isSearchActive) accentColor else primaryText,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Ara",
                        fontSize = 11.5.sp,
                        fontWeight = if (isSearchActive) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = if (isSearchActive) accentColor else primaryText,
                        maxLines = 1
                    )
                }
            }

            // Orta Bilgi / Filtre Temizleme Kutusu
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
                shape = RoundedCornerShape(10.dp),
                color = if (tableQuery.hasActiveFilters) {
                    if (isDarkTheme) Color(0x3006B6D4) else Color(0xFFE0F2FE)
                } else neutralBg,
                border = BorderStroke(
                    1.dp,
                    if (tableQuery.hasActiveFilters) accentColor else neutralBorder
                ),
                modifier = Modifier
                    .weight(1.35f)
                    .height(38.dp)
                    .testTag("movements_summary_or_reset_button")
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (tableQuery.hasActiveFilters) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Filtreleri Temizle",
                            tint = accentColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "Sıfırla (${visibleRows.size})",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = accentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(
                            text = "${visibleRows.size} Kayıt • $activeCount Okuyor",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Kırmızı Sil Butonu (Tek Tek / Çoklu / Tümü Penceresini Açar)
            Surface(
                onClick = { if (allRows.isNotEmpty()) showDeleteDialog = true },
                enabled = allRows.isNotEmpty(),
                shape = RoundedCornerShape(10.dp),
                color = when {
                    allRows.isEmpty() -> neutralBg.copy(alpha = 0.5f)
                    isDarkTheme -> Color(0x30DC2626)
                    else -> Color(0xFFFEF2F2)
                },
                border = BorderStroke(
                    1.dp,
                    if (allRows.isEmpty()) neutralBorder else BirizError.copy(alpha = 0.8f)
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .testTag("movements_delete_button")
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Geçmişten Sil",
                        tint = if (allRows.isEmpty()) secondaryText.copy(alpha = 0.5f) else BirizError,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Sil",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (allRows.isEmpty()) secondaryText.copy(alpha = 0.5f) else BirizError,
                        maxLines = 1
                    )
                }
            }
        }

        // Aktif Arama veya Sütun Filtresi Özeti
        if (tableQuery.hasActiveFilters) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (tableQuery.searchQuery.isNotBlank()) {
                    ActiveMovementFilterPill(
                        label = "🔍 \"${tableQuery.searchQuery}\"",
                        accentColor = accentColor,
                        isDarkTheme = isDarkTheme,
                        onClear = { tableQuery = tableQuery.copy(searchQuery = "") }
                    )
                }
                if (tableQuery.selectedStudentIds.isNotEmpty()) {
                    ActiveMovementFilterPill(
                        label = "Öğrenci: ${tableQuery.selectedStudentIds.size}",
                        accentColor = accentColor,
                        isDarkTheme = isDarkTheme,
                        onClear = { tableQuery = tableQuery.copy(selectedStudentIds = emptySet()) }
                    )
                }
                if (tableQuery.selectedBookNamesUpper.isNotEmpty()) {
                    ActiveMovementFilterPill(
                        label = "Kitap: ${tableQuery.selectedBookNamesUpper.size}",
                        accentColor = accentColor,
                        isDarkTheme = isDarkTheme,
                        onClear = { tableQuery = tableQuery.copy(selectedBookNamesUpper = emptySet()) }
                    )
                }
                if (tableQuery.startDateFilter != DatePresetFilter.ALL) {
                    ActiveMovementFilterPill(
                        label = "Başlama: ${tableQuery.startDateFilter.label}",
                        accentColor = accentColor,
                        isDarkTheme = isDarkTheme,
                        onClear = { tableQuery = tableQuery.copy(startDateFilter = DatePresetFilter.ALL) }
                    )
                }
                if (tableQuery.endDateFilter != EndDateFilterMode.ALL) {
                    ActiveMovementFilterPill(
                        label = "Bitiş: ${tableQuery.endDateFilter.label}",
                        accentColor = accentColor,
                        isDarkTheme = isDarkTheme,
                        onClear = { tableQuery = tableQuery.copy(endDateFilter = EndDateFilterMode.ALL) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // EXCEL TARZI 4 SÜTUNLU İNTERAKTİF BAŞLIK ÇUBUĞU (Sırala + Filtrele)
        Surface(
            shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 4.dp, bottomEnd = 4.dp),
            color = if (isDarkTheme) Color(0xFF1E3247) else Color(0xFFE8EEF5),
            border = BorderStroke(1.dp, if (isDarkTheme) Color(0x5564748B) else Color(0xFFCBD5E1)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MovementColumnHeaderCell(
                    column = MovementSortColumn.STUDENT,
                    isSorted = tableQuery.sortColumn == MovementSortColumn.STUDENT,
                    sortAscending = tableQuery.sortAscending,
                    hasFilter = tableQuery.selectedStudentIds.isNotEmpty(),
                    accentColor = accentColor,
                    primaryText = primaryText,
                    modifier = Modifier
                        .weight(1.18f)
                        .testTag("col_header_student"),
                    onClick = { activeColumnDialog = MovementSortColumn.STUDENT }
                )
                VerticalHeaderDivider(isDarkTheme)
                MovementColumnHeaderCell(
                    column = MovementSortColumn.BOOK,
                    isSorted = tableQuery.sortColumn == MovementSortColumn.BOOK,
                    sortAscending = tableQuery.sortAscending,
                    hasFilter = tableQuery.selectedBookNamesUpper.isNotEmpty(),
                    accentColor = accentColor,
                    primaryText = primaryText,
                    modifier = Modifier
                        .weight(1.22f)
                        .testTag("col_header_book"),
                    onClick = { activeColumnDialog = MovementSortColumn.BOOK }
                )
                VerticalHeaderDivider(isDarkTheme)
                MovementColumnHeaderCell(
                    column = MovementSortColumn.START_DATE,
                    isSorted = tableQuery.sortColumn == MovementSortColumn.START_DATE,
                    sortAscending = tableQuery.sortAscending,
                    hasFilter = tableQuery.startDateFilter != DatePresetFilter.ALL,
                    accentColor = accentColor,
                    primaryText = primaryText,
                    modifier = Modifier
                        .weight(0.80f)
                        .testTag("col_header_start_date"),
                    onClick = { activeColumnDialog = MovementSortColumn.START_DATE }
                )
                VerticalHeaderDivider(isDarkTheme)
                MovementColumnHeaderCell(
                    column = MovementSortColumn.END_DATE,
                    isSorted = tableQuery.sortColumn == MovementSortColumn.END_DATE,
                    sortAscending = tableQuery.sortAscending,
                    hasFilter = tableQuery.endDateFilter != EndDateFilterMode.ALL,
                    accentColor = accentColor,
                    primaryText = primaryText,
                    modifier = Modifier
                        .weight(0.80f)
                        .testTag("col_header_end_date"),
                    onClick = { activeColumnDialog = MovementSortColumn.END_DATE }
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // BİRLEŞİK TABLO SATIRLARI (Aktif Okumalar Amber Fonlu + İade Al/İptal; Tamamlananlar Temiz Satırlar)
        if (visibleRows.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isDarkTheme) Color(0x25334E68) else Color.White,
                    border = BorderStroke(1.dp, neutralBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (tableQuery.hasActiveFilters) "🔍" else "📖",
                            fontSize = 28.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (tableQuery.hasActiveFilters) {
                                "Seçili filtre veya aramaya uygun kayıt bulunamadı"
                            } else {
                                "Henüz bir okuma hareketi gerçekleşmedi"
                            },
                            fontSize = 13.sp,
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
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(visibleRows, key = { it.id }) { row ->
                    UnifiedMovementTableRowCard(
                        row = row,
                        isDarkTheme = isDarkTheme,
                        accentColor = accentColor,
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        onReturnBook = onReturnBook,
                        onCancelAssignment = onCancelAssignment
                    )
                }
            }
        }
    }

    // 1. ARAMA PENCERESİ (Öğrenci, Kitap ve Yazar adına göre canlı arama + filtreleme)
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

    // 2. SİLME PENCERESİ (Tek Tek • Çoklu • Tümü + Öğrenci/Kitap/Yazar aramalı)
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

    // 3. EXCEL TARZI SÜTUN SIRALAMA & FİLTRELEME PENCERESİ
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
private fun VerticalHeaderDivider(isDarkTheme: Boolean) {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(22.dp)
            .background(if (isDarkTheme) Color(0x4564748B) else Color(0xFFCBD5E1))
    )
}

@Composable
private fun MovementColumnHeaderCell(
    column: MovementSortColumn,
    isSorted: Boolean,
    sortAscending: Boolean,
    hasFilter: Boolean,
    accentColor: Color,
    primaryText: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(6.dp))
            .clickable { onClick() }
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Text(
            text = column.label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (isSorted || hasFilter) accentColor else primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        Spacer(modifier = Modifier.width(2.dp))
        if (isSorted) {
            Icon(
                imageVector = if (sortAscending) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                contentDescription = "Sıralı",
                tint = accentColor,
                modifier = Modifier.size(12.dp)
            )
        }
        Icon(
            imageVector = Icons.Default.FilterList,
            contentDescription = "${column.label} filtrele",
            tint = if (hasFilter) accentColor else primaryText.copy(alpha = 0.45f),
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
        shape = RoundedCornerShape(16.dp),
        color = if (isDarkTheme) accentColor.copy(alpha = 0.22f) else accentColor.copy(alpha = 0.1f),
        border = BorderStroke(0.9.dp, accentColor.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = accentColor,
                maxLines = 1
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Filtreyi Kaldır",
                tint = accentColor,
                modifier = Modifier.size(12.dp)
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
    val cardBg = if (row.isActive) {
        if (isDarkTheme) Color(0x4078350F) else Color(0xFFFFFBEB)
    } else {
        if (isDarkTheme) BirizDarkCardGlass else Color.White
    }
    val cardBorder = if (row.isActive) {
        Color(0xFFF59E0B).copy(alpha = 0.65f)
    } else {
        if (isDarkTheme) BirizDarkCardBorder else BirizBorder
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(if (row.isActive) 1.2.dp else 0.9.dp, cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            // 4 Sütunlu Veri Satırı (Başlıklarla Birebir Aynı Ağırlıkta)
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
                        fontWeight = FontWeight.Bold,
                        color = primaryText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 14.sp
                    )
                    if (row.isActive) {
                        val days = computeElapsedDays(row.startDate)
                        Text(
                            text = "${if (row.studentNumber.isNotBlank()) "No:${row.studentNumber} • " else ""}$days. gün",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkTheme) Color(0xFFFCD34D) else Color(0xFFB45309),
                            maxLines = 1
                        )
                    } else {
                        val starText = if (row.earnedStars > 0) "+${row.earnedStars} ⭐" else "Tekrar • 0 ⭐"
                        Text(
                            text = "${if (row.studentNumber.isNotBlank()) "#${row.studentNumber} • " else ""}$starText",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (row.earnedStars > 0) BirizGold else secondaryText,
                            maxLines = 1
                        )
                    }
                }

                // 2. Kitap Adı (ve yazar/sayfa alt bilgisi)
                Column(
                    modifier = Modifier
                        .weight(1.22f)
                        .padding(horizontal = 4.dp)
                ) {
                    Text(
                        text = TurkishTextHelper.toTurkishTitleCase(row.bookName),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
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
                    fontWeight = FontWeight.Medium,
                    color = primaryText,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier
                        .weight(0.80f)
                        .padding(horizontal = 2.dp)
                )

                // 4. Bitiş Tarihi (veya Okuyor rozeti)
                Box(
                    modifier = Modifier
                        .weight(0.80f)
                        .padding(start = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (row.isActive) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFFD97706)
                        ) {
                            Text(
                                text = "Okuyor",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    } else {
                        Text(
                            text = formatCompactDate(row.endDate),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = BirizSuccess,
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }
                }
            }

            // Aktif Okuma Satırında Hızlı İade Al / İptal Tuşları
            if (row.isActive && row.sourceBook != null) {
                Spacer(modifier = Modifier.height(6.dp))
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = Color(0xFFF59E0B).copy(alpha = 0.35f)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { onCancelAssignment(row.sourceBook, row.studentId) },
                        shape = RoundedCornerShape(7.dp),
                        border = BorderStroke(1.dp, BirizError.copy(alpha = 0.6f)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(28.dp)
                    ) {
                        Text(
                            text = "İptal",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = BirizError
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Button(
                        onClick = { onReturnBook(row.sourceBook) },
                        shape = RoundedCornerShape(7.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.height(28.dp)
                    ) {
                        Text(
                            text = "İade Al",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------------------
// ARAMA PENCERESİ (ÖĞRENCİ, KİTAP VE YAZAR ADINA GÖRE CANLI ARAMA)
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
    val primaryText = if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
    val accentColor = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary

    val matching = remember(allRows, query) {
        allRows.filter { LibraryReadingAnalyticsHelper.matchesSearch(it, query) }
            .sortedByDescending { it.startDate }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Search, contentDescription = null, tint = accentColor, modifier = Modifier.size(19.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Geçmişte Ara", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = primaryText)
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isDarkTheme) Color(0x35334E68) else Color(0xFFE2E8F0)
                ) {
                    Text(
                        text = "${matching.size} kayıt",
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
                    placeholder = { Text("Öğrenci, kitap veya yazar adı...", fontSize = 12.sp, maxLines = 1) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Default.Clear, contentDescription = "Temizle", modifier = Modifier.size(16.dp))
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
                        .testTag("movements_search_dialog_input")
                )

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 290.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (isDarkTheme) Color(0x4564748B) else Color(0xFFCBD5E1)),
                    color = if (isDarkTheme) Color(0x18334E68) else Color(0xFFF8FAFC)
                ) {
                    if (matching.isEmpty()) {
                        Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                            Text("Eşleşen okuma kaydı bulunamadı", fontSize = 12.sp, color = secondaryText)
                        }
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxWidth()) {
                            items(matching, key = { it.id }) { row ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            if (row.isActive) {
                                                if (isDarkTheme) Color(0x3078350F) else Color(0xFFFFFBEB)
                                            } else Color.Transparent
                                        )
                                        .clickable { onApplySearch(row.bookName) }
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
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
                                            append(" ➔ ")
                                            append(if (row.isActive) "Okuyor" else formatCompactDate(row.endDate))
                                        }
                                        Text(
                                            text = sub,
                                            fontSize = 10.5.sp,
                                            color = if (row.isActive) Color(0xFFD97706) else secondaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (row.isActive && row.sourceBook != null) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            onClick = { onReturnBook(row.sourceBook) },
                                            shape = RoundedCornerShape(6.dp),
                                            color = Color(0xFFD97706)
                                        ) {
                                            Text(
                                                text = "İade",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                                HorizontalDivider(thickness = 0.5.dp, color = if (isDarkTheme) Color(0x2564748B) else Color(0xFFE2E8F0))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onApplySearch(query.trim()) },
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accentColor)
            ) {
                Text(
                    text = if (query.isBlank()) "Tümünü Göster" else "Tabloda Filtrele (${matching.size})",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Kapat") }
        }
    )
}

// -------------------------------------------------------------------------
// SİLME PENCERESİ (TEK TEK • ÇOKLU SEÇİM • TÜMÜ + ARAMA FİLTRESİ)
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

    val primaryText = if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary

    val filtered = remember(allRows, searchQuery) {
        allRows.filter { LibraryReadingAnalyticsHelper.matchesSearch(it, searchQuery) }
            .sortedByDescending { it.startDate }
    }
    val filteredIds = remember(filtered) { filtered.map { it.id }.toSet() }
    val allFilteredSelected = filteredIds.isNotEmpty() && filteredIds.all { it in selectedRowIds }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Delete, contentDescription = null, tint = BirizError, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Okuma Geçmişinden Sil", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = primaryText)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // 3 Mod Sekmesi: Tek Tek | Çoklu | Tümü
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) BirizError else if (isDarkTheme) Color(0x30334E68) else Color(0xFFF1F5F9),
                            border = BorderStroke(1.dp, if (active) BirizError else BirizError.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                                .testTag("delete_mode_${key.lowercase()}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = title,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) Color.White else primaryText
                                )
                            }
                        }
                    }
                }

                if (mode == "ALL") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isDarkTheme) Color(0x35DC2626) else Color(0xFFFEF2F2),
                        border = BorderStroke(1.dp, BirizError.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Default.Security, contentDescription = null, tint = BirizError, modifier = Modifier.size(28.dp))
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Tüm Sınıfın Okuma Geçmişini Sil",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp,
                                color = if (isDarkTheme) Color(0xFFFCA5A5) else Color(0xFFB91C1C),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Toplam ${allRows.size} kayıt ve ilişkili Kitap Kurdu yıldızları güvenlik doğrulaması ile kalıcı olarak silinir. Devam etmek için aşağıdaki butona dokunun.",
                                fontSize = 11.5.sp,
                                color = secondaryText,
                                textAlign = TextAlign.Center,
                                lineHeight = 15.5.sp
                            )
                        }
                    }
                } else {
                    // Öğrenci, Kitap veya Yazar adına göre arama kutusu
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Öğrenci, kitap veya yazar ara...", fontSize = 12.sp, maxLines = 1) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(17.dp)) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(22.dp)) {
                                    Icon(Icons.Default.Clear, contentDescription = "Temizle", modifier = Modifier.size(15.dp))
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(9.dp),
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
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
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
                                shape = RoundedCornerShape(7.dp),
                                color = if (isDarkTheme) Color(0x30DC2626) else Color(0xFFFEE2E2),
                                border = BorderStroke(0.8.dp, BirizError.copy(alpha = 0.6f))
                            ) {
                                Text(
                                    text = if (allFilteredSelected) "Seçimi Kaldır" else "Tümünü Seç (${filtered.size})",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BirizError,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 270.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (isDarkTheme) Color(0x4564748B) else Color(0xFFCBD5E1)),
                        color = if (isDarkTheme) Color(0x18334E68) else Color(0xFFF8FAFC)
                    ) {
                        if (filtered.isEmpty()) {
                            Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                                Text("Kayıt bulunamadı", fontSize = 12.sp, color = secondaryText)
                            }
                        } else {
                            LazyColumn(modifier = Modifier.fillMaxWidth()) {
                                items(filtered, key = { it.id }) { row ->
                                    val isChecked = row.id in selectedRowIds
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(
                                                when {
                                                    mode == "MULTI" && isChecked -> BirizError.copy(alpha = if (isDarkTheme) 0.22f else 0.10f)
                                                    row.isActive -> if (isDarkTheme) Color(0x2878350F) else Color(0xFFFFFBEB)
                                                    else -> Color.Transparent
                                                }
                                            )
                                            .clickable {
                                                if (mode == "MULTI") {
                                                    selectedRowIds = if (isChecked) selectedRowIds - row.id else selectedRowIds + row.id
                                                }
                                            }
                                            .padding(horizontal = 9.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (mode == "MULTI") {
                                            Box(
                                                modifier = Modifier
                                                    .size(18.dp)
                                                    .background(
                                                        color = if (isChecked) BirizError else Color.Transparent,
                                                        shape = RoundedCornerShape(4.dp)
                                                    )
                                                    .border(
                                                        width = 1.4.dp,
                                                        color = if (isChecked) BirizError else Color(0xFF94A3B8),
                                                        shape = RoundedCornerShape(4.dp)
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (isChecked) {
                                                    Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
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
                                                append(" ➔ ")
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
                                            IconButton(
                                                onClick = { onDeleteSingle(row) },
                                                modifier = Modifier.size(30.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Delete,
                                                    contentDescription = "Sil",
                                                    tint = BirizError,
                                                    modifier = Modifier.size(17.dp)
                                                )
                                            }
                                        }
                                    }
                                    HorizontalDivider(thickness = 0.5.dp, color = if (isDarkTheme) Color(0x2064748B) else Color(0xFFE2E8F0))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            when (mode) {
                "ALL" -> {
                    Button(
                        onClick = onDeleteAll,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BirizError)
                    ) {
                        Text("Tümünü Güvenle Sil", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
                "MULTI" -> {
                    Button(
                        onClick = {
                            val chosen = allRows.filter { it.id in selectedRowIds }
                            if (chosen.isNotEmpty()) onDeleteMultiple(chosen)
                        },
                        enabled = selectedRowIds.isNotEmpty(),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BirizError)
                    ) {
                        Text("Seçilenleri Sil (${selectedRowIds.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
                else -> {
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Tamam", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        dismissButton = {
            if (mode != "SINGLE") {
                TextButton(onClick = onDismiss) { Text("Vazgeç") }
            }
        }
    )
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

    val primaryText = if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
    val accentColor = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
    val tr = Locale("tr")

    val isDateCol = column == MovementSortColumn.START_DATE || column == MovementSortColumn.END_DATE
    val ascLabel = if (isDateCol) "Eskiden Yeniye" else "A ➔ Z"
    val descLabel = if (isDateCol) "Yeniden Eskiye" else "Z ➔ A"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.FilterList, contentDescription = null, tint = accentColor, modifier = Modifier.size(19.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("${column.label} • Sırala & Filtrele", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = primaryText)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1. SIRALAMA
                Text("SIRALAMA", fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, color = secondaryText)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val isAscSelected = draftQuery.sortColumn == column && draftQuery.sortAscending
                    val isDescSelected = draftQuery.sortColumn == column && !draftQuery.sortAscending
                    Surface(
                        onClick = { draftQuery = draftQuery.copy(sortColumn = column, sortAscending = true) },
                        shape = RoundedCornerShape(8.dp),
                        color = if (isAscSelected) accentColor else if (isDarkTheme) Color(0x30334E68) else Color(0xFFF1F5F9),
                        border = BorderStroke(1.dp, if (isAscSelected) accentColor else BirizBorder),
                        modifier = Modifier.weight(1f).height(34.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = null, tint = if (isAscSelected) Color.White else primaryText, modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(ascLabel, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (isAscSelected) Color.White else primaryText)
                        }
                    }
                    Surface(
                        onClick = { draftQuery = draftQuery.copy(sortColumn = column, sortAscending = false) },
                        shape = RoundedCornerShape(8.dp),
                        color = if (isDescSelected) accentColor else if (isDarkTheme) Color(0x30334E68) else Color(0xFFF1F5F9),
                        border = BorderStroke(1.dp, if (isDescSelected) accentColor else BirizBorder),
                        modifier = Modifier.weight(1f).height(34.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = null, tint = if (isDescSelected) Color.White else primaryText, modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(descLabel, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (isDescSelected) Color.White else primaryText)
                        }
                    }
                }

                HorizontalDivider(thickness = 0.6.dp, color = if (isDarkTheme) Color(0x3064748B) else Color(0xFFE2E8F0))

                // 2. SÜTUN FİLTRELEME
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("FİLTRELEME", fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, color = secondaryText)
                    val hasThisColFilter = when (column) {
                        MovementSortColumn.STUDENT -> draftQuery.selectedStudentIds.isNotEmpty()
                        MovementSortColumn.BOOK -> draftQuery.selectedBookNamesUpper.isNotEmpty()
                        MovementSortColumn.START_DATE -> draftQuery.startDateFilter != DatePresetFilter.ALL
                        MovementSortColumn.END_DATE -> draftQuery.endDateFilter != EndDateFilterMode.ALL
                    }
                    if (hasThisColFilter) {
                        Text(
                            text = "Temizle",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = BirizError,
                            modifier = Modifier.clickable {
                                draftQuery = when (column) {
                                    MovementSortColumn.STUDENT -> draftQuery.copy(selectedStudentIds = emptySet())
                                    MovementSortColumn.BOOK -> draftQuery.copy(selectedBookNamesUpper = emptySet())
                                    MovementSortColumn.START_DATE -> draftQuery.copy(startDateFilter = DatePresetFilter.ALL)
                                    MovementSortColumn.END_DATE -> draftQuery.copy(endDateFilter = EndDateFilterMode.ALL)
                                }
                            }
                        )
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
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Surface(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 210.dp),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (isDarkTheme) Color(0x4064748B) else Color(0xFFCBD5E1))
                        ) {
                            LazyColumn {
                                items(filteredOptions, key = { it.first }) { (stId, name, count) ->
                                    val checked = stId in draftQuery.selectedStudentIds
                                    FilterCheckRow(
                                        title = name,
                                        count = count,
                                        checked = checked,
                                        accentColor = accentColor,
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
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Surface(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 210.dp),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (isDarkTheme) Color(0x4064748B) else Color(0xFFCBD5E1))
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
                                        accentColor = accentColor,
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
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            DatePresetFilter.entries.forEach { preset ->
                                val selected = draftQuery.startDateFilter == preset
                                Surface(
                                    onClick = { draftQuery = draftQuery.copy(startDateFilter = preset) },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (selected) accentColor.copy(alpha = if (isDarkTheme) 0.28f else 0.12f) else Color.Transparent,
                                    border = BorderStroke(1.dp, if (selected) accentColor else BirizBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = preset.label,
                                            fontSize = 12.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) accentColor else primaryText
                                        )
                                        if (selected) {
                                            Icon(Icons.Default.Check, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    MovementSortColumn.END_DATE -> {
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            EndDateFilterMode.entries.forEach { mode ->
                                val selected = draftQuery.endDateFilter == mode
                                Surface(
                                    onClick = { draftQuery = draftQuery.copy(endDateFilter = mode) },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (selected) accentColor.copy(alpha = if (isDarkTheme) 0.28f else 0.12f) else Color.Transparent,
                                    border = BorderStroke(1.dp, if (selected) accentColor else BirizBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = mode.label,
                                            fontSize = 12.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) accentColor else primaryText
                                        )
                                        if (selected) {
                                            Icon(Icons.Default.Check, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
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
            Button(
                onClick = { onApply(draftQuery) },
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accentColor)
            ) {
                Text("Uygula", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("İptal") }
        }
    )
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
            .background(if (checked) accentColor.copy(alpha = if (isDarkTheme) 0.22f else 0.10f) else Color.Transparent)
            .clickable { onToggle() }
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(17.dp)
                .background(if (checked) accentColor else Color.Transparent, RoundedCornerShape(4.dp))
                .border(1.3.dp, if (checked) accentColor else Color(0xFF94A3B8), RoundedCornerShape(4.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(11.dp))
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 11.5.sp, fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium, color = primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, fontSize = 10.sp, color = secondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Text(
            text = "$count",
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = secondaryText
        )
    }
    HorizontalDivider(thickness = 0.5.dp, color = if (isDarkTheme) Color(0x2064748B) else Color(0xFFE2E8F0))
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
    val primaryText = if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
    val accentColor = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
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

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("daily_reading_pace_chart_card"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isDarkTheme) BirizDarkCardGlass else Color.White
        ),
        border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Başlık & Kaydırma İpucu
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "📈 Günlük Ortalama Okuma Grafiği",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = primaryText
                    )
                    Text(
                        text = if (selectedStudentObj != null) {
                            "${selectedStudentObj.fullName} • Günlük sayfa temposu"
                        } else {
                            "Tüm Sınıf • Aktif okuyucu başına günlük ortalama sayfa"
                        },
                        fontSize = 10.5.sp,
                        color = secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isDarkTheme) Color(0x30334E68) else Color(0xFFF1F5F9)
                ) {
                    Text(
                        text = "← Geçmişe kaydır",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            // Olağan Dışı Yüksek Günlük Yoğunluk Tespiti (Nazik Öğretmen Takip Şeridi)
            if (highPaceAlerts.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isDarkTheme) Color(0x28DC2626) else Color(0xFFFFF7ED),
                    border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = Color(0xFFD97706),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Yüksek günlük yoğunluk (≥$anomalyThreshold syf/gün) — incelemek için dokunun:",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF9A3412)
                            )
                        }
                        Spacer(modifier = Modifier.height(5.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            highPaceAlerts.forEach { alert ->
                                val isSelectedAlert = selectedStudentId == alert.studentId
                                Surface(
                                    onClick = { onSelectStudent(alert.studentId) },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isSelectedAlert) BirizError else if (isDarkTheme) Color(0x35DC2626) else Color(0xFFFEE2E2),
                                    border = BorderStroke(0.9.dp, BirizError.copy(alpha = 0.65f))
                                ) {
                                    Text(
                                        text = "${alert.studentName} • ${alert.peakPagesPerDay} s/g (${alert.peakDateDisplay})",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelectedAlert) Color.White else (if (isDarkTheme) Color(0xFFFCA5A5) else Color(0xFFB91C1C)),
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // KAYDIRILABİLİR GÜNLÜK SÜTUN GRAFİĞİ (Sağ kenar her zaman BUGÜN; sola doğru 90 gün geriye gider)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = if (isDarkTheme) Color(0x1E0F172A) else Color(0xFFF8FAFC),
                        shape = RoundedCornerShape(10.dp)
                    )
                    .border(
                        width = 0.8.dp,
                        color = if (isDarkTheme) Color(0x3564748B) else Color(0xFFE2E8F0),
                        shape = RoundedCornerShape(10.dp)
                    )
                    .padding(vertical = 8.dp, horizontal = 6.dp)
            ) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    reverseLayout = true, // 0. eleman (Bugün) sağ kenarda sabit başlar, sağa kaydırarak geçmişe gidilir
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
                                .width(42.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    when {
                                        isSelected -> accentColor.copy(alpha = if (isDarkTheme) 0.22f else 0.12f)
                                        point.isToday -> accentColor.copy(alpha = if (isDarkTheme) 0.10f else 0.05f)
                                        else -> Color.Transparent
                                    }
                                )
                                .clickable { selectedDateKey = point.dateKey }
                                .padding(vertical = 4.dp, horizontal = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // Sayfa değeri etiketi
                            Text(
                                text = if (point.avgPagesPerDay > 0) "${point.avgPagesPerDay}" else "·",
                                fontSize = 9.5.sp,
                                fontWeight = if (point.isAnomaly || isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = when {
                                    point.isAnomaly -> BirizError
                                    point.avgPagesPerDay > 0 -> primaryText
                                    else -> secondaryText.copy(alpha = 0.45f)
                                },
                                maxLines = 1
                            )

                            Spacer(modifier = Modifier.height(3.dp))

                            // Sütun alanı (sabit 100.dp yükseklik, tabandan yukarı yükselir)
                            Box(
                                modifier = Modifier
                                    .height(100.dp)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                if (point.avgPagesPerDay > 0) {
                                    val barBrush = when {
                                        point.isAnomaly -> Brush.verticalGradient(
                                            listOf(Color(0xFFEF4444), Color(0xFFF59E0B))
                                        )
                                        point.isToday -> Brush.verticalGradient(
                                            listOf(BirizTurquoise, BirizNavyPrimary)
                                        )
                                        else -> Brush.verticalGradient(
                                            listOf(
                                                accentColor.copy(alpha = 0.92f),
                                                accentColor.copy(alpha = 0.55f)
                                            )
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .width(22.dp)
                                            .height(barHeightDp)
                                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                            .background(barBrush)
                                            .then(
                                                if (isSelected) {
                                                    Modifier.border(
                                                        1.2.dp,
                                                        if (point.isAnomaly) BirizError else accentColor,
                                                        RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)
                                                    )
                                                } else Modifier
                                            )
                                    )
                                } else {
                                    // Okuma olmayan günler için ince taban çizgisi
                                    Box(
                                        modifier = Modifier
                                            .width(16.dp)
                                            .height(3.dp)
                                            .clip(CircleShape)
                                            .background(if (isDarkTheme) Color(0x3564748B) else Color(0xFFCBD5E1))
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            // Tarih Etiketi ("Bugün" veya "5 Ara")
                            Text(
                                text = if (point.isToday) "Bugün" else "${point.dayOfMonth} ${point.shortMonth}",
                                fontSize = 9.sp,
                                fontWeight = if (point.isToday || isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                color = if (point.isToday || isSelected) accentColor else primaryText,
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

            // SEÇİLİ GÜN DETAY ÖZETİ
            if (selectedPoint != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selectedPoint.isAnomaly) {
                        if (isDarkTheme) Color(0x28DC2626) else Color(0xFFFEF2F2)
                    } else {
                        if (isDarkTheme) Color(0x25334E68) else Color(0xFFF1F5F9)
                    },
                    border = BorderStroke(
                        0.9.dp,
                        if (selectedPoint.isAnomaly) BirizError.copy(alpha = 0.6f) else (if (isDarkTheme) Color(0x4064748B) else BirizBorder)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (selectedPoint.isToday) "Bugün • ${selectedPoint.fullDisplayDate}" else selectedPoint.fullDisplayDate,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = primaryText,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (selectedPoint.isAnomaly) BirizError else accentColor
                            ) {
                                Text(
                                    text = "${selectedPoint.avgPagesPerDay} syf/gün",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(3.dp))
                        if (selectedPoint.avgPagesPerDay == 0) {
                            Text(
                                text = "Bu günde tamamlanmış okuma kaydı bulunmuyor.",
                                fontSize = 10.5.sp,
                                color = secondaryText
                            )
                        } else {
                            val summaryLine = if (selectedStudentId == null) {
                                "${selectedPoint.activeReaderCount} öğrenci okuma yaptı • Günlük toplam ~${selectedPoint.totalPagesOnDay} sayfa"
                            } else {
                                val booksText = selectedPoint.contributingBooks.take(3).joinToString(", ")
                                "Okunan kitaplar: $booksText"
                            }
                            Text(
                                text = summaryLine,
                                fontSize = 10.5.sp,
                                color = secondaryText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (selectedPoint.isAnomaly) {
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "⚠️ Günlük ortalama $anomalyThreshold sayfanın üzerinde. Öğrenciyle okuma temposunu nazikçe gözden geçirebilirsiniz.",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isDarkTheme) Color(0xFFFCA5A5) else Color(0xFFB91C1C),
                                    lineHeight = 14.sp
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
