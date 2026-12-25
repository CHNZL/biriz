package com.example.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.TableRows
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import com.example.data.model.Book
import com.example.data.model.ReadingRecord
import com.example.data.model.Student
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class StudentCurrentReadingState {
    READING,
    FINISHED,
    NO_RECORD
}

data class StudentCurrentReadingStatusRow(
    val student: Student,
    val state: StudentCurrentReadingState,
    val bookName: String,
    val bookRegistrationNo: Int? = null,
    val pageCount: Int = 0,
    val startDate: Long? = null,
    val endDate: Long? = null,
    val elapsedDays: Int = 0,
    val extraActiveBooksCount: Int = 0,
    val activeSourceBook: Book? = null
) {
    val statusBadgeLabel: String
        get() = when (state) {
            StudentCurrentReadingState.READING -> "Okuyor"
            StudentCurrentReadingState.FINISHED -> "Bitti"
            StudentCurrentReadingState.NO_RECORD -> "Kayıt Yok"
        }

    val durationPhrase: String
        get() = LibraryCurrentReadingStatusHelper.formatDurationPhrase(state, elapsedDays)
}

object LibraryCurrentReadingStatusHelper {

    const val LONG_READING_WARNING_DAYS = 14
    const val LONG_IDLE_AFTER_FINISH_DAYS = 7

    /**
     * Takvim günü bazında iki zaman damgası arasındaki tam gün farkını hesaplar (gece yarısı geçişleri doğru sayılır).
     */
    fun calendarDaysBetween(fromMillis: Long, toMillis: Long): Int {
        if (fromMillis <= 0L || toMillis <= 0L || toMillis <= fromMillis) return 0
        val startCal = Calendar.getInstance().apply {
            timeInMillis = fromMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endCal = Calendar.getInstance().apply {
            timeInMillis = toMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val diffMs = endCal.timeInMillis - startCal.timeInMillis
        if (diffMs <= 0L) return 0
        return ((diffMs + 43_200_000L) / 86_400_000L).toInt().coerceAtLeast(0)
    }

    fun formatDurationPhrase(state: StudentCurrentReadingState, elapsedDays: Int): String {
        val safeDays = elapsedDays.coerceAtLeast(0)
        return when (state) {
            StudentCurrentReadingState.READING -> when (safeDays) {
                0 -> "Bugün başladı"
                else -> "$safeDays gündür okuyor"
            }
            StudentCurrentReadingState.FINISHED -> when (safeDays) {
                0 -> "Bugün bitti"
                else -> "$safeDays gün önce bitti"
            }
            StudentCurrentReadingState.NO_RECORD -> "Henüz kitap kaydı yok"
        }
    }

    /**
     * Her öğrenci için her zaman EN SON KİTABI (önce aktif okunan en güncel kitap,
     * yoksa en son bitirilen okuma kaydı) çözümler ve varsayılan olarak öğrenci numarasına göre sıralar.
     */
    fun buildStudentReadingStatuses(
        students: List<Student>,
        books: List<Book>,
        records: List<ReadingRecord>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<StudentCurrentReadingStatusRow> {
        // Öğrenci bazlı aktif ödünç kitapları topla (yeni activeAssignments + eski tekli alanlar)
        data class ActiveEntry(val book: Book, val assignmentDate: Long)

        val activeByStudentId = HashMap<String, MutableList<ActiveEntry>>()
        books.forEach { book ->
            if (book.activeAssignments.isNotEmpty()) {
                book.activeAssignments.forEach { assign ->
                    val sid = assign.studentId.trim()
                    if (sid.isNotBlank()) {
                        activeByStudentId.getOrPut(sid) { mutableListOf() }
                            .add(ActiveEntry(book, assign.assignmentDate))
                    }
                }
            } else if (book.status.equals("Okunuyor", ignoreCase = true) && !book.currentStudentId.isNullOrBlank()) {
                val sid = book.currentStudentId.trim()
                val assignDate = book.assignmentDate ?: book.updatedAt
                activeByStudentId.getOrPut(sid) { mutableListOf() }
                    .add(ActiveEntry(book, assignDate))
            }
        }

        // Öğrenci bazlı bitmiş okuma kayıtları (en son biten ilk sırada olacak şekilde)
        val latestRecordByStudentId = HashMap<String, ReadingRecord>()
        val latestRecordByStudentNumber = HashMap<String, ReadingRecord>()
        records.forEach { rec ->
            val sid = rec.studentId.trim()
            if (sid.isNotBlank()) {
                val prev = latestRecordByStudentId[sid]
                if (prev == null || isRecordNewer(rec, prev)) {
                    latestRecordByStudentId[sid] = rec
                }
            }
            val sNo = rec.studentNumber.trim()
            if (sNo.isNotBlank()) {
                val prevByNo = latestRecordByStudentNumber[sNo]
                if (prevByNo == null || isRecordNewer(rec, prevByNo)) {
                    latestRecordByStudentNumber[sNo] = rec
                }
            }
        }

        val sortedStudents = students.sortedWith(
            compareBy<Student>(
                { it.studentNumber.trim().toIntOrNull() ?: Int.MAX_VALUE },
                { it.studentNumber.trim() },
                { it.fullName.lowercase(Locale("tr", "TR")) }
            )
        )

        return sortedStudents.map { student ->
            val sid = student.id.trim()
            val activeList = activeByStudentId[sid]
                ?.sortedWith(compareByDescending<ActiveEntry> { it.assignmentDate }.thenByDescending { it.book.updatedAt })
                .orEmpty()

            if (activeList.isNotEmpty()) {
                val latestActive = activeList.first()
                val days = calendarDaysBetween(latestActive.assignmentDate, nowMillis)
                StudentCurrentReadingStatusRow(
                    student = student,
                    state = StudentCurrentReadingState.READING,
                    bookName = latestActive.book.name,
                    bookRegistrationNo = latestActive.book.registrationNo.takeIf { it > 0 },
                    pageCount = latestActive.book.pageCount,
                    startDate = latestActive.assignmentDate,
                    endDate = null,
                    elapsedDays = days,
                    extraActiveBooksCount = (activeList.size - 1).coerceAtLeast(0),
                    activeSourceBook = latestActive.book
                )
            } else {
                val latestFinished = latestRecordByStudentId[sid]
                    ?: student.studentNumber.trim().takeIf { it.isNotBlank() }?.let { latestRecordByStudentNumber[it] }

                if (latestFinished != null) {
                    val effectiveEnd = latestFinished.endDate.takeIf { it > 0L } ?: latestFinished.createdAt
                    val effectiveStart = latestFinished.startDate.takeIf { it > 0L } ?: effectiveEnd
                    val days = calendarDaysBetween(effectiveEnd, nowMillis)
                    StudentCurrentReadingStatusRow(
                        student = student,
                        state = StudentCurrentReadingState.FINISHED,
                        bookName = latestFinished.bookName,
                        pageCount = latestFinished.pageCount,
                        startDate = effectiveStart,
                        endDate = effectiveEnd,
                        elapsedDays = days
                    )
                } else {
                    StudentCurrentReadingStatusRow(
                        student = student,
                        state = StudentCurrentReadingState.NO_RECORD,
                        bookName = "Henüz kitap kaydı yok",
                        startDate = null,
                        endDate = null,
                        elapsedDays = 0
                    )
                }
            }
        }
    }

    private fun isRecordNewer(candidate: ReadingRecord, current: ReadingRecord): Boolean {
        if (candidate.endDate != current.endDate) return candidate.endDate > current.endDate
        if (candidate.startDate != current.startDate) return candidate.startDate > current.startDate
        return candidate.createdAt > current.createdAt
    }
}

private enum class CurrentReadingFilter(val label: String) {
    ALL("Tümü"),
    READING("Okuyor"),
    FINISHED("Bitti"),
    NO_RECORD("Kayıt Yok")
}

private enum class CurrentReadingSort(val label: String) {
    STUDENT_NO("No Sırası"),
    DURATION_DESC("Süreye Göre")
}

@Composable
fun LibraryCurrentReadingStatusView(
    books: List<Book>,
    records: List<ReadingRecord>,
    students: List<Student>,
    isDarkTheme: Boolean,
    onReturnBook: (Book) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(CurrentReadingFilter.ALL) }
    var sortMode by remember { mutableStateOf(CurrentReadingSort.STUDENT_NO) }
    var isTableView by remember { mutableStateOf(false) }

    val dateFormatter = remember { SimpleDateFormat("dd.MM.yyyy", Locale("tr", "TR")) }
    val allRows = remember(students, books, records) {
        LibraryCurrentReadingStatusHelper.buildStudentReadingStatuses(
            students = students,
            books = books,
            records = records
        )
    }

    val readingCount = remember(allRows) { allRows.count { it.state == StudentCurrentReadingState.READING } }
    val finishedCount = remember(allRows) { allRows.count { it.state == StudentCurrentReadingState.FINISHED } }
    val noRecordCount = remember(allRows) { allRows.count { it.state == StudentCurrentReadingState.NO_RECORD } }

    val filteredRows = remember(allRows, searchQuery, activeFilter, sortMode) {
        val q = searchQuery.trim().lowercase(Locale("tr", "TR"))
        val filtered = allRows.filter { row ->
            val matchesFilter = when (activeFilter) {
                CurrentReadingFilter.ALL -> true
                CurrentReadingFilter.READING -> row.state == StudentCurrentReadingState.READING
                CurrentReadingFilter.FINISHED -> row.state == StudentCurrentReadingState.FINISHED
                CurrentReadingFilter.NO_RECORD -> row.state == StudentCurrentReadingState.NO_RECORD
            }
            val matchesQuery = q.isEmpty() ||
                row.student.fullName.lowercase(Locale("tr", "TR")).contains(q) ||
                row.student.studentNumber.lowercase(Locale("tr", "TR")).contains(q) ||
                row.bookName.lowercase(Locale("tr", "TR")).contains(q)
            matchesFilter && matchesQuery
        }
        when (sortMode) {
            CurrentReadingSort.STUDENT_NO -> filtered
            CurrentReadingSort.DURATION_DESC -> filtered.sortedWith(
                compareByDescending<StudentCurrentReadingStatusRow> {
                    if (it.state == StudentCurrentReadingState.NO_RECORD) -1 else it.elapsedDays
                }.thenBy { it.student.studentNumber.trim().toIntOrNull() ?: Int.MAX_VALUE }
            )
        }
    }

    val cardBg = CommDesignTokens.cardSurface(isDarkTheme)
    val cardBorder = CommDesignTokens.cardBorder(isDarkTheme)
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)
    val mutedText = CommDesignTokens.mutedText(isDarkTheme)
    val brandAccent = if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanTeal

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("library_current_reading_status_view")
    ) {
        // Canlı Ocean-Teal Hero Özet Kartı + 3 Etkileşimli KPI
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            shape = RoundedCornerShape(20.dp),
            color = Color.Transparent,
            shadowElevation = if (isDarkTheme) 0.dp else 4.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CommDesignTokens.heroGradient(isDarkTheme))
                    .drawBehind {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.08f),
                            radius = size.height * 0.72f,
                            center = Offset(size.width * 0.92f, size.height * 0.14f)
                        )
                        drawCircle(
                            color = CommDesignTokens.TurquoiseGlow.copy(alpha = 0.09f),
                            radius = size.height * 0.52f,
                            center = Offset(size.width * 0.10f, size.height * 0.96f)
                        )
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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
                            shape = RoundedCornerShape(13.dp),
                            color = Color.White.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                    contentDescription = "Güncel Kitap Okuma Durumları",
                                    tint = Color.White,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "Okuma Durumları",
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${students.size} öğrenci • en son kitap",
                                fontSize = 11.5.sp,
                                color = Color.White.copy(alpha = 0.82f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Kart / Tablo Görünüm Geçişi (48.dp dokunma alanı)
                    CommIconActionButton(
                        icon = if (isTableView) Icons.Default.GridView else Icons.Default.TableRows,
                        contentDescription = if (isTableView) "Kart görünümüne geç" else "Tablo görünümüne geç",
                        onClick = { isTableView = !isTableView },
                        tint = Color.White,
                        containerColor = Color.White.copy(alpha = 0.18f),
                        borderColor = Color.White.copy(alpha = 0.28f),
                        modifier = Modifier.testTag("toggle_reading_status_view_mode")
                    )
                }

                // 3'lü Etkileşimli KPI Hapları
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReadingStatusMetricPill(
                        label = "Okuyor",
                        count = readingCount,
                        accent = Color(0xFF34D399),
                        selected = activeFilter == CurrentReadingFilter.READING,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("metric_pill_reading"),
                        onClick = {
                            activeFilter = if (activeFilter == CurrentReadingFilter.READING) {
                                CurrentReadingFilter.ALL
                            } else {
                                CurrentReadingFilter.READING
                            }
                        }
                    )
                    ReadingStatusMetricPill(
                        label = "Bitti",
                        count = finishedCount,
                        accent = Color(0xFF60A5FA),
                        selected = activeFilter == CurrentReadingFilter.FINISHED,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("metric_pill_finished"),
                        onClick = {
                            activeFilter = if (activeFilter == CurrentReadingFilter.FINISHED) {
                                CurrentReadingFilter.ALL
                            } else {
                                CurrentReadingFilter.FINISHED
                            }
                        }
                    )
                    ReadingStatusMetricPill(
                        label = "Kayıt Yok",
                        count = noRecordCount,
                        accent = Color(0xFFCBD5E1),
                        selected = activeFilter == CurrentReadingFilter.NO_RECORD,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("metric_pill_no_record"),
                        onClick = {
                            activeFilter = if (activeFilter == CurrentReadingFilter.NO_RECORD) {
                                CurrentReadingFilter.ALL
                            } else {
                                CurrentReadingFilter.NO_RECORD
                            }
                        }
                    )
                }
            }
        }

        // Arama + Sıralama Çubuğu
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        text = "Öğrenci no, ad veya kitap...",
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
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = "Aramayı temizle",
                                tint = secondaryText,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = brandAccent,
                    unfocusedBorderColor = cardBorder,
                    focusedContainerColor = cardBg,
                    unfocusedContainerColor = cardBg,
                    focusedTextColor = primaryText,
                    unfocusedTextColor = primaryText
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("reading_status_search_input")
            )

            val isDurationSort = sortMode == CurrentReadingSort.DURATION_DESC
            Surface(
                onClick = {
                    sortMode = if (sortMode == CurrentReadingSort.STUDENT_NO) {
                        CurrentReadingSort.DURATION_DESC
                    } else {
                        CurrentReadingSort.STUDENT_NO
                    }
                },
                shape = RoundedCornerShape(14.dp),
                color = if (isDurationSort) brandAccent.copy(alpha = if (isDarkTheme) 0.24f else 0.12f) else cardBg,
                border = BorderStroke(
                    width = if (isDurationSort) 1.3.dp else 1.dp,
                    color = if (isDurationSort) brandAccent else cardBorder
                ),
                modifier = Modifier
                    .heightIn(min = 52.dp)
                    .testTag("reading_status_sort_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Sort,
                        contentDescription = "Sıralamayı değiştir",
                        tint = if (isDurationSort) brandAccent else secondaryText,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = sortMode.label,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDurationSort) brandAccent else primaryText
                    )
                }
            }
        }

        // Canlı CommFilterPill Durum Şeridi
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CurrentReadingFilter.entries.forEach { filter ->
                val chipCount = when (filter) {
                    CurrentReadingFilter.ALL -> allRows.size
                    CurrentReadingFilter.READING -> readingCount
                    CurrentReadingFilter.FINISHED -> finishedCount
                    CurrentReadingFilter.NO_RECORD -> noRecordCount
                }
                val pillAccent = when (filter) {
                    CurrentReadingFilter.ALL -> brandAccent
                    CurrentReadingFilter.READING -> CommDesignTokens.Emerald
                    CurrentReadingFilter.FINISHED -> CommDesignTokens.Sky
                    CurrentReadingFilter.NO_RECORD -> Color(0xFF64748B)
                }
                CommFilterPill(
                    label = filter.label,
                    selected = activeFilter == filter,
                    isDark = isDarkTheme,
                    accentColor = pillAccent,
                    count = chipCount,
                    onClick = { activeFilter = filter },
                    modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}")
                )
            }
        }

        if (filteredRows.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(28.dp),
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
                                    imageVector = Icons.Default.MenuBook,
                                    contentDescription = null,
                                    tint = brandAccent,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                        Text(
                            text = if (students.isEmpty()) {
                                "Sınıfta öğrenci kaydı yok"
                            } else {
                                "Eşleşen öğrenci bulunamadı"
                            },
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryText,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else if (isTableView) {
            CurrentReadingStatusTable(
                rows = filteredRows,
                dateFormatter = dateFormatter,
                isDarkTheme = isDarkTheme,
                onReturnBook = onReturnBook
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredRows, key = { it.student.id }) { row ->
                    CurrentReadingStatusCard(
                        row = row,
                        dateFormatter = dateFormatter,
                        isDarkTheme = isDarkTheme,
                        onReturnBook = onReturnBook
                    )
                }
            }
        }
    }
}

@Composable
private fun ReadingStatusMetricPill(
    label: String,
    count: Int,
    accent: Color,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) Color.White.copy(alpha = 0.26f) else Color.White.copy(alpha = 0.12f),
        border = BorderStroke(
            width = if (selected) 1.6.dp else 1.dp,
            color = if (selected) accent else Color.White.copy(alpha = 0.22f)
        ),
        modifier = modifier.heightIn(min = 54.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Text(
                    text = count.toString(),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White
                )
            }
            Text(
                text = label,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = 0.88f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CurrentReadingStatusCard(
    row: StudentCurrentReadingStatusRow,
    dateFormatter: SimpleDateFormat,
    isDarkTheme: Boolean,
    onReturnBook: (Book) -> Unit
) {
    val cardBg = CommDesignTokens.cardSurface(isDarkTheme)
    val cardBorder = CommDesignTokens.cardBorder(isDarkTheme)
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)
    val mutedText = CommDesignTokens.mutedText(isDarkTheme)
    val subtleBg = CommDesignTokens.subtleSurface(isDarkTheme)

    val isLongReading = row.state == StudentCurrentReadingState.READING &&
        row.elapsedDays >= LibraryCurrentReadingStatusHelper.LONG_READING_WARNING_DAYS
    val isLongIdle = row.state == StudentCurrentReadingState.FINISHED &&
        row.elapsedDays >= LibraryCurrentReadingStatusHelper.LONG_IDLE_AFTER_FINISH_DAYS

    val statusColor = when {
        row.state == StudentCurrentReadingState.READING && isLongReading -> CommDesignTokens.CoralAmber
        row.state == StudentCurrentReadingState.READING -> CommDesignTokens.Emerald
        row.state == StudentCurrentReadingState.FINISHED && isLongIdle -> CommDesignTokens.Amber
        row.state == StudentCurrentReadingState.FINISHED -> CommDesignTokens.Sky
        else -> Color(0xFF64748B)
    }

    val startText = row.startDate?.let { dateFormatter.format(Date(it)) } ?: "—"
    val endText = when (row.state) {
        StudentCurrentReadingState.READING -> "Devam ediyor"
        StudentCurrentReadingState.FINISHED -> row.endDate?.let { dateFormatter.format(Date(it)) } ?: "—"
        StudentCurrentReadingState.NO_RECORD -> "—"
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .testTag("student_reading_status_card_${row.student.studentNumber}"),
        shape = RoundedCornerShape(18.dp),
        color = cardBg,
        border = BorderStroke(
            width = if (isLongReading || isLongIdle) 1.3.dp else 1.dp,
            color = if (isLongReading || isLongIdle) statusColor.copy(alpha = 0.50f) else cardBorder
        ),
        shadowElevation = if (isDarkTheme) 0.dp else 2.dp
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
                    .background(statusColor)
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(13.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                // 1. Satır: Öğrenci No + Adı + Durum Rozeti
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
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(statusColor.copy(alpha = if (isDarkTheme) 0.22f else 0.13f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = row.student.studentNumber.ifBlank { "-" },
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Black,
                                color = statusColor,
                                maxLines = 1
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = row.student.fullName,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (row.state == StudentCurrentReadingState.FINISHED) {
                                        Icons.Default.CheckCircle
                                    } else {
                                        Icons.Default.Schedule
                                    },
                                    contentDescription = null,
                                    tint = statusColor,
                                    modifier = Modifier.size(12.5.dp)
                                )
                                Text(
                                    text = row.durationPhrase,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = statusColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = statusColor.copy(alpha = if (isDarkTheme) 0.24f else 0.13f),
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.36f))
                    ) {
                        Text(
                            text = row.statusBadgeLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                // 2. Satır: Son Kitap Paneli
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(13.dp))
                        .background(subtleBg)
                        .padding(horizontal = 11.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MenuBook,
                            contentDescription = null,
                            tint = if (row.state == StudentCurrentReadingState.NO_RECORD) mutedText else CommDesignTokens.Turquoise,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = row.bookName,
                                fontSize = 13.sp,
                                fontWeight = if (row.state == StudentCurrentReadingState.NO_RECORD) FontWeight.Normal else FontWeight.Bold,
                                color = if (row.state == StudentCurrentReadingState.NO_RECORD) mutedText else primaryText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            val metaParts = buildList {
                                row.bookRegistrationNo?.let { add("#$it") }
                                if (row.pageCount > 0) add("${row.pageCount} syf")
                                if (row.extraActiveBooksCount > 0) add("+${row.extraActiveBooksCount} kitap")
                            }
                            if (metaParts.isNotEmpty()) {
                                Text(
                                    text = metaParts.joinToString(" • "),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = secondaryText
                                )
                            }
                        }
                    }

                    if (row.state == StudentCurrentReadingState.READING && row.activeSourceBook != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            onClick = { onReturnBook(row.activeSourceBook) },
                            shape = RoundedCornerShape(11.dp),
                            color = CommDesignTokens.Emerald,
                            shadowElevation = if (isDarkTheme) 0.dp else 2.dp,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Kitabı bitir",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Bitir",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                // 3. Satır: Başlama & Bitiş Tarihleri
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = mutedText,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Başlama",
                            fontSize = 11.sp,
                            color = mutedText
                        )
                        Text(
                            text = startText,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryText
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "Bitiş",
                            fontSize = 11.sp,
                            color = mutedText
                        )
                        Text(
                            text = endText,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (row.state == StudentCurrentReadingState.READING) statusColor else primaryText
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CurrentReadingStatusTable(
    rows: List<StudentCurrentReadingStatusRow>,
    dateFormatter: SimpleDateFormat,
    isDarkTheme: Boolean,
    onReturnBook: (Book) -> Unit
) {
    val hScroll = rememberScrollState()
    val cardBg = CommDesignTokens.cardSurface(isDarkTheme)
    val cardBorder = CommDesignTokens.cardBorder(isDarkTheme)
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)
    val mutedText = CommDesignTokens.mutedText(isDarkTheme)

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 14.dp),
        shape = RoundedCornerShape(18.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        shadowElevation = if (isDarkTheme) 0.dp else 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .horizontalScroll(hScroll)
        ) {
            // Canlı Ocean-Navy Degrade Tablo Başlığı
            Row(
                modifier = Modifier
                    .background(CommDesignTokens.heroGradient(isDarkTheme))
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("No", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, modifier = Modifier.width(44.dp))
                Text("Öğrenci Adı", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, modifier = Modifier.width(152.dp))
                Text("Durumu", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, modifier = Modifier.width(142.dp))
                Text("Son Kitap Adı", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, modifier = Modifier.width(176.dp))
                Text("Başlama", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, modifier = Modifier.width(86.dp))
                Text("Bitiş", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, modifier = Modifier.width(92.dp))
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 18.dp)
            ) {
                items(rows, key = { it.student.id }) { row ->
                    val statusColor = when {
                        row.state == StudentCurrentReadingState.READING &&
                            row.elapsedDays >= LibraryCurrentReadingStatusHelper.LONG_READING_WARNING_DAYS -> CommDesignTokens.CoralAmber
                        row.state == StudentCurrentReadingState.READING -> CommDesignTokens.Emerald
                        row.state == StudentCurrentReadingState.FINISHED &&
                            row.elapsedDays >= LibraryCurrentReadingStatusHelper.LONG_IDLE_AFTER_FINISH_DAYS -> CommDesignTokens.Amber
                        row.state == StudentCurrentReadingState.FINISHED -> CommDesignTokens.Sky
                        else -> mutedText
                    }
                    val startText = row.startDate?.let { dateFormatter.format(Date(it)) } ?: "—"
                    val endText = when (row.state) {
                        StudentCurrentReadingState.READING -> "Devam ediyor"
                        StudentCurrentReadingState.FINISHED -> row.endDate?.let { dateFormatter.format(Date(it)) } ?: "—"
                        StudentCurrentReadingState.NO_RECORD -> "—"
                    }

                    Row(
                        modifier = Modifier
                            .heightIn(min = 50.dp)
                            .then(
                                if (row.activeSourceBook != null) {
                                    Modifier.clickable { onReturnBook(row.activeSourceBook) }
                                } else {
                                    Modifier
                                }
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = row.student.studentNumber.ifBlank { "-" },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = statusColor,
                            modifier = Modifier.width(44.dp)
                        )
                        Text(
                            text = row.student.fullName,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.width(152.dp).padding(end = 6.dp)
                        )
                        Column(modifier = Modifier.width(142.dp).padding(end = 6.dp)) {
                            Text(
                                text = row.statusBadgeLabel,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = statusColor
                            )
                            Text(
                                text = row.durationPhrase,
                                fontSize = 10.5.sp,
                                color = statusColor.copy(alpha = 0.88f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = row.bookName,
                            fontSize = 12.sp,
                            fontWeight = if (row.state == StudentCurrentReadingState.NO_RECORD) FontWeight.Normal else FontWeight.SemiBold,
                            color = if (row.state == StudentCurrentReadingState.NO_RECORD) mutedText else primaryText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.width(176.dp).padding(end = 6.dp)
                        )
                        Text(
                            text = startText,
                            fontSize = 11.5.sp,
                            color = secondaryText,
                            modifier = Modifier.width(86.dp)
                        )
                        Text(
                            text = endText,
                            fontSize = 11.5.sp,
                            fontWeight = if (row.state == StudentCurrentReadingState.READING) FontWeight.Bold else FontWeight.Normal,
                            color = if (row.state == StudentCurrentReadingState.READING) statusColor else secondaryText,
                            modifier = Modifier.width(92.dp)
                        )
                    }
                    HorizontalDivider(color = cardBorder.copy(alpha = 0.55f))
                }
            }
        }
    }
}
