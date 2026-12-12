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
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Cuma / hafta sonu için mevcut cihaz içi yerel önbellekten
 * sıcak, KVKK uyumlu (öğrenci ismi içermeyen) Haftalık Sınıf Özeti veli bülteni oluşturur.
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
        val classLabel: String = "",
        val teacherName: String = "",
        val studentCount: Int,
        val weeklyBooksCompleted: Int,
        val weeklyPagesRead: Int,
        val uniqueReadersCount: Int,
        val weeklyQuizzesCount: Int,
        val weeklyQuizSubmissionsCount: Int,
        val weeklyUniqueQuizParticipantsCount: Int = 0,
        val catchUpQuizSubmissionsCount: Int = 0,
        val weeklyQuizParticipationPercent: Int,
        val weeklyQuizAccuracyPercent: Int,
        val weeklyStarsTotal: Int,
        val topStarCategories: List<CategoryStarRank>,
        val suggestedTitle: String,
        val suggestedBody: String
    ) {
        val hasAnyActivity: Boolean
            get() = weeklyBooksCompleted > 0 ||
                weeklyQuizSubmissionsCount > 0 ||
                catchUpQuizSubmissionsCount > 0 ||
                weeklyStarsTotal > 0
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
     * Sayıları Türkçe binlik ayracıyla biçimlendirir (örn: 5242 -> "5.242").
     */
    fun formatTrNumber(value: Int): String {
        val symbols = DecimalFormatSymbols(Locale.forLanguageTag("tr")).apply {
            groupingSeparator = '.'
            decimalSeparator = ','
        }
        return DecimalFormat("#,###", symbols).format(value.coerceAtLeast(0))
    }

    /**
     * Dar özet kartlarında kesilmemesi için uzun kategori adlarını sadeleştirir.
     */
    fun shortCategoryLabel(categoryName: String): String {
        val trimmed = categoryName.trim()
        return when {
            trimmed.equals("Sorumluluk Sahibi Öğrenci", ignoreCase = true) -> "Sorumluluk"
            trimmed.equals("Yardımlaşma ve Paylaşma", ignoreCase = true) -> "Yardımlaşma"
            trimmed.equals("Düzenli ve Temiz Çalışma", ignoreCase = true) -> "Düzen & Temizlik"
            trimmed.equals("Öğretmen Özel Ödülü", ignoreCase = true) -> "Öğretmen Özel"
            trimmed.length > 16 -> trimmed.substringBefore(" ").take(16)
            else -> trimmed
        }
    }

    /**
     * Canlı çözüm penceresinin (en yeni 90 çözüm) dışına düşebilecek bu haftaki görevlerin ID'lerini döndürür.
     * Haftalık özet açıldığında eksik kalan Pazartesi/Salı çözümleri 5 dk önbellekli olarak tamamlanabilir.
     */
    fun findWeeklyQuizIdsNeedingCloudSync(
        context: Context,
        classId: String,
        nowMs: Long = System.currentTimeMillis()
    ): List<String> {
        val weekStartMs = computeWeekStartMs(nowMs)
        val weekStartDateKey = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date(weekStartMs))
        val todayDateKey = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date(nowMs))

        val quizzes = DailyQuizPersistenceHelper.loadQuizzes(context, classId)
        if (quizzes.size <= 2) return emptyList()
        val newestTwoIds = quizzes.take(2).map { it.id }.toSet()

        return quizzes
            .filter { q -> q.publishDateKey.trim() in weekStartDateKey..todayDateKey }
            .map { it.id }
            .filter { it.isNotBlank() && it !in newestTwoIds }
            .distinct()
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
     *
     * Günün Soruları katılım hesabı:
     * - Yalnızca bu hafta yayınlanan (`publishDateKey in weekStartDateKey..todayDateKey`) görevler üzerinden hesaplanır.
     * - Önceki haftalardan kalma görevlerin bu hafta yapılan telafi/ek çözümleri ayrı sayılır;
     *   haftalık katılım paydasını şişirerek oranı yapay olarak düşürmez.
     * - Bugün yeni yayınlanmış ve henüz hiç çözülmemiş bir görev, katılım ortalamasını haksız yere aşağı çekmez.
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

        // 2. Haftalık Günün Soruları (Doğru kapsam + telafi çözümleri ayrı)
        val scopedSubmissions = dailyQuizSubmissions.filter { sub ->
            activeStudentIds.isEmpty() || sub.studentId in activeStudentIds
        }

        // Bu hafta yayınlanan görevler (yalnızca publishDateKey bu hafta olanlar)
        val weeklyPublishedQuizzes = dailyQuizzes.filter { quiz ->
            val key = quiz.publishDateKey.trim()
            key.length == 10 && key in weekStartDateKey..todayDateKey
        }
        val weeklyPublishedIds = weeklyPublishedQuizzes.map { it.id }.toSet()

        // Bu haftanın görevlerine ait tüm öğrenci çözümleri (hafta içi/sonu senkron saatinden bağımsız)
        val weeklyPublishedSubsByQuiz = scopedSubmissions
            .filter { it.quizId in weeklyPublishedIds }
            .groupBy { it.quizId }

        // Bugün yeni açılmış ve henüz 0 çözüm almış görevleri katılım paydasına dahil etme
        val scoredWeeklyQuizzes = weeklyPublishedQuizzes.filter { quiz ->
            val hasSubs = !weeklyPublishedSubsByQuiz[quiz.id].isNullOrEmpty()
            hasSubs || quiz.publishDateKey.trim() < todayDateKey
        }
        val scoredQuizIds = scoredWeeklyQuizzes.map { it.id }.toSet()

        val primaryWeeklySubs: List<DailyQuizSubmission>
        val catchUpSubs: List<DailyQuizSubmission>
        val reportedQuizCount: Int
        val weeklyQuizParticipationPercent: Int

        if (scoredWeeklyQuizzes.isNotEmpty()) {
            primaryWeeklySubs = scopedSubmissions.filter { it.quizId in scoredQuizIds }
            // Geçmiş haftaların görevlerine bu hafta yapılan telafi / ek çözümler
            catchUpSubs = scopedSubmissions.filter { sub ->
                sub.quizId !in weeklyPublishedIds && sub.completedAt in weekStartMs..nowMs
            }
            reportedQuizCount = scoredWeeklyQuizzes.size
            val expectedPairs = scoredWeeklyQuizzes.size * effectiveStudentCount
            val distinctPairs = primaryWeeklySubs
                .map { "${it.quizId}_${it.studentId}" }
                .distinct()
                .size
            weeklyQuizParticipationPercent = if (students.isNotEmpty() && expectedPairs > 0) {
                ((distinctPairs * 100.0) / expectedPairs).roundToInt().coerceIn(0, 100)
            } else {
                0
            }
        } else {
            // Bu hafta yeni görev yayınlanmamış ama önceki çok-günlü/süresiz görevler çözülmüşse
            val solvedThisWeek = scopedSubmissions.filter { it.completedAt in weekStartMs..nowMs }
            val solvedQuizIds = solvedThisWeek.map { it.quizId }.filter { it.isNotBlank() }.distinct()
            primaryWeeklySubs = solvedThisWeek
            catchUpSubs = emptyList()
            reportedQuizCount = solvedQuizIds.size
            val uniqueStudents = solvedThisWeek.map { it.studentId }.filter { it.isNotBlank() }.distinct().size
            weeklyQuizParticipationPercent = if (students.isNotEmpty() && uniqueStudents > 0) {
                ((uniqueStudents * 100.0) / effectiveStudentCount).roundToInt().coerceIn(0, 100)
            } else {
                0
            }
        }

        val weeklyQuizSubmissionsCount = primaryWeeklySubs
            .map { "${it.quizId}_${it.studentId}" }
            .distinct()
            .size
        val catchUpQuizSubmissionsCount = catchUpSubs
            .map { "${it.quizId}_${it.studentId}" }
            .distinct()
            .size
        val weeklyUniqueQuizParticipantsCount = (primaryWeeklySubs + catchUpSubs)
            .map { it.studentId }
            .filter { it.isNotBlank() }
            .distinct()
            .size

        val accuracyBasisSubs = if (primaryWeeklySubs.isNotEmpty()) primaryWeeklySubs else catchUpSubs
        val totalQuizQuestions = accuracyBasisSubs.sumOf { it.totalQuestions.coerceAtLeast(0) }
        val totalQuizCorrect = accuracyBasisSubs.sumOf { it.correctCount.coerceAtLeast(0) }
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

        // 4. Sıcak, Açıklayıcı ve Profesyonel Veli Bülteni Metni (KVKK Uyumlu — Bireysel isim içermez)
        val classLabel = "${classRoom.gradeLevel}/${classRoom.section}".trim('/').ifBlank { "Sınıfımız" }
        val suggestedTitle = "✨ $classLabel Haftalık Sınıf Bülteni • $weekRangeLabel"

        val bodyLines = mutableListOf<String>()
        bodyLines.add("Değerli velilerimiz,")
        bodyLines.add("")
        bodyLines.add(
            "$weekRangeLabel haftasını sınıfça güzel bir tempo, merak ve emekle tamamladık. " +
                "Çocuklarımızın bu haftaki ortak gelişim tablosunu sizlerle paylaşmak isteriz:"
        )
        bodyLines.add("")
        bodyLines.add("━━━━━━━━━━━━━━━━━━")

        // Kitap Okuma Bloğu
        bodyLines.add("📚 KİTAP OKUMA")
        if (weeklyBooksCompleted > 0) {
            val pagesPart = if (weeklyPagesRead > 0) " (toplam ${formatTrNumber(weeklyPagesRead)} sayfa)" else ""
            bodyLines.add("• Bu hafta sınıfça ${formatTrNumber(weeklyBooksCompleted)} kitap tamamladık$pagesPart.")
            if (uniqueReadersCount > 0 && students.isNotEmpty()) {
                bodyLines.add("• Okuma etkinliğimize $uniqueReadersCount öğrencimiz aktif olarak katıldı.")
            }
        } else {
            bodyLines.add("• Yeni haftada okuma alışkanlığımızı güçlendirmek için sınıf kitaplığı takibimizi sürdüreceğiz.")
        }

        // Günün Soruları Bloğu
        if (weeklyQuizSubmissionsCount > 0 || weeklyPublishedQuizzes.isNotEmpty() || catchUpQuizSubmissionsCount > 0) {
            bodyLines.add("")
            bodyLines.add("🧠 GÜNÜN SORULARI")
            if (weeklyQuizSubmissionsCount > 0) {
                val accText = if (weeklyQuizAccuracyPercent > 0) {
                    " ve %$weeklyQuizAccuracyPercent sınıf doğruluk oranına ulaştık"
                } else {
                    ""
                }
                val partText = if (weeklyQuizParticipationPercent > 0) {
                    "%$weeklyQuizParticipationPercent ortalama katılım"
                } else {
                    "${formatTrNumber(weeklyQuizSubmissionsCount)} çözüm"
                }
                bodyLines.add("• Bu haftaki $reportedQuizCount görevde $partText$accText.")
                val detailParts = mutableListOf<String>()
                detailParts.add("Toplam ${formatTrNumber(weeklyQuizSubmissionsCount)} görev tamamlandı")
                if (catchUpQuizSubmissionsCount > 0) {
                    detailParts.add("+$catchUpQuizSubmissionsCount önceki haftalardan telafi çözümü yapıldı")
                }
                bodyLines.add("• ${detailParts.joinToString("; ")}.")
            } else {
                bodyLines.add(
                    "• Bu hafta ${weeklyPublishedQuizzes.size} yeni etkinlik paylaşıldı; hafta sonu birlikte keyifle tamamlayabilirsiniz."
                )
            }
        }

        // Sınıf Yıldızları Bloğu
        if (weeklyStarsTotal > 0) {
            bodyLines.add("")
            bodyLines.add("🏅 SINIF YILDIZLARI")
            bodyLines.add("• Öğrencilerimiz bu hafta toplam ${formatTrNumber(weeklyStarsTotal)} yıldız kazandı.")
            val topHighlight = when (topStarCategories.size) {
                0 -> null
                1 -> "En çok ${topStarCategories[0].categoryName} alanında yıldızlarımız parladı."
                else -> "En çok ${topStarCategories[0].categoryName} ve ${topStarCategories[1].categoryName} alanlarında öne çıktık."
            }
            if (topHighlight != null) {
                bodyLines.add("• $topHighlight")
            }
        }

        bodyLines.add("━━━━━━━━━━━━━━━━━━")
        bodyLines.add("")
        bodyLines.add(
            "Çocuklarımızın gayreti ve siz değerli velilerimizin desteği için gönülden teşekkür eder, " +
                "huzurlu ve keyifli bir hafta sonu dileriz."
        )
        if (classRoom.teacherName.isNotBlank()) {
            bodyLines.add("")
            bodyLines.add("Sevgilerle,")
            bodyLines.add("${classRoom.teacherName} • $classLabel Sınıf Öğretmeni")
        }

        return WeeklyClassroomSummary(
            weekStartMs = weekStartMs,
            weekEndMs = nowMs,
            weekRangeLabel = weekRangeLabel,
            classLabel = classLabel,
            teacherName = classRoom.teacherName,
            studentCount = students.size,
            weeklyBooksCompleted = weeklyBooksCompleted,
            weeklyPagesRead = weeklyPagesRead,
            uniqueReadersCount = uniqueReadersCount,
            weeklyQuizzesCount = reportedQuizCount,
            weeklyQuizSubmissionsCount = weeklyQuizSubmissionsCount,
            weeklyUniqueQuizParticipantsCount = weeklyUniqueQuizParticipantsCount,
            catchUpQuizSubmissionsCount = catchUpQuizSubmissionsCount,
            weeklyQuizParticipationPercent = weeklyQuizParticipationPercent,
            weeklyQuizAccuracyPercent = weeklyQuizAccuracyPercent,
            weeklyStarsTotal = weeklyStarsTotal,
            topStarCategories = topStarCategories,
            suggestedTitle = suggestedTitle,
            suggestedBody = bodyLines.joinToString("\n")
        )
    }
}
