package com.example.util

import com.example.data.model.ActiveAssignment
import com.example.data.model.Book
import com.example.data.model.ReadingRecord
import com.example.data.model.Student
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Ödünç & İade Geçmişi birleşik tablosu ve Günlük Ortalama Sayfa Grafiği için
 * saf Kotlin sıralama, filtreleme ve günlük tempo hesaplama motoru.
 */
object LibraryReadingAnalyticsHelper {

    const val DEFAULT_ANOMALY_THRESHOLD_PAGES_PER_DAY = 100

    enum class MovementSortColumn(val label: String) {
        STUDENT("Öğrenci Adı"),
        BOOK("Kitap Adı"),
        START_DATE("Başlama"),
        END_DATE("Bitiş")
    }

    enum class DatePresetFilter(val label: String) {
        ALL("Tümü"),
        TODAY("Bugün"),
        LAST_7_DAYS("Son 7 Gün"),
        LAST_30_DAYS("Son 30 Gün"),
        THIS_MONTH("Bu Ay")
    }

    enum class EndDateFilterMode(val label: String) {
        ALL("Tümü"),
        ACTIVE_ONLY("Şu An Okunuyor"),
        COMPLETED_ONLY("Tamamlananlar"),
        LAST_7_DAYS("Son 7 Günde Biten"),
        LAST_30_DAYS("Son 30 Günde Biten")
    }

    data class UnifiedMovementRow(
        val id: String,
        val isActive: Boolean,
        val studentId: String,
        val studentName: String,
        val studentNumber: String,
        val bookId: String,
        val bookName: String,
        val bookAuthor: String,
        val bookRegistrationNo: Int,
        val pageCount: Int,
        val startDate: Long,
        val endDate: Long?,
        val earnedStars: Int,
        val sourceBook: Book? = null,
        val sourceAssignment: ActiveAssignment? = null,
        val sourceRecord: ReadingRecord? = null
    )

    data class MovementTableQuery(
        val searchQuery: String = "",
        val sortColumn: MovementSortColumn = MovementSortColumn.START_DATE,
        val sortAscending: Boolean = false,
        val selectedStudentIds: Set<String> = emptySet(),
        val selectedBookNamesUpper: Set<String> = emptySet(),
        val startDateFilter: DatePresetFilter = DatePresetFilter.ALL,
        val endDateFilter: EndDateFilterMode = EndDateFilterMode.ALL
    ) {
        val hasActiveFilters: Boolean
            get() = searchQuery.isNotBlank() ||
                selectedStudentIds.isNotEmpty() ||
                selectedBookNamesUpper.isNotEmpty() ||
                startDateFilter != DatePresetFilter.ALL ||
                endDateFilter != EndDateFilterMode.ALL
    }

    data class DailyReadingPacePoint(
        val dayStartMs: Long,
        val dateKey: String,
        val dayOfMonth: Int,
        val shortMonth: String,
        val weekdayShort: String,
        val fullDisplayDate: String,
        val avgPagesPerDay: Int,
        val totalPagesOnDay: Int,
        val activeReaderCount: Int,
        val contributingBooks: List<String>,
        val isToday: Boolean,
        val isAnomaly: Boolean
    )

    data class HighPaceStudentAlert(
        val studentId: String,
        val studentName: String,
        val studentNumber: String,
        val peakPagesPerDay: Int,
        val peakDateDisplay: String,
        val anomalyDayCount: Int
    )

    fun buildUnifiedRows(
        books: List<Book>,
        records: List<ReadingRecord>,
        students: List<Student>
    ): List<UnifiedMovementRow> {
        val studentsById = students.associateBy { it.id }
        val booksById = books.associateBy { it.id }
        val booksByUpperName = books.associateBy { TurkishTextHelper.toTurkishUpperCase(it.name.trim()) }

        val activeRows = books.flatMap { book ->
            book.activeAssignments.map { assignment ->
                val student = studentsById[assignment.studentId]
                UnifiedMovementRow(
                    id = "active_${book.id}_${assignment.studentId}",
                    isActive = true,
                    studentId = assignment.studentId,
                    studentName = student?.fullName?.takeIf { it.isNotBlank() } ?: assignment.studentName,
                    studentNumber = student?.studentNumber.orEmpty(),
                    bookId = book.id,
                    bookName = book.name,
                    bookAuthor = book.author,
                    bookRegistrationNo = book.registrationNo,
                    pageCount = book.pageCount,
                    startDate = assignment.assignmentDate,
                    endDate = null,
                    earnedStars = 0,
                    sourceBook = book,
                    sourceAssignment = assignment,
                    sourceRecord = null
                )
            }
        }

        val completedRows = records.map { rec ->
            val student = studentsById[rec.studentId]
            val matchedBook = booksById[rec.bookId]
                ?: booksByUpperName[TurkishTextHelper.toTurkishUpperCase(rec.bookName.trim())]
            UnifiedMovementRow(
                id = "rec_${rec.id}",
                isActive = false,
                studentId = rec.studentId,
                studentName = student?.fullName?.takeIf { it.isNotBlank() } ?: rec.studentName,
                studentNumber = student?.studentNumber.orEmpty(),
                bookId = rec.bookId,
                bookName = rec.bookName,
                bookAuthor = matchedBook?.author.orEmpty(),
                bookRegistrationNo = matchedBook?.registrationNo ?: 0,
                pageCount = rec.pageCount,
                startDate = rec.startDate,
                endDate = rec.endDate,
                earnedStars = rec.earnedStars.coerceAtLeast(0),
                sourceBook = matchedBook,
                sourceAssignment = null,
                sourceRecord = rec
            )
        }

        return activeRows + completedRows
    }

    fun matchesSearch(row: UnifiedMovementRow, rawQuery: String): Boolean {
        val q = rawQuery.trim()
        if (q.isEmpty()) return true
        val tr = Locale("tr")
        val qLower = q.lowercase(tr)
        return row.studentName.lowercase(tr).contains(qLower) ||
            row.studentNumber.trim().lowercase(tr).contains(qLower) ||
            row.bookName.lowercase(tr).contains(qLower) ||
            row.bookAuthor.lowercase(tr).contains(qLower) ||
            (row.bookRegistrationNo > 0 && row.bookRegistrationNo.toString() == q)
    }

    fun applyFiltersAndSort(
        rows: List<UnifiedMovementRow>,
        query: MovementTableQuery,
        nowMs: Long = System.currentTimeMillis()
    ): List<UnifiedMovementRow> {
        val tr = Locale("tr")
        val todayStart = normalizeDayStart(nowMs)
        val sevenDaysAgoStart = addCalendarDays(todayStart, -6)
        val thirtyDaysAgoStart = addCalendarDays(todayStart, -29)
        val monthStart = Calendar.getInstance().apply {
            timeInMillis = todayStart
            set(Calendar.DAY_OF_MONTH, 1)
        }.timeInMillis

        val filtered = rows.filter { row ->
            if (!matchesSearch(row, query.searchQuery)) return@filter false

            if (query.selectedStudentIds.isNotEmpty() && row.studentId !in query.selectedStudentIds) {
                return@filter false
            }

            if (query.selectedBookNamesUpper.isNotEmpty()) {
                val upperBook = TurkishTextHelper.toTurkishUpperCase(row.bookName.trim())
                if (upperBook !in query.selectedBookNamesUpper) return@filter false
            }

            val startDay = normalizeDayStart(row.startDate)
            val startMatches = when (query.startDateFilter) {
                DatePresetFilter.ALL -> true
                DatePresetFilter.TODAY -> startDay == todayStart
                DatePresetFilter.LAST_7_DAYS -> startDay >= sevenDaysAgoStart
                DatePresetFilter.LAST_30_DAYS -> startDay >= thirtyDaysAgoStart
                DatePresetFilter.THIS_MONTH -> startDay >= monthStart
            }
            if (!startMatches) return@filter false

            val endMatches = when (query.endDateFilter) {
                EndDateFilterMode.ALL -> true
                EndDateFilterMode.ACTIVE_ONLY -> row.isActive
                EndDateFilterMode.COMPLETED_ONLY -> !row.isActive
                EndDateFilterMode.LAST_7_DAYS -> !row.isActive && (row.endDate ?: 0L) >= sevenDaysAgoStart
                EndDateFilterMode.LAST_30_DAYS -> !row.isActive && (row.endDate ?: 0L) >= thirtyDaysAgoStart
            }
            endMatches
        }

        val comparator: Comparator<UnifiedMovementRow> = when (query.sortColumn) {
            MovementSortColumn.STUDENT -> compareBy<UnifiedMovementRow>(
                { it.studentName.lowercase(tr) },
                { it.bookName.lowercase(tr) },
                { -it.startDate }
            )
            MovementSortColumn.BOOK -> compareBy<UnifiedMovementRow>(
                { it.bookName.lowercase(tr) },
                { it.studentName.lowercase(tr) },
                { -it.startDate }
            )
            MovementSortColumn.START_DATE -> compareBy<UnifiedMovementRow>(
                { it.startDate },
                { if (it.isActive) Long.MAX_VALUE else (it.endDate ?: 0L) },
                { it.studentName.lowercase(tr) }
            )
            MovementSortColumn.END_DATE -> compareBy<UnifiedMovementRow>(
                // Aktif okumalar (henüz bitmemiş) tarih sıralamasında en güncel olarak en üstte/sonda tutarlı yerleşir
                { if (it.isActive) Long.MAX_VALUE else (it.endDate ?: 0L) },
                { it.startDate },
                { it.studentName.lowercase(tr) }
            )
        }

        return if (query.sortAscending) {
            filtered.sortedWith(comparator)
        } else {
            filtered.sortedWith(comparator.reversed())
        }
    }

    /**
     * Günlük ortalama okunan sayfa serisini üretir.
     * Dönen listede 0. eleman BUGÜN, 1. eleman DÜN, ... şeklinde geriye doğru sıralıdır
     * (LazyRow reverseLayout = true ile sağ kenarda her zaman Bugün görünür ve sola doğru geçmişe kaydırılır).
     *
     * Her tamamlanmış okuma kaydı [startDate..endDate] takvim günlerine eşit dağıtılarak
     * gerçekçi günlük okuma hızı hesaplanır; aynı gün veya çok kısa sürede yüksek sayfa
     * girişi yapıldığında o günde belirgin artış (anomali) olarak hemen görünür.
     */
    fun buildDailyReadingPaceSeries(
        records: List<ReadingRecord>,
        selectedStudentId: String?,
        totalDaysBack: Int = 90,
        anomalyThresholdPages: Int = DEFAULT_ANOMALY_THRESHOLD_PAGES_PER_DAY,
        nowMs: Long = System.currentTimeMillis()
    ): List<DailyReadingPacePoint> {
        val safeDays = totalDaysBack.coerceIn(14, 365)
        val todayStart = normalizeDayStart(nowMs)
        val oldestDayStart = addCalendarDays(todayStart, -(safeDays - 1))

        val scopedRecords = if (selectedStudentId.isNullOrBlank()) {
            records
        } else {
            records.filter { it.studentId == selectedStudentId }
        }

        // dayStartMs -> (studentId -> accumulatedPagesDouble)
        val pagesByDayAndStudent = HashMap<Long, MutableMap<String, Double>>()
        val booksByDay = HashMap<Long, LinkedHashSet<String>>()

        for (rec in scopedRecords) {
            if (rec.pageCount <= 0) continue
            val rawEnd = if (rec.endDate > 0L) rec.endDate else rec.createdAt
            val rawStart = if (rec.startDate > 0L && rec.startDate <= rawEnd) rec.startDate else rawEnd
            val startDay = normalizeDayStart(rawStart)
            val endDay = normalizeDayStart(rawEnd).coerceAtLeast(startDay)

            // Grafik penceresiyle hiç kesişmiyorsa atla
            if (endDay < oldestDayStart || startDay > todayStart) continue

            val spanDays = calendarDaysBetween(startDay, endDay).coerceAtLeast(0) + 1
            val dailyPages = rec.pageCount.toDouble() / spanDays.toDouble()
            val clampedStart = maxOf(startDay, oldestDayStart)
            val clampedEnd = minOf(endDay, todayStart)

            var cursor = clampedStart
            var safety = 0
            while (cursor <= clampedEnd && safety < 400) {
                val studentMap = pagesByDayAndStudent.getOrPut(cursor) { HashMap() }
                studentMap[rec.studentId] = (studentMap[rec.studentId] ?: 0.0) + dailyPages
                val bSet = booksByDay.getOrPut(cursor) { LinkedHashSet() }
                if (rec.bookName.isNotBlank()) {
                    bSet.add(TurkishTextHelper.toTurkishTitleCase(rec.bookName))
                }
                cursor = addCalendarDays(cursor, 1)
                safety++
            }
        }

        val tr = Locale("tr")
        val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val monthFmt = SimpleDateFormat("MMM", tr)
        val weekdayFmt = SimpleDateFormat("EEE", tr)
        val fullFmt = SimpleDateFormat("dd MMMM yyyy, EEEE", tr)

        val result = ArrayList<DailyReadingPacePoint>(safeDays)
        for (offset in 0 until safeDays) {
            val dayStart = addCalendarDays(todayStart, -offset)
            val cal = Calendar.getInstance().apply { timeInMillis = dayStart }
            val dateObj = Date(dayStart)
            val studentMap = pagesByDayAndStudent[dayStart]
            val activeReaderCount = studentMap?.size ?: 0
            val totalPagesDouble = studentMap?.values?.sum() ?: 0.0
            val totalPagesInt = Math.round(totalPagesDouble).toInt()
            val avgPages = when {
                activeReaderCount == 0 -> 0
                !selectedStudentId.isNullOrBlank() -> totalPagesInt
                else -> Math.round(totalPagesDouble / activeReaderCount.toDouble()).toInt()
            }
            val booksList = booksByDay[dayStart]?.toList().orEmpty()

            result.add(
                DailyReadingPacePoint(
                    dayStartMs = dayStart,
                    dateKey = keyFmt.format(dateObj),
                    dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
                    shortMonth = monthFmt.format(dateObj).replace(".", "").take(3),
                    weekdayShort = weekdayFmt.format(dateObj).replace(".", "").take(3),
                    fullDisplayDate = fullFmt.format(dateObj),
                    avgPagesPerDay = avgPages,
                    totalPagesOnDay = totalPagesInt,
                    activeReaderCount = activeReaderCount,
                    contributingBooks = booksList,
                    isToday = offset == 0,
                    isAnomaly = avgPages >= anomalyThresholdPages
                )
            )
        }
        return result
    }

    /**
     * Son [lookbackDays] gün içinde herhangi bir günde [anomalyThresholdPages] sayfa/gün ve üzeri
     * okuma yoğunluğu görünen öğrencileri tespit eder (öğretmenin tek dokunuşla inceleyebilmesi için).
     */
    fun findHighPaceStudents(
        records: List<ReadingRecord>,
        students: List<Student>,
        lookbackDays: Int = 90,
        anomalyThresholdPages: Int = DEFAULT_ANOMALY_THRESHOLD_PAGES_PER_DAY,
        nowMs: Long = System.currentTimeMillis()
    ): List<HighPaceStudentAlert> {
        if (records.isEmpty() || students.isEmpty()) return emptyList()
        val alerts = mutableListOf<HighPaceStudentAlert>()
        val recordsByStudent = records.groupBy { it.studentId }
        for (student in students) {
            val stRecs = recordsByStudent[student.id].orEmpty()
            if (stRecs.isEmpty()) continue
            val series = buildDailyReadingPaceSeries(
                records = stRecs,
                selectedStudentId = student.id,
                totalDaysBack = lookbackDays,
                anomalyThresholdPages = anomalyThresholdPages,
                nowMs = nowMs
            )
            val anomalyDays = series.filter { it.isAnomaly }
            if (anomalyDays.isNotEmpty()) {
                val peak = anomalyDays.maxBy { it.avgPagesPerDay }
                alerts.add(
                    HighPaceStudentAlert(
                        studentId = student.id,
                        studentName = student.fullName,
                        studentNumber = student.studentNumber,
                        peakPagesPerDay = peak.avgPagesPerDay,
                        peakDateDisplay = "${peak.dayOfMonth} ${peak.shortMonth}",
                        anomalyDayCount = anomalyDays.size
                    )
                )
            }
        }
        return alerts.sortedByDescending { it.peakPagesPerDay }
    }

    fun normalizeDayStart(millis: Long): Long {
        if (millis <= 0L) return 0L
        return Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun addCalendarDays(dayStartMs: Long, deltaDays: Int): Long {
        return Calendar.getInstance().apply {
            timeInMillis = dayStartMs
            add(Calendar.DAY_OF_YEAR, deltaDays)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun calendarDaysBetween(startDayMs: Long, endDayMs: Long): Int {
        if (endDayMs <= startDayMs) return 0
        val diff = endDayMs - startDayMs
        return Math.round(diff.toDouble() / 86_400_000.0).toInt().coerceAtLeast(0)
    }
}
