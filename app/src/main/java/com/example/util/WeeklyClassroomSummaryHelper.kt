package com.example.util

import android.content.Context
import com.example.data.model.ClassRoom
import com.example.data.model.DailyQuiz
import com.example.data.model.DailyQuizSubmission
import com.example.data.model.ReadingRecord
import com.example.data.model.StarCategory
import com.example.data.model.StarRewardRecord
import com.example.data.model.Student
import com.example.data.repository.StarRewardPersistenceHelper
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Cuma / hafta sonu için mevcut cihaz içi yerel önbellekten (sıfır ek Firestore okuma kotası)
 * sıcak, KVKK uyumlu (öğrenci ismi içermeyen) Haftalık Sınıf Özeti bülteni oluşturur.
 */
object WeeklyClassroomSummaryHelper {

    data class CategoryStarRank(
        val categoryId: String,
        val categoryName: String,
        val starCount: Int
    )

    data class WeeklyClassroomSummary(
        val weekStartMs: Long,
        val weekEndMs: Long,
        val weekRangeLabel: String,
        val studentCount: Int,
        val weeklyBooksCompleted: Int,
        val weeklyPagesRead: Int,
        val uniqueReadersCount: Int,
        val weeklyQuizzesCount: Int,
        val weeklyQuizSubmissionsCount: Int,
        val weeklyQuizParticipationPercent: Int,
        val weeklyQuizAccuracyPercent: Int,
        val weeklyStarsTotal: Int,
        val topStarCategories: List<CategoryStarRank>,
        val suggestedTitle: String,
        val suggestedBody: String
    ) {
        val hasAnyActivity: Boolean
            get() = weeklyBooksCompleted > 0 || weeklyQuizSubmissionsCount > 0 || weeklyStarsTotal > 0
    }

    /**
     * Bulunulan haftanın Pazartesi 00:00 başlangıç zamanını milisaniye olarak hesaplar.
     */
    fun computeWeekStartMs(nowMs: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            firstDayOfWeek = Calendar.MONDAY
            val dayOfWeek = get(Calendar.DAY_OF_WEEK)
            val daysFromMonday = when (dayOfWeek) {
                Calendar.SUNDAY -> 6
                else -> (dayOfWeek - Calendar.MONDAY).coerceAtLeast(0)
            }
            add(Calendar.DAY_OF_YEAR, -daysFromMonday)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    /**
     * Cihazdaki yerel önbelleklerden (0 Firestore okuması) haftalık sınıf bültenini hazırlar.
     */
    fun buildFromLocalCaches(
        context: Context,
        classRoom: ClassRoom,
        students: List<Student>,
        nowMs: Long = System.currentTimeMillis()
    ): WeeklyClassroomSummary {
        val classId = classRoom.id
        val starRecords = StarRewardPersistenceHelper.loadStarRecords(context, classId)
        val readingRecords = LibraryPersistenceHelper.loadReadingRecords(context, classId)
        val dailyQuizzes = DailyQuizPersistenceHelper.loadQuizzes(context, classId)
        val dailySubmissions = DailyQuizPersistenceHelper.loadSubmissions(context, classId)

        return buildWeeklySummary(
            classRoom = classRoom,
            students = students,
            starRecords = starRecords,
            readingRecords = readingRecords,
            dailyQuizzes = dailyQuizzes,
            dailyQuizSubmissions = dailySubmissions,
            nowMs = nowMs
        )
    }

    /**
     * Saf Kotlin haftalık sınıf özeti hesaplayıcı (JVM birim testleriyle doğrudan doğrulanabilir).
     */
    fun buildWeeklySummary(
        classRoom: ClassRoom,
        students: List<Student>,
        starRecords: List<StarRewardRecord>,
        readingRecords: List<ReadingRecord>,
        dailyQuizzes: List<DailyQuiz>,
        dailyQuizSubmissions: List<DailyQuizSubmission>,
        nowMs: Long = System.currentTimeMillis()
    ): WeeklyClassroomSummary {
        val weekStartMs = computeWeekStartMs(nowMs)
        val trLocale = Locale.forLanguageTag("tr")
        val dayMonthFmt = SimpleDateFormat("d MMMM", trLocale)
        val weekRangeLabel = "${dayMonthFmt.format(Date(weekStartMs))} – ${dayMonthFmt.format(Date(nowMs))}"
        val weekStartDateKey = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date(weekStartMs))
        val todayDateKey = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date(nowMs))

        val activeStudentIds = students.map { it.id }.toSet()
        val effectiveStudentCount = students.size.coerceAtLeast(1)

        // 1. Haftalık Kitap Okuma
        val weeklyReading = readingRecords.filter { rec ->
            rec.endDate in weekStartMs..nowMs &&
                (activeStudentIds.isEmpty() || rec.studentId in activeStudentIds)
        }
        val weeklyBooksCompleted = weeklyReading.size
        val weeklyPagesRead = weeklyReading.sumOf { it.pageCount.coerceAtLeast(0) }
        val uniqueReadersCount = weeklyReading.map { it.studentId }.filter { it.isNotBlank() }.distinct().size

        // 2. Haftalık Günün Soruları
        val weeklyQuizzes = dailyQuizzes.filter { quiz ->
            (quiz.publishDateKey in weekStartDateKey..todayDateKey) ||
                (quiz.createdAt in weekStartMs..nowMs && quiz.publishDateKey <= todayDateKey)
        }
        val weeklyQuizIds = weeklyQuizzes.map { it.id }.toSet()
        val weeklySubs = dailyQuizSubmissions.filter { sub ->
            val inStudentScope = activeStudentIds.isEmpty() || sub.studentId in activeStudentIds
            val inTimeScope = sub.completedAt in weekStartMs..nowMs || sub.quizId in weeklyQuizIds
            inStudentScope && inTimeScope
        }
        val weeklyQuizSubmissionsCount = weeklySubs.size
        val activeQuizCount = maxOf(
            weeklyQuizzes.size,
            weeklySubs.map { it.quizId }.filter { it.isNotBlank() }.distinct().size
        )
        val weeklyQuizParticipationPercent = if (activeQuizCount > 0 && students.isNotEmpty()) {
            val expectedPairs = activeQuizCount * effectiveStudentCount
            val distinctPairs = weeklySubs.map { "${it.quizId}_${it.studentId}" }.distinct().size
            ((distinctPairs * 100.0) / expectedPairs).roundToInt().coerceIn(0, 100)
        } else {
            0
        }
        val totalQuizQuestions = weeklySubs.sumOf { it.totalQuestions.coerceAtLeast(0) }
        val totalQuizCorrect = weeklySubs.sumOf { it.correctCount.coerceAtLeast(0) }
        val weeklyQuizAccuracyPercent = if (totalQuizQuestions > 0) {
            ((totalQuizCorrect * 100.0) / totalQuizQuestions).roundToInt().coerceIn(0, 100)
        } else {
            0
        }

        // 3. Haftalık Yıldız Dağılımı
        val weeklyStars = starRecords.filter { rec ->
            rec.timestamp in weekStartMs..nowMs &&
                rec.starCount > 0 &&
                (activeStudentIds.isEmpty() || rec.studentId in activeStudentIds)
        }
        val weeklyStarsTotal = weeklyStars.sumOf { it.starCount }
        val byCat = LinkedHashMap<String, Int>()
        weeklyStars.forEach { rec ->
            val cat = StarCategory.findById(rec.categoryId)
            byCat[cat.id] = (byCat[cat.id] ?: 0) + rec.starCount
        }
        val topStarCategories = byCat.entries
            .sortedByDescending { it.value }
            .take(3)
            .map { (catId, count) ->
                val cat = StarCategory.findById(catId)
                CategoryStarRank(
                    categoryId = cat.id,
                    categoryName = cat.name,
                    starCount = count
                )
            }

        // 4. Sıcak ve KVKK Uyumlu Duyuru Metni (Bireysel öğrenci ismi içermez)
        val classLabel = "${classRoom.gradeLevel}/${classRoom.section}".trim('/').ifBlank { "Sınıfımız" }
        val suggestedTitle = "🌟 $classLabel Haftalık Sınıf Özeti ($weekRangeLabel)"

        val bodyLines = mutableListOf<String>()
        bodyLines.add("Sevgili velilerimiz,")
        bodyLines.add("$weekRangeLabel haftasını sınıfça verimli ve keyifli bir şekilde tamamladık. İşte bu haftadan öne çıkan sınıf özetimiz:")
        bodyLines.add("")

        if (weeklyBooksCompleted > 0) {
            val pagesPart = if (weeklyPagesRead > 0) " (toplam $weeklyPagesRead sayfa)" else ""
            bodyLines.add("📚 Kitap Okuma: Bu hafta sınıfımızda $weeklyBooksCompleted kitap bitirildi$pagesPart.")
        } else {
            bodyLines.add("📚 Kitap Okuma: Yeni haftada okuma alışkanlığımızı daha da güçlendirmek için kitaplık takibimizi sürdüreceğiz.")
        }

        if (weeklyQuizSubmissionsCount > 0) {
            val accPart = if (weeklyQuizAccuracyPercent > 0) ", sınıf doğruluk oranımız %$weeklyQuizAccuracyPercent olarak gerçekleşti" else ""
            val partText = if (weeklyQuizParticipationPercent > 0) "%$weeklyQuizParticipationPercent katılım sağlandı" else "$weeklyQuizSubmissionsCount görev tamamlandı"
            bodyLines.add("⭐ Günün Soruları: $activeQuizCount görevde $partText$accPart.")
        } else if (weeklyQuizzes.isNotEmpty()) {
            bodyLines.add("⭐ Günün Soruları: Bu hafta ${weeklyQuizzes.size} yeni etkinlik paylaşıldı; hafta sonu birlikte tamamlayabilirsiniz.")
        }

        if (weeklyStarsTotal > 0) {
            val topHighlight = when (topStarCategories.size) {
                0 -> ""
                1 -> " En çok ${topStarCategories[0].categoryName} alanında yıldızlarımız parladı."
                else -> " En çok ${topStarCategories[0].categoryName} ve ${topStarCategories[1].categoryName} alanlarında yıldızlarımız parladı."
            }
            bodyLines.add("🏅 Sınıf Yıldızları: Öğrencilerimiz bu hafta toplam $weeklyStarsTotal yıldız kazandı.$topHighlight")
        }

        bodyLines.add("")
        bodyLines.add("Çocuklarımızın emeği ve siz değerli velilerimizin desteği için çok teşekkür eder, güzel bir hafta sonu dileriz.")
        if (classRoom.teacherName.isNotBlank()) {
            bodyLines.add("— ${classRoom.teacherName}")
        }

        return WeeklyClassroomSummary(
            weekStartMs = weekStartMs,
            weekEndMs = nowMs,
            weekRangeLabel = weekRangeLabel,
            studentCount = students.size,
            weeklyBooksCompleted = weeklyBooksCompleted,
            weeklyPagesRead = weeklyPagesRead,
            uniqueReadersCount = uniqueReadersCount,
            weeklyQuizzesCount = activeQuizCount,
            weeklyQuizSubmissionsCount = weeklyQuizSubmissionsCount,
            weeklyQuizParticipationPercent = weeklyQuizParticipationPercent,
            weeklyQuizAccuracyPercent = weeklyQuizAccuracyPercent,
            weeklyStarsTotal = weeklyStarsTotal,
            topStarCategories = topStarCategories,
            suggestedTitle = suggestedTitle,
            suggestedBody = bodyLines.joinToString("\n")
        )
    }
}
