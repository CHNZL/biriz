package com.example.util

import android.content.Context
import com.example.data.model.Book
import com.example.data.model.ReadingRecord
import com.example.data.model.Student
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

/**
 * Kitaplık "Okuma Hızları & Doğruluk Analizi" hesaplama motoru.
 *
 * Her okuma kaydını [başlangıç..bitiş] (dahil) takvim günlerine böler ve aynı tarihlere
 * denk gelen (çakışan) kitapların günlük ortalama sayfalarını o günün yüküne toplar.
 *
 * Örnek:
 * - Kitap A (80 sayfa, 17-20 Eylül = 4 gün) -> 20,0 sf/gün
 * - Kitap B (160 sayfa, 18-25 Eylül = 8 gün) -> 20,0 sf/gün
 * Sonuç:
 * - 17 Eylül: 20,0 sf (Kitap A)
 * - 18-20 Eylül: 40,0 sf/gün (Kitap A + Kitap B çakışması)
 * - 21-25 Eylül: 20,0 sf/gün (Kitap B)
 *
 * %100 cihaz içi saf Kotlin hesabıdır; sıfır Firestore kotası tüketir.
 */
object ReadingPaceAnalysisHelper {

    const val DEFAULT_SUSPICIOUS_PAGES_PER_DAY = 100
    val THRESHOLD_PRESETS = listOf(60, 80, 100, 120, 150)
    const val TEACHER_APPROVED_NOTE = "Öğretmen onayladı"
    private const val MAX_SPAN_DAYS_CAP = 365
    private const val PREFS_NAME = "biriz_reading_pace_approvals_prefs"
    private const val KEY_APPROVED_PREFIX = "approved_days_"

    enum class PaceAnomalyLevel {
        NO_DATA,
        NORMAL,
        ELEVATED,
        SUSPICIOUS
    }

    data class BookDailyShare(
        val recordId: String,
        val bookId: String,
        val bookName: String,
        val totalPages: Int,
        val spanDays: Int,
        val dailyPages: Double,
        val startDayKey: String,
        val endDayKey: String,
        val startDateLabel: String,
        val endDateLabel: String
    )

    data class DailyReadingLoad(
        val dayKey: String,
        val dayOrdinal: Long,
        val dayMillis: Long,
        val dateLabel: String,
        val fullDateLabel: String,
        val totalDailyPages: Double,
        val books: List<BookDailyShare>,
        val anomalyLevel: PaceAnomalyLevel,
        val rawAnomalyLevel: PaceAnomalyLevel = anomalyLevel,
        val isTeacherApproved: Boolean = false
    ) {
        val concurrentBooksCount: Int get() = books.size
        val isOverlapping: Boolean get() = books.size > 1
    }

    /**
     * Ardışık takvim günlerinde aynı kitap kümesi okunuyorsa (dolayısıyla günlük yük aynıysa)
     * raporu sade ve okunaklı tutmak için tek bir tarih aralığı satırında birleştirir.
     * Örn: "18–20 Eyl" (3 gün) • 40,0 sf/gün • 2 kitap çakışması
     */
    data class ReadingLoadInterval(
        val startDayKey: String,
        val endDayKey: String,
        val rangeLabel: String,
        val fullRangeLabel: String,
        val dayCount: Int,
        val dailyPages: Double,
        val books: List<BookDailyShare>,
        val anomalyLevel: PaceAnomalyLevel,
        val dayKeys: List<String> = emptyList(),
        val rawAnomalyLevel: PaceAnomalyLevel = anomalyLevel,
        val isTeacherApproved: Boolean = false
    ) {
        val concurrentBooksCount: Int get() = books.size
        val isOverlapping: Boolean get() = books.size > 1
        val totalPagesInInterval: Double get() = dailyPages * dayCount
    }

    data class StudentReadingPaceReport(
        val student: Student,
        val totalBooks: Int,
        val totalPages: Int,
        val activeDaysCount: Int,
        val averageDailyPages: Double,
        val peakDailyPages: Double,
        val peakDayLabel: String,
        val peakFullDateLabel: String,
        val peakDayBooks: List<BookDailyShare>,
        val maxConcurrentBooks: Int,
        val overlapDaysCount: Int,
        val sameDayFinishCount: Int,
        val elevatedDaysCount: Int,
        val suspiciousDaysCount: Int,
        val overallRisk: PaceAnomalyLevel,
        val flagReasons: List<String>,
        val dailyLoads: List<DailyReadingLoad>,
        val intervals: List<ReadingLoadInterval>,
        val approvedDaysCount: Int = 0,
        val isFullyTeacherApproved: Boolean = false,
        val approvalNote: String? = null
    )

    data class ClassReadingPaceSummary(
        val suspiciousThresholdPagesPerDay: Int,
        val elevatedThresholdPagesPerDay: Int,
        val totalStudents: Int,
        val activeStudentsCount: Int,
        val totalAnalyzedRecords: Int,
        val classAverageDailyPages: Double,
        val highestPeakDailyPages: Double,
        val highestPeakStudentName: String,
        val highestPeakDateLabel: String,
        val suspiciousStudentsCount: Int,
        val elevatedStudentsCount: Int,
        val normalStudentsCount: Int,
        val totalOverlapDaysAcrossClass: Int,
        val studentReports: List<StudentReadingPaceReport>,
        val approvedStudentsCount: Int = 0
    )

    private data class CalendarDay(
        val year: Int,
        val monthZeroBased: Int,
        val dayOfMonth: Int,
        val millis: Long,
        val ordinal: Long,
        val key: String,
        val shortLabel: String,
        val fullLabel: String
    )

    fun computeElevatedThreshold(suspiciousThreshold: Int): Int {
        val safeSuspicious = suspiciousThreshold.coerceAtLeast(20)
        return (safeSuspicious * 0.65).roundToInt().coerceAtLeast(20).coerceAtMost(safeSuspicious - 5)
    }

    fun approvalKey(studentId: String, dayKey: String): String = "$studentId|$dayKey"

    fun getApprovedDayKeys(context: Context, classRoomId: String): Set<String> {
        if (classRoomId.isBlank()) return emptySet()
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val stored = prefs.getStringSet("$KEY_APPROVED_PREFIX$classRoomId", null) ?: return emptySet()
        return stored.toSet()
    }

    fun markDaysApproved(
        context: Context,
        classRoomId: String,
        studentId: String,
        dayKeys: Collection<String>
    ): Set<String> {
        if (classRoomId.isBlank() || studentId.isBlank() || dayKeys.isEmpty()) {
            return getApprovedDayKeys(context, classRoomId)
        }
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val updated = HashSet(prefs.getStringSet("$KEY_APPROVED_PREFIX$classRoomId", null).orEmpty())
        dayKeys.forEach { dayKey ->
            if (dayKey.isNotBlank()) {
                updated.add(approvalKey(studentId, dayKey))
            }
        }
        prefs.edit().putStringSet("$KEY_APPROVED_PREFIX$classRoomId", updated).apply()
        return updated.toSet()
    }

    fun unmarkDaysApproved(
        context: Context,
        classRoomId: String,
        studentId: String,
        dayKeys: Collection<String>
    ): Set<String> {
        if (classRoomId.isBlank() || studentId.isBlank() || dayKeys.isEmpty()) {
            return getApprovedDayKeys(context, classRoomId)
        }
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val updated = HashSet(prefs.getStringSet("$KEY_APPROVED_PREFIX$classRoomId", null).orEmpty())
        dayKeys.forEach { dayKey ->
            updated.remove(approvalKey(studentId, dayKey))
        }
        prefs.edit().putStringSet("$KEY_APPROVED_PREFIX$classRoomId", updated).apply()
        return updated.toSet()
    }

    fun analyzeClass(
        students: List<Student>,
        records: List<ReadingRecord>,
        books: List<Book> = emptyList(),
        suspiciousThresholdPagesPerDay: Int = DEFAULT_SUSPICIOUS_PAGES_PER_DAY,
        approvedDayKeys: Set<String> = emptySet(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): ClassReadingPaceSummary {
        val safeSuspicious = suspiciousThresholdPagesPerDay.coerceAtLeast(20)
        val elevatedThreshold = computeElevatedThreshold(safeSuspicious)

        val booksById = books.associateBy { it.id }
        val booksByNormalizedName = books.associateBy { it.name.trim().lowercase(Locale("tr")) }
        val recordsByStudentId = records.groupBy { it.studentId }

        val studentReports = students.map { student ->
            val stRecords = recordsByStudentId[student.id].orEmpty()
            analyzeStudent(
                student = student,
                records = stRecords,
                booksById = booksById,
                booksByNormalizedName = booksByNormalizedName,
                suspiciousThreshold = safeSuspicious,
                elevatedThreshold = elevatedThreshold,
                approvedDayKeys = approvedDayKeys,
                timeZone = timeZone
            )
        }.sortedWith(
            compareByDescending<StudentReadingPaceReport> { riskRank(it.overallRisk) }
                .thenByDescending { it.peakDailyPages }
                .thenByDescending { it.averageDailyPages }
                .thenBy { it.student.studentNumber.trim().toIntOrNull() ?: Int.MAX_VALUE }
                .thenBy { it.student.studentNumber.trim() }
        )

        val activeReports = studentReports.filter { it.activeDaysCount > 0 }
        val classAvgDaily = if (activeReports.isNotEmpty()) {
            activeReports.map { it.averageDailyPages }.average()
        } else {
            0.0
        }
        val highestPeakReport = activeReports.maxByOrNull { it.peakDailyPages }

        return ClassReadingPaceSummary(
            suspiciousThresholdPagesPerDay = safeSuspicious,
            elevatedThresholdPagesPerDay = elevatedThreshold,
            totalStudents = students.size,
            activeStudentsCount = activeReports.size,
            totalAnalyzedRecords = studentReports.sumOf { it.totalBooks },
            classAverageDailyPages = classAvgDaily,
            highestPeakDailyPages = highestPeakReport?.peakDailyPages ?: 0.0,
            highestPeakStudentName = highestPeakReport?.student?.fullName.orEmpty(),
            highestPeakDateLabel = highestPeakReport?.peakDayLabel.orEmpty(),
            suspiciousStudentsCount = studentReports.count { it.overallRisk == PaceAnomalyLevel.SUSPICIOUS },
            elevatedStudentsCount = studentReports.count { it.overallRisk == PaceAnomalyLevel.ELEVATED },
            normalStudentsCount = studentReports.count { it.overallRisk == PaceAnomalyLevel.NORMAL },
            totalOverlapDaysAcrossClass = studentReports.sumOf { it.overlapDaysCount },
            studentReports = studentReports,
            approvedStudentsCount = studentReports.count { it.isFullyTeacherApproved }
        )
    }

    private fun analyzeStudent(
        student: Student,
        records: List<ReadingRecord>,
        booksById: Map<String, Book>,
        booksByNormalizedName: Map<String, Book>,
        suspiciousThreshold: Int,
        elevatedThreshold: Int,
        approvedDayKeys: Set<String>,
        timeZone: TimeZone
    ): StudentReadingPaceReport {
        val trLocale = Locale("tr")
        val shortFmt = SimpleDateFormat("d MMM", trLocale).apply { this.timeZone = timeZone }
        val fullFmt = SimpleDateFormat("dd.MM.yyyy", trLocale).apply { this.timeZone = timeZone }
        val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { this.timeZone = timeZone }

        // dayOrdinal -> Pair(CalendarDay, MutableList<BookDailyShare>)
        val dayBuckets = linkedMapOf<Long, Pair<CalendarDay, MutableList<BookDailyShare>>>()
        var validBooksCount = 0
        var totalPagesSum = 0
        var sameDayFinishCount = 0

        records.forEach { rec ->
            val fallbackBook = booksById[rec.bookId]
                ?: booksByNormalizedName[rec.bookName.trim().lowercase(trLocale)]
            val effectivePages = if (rec.pageCount > 0) rec.pageCount else (fallbackBook?.pageCount ?: 0)
            if (effectivePages <= 0) return@forEach

            val rawStart = when {
                rec.startDate > 0L -> rec.startDate
                rec.endDate > 0L -> rec.endDate
                rec.createdAt > 0L -> rec.createdAt
                else -> return@forEach
            }
            val rawEnd = when {
                rec.endDate > 0L -> rec.endDate
                rec.startDate > 0L -> rec.startDate
                else -> rawStart
            }

            val startDay = toCalendarDay(rawStart, timeZone, keyFmt, shortFmt, fullFmt)
            val rawEndDay = toCalendarDay(rawEnd, timeZone, keyFmt, shortFmt, fullFmt)
            val endDay = if (rawEndDay.ordinal < startDay.ordinal) startDay else rawEndDay

            val rawSpanDays = ((endDay.ordinal - startDay.ordinal) + 1L).toInt().coerceAtLeast(1)
            val effectiveSpanDays = rawSpanDays.coerceAtMost(MAX_SPAN_DAYS_CAP)
            val dailyPages = effectivePages.toDouble() / effectiveSpanDays.toDouble()

            validBooksCount++
            totalPagesSum += effectivePages
            if (effectiveSpanDays == 1) {
                sameDayFinishCount++
            }

            // Eğer bozuk bir kayıt >365 gün ise bitişten geriye 365 günü işle
            val iterStartDay = if (rawSpanDays > MAX_SPAN_DAYS_CAP) {
                addDays(endDay, -(MAX_SPAN_DAYS_CAP - 1), timeZone, keyFmt, shortFmt, fullFmt)
            } else {
                startDay
            }

            val share = BookDailyShare(
                recordId = rec.id.ifBlank { "${rec.bookId}_${rec.startDate}_${rec.endDate}" },
                bookId = rec.bookId,
                bookName = rec.bookName.ifBlank { fallbackBook?.name ?: "İsimsiz Kitap" },
                totalPages = effectivePages,
                spanDays = effectiveSpanDays,
                dailyPages = dailyPages,
                startDayKey = iterStartDay.key,
                endDayKey = endDay.key,
                startDateLabel = iterStartDay.shortLabel,
                endDateLabel = endDay.shortLabel
            )

            val cursor = Calendar.getInstance(timeZone).apply {
                set(iterStartDay.year, iterStartDay.monthZeroBased, iterStartDay.dayOfMonth, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }
            for (step in 0 until effectiveSpanDays) {
                val cDay = toCalendarDayFromCalendar(cursor, keyFmt, shortFmt, fullFmt)
                val bucket = dayBuckets.getOrPut(cDay.ordinal) { cDay to mutableListOf() }
                bucket.second.add(share)
                cursor.add(Calendar.DAY_OF_MONTH, 1)
            }
        }

        if (dayBuckets.isEmpty()) {
            return StudentReadingPaceReport(
                student = student,
                totalBooks = 0,
                totalPages = 0,
                activeDaysCount = 0,
                averageDailyPages = 0.0,
                peakDailyPages = 0.0,
                peakDayLabel = "-",
                peakFullDateLabel = "-",
                peakDayBooks = emptyList(),
                maxConcurrentBooks = 0,
                overlapDaysCount = 0,
                sameDayFinishCount = 0,
                elevatedDaysCount = 0,
                suspiciousDaysCount = 0,
                overallRisk = PaceAnomalyLevel.NO_DATA,
                flagReasons = emptyList(),
                dailyLoads = emptyList(),
                intervals = emptyList()
            )
        }

        val sortedDays = dayBuckets.entries.sortedBy { it.key }.map { (_, pair) ->
            val (cDay, shares) = pair
            val orderedShares = shares.sortedByDescending { it.dailyPages }
            val totalDayPages = orderedShares.sumOf { it.dailyPages }
            val rawLevel = classifyDay(
                totalDailyPages = totalDayPages,
                concurrentBooksCount = orderedShares.size,
                suspiciousThreshold = suspiciousThreshold,
                elevatedThreshold = elevatedThreshold
            )
            val isApproved = (rawLevel == PaceAnomalyLevel.SUSPICIOUS || rawLevel == PaceAnomalyLevel.ELEVATED) &&
                approvedDayKeys.contains(approvalKey(student.id, cDay.key))
            val effectiveLevel = if (isApproved) PaceAnomalyLevel.NORMAL else rawLevel
            DailyReadingLoad(
                dayKey = cDay.key,
                dayOrdinal = cDay.ordinal,
                dayMillis = cDay.millis,
                dateLabel = cDay.shortLabel,
                fullDateLabel = cDay.fullLabel,
                totalDailyPages = totalDayPages,
                books = orderedShares,
                anomalyLevel = effectiveLevel,
                rawAnomalyLevel = rawLevel,
                isTeacherApproved = isApproved
            )
        }

        val intervals = compressToIntervals(sortedDays)
        val activeDays = sortedDays.size
        val averageDaily = sortedDays.sumOf { it.totalDailyPages } / activeDays.toDouble()
        val peakDay = sortedDays.maxByOrNull { it.totalDailyPages }!!
        val maxConcurrent = sortedDays.maxOf { it.concurrentBooksCount }
        val overlapDays = sortedDays.count { it.isOverlapping }
        val suspiciousDays = sortedDays.count { it.anomalyLevel == PaceAnomalyLevel.SUSPICIOUS }
        val elevatedDays = sortedDays.count { it.anomalyLevel == PaceAnomalyLevel.ELEVATED }
        val approvedDaysCount = sortedDays.count { it.isTeacherApproved }

        val overallRisk = when {
            suspiciousDays > 0 -> PaceAnomalyLevel.SUSPICIOUS
            elevatedDays > 0 -> PaceAnomalyLevel.ELEVATED
            else -> PaceAnomalyLevel.NORMAL
        }
        val isFullyApproved = approvedDaysCount > 0 && overallRisk == PaceAnomalyLevel.NORMAL

        val unapprovedFlaggedDays = sortedDays.filter {
            !it.isTeacherApproved &&
                (it.anomalyLevel == PaceAnomalyLevel.SUSPICIOUS || it.anomalyLevel == PaceAnomalyLevel.ELEVATED)
        }

        val reasons = if (unapprovedFlaggedDays.isEmpty()) {
            emptyList()
        } else {
            val unapprovedPeak = unapprovedFlaggedDays.maxByOrNull { it.totalDailyPages }!!
            val unapprovedMaxConcurrent = unapprovedFlaggedDays.maxOf { it.concurrentBooksCount }
            val unapprovedOverlapDays = unapprovedFlaggedDays.count { it.isOverlapping }
            buildList {
                if (unapprovedPeak.totalDailyPages >= suspiciousThreshold) {
                    add("Pik gün ${formatPages(unapprovedPeak.totalDailyPages)} sf/gün (${unapprovedPeak.dateLabel})")
                } else if (unapprovedPeak.totalDailyPages >= elevatedThreshold) {
                    add("Yüksek tempo günü ${formatPages(unapprovedPeak.totalDailyPages)} sf/gün (${unapprovedPeak.dateLabel})")
                }
                if (unapprovedMaxConcurrent >= 3) {
                    add("Aynı gün $unapprovedMaxConcurrent kitap çakıştı")
                } else if (unapprovedOverlapDays > 0) {
                    add("$unapprovedOverlapDays günde eşzamanlı kitap çakışması")
                }
                if (sameDayFinishCount > 0) {
                    add("$sameDayFinishCount kitap 1 günde bitirildi")
                }
            }
        }

        val approvalNote = when {
            isFullyApproved -> TEACHER_APPROVED_NOTE
            approvedDaysCount > 0 -> "$TEACHER_APPROVED_NOTE ($approvedDaysCount gün)"
            else -> null
        }

        return StudentReadingPaceReport(
            student = student,
            totalBooks = validBooksCount,
            totalPages = totalPagesSum,
            activeDaysCount = activeDays,
            averageDailyPages = averageDaily,
            peakDailyPages = peakDay.totalDailyPages,
            peakDayLabel = peakDay.dateLabel,
            peakFullDateLabel = peakDay.fullDateLabel,
            peakDayBooks = peakDay.books,
            maxConcurrentBooks = maxConcurrent,
            overlapDaysCount = overlapDays,
            sameDayFinishCount = sameDayFinishCount,
            elevatedDaysCount = elevatedDays,
            suspiciousDaysCount = suspiciousDays,
            overallRisk = overallRisk,
            flagReasons = reasons,
            dailyLoads = sortedDays,
            intervals = intervals,
            approvedDaysCount = approvedDaysCount,
            isFullyTeacherApproved = isFullyApproved,
            approvalNote = approvalNote
        )
    }

    private fun classifyDay(
        totalDailyPages: Double,
        concurrentBooksCount: Int,
        suspiciousThreshold: Int,
        elevatedThreshold: Int
    ): PaceAnomalyLevel {
        return when {
            totalDailyPages >= suspiciousThreshold.toDouble() -> PaceAnomalyLevel.SUSPICIOUS
            concurrentBooksCount >= 3 && totalDailyPages >= elevatedThreshold.toDouble() -> PaceAnomalyLevel.SUSPICIOUS
            totalDailyPages >= elevatedThreshold.toDouble() -> PaceAnomalyLevel.ELEVATED
            concurrentBooksCount >= 3 -> PaceAnomalyLevel.ELEVATED
            else -> PaceAnomalyLevel.NORMAL
        }
    }

    private fun compressToIntervals(dailyLoads: List<DailyReadingLoad>): List<ReadingLoadInterval> {
        if (dailyLoads.isEmpty()) return emptyList()

        val result = mutableListOf<ReadingLoadInterval>()
        var groupStart = dailyLoads.first()
        var groupEnd = groupStart
        var groupDayKeys = mutableListOf(groupStart.dayKey)

        fun signatureOf(day: DailyReadingLoad): String {
            val booksSig = day.books.joinToString("|") { "${it.recordId}:${it.bookName}:${it.totalPages}:${it.spanDays}" }
            return "$booksSig#${day.anomalyLevel.name}#${day.isTeacherApproved}"
        }

        var currentSignature = signatureOf(groupStart)

        fun flushGroup() {
            val groupCount = groupDayKeys.size
            val rangeLabel = if (groupCount == 1) {
                groupStart.dateLabel
            } else {
                "${groupStart.dateLabel} – ${groupEnd.dateLabel}"
            }
            val fullRangeLabel = if (groupCount == 1) {
                groupStart.fullDateLabel
            } else {
                "${groupStart.fullDateLabel} – ${groupEnd.fullDateLabel}"
            }
            result.add(
                ReadingLoadInterval(
                    startDayKey = groupStart.dayKey,
                    endDayKey = groupEnd.dayKey,
                    rangeLabel = rangeLabel,
                    fullRangeLabel = fullRangeLabel,
                    dayCount = groupCount,
                    dailyPages = groupStart.totalDailyPages,
                    books = groupStart.books,
                    anomalyLevel = groupStart.anomalyLevel,
                    dayKeys = groupDayKeys.toList(),
                    rawAnomalyLevel = groupStart.rawAnomalyLevel,
                    isTeacherApproved = groupStart.isTeacherApproved
                )
            )
        }

        for (i in 1 until dailyLoads.size) {
            val day = dailyLoads[i]
            val sig = signatureOf(day)
            val isConsecutiveDay = day.dayOrdinal == groupEnd.dayOrdinal + 1L
            if (isConsecutiveDay && sig == currentSignature) {
                groupEnd = day
                groupDayKeys.add(day.dayKey)
            } else {
                flushGroup()
                groupStart = day
                groupEnd = day
                groupDayKeys = mutableListOf(day.dayKey)
                currentSignature = sig
            }
        }
        flushGroup()
        return result
    }

    private fun toCalendarDay(
        millis: Long,
        timeZone: TimeZone,
        keyFmt: SimpleDateFormat,
        shortFmt: SimpleDateFormat,
        fullFmt: SimpleDateFormat
    ): CalendarDay {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return toCalendarDayFromCalendar(cal, keyFmt, shortFmt, fullFmt)
    }

    private fun addDays(
        day: CalendarDay,
        deltaDays: Int,
        timeZone: TimeZone,
        keyFmt: SimpleDateFormat,
        shortFmt: SimpleDateFormat,
        fullFmt: SimpleDateFormat
    ): CalendarDay {
        val cal = Calendar.getInstance(timeZone).apply {
            set(day.year, day.monthZeroBased, day.dayOfMonth, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_MONTH, deltaDays)
        }
        return toCalendarDayFromCalendar(cal, keyFmt, shortFmt, fullFmt)
    }

    private fun toCalendarDayFromCalendar(
        cal: Calendar,
        keyFmt: SimpleDateFormat,
        shortFmt: SimpleDateFormat,
        fullFmt: SimpleDateFormat
    ): CalendarDay {
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH)
        val d = cal.get(Calendar.DAY_OF_MONTH)
        val date = cal.time
        return CalendarDay(
            year = y,
            monthZeroBased = m,
            dayOfMonth = d,
            millis = cal.timeInMillis,
            ordinal = toGregorianEpochDay(y, m + 1, d),
            key = keyFmt.format(date),
            shortLabel = shortFmt.format(date),
            fullLabel = fullFmt.format(date)
        )
    }

    /**
     * Howard Hinnant's civil-to-days algorithm (UTC-independent, DST-immune, exact integer day ordinal).
     */
    private fun toGregorianEpochDay(year: Int, monthOneBased: Int, dayOfMonth: Int): Long {
        val y = (year - if (monthOneBased <= 2) 1 else 0).toLong()
        val era = (if (y >= 0) y else y - 399) / 400
        val yoe = y - era * 400
        val m = monthOneBased.toLong()
        val doy = (153 * (m + if (m > 2) -3 else 9) + 2) / 5 + dayOfMonth - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146097 + doe - 719468
    }

    fun riskRank(level: PaceAnomalyLevel): Int = when (level) {
        PaceAnomalyLevel.SUSPICIOUS -> 3
        PaceAnomalyLevel.ELEVATED -> 2
        PaceAnomalyLevel.NORMAL -> 1
        PaceAnomalyLevel.NO_DATA -> 0
    }

    fun riskLabel(level: PaceAnomalyLevel): String = when (level) {
        PaceAnomalyLevel.SUSPICIOUS -> "Şüpheli"
        PaceAnomalyLevel.ELEVATED -> "Dikkat"
        PaceAnomalyLevel.NORMAL -> "Normal"
        PaceAnomalyLevel.NO_DATA -> "Kayıt Yok"
    }

    fun studentStatusLabel(report: StudentReadingPaceReport): String = when {
        report.isFullyTeacherApproved -> "Şüpheli Değil"
        else -> riskLabel(report.overallRisk)
    }

    fun intervalStatusLabel(interval: ReadingLoadInterval): String = when {
        interval.isTeacherApproved -> "Şüpheli Değil"
        else -> riskLabel(interval.anomalyLevel)
    }

    fun dayStatusLabel(day: DailyReadingLoad): String = when {
        day.isTeacherApproved -> "Şüpheli Değil"
        else -> riskLabel(day.anomalyLevel)
    }

    fun formatPages(value: Double): String {
        return String.format(Locale("tr"), "%.1f", value)
    }
}
