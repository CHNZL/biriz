package com.example.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.runtime.Composable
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
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizBorder
import com.example.ui.theme.BirizDarkCardBorder
import com.example.ui.theme.BirizDarkCardGlass
import com.example.ui.theme.BirizDarkTextMuted
import com.example.ui.theme.BirizDarkTextPrimary
import com.example.ui.theme.BirizDarkTextSecondary
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizSuccess
import com.example.ui.theme.BirizTextPrimary
import com.example.ui.theme.BirizTextSecondary
import com.example.ui.theme.BirizTurquoise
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

    val cardBg = if (isDarkTheme) BirizDarkCardGlass else Color.White
    val cardBorder = if (isDarkTheme) BirizDarkCardBorder else BirizBorder
    val primaryText = if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
    val mutedText = if (isDarkTheme) BirizDarkTextMuted else Color(0xFF94A3B8)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("library_current_reading_status_view")
    ) {
        // Üst Özet Başlık Kartı + Etkileşimli KPI Hapları
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            shape = RoundedCornerShape(18.dp),
            color = cardBg,
            border = BorderStroke(1.dp, cardBorder),
            shadowElevation = if (isDarkTheme) 0.dp else 2.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            colors = if (isDarkTheme) {
                                listOf(Color(0xFF0F2342), Color(0xFF0D2E3A))
                            } else {
                                listOf(Color(0xFFF0F9FF), Color(0xFFECFDF5))
                            }
                        )
                    )
                    .padding(14.dp),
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
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(BirizTurquoise.copy(alpha = if (isDarkTheme) 0.22f else 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                contentDescription = "Güncel Kitap Okuma Durumları",
                                tint = BirizTurquoise,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Güncel Kitap Okuma Durumları",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Her öğrencinin en son kitabı • ${students.size} öğrenci",
                                fontSize = 11.5.sp,
                                color = secondaryText
                            )
                        }
                    }

                    // Kart / Tablo Görünüm Geçişi
                    Surface(
                        onClick = { isTableView = !isTableView },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isDarkTheme) Color.White.copy(alpha = 0.08f) else Color.White,
                        border = BorderStroke(1.dp, cardBorder),
                        modifier = Modifier.testTag("toggle_reading_status_view_mode")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (isTableView) Icons.Default.GridView else Icons.Default.TableRows,
                                contentDescription = if (isTableView) "Kart görünümüne geç" else "Tablo görünümüne geç",
                                tint = BirizTurquoise,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isTableView) "Kart" else "Tablo",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = primaryText
                            )
                        }
                    }
                }

                // 3'lü Etkileşimli Durum Özeti
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReadingStatusMetricPill(
                        label = "Okuyor",
                        count = readingCount,
                        accent = BirizSuccess,
                        selected = activeFilter == CurrentReadingFilter.READING,
                        isDarkTheme = isDarkTheme,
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
                        accent = Color(0xFF2563EB),
                        selected = activeFilter == CurrentReadingFilter.FINISHED,
                        isDarkTheme = isDarkTheme,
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
                        accent = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B),
                        selected = activeFilter == CurrentReadingFilter.NO_RECORD,
                        isDarkTheme = isDarkTheme,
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

        // Arama + Sıralama + Durum Filtreleri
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
                        text = "Öğrenci no, ad veya kitap ara...",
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
                        tint = secondaryText,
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
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = BirizTurquoise,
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

            Surface(
                onClick = {
                    sortMode = if (sortMode == CurrentReadingSort.STUDENT_NO) {
                        CurrentReadingSort.DURATION_DESC
                    } else {
                        CurrentReadingSort.STUDENT_NO
                    }
                },
                shape = RoundedCornerShape(12.dp),
                color = cardBg,
                border = BorderStroke(
                    1.dp,
                    if (sortMode == CurrentReadingSort.DURATION_DESC) BirizTurquoise else cardBorder
                ),
                modifier = Modifier
                    .height(52.dp)
                    .testTag("reading_status_sort_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Sort,
                        contentDescription = "Sıralamayı değiştir",
                        tint = if (sortMode == CurrentReadingSort.DURATION_DESC) BirizTurquoise else secondaryText,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = sortMode.label,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (sortMode == CurrentReadingSort.DURATION_DESC) BirizTurquoise else primaryText
                    )
                }
            }
        }

        // Hızlı Filtre Çipleri
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CurrentReadingFilter.entries.forEach { filter ->
                val selected = activeFilter == filter
                val chipCount = when (filter) {
                    CurrentReadingFilter.ALL -> allRows.size
                    CurrentReadingFilter.READING -> readingCount
                    CurrentReadingFilter.FINISHED -> finishedCount
                    CurrentReadingFilter.NO_RECORD -> noRecordCount
                }
                Surface(
                    onClick = { activeFilter = filter },
                    shape = RoundedCornerShape(20.dp),
                    color = if (selected) BirizNavyPrimary else cardBg,
                    border = BorderStroke(1.dp, if (selected) BirizNavyPrimary else cardBorder),
                    modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}")
                ) {
                    Text(
                        text = "${filter.label} ($chipCount)",
                        fontSize = 11.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) Color.White else secondaryText,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                    )
                }
            }
        }

        if (filteredRows.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MenuBook,
                        contentDescription = null,
                        tint = mutedText,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = if (students.isEmpty()) {
                            "Sınıfta henüz öğrenci kaydı bulunmuyor."
                        } else {
                            "Seçili filtreye uygun öğrenci bulunamadı."
                        },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = secondaryText,
                        textAlign = TextAlign.Center
                    )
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
                verticalArrangement = Arrangement.spacedBy(9.dp)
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
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = when {
            selected -> accent.copy(alpha = if (isDarkTheme) 0.28f else 0.16f)
            isDarkTheme -> Color.White.copy(alpha = 0.05f)
            else -> Color.White.copy(alpha = 0.88f)
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accent else accent.copy(alpha = 0.26f)
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = count.toString(),
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = accent
            )
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary,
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
    val cardBg = if (isDarkTheme) BirizDarkCardGlass else Color.White
    val cardBorder = if (isDarkTheme) BirizDarkCardBorder else BirizBorder
    val primaryText = if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
    val mutedText = if (isDarkTheme) BirizDarkTextMuted else Color(0xFF94A3B8)

    val isLongReading = row.state == StudentCurrentReadingState.READING &&
        row.elapsedDays >= LibraryCurrentReadingStatusHelper.LONG_READING_WARNING_DAYS
    val isLongIdle = row.state == StudentCurrentReadingState.FINISHED &&
        row.elapsedDays >= LibraryCurrentReadingStatusHelper.LONG_IDLE_AFTER_FINISH_DAYS

    val statusColor = when {
        row.state == StudentCurrentReadingState.READING && isLongReading -> BirizAmber
        row.state == StudentCurrentReadingState.READING -> BirizSuccess
        row.state == StudentCurrentReadingState.FINISHED && isLongIdle -> Color(0xFFD97706)
        row.state == StudentCurrentReadingState.FINISHED -> Color(0xFF2563EB)
        else -> mutedText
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
        shape = RoundedCornerShape(16.dp),
        color = cardBg,
        border = BorderStroke(
            width = if (isLongReading || isLongIdle) 1.2.dp else 1.dp,
            color = if (isLongReading || isLongIdle) statusColor.copy(alpha = 0.45f) else cardBorder
        ),
        shadowElevation = if (isDarkTheme) 0.dp else 1.5.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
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
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(
                                if (isDarkTheme) BirizNavyPrimary.copy(alpha = 0.55f)
                                else Color(0xFFEFF6FF)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = row.student.studentNumber.ifBlank { "-" },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkTheme) Color(0xFF93C5FD) else BirizNavyPrimary,
                            maxLines = 1
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = row.student.fullName,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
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
                                fontWeight = FontWeight.SemiBold,
                                color = statusColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = statusColor.copy(alpha = if (isDarkTheme) 0.22f else 0.12f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f))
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

            // 2. Satır: Son Kitap Kutusu
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(11.dp))
                    .background(
                        if (isDarkTheme) Color.White.copy(alpha = 0.04f)
                        else Color(0xFFF8FAFC)
                    )
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.MenuBook,
                        contentDescription = null,
                        tint = if (row.state == StudentCurrentReadingState.NO_RECORD) mutedText else BirizTurquoise,
                        modifier = Modifier.size(17.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = row.bookName,
                            fontSize = 13.sp,
                            fontWeight = if (row.state == StudentCurrentReadingState.NO_RECORD) FontWeight.Normal else FontWeight.SemiBold,
                            color = if (row.state == StudentCurrentReadingState.NO_RECORD) mutedText else primaryText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        val metaParts = buildList {
                            row.bookRegistrationNo?.let { add("Kayıt #$it") }
                            if (row.pageCount > 0) add("${row.pageCount} sayfa")
                            if (row.extraActiveBooksCount > 0) add("+${row.extraActiveBooksCount} aktif kitap")
                        }
                        if (metaParts.isNotEmpty()) {
                            Text(
                                text = metaParts.joinToString(" • "),
                                fontSize = 10.5.sp,
                                color = secondaryText
                            )
                        }
                    }
                }

                if (row.state == StudentCurrentReadingState.READING && row.activeSourceBook != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        onClick = { onReturnBook(row.activeSourceBook) },
                        shape = RoundedCornerShape(9.dp),
                        color = BirizSuccess.copy(alpha = if (isDarkTheme) 0.22f else 0.12f),
                        border = BorderStroke(1.dp, BirizSuccess.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "Bitir",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = BirizSuccess,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // 3. Satır: Başlama ve Bitiş Tarihleri
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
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
                        text = "Başlama: ",
                        fontSize = 11.sp,
                        color = mutedText
                    )
                    Text(
                        text = startText,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = primaryText
                    )
                }

                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End
                ) {
                    Text(
                        text = "Bitiş: ",
                        fontSize = 11.sp,
                        color = mutedText
                    )
                    Text(
                        text = endText,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (row.state == StudentCurrentReadingState.READING) statusColor else primaryText
                    )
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
    val cardBg = if (isDarkTheme) BirizDarkCardGlass else Color.White
    val cardBorder = if (isDarkTheme) BirizDarkCardBorder else BirizBorder
    val headerBg = if (isDarkTheme) Color(0xFF13294B) else Color(0xFFEFF6FF)
    val primaryText = if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
    val mutedText = if (isDarkTheme) BirizDarkTextMuted else Color(0xFF94A3B8)

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 14.dp),
        shape = RoundedCornerShape(14.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .horizontalScroll(hScroll)
        ) {
            // Sabit Tablo Başlığı
            Row(
                modifier = Modifier
                    .background(headerBg)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("No", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = primaryText, modifier = Modifier.width(44.dp))
                Text("Öğrenci Adı", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = primaryText, modifier = Modifier.width(152.dp))
                Text("Durumu", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = primaryText, modifier = Modifier.width(142.dp))
                Text("Son Kitap Adı", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = primaryText, modifier = Modifier.width(176.dp))
                Text("Başlama", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = primaryText, modifier = Modifier.width(86.dp))
                Text("Bitiş", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = primaryText, modifier = Modifier.width(92.dp))
            }
            HorizontalDivider(color = cardBorder)

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 18.dp)
            ) {
                items(rows, key = { it.student.id }) { row ->
                    val statusColor = when {
                        row.state == StudentCurrentReadingState.READING &&
                            row.elapsedDays >= LibraryCurrentReadingStatusHelper.LONG_READING_WARNING_DAYS -> BirizAmber
                        row.state == StudentCurrentReadingState.READING -> BirizSuccess
                        row.state == StudentCurrentReadingState.FINISHED &&
                            row.elapsedDays >= LibraryCurrentReadingStatusHelper.LONG_IDLE_AFTER_FINISH_DAYS -> Color(0xFFD97706)
                        row.state == StudentCurrentReadingState.FINISHED -> Color(0xFF2563EB)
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
                            fontWeight = FontWeight.Bold,
                            color = secondaryText,
                            modifier = Modifier.width(44.dp)
                        )
                        Text(
                            text = row.student.fullName,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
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
                            fontWeight = if (row.state == StudentCurrentReadingState.READING) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (row.state == StudentCurrentReadingState.READING) statusColor else secondaryText,
                            modifier = Modifier.width(92.dp)
                        )
                    }
                    HorizontalDivider(color = cardBorder.copy(alpha = 0.6f))
                }
            }
        }
    }
}
