package com.example.util

import com.example.data.model.DailyQuizSubmission

/**
 * Okuma & Başarı Dönüm Noktası Rozetleri Motoru.
 *
 * Mevcut yerel verilerden (tamamlanan kitap sayısı, Günün Soruları seri günü, tam puan sayısı,
 * toplam yıldız ve öğretmenin verdiği özel onur rozetleri) anlık hesaplanır.
 * Öğretmen rozet görünürlüğünü, sayısal eşikleri ve özel öğrenci rozetlerini tek 1 belgelik
 * (`meta/badge_config`) yapılandırma üzerinden yönetebilir.
 */
object StudentMilestoneBadgesHelper {

    enum class BadgeDomain {
        READING,
        QUIZ_STREAK,
        EXCELLENCE,
        TEACHER_AWARD
    }

    data class MilestoneBadge(
        val id: String,
        val emoji: String,
        val title: String,
        val subtitle: String,
        val domain: BadgeDomain,
        val accentHex: Long
    )

    data class NextGoalHint(
        val emoji: String,
        val title: String,
        val current: Int,
        val target: Int
    ) {
        val remaining: Int get() = (target - current).coerceAtLeast(0)
        val fraction: Float get() = if (target > 0) (current.toFloat() / target.toFloat()).coerceIn(0f, 1f) else 0f
    }

    data class TeacherSpecialBadgeAward(
        val id: String,
        val emoji: String,
        val title: String,
        val note: String = "",
        val accentHex: Long = 0xFF7C3AED,
        val awardedAt: Long = System.currentTimeMillis()
    )

    data class TeacherBadgePreset(
        val id: String,
        val emoji: String,
        val title: String,
        val description: String,
        val accentHex: Long
    )

    val PRESET_TEACHER_BADGES: List<TeacherBadgePreset> = listOf(
        TeacherBadgePreset("tb_ornek", "🎖️", "Örnek Davranış", "Sınıf içi saygı ve örnek tutum", 0xFF7C3AED),
        TeacherBadgePreset("tb_yardim", "🤝", "Yardımsever", "Arkadaşlarına destek ve paylaşım", 0xFF059669),
        TeacherBadgePreset("tb_gelisim", "🌱", "Büyük Gelişim", "Son dönemde belirgin ilerleme", 0xFF0D9488),
        TeacherBadgePreset("tb_sunum", "🗣️", "Etkili Sunum", "Özgüvenli ve akıcı anlatım", 0xFF0284C7),
        TeacherBadgePreset("tb_yaratici", "💡", "Yaratıcı Düşünür", "Özgün fikir ve çözüm üretme", 0xFFD97706),
        TeacherBadgePreset("tb_sorumluluk", "🛡️", "Sorumluluk Sahibi", "Görev ve ödevlerde yüksek düzen", 0xFF4F46E5),
        TeacherBadgePreset("tb_sanat", "🎨", "Sanat & Yetenek", "Görsel/müzik/el becerisi başarısı", 0xFFDB2777),
        TeacherBadgePreset("tb_caliskan", "📝", "Düzenli Çalışkan", "İstikrarlı gayret ve hazırlık", 0xFFEA580C)
    )

    data class ClassBadgeConfig(
        val showInParentPortal: Boolean = true,
        val enableReadingBadges: Boolean = true,
        val readingThresholds: List<Int> = DEFAULT_READING_THRESHOLDS,
        val enableStreakBadges: Boolean = true,
        val streakThresholds: List<Int> = DEFAULT_STREAK_THRESHOLDS,
        val enableExcellenceBadges: Boolean = true,
        val perfectQuizThreshold: Int = DEFAULT_PERFECT_QUIZ_THRESHOLD,
        val starThresholds: List<Int> = DEFAULT_STAR_THRESHOLDS,
        val teacherAwardsByStudent: Map<String, List<TeacherSpecialBadgeAward>> = emptyMap(),
        val updatedAt: Long = 0L
    ) {
        fun normalizedReadingThresholds(): List<Int> {
            val base = readingThresholds.map { it.coerceIn(1, 200) }
            return List(4) { idx ->
                val raw = base.getOrElse(idx) { DEFAULT_READING_THRESHOLDS[idx] }
                if (idx == 0) raw else maxOf(raw, (base.getOrElse(idx - 1) { DEFAULT_READING_THRESHOLDS[idx - 1] }) + 1)
            }
        }

        fun normalizedStreakThresholds(): List<Int> {
            val base = streakThresholds.map { it.coerceIn(1, 90) }
            return List(3) { idx ->
                val raw = base.getOrElse(idx) { DEFAULT_STREAK_THRESHOLDS[idx] }
                if (idx == 0) raw else maxOf(raw, (base.getOrElse(idx - 1) { DEFAULT_STREAK_THRESHOLDS[idx - 1] }) + 1)
            }
        }

        fun normalizedStarThresholds(): List<Int> {
            val first = starThresholds.getOrElse(0) { DEFAULT_STAR_THRESHOLDS[0] }.coerceIn(5, 2000)
            val second = maxOf(starThresholds.getOrElse(1) { DEFAULT_STAR_THRESHOLDS[1] }.coerceIn(10, 5000), first + 5)
            return listOf(first, second)
        }

        fun awardsForStudent(studentId: String): List<TeacherSpecialBadgeAward> =
            teacherAwardsByStudent[studentId].orEmpty()

        companion object {
            val DEFAULT_READING_THRESHOLDS = listOf(5, 10, 20, 35)
            val DEFAULT_STREAK_THRESHOLDS = listOf(3, 5, 10)
            val DEFAULT_STAR_THRESHOLDS = listOf(50, 100)
            const val DEFAULT_PERFECT_QUIZ_THRESHOLD = 3
            val DEFAULT = ClassBadgeConfig()
        }
    }

    data class StudentMilestoneSummary(
        val earnedBadges: List<MilestoneBadge>,
        val nextReadingGoal: NextGoalHint?,
        val nextStreakGoal: NextGoalHint?
    )

    fun computeMilestones(
        completedBooksCount: Int,
        totalStars: Int,
        quizSubmissions: List<DailyQuizSubmission>,
        studentId: String,
        todayKey: String = DailyQuizAnalyticsHelper.todayDateKey(),
        config: ClassBadgeConfig = ClassBadgeConfig.DEFAULT
    ): StudentMilestoneSummary {
        val studentSubs = quizSubmissions.filter { it.studentId == studentId }
        val streakDays = DailyQuizAnalyticsHelper.calculateStreakDays(studentSubs, todayKey)
        val perfectCount = studentSubs.count { it.totalQuestions > 0 && it.correctCount == it.totalQuestions }
        return computeMilestonesFromMetrics(
            completedBooksCount = completedBooksCount,
            totalStars = totalStars,
            quizStreakDays = streakDays,
            perfectQuizCount = perfectCount,
            config = config,
            teacherAwards = config.awardsForStudent(studentId)
        )
    }

    fun computeMilestonesFromMetrics(
        completedBooksCount: Int,
        totalStars: Int,
        quizStreakDays: Int,
        perfectQuizCount: Int,
        config: ClassBadgeConfig = ClassBadgeConfig.DEFAULT,
        teacherAwards: List<TeacherSpecialBadgeAward> = emptyList()
    ): StudentMilestoneSummary {
        val earned = mutableListOf<MilestoneBadge>()

        // 0. Öğretmenin Bizzat Verdiği Özel Onur Rozetleri (En başta vurgulu görünür)
        teacherAwards.sortedByDescending { it.awardedAt }.forEach { award ->
            earned.add(
                MilestoneBadge(
                    id = "teacher_${award.id}",
                    emoji = award.emoji.ifBlank { "🎖️" },
                    title = award.title,
                    subtitle = award.note.trim().ifBlank { "Öğretmen Ödülü" },
                    domain = BadgeDomain.TEACHER_AWARD,
                    accentHex = award.accentHex
                )
            )
        }

        // 1. Kitap Okuma Dönüm Noktaları (varsayılan: 5, 10, 20, 35)
        val rT = config.normalizedReadingThresholds()
        if (config.enableReadingBadges) {
            if (completedBooksCount >= rT[0]) {
                earned.add(
                    MilestoneBadge(
                        id = "books_5",
                        emoji = "📖",
                        title = "Kitap Kurdu",
                        subtitle = "${rT[0]}+ Kitap",
                        domain = BadgeDomain.READING,
                        accentHex = 0xFF059669
                    )
                )
            }
            if (completedBooksCount >= rT[1]) {
                earned.add(
                    MilestoneBadge(
                        id = "books_10",
                        emoji = "📚",
                        title = "Okuma Yıldızı",
                        subtitle = "${rT[1]}+ Kitap",
                        domain = BadgeDomain.READING,
                        accentHex = 0xFF0D9488
                    )
                )
            }
            if (completedBooksCount >= rT[2]) {
                earned.add(
                    MilestoneBadge(
                        id = "books_20",
                        emoji = "🏆",
                        title = "Kitaplık Şampiyonu",
                        subtitle = "${rT[2]}+ Kitap",
                        domain = BadgeDomain.READING,
                        accentHex = 0xFFD97706
                    )
                )
            }
            if (completedBooksCount >= rT[3]) {
                earned.add(
                    MilestoneBadge(
                        id = "books_35",
                        emoji = "👑",
                        title = "Efsane Okur",
                        subtitle = "${rT[3]}+ Kitap",
                        domain = BadgeDomain.READING,
                        accentHex = 0xFF7C3AED
                    )
                )
            }
        }

        // 2. Günün Soruları Seri Rozetleri (varsayılan: 3, 5, 10 gün üst üste)
        val sT = config.normalizedStreakThresholds()
        if (config.enableStreakBadges) {
            if (quizStreakDays >= sT[0]) {
                earned.add(
                    MilestoneBadge(
                        id = "streak_3",
                        emoji = "🔥",
                        title = "Düzenli Kaşif",
                        subtitle = "${sT[0]}+ Gün Seri",
                        domain = BadgeDomain.QUIZ_STREAK,
                        accentHex = 0xFFEA580C
                    )
                )
            }
            if (quizStreakDays >= sT[1]) {
                earned.add(
                    MilestoneBadge(
                        id = "streak_5",
                        emoji = "⚡",
                        title = "${sT[1]} Gün Süper Seri",
                        subtitle = "${sT[1]}+ Gün Üst Üste",
                        domain = BadgeDomain.QUIZ_STREAK,
                        accentHex = 0xFF0284C7
                    )
                )
            }
            if (quizStreakDays >= sT[2]) {
                earned.add(
                    MilestoneBadge(
                        id = "streak_10",
                        emoji = "🚀",
                        title = "Durdurulamaz",
                        subtitle = "${sT[2]}+ Gün Seri",
                        domain = BadgeDomain.QUIZ_STREAK,
                        accentHex = 0xFF4F46E5
                    )
                )
            }
        }

        // 3. Tam Puan ve Yıldız Dönüm Noktaları
        val starT = config.normalizedStarThresholds()
        val perfectMin = config.perfectQuizThreshold.coerceIn(1, 50)
        if (config.enableExcellenceBadges) {
            if (perfectQuizCount >= perfectMin) {
                earned.add(
                    MilestoneBadge(
                        id = "perfect_3",
                        emoji = "🎯",
                        title = "Tam Puan Ustası",
                        subtitle = "$perfectQuizCount Tam Puan",
                        domain = BadgeDomain.EXCELLENCE,
                        accentHex = 0xFF0EA5E9
                    )
                )
            }
            if (totalStars >= starT[0]) {
                earned.add(
                    MilestoneBadge(
                        id = "stars_50",
                        emoji = "⭐",
                        title = "Parlayan Yıldız",
                        subtitle = "${starT[0]}+ Yıldız",
                        domain = BadgeDomain.EXCELLENCE,
                        accentHex = 0xFFF59E0B
                    )
                )
            }
            if (totalStars >= starT[1]) {
                earned.add(
                    MilestoneBadge(
                        id = "stars_100",
                        emoji = "🌟",
                        title = "Sınıf Öncüsü",
                        subtitle = "${starT[1]}+ Yıldız",
                        domain = BadgeDomain.EXCELLENCE,
                        accentHex = 0xFFDB2777
                    )
                )
            }
        }

        val nextReadingGoal = if (config.enableReadingBadges) {
            when {
                completedBooksCount < rT[0] -> NextGoalHint("📖", "Kitap Kurdu (${rT[0]} Kitap)", completedBooksCount, rT[0])
                completedBooksCount < rT[1] -> NextGoalHint("📚", "Okuma Yıldızı (${rT[1]} Kitap)", completedBooksCount, rT[1])
                completedBooksCount < rT[2] -> NextGoalHint("🏆", "Kitaplık Şampiyonu (${rT[2]} Kitap)", completedBooksCount, rT[2])
                completedBooksCount < rT[3] -> NextGoalHint("👑", "Efsane Okur (${rT[3]} Kitap)", completedBooksCount, rT[3])
                else -> null
            }
        } else {
            null
        }

        val nextStreakGoal = if (config.enableStreakBadges) {
            when {
                quizStreakDays < sT[1] -> NextGoalHint("⚡", "${sT[1]} Gün Süper Seri", quizStreakDays, sT[1])
                quizStreakDays < sT[2] -> NextGoalHint("🚀", "${sT[2]} Gün Seri", quizStreakDays, sT[2])
                else -> null
            }
        } else {
            null
        }

        return StudentMilestoneSummary(
            earnedBadges = earned,
            nextReadingGoal = nextReadingGoal,
            nextStreakGoal = nextStreakGoal
        )
    }
}
