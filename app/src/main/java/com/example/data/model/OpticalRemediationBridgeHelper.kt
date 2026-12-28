package com.example.data.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Optik Sınav Madde Analizi ile Veli Tekrar Duyurusu ve Günün Yıldızlı Soruları
 * arasında köprü kuran saf iş mantığı yardımcısı.
 */
data class OpticalRemediationAnnouncementDraft(
    val title: String,
    val body: String,
    val highlightedQuestionCount: Int,
    val highlightedSubjectCount: Int,
    val selectedQuestions: List<OpticalQuestionItemAnalysis>
)

object OpticalRemediationBridgeHelper {

    /**
     * Optik sınav analizinden sınıfın en çok zorlandığı soruları seçer.
     * - Öncelikle başarı oranı [difficultyThresholdPct] altında olan (Çok Zor / Zor / düşük Orta) soruları alır.
     * - Tüm sorular eşik üzerindeyse boş kalmaması için en düşük başarılı ilk 3 soruyu önerir.
     */
    fun selectHardestQuestionsForRemediation(
        report: OpticalClassEvaluationReport,
        maxPerSubject: Int = 3,
        maxTotal: Int = 8,
        difficultyThresholdPct: Double = 60.0
    ): List<OpticalQuestionItemAnalysis> {
        val allAnswered = report.itemAnalyses.filter { it.totalResponses > 0 }
        if (allAnswered.isEmpty()) return emptyList()

        val subjectOrder = report.exam.subjects.mapIndexed { idx, s -> s.id to idx }.toMap()
        val belowThreshold = allAnswered.filter {
            it.difficulty == OpticalQuestionDifficulty.VERY_HARD ||
                it.difficulty == OpticalQuestionDifficulty.HARD ||
                it.successPercent < difficultyThresholdPct
        }

        val pool = if (belowThreshold.isNotEmpty()) {
            belowThreshold
        } else {
            allAnswered.sortedWith(
                compareBy<OpticalQuestionItemAnalysis> { it.successPercent }
                    .thenBy { subjectOrder[it.subjectId] ?: Int.MAX_VALUE }
                    .thenBy { it.questionNumber }
            ).take(3)
        }

        val perSubjectPicked = pool
            .groupBy { it.subjectId }
            .entries
            .sortedBy { subjectOrder[it.key] ?: Int.MAX_VALUE }
            .flatMap { entry ->
                entry.value.sortedWith(
                    compareBy<OpticalQuestionItemAnalysis> { it.successPercent }
                        .thenBy { it.questionNumber }
                ).take(maxPerSubject)
            }

        return perSubjectPicked
            .sortedWith(
                compareBy<OpticalQuestionItemAnalysis> { it.successPercent }
                    .thenBy { subjectOrder[it.subjectId] ?: Int.MAX_VALUE }
                    .thenBy { it.questionNumber }
            )
            .take(maxTotal)
            .sortedWith(
                compareBy<OpticalQuestionItemAnalysis> { subjectOrder[it.subjectId] ?: Int.MAX_VALUE }
                    .thenBy { it.questionNumber }
            )
    }

    /**
     * Seçenek A: Öğrencilerin elindeki sınav kitapçığından evde birlikte tekrar edebilmesi için
     * hazır Türkçe veli tekrar ödevi duyuru taslağı üretir.
     */
    fun buildRemediationAnnouncementDraft(
        exam: OpticalExamDefinition,
        report: OpticalClassEvaluationReport,
        maxPerSubject: Int = 4,
        maxTotal: Int = 10
    ): OpticalRemediationAnnouncementDraft? {
        val picked = selectHardestQuestionsForRemediation(
            report = report,
            maxPerSubject = maxPerSubject,
            maxTotal = maxTotal
        )
        if (picked.isEmpty()) return null

        val subjectOrder = exam.subjects.mapIndexed { idx, s -> s.id to idx }.toMap()
        val grouped = picked
            .groupBy { it.subjectId }
            .entries
            .sortedBy { subjectOrder[it.key] ?: Int.MAX_VALUE }

        val cleanExamTitle = exam.title.trim().ifBlank { "Optik Sınav" }
        val title = "$cleanExamTitle — Evde Tekrar Edilecek Sorular"

        val body = buildString {
            append("Değerli Velilerimiz,\n\n")
            append("\"$cleanExamTitle\" sınav analizine göre sınıfımızın en çok zorlandığı sorular aşağıda listelenmiştir:\n\n")
            grouped.forEach { entry ->
                val items = entry.value
                val subjName = items.first().subjectName.ifBlank { "Genel" }
                val qNums = items.sortedBy { it.questionNumber }.joinToString(", ") { "${it.questionNumber}. Soru" }
                val avgSuccess = items.map { it.successPercent }.average()
                append("• $subjName: $qNums (Sınıf doğruluğu ort. %${avgSuccess.toInt()})\n")
            }
            append("\nÇocuğunuzla birlikte sınav kitapçığından bu soruları tekrar gözden geçirmenizi rica ederim.")
        }

        return OpticalRemediationAnnouncementDraft(
            title = title,
            body = body,
            highlightedQuestionCount = picked.size,
            highlightedSubjectCount = grouped.size,
            selectedQuestions = picked
        )
    }

    /**
     * Optik ders adını Günün Soruları / Yıldız Sistemi `StarCategory.id` değerine eşler.
     */
    fun mapSubjectNameToStarCategoryId(subjectName: String): String {
        val norm = OpticalLongitudinalAnalyticsEngine.canonicalSubjectKey(subjectName)
        return when (norm) {
            "turkce" -> "turkce"
            "matematik" -> "matematik"
            "fen", "fen_bilimleri" -> "fen_bilimleri"
            "sosyal", "sosyal_bilgiler" -> "sosyal_bilgiler"
            "hayat", "hayat_bilgisi" -> "hayat_bilgisi"
            "ingilizce" -> "ingilizce"
            else -> when {
                norm.contains("gorsel") || norm.contains("resim") -> "gorsel_sanatlar"
                norm.contains("muzik") -> "muzik"
                norm.contains("beden") -> "beden_egitimi"
                else -> "ogretmen_ozel"
            }
        }
    }

    /**
     * Seçenek B: Optik sınavda zorlanılan 1 veya daha fazla soruyu, ders kategorisi ve doğru şıkkı
     * hazır dolu halde Günün Yıldızlı Soruları editörü için taslak pakete dönüştürür.
     * Öğretmen kitapçıktan ilgili sorunun fotoğrafını ekleyip saniyeler içinde yayınlayabilir.
     */
    fun buildDailyQuizDraftFromOpticalQuestions(
        classId: String,
        teacherName: String,
        exam: OpticalExamDefinition,
        selectedItems: List<OpticalQuestionItemAnalysis>,
        publishDateKey: String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    ): DailyQuiz? {
        if (selectedItems.isEmpty()) return null
        val choiceLetters = exam.choiceLetters.ifEmpty { listOf("A", "B", "C", "D") }
        val cleanExamTitle = exam.title.trim().ifBlank { "Optik Sınav" }

        val quizQuestions = selectedItems.map { item ->
            val categoryId = mapSubjectNameToStarCategoryId(item.subjectName)
            val optionList = choiceLetters.map { letter ->
                DailyQuizOption(
                    id = "opt_${UUID.randomUUID().toString().take(8)}",
                    text = letter
                )
            }
            val expectedIndex = choiceLetters.indexOfFirst { it.equals(item.correctChoice.trim(), ignoreCase = true) }
            val resolvedCorrectId = optionList.getOrNull(expectedIndex)?.id ?: optionList.firstOrNull()?.id

            val promptText = buildString {
                append("$cleanExamTitle — ${item.subjectName} ${item.questionNumber}. Soru")
                if (item.totalResponses > 0) {
                    append(" (Sınıf doğruluğu: %${item.successPercent.toInt()})")
                }
                append("\nKitapçıktaki bu sorunun fotoğrafını aşağıdan ekleyip soruyu inceleyin:")
            }

            DailyQuizQuestion(
                id = "q_${UUID.randomUUID().toString().take(8)}",
                type = DailyQuestionType.MULTIPLE_CHOICE,
                prompt = promptText,
                options = optionList,
                correctOptionId = resolvedCorrectId,
                explanation = if (item.correctChoice.isNotBlank()) {
                    "Optik cevap anahtarına göre doğru şık: ${item.correctChoice}"
                } else {
                    ""
                },
                categoryId = categoryId,
                starReward = 1
            )
        }

        val firstCategory = quizQuestions.firstOrNull()?.categoryId ?: "matematik"
        val quizTitle = if (selectedItems.size == 1) {
            val single = selectedItems.first()
            "$cleanExamTitle • ${single.subjectName} ${single.questionNumber}. Soru Tekrarı"
        } else {
            "$cleanExamTitle • Zorlanılan Sorular Tekrarı"
        }

        return DailyQuiz(
            id = "opt_quiz_${UUID.randomUUID().toString().take(8)}",
            classId = classId,
            title = quizTitle,
            publishDateKey = publishDateKey,
            endDateKey = publishDateKey,
            questions = quizQuestions,
            bonusEnabled = quizQuestions.size >= 2,
            bonusStars = 2,
            bonusCategoryId = firstCategory,
            defaultCategoryId = firstCategory,
            defaultStarReward = 1,
            shuffleOptions = false,
            teacherName = teacherName
        )
    }
}
