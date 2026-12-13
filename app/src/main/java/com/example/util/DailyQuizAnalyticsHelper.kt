package com.example.util

import com.example.data.model.DailyQuestionAnswerRecord
import com.example.data.model.DailyQuestionType
import com.example.data.model.DailyQuiz
import com.example.data.model.DailyQuizQuestion
import com.example.data.model.DailyQuizSubmission
import com.example.data.model.StarCategory
import com.example.data.model.StarRewardRecord
import com.example.data.model.Student
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

/**
 * Günün Yıldızlı Soruları puanlama, tarih yayın durumu, yıldız ödül planlama ve
 * birikimli (kümülatif) kategori başarı analizi saf iş mantığı motoru.
 */
object DailyQuizAnalyticsHelper {

    enum class QuizLifecycleStatus(val label: String) {
        ACTIVE_TODAY("Yıldızlı Süre Aktif"),
        SCHEDULED("İleri Tarihe Planlandı"),
        PAST("Süresi Doldu")
    }

    enum class MasteryPeriod(val label: String) {
        WEEK("Bu Hafta"),
        MONTH("Bu Ay"),
        ALL("Tüm Zamanlar")
    }

    enum class MasteryLevel(val label: String) {
        STRONG("Güçlü"),
        DEVELOPING("Gelişiyor"),
        NEEDS_SUPPORT("Desteklenmeli"),
        NO_DATA("Henüz Veri Yok")
    }

    enum class ClassMasterySortMode(val label: String) {
        SUPPORT_FIRST("Destek Gerekenler Üstte"),
        STUDENT_NUMBER("Öğrenci No"),
        ACCURACY_DESC("Başarı % (Yüksekten)")
    }

    data class CategoryMasteryStat(
        val categoryId: String,
        val categoryName: String,
        val totalQuestions: Int,
        val correctCount: Int,
        val wrongCount: Int,
        val accuracyPercent: Int,
        val totalStarsEarned: Int,
        val level: MasteryLevel
    )

    data class StudentMasterySummary(
        val student: Student,
        val totalQuestions: Int,
        val correctCount: Int,
        val wrongCount: Int,
        val accuracyPercent: Int,
        val completedQuizCount: Int,
        val totalStarsEarned: Int,
        val streakDays: Int,
        val categoryStats: List<CategoryMasteryStat>,
        val strongestCategory: CategoryMasteryStat?,
        val supportNeededCategory: CategoryMasteryStat?,
        val level: MasteryLevel
    )

    data class WrongAnswerStudentDetail(
        val studentId: String,
        val studentName: String,
        val studentNumber: String,
        val selectedAnswerLabel: String
    )

    data class WrongAnswerGroup(
        val selectedAnswerLabel: String,
        val optionDetailText: String = "",
        val students: List<WrongAnswerStudentDetail>
    ) {
        val count: Int get() = students.size
    }

    data class QuestionDifficultyStat(
        val questionIndex: Int,
        val question: DailyQuizQuestion,
        val totalAnswered: Int,
        val correctCount: Int,
        val wrongCount: Int,
        val accuracyPercent: Int,
        val correctAnswerLabel: String = "",
        val correctAnswerDetailText: String = "",
        val wrongAnswerDetails: List<WrongAnswerStudentDetail> = emptyList(),
        val wrongAnswerGroups: List<WrongAnswerGroup> = emptyList()
    )

    data class DailyQuizReportSummary(
        val quiz: DailyQuiz,
        val solvedSubmissions: List<DailyQuizSubmission>,
        val unsolvedStudents: List<Student>,
        val totalStudents: Int,
        val participationPercent: Int,
        val averageAccuracyPercent: Int,
        val totalStarsDistributed: Int,
        val fullScoreCount: Int,
        val questionStats: List<QuestionDifficultyStat>
    )

    data class SubmissionAwardPlan(
        val submission: DailyQuizSubmission,
        val starRecords: List<StarRewardRecord>
    )

    fun todayDateKey(nowMs: Long = System.currentTimeMillis()): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date(nowMs))
    }

    fun formatDateKeyForDisplay(dateKey: String): String {
        return try {
            val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).parse(dateKey)
            if (parsed != null) {
                SimpleDateFormat("dd.MM.yyyy", Locale.forLanguageTag("tr")).format(parsed)
            } else dateKey
        } catch (_: Exception) {
            dateKey
        }
    }

    fun formatDateKeyWithDayName(dateKey: String): String {
        return try {
            val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).parse(dateKey)
            if (parsed != null) {
                SimpleDateFormat("d MMMM EEEE", Locale.forLanguageTag("tr")).format(parsed)
            } else dateKey
        } catch (_: Exception) {
            dateKey
        }
    }

    fun parseDisplayDateToDateKey(displayDate: String, fallbackNowMs: Long = System.currentTimeMillis()): String {
        return try {
            val parsed = SimpleDateFormat("dd.MM.yyyy", Locale.forLanguageTag("tr")).parse(displayDate.trim())
            if (parsed != null) {
                SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(parsed)
            } else todayDateKey(fallbackNowMs)
        } catch (_: Exception) {
            todayDateKey(fallbackNowMs)
        }
    }

    fun isUnlimitedEndDateKey(endDateKey: String?): Boolean {
        return endDateKey?.trim() == DailyQuiz.UNLIMITED_END_DATE_KEY
    }

    fun resolveEffectiveEndDateKey(publishDateKey: String, endDateKey: String?): String {
        val cleanEnd = endDateKey?.trim().orEmpty()
        if (cleanEnd == DailyQuiz.UNLIMITED_END_DATE_KEY) return DailyQuiz.UNLIMITED_END_DATE_KEY
        return if (cleanEnd.length == 10 && cleanEnd >= publishDateKey) cleanEnd else publishDateKey
    }

    fun addDaysToDateKey(dateKey: String, daysToAdd: Int): String {
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT)
            val parsed = sdf.parse(dateKey) ?: return dateKey
            val cal = Calendar.getInstance().apply {
                time = parsed
                add(Calendar.DAY_OF_YEAR, daysToAdd)
            }
            sdf.format(cal.time)
        } catch (_: Exception) {
            dateKey
        }
    }

    /**
     * İki "yyyy-MM-dd" tarihi arasındaki gün farkını döndürür (end - start).
     * Aynı gün ise 0, ertesi gün ise 1 döner.
     */
    fun daysBetweenDateKeys(startDateKey: String, endDateKey: String): Int {
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT)
            val s = sdf.parse(startDateKey)?.time ?: return 0
            val e = sdf.parse(endDateKey)?.time ?: return 0
            ((e - s).toDouble() / 86_400_000.0).roundToInt()
        } catch (_: Exception) {
            0
        }
    }

    fun formatDateRangeForDisplay(publishDateKey: String, endDateKey: String? = null): String {
        val effectiveEnd = resolveEffectiveEndDateKey(publishDateKey, endDateKey)
        val startDisp = formatDateKeyForDisplay(publishDateKey)
        return when {
            isUnlimitedEndDateKey(effectiveEnd) -> "$startDisp • Süresiz"
            effectiveEnd > publishDateKey -> "$startDisp – ${formatDateKeyForDisplay(effectiveEnd)}"
            else -> startDisp
        }
    }

    fun formatDeadlineCountdownLabel(endDateKey: String, todayKey: String = todayDateKey()): String {
        if (isUnlimitedEndDateKey(endDateKey)) return "Süresiz"
        val diff = daysBetweenDateKeys(todayKey, endDateKey)
        return when {
            diff < 0 -> "Süresi Doldu (${formatDateKeyForDisplay(endDateKey)})"
            diff == 0 -> "Bugün Son Gün!"
            diff == 1 -> "Yarın Son Gün (${formatDateKeyForDisplay(endDateKey)})"
            else -> "Son Gün: ${formatDateKeyForDisplay(endDateKey)} ($diff gün kaldı)"
        }
    }

    fun getQuizLifecycleStatus(publishDateKey: String, todayKey: String = todayDateKey()): QuizLifecycleStatus {
        return getQuizLifecycleStatus(
            publishDateKey = publishDateKey,
            endDateKey = publishDateKey,
            todayKey = todayKey
        )
    }

    fun getQuizLifecycleStatus(
        publishDateKey: String,
        endDateKey: String?,
        todayKey: String = todayDateKey()
    ): QuizLifecycleStatus {
        val effectiveEnd = resolveEffectiveEndDateKey(publishDateKey, endDateKey)
        return when {
            todayKey < publishDateKey -> QuizLifecycleStatus.SCHEDULED
            isUnlimitedEndDateKey(effectiveEnd) || todayKey <= effectiveEnd -> QuizLifecycleStatus.ACTIVE_TODAY
            else -> QuizLifecycleStatus.PAST
        }
    }

    fun getQuizLifecycleStatus(quiz: DailyQuiz, todayKey: String = todayDateKey()): QuizLifecycleStatus {
        return getQuizLifecycleStatus(
            publishDateKey = quiz.publishDateKey,
            endDateKey = quiz.effectiveEndDateKey,
            todayKey = todayKey
        )
    }

    /**
     * Veli ekranında bugün yıldızlı süresi aktif olan görevleri döndürür
     * (publishDateKey <= todayKey <= effectiveEndDateKey; ileri tarihli planlanmışlar gizlenir).
     */
    fun findActiveTodayQuizzes(
        quizzes: List<DailyQuiz>,
        todayKey: String = todayDateKey()
    ): List<DailyQuiz> {
        return quizzes
            .filter {
                it.questions.isNotEmpty() &&
                    todayKey >= it.publishDateKey &&
                    todayKey <= it.effectiveEndDateKey
            }
            .sortedWith(compareByDescending<DailyQuiz> { it.createdAt }.thenByDescending { it.updatedAt })
    }

    /**
     * Veli arşivinde yıldızlı bitiş süresi dolmuş (effectiveEndDateKey < todayKey) görevleri döndürür.
     */
    fun findPastPublishedQuizzes(
        quizzes: List<DailyQuiz>,
        todayKey: String = todayDateKey()
    ): List<DailyQuiz> {
        return quizzes
            .filter { it.questions.isNotEmpty() && it.effectiveEndDateKey < todayKey }
            .sortedWith(
                compareByDescending<DailyQuiz> { it.effectiveEndDateKey }
                    .thenByDescending { it.publishDateKey }
                    .thenByDescending { it.updatedAt }
            )
    }

    /**
     * Görevin yıldızlı bitiş günü geçmiş mi (telafi çözümü mü) kontrol eder.
     */
    fun isQuizLate(
        publishDateKey: String,
        referenceDateKey: String = todayDateKey()
    ): Boolean {
        return isQuizLate(
            publishDateKey = publishDateKey,
            endDateKey = publishDateKey,
            referenceDateKey = referenceDateKey
        )
    }

    fun isQuizLate(
        publishDateKey: String,
        endDateKey: String?,
        referenceDateKey: String = todayDateKey()
    ): Boolean {
        val effectiveEnd = resolveEffectiveEndDateKey(publishDateKey, endDateKey)
        if (isUnlimitedEndDateKey(effectiveEnd)) return false
        return effectiveEnd.isNotBlank() && effectiveEnd < referenceDateKey
    }

    fun isQuizLate(
        quiz: DailyQuiz,
        referenceDateKey: String = todayDateKey()
    ): Boolean {
        return isQuizLate(
            publishDateKey = quiz.publishDateKey,
            endDateKey = quiz.effectiveEndDateKey,
            referenceDateKey = referenceDateKey
        )
    }

    /**
     * Birden fazla aktif görev bulunduğunda veli ekranında henüz çözülmemiş
     * yıldızlı görevleri her zaman en üstte (en yeni eklenen en başta) sıralar.
     */
    fun sortTodayQuizzesForParent(
        todayQuizzes: List<DailyQuiz>,
        solvedQuizIds: Set<String>
    ): List<DailyQuiz> {
        return todayQuizzes.sortedWith(
            compareBy<DailyQuiz> { it.id in solvedQuizIds }
                .thenByDescending { it.createdAt }
                .thenByDescending { it.updatedAt }
        )
    }

    /**
     * Yıldızlı süresi dolmuş ancak öğrenci tarafından henüz çözülmemiş telafi görevlerini
     * en yeniden eskiye sıralı olarak döndürür.
     */
    fun findMissedPastQuizzes(
        quizzes: List<DailyQuiz>,
        solvedQuizIds: Set<String>,
        todayKey: String = todayDateKey()
    ): List<DailyQuiz> {
        return findPastPublishedQuizzes(quizzes, todayKey)
            .filterNot { it.id in solvedQuizIds }
    }

    /**
     * Görevleri görev tarihine (publishDateKey, ardından bitiş tarihi ve oluşturulma zamanı)
     * göre en yeniden en eskiye sıralar.
     */
    fun sortQuizzesNewestFirst(quizzes: List<DailyQuiz>): List<DailyQuiz> {
        return quizzes
            .distinctBy { it.id }
            .sortedWith(
                compareByDescending<DailyQuiz> { it.publishDateKey }
                    .thenByDescending { it.createdAt }
                    .thenByDescending { it.updatedAt }
            )
    }

    data class ParentQuizStatusPartitions(
        val pendingToday: List<DailyQuiz> = emptyList(),
        val pendingMissed: List<DailyQuiz> = emptyList(),
        val solved: List<DailyQuiz> = emptyList()
    ) {
        val totalPendingCount: Int get() = pendingToday.size + pendingMissed.size
        val allPublished: List<DailyQuiz> get() = pendingToday + pendingMissed + solved
    }

    /**
     * Veli ekranı için yayınlanmış (publishDateKey <= todayKey) görevleri
     * "Bekleyen" (aktif yıldızlı + süresi geçen telafi) ve "Çözülmüş" sekmelerine ayırır;
     * her iki sekmede de görev tarihine göre en yeniden en eskiye sıralama uygular.
     */
    fun partitionParentQuizzesByStatus(
        quizzes: List<DailyQuiz>,
        solvedQuizIds: Set<String>,
        todayKey: String = todayDateKey()
    ): ParentQuizStatusPartitions {
        val published = quizzes
            .filter { it.questions.isNotEmpty() && it.publishDateKey <= todayKey }
            .distinctBy { it.id }
        val (solvedRaw, pendingRaw) = published.partition { it.id in solvedQuizIds }
        val pendingToday = sortQuizzesNewestFirst(
            pendingRaw.filter { todayKey <= it.effectiveEndDateKey }
        )
        val pendingMissed = sortQuizzesNewestFirst(
            pendingRaw.filter { it.effectiveEndDateKey < todayKey }
        )
        val solved = sortQuizzesNewestFirst(solvedRaw)
        return ParentQuizStatusPartitions(
            pendingToday = pendingToday,
            pendingMissed = pendingMissed,
            solved = solved
        )
    }

    /**
     * Metin tabanlı kısa cevabı Türkçe duyarlı biçimde normalize eder.
     */
    fun normalizeShortAnswer(raw: String): String {
        return raw.trim()
            .lowercase(Locale.forLanguageTag("tr"))
            .replace(Regex("[.,;:!?\"'()\\[\\]{}]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    /**
     * Tek bir soru için öğrencinin cevabının doğru olup olmadığını değerlendirir.
     * Kısa cevaplarda öğretmen virgül veya noktalı virgülle birden fazla geçerli yanıt tanımlayabilir
     * (örn. "56" veya "Mehmet Akif Ersoy, Mehmet Akif").
     */
    fun evaluateQuestionAnswer(
        question: DailyQuizQuestion,
        selectedOptionId: String?,
        typedAnswer: String
    ): Boolean {
        return when (question.type) {
            DailyQuestionType.MULTIPLE_CHOICE,
            DailyQuestionType.TRUE_FALSE -> {
                !selectedOptionId.isNullOrBlank() && selectedOptionId == question.correctOptionId
            }
            DailyQuestionType.SHORT_ANSWER -> {
                val studentNorm = normalizeShortAnswer(typedAnswer)
                if (studentNorm.isBlank()) return false
                val accepted = question.correctTextAnswer
                    .split(",", ";", "|")
                    .map { normalizeShortAnswer(it) }
                    .filter { it.isNotBlank() }
                accepted.any { it == studentNorm }
            }
        }
    }

    /**
     * Tamamlanan bir quizin cevap listesinden Submission kaydını ve her sorunun kendi
     * kategorisine (+ tam puan bonusu varsa bonus kategorisine) işlenecek StarRewardRecord
     * listesini tek seferde oluşturur.
     *
     * Kural: Görev belirlenen başlangıç–bitiş tarihleri arasında (dahil) çözüldüğünde
     * soru yıldızları ve varsa tam puan bonusu verilir. Bitiş tarihinden sonra yapılan
     * çözümler telafi sayılır; başarı istatistiklerine işlenir ancak yıldız ödülü 0 verilir.
     */
    fun buildSubmissionAndStarPlan(
        quiz: DailyQuiz,
        student: Student,
        answers: List<DailyQuestionAnswerRecord>,
        parentEmail: String,
        parentName: String,
        completedAt: Long = System.currentTimeMillis(),
        referenceDateKey: String = todayDateKey(completedAt)
    ): SubmissionAwardPlan {
        val isLate = isQuizLate(quiz, referenceDateKey)
        val questionById = quiz.questions.associateBy { it.id }
        val normalizedAnswers = answers.distinctBy { it.questionId }.map { rec ->
            val q = questionById[rec.questionId]
            val stars = if (!isLate && rec.isCorrect) (q?.starReward ?: rec.earnedStars).coerceAtLeast(1) else 0
            rec.copy(
                categoryId = q?.categoryId ?: rec.categoryId,
                earnedStars = stars
            )
        }

        val totalQuestions = quiz.questions.size
        val correctCount = normalizedAnswers.count { it.isCorrect }
        val wrongCount = (totalQuestions - correctCount).coerceAtLeast(0)
        val questionStarsEarned = if (isLate) 0 else normalizedAnswers.sumOf { it.earnedStars }
        val earnedFullBonus = !isLate &&
            quiz.bonusEnabled &&
            quiz.bonusStars > 0 &&
            totalQuestions > 0 &&
            correctCount == totalQuestions
        val bonusStarsEarned = if (earnedFullBonus) quiz.bonusStars else 0
        val totalStarsEarned = questionStarsEarned + bonusStarsEarned

        val submissionId = "${quiz.id}_${student.id}"
        val submission = DailyQuizSubmission(
            id = submissionId,
            quizId = quiz.id,
            classId = quiz.classId,
            publishDateKey = quiz.publishDateKey,
            studentId = student.id,
            studentName = student.fullName,
            studentNumber = student.studentNumber,
            submittedByParentEmail = parentEmail.trim().lowercase(Locale.ROOT),
            submittedByParentName = parentName.trim(),
            answers = normalizedAnswers,
            correctCount = correctCount,
            wrongCount = wrongCount,
            totalQuestions = totalQuestions,
            questionStarsEarned = questionStarsEarned,
            bonusStarsEarned = bonusStarsEarned,
            totalStarsEarned = totalStarsEarned,
            isLateSubmission = isLate,
            completedAt = completedAt
        )

        val starRecords = mutableListOf<StarRewardRecord>()
        if (!isLate) {
            val displayDate = formatDateKeyForDisplay(quiz.publishDateKey)

            // Her soru kategorisinden kazanılan yıldızları ilgili kategoriye ayrı ayrı işle
            normalizedAnswers
                .filter { it.isCorrect && it.earnedStars > 0 }
                .groupBy { it.categoryId }
                .forEach { (categoryId, catAnswers) ->
                    val cat = StarCategory.findById(categoryId)
                    val catStars = catAnswers.sumOf { it.earnedStars }
                    starRecords.add(
                        StarRewardRecord(
                            id = "dqstar_${quiz.id}_${student.id}_${cat.id}",
                            classId = quiz.classId,
                            studentId = student.id,
                            studentName = student.fullName,
                            studentNumber = student.studentNumber,
                            categoryId = cat.id,
                            categoryName = cat.name,
                            starCount = catStars,
                            note = "Günün Soruları ($displayDate • ${catAnswers.size} doğru)",
                            isLuckyBonus = false,
                            timestamp = completedAt
                        )
                    )
                }

            // Tam Puan Bonus Yıldızı
            if (bonusStarsEarned > 0) {
                val bonusCat = StarCategory.findById(quiz.bonusCategoryId)
                starRecords.add(
                    StarRewardRecord(
                        id = "dqbonus_${quiz.id}_${student.id}",
                        classId = quiz.classId,
                        studentId = student.id,
                        studentName = student.fullName,
                        studentNumber = student.studentNumber,
                        categoryId = bonusCat.id,
                        categoryName = bonusCat.name,
                        starCount = bonusStarsEarned,
                        note = "Günün Soruları Tam Puan Bonusu ($displayDate • $correctCount/$totalQuestions)",
                        isLuckyBonus = true,
                        timestamp = completedAt + 1L
                    )
                )
            }
        }

        return SubmissionAwardPlan(submission = submission, starRecords = starRecords)
    }

    fun classifyMasteryLevel(accuracyPercent: Int, totalQuestions: Int): MasteryLevel {
        if (totalQuestions <= 0) return MasteryLevel.NO_DATA
        return when {
            accuracyPercent >= 85 -> MasteryLevel.STRONG
            accuracyPercent >= 65 -> MasteryLevel.DEVELOPING
            else -> MasteryLevel.NEEDS_SUPPORT
        }
    }

    private fun filterSubmissionsByPeriod(
        submissions: List<DailyQuizSubmission>,
        period: MasteryPeriod,
        nowMs: Long
    ): List<DailyQuizSubmission> {
        if (period == MasteryPeriod.ALL) return submissions
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            when (period) {
                MasteryPeriod.WEEK -> add(Calendar.DAY_OF_YEAR, -6)
                MasteryPeriod.MONTH -> add(Calendar.DAY_OF_YEAR, -29)
                MasteryPeriod.ALL -> Unit
            }
        }
        val cutoffKey = todayDateKey(cal.timeInMillis)
        return submissions.filter { sub ->
            if (sub.publishDateKey.isNotBlank()) sub.publishDateKey >= cutoffKey
            else sub.completedAt >= cal.timeInMillis
        }
    }

    /**
     * Bir öğrencinin yalnızca gününde (zamanında) çözdüğü görevler üzerinden kaç gün üst üste
     * Günün Sorusu çözdüğünü hesaplar. Sonradan yapılan telafi çözümleri seriyi etkilemez.
     */
    fun calculateStreakDays(
        studentSubmissions: List<DailyQuizSubmission>,
        todayKey: String = todayDateKey()
    ): Int {
        val dateKeys = studentSubmissions
            .filterNot { it.isLateSubmission }
            .mapNotNull { it.publishDateKey.takeIf { k -> k.length == 10 } }
            .distinct()
            .sortedDescending()
        if (dateKeys.isEmpty()) return 0

        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT)
        val dates = dateKeys.mapNotNull {
            try { sdf.parse(it)?.time } catch (_: Exception) { null }
        }
        if (dates.isEmpty()) return 0

        val todayMs = try { sdf.parse(todayKey)?.time ?: return 0 } catch (_: Exception) { return 0 }
        val dayMs = 86_400_000L
        val latestDiffDays = ((todayMs - dates.first()) / dayMs).toInt()
        if (latestDiffDays > 1) return 0

        var streak = 1
        for (i in 1 until dates.size) {
            val diff = ((dates[i - 1] - dates[i]) / dayMs).toInt()
            if (diff == 1) {
                streak++
            } else if (diff > 1) {
                break
            }
        }
        return streak
    }

    /**
     * Tek bir öğrencinin birikimli kategori başarı karnesini hesaplar.
     */
    fun computeStudentMastery(
        student: Student,
        allSubmissions: List<DailyQuizSubmission>,
        period: MasteryPeriod = MasteryPeriod.ALL,
        nowMs: Long = System.currentTimeMillis()
    ): StudentMasterySummary {
        val studentAllSubs = allSubmissions.filter { it.studentId == student.id }
        val periodSubs = filterSubmissionsByPeriod(studentAllSubs, period, nowMs)
        val allAnswers = periodSubs.flatMap { it.answers }

        val categoryStats = allAnswers
            .groupBy { StarCategory.findById(it.categoryId).id }
            .map { (catId, catAnswers) ->
                val cat = StarCategory.findById(catId)
                val total = catAnswers.size
                val correct = catAnswers.count { it.isCorrect }
                val wrong = total - correct
                val pct = if (total > 0) ((correct * 100.0) / total).roundToInt() else 0
                CategoryMasteryStat(
                    categoryId = cat.id,
                    categoryName = cat.name,
                    totalQuestions = total,
                    correctCount = correct,
                    wrongCount = wrong,
                    accuracyPercent = pct,
                    totalStarsEarned = catAnswers.sumOf { it.earnedStars },
                    level = classifyMasteryLevel(pct, total)
                )
            }
            .sortedWith(
                compareByDescending<CategoryMasteryStat> { it.totalQuestions }
                    .thenByDescending { it.accuracyPercent }
            )

        val totalQ = allAnswers.size
        val correctQ = allAnswers.count { it.isCorrect }
        val wrongQ = totalQ - correctQ
        val overallPct = if (totalQ > 0) ((correctQ * 100.0) / totalQ).roundToInt() else 0
        val totalStars = periodSubs.sumOf { it.totalStarsEarned }

        val strongest = categoryStats
            .filter { it.totalQuestions > 0 }
            .maxWithOrNull(compareBy<CategoryMasteryStat> { it.accuracyPercent }.thenBy { it.totalQuestions })

        val supportNeeded = categoryStats
            .filter { it.totalQuestions > 0 && it.accuracyPercent < 80 }
            .minWithOrNull(compareBy<CategoryMasteryStat> { it.accuracyPercent }.thenByDescending { it.wrongCount })

        return StudentMasterySummary(
            student = student,
            totalQuestions = totalQ,
            correctCount = correctQ,
            wrongCount = wrongQ,
            accuracyPercent = overallPct,
            completedQuizCount = periodSubs.size,
            totalStarsEarned = totalStars,
            streakDays = calculateStreakDays(studentAllSubs, todayDateKey(nowMs)),
            categoryStats = categoryStats,
            strongestCategory = strongest,
            supportNeededCategory = supportNeeded,
            level = classifyMasteryLevel(overallPct, totalQ)
        )
    }

    /**
     * Öğretmen için tüm sınıfın tek sayfada birikimli kategori başarı tablosunu üretir.
     * [categoryFilterId] null ise öğrencinin tüm kategorilerdeki genel başarısı,
     * belirli bir kategori kimliği ise yalnızca o kategorideki birikimli başarısı hesaplanır.
     */
    fun computeClassMastery(
        students: List<Student>,
        allSubmissions: List<DailyQuizSubmission>,
        period: MasteryPeriod = MasteryPeriod.ALL,
        categoryFilterId: String? = null,
        sortMode: ClassMasterySortMode = ClassMasterySortMode.SUPPORT_FIRST,
        nowMs: Long = System.currentTimeMillis()
    ): List<StudentMasterySummary> {
        val summaries = students.map { student ->
            val fullSummary = computeStudentMastery(student, allSubmissions, period, nowMs)
            if (categoryFilterId.isNullOrBlank()) {
                fullSummary
            } else {
                val catStat = fullSummary.categoryStats.firstOrNull { it.categoryId == categoryFilterId }
                if (catStat != null) {
                    fullSummary.copy(
                        totalQuestions = catStat.totalQuestions,
                        correctCount = catStat.correctCount,
                        wrongCount = catStat.wrongCount,
                        accuracyPercent = catStat.accuracyPercent,
                        totalStarsEarned = catStat.totalStarsEarned,
                        level = catStat.level
                    )
                } else {
                    fullSummary.copy(
                        totalQuestions = 0,
                        correctCount = 0,
                        wrongCount = 0,
                        accuracyPercent = 0,
                        totalStarsEarned = 0,
                        level = MasteryLevel.NO_DATA
                    )
                }
            }
        }

        val studentNoComparator = compareBy<StudentMasterySummary>(
            { it.student.studentNumber.trim().toIntOrNull() ?: Int.MAX_VALUE },
            { it.student.fullName.lowercase(Locale.forLanguageTag("tr")) }
        )

        return when (sortMode) {
            ClassMasterySortMode.STUDENT_NUMBER -> summaries.sortedWith(studentNoComparator)
            ClassMasterySortMode.ACCURACY_DESC -> summaries.sortedWith(
                compareBy<StudentMasterySummary> { it.totalQuestions == 0 }
                    .thenByDescending { it.accuracyPercent }
                    .thenByDescending { it.totalQuestions }
                    .then(studentNoComparator)
            )
            ClassMasterySortMode.SUPPORT_FIRST -> summaries.sortedWith(
                compareBy<StudentMasterySummary> { it.totalQuestions == 0 }
                    .thenBy { it.accuracyPercent }
                    .thenByDescending { it.wrongCount }
                    .then(studentNoComparator)
            )
        }
    }

    fun optionLetterForIndex(index: Int): String {
        if (index < 0) return "?"
        return if (index < 26) ('A' + index).toString() else "${index + 1}"
    }

    /**
     * Bir sorunun doğru cevabının kısa etiketini döndürür (örn. "D", "Doğru", "42").
     */
    fun formatCorrectAnswerLabel(question: DailyQuizQuestion): String {
        return when (question.type) {
            DailyQuestionType.MULTIPLE_CHOICE -> {
                val idx = question.options.indexOfFirst { it.id == question.correctOptionId }
                if (idx >= 0) optionLetterForIndex(idx) else "?"
            }
            DailyQuestionType.TRUE_FALSE -> {
                val idx = question.options.indexOfFirst { it.id == question.correctOptionId }
                val optText = question.options.getOrNull(idx)?.text?.trim().orEmpty()
                when {
                    optText.isNotBlank() -> optText
                    idx == 0 -> "Doğru"
                    idx == 1 -> "Yanlış"
                    else -> "?"
                }
            }
            DailyQuestionType.SHORT_ANSWER -> {
                question.correctTextAnswer.trim().ifBlank { "?" }
            }
        }
    }

    /**
     * Çoktan seçmeli sorularda doğru şıkkın metin açıklamasını (varsa) döndürür.
     */
    fun formatCorrectAnswerDetailText(question: DailyQuizQuestion): String {
        if (question.type != DailyQuestionType.MULTIPLE_CHOICE) return ""
        return question.options.firstOrNull { it.id == question.correctOptionId }?.text?.trim().orEmpty()
    }

    /**
     * Öğrencinin bir soruya verdiği yanıtın kısa etiketini döndürür (örn. "C", "Yanlış", "14", "Boş").
     */
    fun formatStudentAnswerLabel(
        question: DailyQuizQuestion,
        answer: DailyQuestionAnswerRecord
    ): String {
        return when (question.type) {
            DailyQuestionType.MULTIPLE_CHOICE -> {
                val idx = question.options.indexOfFirst { it.id == answer.selectedOptionId }
                when {
                    idx >= 0 -> optionLetterForIndex(idx)
                    answer.typedAnswer.isNotBlank() -> answer.typedAnswer.trim()
                    else -> "Boş"
                }
            }
            DailyQuestionType.TRUE_FALSE -> {
                val idx = question.options.indexOfFirst { it.id == answer.selectedOptionId }
                val optText = question.options.getOrNull(idx)?.text?.trim().orEmpty()
                when {
                    optText.isNotBlank() -> optText
                    idx == 0 -> "Doğru"
                    idx == 1 -> "Yanlış"
                    answer.typedAnswer.isNotBlank() -> answer.typedAnswer.trim()
                    else -> "Boş"
                }
            }
            DailyQuestionType.SHORT_ANSWER -> {
                answer.typedAnswer.trim().ifBlank { "Boş" }
            }
        }
    }

    /**
     * Çoktan seçmeli sorularda verilen şık etiketine (A, B, C...) karşılık gelen seçenek metnini döndürür.
     */
    fun resolveOptionDetailTextForLabel(
        question: DailyQuizQuestion,
        answerLabel: String
    ): String {
        if (question.type != DailyQuestionType.MULTIPLE_CHOICE) return ""
        val clean = answerLabel.trim()
        val index = question.options.indices.firstOrNull { idx ->
            optionLetterForIndex(idx).equals(clean, ignoreCase = true)
        } ?: return ""
        return question.options.getOrNull(index)?.text?.trim().orEmpty()
    }

    /**
     * Yanlış cevaplayan öğrencileri verdikleri yanıta göre gruplar (örn: B (17) -> öğrenciler).
     * En çok tercih edilen yanlış yanıtlar en üstte listelenir; eşitlikte "Boş" en sona alınır.
     */
    fun groupWrongAnswers(
        question: DailyQuizQuestion,
        wrongDetails: List<WrongAnswerStudentDetail>
    ): List<WrongAnswerGroup> {
        if (wrongDetails.isEmpty()) return emptyList()
        val trLocale = Locale.forLanguageTag("tr")
        return wrongDetails
            .groupBy { it.selectedAnswerLabel.ifBlank { "Boş" } }
            .map { (label, studentsInGroup) ->
                WrongAnswerGroup(
                    selectedAnswerLabel = label,
                    optionDetailText = resolveOptionDetailTextForLabel(question, label),
                    students = studentsInGroup
                )
            }
            .sortedWith(
                compareByDescending<WrongAnswerGroup> { it.count }
                    .thenBy { it.selectedAnswerLabel.equals("Boş", ignoreCase = true) }
                    .thenBy { it.selectedAnswerLabel.lowercase(trLocale) }
            )
    }

    /**
     * Tek bir Günün Sorusu görevi için katılım, çözmeyenler ve soru bazlı zorlanma raporu üretir.
     */
    fun computeDailyQuizReport(
        quiz: DailyQuiz,
        students: List<Student>,
        allSubmissions: List<DailyQuizSubmission>
    ): DailyQuizReportSummary {
        val quizSubs = allSubmissions
            .filter { it.quizId == quiz.id }
            .distinctBy { it.studentId }
            .sortedByDescending { it.completedAt }
        val solvedIds = quizSubs.map { it.studentId }.toSet()
        val studentById = students.associateBy { it.id }
        val unsolved = students
            .filterNot { it.id in solvedIds }
            .sortedWith(
                compareBy(
                    { it.studentNumber.trim().toIntOrNull() ?: Int.MAX_VALUE },
                    { it.fullName.lowercase(Locale.forLanguageTag("tr")) }
                )
            )

        val totalStudents = students.size
        val participationPct = if (totalStudents > 0) ((quizSubs.size * 100.0) / totalStudents).roundToInt() else 0
        val avgAccuracy = if (quizSubs.isNotEmpty()) {
            quizSubs.map { it.accuracyPercent }.average().roundToInt()
        } else 0
        val totalStars = quizSubs.sumOf { it.totalStarsEarned }
        val fullScoreCount = quizSubs.count { it.totalQuestions > 0 && it.correctCount == it.totalQuestions }

        val questionStats = quiz.questions.mapIndexed { idx, q ->
            val subAndAnswers = quizSubs.mapNotNull { sub ->
                sub.answers.firstOrNull { it.questionId == q.id }?.let { ans -> sub to ans }
            }
            val totalAns = subAndAnswers.size
            val correctAns = subAndAnswers.count { it.second.isCorrect }
            val wrongAns = totalAns - correctAns
            val pct = if (totalAns > 0) ((correctAns * 100.0) / totalAns).roundToInt() else 0
            val wrongDetails = subAndAnswers
                .filterNot { it.second.isCorrect }
                .map { (sub, ans) ->
                    val resolvedStudent = studentById[sub.studentId]
                    WrongAnswerStudentDetail(
                        studentId = sub.studentId,
                        studentName = resolvedStudent?.fullName?.takeIf { it.isNotBlank() } ?: sub.studentName,
                        studentNumber = resolvedStudent?.studentNumber?.takeIf { it.isNotBlank() } ?: sub.studentNumber,
                        selectedAnswerLabel = formatStudentAnswerLabel(q, ans)
                    )
                }
                .sortedWith(
                    compareBy(
                        { it.studentNumber.trim().toIntOrNull() ?: Int.MAX_VALUE },
                        { it.studentName.lowercase(Locale.forLanguageTag("tr")) }
                    )
                )
            QuestionDifficultyStat(
                questionIndex = idx,
                question = q,
                totalAnswered = totalAns,
                correctCount = correctAns,
                wrongCount = wrongAns,
                accuracyPercent = pct,
                correctAnswerLabel = formatCorrectAnswerLabel(q),
                correctAnswerDetailText = formatCorrectAnswerDetailText(q),
                wrongAnswerDetails = wrongDetails,
                wrongAnswerGroups = groupWrongAnswers(q, wrongDetails)
            )
        }

        return DailyQuizReportSummary(
            quiz = quiz,
            solvedSubmissions = quizSubs,
            unsolvedStudents = unsolved,
            totalStudents = totalStudents,
            participationPercent = participationPct,
            averageAccuracyPercent = avgAccuracy,
            totalStarsDistributed = totalStars,
            fullScoreCount = fullScoreCount,
            questionStats = questionStats
        )
    }

    /**
     * Birikimli verilerde adı geçen tüm kategorileri (öğretmen filtre çubuğu için) döndürür.
     */
    fun collectAvailableCategories(
        quizzes: List<DailyQuiz>,
        submissions: List<DailyQuizSubmission>
    ): List<StarCategory> {
        val ids = LinkedHashSet<String>()
        submissions.forEach { sub ->
            sub.answers.forEach { ans -> ids.add(StarCategory.findById(ans.categoryId).id) }
        }
        quizzes.forEach { quiz ->
            quiz.questions.forEach { q -> ids.add(StarCategory.findById(q.categoryId).id) }
        }
        return ids.map { StarCategory.findById(it) }
    }

    /**
     * Başlangıç günü (publishDateKey) bazlı açılır tarih filtresi seçeneği.
     * Yalnızca en az 1 soru paketi içeren başlangıç günleri için üretilir.
     */
    data class QuizStartDateOption(
        val dateKey: String,
        val quizCount: Int,
        val activeCount: Int,
        val scheduledCount: Int,
        val relativeBadge: String?
    )

    /**
     * Soru paketlerini başlangıç gününe (publishDateKey) göre gruplayıp
     * en yeni tarihten en eski tarihe doğru sıralı filtre seçenekleri üretir.
     */
    fun collectStartDateOptions(
        quizzes: List<DailyQuiz>,
        todayKey: String = todayDateKey()
    ): List<QuizStartDateOption> {
        return quizzes
            .filter { it.publishDateKey.trim().length == 10 }
            .groupBy { it.publishDateKey.trim() }
            .entries
            .sortedByDescending { it.key }
            .map { (dateKey, dayQuizzes) ->
                val diff = daysBetweenDateKeys(todayKey, dateKey)
                val badge = when {
                    diff == 0 -> "Bugün"
                    diff == 1 -> "Yarın"
                    diff > 1 -> "Planlı"
                    diff == -1 -> "Dün"
                    else -> null
                }
                val activeCount = dayQuizzes.count {
                    getQuizLifecycleStatus(it, todayKey) == QuizLifecycleStatus.ACTIVE_TODAY
                }
                val scheduledCount = dayQuizzes.count {
                    getQuizLifecycleStatus(it, todayKey) == QuizLifecycleStatus.SCHEDULED
                }
                QuizStartDateOption(
                    dateKey = dateKey,
                    quizCount = dayQuizzes.size,
                    activeCount = activeCount,
                    scheduledCount = scheduledCount,
                    relativeBadge = badge
                )
            }
    }

    /**
     * Öğretmen "Sorular & Planla" sekmesi açıldığında varsayılan başlangıç gününü akıllıca seçer:
     * 1) Bugünün başlangıç gününe ait paket varsa bugün,
     * 2) Yoksa bugün hâlâ aktif olan (çok günlük) en yeni paketin başlangıç günü,
     * 3) Yoksa en yeni başlangıç günü.
     */
    fun resolveDefaultTeacherStartDateKey(
        options: List<QuizStartDateOption>,
        quizzes: List<DailyQuiz>,
        todayKey: String = todayDateKey()
    ): String? {
        if (options.isEmpty()) return null
        if (options.any { it.dateKey == todayKey }) return todayKey
        val newestActiveStart = quizzes
            .filter {
                it.publishDateKey.trim().length == 10 &&
                    getQuizLifecycleStatus(it, todayKey) == QuizLifecycleStatus.ACTIVE_TODAY
            }
            .maxByOrNull { it.publishDateKey }
            ?.publishDateKey
            ?.trim()
        if (!newestActiveStart.isNullOrBlank()) return newestActiveStart
        return options.first().dateKey
    }

    const val UNSOLVED_REMINDER_COOLDOWN_MS: Long = 10L * 60L * 1000L

    data class UnsolvedReminderPlan(
        val targetStudentIds: List<String>,
        val linkedCount: Int,
        val unlinkedCount: Int,
        val title: String,
        val body: String,
        val notifId: String
    )

    fun isReminderOnCooldown(
        lastSentAtMs: Long,
        nowMs: Long = System.currentTimeMillis(),
        cooldownMs: Long = UNSOLVED_REMINDER_COOLDOWN_MS
    ): Boolean {
        if (lastSentAtMs <= 0L || nowMs < lastSentAtMs) return false
        return (nowMs - lastSentAtMs) < cooldownMs
    }

    fun remainingReminderCooldownMinutes(
        lastSentAtMs: Long,
        nowMs: Long = System.currentTimeMillis(),
        cooldownMs: Long = UNSOLVED_REMINDER_COOLDOWN_MS
    ): Int {
        if (!isReminderOnCooldown(lastSentAtMs, nowMs, cooldownMs)) return 0
        val remainingMs = (cooldownMs - (nowMs - lastSentAtMs)).coerceAtLeast(1L)
        return ((remainingMs + 59_999L) / 60_000L).toInt().coerceAtLeast(1)
    }

    /**
     * Henüz çözmeyen öğrencilerin velileri için nazik, kotasız (FCM/Cloudflare) push hatırlatma planı oluşturur.
     */
    fun buildUnsolvedReminderPlan(
        quiz: DailyQuiz,
        unsolvedStudents: List<Student>,
        nowMs: Long = System.currentTimeMillis(),
        todayKey: String = todayDateKey(nowMs)
    ): UnsolvedReminderPlan {
        val targetIds = unsolvedStudents
            .map { it.id.trim() }
            .filter { it.isNotBlank() }
            .distinct()
        val linkedCount = unsolvedStudents.count { it.isParentLinked }
        val unlinkedCount = (unsolvedStudents.size - linkedCount).coerceAtLeast(0)
        val quizTitle = quiz.title.trim().ifBlank { "Günün Soruları" }
        val questionCount = quiz.questions.size
        val lifecycle = getQuizLifecycleStatus(quiz, todayKey)

        val title = "🌟 Nazik Hatırlatma: $quizTitle".take(120)
        val body = when {
            quiz.isUnlimited -> {
                "Sevgili velimiz, \"$quizTitle\" ($questionCount soru) etkinliğimiz öğrencimizi bekliyor. Müsait olduğunuzda birlikte tamamlayabilirsiniz."
            }
            lifecycle == QuizLifecycleStatus.PAST -> {
                "Sevgili velimiz, \"$quizTitle\" ($questionCount soru) telafi olarak çözüme açık. Öğrencimiz dilediği zaman tamamlayabilir."
            }
            else -> {
                val endLabel = formatDateKeyForDisplay(quiz.effectiveEndDateKey)
                "Sevgili velimiz, \"$quizTitle\" ($questionCount soru) için son gün $endLabel. Müsait olduğunuzda birlikte çözebilirsiniz."
            }
        }.take(240)

        val bucket = nowMs / UNSOLVED_REMINDER_COOLDOWN_MS
        val notifId = "dq_remind_${quiz.id}_$bucket"

        return UnsolvedReminderPlan(
            targetStudentIds = targetIds,
            linkedCount = linkedCount,
            unlinkedCount = unlinkedCount,
            title = title,
            body = body,
            notifId = notifId
        )
    }

    data class SmartBoardQuizReviewOption(
        val label: String,
        val text: String,
        val isCorrect: Boolean,
        val pickPercent: Int,
        val pickCount: Int = 0
    )

    data class SmartBoardQuizReviewQuestion(
        val originalIndex: Int,
        val categoryName: String,
        val prompt: String,
        val questionType: String,
        val options: List<SmartBoardQuizReviewOption>,
        val correctTextAnswer: String,
        val explanation: String,
        val attemptCount: Int,
        val correctCount: Int,
        val wrongCount: Int,
        val accuracyPercent: Int,
        val needsReview: Boolean
    )

    data class SmartBoardQuizReviewDeck(
        val quizId: String,
        val quizTitle: String,
        val dateRangeLabel: String,
        val participantCount: Int,
        val totalStudents: Int,
        val overallAccuracyPercent: Int,
        val sortedHardestFirst: Boolean,
        val questions: List<SmartBoardQuizReviewQuestion>
    )

    /**
     * Akıllı Tahta'da sınıfla birlikte inceleme için tamamen anonimleştirilmiş (öğrenci ismi/numarası
     * içermeyen) soru inceleme destesi üretir. Varsayılan olarak sınıfın en çok zorlandığı soruları öne alır.
     */
    fun buildSmartBoardQuizReviewDeck(
        quiz: DailyQuiz,
        submissions: List<DailyQuizSubmission>,
        totalStudents: Int,
        hardestFirst: Boolean = true
    ): SmartBoardQuizReviewDeck {
        val quizSubs = submissions.filter { it.quizId == quiz.id }
        val participantCount = quizSubs.map { it.studentId }.filter { it.isNotBlank() }.distinct().size
        val totalQAnswers = quizSubs.sumOf { it.totalQuestions.coerceAtLeast(0) }
        val totalCorrectAnswers = quizSubs.sumOf { it.correctCount.coerceAtLeast(0) }
        val overallAcc = if (totalQAnswers > 0) {
            ((totalCorrectAnswers * 100.0) / totalQAnswers).roundToInt().coerceIn(0, 100)
        } else {
            0
        }

        val letters = listOf("A", "B", "C", "D", "E", "F")
        val rawItems = quiz.questions.mapIndexed { idx, q ->
            val qAnswers = quizSubs.mapNotNull { sub ->
                sub.answers.firstOrNull { it.questionId == q.id }
            }
            val attempts = qAnswers.size
            val correct = qAnswers.count { it.isCorrect }
            val wrong = (attempts - correct).coerceAtLeast(0)
            val acc = if (attempts > 0) ((correct * 100.0) / attempts).roundToInt().coerceIn(0, 100) else 0
            val cat = StarCategory.findById(q.categoryId)

            val reviewOptions = q.options.mapIndexed { optIdx, opt ->
                val label = letters.getOrElse(optIdx) { "${optIdx + 1}" }
                val pickedCount = qAnswers.count { ans ->
                    ans.selectedOptionId == opt.id
                }
                val pickPct = if (attempts > 0) ((pickedCount * 100.0) / attempts).roundToInt().coerceIn(0, 100) else 0
                SmartBoardQuizReviewOption(
                    label = label,
                    text = opt.text.trim(),
                    isCorrect = opt.id == q.correctOptionId,
                    pickPercent = pickPct,
                    pickCount = pickedCount
                )
            }

            SmartBoardQuizReviewQuestion(
                originalIndex = idx + 1,
                categoryName = cat.name,
                prompt = q.prompt.trim().ifBlank { "Soru ${idx + 1}" },
                questionType = q.type.name,
                options = reviewOptions,
                correctTextAnswer = q.correctTextAnswer.trim(),
                explanation = q.explanation.trim(),
                attemptCount = attempts,
                correctCount = correct,
                wrongCount = wrong,
                accuracyPercent = acc,
                needsReview = attempts > 0 && acc < 70
            )
        }

        val ordered = if (hardestFirst) {
            rawItems.sortedWith(
                compareBy<SmartBoardQuizReviewQuestion> { if (it.attemptCount == 0) 101 else it.accuracyPercent }
                    .thenByDescending { it.wrongCount }
                    .thenBy { it.originalIndex }
            )
        } else {
            rawItems
        }

        return SmartBoardQuizReviewDeck(
            quizId = quiz.id,
            quizTitle = quiz.title.trim().ifBlank { "Günün Soruları" },
            dateRangeLabel = formatDateRangeForDisplay(quiz.publishDateKey, quiz.effectiveEndDateKey),
            participantCount = participantCount,
            totalStudents = totalStudents.coerceAtLeast(participantCount),
            overallAccuracyPercent = overallAcc,
            sortedHardestFirst = hardestFirst,
            questions = ordered
        )
    }

    /**
     * Süresiz veya süresi dolmamış bir görevde (örn. eski sürüm veli uygulaması veya
     * sonradan uzatılan bitiş tarihi nedeniyle) yanlışlıkla "Telafi • 0 ⭐" olarak işlenen
     * bir çözümü ve ona ait eksik yıldız kayıtlarını temsil eder.
     */
    data class MissedQuizStarRecoveryItem(
        val quiz: DailyQuiz,
        val originalSubmission: DailyQuizSubmission,
        val repairedSubmission: DailyQuizSubmission,
        val missingStarRecords: List<StarRewardRecord>,
        val totalMissingStars: Int,
        val expectedTotalStars: Int,
        val reason: String
    )

    /**
     * Tüm görevler ve çözümler içinde, görev süresiz olduğu halde veya çözüm anında görevin
     * yıldızlı süresi henüz dolmamış olduğu halde yanlışlıkla telafi (0 ⭐) olarak kaydedilmiş
     * öğrencileri tespit eder ve deterministik eksik StarRewardRecord kayıtlarını hesaplar.
     *
     * Idempotenttir: [existingStarRecords] içinde aynı deterministik kimlik (`dqstar_...` /
     * `dqbonus_...`) zaten varsa mükerrer yıldız kaydı üretmez.
     */
    fun findMismarkedLateSubmissions(
        quizzes: List<DailyQuiz>,
        submissions: List<DailyQuizSubmission>,
        students: List<Student>,
        existingStarRecords: List<StarRewardRecord> = emptyList()
    ): List<MissedQuizStarRecoveryItem> {
        if (quizzes.isEmpty() || submissions.isEmpty()) return emptyList()

        val quizById = quizzes.associateBy { it.id }
        val studentById = students.associateBy { it.id }
        val existingStarIds = existingStarRecords
            .map { it.id.trim() }
            .filter { it.isNotBlank() }
            .toSet()

        val results = mutableListOf<MissedQuizStarRecoveryItem>()

        submissions.distinctBy { it.id }.forEach { sub ->
            val quiz = quizById[sub.quizId] ?: return@forEach

            // Gerçekten süresi geçmiş görevlerdeki telafilere DOKUNMA
            val solvedDateKey = todayDateKey(sub.completedAt)
            val wasEligibleForStars = quiz.isUnlimited || !isQuizLate(quiz, solvedDateKey)
            if (!wasEligibleForStars) return@forEach

            val needsRepairCandidate = sub.isLateSubmission ||
                (sub.totalStarsEarned == 0 && sub.correctCount > 0)
            if (!needsRepairCandidate) return@forEach

            val studentObj = studentById[sub.studentId] ?: Student(
                id = sub.studentId,
                studentNumber = sub.studentNumber,
                fullName = sub.studentName.ifBlank { "Öğrenci" },
                gender = ""
            )

            val plan: SubmissionAwardPlan = if (sub.answers.isNotEmpty()) {
                buildSubmissionAndStarPlan(
                    quiz = quiz,
                    student = studentObj,
                    answers = sub.answers,
                    parentEmail = sub.submittedByParentEmail,
                    parentName = sub.submittedByParentName,
                    completedAt = sub.completedAt,
                    referenceDateKey = quiz.publishDateKey
                )
            } else {
                // Cevap detayı eksik çok eski kayıtlar için güvenli yedek hesaplama
                val totalQ = sub.totalQuestions.coerceAtLeast(quiz.questions.size)
                val qStars = sub.correctCount.coerceAtLeast(0) * quiz.defaultStarReward.coerceAtLeast(1)
                val earnedBonus = quiz.bonusEnabled &&
                    quiz.bonusStars > 0 &&
                    totalQ > 0 &&
                    sub.correctCount >= totalQ
                val bStars = if (earnedBonus) quiz.bonusStars else 0
                val totalStars = qStars + bStars
                val repairedSub = sub.copy(
                    studentName = studentObj.fullName,
                    studentNumber = studentObj.studentNumber,
                    questionStarsEarned = qStars,
                    bonusStarsEarned = bStars,
                    totalStarsEarned = totalStars,
                    isLateSubmission = false
                )
                val fallbackRecords = mutableListOf<StarRewardRecord>()
                val displayDate = formatDateKeyForDisplay(quiz.publishDateKey)
                if (qStars > 0) {
                    val defCat = StarCategory.findById(quiz.defaultCategoryId)
                    fallbackRecords.add(
                        StarRewardRecord(
                            id = "dqstar_${quiz.id}_${studentObj.id}_${defCat.id}",
                            classId = quiz.classId,
                            studentId = studentObj.id,
                            studentName = studentObj.fullName,
                            studentNumber = studentObj.studentNumber,
                            categoryId = defCat.id,
                            categoryName = defCat.name,
                            starCount = qStars,
                            note = "Günün Soruları ($displayDate • ${sub.correctCount} doğru)",
                            isLuckyBonus = false,
                            timestamp = sub.completedAt
                        )
                    )
                }
                if (bStars > 0) {
                    val bonusCat = StarCategory.findById(quiz.bonusCategoryId)
                    fallbackRecords.add(
                        StarRewardRecord(
                            id = "dqbonus_${quiz.id}_${studentObj.id}",
                            classId = quiz.classId,
                            studentId = studentObj.id,
                            studentName = studentObj.fullName,
                            studentNumber = studentObj.studentNumber,
                            categoryId = bonusCat.id,
                            categoryName = bonusCat.name,
                            starCount = bStars,
                            note = "Günün Soruları Tam Puan Bonusu ($displayDate • ${sub.correctCount}/$totalQ)",
                            isLuckyBonus = true,
                            timestamp = sub.completedAt + 1L
                        )
                    )
                }
                SubmissionAwardPlan(submission = repairedSub, starRecords = fallbackRecords)
            }

            val missingRecords = plan.starRecords.filter { it.id !in existingStarIds }
            val totalMissingStars = missingRecords.sumOf { it.starCount }
            val expectedTotalStars = plan.submission.totalStarsEarned

            // Ne telafi etiketi ne de eksik yıldız varsa onarım gerekmez
            if (!sub.isLateSubmission && missingRecords.isEmpty()) return@forEach

            val reason = if (quiz.isUnlimited) {
                "Süresiz görevde eski sürüm nedeniyle Telafi (0 ⭐) olarak işlenmiş"
            } else {
                "Aktif süre (${formatDateRangeForDisplay(quiz.publishDateKey, quiz.effectiveEndDateKey)}) içinde Telafi (0 ⭐) olarak işlenmiş"
            }

            results.add(
                MissedQuizStarRecoveryItem(
                    quiz = quiz,
                    originalSubmission = sub,
                    repairedSubmission = plan.submission,
                    missingStarRecords = missingRecords,
                    totalMissingStars = totalMissingStars,
                    expectedTotalStars = expectedTotalStars,
                    reason = reason
                )
            )
        }

        return results.sortedWith(
            compareByDescending<MissedQuizStarRecoveryItem> { it.totalMissingStars > 0 }
                .thenByDescending { it.quiz.publishDateKey }
                .thenBy { it.repairedSubmission.studentNumber.toIntOrNull() ?: Int.MAX_VALUE }
                .thenBy { it.repairedSubmission.studentName.lowercase(Locale.forLanguageTag("tr")) }
        )
    }
}



