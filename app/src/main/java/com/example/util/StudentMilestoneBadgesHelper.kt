package com.example.util

import com.example.data.model.DailyQuizSubmission

/**
 * Okuma & Başarı Dönüm Noktası Rozetleri Motoru.
 *
 * Mevcut yerel verilerden (tamamlanan kitap sayısı, Günün Soruları seri günü, tam puan sayısı ve
 * toplam yıldız) anlık hesaplanır; hiçbir ek Firestore okuma/yazma kotası harcamaz.
 * Hem Veli Portalı ekranında hem de Dönem Sonu PDF Öğrenci Gelişim Karnesi'nde kullanılır.
 */
object StudentMilestoneBadgesHelper {

    enum class BadgeDomain {
        READING,
        QUIZ_STREAK,
        EXCELLENCE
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
        todayKey: String = DailyQuizAnalyticsHelper.todayDateKey()
    ): StudentMilestoneSummary {
        val studentSubs = quizSubmissions.filter { it.studentId == studentId }
        val streakDays = DailyQuizAnalyticsHelper.calculateStreakDays(studentSubs, todayKey)
        val perfectCount = studentSubs.count { it.totalQuestions > 0 && it.correctCount == it.totalQuestions }
        return computeMilestonesFromMetrics(
            completedBooksCount = completedBooksCount,
            totalStars = totalStars,
            quizStreakDays = streakDays,
            perfectQuizCount = perfectCount
        )
    }

    fun computeMilestonesFromMetrics(
        completedBooksCount: Int,
        totalStars: Int,
        quizStreakDays: Int,
        perfectQuizCount: Int
    ): StudentMilestoneSummary {
        val earned = mutableListOf<MilestoneBadge>()

        // 1. Kitap Okuma Dönüm Noktaları (5, 10, 20, 35)
        if (completedBooksCount >= 5) {
            earned.add(
                MilestoneBadge(
                    id = "books_5",
                    emoji = "📖",
                    title = "Kitap Kurdu",
                    subtitle = "5+ Kitap",
                    domain = BadgeDomain.READING,
                    accentHex = 0xFF059669
                )
            )
        }
        if (completedBooksCount >= 10) {
            earned.add(
                MilestoneBadge(
                    id = "books_10",
                    emoji = "📚",
                    title = "Okuma Yıldızı",
                    subtitle = "10+ Kitap",
                    domain = BadgeDomain.READING,
                    accentHex = 0xFF0D9488
                )
            )
        }
        if (completedBooksCount >= 20) {
            earned.add(
                MilestoneBadge(
                    id = "books_20",
                    emoji = "🏆",
                    title = "Kitaplık Şampiyonu",
                    subtitle = "20+ Kitap",
                    domain = BadgeDomain.READING,
                    accentHex = 0xFFD97706
                )
            )
        }
        if (completedBooksCount >= 35) {
            earned.add(
                MilestoneBadge(
                    id = "books_35",
                    emoji = "👑",
                    title = "Efsane Okur",
                    subtitle = "35+ Kitap",
                    domain = BadgeDomain.READING,
                    accentHex = 0xFF7C3AED
                )
            )
        }

        // 2. Günün Soruları Seri Rozetleri (3, 5, 10 gün üst üste)
        if (quizStreakDays >= 3) {
            earned.add(
                MilestoneBadge(
                    id = "streak_3",
                    emoji = "🔥",
                    title = "Düzenli Kaşif",
                    subtitle = "3+ Gün Seri",
                    domain = BadgeDomain.QUIZ_STREAK,
                    accentHex = 0xFFEA580C
                )
            )
        }
        if (quizStreakDays >= 5) {
            earned.add(
                MilestoneBadge(
                    id = "streak_5",
                    emoji = "⚡",
                    title = "5 Gün Süper Seri",
                    subtitle = "5+ Gün Üst Üste",
                    domain = BadgeDomain.QUIZ_STREAK,
                    accentHex = 0xFF0284C7
                )
            )
        }
        if (quizStreakDays >= 10) {
            earned.add(
                MilestoneBadge(
                    id = "streak_10",
                    emoji = "🚀",
                    title = "Durdurulamaz",
                    subtitle = "10+ Gün Seri",
                    domain = BadgeDomain.QUIZ_STREAK,
                    accentHex = 0xFF4F46E5
                )
            )
        }

        // 3. Tam Puan ve Yıldız Dönüm Noktaları
        if (perfectQuizCount >= 3) {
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
        if (totalStars >= 50) {
            earned.add(
                MilestoneBadge(
                    id = "stars_50",
                    emoji = "⭐",
                    title = "Parlayan Yıldız",
                    subtitle = "50+ Yıldız",
                    domain = BadgeDomain.EXCELLENCE,
                    accentHex = 0xFFF59E0B
                )
            )
        }
        if (totalStars >= 100) {
            earned.add(
                MilestoneBadge(
                    id = "stars_100",
                    emoji = "🌟",
                    title = "Sınıf Öncüsü",
                    subtitle = "100+ Yıldız",
                    domain = BadgeDomain.EXCELLENCE,
                    accentHex = 0xFFDB2777
                )
            )
        }

        val nextReadingGoal = when {
            completedBooksCount < 5 -> NextGoalHint("📖", "Kitap Kurdu (5 Kitap)", completedBooksCount, 5)
            completedBooksCount < 10 -> NextGoalHint("📚", "Okuma Yıldızı (10 Kitap)", completedBooksCount, 10)
            completedBooksCount < 20 -> NextGoalHint("🏆", "Kitaplık Şampiyonu (20 Kitap)", completedBooksCount, 20)
            completedBooksCount < 35 -> NextGoalHint("👑", "Efsane Okur (35 Kitap)", completedBooksCount, 35)
            else -> null
        }

        val nextStreakGoal = when {
            quizStreakDays < 5 -> NextGoalHint("⚡", "5 Gün Süper Seri", quizStreakDays, 5)
            quizStreakDays < 10 -> NextGoalHint("🚀", "10 Gün Seri", quizStreakDays, 10)
            else -> null
        }

        return StudentMilestoneSummary(
            earnedBadges = earned,
            nextReadingGoal = nextReadingGoal,
            nextStreakGoal = nextStreakGoal
        )
    }
}
