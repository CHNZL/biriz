package com.example.data.model

import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Optik sınavda yanlışların doğruyu götürme kuralı.
 */
enum class OpticalPenaltyRule(val label: String, val wrongPerRight: Int) {
    NONE("Yanlış Götürmez (İlkokul)", 0),
    THREE_FOR_ONE("3 Yanlış 1 Doğruyu Götürür", 3),
    FOUR_FOR_ONE("4 Yanlış 1 Doğruyu Götürür", 4)
}

/**
 * Optik form PDF çıktı modu.
 */
enum class OpticalFormPrintMode(val label: String, val subtitle: String) {
    BLANK(
        "Boş Optik Form (1 Sayfa)",
        "Öğrenci bilgileri boş; fotokopi veya genel kullanım için tek A4 sayfa"
    ),
    PREFILLED_BUBBLED(
        "Bilgiler Yazılı + Kodlu (Sınıf Seti)",
        "Her öğrenci için 1 sayfa: Ad, No, Şube hem yazılı hem kodlanmış — sadece cevaplar boş"
    ),
    PREFILLED_TEXT_ONLY(
        "Bilgiler Yazılı, Kodlama Öğrenciye",
        "Her öğrenci için 1 sayfa: Öğrenci adı/no yazılı, harf-rakam kodlamasını öğrenci yapar"
    )
}

/**
 * Tek bir ders bloğunun optik form yapılandırması.
 */
data class OpticalSubjectConfig(
    val id: String,
    val name: String,
    val questionCount: Int
)

/**
 * Optik form sayfa düzeni:
 * - FULL_A4: Klasik tam A4 sayfası (1 öğrenci/sayfa, Adı Soyadı kodlamalı).
 * - HALF_A5_TWO_UP: Dikey A4'te üst ve alt 2 öğrencilik A5 yarım sayfa (Okul No + Kitapçık + Cevap kodlamalı).
 */
enum class OpticalSheetLayoutType(
    val label: String,
    val shortBadge: String,
    val subtitle: String,
    val studentsPerA4: Int
) {
    FULL_A4(
        label = "Tam Sayfa (1 Öğrenci / A4)",
        shortBadge = "TAM SAYFA",
        subtitle = "Klasik A4: Ad-Soyad + Okul No + Şube + Kitapçık + 80+ soru",
        studentsPerA4 = 1
    ),
    HALF_A5_TWO_UP(
        label = "Mini Yarım Sayfa (2 Öğrenci / A4)",
        shortBadge = "MİNİ 2'Lİ",
        subtitle = "Dikey A4 üst-alt 2 öğrenci (%50 tasarruf): Yazılı bilgi + Okul No + Kitapçık + 40 soruya kadar",
        studentsPerA4 = 2
    )
}

/**
 * İlkokul sınıf düzeyleri için tek dokunuşla hazır şablonlar.
 */
enum class OpticalExamPreset(
    val label: String,
    val gradeBadge: String,
    val choiceCount: Int,
    val bookletCount: Int,
    val subjects: List<OpticalSubjectConfig>,
    val layoutType: OpticalSheetLayoutType = OpticalSheetLayoutType.FULL_A4,
    val continuousNumbering: Boolean = false
) {
    GRADE_4_FULL(
        label = "4. Sınıf Genel Deneme (4 Ders × 20 Soru)",
        gradeBadge = "4. SINIF",
        choiceCount = 4,
        bookletCount = 2,
        subjects = listOf(
            OpticalSubjectConfig("turkce", "TÜRKÇE", 20),
            OpticalSubjectConfig("matematik", "MATEMATİK", 20),
            OpticalSubjectConfig("fen", "FEN BİLİMLERİ", 20),
            OpticalSubjectConfig("sosyal", "SOSYAL BİLGİLER", 20)
        )
    ),
    GRADE_3_FULL(
        label = "3. Sınıf Genel Deneme (4 Ders × 15 Soru)",
        gradeBadge = "3. SINIF",
        choiceCount = 4,
        bookletCount = 2,
        subjects = listOf(
            OpticalSubjectConfig("turkce", "TÜRKÇE", 15),
            OpticalSubjectConfig("matematik", "MATEMATİK", 15),
            OpticalSubjectConfig("fen", "FEN BİLİMLERİ", 15),
            OpticalSubjectConfig("hayat", "HAYAT BİLGİSİ", 15)
        )
    ),
    GRADE_2_FULL(
        label = "2. Sınıf Deneme (3 Ders × 15 Soru • 3 Şık)",
        gradeBadge = "2. SINIF",
        choiceCount = 3,
        bookletCount = 1,
        subjects = listOf(
            OpticalSubjectConfig("turkce", "TÜRKÇE", 15),
            OpticalSubjectConfig("matematik", "MATEMATİK", 15),
            OpticalSubjectConfig("hayat", "HAYAT BİLGİSİ", 15)
        )
    ),
    GRADE_1_FULL(
        label = "1. Sınıf Deneme (2 Ders × 10 Soru • 3 Şık)",
        gradeBadge = "1. SINIF",
        choiceCount = 3,
        bookletCount = 1,
        subjects = listOf(
            OpticalSubjectConfig("turkce", "TÜRKÇE", 10),
            OpticalSubjectConfig("matematik", "MATEMATİK", 10)
        )
    ),
    SINGLE_SUBJECT_20(
        label = "Tek Ders Kazanım (Tam Sayfa • 20 Soru)",
        gradeBadge = "KAZANIM",
        choiceCount = 4,
        bookletCount = 1,
        subjects = listOf(
            OpticalSubjectConfig("matematik", "MATEMATİK", 20)
        ),
        layoutType = OpticalSheetLayoutType.FULL_A4
    ),
    MINI_SINGLE_20(
        label = "✂ Mini Tek Ders (20 Soru • 2 Öğr/A4)",
        gradeBadge = "MİNİ TEST",
        choiceCount = 4,
        bookletCount = 1,
        subjects = listOf(
            OpticalSubjectConfig("matematik", "MATEMATİK", 20)
        ),
        layoutType = OpticalSheetLayoutType.HALF_A5_TWO_UP
    ),
    MINI_SINGLE_40(
        label = "✂ Mini Tek Ders (40 Soru • 2 Öğr/A4)",
        gradeBadge = "MİNİ 40",
        choiceCount = 4,
        bookletCount = 2,
        subjects = listOf(
            OpticalSubjectConfig("matematik", "MATEMATİK", 40)
        ),
        layoutType = OpticalSheetLayoutType.HALF_A5_TWO_UP
    ),
    MINI_MIXED_40(
        label = "✂ Mini Tüm Dersler (4×10 • 2 Öğr/A4)",
        gradeBadge = "MİNİ DENEME",
        choiceCount = 4,
        bookletCount = 2,
        subjects = listOf(
            OpticalSubjectConfig("turkce", "TÜRKÇE", 10),
            OpticalSubjectConfig("matematik", "MATEMATİK", 10),
            OpticalSubjectConfig("fen", "FEN BİLİMLERİ", 10),
            OpticalSubjectConfig("sosyal", "SOSYAL BİLGİLER", 10)
        ),
        layoutType = OpticalSheetLayoutType.HALF_A5_TWO_UP
    ),
    MINI_CONTINUOUS_MIXED(
        label = "✂ Mini Sıralı Karma (1-20 Art Arda • 2 Öğr/A4)",
        gradeBadge = "MİNİ SIRALI",
        choiceCount = 4,
        bookletCount = 1,
        subjects = listOf(
            OpticalSubjectConfig("turkce", "TÜRKÇE", 5),
            OpticalSubjectConfig("matematik", "MATEMATİK", 5),
            OpticalSubjectConfig("sosyal", "SOSYAL BİLGİLER", 5),
            OpticalSubjectConfig("fen", "FEN BİLİMLERİ", 5)
        ),
        layoutType = OpticalSheetLayoutType.HALF_A5_TWO_UP,
        continuousNumbering = true
    )
}

/**
 * Veliye yayınlanan optik sınavlarda sınıf geneli karşılaştırma için ders bazlı özet (KVKK uyumlu: öğrenci ismi içermez).
 */
data class PublishedSubjectClassStat(
    val subjectId: String,
    val subjectName: String,
    val questionCount: Int,
    val avgCorrect: Double,
    val avgWrong: Double,
    val avgBlank: Double,
    val avgNet: Double,
    val successPercent: Double,
    val highestNet: Double
)

/**
 * Bir öğrencinin sınavdaki sınıf ve şube sıralama / yüzdelik dilim bilgisi.
 * `studentRankings` haritası yalnızca öğrenci ID'si (veya numara anahtarı) ile eşleşir;
 * hiçbir başka öğrencinin adı veya puanı yer almaz.
 */
data class PublishedStudentStanding(
    val rank: Int,
    val percentile: Double,
    val sectionLabel: String = "",
    val sectionRank: Int = 0,
    val sectionParticipantCount: Int = 0
)

/**
 * Öğretmenin "Velilere Yayınla" dediği anda hesaplanıp sınav belgesine gömülen sınıf istatistikleri.
 * Veli tarafı sınıfın diğer öğrencilerinin sonuçlarını okumadan (0 ek okuma!) kendi çocuğunu
 * ulusal/il geneli deneme karnesi standardında sınıfla karşılaştırabilir.
 */
data class PublishedOpticalExamStats(
    val participantCount: Int = 0,
    val avgScore100: Double = 0.0,
    val avgNet: Double = 0.0,
    val highestScore100: Double = 0.0,
    val lowestScore100: Double = 0.0,
    val medianScore100: Double = 0.0,
    val scoreBuckets: Map<String, Int> = emptyMap(),
    val subjectAverages: List<PublishedSubjectClassStat> = emptyList(),
    val sectionSummaries: List<OpticalSectionSummary> = emptyList(),
    val questionSuccessPercents: Map<String, List<Double>> = emptyMap(),
    val studentRankings: Map<String, PublishedStudentStanding> = emptyMap()
) {
    fun standingFor(studentId: String, studentNumber: String = ""): PublishedStudentStanding? {
        if (studentId.isNotBlank()) {
            studentRankings[studentId]?.let { return it }
        }
        val cleanNum = studentNumber.trim()
        if (cleanNum.isNotBlank()) {
            studentRankings["num_$cleanNum"]?.let { return it }
        }
        return null
    }
}

/**
 * Bir optik sınavın tüm yapılandırması ve kitapçık bazlı cevap anahtarları.
 */
data class OpticalExamDefinition(
    val id: String,
    val classId: String,
    val title: String,
    val subtitle: String = "",
    val gradeBadge: String = "4. SINIF",
    val examDateYmd: String = OpticalExamAnalyticsEngine.todayYmd(),
    val subjects: List<OpticalSubjectConfig> = OpticalExamPreset.GRADE_4_FULL.subjects,
    val choiceCount: Int = 4,
    val bookletCount: Int = 2,
    val penaltyRule: OpticalPenaltyRule = OpticalPenaltyRule.NONE,
    val layoutType: OpticalSheetLayoutType = OpticalSheetLayoutType.FULL_A4,
    val continuousNumbering: Boolean = false,
    val answerKeysByBooklet: Map<String, Map<String, List<String>>> = emptyMap(),
    val isPublishedToParents: Boolean = false,
    val previewStudentIds: List<String> = emptyList(),
    val publishedAt: Long = 0L,
    val publishedClassStats: PublishedOpticalExamStats? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val isTestPreviewActive: Boolean
        get() = !isPublishedToParents && previewStudentIds.isNotEmpty()

    fun isVisibleToStudent(studentId: String): Boolean {
        if (isPublishedToParents) return true
        val cleanId = studentId.trim()
        return cleanId.isNotEmpty() && cleanId in previewStudentIds
    }

    val isHalfSheetTwoUp: Boolean
        get() = layoutType == OpticalSheetLayoutType.HALF_A5_TWO_UP

    /**
     * Yalnızca Mini Yarım Sayfa sınavlarda geçerlidir: dersler ayrı ayrı 1'den başlamak yerine
     * 1'den toplam soru sayısına kadar art arda numaralanır (ör. 1-5 Türkçe, 6-8 Mat, 9-10 Sosyal, 11-12 Fen).
     */
    val isContinuousMiniExam: Boolean
        get() = isHalfSheetTwoUp && continuousNumbering

    fun subjectStartQuestionNumber(subjectId: String): Int {
        if (!isContinuousMiniExam) return 1
        var offset = 1
        for (s in subjects) {
            if (s.id == subjectId) return offset
            offset += s.questionCount.coerceIn(1, 60)
        }
        return 1
    }

    fun displayQuestionNumber(subjectId: String, localIndex: Int): Int =
        subjectStartQuestionNumber(subjectId) + localIndex.coerceAtLeast(0)

    fun subjectQuestionRangeLabel(subjectId: String): String {
        val subj = subjects.firstOrNull { it.id == subjectId } ?: return ""
        val count = subj.questionCount.coerceIn(1, 60)
        if (!isContinuousMiniExam) return "$count soru"
        val start = subjectStartQuestionNumber(subjectId)
        val end = start + count - 1
        return if (start == end) "$start" else "$start-$end"
    }

    fun resolveGlobalQuestion(globalIndex: Int): Pair<OpticalSubjectConfig, Int>? {
        if (globalIndex < 0) return null
        var cursor = 0
        for (s in subjects) {
            val cnt = s.questionCount.coerceIn(1, 60)
            if (globalIndex < cursor + cnt) {
                return s to (globalIndex - cursor)
            }
            cursor += cnt
        }
        return null
    }

    fun requiredA4PageCount(studentCount: Int, printMode: OpticalFormPrintMode): Int {
        if (printMode == OpticalFormPrintMode.BLANK) return 1
        val count = studentCount.coerceAtLeast(1)
        return if (isHalfSheetTwoUp) (count + 1) / 2 else count
    }
    val totalQuestions: Int
        get() = subjects.sumOf { it.questionCount.coerceIn(1, 60) }

    val choiceLetters: List<String>
        get() = listOf("A", "B", "C", "D", "E").take(choiceCount.coerceIn(3, 5))

    val bookletLetters: List<String>
        get() = listOf("A", "B", "C", "D").take(bookletCount.coerceIn(1, 4))

    val effectiveSubjectsSubtitle: String
        get() = subtitle.trim().ifBlank {
            if (isContinuousMiniExam && subjects.size > 1) {
                subjects.joinToString(" • ") {
                    "${it.name.uppercase(Locale("tr", "TR"))} (${subjectQuestionRangeLabel(it.id)})"
                }
            } else {
                subjects.joinToString(" • ") { "${it.name.uppercase(Locale("tr", "TR"))} (${it.questionCount})" }
            }
        }

    fun answerKeyFor(booklet: String, subjectId: String): List<String> {
        val safeBooklet = booklet.uppercase(Locale.US).ifBlank { "A" }
        val subject = subjects.firstOrNull { it.id == subjectId } ?: return emptyList()
        val raw = answerKeysByBooklet[safeBooklet]?.get(subjectId)
            ?: answerKeysByBooklet["A"]?.get(subjectId)
            ?: emptyList()
        return List(subject.questionCount) { idx -> raw.getOrElse(idx) { "" }.trim().uppercase(Locale.US) }
    }

    fun answeredKeyCount(booklet: String = "A"): Int {
        val safeBooklet = booklet.uppercase(Locale.US).ifBlank { "A" }
        return subjects.sumOf { subj ->
            val list = answerKeysByBooklet[safeBooklet]?.get(subj.id).orEmpty()
            (0 until subj.questionCount).count { i ->
                list.getOrElse(i) { "" }.trim().isNotEmpty()
            }
        }
    }

    fun hasCompleteAnswerKey(booklet: String = "A"): Boolean =
        totalQuestions > 0 && answeredKeyCount(booklet) == totalQuestions

    companion object {
        fun fromPreset(
            classId: String,
            classRoom: ClassRoom?,
            preset: OpticalExamPreset,
            customTitle: String = ""
        ): OpticalExamDefinition {
            val now = System.currentTimeMillis()
            val gradeLabel = classRoom?.gradeLevel?.takeIf { it in 1..8 }?.let { "$it. SINIF" }
                ?: preset.gradeBadge
            val defaultTitle = customTitle.trim().ifBlank {
                if (preset.layoutType == OpticalSheetLayoutType.HALF_A5_TWO_UP) {
                    "$gradeLabel MİNİ OPTİK SINAV FORMU"
                } else {
                    "İLKOKUL $gradeLabel OPTİK CEVAP FORMU"
                }
            }
            return OpticalExamDefinition(
                id = "opt_${now}_${(100..999).random()}",
                classId = classId,
                title = defaultTitle,
                gradeBadge = gradeLabel,
                examDateYmd = OpticalExamAnalyticsEngine.todayYmd(now),
                subjects = preset.subjects,
                choiceCount = preset.choiceCount,
                bookletCount = preset.bookletCount,
                penaltyRule = OpticalPenaltyRule.NONE,
                layoutType = preset.layoutType,
                continuousNumbering = preset.continuousNumbering,
                answerKeysByBooklet = emptyMap(),
                createdAt = now,
                updatedAt = now
            )
        }
    }
}

/**
 * Bir öğrencinin okunan veya manuel girilen optik cevap kaydı.
 */
data class OpticalStudentScanResult(
    val id: String,
    val examId: String,
    val classId: String,
    val studentId: String,
    val studentName: String,
    val studentNumber: String,
    val gradeSectionLabel: String = "",
    val booklet: String = "A",
    val answersBySubject: Map<String, List<String>> = emptyMap(),
    val flaggedQuestions: Map<String, Set<Int>> = emptyMap(),
    val scannedAt: Long = System.currentTimeMillis(),
    val scanSource: String = "camera"
) {
    val totalFlaggedCount: Int
        get() = flaggedQuestions.values.sumOf { it.size }
}

/**
 * Tek bir ders için öğrenci puan/net özeti.
 */
data class OpticalSubjectScore(
    val subjectId: String,
    val subjectName: String,
    val questionCount: Int,
    val correct: Int,
    val wrong: Int,
    val blank: Int,
    val invalidDouble: Int,
    val net: Double,
    val scorePercent: Double
)

/**
 * Bir öğrencinin tüm sınav için değerlendirme sonucu.
 */
data class OpticalStudentEvaluation(
    val result: OpticalStudentScanResult,
    val totalQuestions: Int,
    val totalCorrect: Int,
    val totalWrong: Int,
    val totalBlank: Int,
    val totalInvalidDouble: Int,
    val totalNet: Double,
    val score100: Double,
    val classRank: Int,
    val subjectScores: List<OpticalSubjectScore>
)

/**
 * Ders bazlı sınıf geneli başarı özeti.
 */
data class OpticalSubjectClassSummary(
    val subjectId: String,
    val subjectName: String,
    val questionCount: Int,
    val avgCorrect: Double,
    val avgWrong: Double,
    val avgBlank: Double,
    val avgNet: Double,
    val successPercent: Double,
    val highestNet: Double = 0.0
)

/**
 * Madde güçlük düzeyine (doğru yanıtlanma yüzdesine) göre soru zorluk derecesi.
 */
enum class OpticalQuestionDifficulty(val label: String) {
    VERY_HARD("Çok Zor"),
    HARD("Zor"),
    MEDIUM("Orta"),
    EASY("Kolay"),
    VERY_EASY("Çok Kolay")
}

/**
 * Soru bazlı madde analizi ve şık (çeldirici) dağılımı.
 */
data class OpticalQuestionItemAnalysis(
    val subjectId: String,
    val subjectName: String,
    val questionNumber: Int,
    val correctChoice: String,
    val correctCount: Int,
    val wrongCount: Int,
    val blankCount: Int,
    val doubleCount: Int,
    val totalResponses: Int,
    val successPercent: Double,
    val choiceDistribution: Map<String, Int>
) {
    val difficulty: OpticalQuestionDifficulty
        get() = OpticalExamAnalyticsEngine.classifyQuestionDifficulty(successPercent)
}

/**
 * Şube / sınıf bazlı karşılaştırma özeti.
 */
data class OpticalSectionSummary(
    val sectionLabel: String,
    val studentCount: Int,
    val avgScore100: Double,
    val avgNet: Double,
    val maxScore100: Double,
    val minScore100: Double
)

/**
 * Bir ders özelinde tek bir öğrencinin başarı sırası ve performans özeti.
 */
data class OpticalSubjectStudentRankEntry(
    val subjectRank: Int,
    val evaluation: OpticalStudentEvaluation,
    val subjectScore: OpticalSubjectScore,
    val diffFromClassAvgPercent: Double
)

enum class OpticalQuestionOutcome(val label: String, val shortBadge: String) {
    CORRECT("Doğru", "✓ Doğru"),
    WRONG("Yanlış", "✕ Yanlış"),
    DOUBLE_MARKED("Çift İşaret", "⚠ Çift"),
    BLANK("Boş", "○ Boş"),
    NO_KEY("Anahtar Yok", "—")
}

data class OpticalIndividualQuestionRow(
    val subjectId: String,
    val subjectName: String,
    val questionNumber: Int,
    val localIndex: Int,
    val expectedChoice: String,
    val givenChoice: String,
    val outcome: OpticalQuestionOutcome,
    val classSuccessPercent: Double?,
    val difficulty: OpticalQuestionDifficulty?
)

data class OpticalIndividualCoachingInsights(
    val performanceLabel: String,
    val strongestSubject: OpticalSubjectScore?,
    val focusSubject: OpticalSubjectScore?,
    val quickWinMissedQuestions: List<OpticalIndividualQuestionRow>,
    val challengingQuestionsLabel: String,
    val challengingHitCount: Int,
    val challengingTotalCount: Int,
    val missedQuestionsBySubject: List<Pair<String, List<Int>>>
)

/**
 * Sınavın tüm yönleriyle (genel, şube, ders, soru ve bireysel) değerlendirme raporu.
 */
data class OpticalClassEvaluationReport(
    val exam: OpticalExamDefinition,
    val evaluations: List<OpticalStudentEvaluation>,
    val participantCount: Int,
    val avgScore100: Double,
    val avgNet: Double,
    val highestScore100: Double,
    val lowestScore100: Double,
    val scoreBuckets: Map<String, Int>,
    val subjectSummaries: List<OpticalSubjectClassSummary>,
    val sectionSummaries: List<OpticalSectionSummary>,
    val itemAnalyses: List<OpticalQuestionItemAnalysis>,
    val hardestQuestions: List<OpticalQuestionItemAnalysis>,
    val medianScore100: Double = 0.0,
    val studentStandings: Map<String, PublishedStudentStanding> = emptyMap()
) {
    fun resolveStudentStanding(eval: OpticalStudentEvaluation): PublishedStudentStanding? {
        val sid = eval.result.studentId.trim()
        if (sid.isNotBlank()) {
            studentStandings[sid]?.let { return it }
        }
        val cleanNum = eval.result.studentNumber.trim()
        if (cleanNum.isNotBlank()) {
            studentStandings["num_$cleanNum"]?.let { return it }
        }
        if (participantCount <= 0 || eval.classRank <= 0) return null
        val pct = OpticalExamAnalyticsEngine.round2(
            ((eval.classRank.toDouble() / participantCount.toDouble()) * 100.0).coerceIn(1.0, 100.0)
        )
        return PublishedStudentStanding(
            rank = eval.classRank,
            percentile = pct,
            sectionLabel = eval.result.gradeSectionLabel.trim(),
            sectionRank = 0,
            sectionParticipantCount = 0
        )
    }
}

/**
 * Saf (Android/UI bağımsız) optik sınav puanlama, net hesaplama, şube/ders/soru madde analizi motoru.
 */
object OpticalExamAnalyticsEngine {

    const val DOUBLE_MARK_TOKEN = "*"

    fun todayYmd(nowMs: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun formatYmdTr(ymd: String): String {
        val parts = ymd.trim().split("-")
        if (parts.size != 3) return ymd
        val y = parts[0].toIntOrNull() ?: return ymd
        val m = parts[1].toIntOrNull() ?: return ymd
        val d = parts[2].toIntOrNull() ?: return ymd
        val months = listOf(
            "Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran",
            "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık"
        )
        val mName = months.getOrElse(m - 1) { return ymd }
        return "$d $mName $y"
    }

    fun computeNet(correct: Int, wrong: Int, penaltyRule: OpticalPenaltyRule): Double {
        val penalty = if (penaltyRule.wrongPerRight > 0) {
            wrong.toDouble() / penaltyRule.wrongPerRight.toDouble()
        } else {
            0.0
        }
        return (correct.toDouble() - penalty).coerceAtLeast(0.0)
    }

    fun round2(value: Double): Double = (value * 100.0).roundToInt() / 100.0

    fun formatDecimalTr(value: Double, decimals: Int = 2): String {
        val pattern = if (decimals == 1) "%.1f" else "%.2f"
        return String.format(Locale.forLanguageTag("tr-TR"), pattern, value)
    }

    /**
     * Doğru yanıtlanma yüzdesine göre sorunun zorluk derecesini sınıflandırır.
     * - < %25: Çok Zor
     * - %25..<%45: Zor
     * - %45..<%70: Orta
     * - %70..<%85: Kolay
     * - >= %85: Çok Kolay
     */
    fun classifyQuestionDifficulty(successPercent: Double): OpticalQuestionDifficulty = when {
        successPercent < 25.0 -> OpticalQuestionDifficulty.VERY_HARD
        successPercent < 45.0 -> OpticalQuestionDifficulty.HARD
        successPercent < 70.0 -> OpticalQuestionDifficulty.MEDIUM
        successPercent < 85.0 -> OpticalQuestionDifficulty.EASY
        else -> OpticalQuestionDifficulty.VERY_EASY
    }

    /**
     * Tüm soruları ders bazlı gruplar ve her dersin kendi içinde
     * en az doğru cevaplanılandan (en zor) en çok doğru cevaplanılana (en kolay) sıralar.
     */
    fun groupItemsBySubjectHardestFirst(
        exam: OpticalExamDefinition,
        itemAnalyses: List<OpticalQuestionItemAnalysis>
    ): List<Pair<OpticalSubjectConfig, List<OpticalQuestionItemAnalysis>>> {
        val bySubjectId = itemAnalyses.groupBy { it.subjectId }
        val comparator = compareBy<OpticalQuestionItemAnalysis> { it.correctCount }
            .thenBy { it.successPercent }
            .thenByDescending { it.wrongCount }
            .thenBy { it.questionNumber }
        return exam.subjects.mapNotNull { subj ->
            val sorted = bySubjectId[subj.id].orEmpty().sortedWith(comparator)
            if (sorted.isEmpty()) null else subj to sorted
        }
    }

    /**
     * Belirli bir ders için tüm öğrencileri başarı sırasına (yüzde, net, doğru azalan; yanlış artan; ad artan)
     * göre sıralar ve eşit başarı/net durumunda standart rekabet sıralaması uygular.
     */
    fun rankStudentsForSubject(
        report: OpticalClassEvaluationReport,
        subjectId: String
    ): List<OpticalSubjectStudentRankEntry> {
        val classAvgPercent = report.subjectSummaries
            .firstOrNull { it.subjectId == subjectId }
            ?.successPercent ?: 0.0

        val raw = report.evaluations.mapNotNull { ev ->
            val score = ev.subjectScores.firstOrNull { it.subjectId == subjectId } ?: return@mapNotNull null
            ev to score
        }.sortedWith(
            compareByDescending<Pair<OpticalStudentEvaluation, OpticalSubjectScore>> { it.second.scorePercent }
                .thenByDescending { it.second.net }
                .thenByDescending { it.second.correct }
                .thenBy { it.second.wrong }
                .thenBy { it.first.result.studentName.lowercase(Locale("tr", "TR")) }
        )

        return raw.mapIndexed { idx, (ev, score) ->
            val rank = if (idx > 0 &&
                raw[idx - 1].second.scorePercent == score.scorePercent &&
                raw[idx - 1].second.net == score.net
            ) {
                var r = idx
                while (r > 0 &&
                    raw[r - 1].second.scorePercent == score.scorePercent &&
                    raw[r - 1].second.net == score.net
                ) {
                    r--
                }
                r + 1
            } else {
                idx + 1
            }
            OpticalSubjectStudentRankEntry(
                subjectRank = rank,
                evaluation = ev,
                subjectScore = score,
                diffFromClassAvgPercent = round2(score.scorePercent - classAvgPercent)
            )
        }
    }

    /**
     * Sınavdaki tüm dersler için (ders sırasını koruyarak) öğrenci başarı listelerini üretir.
     */
    fun buildSubjectRankings(
        report: OpticalClassEvaluationReport
    ): List<Pair<OpticalSubjectConfig, List<OpticalSubjectStudentRankEntry>>> {
        return report.exam.subjects.mapNotNull { subj ->
            val entries = rankStudentsForSubject(report, subj.id)
            if (entries.isEmpty()) null else subj to entries
        }
    }

    fun evaluateStudent(
        exam: OpticalExamDefinition,
        result: OpticalStudentScanResult
    ): OpticalStudentEvaluation {
        val subjectScores = mutableListOf<OpticalSubjectScore>()
        var totalCorrect = 0
        var totalWrong = 0
        var totalBlank = 0
        var totalDouble = 0

        exam.subjects.forEach { subj ->
            val key = exam.answerKeyFor(result.booklet, subj.id)
            val answers = result.answersBySubject[subj.id].orEmpty()
            var c = 0
            var w = 0
            var b = 0
            var dbl = 0

            for (i in 0 until subj.questionCount) {
                val expected = key.getOrElse(i) { "" }.trim().uppercase(Locale.US)
                val given = answers.getOrElse(i) { "" }.trim().uppercase(Locale.US)
                when {
                    given.isEmpty() -> b++
                    given == DOUBLE_MARK_TOKEN -> {
                        dbl++
                        w++
                    }
                    expected.isEmpty() -> {
                        // Cevap anahtarı boş bırakılan / iptal edilen soru doğru sayılmaz, boş işlenir
                        b++
                    }
                    given == expected -> c++
                    else -> w++
                }
            }
            val net = round2(computeNet(c, w, exam.penaltyRule))
            val pct = if (subj.questionCount > 0) round2((net / subj.questionCount.toDouble()) * 100.0) else 0.0
            subjectScores.add(
                OpticalSubjectScore(
                    subjectId = subj.id,
                    subjectName = subj.name,
                    questionCount = subj.questionCount,
                    correct = c,
                    wrong = w,
                    blank = b,
                    invalidDouble = dbl,
                    net = net,
                    scorePercent = pct
                )
            )
            totalCorrect += c
            totalWrong += w
            totalBlank += b
            totalDouble += dbl
        }

        val totalQ = exam.totalQuestions.coerceAtLeast(1)
        val totalNet = round2(computeNet(totalCorrect, totalWrong, exam.penaltyRule))
        val score100 = round2(((totalNet / totalQ.toDouble()) * 100.0).coerceIn(0.0, 100.0))

        return OpticalStudentEvaluation(
            result = result,
            totalQuestions = exam.totalQuestions,
            totalCorrect = totalCorrect,
            totalWrong = totalWrong,
            totalBlank = totalBlank,
            totalInvalidDouble = totalDouble,
            totalNet = totalNet,
            score100 = score100,
            classRank = 1,
            subjectScores = subjectScores
        )
    }

    fun evaluateClass(
        exam: OpticalExamDefinition,
        results: List<OpticalStudentScanResult>,
        sectionFilter: String? = null
    ): OpticalClassEvaluationReport {
        val filtered = if (sectionFilter.isNullOrBlank() || sectionFilter == "TÜMÜ") {
            results
        } else {
            results.filter { it.gradeSectionLabel.trim().equals(sectionFilter.trim(), ignoreCase = true) }
        }

        val rawEvals = filtered.map { evaluateStudent(exam, it) }
            .sortedWith(
                compareByDescending<OpticalStudentEvaluation> { it.score100 }
                    .thenByDescending { it.totalNet }
                    .thenByDescending { it.totalCorrect }
                    .thenBy { it.result.studentName.lowercase(Locale("tr", "TR")) }
            )

        // Eşit puan/net alanlara aynı sıra numarası (standart rekabet sıralaması)
        val rankedEvals = rawEvals.mapIndexed { idx, ev ->
            val rank = if (idx > 0 &&
                rawEvals[idx - 1].score100 == ev.score100 &&
                rawEvals[idx - 1].totalNet == ev.totalNet
            ) {
                // Öncekiyle aynı dereceyi bul
                var r = idx
                while (r > 0 &&
                    rawEvals[r - 1].score100 == ev.score100 &&
                    rawEvals[r - 1].totalNet == ev.totalNet
                ) {
                    r--
                }
                r + 1
            } else {
                idx + 1
            }
            ev.copy(classRank = rank)
        }

        val count = rankedEvals.size
        val avgScore = if (count > 0) round2(rankedEvals.sumOf { it.score100 } / count) else 0.0
        val avgNet = if (count > 0) round2(rankedEvals.sumOf { it.totalNet } / count) else 0.0
        val maxScore = rankedEvals.maxOfOrNull { it.score100 } ?: 0.0
        val minScore = rankedEvals.minOfOrNull { it.score100 } ?: 0.0
        val sortedScores = rankedEvals.map { it.score100 }.sorted()
        val medianScore = if (count == 0) {
            0.0
        } else if (sortedScores.size % 2 == 1) {
            sortedScores[sortedScores.size / 2]
        } else {
            round2((sortedScores[sortedScores.size / 2 - 1] + sortedScores[sortedScores.size / 2]) / 2.0)
        }

        val buckets = linkedMapOf(
            "85-100" to rankedEvals.count { it.score100 >= 85.0 },
            "70-84" to rankedEvals.count { it.score100 >= 70.0 && it.score100 < 85.0 },
            "50-69" to rankedEvals.count { it.score100 >= 50.0 && it.score100 < 70.0 },
            "0-49" to rankedEvals.count { it.score100 < 50.0 }
        )

        val subjectSummaries = exam.subjects.map { subj ->
            val scores = rankedEvals.mapNotNull { ev -> ev.subjectScores.firstOrNull { it.subjectId == subj.id } }
            val n = scores.size
            val aC = if (n > 0) round2(scores.sumOf { it.correct }.toDouble() / n) else 0.0
            val aW = if (n > 0) round2(scores.sumOf { it.wrong }.toDouble() / n) else 0.0
            val aB = if (n > 0) round2(scores.sumOf { it.blank }.toDouble() / n) else 0.0
            val aNet = if (n > 0) round2(scores.sumOf { it.net } / n) else 0.0
            val maxSubjNet = scores.maxOfOrNull { it.net } ?: 0.0
            val pct = if (subj.questionCount > 0 && n > 0) {
                round2(((aNet / subj.questionCount.toDouble()) * 100.0).coerceIn(0.0, 100.0))
            } else {
                0.0
            }
            OpticalSubjectClassSummary(
                subjectId = subj.id,
                subjectName = subj.name,
                questionCount = subj.questionCount,
                avgCorrect = aC,
                avgWrong = aW,
                avgBlank = aB,
                avgNet = aNet,
                successPercent = pct,
                highestNet = round2(maxSubjNet)
            )
        }

        // Şube bazlı kırılım (tüm sonuçlar üzerinden)
        val allEvals = if (filtered.size == results.size) rankedEvals else results.map { evaluateStudent(exam, it) }
        val sectionSummaries = allEvals
            .groupBy { it.result.gradeSectionLabel.trim().ifBlank { "Sınıf" } }
            .map { (sec, list) ->
                val n = list.size
                OpticalSectionSummary(
                    sectionLabel = sec,
                    studentCount = n,
                    avgScore100 = round2(list.sumOf { it.score100 } / n),
                    avgNet = round2(list.sumOf { it.totalNet } / n),
                    maxScore100 = list.maxOf { it.score100 },
                    minScore100 = list.minOf { it.score100 }
                )
            }
            .sortedByDescending { it.avgScore100 }

        // Soru bazlı madde analizi
        val itemAnalyses = mutableListOf<OpticalQuestionItemAnalysis>()
        exam.subjects.forEach { subj ->
            val keyA = exam.answerKeyFor("A", subj.id)
            for (i in 0 until subj.questionCount) {
                val dist = linkedMapOf<String, Int>()
                exam.choiceLetters.forEach { dist[it] = 0 }
                var cCnt = 0
                var wCnt = 0
                var bCnt = 0
                var dCnt = 0

                filtered.forEach { res ->
                    val expected = exam.answerKeyFor(res.booklet, subj.id).getOrElse(i) { "" }
                    val given = res.answersBySubject[subj.id]?.getOrElse(i) { "" }?.trim()?.uppercase(Locale.US).orEmpty()
                    when {
                        given.isEmpty() -> bCnt++
                        given == DOUBLE_MARK_TOKEN -> {
                            dCnt++
                            wCnt++
                        }
                        else -> {
                            dist[given] = (dist[given] ?: 0) + 1
                            if (expected.isNotEmpty() && given == expected) cCnt++ else if (expected.isNotEmpty()) wCnt++ else bCnt++
                        }
                    }
                }

                val pct = if (count > 0) round2((cCnt.toDouble() / count.toDouble()) * 100.0) else 0.0
                itemAnalyses.add(
                    OpticalQuestionItemAnalysis(
                        subjectId = subj.id,
                        subjectName = subj.name,
                        questionNumber = exam.displayQuestionNumber(subj.id, i),
                        correctChoice = keyA.getOrElse(i) { "" },
                        correctCount = cCnt,
                        wrongCount = wCnt,
                        blankCount = bCnt,
                        doubleCount = dCnt,
                        totalResponses = count,
                        successPercent = pct,
                        choiceDistribution = dist
                    )
                )
            }
        }

        val hardest = itemAnalyses
            .filter { it.totalResponses > 0 && it.correctChoice.isNotEmpty() }
            .sortedWith(compareBy<OpticalQuestionItemAnalysis> { it.successPercent }.thenByDescending { it.wrongCount })
            .take(5)

        val sectionRankMap = mutableMapOf<String, Pair<Int, Int>>()
        rankedEvals
            .groupBy { it.result.gradeSectionLabel.trim().ifBlank { "Sınıf" } }
            .forEach { (_, secList) ->
                val secSorted = secList.sortedWith(
                    compareByDescending<OpticalStudentEvaluation> { it.score100 }
                        .thenByDescending { it.totalNet }
                        .thenByDescending { it.totalCorrect }
                )
                val secCount = secSorted.size
                secSorted.forEachIndexed { idx, ev ->
                    val secRank = if (idx > 0 &&
                        secSorted[idx - 1].score100 == ev.score100 &&
                        secSorted[idx - 1].totalNet == ev.totalNet
                    ) {
                        var r = idx
                        while (r > 0 &&
                            secSorted[r - 1].score100 == ev.score100 &&
                            secSorted[r - 1].totalNet == ev.totalNet
                        ) r--
                        r + 1
                    } else {
                        idx + 1
                    }
                    sectionRankMap[ev.result.id] = secRank to secCount
                }
            }

        val studentStandings = LinkedHashMap<String, PublishedStudentStanding>()
        if (count > 0) {
            rankedEvals.forEach { ev ->
                val percentile = round2(((ev.classRank.toDouble() / count.toDouble()) * 100.0).coerceIn(1.0, 100.0))
                val secLabel = ev.result.gradeSectionLabel.trim()
                val (secRank, secCount) = sectionRankMap[ev.result.id] ?: (ev.classRank to count)
                val standing = PublishedStudentStanding(
                    rank = ev.classRank,
                    percentile = percentile,
                    sectionLabel = secLabel,
                    sectionRank = secRank,
                    sectionParticipantCount = secCount
                )
                if (ev.result.studentId.isNotBlank()) {
                    studentStandings[ev.result.studentId] = standing
                }
                val cleanNum = ev.result.studentNumber.trim()
                if (cleanNum.isNotBlank()) {
                    studentStandings["num_$cleanNum"] = standing
                }
            }
        }

        return OpticalClassEvaluationReport(
            exam = exam,
            evaluations = rankedEvals,
            participantCount = count,
            avgScore100 = avgScore,
            avgNet = avgNet,
            highestScore100 = maxScore,
            lowestScore100 = minScore,
            scoreBuckets = buckets,
            subjectSummaries = subjectSummaries,
            sectionSummaries = sectionSummaries,
            itemAnalyses = itemAnalyses,
            hardestQuestions = hardest,
            medianScore100 = medianScore,
            studentStandings = studentStandings
        )
    }

    /**
     * Velilere yayınlanacak sınav belgesine gömülmek üzere KVKK uyumlu sınıf özetini ve
     * öğrenci bazlı derece / yüzdelik dilim tablosunu üretir (başka öğrenci adları yer almaz).
     */
    fun buildPublishedClassStats(
        exam: OpticalExamDefinition,
        results: List<OpticalStudentScanResult>
    ): PublishedOpticalExamStats {
        val report = evaluateClass(exam, results)
        val count = report.participantCount
        if (count == 0) {
            return PublishedOpticalExamStats()
        }

        val sortedScores = report.evaluations.map { it.score100 }.sorted()
        val median = if (sortedScores.size % 2 == 1) {
            sortedScores[sortedScores.size / 2]
        } else {
            round2((sortedScores[sortedScores.size / 2 - 1] + sortedScores[sortedScores.size / 2]) / 2.0)
        }

        val subjectAverages = report.subjectSummaries.map { ss ->
            val maxNet = report.evaluations
                .mapNotNull { ev -> ev.subjectScores.firstOrNull { it.subjectId == ss.subjectId }?.net }
                .maxOrNull() ?: 0.0
            PublishedSubjectClassStat(
                subjectId = ss.subjectId,
                subjectName = ss.subjectName,
                questionCount = ss.questionCount,
                avgCorrect = ss.avgCorrect,
                avgWrong = ss.avgWrong,
                avgBlank = ss.avgBlank,
                avgNet = ss.avgNet,
                successPercent = ss.successPercent,
                highestNet = round2(maxNet)
            )
        }

        val questionSuccessPercents = LinkedHashMap<String, List<Double>>()
        exam.subjects.forEach { subj ->
            val itemsForSubj = report.itemAnalyses
                .filter { it.subjectId == subj.id }
                .sortedBy { it.questionNumber }
            questionSuccessPercents[subj.id] = List(subj.questionCount) { idx ->
                itemsForSubj.getOrNull(idx)?.successPercent ?: 0.0
            }
        }

        // Şube bazlı sıralamalar
        val sectionRankByEvalKey = mutableMapOf<String, Pair<Int, Int>>()
        report.evaluations
            .groupBy { it.result.gradeSectionLabel.trim().ifBlank { "Sınıf" } }
            .forEach { (_, secList) ->
                val secSorted = secList.sortedWith(
                    compareByDescending<OpticalStudentEvaluation> { it.score100 }
                        .thenByDescending { it.totalNet }
                        .thenByDescending { it.totalCorrect }
                )
                val secCount = secSorted.size
                secSorted.forEachIndexed { idx, ev ->
                    val secRank = if (idx > 0 &&
                        secSorted[idx - 1].score100 == ev.score100 &&
                        secSorted[idx - 1].totalNet == ev.totalNet
                    ) {
                        var r = idx
                        while (r > 0 &&
                            secSorted[r - 1].score100 == ev.score100 &&
                            secSorted[r - 1].totalNet == ev.totalNet
                        ) r--
                        r + 1
                    } else {
                        idx + 1
                    }
                    sectionRankByEvalKey[ev.result.id] = secRank to secCount
                }
            }

        val studentRankings = LinkedHashMap<String, PublishedStudentStanding>()
        report.evaluations.forEach { ev ->
            val percentile = round2(((ev.classRank.toDouble() / count.toDouble()) * 100.0).coerceIn(1.0, 100.0))
            val secLabel = ev.result.gradeSectionLabel.trim()
            val (secRank, secCount) = sectionRankByEvalKey[ev.result.id] ?: (ev.classRank to count)
            val standing = PublishedStudentStanding(
                rank = ev.classRank,
                percentile = percentile,
                sectionLabel = secLabel,
                sectionRank = secRank,
                sectionParticipantCount = secCount
            )
            if (ev.result.studentId.isNotBlank()) {
                studentRankings[ev.result.studentId] = standing
            }
            val cleanNum = ev.result.studentNumber.trim()
            if (cleanNum.isNotBlank()) {
                studentRankings["num_$cleanNum"] = standing
            }
        }

        return PublishedOpticalExamStats(
            participantCount = count,
            avgScore100 = report.avgScore100,
            avgNet = report.avgNet,
            highestScore100 = report.highestScore100,
            lowestScore100 = report.lowestScore100,
            medianScore100 = median,
            scoreBuckets = report.scoreBuckets,
            subjectAverages = subjectAverages,
            sectionSummaries = report.sectionSummaries,
            questionSuccessPercents = questionSuccessPercents,
            studentRankings = studentRankings
        )
    }

    /**
     * Veli ekranında çocuğun kişisel A4 PDF sınav sonuç belgesini oluşturmak için
     * yalnızca çocuğun kendi sonucu ve yayınlanmış sınıf ortalamalarıyla sentetik rapor üretir.
     */
    fun buildSyntheticReportForParent(
        exam: OpticalExamDefinition,
        studentResult: OpticalStudentScanResult,
        stats: PublishedOpticalExamStats?
    ): OpticalClassEvaluationReport {
        val rawEval = evaluateStudent(exam, studentResult)
        val standing = stats?.standingFor(studentResult.studentId, studentResult.studentNumber)
        val rankedEval = rawEval.copy(classRank = standing?.rank ?: 0)

        val subjectSummaries = if (stats != null && stats.subjectAverages.isNotEmpty()) {
            stats.subjectAverages.map { s ->
                OpticalSubjectClassSummary(
                    subjectId = s.subjectId,
                    subjectName = s.subjectName,
                    questionCount = s.questionCount,
                    avgCorrect = s.avgCorrect,
                    avgWrong = s.avgWrong,
                    avgBlank = s.avgBlank,
                    avgNet = s.avgNet,
                    successPercent = s.successPercent,
                    highestNet = s.highestNet
                )
            }
        } else {
            rankedEval.subjectScores.map { s ->
                OpticalSubjectClassSummary(
                    subjectId = s.subjectId,
                    subjectName = s.subjectName,
                    questionCount = s.questionCount,
                    avgCorrect = s.correct.toDouble(),
                    avgWrong = s.wrong.toDouble(),
                    avgBlank = s.blank.toDouble(),
                    avgNet = s.net,
                    successPercent = s.scorePercent,
                    highestNet = s.net
                )
            }
        }

        val anonymousItemAnalyses = if (stats != null && stats.participantCount > 0 && stats.questionSuccessPercents.isNotEmpty()) {
            buildList {
                exam.subjects.forEach { subj ->
                    val percents = stats.questionSuccessPercents[subj.id].orEmpty()
                    val key = exam.answerKeyFor(studentResult.booklet, subj.id)
                    for (i in 0 until subj.questionCount) {
                        val pct = percents.getOrNull(i) ?: continue
                        add(
                            OpticalQuestionItemAnalysis(
                                subjectId = subj.id,
                                subjectName = subj.name,
                                questionNumber = exam.displayQuestionNumber(subj.id, i),
                                correctChoice = key.getOrElse(i) { "" },
                                correctCount = ((pct / 100.0) * stats.participantCount).roundToInt(),
                                wrongCount = 0,
                                blankCount = 0,
                                doubleCount = 0,
                                totalResponses = stats.participantCount,
                                successPercent = pct,
                                choiceDistribution = emptyMap()
                            )
                        )
                    }
                }
            }
        } else {
            emptyList()
        }

        return OpticalClassEvaluationReport(
            exam = exam,
            evaluations = listOf(rankedEval),
            participantCount = stats?.participantCount?.takeIf { it > 0 } ?: 1,
            avgScore100 = stats?.avgScore100 ?: rankedEval.score100,
            avgNet = stats?.avgNet ?: rankedEval.totalNet,
            highestScore100 = stats?.highestScore100 ?: rankedEval.score100,
            lowestScore100 = stats?.lowestScore100 ?: rankedEval.score100,
            scoreBuckets = stats?.scoreBuckets.orEmpty(),
            subjectSummaries = subjectSummaries,
            sectionSummaries = stats?.sectionSummaries.orEmpty(),
            itemAnalyses = anonymousItemAnalyses,
            hardestQuestions = emptyList(),
            medianScore100 = stats?.medianScore100 ?: rankedEval.score100,
            studentStandings = stats?.studentRankings.orEmpty()
        )
    }

    /**
     * Bireysel öğrenci sınav sonuç belgesi ve ekranı için ders & soru sırasıyla
     * tüm soruların cevabını, durumunu ve KVKK uyumlu sınıf başarı yüzdesini üretir.
     */
    fun buildIndividualQuestionRows(
        exam: OpticalExamDefinition,
        report: OpticalClassEvaluationReport,
        eval: OpticalStudentEvaluation
    ): List<OpticalIndividualQuestionRow> {
        val itemStatsByKey = if (report.participantCount > 1 || report.itemAnalyses.any { it.totalResponses > 1 }) {
            report.itemAnalyses.associateBy { "${it.subjectId}#${it.questionNumber}" }
        } else {
            emptyMap()
        }

        val rows = mutableListOf<OpticalIndividualQuestionRow>()
        exam.subjects.forEach { subj ->
            val key = exam.answerKeyFor(eval.result.booklet, subj.id)
            val ans = eval.result.answersBySubject[subj.id].orEmpty()
            for (i in 0 until subj.questionCount) {
                val displayQNo = exam.displayQuestionNumber(subj.id, i)
                val expected = key.getOrElse(i) { "" }.trim().uppercase(Locale.US)
                val given = ans.getOrElse(i) { "" }.trim().uppercase(Locale.US)
                val outcome = when {
                    given.isEmpty() -> OpticalQuestionOutcome.BLANK
                    given == DOUBLE_MARK_TOKEN -> OpticalQuestionOutcome.DOUBLE_MARKED
                    expected.isEmpty() -> OpticalQuestionOutcome.NO_KEY
                    given == expected -> OpticalQuestionOutcome.CORRECT
                    else -> OpticalQuestionOutcome.WRONG
                }
                val itemStat = itemStatsByKey["${subj.id}#$displayQNo"]
                val classPct = itemStat?.takeIf { it.totalResponses > 1 }?.successPercent
                val diff = classPct?.let { classifyQuestionDifficulty(it) }
                rows.add(
                    OpticalIndividualQuestionRow(
                        subjectId = subj.id,
                        subjectName = subj.name,
                        questionNumber = displayQNo,
                        localIndex = i,
                        expectedChoice = expected,
                        givenChoice = given,
                        outcome = outcome,
                        classSuccessPercent = classPct,
                        difficulty = diff
                    )
                )
            }
        }
        return rows
    }

    /**
     * Bireysel karne için akıllı koçluk özetini hesaplar:
     * güçlü ders, öncelikli gelişim dersi, dikkat/kolay kaçan sorular,
     * zor sorulardaki başarı oranı ve ders bazlı tekrar edilecek soru numaraları.
     */
    fun buildIndividualCoachingInsights(
        eval: OpticalStudentEvaluation,
        questionRows: List<OpticalIndividualQuestionRow>
    ): OpticalIndividualCoachingInsights {
        val perfLabel = when {
            eval.score100 >= 85.0 -> "Üstün Başarı"
            eval.score100 >= 70.0 -> "İyi Düzey"
            eval.score100 >= 50.0 -> "Gelişmekte"
            else -> "Destek Gerekiyor"
        }

        val strongest = eval.subjectScores.maxByOrNull { it.scorePercent }
        val focus = eval.subjectScores
            .minByOrNull { it.scorePercent }
            ?.takeIf { it.subjectId != strongest?.subjectId || it.scorePercent < 80.0 }

        val quickWins = questionRows
            .filter {
                (it.outcome == OpticalQuestionOutcome.WRONG ||
                    it.outcome == OpticalQuestionOutcome.BLANK ||
                    it.outcome == OpticalQuestionOutcome.DOUBLE_MARKED) &&
                    (it.classSuccessPercent ?: -1.0) >= 50.0
            }
            .sortedWith(
                compareByDescending<OpticalIndividualQuestionRow> { it.classSuccessPercent ?: 0.0 }
                    .thenBy { it.questionNumber }
            )
            .take(6)

        val rowsWithClassPct = questionRows.filter { it.classSuccessPercent != null && it.outcome != OpticalQuestionOutcome.NO_KEY }
        val hardRows = rowsWithClassPct.filter {
            it.difficulty == OpticalQuestionDifficulty.VERY_HARD || it.difficulty == OpticalQuestionDifficulty.HARD
        }
        val (challengingLabel, challengingList) = if (hardRows.isNotEmpty()) {
            "Sınıfın Zor Sorularında" to hardRows
        } else if (rowsWithClassPct.isNotEmpty()) {
            "En Seçici Sorularda" to rowsWithClassPct.sortedBy { it.classSuccessPercent }.take(5)
        } else {
            "" to emptyList()
        }
        val challengingHit = challengingList.count { it.outcome == OpticalQuestionOutcome.CORRECT }

        val missedBySubject = eval.subjectScores.mapNotNull { ss ->
            val missedNums = questionRows
                .filter {
                    it.subjectId == ss.subjectId &&
                        (it.outcome == OpticalQuestionOutcome.WRONG ||
                            it.outcome == OpticalQuestionOutcome.BLANK ||
                            it.outcome == OpticalQuestionOutcome.DOUBLE_MARKED)
                }
                .map { it.questionNumber }
            if (missedNums.isEmpty()) null else ss.subjectName to missedNums
        }

        return OpticalIndividualCoachingInsights(
            performanceLabel = perfLabel,
            strongestSubject = strongest,
            focusSubject = focus,
            quickWinMissedQuestions = quickWins,
            challengingQuestionsLabel = challengingLabel,
            challengingHitCount = challengingHit,
            challengingTotalCount = challengingList.size,
            missedQuestionsBySubject = missedBySubject
        )
    }

    /**
     * Bir öğrencinin adını 20 sütunluk optik kodlama alfabesine normalize eder (Türkçe harfleri koruyarak).
     *
     * Kural (Soyad Koruma):
     * - Ad soyad tamamı [maxCols] sütuna sığıyorsa aynen kullanılır.
     * - Sığmıyorsa soyad (son kelime) daima tam korunur; baştan başlayarak sırayla 1. ad, hâlâ sığmıyorsa
     *   2. ad ve diğer ön adlar yalnızca baş harfine indirilir (tüm adlar arasında mutlaka 1 boşluk bırakılır).
     * - Olağanüstü uzun soyadlarda dahi soyad kesilmeden sığan kadar ön ad baş harfi (aralarında boşlukla) yazılır.
     */
    fun normalizeForTurkishBubbleName(fullName: String, maxCols: Int = 20): String {
        if (maxCols <= 0) return ""
        val validSet = TURKISH_ALPHABET.toSet()
        val rawTokens = fullName.trim()
            .uppercase(Locale("tr", "TR"))
            .replace('Â', 'A')
            .replace('Î', 'İ')
            .replace('Û', 'U')
            .split(Regex("\\s+"))
            .map { token -> token.filter { it in validSet } }
            .filter { it.isNotEmpty() }

        if (rawTokens.isEmpty()) return ""
        if (rawTokens.size == 1) return rawTokens[0].take(maxCols)

        // 1) Tam ad soyad sığıyorsa olduğu gibi döndür
        val fullJoined = rawTokens.joinToString(" ")
        if (fullJoined.length <= maxCols) return fullJoined

        // 2) Soyadı (son kelime) tam koru; ön adları sırayla (1. ad, 2. ad, ...) baş harfe indir
        val surname = rawTokens.last()
        val working = rawTokens.toMutableList()
        val givenCount = working.size - 1

        for (i in 0 until givenCount) {
            working[i] = working[i].first().toString()
            val candidate = working.joinToString(" ")
            if (candidate.length <= maxCols) {
                return candidate
            }
        }

        // 3) Tüm ön adlar baş harf olduğu hâlde sığmıyorsa (çok uzun soyad + çok ön ad):
        // soyadı tam tutarak aralarında boşlukla sığabildiği kadar ilk baş harfi koru
        if (surname.length <= maxCols) {
            val initials = working.take(givenCount)
            for (keepCount in (givenCount - 1) downTo 1) {
                val candidate = (initials.take(keepCount) + surname).joinToString(" ")
                if (candidate.length <= maxCols) {
                    return candidate
                }
            }
            return surname
        }

        // 4) Soyad tek başına maxCols'tan uzunsa (pratikte 20+ harf)
        return surname.take(maxCols)
    }

    val TURKISH_ALPHABET: List<Char> = listOf(
        'A', 'B', 'C', 'Ç', 'D', 'E', 'F', 'G', 'Ğ', 'H',
        'I', 'İ', 'J', 'K', 'L', 'M', 'N', 'O', 'Ö', 'P',
        'R', 'S', 'Ş', 'T', 'U', 'Ü', 'V', 'Y', 'Z'
    )
}

/**
 * Cevap anahtarını WhatsApp/mesaj, PDF ve Biriz Duyuruları için okunaklı biçimde hazırlayan yardımcı.
 */
object OpticalAnswerKeyShareHelper {

    fun filledBooklets(exam: OpticalExamDefinition): List<String> =
        exam.bookletLetters.filter { exam.answeredKeyCount(it) > 0 }

    fun resolveTargetBooklets(
        exam: OpticalExamDefinition,
        activeBooklet: String,
        includeAllFilled: Boolean
    ): List<String> {
        val safeActive = activeBooklet.takeIf { it in exam.bookletLetters }
            ?: exam.bookletLetters.firstOrNull()
            ?: "A"
        if (!includeAllFilled) return listOf(safeActive)
        val filled = filledBooklets(exam)
        return filled.ifEmpty { listOf(safeActive) }
    }

    fun buildAnnouncementTitle(exam: OpticalExamDefinition): String =
        "📋 ${exam.title} — Cevap Anahtarı"

    fun buildTargetStudentDisplayNames(
        allStudents: List<Student>,
        selectedStudentIds: Set<String>
    ): List<String> {
        if (selectedStudentIds.isEmpty()) return emptyList()
        return allStudents
            .filter { it.id in selectedStudentIds }
            .map { st ->
                listOf(st.studentNumber.trim(), st.fullName.trim())
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
            }
    }

    fun buildShareText(
        exam: OpticalExamDefinition,
        classRoomName: String,
        booklets: List<String>,
        whatsappMarkdown: Boolean = true
    ): String {
        val targetBooklets = booklets
            .map { it.trim().uppercase(Locale.US) }
            .filter { it in exam.bookletLetters }
            .distinct()
            .ifEmpty { listOf(exam.bookletLetters.firstOrNull() ?: "A") }

        fun bold(text: String): String = if (whatsappMarkdown) "*$text*" else text

        val sb = StringBuilder()
        sb.appendLine("📋 ${bold("${exam.title} — Cevap Anahtarı")}")
        val metaParts = buildList {
            if (classRoomName.isNotBlank()) add(classRoomName.trim())
            if (exam.gradeBadge.isNotBlank()) add(exam.gradeBadge.trim())
            add(OpticalExamAnalyticsEngine.formatYmdTr(exam.examDateYmd))
            add("${exam.totalQuestions} Soru")
        }
        sb.appendLine("📅 ${metaParts.joinToString(" • ")}")

        targetBooklets.forEach { booklet ->
            sb.appendLine()
            if (targetBooklets.size > 1 || exam.bookletCount > 1) {
                sb.appendLine("📘 ${bold("$booklet KİTAPÇIĞI")}")
            }
            exam.subjects.forEachIndexed { sIdx, subj ->
                if (sIdx > 0) sb.appendLine()
                val headerSuffix = if (exam.isContinuousMiniExam && exam.subjects.size > 1) {
                    "${exam.subjectQuestionRangeLabel(subj.id)} • ${subj.questionCount} Soru"
                } else {
                    "${subj.questionCount} Soru"
                }
                sb.appendLine(bold("${subj.name} ($headerSuffix):"))
                val answers = exam.answerKeyFor(booklet, subj.id)
                val rows = (0 until subj.questionCount).chunked(5)
                rows.forEach { chunk ->
                    val line = chunk.joinToString("   ") { idx ->
                        val qNo = exam.displayQuestionNumber(subj.id, idx)
                        val ans = answers.getOrElse(idx) { "" }.trim().ifBlank { "-" }
                        "$qNo-$ans"
                    }
                    sb.appendLine(line)
                }
            }
        }

        sb.appendLine()
        sb.append("Biriz Optik Sınav Merkezi")
        return sb.toString().trimEnd()
    }
}
