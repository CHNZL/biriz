package com.example.data.model

import java.security.MessageDigest
import java.util.Calendar
import java.util.Locale
import kotlin.random.Random

/**
 * Sürpriz Hediye & Paylaşım Etkinliği Temaları.
 * Türkiye okul takvimindeki tüm özel günler, bayramlar ve standart sürprizler için
 * renk paleti, animasyon parçacıkları, tebrik şablonu, bildirim dili ve iyi dilek etiketleri.
 */
enum class GiftEventTheme(
    val displayName: String,
    val shortLabel: String,
    val emoji: String,
    val defaultTitle: String,
    val starCategoryLabel: String,
    val peerStarCategoryLabel: String,
    val peerGiftNoun: String,
    val defaultGreetingTemplate: String,
    val notificationOpenTitle: String,
    val notificationOpenBody: String,
    val reminderUnopenedBody: String,
    val reminderUnsharedBody: String,
    val wishTags: List<String>,
    val particleStyle: GiftParticleStyle,
    val bgTopHex: Long,
    val bgBottomHex: Long,
    val accentHex: Long,
    val secondaryAccentHex: Long,
    val boxPaletteHex: List<Long>,
    val ribbonPaletteHex: List<Long>,
    val boxLabels: List<String>,
    val boxSelectionHeadline: String
) {
    YILBASI(
        displayName = "Yılbaşı Sürprizi",
        shortLabel = "Yılbaşı",
        emoji = "🎄",
        defaultTitle = "Yılbaşı Sürpriz Hediyesi",
        starCategoryLabel = "🎄 Yılbaşı Hediyesi",
        peerStarCategoryLabel = "🎁 Arkadaştan Yılbaşı Hediyesi",
        peerGiftNoun = "Yılbaşı Hediyesi",
        defaultGreetingTemplate = "Sevgili [Öğrenci Adı], harika bir yılı geride bırakırken yeni yılda da başarılarının, neşenin ve güzel arkadaşlıklarının katlanarak artmasını diliyorum. Sürpriz hediye kutunu aç ve paylaşmanın mutluluğunu arkadaşlarınla birlikte yaşa!",
        notificationOpenTitle = "🎄 Yılbaşı Sürpriz Hediyen Hazır!",
        notificationOpenBody = "Sürpriz hediye kutunu seçip yıldızlarını kazan ve arkadaşlarınla paylaş!",
        reminderUnopenedBody = "🎄 Yılbaşı sürpriz kutun hâlâ seni bekliyor! Kutunu açıp hediye yıldızlarını almayı unutma.",
        reminderUnsharedBody = "🎁 Arkadaşlarına gönderebileceğin yılbaşı hediye yıldızların seni bekliyor!",
        wishTags = listOf(
            "Yeni yılda hep gülümse!",
            "İyi ki arkadaşımsın!",
            "Başarıların daim olsun!",
            "Mutlu ve sağlıklı yıllar!",
            "Birlikte nice güzel günlere!"
        ),
        particleStyle = GiftParticleStyle.SNOW,
        bgTopHex = 0xFF0D1B3E,
        bgBottomHex = 0xFF1B2E5E,
        accentHex = 0xFFF59E0B,
        secondaryAccentHex = 0xFFE11D48,
        boxPaletteHex = listOf(0xFFDC2626, 0xFF059669, 0xFFD97706, 0xFF2563EB),
        ribbonPaletteHex = listOf(0xFFFDE047, 0xFFFCA5A5, 0xFFFEF3C7, 0xFF93C5FD),
        boxLabels = listOf("Kar Tanesi", "Çam Ağacı", "Altın Yıldız", "Kardan Adam"),
        boxSelectionHeadline = "Bir Yılbaşı Kutusu Seç"
    ),
    MILLI_BAYRAM(
        displayName = "Milli Bayram Hediyesi",
        shortLabel = "Milli Bayram",
        emoji = "🇹🇷",
        defaultTitle = "Milli Bayram Sürpriz Hediyesi",
        starCategoryLabel = "🇹🇷 Milli Bayram Hediyesi",
        peerStarCategoryLabel = "🎁 Arkadaştan Bayram Hediyesi",
        peerGiftNoun = "Milli Bayram Hediyesi",
        defaultGreetingTemplate = "Sevgili [Öğrenci Adı], bayramımızın coşkusunu ve birlik ruhunu hep birlikte kutluyoruz! Sürpriz hediye kutunu aç, kazandığın yıldızları arkadaşlarınla paylaşarak bayram sevincini büyüt!",
        notificationOpenTitle = "🇹🇷 Milli Bayram Sürpriz Hediyen Hazır!",
        notificationOpenBody = "Bayram coşkusuna özel sürpriz kutunu seç ve yıldızlarını arkadaşlarınla paylaş!",
        reminderUnopenedBody = "🇹🇷 Milli bayram sürpriz kutun seni bekliyor! Kutunu seçip açmayı unutma.",
        reminderUnsharedBody = "⭐ Bayram sevincini arkadaşlarına hediye yıldız göndererek paylaşabilirsin!",
        wishTags = listOf(
            "Bayramımız kutlu olsun!",
            "Yaşasın arkadaşlığımız!",
            "Hep birlikte daha güçlüyüz!",
            "Gözlerin hep parlasın!",
            "Nice coşkulu bayramlara!"
        ),
        particleStyle = GiftParticleStyle.STARS,
        bgTopHex = 0xFF7F1D1D,
        bgBottomHex = 0xFFB91C1C,
        accentHex = 0xFFFBBF24,
        secondaryAccentHex = 0xFFFFFFFF,
        boxPaletteHex = listOf(0xFFE30A17, 0xFFFFFFFF, 0xFFC8102E, 0xFFF8FAFC),
        ribbonPaletteHex = listOf(0xFFFFFFFF, 0xFFE30A17, 0xFFFFFFFF, 0xFFDC2626),
        boxLabels = listOf("Al Bayrak", "Ay Yıldız", "Cumhuriyet", "Zafer Kutusu"),
        boxSelectionHeadline = "Bir Bayraklı Kutu Seç"
    ),
    DINI_BAYRAM(
        displayName = "Bayram Hediyesi (Ramazan/Kurban)",
        shortLabel = "Dini Bayram",
        emoji = "🌙",
        defaultTitle = "Bayram Sürpriz Hediyesi",
        starCategoryLabel = "🌙 Bayram Hediyesi",
        peerStarCategoryLabel = "🎁 Arkadaştan Bayram Hediyesi",
        peerGiftNoun = "Bayram Hediyesi",
        defaultGreetingTemplate = "Sevgili [Öğrenci Adı], sevdiklerinle sağlık, huzur ve neşe dolu bir bayram geçirmeni diliyorum. Paylaşmak bayramın en güzel yanıdır; sürpriz ikramını seç ve arkadaşlarını da sevindir!",
        notificationOpenTitle = "🌙 Bayram Sürpriz Hediyen Hazır!",
        notificationOpenBody = "İyi bayramlar! Bayram ikramını seçip yıldızlarını arkadaşlarınla paylaş!",
        reminderUnopenedBody = "🌙 Bayram sürpriz ikramın seni bekliyor! Hemen seçip hediyeni alabilirsin.",
        reminderUnsharedBody = "🎁 Arkadaşlarına bayram hediyesi yıldızlarını göndermeyi unutma!",
        wishTags = listOf(
            "İyi bayramlar arkadaşım!",
            "Şeker gibi bir bayram olsun!",
            "Sevgi ve huzurla kal!",
            "İyi ki sınıf arkadaşım oldun!",
            "Nice güzel bayramlara!"
        ),
        particleStyle = GiftParticleStyle.SPARKLES,
        bgTopHex = 0xFF064E3B,
        bgBottomHex = 0xFF0F766E,
        accentHex = 0xFFFBBF24,
        secondaryAccentHex = 0xFF34D399,
        boxPaletteHex = listOf(0xFFD97706, 0xFF15803D, 0xFF991B1B, 0xFFDB2777),
        ribbonPaletteHex = listOf(0xFFFDE68A, 0xFFBBF7D0, 0xFFFBBF24, 0xFFFBCFE8),
        boxLabels = listOf("Baklava", "Sarma", "Çikolata", "Bayram Şekeri"),
        boxSelectionHeadline = "Bir Bayram İkramı Seç"
    ),
    OKUL_ACILIS(
        displayName = "Okula Hoş Geldin",
        shortLabel = "Okul Açılış",
        emoji = "🎒",
        defaultTitle = "Okula Hoş Geldin Sürprizi",
        starCategoryLabel = "🎒 Okula Hoş Geldin Hediyesi",
        peerStarCategoryLabel = "🎁 Arkadaştan Hoş Geldin Hediyesi",
        peerGiftNoun = "Hoş Geldin Hediyesi",
        defaultGreetingTemplate = "Sevgili [Öğrenci Adı], yeni eğitim dönemine harika bir enerjiyle hoş geldin! Bu dönem birlikte çok öğrenecek, çok eğleneceğiz. İlk sürpriz hediyeni aç ve arkadaşlarına güzel dileklerini gönder!",
        notificationOpenTitle = "🎒 Okula Hoş Geldin Sürprizin Hazır!",
        notificationOpenBody = "Yeni döneme yıldızlı bir başlangıç! Hediye kutunu seç ve arkadaşlarınla paylaş!",
        reminderUnopenedBody = "🎒 Okula hoş geldin hediye kutun seni bekliyor!",
        reminderUnsharedBody = "⭐ Arkadaşlarına hoş geldin yıldızı göndermeyi unutma!",
        wishTags = listOf(
            "Yeni dönemde başarılar!",
            "Seni çok özlemiştim!",
            "Harika bir yıl olsun!",
            "Birlikte çok eğleneceğiz!",
            "Okula hoş geldin!"
        ),
        particleStyle = GiftParticleStyle.CONFETTI,
        bgTopHex = 0xFF1E3A8A,
        bgBottomHex = 0xFF0369A1,
        accentHex = 0xFFFACC15,
        secondaryAccentHex = 0xFF38BDF8,
        boxPaletteHex = listOf(0xFF2563EB, 0xFF0EA5E9, 0xFF10B981, 0xFFEC4899),
        ribbonPaletteHex = listOf(0xFFFEF08A, 0xFFFFFFFF, 0xFFFEF3C7, 0xFFFCE7F3),
        boxLabels = listOf("Okul Çantası", "Kalemlik", "Hikaye Kitabı", "Boya Paleti"),
        boxSelectionHeadline = "Bir Okul Sürprizi Seç"
    ),
    KARNE_KAPANIS(
        displayName = "Karne & Tatil Kutlaması",
        shortLabel = "Karne/Tatil",
        emoji = "☀️",
        defaultTitle = "Karne & Tatil Sürprizi",
        starCategoryLabel = "☀️ Karne Kutlama Hediyesi",
        peerStarCategoryLabel = "🎁 Arkadaştan Tatil Hediyesi",
        peerGiftNoun = "Karne Hediyesi",
        defaultGreetingTemplate = "Sevgili [Öğrenci Adı], dönem boyunca gösterdiğin tüm emek, gayret ve güzel kalbin için seni gönülden tebrik ediyorum! Harika bir tatil seni bekliyor. Karne sürprizini aç ve arkadaşlarına güzel tatil dileklerini gönder!",
        notificationOpenTitle = "☀️ Karne & Tatil Sürpriz Hediyen Hazır!",
        notificationOpenBody = "Tüm emeklerin için sürpriz kutun hazır! Aç ve arkadaşlarına tatil yıldızı gönder!",
        reminderUnopenedBody = "☀️ Karne sürpriz kutun seni bekliyor! Hemen açıp hediyeni al.",
        reminderUnsharedBody = "🌟 Arkadaşlarına iyi tatiller yıldızı göndermek için zamanın var!",
        wishTags = listOf(
            "İyi tatiller arkadaşım!",
            "Harika bir dönemdi!",
            "Bol bol dinlen ve eğlen!",
            "Tebrikler, çok başarılısın!",
            "Yeni dönemde görüşürüz!"
        ),
        particleStyle = GiftParticleStyle.STARS,
        bgTopHex = 0xFF0F766E,
        bgBottomHex = 0xFF0284C7,
        accentHex = 0xFFFBBF24,
        secondaryAccentHex = 0xFFFB7185,
        boxPaletteHex = listOf(0xFFF59E0B, 0xFFFB7185, 0xFF0EA5E9, 0xFFF97316),
        ribbonPaletteHex = listOf(0xFFFEF08A, 0xFFFFFFFF, 0xFFFEF3C7, 0xFFFDE047),
        boxLabels = listOf("Başarı Belgesi", "Dondurma", "Yaz Güneşi", "Tatil Bavulu"),
        boxSelectionHeadline = "Bir Tatil Sürprizi Seç"
    ),
    OGRETMENLER_GUNU(
        displayName = "Özel Gün Hatırası",
        shortLabel = "Özel Gün",
        emoji = "💐",
        defaultTitle = "Özel Gün Sürpriz Hediyesi",
        starCategoryLabel = "💐 Özel Gün Hediyesi",
        peerStarCategoryLabel = "🎁 Arkadaştan Özel Gün Hediyesi",
        peerGiftNoun = "Özel Gün Hediyesi",
        defaultGreetingTemplate = "Sevgili [Öğrenci Adı], bu anlamlı günde sınıfımızın bir parçası olduğun için çok mutluyum. Sürpriz hediye kutunu aç ve sevgi dolu yıldızlarını arkadaşlarınla paylaş!",
        notificationOpenTitle = "💐 Özel Gün Sürpriz Hediyen Hazır!",
        notificationOpenBody = "Bugüne özel sürpriz hediye kutunu açıp arkadaşlarınla paylaşabilirsin!",
        reminderUnopenedBody = "💐 Özel gün sürpriz kutun seni bekliyor! Açmayı unutma.",
        reminderUnsharedBody = "🎁 Arkadaşlarına gönderebileceğin özel gün yıldızların seni bekliyor!",
        wishTags = listOf(
            "İyi ki varsın arkadaşım!",
            "Günün çok güzel geçsin!",
            "Kalbin hep ışık saçsın!",
            "Seni çok seviyoruz!",
            "Birlikte çok güzeliz!"
        ),
        particleStyle = GiftParticleStyle.SPARKLES,
        bgTopHex = 0xFF581C87,
        bgBottomHex = 0xFF9D174D,
        accentHex = 0xFFFDE047,
        secondaryAccentHex = 0xFFF9A8D4,
        boxPaletteHex = listOf(0xFFDB2777, 0xFFE11D48, 0xFFD97706, 0xFF7C3AED),
        ribbonPaletteHex = listOf(0xFFFEF08A, 0xFFFBCFE8, 0xFFFFFFFF, 0xFFFEF08A),
        boxLabels = listOf("Çiçek Buketi", "Sevgi Kalbi", "Teşekkür Zarfı", "Hatıra Kupası"),
        boxSelectionHeadline = "Bir Özel Gün Hediyesi Seç"
    ),
    STANDART(
        displayName = "Sürpriz Sınıf Hediyesi",
        shortLabel = "Standart",
        emoji = "🎁",
        defaultTitle = "Sürpriz Sınıf Hediyesi",
        starCategoryLabel = "🎁 Sürpriz Sınıf Hediyesi",
        peerStarCategoryLabel = "🎁 Arkadaştan Sürpriz Hediye",
        peerGiftNoun = "Sürpriz Hediye",
        defaultGreetingTemplate = "Sevgili [Öğrenci Adı], sınıfımıza kattığın güzellikler için sana küçük bir sürprizim var! Hediye kutunu aç, kazandığın yıldızları arkadaşlarınla paylaşmanın keyfini yaşa!",
        notificationOpenTitle = "🎁 Sürpriz Sınıf Hediyen Hazır!",
        notificationOpenBody = "Öğretmeninden sürpriz hediye kutun geldi! Kutunu aç ve arkadaşlarınla paylaş!",
        reminderUnopenedBody = "🎁 Öğretmeninin hazırladığı sürpriz hediye kutusu seni bekliyor!",
        reminderUnsharedBody = "⭐ Arkadaşlarına paylaşabileceğin hediye yıldızların hâlâ seni bekliyor!",
        wishTags = listOf(
            "İyi ki arkadaşımsın!",
            "Harika bir arkadaşsın!",
            "Başarılar dilerim!",
            "Hep gülümse!",
            "Sınıfımızın yıldızısın!"
        ),
        particleStyle = GiftParticleStyle.CONFETTI,
        bgTopHex = 0xFF1E3A5F,
        bgBottomHex = 0xFF0F2942,
        accentHex = 0xFFF59E0B,
        secondaryAccentHex = 0xFF14B8A6,
        boxPaletteHex = listOf(0xFF0EA5E9, 0xFFF59E0B, 0xFF10B981, 0xFF8B5CF6),
        ribbonPaletteHex = listOf(0xFFFEF08A, 0xFFFFFFFF, 0xFFFEF3C7, 0xFFEDE9FE),
        boxLabels = listOf("Yıldız Kutusu", "Hazine Sandığı", "Uçan Balonlar", "Konfeti Kutusu"),
        boxSelectionHeadline = "Bir Sürpriz Hediye Seç"
    );

    companion object {
        fun fromNameSafe(raw: String?): GiftEventTheme {
            if (raw.isNullOrBlank()) return YILBASI
            return entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: YILBASI
        }
    }
}

enum class GiftParticleStyle {
    SNOW,
    STARS,
    SPARKLES,
    CONFETTI
}

enum class GiftSharingRule(val title: String, val subtitle: String) {
    EVERYONE_AT_LEAST_ONE(
        title = "Herkese En Az 1 Yıldız (1–10)",
        subtitle = "Öğrenci her sınıf arkadaşına en az 1, en çok 10 yıldız gönderir; kimse dışarıda kalmaz."
    ),
    FREE_CHOICE_MAX_TEN(
        title = "Özgür Seçim (Kişi Başı 1–10)",
        subtitle = "Öğrenci seçtiği arkadaşlarına kişi başı en az 1, en çok 10 yıldız gönderir."
    );

    companion object {
        fun fromNameSafe(raw: String?): GiftSharingRule {
            if (raw.isNullOrBlank()) return EVERYONE_AT_LEAST_ONE
            return entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
                ?: EVERYONE_AT_LEAST_ONE
        }
    }
}

enum class GiftEventWindowStatus {
    DISABLED,
    SCHEDULED_LOCKED,
    ACTIVE,
    ENDED
}

data class GiftEventConfig(
    val campaignId: String = "",
    val isEnabled: Boolean = false,
    val openImmediately: Boolean = false,
    val scheduledRevealAtMs: Long = defaultNewYearRevealAtMs(),
    val hasEndTime: Boolean = false,
    val endAtMs: Long = 0L,
    val theme: GiftEventTheme = GiftEventTheme.YILBASI,
    val customTitle: String = "",
    val boxStarValues: List<Int> = listOf(30, 35, 40, 45),
    val sharingRule: GiftSharingRule = GiftSharingRule.EVERYONE_AT_LEAST_ONE,
    val maxStarsPerFriend: Int = 10,
    val teacherGreetingMessage: String = GiftEventTheme.YILBASI.defaultGreetingTemplate,
    val testOnlyStudentId: String = "",
    val updatedAt: Long = 0L
) {
    val effectiveTitle: String
        get() = customTitle.trim().ifBlank { theme.defaultTitle }

    val effectiveGreeting: String
        get() = teacherGreetingMessage.trim().ifBlank { theme.defaultGreetingTemplate }

    val safeBoxValues: List<Int>
        get() {
            val cleaned = boxStarValues.filter { it > 0 }.take(4)
            return if (cleaned.size == 4) cleaned else listOf(30, 35, 40, 45)
        }

    companion object {
        fun defaultNewYearRevealAtMs(nowMs: Long = System.currentTimeMillis()): Long {
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMs
                set(Calendar.MONTH, Calendar.DECEMBER)
                set(Calendar.DAY_OF_MONTH, 31)
                set(Calendar.HOUR_OF_DAY, 18)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            return cal.timeInMillis
        }

        fun defaultEndTimeAfter(revealAtMs: Long): Long {
            return revealAtMs + 3L * 24L * 60L * 60_000L
        }

        fun createInitial(studentCount: Int, nowMs: Long = System.currentTimeMillis()): GiftEventConfig {
            val revealAt = defaultNewYearRevealAtMs(nowMs)
            return GiftEventConfig(
                campaignId = "gift_${Calendar.getInstance().apply { timeInMillis = nowMs }.get(Calendar.YEAR)}_1",
                isEnabled = false,
                openImmediately = false,
                scheduledRevealAtMs = revealAt,
                hasEndTime = true,
                endAtMs = defaultEndTimeAfter(revealAt),
                theme = GiftEventTheme.YILBASI,
                customTitle = GiftEventTheme.YILBASI.defaultTitle,
                boxStarValues = GiftEventEngine.recommendedBoxValuesForClassSize(studentCount),
                sharingRule = GiftSharingRule.EVERYONE_AT_LEAST_ONE,
                maxStarsPerFriend = 10,
                teacherGreetingMessage = GiftEventTheme.YILBASI.defaultGreetingTemplate,
                testOnlyStudentId = "",
                updatedAt = 0L
            )
        }
    }
}

data class GiftEventClaim(
    val id: String = "",
    val campaignId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val selectedBoxIndex: Int = -1,
    val shuffledBoxValues: List<Int> = emptyList(),
    val wonStars: Int = 0,
    val openedAt: Long = 0L,
    val sharedAllocations: Map<String, Int> = emptyMap(),
    val sharedWishTags: Map<String, String> = emptyMap(),
    val sendBatchCount: Int = 0,
    val lastSharedAt: Long = 0L,
    val eventLabel: String = ""
) {
    val isOpened: Boolean
        get() = selectedBoxIndex in 0..3 && wonStars > 0

    val totalSharedStars: Int
        get() = sharedAllocations.values.sumOf { it.coerceAtLeast(0) }

    val remainingShareStars: Int
        get() = (wonStars - totalSharedStars).coerceAtLeast(0)

    val isFullyShared: Boolean
        get() = isOpened && remainingShareStars == 0

    val sharedRecipientCount: Int
        get() = sharedAllocations.count { it.value > 0 }
}

/**
 * Tek bir öğrencinin öğretmen tarafından gizlice planlanan Doğum Günü Hediye kaydı.
 * Belirlenen tarih (`scheduledDateYmd`) gelene kadar öğrenci/veli ekranda hiçbir ipucu görmez;
 * o gün geldiğinde sürpriz olarak açılır.
 */
data class BirthdayGiftEntry(
    val studentId: String = "",
    val scheduledDateYmd: String = "", // "yyyy-MM-dd"
    val starCount: Int = GiftEventEngine.DEFAULT_BIRTHDAY_STARS,
    val customMessage: String = "",
    val updatedAt: Long = 0L
) {
    val isScheduled: Boolean
        get() = scheduledDateYmd.trim().length == 10
}

/**
 * Tüm sınıfın Doğum Günü Hediye planını TEK Firestore belgesinde (`gift_event_config/birthdays`) saklar.
 */
data class BirthdayGiftScheduleConfig(
    val defaultStarCount: Int = GiftEventEngine.DEFAULT_BIRTHDAY_STARS,
    val defaultMessageTemplate: String =
        "Sevgili [Öğrenci Adı], doğum günün kutlu olsun! Yeni yaşında sağlık, mutluluk ve başarı hep seninle olsun. Öğretmeninden sana özel doğum günü sürprizi! 🎂✨",
    val entries: Map<String, BirthdayGiftEntry> = emptyMap(),
    val peerGiftingEnabled: Boolean = true,
    val maxPeerGiftStars: Int = GiftEventEngine.DEFAULT_PEER_BIRTHDAY_MAX_STARS,
    val peerWindowDays: Int = GiftEventEngine.DEFAULT_PEER_BIRTHDAY_WINDOW_DAYS,
    val updatedAt: Long = 0L
)

/**
 * Bir öğrencinin doğum günü olan sınıf arkadaşına (kendi yıldızlarından en fazla 50 ⭐,
 * doğum gününden itibaren 1 hafta içinde 1 defaya mahsus) gönderdiği doğum günü hediyesi.
 */
data class BirthdayPeerGiftRecord(
    val id: String = "",
    val recipientId: String = "",
    val recipientName: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val scheduledDateYmd: String = "",
    val stars: Int = 0,
    val wishNote: String = "",
    val sentAt: Long = 0L
)

/**
 * Bir öğrencinin belirli bir tarih için açtığı Doğum Günü Hediye kaydı (`gift_event_claims/bday_{studentId}_{ymd}`).
 */
data class BirthdayGiftClaim(
    val id: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val scheduledDateYmd: String = "",
    val awardedStars: Int = 0,
    val openedAt: Long = 0L
) {
    val isOpened: Boolean
        get() = awardedStars > 0 && openedAt > 0L
}

/**
 * Veli Yıldızlar -> Hediyelerim sekmesinde Gelen veya Gönderdiğim Hediyeler listesi için sade satır modeli.
 */
data class ParentGiftHistoryRow(
    val id: String,
    val personName: String,
    val occasionText: String,
    val stars: Int,
    val timestamp: Long,
    val emoji: String = "🎁",
    val isFromTeacher: Boolean = false
)

/**
 * Öğretmen Birleşik Takip Merkezi'nde aktif veya geçmiş her özel gün etkinliği turunun özeti.
 */
data class GiftCampaignTrackSummary(
    val campaignId: String,
    val label: String,
    val emoji: String,
    val isActiveConfig: Boolean,
    val openedCount: Int,
    val completedCount: Int,
    val totalSharedStars: Int,
    val lastActivityAt: Long
)

/**
 * Bir öğrencinin gönderdiği veya aldığı tekil hediye hareketi (dilek notuyla birlikte).
 */
data class StudentGiftTransferItem(
    val id: String,
    val counterpartId: String,
    val counterpartName: String,
    val stars: Int,
    val wishNote: String,
    val occasionLabel: String,
    val emoji: String,
    val timestamp: Long,
    val isFromTeacher: Boolean = false
)

/**
 * Öğretmen Takip ekranında bir öğrenciye dokunulduğunda açılan gönderen/alan detay özeti.
 */
data class StudentGiftTrackDetail(
    val studentId: String,
    val studentName: String,
    val contextTitle: String,
    val teacherGiftStars: Int,
    val teacherGiftOpened: Boolean,
    val teacherGiftLabel: String,
    val sentItems: List<StudentGiftTransferItem>,
    val receivedItems: List<StudentGiftTransferItem>
) {
    val totalSentStars: Int get() = sentItems.sumOf { it.stars }
    val totalReceivedFromPeersStars: Int get() = receivedItems.filterNot { it.isFromTeacher }.sumOf { it.stars }
    val totalReceivedAllStars: Int get() = receivedItems.sumOf { it.stars }
}

/**
 * Tek Firestore sorgusuyla yüklenen birleşik öğretmen hediye takip anlık görüntüsü.
 */
data class TeacherGiftTrackingSnapshot(
    val campaignClaimsById: Map<String, List<GiftEventClaim>> = emptyMap(),
    val birthdayClaims: List<BirthdayGiftClaim> = emptyList(),
    val birthdayPeerGifts: List<BirthdayPeerGiftRecord> = emptyList()
)

/**
 * Saf (UI/Android bağımsız) Sürpriz Hediye kuralları, karıştırma, doğrulama,
 * geri sayım ve idempotent yıldız kaydı motoru.
 */
object GiftEventEngine {

    const val GIFT_CATEGORY_ID = "cat_surpriz_hediye"
    const val GIFT_SPEND_CATEGORY_ID = "cat_hediye_gonderimi"
    const val DEFAULT_MAX_PER_FRIEND = 10
    const val BOX_COUNT = 4
    const val DEFAULT_BIRTHDAY_STARS = 100
    const val DEFAULT_PEER_BIRTHDAY_MAX_STARS = 50
    const val DEFAULT_PEER_BIRTHDAY_WINDOW_DAYS = 7

    val DEFAULT_BIRTHDAY_WISH_TAGS: List<String> = listOf(
        "İyi ki doğdun, nice mutlu yaşlara! 🎂",
        "Doğum günün kutlu olsun arkadaşım! 🎉",
        "Yeni yaşın sağlık ve başarı getirsin! ✨",
        "İyi ki sınıf arkadaşımızsın! 🌟"
    )

    fun isStarSpendRecord(recordId: String, categoryId: String): Boolean {
        return recordId.trim().startsWith("bdaygiftsent_") || categoryId.trim() == GIFT_SPEND_CATEGORY_ID
    }

    fun isValidStarDelta(recordId: String, categoryId: String, starCount: Int): Boolean {
        return starCount > 0 || (starCount < 0 && isStarSpendRecord(recordId, categoryId))
    }

    fun resolveWindowStatus(config: GiftEventConfig, nowMs: Long = System.currentTimeMillis()): GiftEventWindowStatus {
        if (!config.isEnabled || config.campaignId.isBlank()) return GiftEventWindowStatus.DISABLED
        if (config.hasEndTime && config.endAtMs > 0L && nowMs >= config.endAtMs) {
            return GiftEventWindowStatus.ENDED
        }
        if (config.openImmediately) return GiftEventWindowStatus.ACTIVE
        return if (nowMs >= config.scheduledRevealAtMs) {
            GiftEventWindowStatus.ACTIVE
        } else {
            GiftEventWindowStatus.SCHEDULED_LOCKED
        }
    }

    fun isVisibleForStudent(config: GiftEventConfig, studentId: String?): Boolean {
        if (!config.isEnabled || config.campaignId.isBlank()) return false
        val cleanTestId = config.testOnlyStudentId.trim()
        if (cleanTestId.isBlank()) return true
        return !studentId.isNullOrBlank() && studentId.trim() == cleanTestId
    }

    fun recommendedBoxValuesForClassSize(studentCount: Int): List<Int> {
        val classmates = (studentCount - 1).coerceAtLeast(1)
        // Herkese 1 yıldız verdikten sonra öğrencinin arkadaşlarına ekstra dağıtacak yıldızı kalsın
        val minBase = ((classmates + 5) / 5) * 5
        val first = minBase.coerceAtLeast(15)
        return listOf(first, first + 5, first + 10, first + 15)
    }

    fun validateConfigBoxes(
        boxValues: List<Int>,
        sharingRule: GiftSharingRule,
        studentCount: Int
    ): String? {
        if (boxValues.size != BOX_COUNT) {
            return "Tam olarak 4 hediye kutusu değeri tanımlanmalıdır."
        }
        if (boxValues.any { it < 1 || it > 500 }) {
            return "Her kutunun yıldız değeri 1 ile 500 arasında olmalıdır."
        }
        if (sharingRule == GiftSharingRule.EVERYONE_AT_LEAST_ONE && studentCount > 1) {
            val classmates = studentCount - 1
            val minBox = boxValues.minOrNull() ?: 0
            if (minBox < classmates) {
                return "'Herkese En Az 1 Yıldız' modunda her kutu en az $classmates yıldız olmalıdır (sınıf mevcudu: $studentCount)."
            }
        }
        return null
    }

    /**
     * Her öğrenci ve kampanya için deterministik fakat öğrenciler arasında öngörülemez
     * 4 kutuluk karıştırma sırası üretir.
     */
    fun shuffleBoxesForStudent(
        boxValues: List<Int>,
        campaignId: String,
        studentId: String
    ): List<Int> {
        val base = if (boxValues.size == BOX_COUNT) boxValues.toMutableList() else mutableListOf(30, 35, 40, 45)
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("${campaignId.trim()}|${studentId.trim()}|biriz_gift_v1".toByteArray())
        var seed = 0L
        for (i in 0 until 8) {
            seed = (seed shl 8) or (digest[i].toLong() and 0xFFL)
        }
        val rng = Random(seed)
        for (i in base.lastIndex downTo 1) {
            val j = rng.nextInt(i + 1)
            val tmp = base[i]
            base[i] = base[j]
            base[j] = tmp
        }
        return base
    }

    /**
     * Çoklu oturum / kısmi gönderim dahil, bir arkadaşa bu oturumda en fazla kaç yıldız daha
     * eklenebileceğini hesaplar.
     * - Kişi başı kümülatif üst sınır: [maxPerFriend] (10)
     * - Toplam dağıtım üst sınırı: [wonStars]
     * - EVERYONE_AT_LEAST_ONE modunda henüz 0 yıldız alan diğer arkadaşların her biri için 1 yıldız rezerve edilir.
     */
    fun maxAddableStarsForFriend(
        friendId: String,
        classmateIds: List<String>,
        wonStars: Int,
        alreadySentMap: Map<String, Int>,
        draftDeltaMap: Map<String, Int>,
        sharingRule: GiftSharingRule,
        maxPerFriend: Int = DEFAULT_MAX_PER_FRIEND
    ): Int {
        if (friendId.isBlank() || wonStars <= 0) return 0
        val cleanClassmates = classmateIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (friendId !in cleanClassmates) return 0

        val alreadyToFriend = (alreadySentMap[friendId] ?: 0).coerceAtLeast(0)
        val draftToFriend = (draftDeltaMap[friendId] ?: 0).coerceAtLeast(0)
        val friendHeadroom = (maxPerFriend - alreadyToFriend - draftToFriend).coerceAtLeast(0)

        val totalUsed = alreadySentMap.values.sumOf { it.coerceAtLeast(0) } +
            draftDeltaMap.values.sumOf { it.coerceAtLeast(0) }
        val remaining = (wonStars - totalUsed).coerceAtLeast(0)
        if (remaining <= 0 || friendHeadroom <= 0) return 0

        if (sharingRule == GiftSharingRule.EVERYONE_AT_LEAST_ONE) {
            val ungiftedOthers = cleanClassmates.count { cid ->
                cid != friendId &&
                    ((alreadySentMap[cid] ?: 0).coerceAtLeast(0) + (draftDeltaMap[cid] ?: 0).coerceAtLeast(0)) == 0
            }
            val safePool = (remaining - ungiftedOthers).coerceAtLeast(0)
            return minOf(friendHeadroom, safePool)
        }
        return minOf(friendHeadroom, remaining)
    }

    /**
     * "Herkese En Az 1 Yıldız" modunda henüz hiç yıldız gönderilmemiş tüm arkadaşlara tek tıkla +1 hazırlar.
     */
    fun buildPreFillEveryoneOneStarDraft(
        classmateIds: List<String>,
        wonStars: Int,
        alreadySentMap: Map<String, Int>,
        currentDraftMap: Map<String, Int> = emptyMap(),
        maxPerFriend: Int = DEFAULT_MAX_PER_FRIEND
    ): Map<String, Int> {
        val result = currentDraftMap.filterValues { it > 0 }.toMutableMap()
        val totalAlready = alreadySentMap.values.sumOf { it.coerceAtLeast(0) }
        var remaining = (wonStars - totalAlready - result.values.sum()).coerceAtLeast(0)
        for (cid in classmateIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()) {
            if (remaining <= 0) break
            val existing = (alreadySentMap[cid] ?: 0).coerceAtLeast(0) + (result[cid] ?: 0).coerceAtLeast(0)
            if (existing == 0 && maxPerFriend >= 1) {
                result[cid] = 1
                remaining -= 1
            }
        }
        return result
    }

    /**
     * Bir gönderim (tam veya kısmi) öncesi tüm kuralları doğrular. Geçerliyse null döner.
     */
    fun validateSendBatch(
        senderId: String,
        classmateIds: List<String>,
        wonStars: Int,
        alreadySentMap: Map<String, Int>,
        draftDeltaMap: Map<String, Int>,
        sharingRule: GiftSharingRule,
        maxPerFriend: Int = DEFAULT_MAX_PER_FRIEND
    ): String? {
        val nonZeroDraft = draftDeltaMap.filterValues { it > 0 }
        if (nonZeroDraft.isEmpty()) {
            return "Göndermek için en az 1 arkadaşına yıldız seçmelisin."
        }
        if (nonZeroDraft.containsKey(senderId)) {
            return "Kendine hediye yıldız gönderemezsin."
        }
        val cleanClassmates = classmateIds.map { it.trim() }.filter { it.isNotBlank() && it != senderId }.toSet()
        for ((cid, delta) in nonZeroDraft) {
            if (cid !in cleanClassmates) {
                return "Geçersiz öğrenci seçimi tespit edildi."
            }
            val already = (alreadySentMap[cid] ?: 0).coerceAtLeast(0)
            if (already + delta > maxPerFriend) {
                return "Bir arkadaşına toplamda en fazla $maxPerFriend yıldız gönderebilirsin."
            }
        }
        val totalAlready = alreadySentMap.values.sumOf { it.coerceAtLeast(0) }
        val totalDraft = nonZeroDraft.values.sum()
        if (totalAlready + totalDraft > wonStars) {
            return "Kalan paylaşım hakkından fazla yıldız gönderemezsin."
        }
        if (sharingRule == GiftSharingRule.EVERYONE_AT_LEAST_ONE) {
            val remainingAfter = wonStars - (totalAlready + totalDraft)
            val ungiftedAfter = cleanClassmates.count { cid ->
                ((alreadySentMap[cid] ?: 0).coerceAtLeast(0) + (nonZeroDraft[cid] ?: 0)) == 0
            }
            if (remainingAfter < ungiftedAfter) {
                return "Henüz yıldız almayan $ungiftedAfter arkadaşın için en az $ungiftedAfter yıldız ayırmalısın."
            }
        }
        return null
    }

    fun formatTeacherGreeting(template: String, studentName: String): String {
        val cleanName = studentName.trim().ifBlank { "Sevgili Öğrencim" }
        return template
            .replace("[Öğrenci Adı]", cleanName, ignoreCase = true)
            .replace("{ogrenci}", cleanName, ignoreCase = true)
    }

    fun teacherGiftStarRecordId(campaignId: String, studentId: String): String {
        return "giftbox_${campaignId.trim()}_${studentId.trim()}"
    }

    fun peerGiftStarRecordId(
        campaignId: String,
        senderId: String,
        recipientId: String,
        batchSeq: Int
    ): String {
        return "giftshare_${campaignId.trim()}_${senderId.trim()}_to_${recipientId.trim()}_b$batchSeq"
    }

    fun buildTeacherGiftStarRecord(
        classId: String,
        config: GiftEventConfig,
        student: Student,
        wonStars: Int,
        timestampMs: Long = System.currentTimeMillis()
    ): StarRewardRecord {
        return StarRewardRecord(
            id = teacherGiftStarRecordId(config.campaignId, student.id),
            classId = classId,
            studentId = student.id,
            studentName = student.fullName,
            studentNumber = student.studentNumber,
            categoryId = GIFT_CATEGORY_ID,
            categoryName = config.theme.starCategoryLabel,
            starCount = wonStars,
            note = "${config.theme.emoji} ${config.effectiveTitle} (Öğretmen Sürpriz Kutusu)",
            isLuckyBonus = true,
            timestamp = timestampMs
        )
    }

    fun buildPeerGiftStarRecords(
        classId: String,
        config: GiftEventConfig,
        sender: Student,
        recipientsById: Map<String, Student>,
        deltaAllocations: Map<String, Int>,
        wishTag: String,
        batchSeq: Int,
        timestampMs: Long = System.currentTimeMillis()
    ): List<StarRewardRecord> {
        val cleanSenderName = sender.fullName.trim().ifBlank { "Sınıf Arkadaşın" }
        val cleanWish = wishTag.trim()
        val wishSuffix = if (cleanWish.isNotBlank()) " • $cleanWish" else ""
        return deltaAllocations.entries
            .filter { it.value > 0 && it.key != sender.id }
            .mapNotNull { (recipientId, stars) ->
                val recipient = recipientsById[recipientId] ?: return@mapNotNull null
                StarRewardRecord(
                    id = peerGiftStarRecordId(config.campaignId, sender.id, recipientId, batchSeq),
                    classId = classId,
                    studentId = recipient.id,
                    studentName = recipient.fullName,
                    studentNumber = recipient.studentNumber,
                    categoryId = GIFT_CATEGORY_ID,
                    categoryName = config.theme.peerStarCategoryLabel,
                    starCount = stars,
                    note = "🎁 $cleanSenderName'dan sana ${config.theme.peerGiftNoun}$wishSuffix",
                    isLuckyBonus = false,
                    timestamp = timestampMs
                )
            }
    }

    fun formatRemainingCountdown(targetMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        val diff = targetMs - nowMs
        if (diff <= 0L) return "Süre doldu"
        val totalMinutes = (diff / 60_000L).coerceAtLeast(1L)
        val days = totalMinutes / (24L * 60L)
        val hours = (totalMinutes % (24L * 60L)) / 60L
        val minutes = totalMinutes % 60L
        return when {
            days > 0L && hours > 0L -> "$days gün $hours saat"
            days > 0L -> "$days gün"
            hours > 0L && minutes > 0L -> "$hours saat $minutes dk"
            hours > 0L -> "$hours saat"
            else -> "$minutes dk"
        }
    }

    fun formatShortDateTimeTr(timestampMs: Long): String {
        if (timestampMs <= 0L) return "Belirlenmedi"
        val sdf = java.text.SimpleDateFormat("d MMMM yyyy, HH:mm", Locale.forLanguageTag("tr-TR"))
        return sdf.format(java.util.Date(timestampMs))
    }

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
        val year = parts[0].toIntOrNull() ?: return ymd
        val monthIdx = (parts[1].toIntOrNull() ?: return ymd) - 1
        val day = parts[2].toIntOrNull() ?: return ymd
        val months = listOf(
            "Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran",
            "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık"
        )
        val monthName = months.getOrElse(monthIdx) { return ymd }
        return "$day $monthName $year"
    }

    fun formatShortDayMonthTr(epochMs: Long): String {
        if (epochMs <= 0L) return ""
        val cal = Calendar.getInstance().apply { timeInMillis = epochMs }
        val months = listOf("Oca", "Şub", "Mar", "Nis", "May", "Haz", "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara")
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val month = months[cal.get(Calendar.MONTH).coerceIn(0, 11)]
        return "$day $month"
    }

    /**
     * Doğum günü hediyesi gizli planlanır; öğrencinin belirlenen tarihi gelene kadar KESİNLİKLE görünmez.
     * Tarih geldiğinde veya geçtiğinde (henüz açılmamışsa) sürpriz olarak görünür olur.
     */
    fun isBirthdayGiftRevealedToday(
        entry: BirthdayGiftEntry?,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (entry == null || !entry.isScheduled) return false
        return todayYmd(nowMs) >= entry.scheduledDateYmd.trim()
    }

    fun birthdayClaimDocId(studentId: String, scheduledDateYmd: String): String {
        return "bday_${studentId.trim()}_${scheduledDateYmd.trim()}"
    }

    fun birthdayStarRecordId(studentId: String, scheduledDateYmd: String): String {
        return "giftbday_${scheduledDateYmd.trim()}_${studentId.trim()}"
    }

    fun buildBirthdayGiftStarRecord(
        classId: String,
        student: Student,
        entry: BirthdayGiftEntry,
        timestampMs: Long = System.currentTimeMillis()
    ): StarRewardRecord {
        val safeStars = entry.starCount.coerceIn(1, 500)
        return StarRewardRecord(
            id = birthdayStarRecordId(student.id, entry.scheduledDateYmd),
            classId = classId,
            studentId = student.id,
            studentName = student.fullName,
            studentNumber = student.studentNumber,
            categoryId = GIFT_CATEGORY_ID,
            categoryName = "🎂 Doğum Günü Hediyesi",
            starCount = safeStars,
            note = "🎂 Doğum Günü Hediyesi (Öğretmen Sürprizi)",
            isLuckyBonus = true,
            timestamp = timestampMs
        )
    }

    fun ymdStartEpochMs(ymd: String): Long? {
        val parts = ymd.trim().split("-")
        if (parts.size != 3) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val d = parts[2].toIntOrNull() ?: return null
        if (m !in 1..12 || d !in 1..31) return null
        return Calendar.getInstance().apply {
            set(y, m - 1, d, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun birthdayWindowEndMs(
        scheduledDateYmd: String,
        windowDays: Int = DEFAULT_PEER_BIRTHDAY_WINDOW_DAYS
    ): Long {
        val start = ymdStartEpochMs(scheduledDateYmd) ?: return 0L
        return start + windowDays.coerceIn(1, 30) * 24L * 60L * 60_000L
    }

    fun isBirthdayPeerGiftingActiveNow(
        entry: BirthdayGiftEntry?,
        windowDays: Int = DEFAULT_PEER_BIRTHDAY_WINDOW_DAYS,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (entry == null || !entry.isScheduled) return false
        val start = ymdStartEpochMs(entry.scheduledDateYmd) ?: return false
        val end = start + windowDays.coerceIn(1, 30) * 24L * 60L * 60_000L
        return nowMs in start until end
    }

    fun activePeerBirthdayEntriesForSender(
        scheduleConfig: BirthdayGiftScheduleConfig?,
        senderStudentId: String,
        nowMs: Long = System.currentTimeMillis()
    ): List<BirthdayGiftEntry> {
        if (scheduleConfig == null || !scheduleConfig.peerGiftingEnabled || senderStudentId.isBlank()) {
            return emptyList()
        }
        return scheduleConfig.entries.values
            .filter { entry ->
                entry.studentId.isNotBlank() &&
                    entry.studentId != senderStudentId &&
                    isBirthdayPeerGiftingActiveNow(entry, scheduleConfig.peerWindowDays, nowMs)
            }
            .sortedByDescending { it.scheduledDateYmd }
    }

    fun formatBirthdayPeerRemainingCountdown(
        scheduledDateYmd: String,
        windowDays: Int = DEFAULT_PEER_BIRTHDAY_WINDOW_DAYS,
        nowMs: Long = System.currentTimeMillis()
    ): String {
        val endMs = birthdayWindowEndMs(scheduledDateYmd, windowDays)
        return formatRemainingCountdown(endMs, nowMs)
    }

    fun birthdayPeerClaimDocId(
        scheduledDateYmd: String,
        recipientId: String,
        senderId: String
    ): String {
        return "bdaypeer_${scheduledDateYmd.trim()}_${recipientId.trim()}_from_${senderId.trim()}"
    }

    fun birthdayPeerRecipientStarId(
        scheduledDateYmd: String,
        recipientId: String,
        senderId: String
    ): String {
        return "giftbdaypeer_${scheduledDateYmd.trim()}_${recipientId.trim()}_from_${senderId.trim()}"
    }

    fun birthdayPeerSenderSpendStarId(
        scheduledDateYmd: String,
        recipientId: String,
        senderId: String
    ): String {
        return "bdaygiftsent_${scheduledDateYmd.trim()}_${recipientId.trim()}_from_${senderId.trim()}"
    }

    fun validateBirthdayPeerGiftSend(
        senderId: String,
        recipientId: String,
        senderAvailableStars: Int,
        amount: Int,
        maxAllowedPerFriend: Int = DEFAULT_PEER_BIRTHDAY_MAX_STARS,
        alreadySent: Boolean = false,
        entry: BirthdayGiftEntry?,
        scheduleConfig: BirthdayGiftScheduleConfig?,
        nowMs: Long = System.currentTimeMillis()
    ): String? {
        if (senderId.isBlank() || recipientId.isBlank()) return "Öğrenci bilgisi eksik."
        if (senderId == recipientId) return "Kendine doğum günü hediyesi gönderemezsin."
        if (scheduleConfig?.peerGiftingEnabled == false) return "Doğum günü arkadaş hediyeleşmesi şu an kapalı."
        val windowDays = scheduleConfig?.peerWindowDays ?: DEFAULT_PEER_BIRTHDAY_WINDOW_DAYS
        if (!isBirthdayPeerGiftingActiveNow(entry, windowDays, nowMs)) {
            return "Bu arkadaşın için 1 haftalık doğum günü hediyeleşme süresi aktif değil."
        }
        if (alreadySent) return "Bu arkadaşının doğum gününde zaten 1 kez hediye gönderdin."
        if (senderAvailableStars <= 0) return "Hediye göndermek için kazanılmış yıldızın bulunmuyor."
        if (amount < 1) return "En az 1 ⭐ seçmelisin."
        val safeCap = maxAllowedPerFriend.coerceIn(1, DEFAULT_PEER_BIRTHDAY_MAX_STARS)
        if (amount > safeCap) return "Bir arkadaşına en fazla $safeCap ⭐ gönderebilirsin."
        if (amount > senderAvailableStars) {
            return "Mevcut yıldız bakiyen ($senderAvailableStars ⭐) bu miktar için yeterli değil."
        }
        return null
    }

    /**
     * Doğum günü olan arkadaşa (+amount ⭐) ve gönderen öğrencinin kendi bakiyesinden (-amount ⭐)
     * kesinti kaydını deterministik ID'lerle üretir.
     */
    fun buildBirthdayPeerGiftStarRecords(
        classId: String,
        sender: Student,
        recipient: Student,
        scheduledDateYmd: String,
        stars: Int,
        wishNote: String,
        timestampMs: Long = System.currentTimeMillis()
    ): Pair<StarRewardRecord, StarRewardRecord> {
        val safeStars = stars.coerceIn(1, DEFAULT_PEER_BIRTHDAY_MAX_STARS)
        val cleanWish = wishNote.trim()
        val wishSuffix = if (cleanWish.isNotBlank()) " • $cleanWish" else ""
        val recipientCredit = StarRewardRecord(
            id = birthdayPeerRecipientStarId(scheduledDateYmd, recipient.id, sender.id),
            classId = classId,
            studentId = recipient.id,
            studentName = recipient.fullName,
            studentNumber = recipient.studentNumber,
            categoryId = GIFT_CATEGORY_ID,
            categoryName = "🎂 Arkadaştan Doğum Günü Hediyesi",
            starCount = safeStars,
            note = "🎁 ${sender.fullName}'dan sana Doğum Günü Hediyesi$wishSuffix",
            isLuckyBonus = true,
            timestamp = timestampMs
        )
        val senderDebit = StarRewardRecord(
            id = birthdayPeerSenderSpendStarId(scheduledDateYmd, recipient.id, sender.id),
            classId = classId,
            studentId = sender.id,
            studentName = sender.fullName,
            studentNumber = sender.studentNumber,
            categoryId = GIFT_SPEND_CATEGORY_ID,
            categoryName = "🎂 Doğum Günü Hediye Paylaşımı",
            starCount = -safeStars,
            note = "🎂 ${recipient.fullName}'a Doğum Günü Hediyesi Gönderildi$wishSuffix",
            isLuckyBonus = false,
            timestamp = timestampMs
        )
        return recipientCredit to senderDebit
    }

    /**
     * Bir hediye yıldız kaydını (doğum günü, öğretmen sürpriz kutusu veya arkadaş hediyesi)
     * Veli -> Gelen Hediyeler satırına (Gönderen - Açıklama - Yıldız) dönüştürür.
     */
    fun parseReceivedGiftHistoryRow(record: StarRewardRecord): ParentGiftHistoryRow {
        val cleanNote = record.note.trim()
        val cleanCat = record.categoryName.trim()
        return when {
            record.id.startsWith("giftbdaypeer_") -> {
                val stripped = cleanNote.removePrefix("🎁").trim()
                val marker = "'dan sana "
                val idx = stripped.indexOf(marker)
                val senderName = if (idx > 0) stripped.substring(0, idx).trim() else "Sınıf Arkadaşın"
                val afterMarker = if (idx > 0) stripped.substring(idx + marker.length).trim() else stripped
                ParentGiftHistoryRow(
                    id = record.id,
                    personName = senderName,
                    occasionText = afterMarker.ifBlank { "Doğum Günü Hediyesi" },
                    stars = record.starCount,
                    timestamp = record.timestamp,
                    emoji = "🎂",
                    isFromTeacher = false
                )
            }
            record.id.startsWith("giftbday_") -> ParentGiftHistoryRow(
                id = record.id,
                personName = "Öğretmenin",
                occasionText = "Doğum Günü Hediyesi",
                stars = record.starCount,
                timestamp = record.timestamp,
                emoji = "🎂",
                isFromTeacher = true
            )
            record.id.startsWith("giftbox_") -> {
                val occasion = cleanCat
                    .replace(Regex("^[^\\p{L}\\p{N}]+"), "")
                    .trim()
                    .ifBlank { "Sürpriz Hediye" }
                val emoji = cleanCat.takeIf { it.isNotBlank() && !it.first().isLetterOrDigit() }
                    ?.substringBefore(" ")
                    ?.ifBlank { "🎁" }
                    ?: "🎁"
                ParentGiftHistoryRow(
                    id = record.id,
                    personName = "Öğretmenin",
                    occasionText = occasion,
                    stars = record.starCount,
                    timestamp = record.timestamp,
                    emoji = emoji,
                    isFromTeacher = true
                )
            }
            else -> {
                // Arkadaştan gelen hediye formatı: "🎁 Ayşe Demir'dan sana Yılbaşı Hediyesi • İyi dilek"
                val stripped = cleanNote.removePrefix("🎁").trim()
                val marker = "'dan sana "
                val idx = stripped.indexOf(marker)
                val senderName = if (idx > 0) stripped.substring(0, idx).trim() else "Sınıf Arkadaşın"
                val afterMarker = if (idx > 0) stripped.substring(idx + marker.length).trim() else stripped
                val occasion = afterMarker.ifBlank {
                    cleanCat.replace("🎁", "").replace("Arkadaştan", "").trim().ifBlank { "Arkadaş Hediyesi" }
                }
                ParentGiftHistoryRow(
                    id = record.id,
                    personName = senderName,
                    occasionText = occasion,
                    stars = record.starCount,
                    timestamp = record.timestamp,
                    emoji = "🎁",
                    isFromTeacher = false
                )
            }
        }
    }

    /**
     * Öğrencinin tüm kampanyalarda ve doğum günü hediyeleşmelerinde arkadaşlarına gönderdiği
     * hediyeleri en yeniden en eskiye sıralı (Gönderdiğim Kişi - Açıklama - Yıldız) listesine dönüştürür.
     */
    fun buildSentGiftHistoryRows(
        claims: List<GiftEventClaim>,
        studentsById: Map<String, Student>,
        fallbackOccasion: String = "Sürpriz Hediye",
        birthdayPeerGifts: List<BirthdayPeerGiftRecord> = emptyList()
    ): List<ParentGiftHistoryRow> {
        val rows = mutableListOf<ParentGiftHistoryRow>()
        claims.forEach { claim ->
            val ts = claim.lastSharedAt.takeIf { it > 0L } ?: claim.openedAt
            val rawEvent = claim.eventLabel.trim().ifBlank { fallbackOccasion }
            val emoji = rawEvent.takeIf { it.isNotBlank() && !it.first().isLetterOrDigit() }
                ?.substringBefore(" ")
                ?.ifBlank { "🎁" }
                ?: "🎁"
            val occasionBase = rawEvent.replace(Regex("^[^\\p{L}\\p{N}]+"), "").trim().ifBlank { fallbackOccasion }

            claim.sharedAllocations.entries
                .filter { it.value > 0 }
                .forEach { (recipientId, stars) ->
                    val recipientName = studentsById[recipientId]?.fullName?.trim()
                        ?.ifBlank { "Sınıf Arkadaşın" }
                        ?: "Sınıf Arkadaşın"
                    val wish = claim.sharedWishTags[recipientId]?.trim().orEmpty()
                    val occasion = if (wish.isNotBlank()) "$occasionBase • $wish" else occasionBase
                    rows.add(
                        ParentGiftHistoryRow(
                            id = "${claim.campaignId}_sent_$recipientId",
                            personName = recipientName,
                            occasionText = occasion,
                            stars = stars,
                            timestamp = ts,
                            emoji = emoji,
                            isFromTeacher = false
                        )
                    )
                }
        }
        birthdayPeerGifts
            .filter { it.stars > 0 && it.recipientId.isNotBlank() }
            .forEach { bday ->
                val recipientName = bday.recipientName.trim().ifBlank {
                    studentsById[bday.recipientId]?.fullName?.trim()?.ifBlank { "Sınıf Arkadaşın" }
                        ?: "Sınıf Arkadaşın"
                }
                val wish = bday.wishNote.trim()
                val occasion = if (wish.isNotBlank()) "Doğum Günü Hediyesi • $wish" else "Doğum Günü Hediyesi"
                rows.add(
                    ParentGiftHistoryRow(
                        id = bday.id.ifBlank { birthdayPeerClaimDocId(bday.scheduledDateYmd, bday.recipientId, bday.senderId) },
                        personName = recipientName,
                        occasionText = occasion,
                        stars = bday.stars,
                        timestamp = bday.sentAt,
                        emoji = "🎂",
                        isFromTeacher = false
                    )
                )
            }
        return rows.sortedWith(
            compareByDescending<ParentGiftHistoryRow> { it.timestamp }
                .thenBy { it.personName.lowercase() }
        )
    }

    /**
     * Aktif etkinlik yapılandırması ve buluttaki tüm geçmiş kampanya kayıtlarından
     * Öğretmen Takip Merkezi için tur listesi (aktif önce, sonra en yeniden en eskiye) üretir.
     */
    fun buildCampaignTrackSummaries(
        activeConfig: GiftEventConfig,
        claimsByCampaignId: Map<String, List<GiftEventClaim>>
    ): List<GiftCampaignTrackSummary> {
        val allIds = LinkedHashSet<String>()
        if (activeConfig.campaignId.isNotBlank()) {
            allIds.add(activeConfig.campaignId)
        }
        claimsByCampaignId.keys.filter { it.isNotBlank() }.forEach { allIds.add(it) }

        val summaries = allIds.map { cid ->
            val list = claimsByCampaignId[cid].orEmpty()
            val isActive = cid == activeConfig.campaignId
            val rawLabel = if (isActive) {
                activeConfig.effectiveTitle
            } else {
                list.firstOrNull { it.eventLabel.isNotBlank() }?.eventLabel?.trim().orEmpty()
                    .ifBlank { "Özel Gün Etkinliği" }
            }
            val emoji = if (isActive) {
                activeConfig.theme.emoji
            } else {
                rawLabel.takeIf { it.isNotBlank() && !it.first().isLetterOrDigit() }
                    ?.substringBefore(" ")
                    ?.ifBlank { "🎁" }
                    ?: "🎁"
            }
            val cleanLabel = rawLabel.replace(Regex("^[^\\p{L}\\p{N}]+"), "").trim()
                .ifBlank { if (isActive) activeConfig.theme.shortLabel else "Etkinlik" }
            val openedCount = list.count { it.isOpened }
            val completedCount = list.count { it.isFullyShared }
            val totalShared = list.sumOf { it.totalSharedStars }
            val lastTs = list.maxOfOrNull { maxOf(it.lastSharedAt, it.openedAt) }
                ?: if (isActive) activeConfig.updatedAt else 0L

            GiftCampaignTrackSummary(
                campaignId = cid,
                label = cleanLabel,
                emoji = emoji,
                isActiveConfig = isActive,
                openedCount = openedCount,
                completedCount = completedCount,
                totalSharedStars = totalShared,
                lastActivityAt = lastTs
            )
        }

        return summaries.sortedWith(
            compareByDescending<GiftCampaignTrackSummary> { it.isActiveConfig }
                .thenByDescending { it.lastActivityAt }
                .thenBy { it.label.lowercase() }
        )
    }

    /**
     * Belirli bir özel gün etkinliği turunda seçilen öğrencinin kutu açılışı,
     * arkadaşlarına gönderdikleri ve arkadaşlarından aldıkları (dilekleriyle) 0 ek okumayla derler.
     */
    fun buildStudentCampaignTrackDetail(
        student: Student,
        campaignLabel: String,
        campaignEmoji: String,
        campaignClaims: List<GiftEventClaim>,
        studentsById: Map<String, Student>
    ): StudentGiftTrackDetail {
        val ownClaim = campaignClaims.firstOrNull { it.studentId == student.id }
        val sentItems = ownClaim?.sharedAllocations?.entries
            ?.filter { it.value > 0 }
            ?.map { (recipientId, stars) ->
                val recipientName = studentsById[recipientId]?.fullName?.trim()
                    ?.ifBlank { "Öğrenci" } ?: "Öğrenci"
                StudentGiftTransferItem(
                    id = "${ownClaim.campaignId}_sent_${student.id}_$recipientId",
                    counterpartId = recipientId,
                    counterpartName = recipientName,
                    stars = stars,
                    wishNote = ownClaim.sharedWishTags[recipientId]?.trim().orEmpty(),
                    occasionLabel = campaignLabel,
                    emoji = campaignEmoji,
                    timestamp = ownClaim.lastSharedAt.takeIf { it > 0L } ?: ownClaim.openedAt,
                    isFromTeacher = false
                )
            }
            ?.sortedWith(compareByDescending<StudentGiftTransferItem> { it.stars }.thenBy { it.counterpartName.lowercase() })
            .orEmpty()

        val receivedItems = mutableListOf<StudentGiftTransferItem>()
        if (ownClaim?.isOpened == true) {
            receivedItems.add(
                StudentGiftTransferItem(
                    id = "${ownClaim.campaignId}_teacher_${student.id}",
                    counterpartId = "teacher",
                    counterpartName = "Öğretmen Sürpriz Kutusu",
                    stars = ownClaim.wonStars,
                    wishNote = "Kutu #${ownClaim.selectedBoxIndex + 1}",
                    occasionLabel = campaignLabel,
                    emoji = campaignEmoji,
                    timestamp = ownClaim.openedAt,
                    isFromTeacher = true
                )
            )
        }
        campaignClaims
            .filter { it.studentId != student.id }
            .forEach { otherClaim ->
                val starsToStudent = otherClaim.sharedAllocations[student.id] ?: 0
                if (starsToStudent > 0) {
                    val senderName = otherClaim.studentName.trim().ifBlank {
                        studentsById[otherClaim.studentId]?.fullName?.trim()?.ifBlank { "Öğrenci" } ?: "Öğrenci"
                    }
                    receivedItems.add(
                        StudentGiftTransferItem(
                            id = "${otherClaim.campaignId}_recv_${otherClaim.studentId}_${student.id}",
                            counterpartId = otherClaim.studentId,
                            counterpartName = senderName,
                            stars = starsToStudent,
                            wishNote = otherClaim.sharedWishTags[student.id]?.trim().orEmpty(),
                            occasionLabel = campaignLabel,
                            emoji = "🎁",
                            timestamp = otherClaim.lastSharedAt.takeIf { it > 0L } ?: otherClaim.openedAt,
                            isFromTeacher = false
                        )
                    )
                }
            }

        val sortedReceived = receivedItems.sortedWith(
            compareByDescending<StudentGiftTransferItem> { it.isFromTeacher }
                .thenByDescending { it.timestamp }
                .thenBy { it.counterpartName.lowercase() }
        )

        return StudentGiftTrackDetail(
            studentId = student.id,
            studentName = student.fullName,
            contextTitle = "$campaignEmoji $campaignLabel",
            teacherGiftStars = ownClaim?.wonStars ?: 0,
            teacherGiftOpened = ownClaim?.isOpened == true,
            teacherGiftLabel = "Sürpriz Kutu",
            sentItems = sentItems,
            receivedItems = sortedReceived
        )
    }

    /**
     * Doğum Günü bağlamında seçilen öğrencinin öğretmen doğum günü hediyesini,
     * arkadaşlarından aldığı doğum günü hediyelerini ve arkadaşlarına gönderdiği doğum günü hediyelerini derler.
     */
    fun buildStudentBirthdayTrackDetail(
        student: Student,
        entry: BirthdayGiftEntry?,
        teacherClaim: BirthdayGiftClaim?,
        allPeerGifts: List<BirthdayPeerGiftRecord>,
        studentsById: Map<String, Student>
    ): StudentGiftTrackDetail {
        val sentItems = allPeerGifts
            .filter { it.senderId == student.id && it.stars > 0 }
            .sortedByDescending { it.sentAt }
            .map { gift ->
                val recipientName = gift.recipientName.trim().ifBlank {
                    studentsById[gift.recipientId]?.fullName?.trim()?.ifBlank { "Öğrenci" } ?: "Öğrenci"
                }
                StudentGiftTransferItem(
                    id = gift.id.ifBlank { "bday_sent_${gift.recipientId}_${gift.sentAt}" },
                    counterpartId = gift.recipientId,
                    counterpartName = recipientName,
                    stars = gift.stars,
                    wishNote = gift.wishNote.trim(),
                    occasionLabel = "Doğum Günü (${formatYmdTr(gift.scheduledDateYmd)})",
                    emoji = "🎂",
                    timestamp = gift.sentAt,
                    isFromTeacher = false
                )
            }

        val receivedItems = mutableListOf<StudentGiftTransferItem>()
        if (teacherClaim?.isOpened == true) {
            receivedItems.add(
                StudentGiftTransferItem(
                    id = teacherClaim.id.ifBlank { "bday_teacher_${student.id}" },
                    counterpartId = "teacher",
                    counterpartName = "Öğretmen Doğum Günü Hediyesi",
                    stars = teacherClaim.awardedStars,
                    wishNote = formatYmdTr(teacherClaim.scheduledDateYmd),
                    occasionLabel = "Doğum Günü Hediyesi",
                    emoji = "🎂",
                    timestamp = teacherClaim.openedAt,
                    isFromTeacher = true
                )
            )
        }
        allPeerGifts
            .filter { it.recipientId == student.id && it.stars > 0 }
            .sortedByDescending { it.sentAt }
            .forEach { gift ->
                val senderName = gift.senderName.trim().ifBlank {
                    studentsById[gift.senderId]?.fullName?.trim()?.ifBlank { "Öğrenci" } ?: "Öğrenci"
                }
                receivedItems.add(
                    StudentGiftTransferItem(
                        id = gift.id.ifBlank { "bday_recv_${gift.senderId}_${gift.sentAt}" },
                        counterpartId = gift.senderId,
                        counterpartName = senderName,
                        stars = gift.stars,
                        wishNote = gift.wishNote.trim(),
                        occasionLabel = "Arkadaştan Doğum Günü (${formatYmdTr(gift.scheduledDateYmd)})",
                        emoji = "💌",
                        timestamp = gift.sentAt,
                        isFromTeacher = false
                    )
                )
            }

        val dateSuffix = entry?.takeIf { it.isScheduled }?.let { " • ${formatYmdTr(it.scheduledDateYmd)}" }.orEmpty()
        return StudentGiftTrackDetail(
            studentId = student.id,
            studentName = student.fullName,
            contextTitle = "🎂 Doğum Günü Hediyeleri$dateSuffix",
            teacherGiftStars = teacherClaim?.awardedStars ?: entry?.starCount ?: 0,
            teacherGiftOpened = teacherClaim?.isOpened == true,
            teacherGiftLabel = "Öğretmen Hediyesi",
            sentItems = sentItems,
            receivedItems = receivedItems
        )
    }
}
