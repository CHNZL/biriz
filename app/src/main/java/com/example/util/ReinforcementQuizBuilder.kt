package com.example.util

import com.example.data.model.DailyQuestionType
import com.example.data.model.DailyQuiz
import com.example.data.model.DailyQuizQuestion
import com.example.data.model.StarCategory
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

/**
 * Günün Soruları raporunda sınıf başarısının %65'in altında kaldığı ders/konuları otomatik
 * tespit edip Kişisel Soru Bankasından (ve gerekirse en çok zorlanılan sorulardan) tek
 * dokunuşla düzenlenebilir "Pekiştirme Paketi" taslağı oluşturan analiz motoru.
 *
 * Tamamen yerel verilerle çalışır; ek Firestore okuma/yazma kotası harcamaz.
 */
object ReinforcementQuizBuilder {

    const val WEAK_ACCURACY_THRESHOLD = 65

    data class WeakCategoryInsight(
        val categoryId: String,
        val categoryName: String,
        val accuracyPercent: Int,
        val totalAnswered: Int,
        val wrongCount: Int,
        val bankMatchCount: Int,
        val matchedTopicTags: List<String>,
        val suggestedQuestions: List<DailyQuizQuestion>
    )

    /**
     * Bir Günün Sorusu raporundaki ders bazlı sınıf doğruluğunu analiz eder; %65 altındaki
     * dersleri en zorlanılandan başlayarak sıralar ve Kişisel Soru Bankasından öneri soruları eşleştirir.
     */
    fun analyzeWeakCategoriesAndSuggest(
        report: DailyQuizAnalyticsHelper.DailyQuizReportSummary,
        bankItems: List<DailyQuizQuestionBankHelper.QuestionBankItem>,
        maxQuestionsPerPackage: Int = 5,
        thresholdPercent: Int = WEAK_ACCURACY_THRESHOLD
    ): List<WeakCategoryInsight> {
        val answeredStats = report.questionStats.filter { it.totalAnswered > 0 }
        if (answeredStats.isEmpty()) return emptyList()

        val trLocale = Locale.forLanguageTag("tr")
        val askedPrompts = report.quiz.questions
            .map { it.prompt.trim().lowercase(trLocale) }
            .toSet()

        return answeredStats
            .groupBy { StarCategory.findById(it.question.categoryId).id }
            .mapNotNull { (catId, stats) ->
                val totalAns = stats.sumOf { it.totalAnswered }
                if (totalAns <= 0) return@mapNotNull null
                val correctAns = stats.sumOf { it.correctCount }
                val wrongAns = (totalAns - correctAns).coerceAtLeast(0)
                val accuracyPct = ((correctAns * 100.0) / totalAns).roundToInt().coerceIn(0, 100)
                if (accuracyPct >= thresholdPercent) return@mapNotNull null

                val cat = StarCategory.findById(catId)
                // Bankadan aynı dersin sorularını öncelikle yeni (az kullanılmış ve az önce sorulmamış) sırayla seç
                val matchingBank = bankItems
                    .filter { StarCategory.findById(it.categoryId).id == cat.id }
                    .sortedWith(
                        compareBy<DailyQuizQuestionBankHelper.QuestionBankItem>(
                            { it.question.prompt.trim().lowercase(trLocale) in askedPrompts },
                            { it.usageCount },
                            { -it.createdAt }
                        )
                    )

                val selectedBank = matchingBank.take(maxQuestionsPerPackage)
                val suggested = selectedBank
                    .map { DailyQuizQuestionBankHelper.toFreshQuizQuestion(it) }
                    .toMutableList()

                // Bankada yeterli soru yoksa, bu görevde en çok zorlanılan soruları tekrar pratiği için taze ID ile ekle
                if (suggested.size < maxQuestionsPerPackage) {
                    val alreadyPrompts = suggested.map { it.prompt.trim().lowercase(trLocale) }.toMutableSet()
                    stats
                        .filter { it.accuracyPercent < thresholdPercent }
                        .sortedBy { it.accuracyPercent }
                        .forEach { weakQ ->
                            if (suggested.size >= maxQuestionsPerPackage) return@forEach
                            val norm = weakQ.question.prompt.trim().lowercase(trLocale)
                            if (norm.isNotBlank() && alreadyPrompts.add(norm)) {
                                suggested.add(cloneQuestionWithFreshIds(weakQ.question))
                            }
                        }
                }

                WeakCategoryInsight(
                    categoryId = cat.id,
                    categoryName = cat.name,
                    accuracyPercent = accuracyPct,
                    totalAnswered = totalAns,
                    wrongCount = wrongAns,
                    bankMatchCount = matchingBank.size,
                    matchedTopicTags = selectedBank.map { it.topicTag }.distinct().take(3),
                    suggestedQuestions = suggested
                )
            }
            .sortedWith(
                compareBy<WeakCategoryInsight> { it.accuracyPercent }
                    .thenByDescending { it.wrongCount }
            )
    }

    /**
     * Seçilen zorlanılan ders için Günün Soruları editöründe doğrudan açılacak hazır Pekiştirme Paketi taslağı üretir.
     */
    fun buildReinforcementDraftQuiz(
        classId: String,
        teacherName: String,
        insight: WeakCategoryInsight,
        todayKey: String = DailyQuizAnalyticsHelper.todayDateKey(),
        nowMs: Long = System.currentTimeMillis()
    ): DailyQuiz {
        val topicHint = insight.matchedTopicTags.firstOrNull()?.takeIf { it.isNotBlank() }
        val title = if (topicHint != null) {
            "${insight.categoryName} • $topicHint Pekiştirme"
        } else {
            "${insight.categoryName} • Pekiştirme Paketi"
        }.take(60)

        return DailyQuiz(
            id = "dq_${UUID.randomUUID().toString().replace("-", "").take(14)}",
            classId = classId,
            publishDateKey = todayKey,
            endDateKey = DailyQuiz.UNLIMITED_END_DATE_KEY,
            title = title,
            questions = insight.suggestedQuestions,
            bonusEnabled = true,
            bonusStars = 2,
            bonusCategoryId = insight.categoryId,
            shuffleOptions = true,
            teacherName = teacherName,
            createdAt = nowMs,
            updatedAt = nowMs
        )
    }

    private fun cloneQuestionWithFreshIds(src: DailyQuizQuestion): DailyQuizQuestion {
        val newQId = "q_${UUID.randomUUID().toString().replace("-", "").take(10)}"
        val optMap = mutableMapOf<String, String>()
        val freshOpts = src.options.mapIndexed { idx, opt ->
            val freshOptId = "opt_${UUID.randomUUID().toString().replace("-", "").take(8)}_$idx"
            optMap[opt.id] = freshOptId
            opt.copy(id = freshOptId)
        }
        val mappedCorrect = src.correctOptionId?.let { optMap[it] ?: freshOpts.firstOrNull()?.id }
            ?: freshOpts.firstOrNull()?.id
        return src.copy(
            id = newQId,
            options = freshOpts,
            correctOptionId = if (src.type == DailyQuestionType.SHORT_ANSWER) null else mappedCorrect
        )
    }
}
