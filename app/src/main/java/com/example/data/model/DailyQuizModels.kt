package com.example.data.model

/**
 * Günün Yıldızlı Soruları — Soru Türleri
 */
enum class DailyQuestionType(val displayName: String) {
    MULTIPLE_CHOICE("Çoktan Seçmeli"),
    TRUE_FALSE("Doğru / Yanlış"),
    SHORT_ANSWER("Kısa Cevap")
}

/**
 * Çoktan seçmeli veya Doğru/Yanlış soru şıkkı.
 * Metin, görsel ve/veya ses kaydı içerebilir (1. sınıflar için sesli/resimli şık desteği).
 */
data class DailyQuizOption(
    val id: String,
    val text: String = "",
    val imageMediaId: String? = null,
    val audioMediaId: String? = null
)

/**
 * Günün Yıldızlı Soruları — Tekil Soru Modeli
 * Her soru kendi yıldız kategorisine ve ödül yıldız sayısına sahiptir.
 */
data class DailyQuizQuestion(
    val id: String,
    val type: DailyQuestionType = DailyQuestionType.MULTIPLE_CHOICE,
    val prompt: String = "",
    val imageMediaId: String? = null,
    val audioMediaId: String? = null,
    val options: List<DailyQuizOption> = emptyList(),
    val correctOptionId: String? = null,
    val correctTextAnswer: String = "",
    val explanation: String = "",
    val categoryId: String = "matematik",
    val starReward: Int = 1
)

/**
 * Öğretmenin belirli bir tarih aralığına (başlangıç–bitiş günü dahil) hazırladığı Günün Soruları görevi.
 * Bitiş tarihi (endDateKey) boş bırakılan eski kayıtlar geriye dönük uyumlulukla tek gün (publishDateKey) sayılır.
 */
data class DailyQuiz(
    val id: String,
    val classId: String,
    val title: String,
    val publishDateKey: String, // "yyyy-MM-dd" (Başlangıç Tarihi)
    val endDateKey: String = "", // "yyyy-MM-dd" (Son Yıldız Günü — dahil; boşsa publishDateKey)
    val questions: List<DailyQuizQuestion> = emptyList(),
    val bonusEnabled: Boolean = false,
    val bonusStars: Int = 2,
    val bonusCategoryId: String = "ogretmen_ozel",
    val defaultCategoryId: String = "matematik",
    val defaultStarReward: Int = 1,
    val shuffleOptions: Boolean = false,
    val teacherName: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    /** Etkin son yıldız günü (endDateKey boşsa veya başlangıçtan önceyse publishDateKey döner). */
    val effectiveEndDateKey: String
        get() = endDateKey.trim().takeIf { it.length == 10 && it >= publishDateKey } ?: publishDateKey

    /** Görev süresiz (son yıldız günü sınırı olmadan sürekli aktif) mi? */
    val isUnlimited: Boolean
        get() = effectiveEndDateKey == UNLIMITED_END_DATE_KEY

    /** Görev belirli birden fazla güne yayılmış mı (süresiz görevler ayrı etiketlenir)? */
    val isMultiDay: Boolean
        get() = !isUnlimited && effectiveEndDateKey > publishDateKey

    val totalQuestionStars: Int get() = questions.sumOf { it.starReward.coerceAtLeast(1) }
    val maxEarnableStars: Int get() = totalQuestionStars + if (bonusEnabled) bonusStars.coerceAtLeast(0) else 0

    companion object {
        /**
         * Süresiz görevler için geriye dönük tam uyumlu 10 karakterlik tarih belirteci.
         * Eski APK sürümleri dahi "9999-12-31" değerini geçerli ileri tarih olarak görüp
         * görevi yıldızlı/aktif tutar.
         */
        const val UNLIMITED_END_DATE_KEY = "9999-12-31"
    }
}

/**
 * Öğrencinin tek bir soruya verdiği cevabın kalıcı kaydı.
 * Kategori bilgisi burada saklanarak birikimli kategori başarısı her zaman doğru kalır.
 */
data class DailyQuestionAnswerRecord(
    val questionId: String,
    val categoryId: String,
    val selectedOptionId: String? = null,
    val typedAnswer: String = "",
    val isCorrect: Boolean,
    val earnedStars: Int,
    val answeredAt: Long = System.currentTimeMillis()
)

/**
 * Öğrencinin belirli bir Günün Soruları paketini tamamlama kaydı.
 * Belge kimliği "${quizId}_${studentId}" olarak üretilir; çift velili hesaplarda
 * aynı öğrencinin ikinci kez yıldız almasını kesin olarak önler.
 */
data class DailyQuizSubmission(
    val id: String,
    val quizId: String,
    val classId: String,
    val publishDateKey: String,
    val studentId: String,
    val studentName: String,
    val studentNumber: String,
    val submittedByParentEmail: String = "",
    val submittedByParentName: String = "",
    val answers: List<DailyQuestionAnswerRecord> = emptyList(),
    val correctCount: Int = 0,
    val wrongCount: Int = 0,
    val totalQuestions: Int = 0,
    val questionStarsEarned: Int = 0,
    val bonusStarsEarned: Int = 0,
    val totalStarsEarned: Int = 0,
    val isLateSubmission: Boolean = false,
    val completedAt: Long = System.currentTimeMillis()
) {
    val accuracyPercent: Int
        get() = if (totalQuestions > 0) ((correctCount * 100.0) / totalQuestions).toInt() else 0
}

/**
 * Sorulara veya şıklara eklenen sıkıştırılmış fotoğraf / ses kaydı varlığı.
 */
enum class QuizMediaKind {
    IMAGE,
    AUDIO
}

data class QuizMediaAsset(
    val id: String,
    val classId: String,
    val kind: QuizMediaKind,
    val mimeType: String,
    val base64Data: String,
    val durationMs: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Öğrencinin devam eden Günün Soruları çözümü için yerel taslak ilerleme kaydı.
 * Kazara çıkışlarda veya arka plana geçişlerde verilen yanıtların kaybolmamasını sağlar.
 */
data class DailyQuizDraftProgress(
    val classId: String,
    val quizId: String,
    val studentId: String,
    val currentIndex: Int = 0,
    val currentQuestionId: String = "",
    val selectedOptionId: String? = null,
    val typedAnswer: String = "",
    val isAnswerChecked: Boolean = false,
    val currentIsCorrect: Boolean = false,
    val answers: List<DailyQuestionAnswerRecord> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis()
)

