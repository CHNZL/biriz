package com.example.util

import com.example.data.model.ScheduleConfig
import com.example.data.model.ScheduleLesson
import com.example.data.model.ScheduleTimelineItem
import java.util.Locale

data class LessonColorTheme(
    val key: String,
    val name: String,
    val primaryHex: String,
    val secondaryHex: String
)

object ScheduleHelper {

    val DAYS_OF_WEEK = listOf("PZT", "SAL", "ÇAR", "PER", "CUM")
    val DAY_NAMES = mapOf(
        "PZT" to "Pazartesi",
        "SAL" to "Salı",
        "ÇAR" to "Çarşamba",
        "PER" to "Perşembe",
        "CUM" to "Cuma"
    )

    /**
     * Ders düzenleme kartları için en az 2 satırda 20 zengin renk seçeneği
     */
    val LESSON_COLOR_PALETTE = listOf(
        // 1. Satır: Mavi, Turkuaz ve Sıcak Tonlar (10 Renk)
        LessonColorTheme("NAVY", "Lacivert", "#13294B", "#1E3A8A"),
        LessonColorTheme("BLUE", "Mavi", "#1D4ED8", "#3B82F6"),
        LessonColorTheme("TURQUOISE", "Turkuaz", "#0D9488", "#14B8A6"),
        LessonColorTheme("CYAN", "Camgöbeği", "#0891B2", "#06B6D4"),
        LessonColorTheme("EMERALD", "Zümrüt", "#047857", "#10B981"),
        LessonColorTheme("GREEN", "Yeşil", "#15803D", "#22C55E"),
        LessonColorTheme("LIME", "Fıstık Yeşili", "#4D7C0F", "#65A30D"),
        LessonColorTheme("AMBER", "Kehribar", "#D97706", "#F59E0B"),
        LessonColorTheme("ORANGE", "Turuncu", "#C2410C", "#EA580C"),
        LessonColorTheme("CORAL", "Mercan", "#BE123C", "#F43F5E"),
        // 2. Satır: Kırmızı, Pembe, Mor ve Toprak Tonları (10 Renk)
        LessonColorTheme("RED", "Kırmızı", "#B91C1C", "#EF4444"),
        LessonColorTheme("CRIMSON", "Vişne", "#7F1D1D", "#991B1B"),
        LessonColorTheme("PINK", "Pembe", "#BE185D", "#EC4899"),
        LessonColorTheme("ROSE", "Gül Kurusu", "#831843", "#BE185D"),
        LessonColorTheme("PURPLE", "Mor", "#5B21B6", "#7C3AED"),
        LessonColorTheme("VIOLET", "Menekşe", "#6D28D9", "#8B5CF6"),
        LessonColorTheme("INDIGO", "İndigo", "#3730A3", "#4F46E5"),
        LessonColorTheme("TEAL", "Petrol Mavisi", "#115E59", "#0F766E"),
        LessonColorTheme("BROWN", "Kahverengi", "#92400E", "#B45309"),
        LessonColorTheme("SLATE", "Arduvaz", "#1E293B", "#475569")
    )

    fun getColorsForTheme(themeKey: String?): Pair<String, String> {
        val found = LESSON_COLOR_PALETTE.firstOrNull { it.key.equals(themeKey, ignoreCase = true) }
        return if (found != null) {
            Pair(found.primaryHex, found.secondaryHex)
        } else {
            Pair("#13294B", "#1E3A8A")
        }
    }

    val PRESET_SUBJECTS = listOf(
        "TÜRKÇE",
        "MATEMATİK",
        "FEN BİLİMLERİ",
        "HAYAT BİLGİSİ",
        "SOSYAL BİLGİLER",
        "İNGİLİZCE",
        "GÖRSEL SANATLAR",
        "MÜZİK",
        "BEDEN EĞİTİMİ VE OYUN",
        "DİN KÜLTÜRÜ",
        "SERBEST ETKİNLİK",
        "BİLİŞİM VE KODLAMA",
        "REHBERLİK"
    )

    fun addMinutes(timeStr: String, minutes: Int): String {
        val parts = timeStr.trim().split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: 8
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 30
        val totalMinutes = h * 60 + m + minutes
        val newH = (totalMinutes / 60) % 24
        val newM = totalMinutes % 60
        return String.format(Locale.US, "%02d:%02d", newH, newM)
    }

    /**
     * Zaman ve ders parametrelerine göre dikey zaman akışını (Timeline) hesaplar.
     * dayKey verilirse o güne özel (dayOverrides) ayarlarını uygular.
     */
    fun calculateTimeline(
        config: ScheduleConfig,
        lessonsForDay: List<ScheduleLesson>,
        dayKey: String? = lessonsForDay.firstOrNull()?.dayOfWeek
    ): List<ScheduleTimelineItem> {
        val eff = config.effectiveForDay(dayKey)
        var currentStart = eff.firstLessonStartTime
        val items = mutableListOf<ScheduleTimelineItem>()
        var recessCounter = 1

        for (i in 1..eff.dailyLessonCount) {
            // 1. Ders Yuvası (Lesson Slot)
            val lessonEnd = addMinutes(currentStart, eff.lessonDurationMinutes)
            val lesson = lessonsForDay.firstOrNull { it.lessonIndex == i }
            items.add(
                ScheduleTimelineItem.LessonSlot(
                    lessonIndex = i,
                    startTime = currentStart,
                    endTime = lessonEnd,
                    lesson = lesson
                )
            )
            currentStart = lessonEnd

            // 2. Öğle Arası Kontrolü (Belirlenen dersten hemen sonra)
            if (eff.isLunchBreakActive && i == eff.lunchAfterLessonIndex && i < eff.dailyLessonCount) {
                val lunchEnd = addMinutes(currentStart, eff.lunchDurationMinutes)
                items.add(
                    ScheduleTimelineItem.LunchBreakSlot(
                        afterLessonIndex = i,
                        startTime = currentStart,
                        endTime = lunchEnd,
                        durationMinutes = eff.lunchDurationMinutes
                    )
                )
                currentStart = lunchEnd
            } else if (i < eff.dailyLessonCount) {
                // 3. Teneffüs Yuvası (Recess Slot)
                val recessDur = eff.recessDurations.getOrElse(recessCounter - 1) { 15 }
                val recessEnd = addMinutes(currentStart, recessDur)
                items.add(
                    ScheduleTimelineItem.RecessSlot(
                        recessIndex = recessCounter,
                        startTime = currentStart,
                        endTime = recessEnd,
                        durationMinutes = recessDur
                    )
                )
                currentStart = recessEnd
                recessCounter++
            }
        }

        return items
    }

    /**
     * Ayarlar ekranı için Öğle Arası başlangıç ve bitiş saatini hesaplar.
     */
    fun calculateLunchTimesPreview(config: ScheduleConfig, dayKey: String? = null): Pair<String, String> {
        val eff = config.effectiveForDay(dayKey)
        var currentStart = eff.firstLessonStartTime
        var recessCounter = 1

        for (i in 1..eff.lunchAfterLessonIndex) {
            val lessonEnd = addMinutes(currentStart, eff.lessonDurationMinutes)
            currentStart = lessonEnd

            if (i < eff.lunchAfterLessonIndex) {
                val recessDur = eff.recessDurations.getOrElse(recessCounter - 1) { 15 }
                currentStart = addMinutes(currentStart, recessDur)
                recessCounter++
            }
        }

        val lunchEnd = addMinutes(currentStart, eff.lunchDurationMinutes)
        return Pair(currentStart, lunchEnd)
    }

    /**
     * Belirli bir gün için tanımlı özel ayarı kısa ve anlaşılır Türkçe özet olarak döndürür.
     * Özel ayar yoksa null döner.
     */
    fun describeDayOverride(config: ScheduleConfig, dayKey: String?): String? {
        if (dayKey.isNullOrBlank() || !config.hasOverrideForDay(dayKey)) return null
        val eff = config.effectiveForDay(dayKey)
        val parts = mutableListOf<String>()

        if (eff.firstLessonStartTime != config.firstLessonStartTime) {
            parts.add("İlk ders ${eff.firstLessonStartTime}")
        }
        if (eff.dailyLessonCount != config.dailyLessonCount) {
            parts.add("${eff.dailyLessonCount} ders")
        }
        if (eff.lessonDurationMinutes != config.lessonDurationMinutes) {
            parts.add("Ders ${eff.lessonDurationMinutes} dk")
        }
        if (eff.isLunchBreakActive != config.isLunchBreakActive) {
            parts.add(if (eff.isLunchBreakActive) "Öğle arası ${eff.lunchDurationMinutes} dk" else "Öğle arası yok")
        } else if (eff.isLunchBreakActive) {
            val diff = eff.lunchDurationMinutes - config.lunchDurationMinutes
            val afterChanged = eff.lunchAfterLessonIndex != config.lunchAfterLessonIndex
            if (diff != 0) {
                val sign = if (diff > 0) "+$diff" else "$diff"
                parts.add("Öğle arası ${eff.lunchDurationMinutes} dk ($sign dk)")
            } else if (afterChanged) {
                parts.add("Öğle ${eff.lunchAfterLessonIndex}. dersten sonra")
            }
        }
        val baseRecesses = config.recessDurations.take(maxOf(0, eff.dailyLessonCount - 1))
        if (eff.recessDurations.take(baseRecesses.size) != baseRecesses) {
            parts.add("Özel teneffüs")
        }

        return if (parts.isEmpty()) "Özel zamanlama aktif" else parts.joinToString(" • ")
    }

    /**
     * Ders adına göre otomatik renk teması seçer
     */
    fun getColorThemeForSubject(subjectName: String): String {
        return when (subjectName.trim().lowercase(TurkishTextHelper.TR_LOCALE)) {
            "türkçe", "sosyal bilgiler", "türk dili" -> "NAVY"
            "matematik", "görsel sanatlar", "geometri" -> "AMBER"
            "fen bilimleri", "müzik", "bilişim ve kodlama" -> "TURQUOISE"
            "hayat bilgisi", "din kültürü", "rehberlik" -> "EMERALD"
            "beden eğitimi ve oyun", "yabancı dil", "ingilizce" -> "PURPLE"
            else -> "NAVY"
        }
    }

    /**
     * image_18.png ile birebir uyumlu başlangıç haftalık ders programı
     */
    fun generateDefaultWeeklySchedule(): List<ScheduleLesson> {
        val list = mutableListOf<ScheduleLesson>()

        // Pazartesi (image_18.png ile birebir uyumlu)
        list.add(ScheduleLesson("PZT", 1, "TÜRKÇE", "Heceleme ve Okuma", "", "NAVY"))
        list.add(ScheduleLesson("PZT", 2, "MATEMATİK", "Doğal Sayılar", "", "AMBER"))
        list.add(ScheduleLesson("PZT", 3, "FEN BİLİMLERİ", "Madde ve Özellikleri", "", "TURQUOISE"))
        list.add(ScheduleLesson("PZT", 4, "SOSYAL BİLGİLER", "Birey ve Toplum", "", "NAVY"))
        list.add(ScheduleLesson("PZT", 5, "MÜZİK", "Ritim Çalışması", "", "TURQUOISE"))
        list.add(ScheduleLesson("PZT", 6, "GÖRSEL SANATLAR", "Sulu Boya Çalışması", "", "AMBER"))

        // Salı
        list.add(ScheduleLesson("SAL", 1, "MATEMATİK", "Toplama ve Çıkarma", "", "AMBER"))
        list.add(ScheduleLesson("SAL", 2, "MATEMATİK", "Problem Çözme", "", "AMBER"))
        list.add(ScheduleLesson("SAL", 3, "TÜRKÇE", "Metin Anlama", "", "NAVY"))
        list.add(ScheduleLesson("SAL", 4, "HAYAT BİLGİSİ", "Okul Kuralları", "", "EMERALD"))
        list.add(ScheduleLesson("SAL", 5, "BEDEN EĞİTİMİ VE OYUN", "Bahçe Oyunları", "", "PURPLE"))
        list.add(ScheduleLesson("SAL", 6, "BEDEN EĞİTİMİ VE OYUN", "Koordinasyon", "", "PURPLE"))

        // Çarşamba
        list.add(ScheduleLesson("ÇAR", 1, "TÜRKÇE", "Gramer ve Yazım", "", "NAVY"))
        list.add(ScheduleLesson("ÇAR", 2, "FEN BİLİMLERİ", "Deney Saati", "", "TURQUOISE"))
        list.add(ScheduleLesson("ÇAR", 3, "SOSYAL BİLGİLER", "Kültürümüz", "", "NAVY"))
        list.add(ScheduleLesson("ÇAR", 4, "İNGİLİZCE", "Greetings & Numbers", "", "PURPLE"))
        list.add(ScheduleLesson("ÇAR", 5, "İNGİLİZCE", "Family Members", "", "PURPLE"))
        list.add(ScheduleLesson("ÇAR", 6, "SERBEST ETKİNLİK", "Akıl Oyunları", "", "AMBER"))

        // Perşembe
        list.add(ScheduleLesson("PER", 1, "TÜRKÇE", "Kitap Okuma", "", "NAVY"))
        list.add(ScheduleLesson("PER", 2, "TÜRKÇE", "Yaratıcı Yazarlık", "", "NAVY"))
        list.add(ScheduleLesson("PER", 3, "MATEMATİK", "Şekiller ve Geometri", "", "AMBER"))
        list.add(ScheduleLesson("PER", 4, "DİN KÜLTÜRÜ", "Ahlaki Değerler", "", "EMERALD"))
        list.add(ScheduleLesson("PER", 5, "GÖRSEL SANATLAR", "Origami", "", "AMBER"))
        list.add(ScheduleLesson("PER", 6, "MÜZİK", "Şarkı Söyleme", "", "TURQUOISE"))

        // Cuma
        list.add(ScheduleLesson("CUM", 1, "MATEMATİK", "Haftalık Tekrar", "", "AMBER"))
        list.add(ScheduleLesson("CUM", 2, "FEN BİLİMLERİ", "Çevre Bilinci", "", "TURQUOISE"))
        list.add(ScheduleLesson("CUM", 3, "HAYAT BİLGİSİ", "Sağlıklı Yaşam", "", "EMERALD"))
        list.add(ScheduleLesson("CUM", 4, "SOSYAL BİLGİLER", "Milli Değerler", "", "NAVY"))
        list.add(ScheduleLesson("CUM", 5, "SERBEST ETKİNLİK", "Haftalık Değerlendirme", "", "AMBER"))
        list.add(ScheduleLesson("CUM", 6, "REHBERLİK", "Grup Etkinliği", "", "EMERALD"))

        return list
    }

    /**
     * Verilen takvim gününün ders programı anahtarını döndürür (Hafta içi: PZT..CUM, Hafta sonu: null).
     */
    fun getTodayScheduleDayKey(cal: java.util.Calendar = java.util.Calendar.getInstance()): String? {
        return when (cal.get(java.util.Calendar.DAY_OF_WEEK)) {
            java.util.Calendar.MONDAY -> "PZT"
            java.util.Calendar.TUESDAY -> "SAL"
            java.util.Calendar.WEDNESDAY -> "ÇAR"
            java.util.Calendar.THURSDAY -> "PER"
            java.util.Calendar.FRIDAY -> "CUM"
            else -> null
        }
    }

    /**
     * Ders programı ekranı açıldığında varsayılan seçilecek günü döndürür.
     * Hafta içi günlerinde o günü (PZT..CUM), hafta sonunda ise "PZT" gününü döndürür.
     */
    fun getDefaultScheduleDayKey(cal: java.util.Calendar = java.util.Calendar.getInstance()): String {
        return getTodayScheduleDayKey(cal) ?: "PZT"
    }

    /**
     * İki ders programı gün anahtarının (eski "CAR" yazımı dâhil) aynı günü gösterip göstermediğini döndürür.
     */
    fun isSameScheduleDay(firstDay: String?, secondDay: String?): Boolean {
        if (firstDay.isNullOrBlank() || secondDay.isNullOrBlank()) return false
        val normA = firstDay.trim().uppercase(java.util.Locale("tr", "TR")).let { if (it == "CAR") "ÇAR" else it }
        val normB = secondDay.trim().uppercase(java.util.Locale("tr", "TR")).let { if (it == "CAR") "ÇAR" else it }
        return normA == normB
    }

    fun isLessonLiveForSelectedDay(
        liveStatus: LiveLessonStatus,
        selectedDay: String,
        lessonIndex: Int
    ): Boolean {
        return liveStatus.isLive &&
            isSameScheduleDay(selectedDay, liveStatus.activeDayKey) &&
            liveStatus.activeLessonIndex != null &&
            liveStatus.activeLessonIndex == lessonIndex
    }

    fun isRecessLiveForSelectedDay(
        liveStatus: LiveLessonStatus,
        selectedDay: String,
        recessIndex: Int
    ): Boolean {
        return liveStatus.isLive &&
            isSameScheduleDay(selectedDay, liveStatus.activeDayKey) &&
            liveStatus.activeRecessIndex != null &&
            liveStatus.activeRecessIndex == recessIndex
    }

    fun isLunchLiveForSelectedDay(
        liveStatus: LiveLessonStatus,
        selectedDay: String
    ): Boolean {
        return liveStatus.isLive &&
            isSameScheduleDay(selectedDay, liveStatus.activeDayKey) &&
            liveStatus.iconType == "LUNCH"
    }

    /**
     * Telefonun o anki saatine ve haftanın gününe göre dinamik ders/teneffüs durumunu hesaplar.
     */
    fun calculateLiveScheduleStatus(
        config: ScheduleConfig,
        allLessons: List<ScheduleLesson>,
        cal: java.util.Calendar = java.util.Calendar.getInstance()
    ): LiveLessonStatus {
        val currentDayKey = getTodayScheduleDayKey(cal)

        if (currentDayKey == null) {
            val mondayStart = config.effectiveForDay("PZT").firstLessonStartTime
            return LiveLessonStatus(
                title = "📅 Hafta Sonu Dinlenme Zamanı",
                subtitle = "Pazartesi günü dersler saat ${mondayStart}'da başlayacaktır.",
                iconType = "WEEKEND",
                isLive = false,
                activeDayKey = null
            )
        }

        val effectiveDayConfig = config.effectiveForDay(currentDayKey)
        val currentMinutes = cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE)
        val todayLessons = allLessons.filter { isSameScheduleDay(it.dayOfWeek, currentDayKey) }
        val timeline = calculateTimeline(config, todayLessons, currentDayKey)

        fun parseTimeToMinutes(timeStr: String): Int {
            val parts = timeStr.split(":")
            return (parts.getOrNull(0)?.toIntOrNull() ?: 0) * 60 + (parts.getOrNull(1)?.toIntOrNull() ?: 0)
        }

        val lessonSlots = timeline.filterIsInstance<ScheduleTimelineItem.LessonSlot>()
        val firstSlotStart = lessonSlots.firstOrNull()?.let { parseTimeToMinutes(it.startTime) } ?: (8 * 60 + 30)
        val lastSlotEnd = lessonSlots.lastOrNull()?.let { parseTimeToMinutes(it.endTime) } ?: (14 * 60 + 30)

        if (currentMinutes < firstSlotStart) {
            val remaining = firstSlotStart - currentMinutes
            val firstLessonName = lessonSlots.firstOrNull()?.lesson?.subjectName ?: "1. Ders"
            return LiveLessonStatus(
                title = "⏰ Derslerin Başlamasına $remaining dk Kaldı",
                subtitle = "İlk Ders: 1. Ders - $firstLessonName (${effectiveDayConfig.firstLessonStartTime})",
                iconType = "LESSON",
                isLive = true,
                activeDayKey = currentDayKey
            )
        }

        if (currentMinutes >= lastSlotEnd) {
            return LiveLessonStatus(
                title = "🌙 Bugünlük Dersler Tamamlandı",
                subtitle = "İyi dinlenmeler dileriz!",
                iconType = "OUT_OF_SCHOOL",
                isLive = false,
                activeDayKey = currentDayKey
            )
        }

        for (item in timeline) {
            when (item) {
                is ScheduleTimelineItem.LessonSlot -> {
                    val start = parseTimeToMinutes(item.startTime)
                    val end = parseTimeToMinutes(item.endTime)
                    if (currentMinutes in start until end) {
                        val remaining = maxOf(1, end - currentMinutes)
                        val subject = item.lesson?.subjectName?.ifBlank { "Ders" } ?: "Ders"
                        return LiveLessonStatus(
                            title = "🔔 Şu An: ${item.lessonIndex}. Ders - $subject (Bitişe $remaining dk kaldı)",
                            subtitle = "Ders Aralığı: ${item.startTime} - ${item.endTime}",
                            iconType = "LESSON",
                            isLive = true,
                            activeLessonIndex = item.lessonIndex,
                            remainingMinutes = remaining,
                            activeDayKey = currentDayKey
                        )
                    }
                }
                is ScheduleTimelineItem.RecessSlot -> {
                    val start = parseTimeToMinutes(item.startTime)
                    val end = parseTimeToMinutes(item.endTime)
                    if (currentMinutes in start until end) {
                        val remaining = maxOf(1, end - currentMinutes)
                        val nextLessonIdx = item.recessIndex + 1
                        val nextLesson = lessonSlots.firstOrNull { it.lessonIndex == nextLessonIdx }?.lesson?.subjectName ?: "$nextLessonIdx. Ders"
                        return LiveLessonStatus(
                            title = "☕ Teneffüstesiniz ($nextLessonIdx. Dersin başlamasına $remaining dk kaldı)",
                            subtitle = "Gelecek Ders: $nextLesson (Giriş Zili: ${item.endTime})",
                            iconType = "RECESS",
                            isLive = true,
                            activeRecessIndex = item.recessIndex,
                            remainingMinutes = remaining,
                            activeDayKey = currentDayKey
                        )
                    }
                }
                is ScheduleTimelineItem.LunchBreakSlot -> {
                    val start = parseTimeToMinutes(item.startTime)
                    val end = parseTimeToMinutes(item.endTime)
                    if (currentMinutes in start until end) {
                        val remaining = maxOf(1, end - currentMinutes)
                        val nextLessonIdx = item.afterLessonIndex + 1
                        val nextLesson = lessonSlots.firstOrNull { it.lessonIndex == nextLessonIdx }?.lesson?.subjectName ?: "$nextLessonIdx. Ders"
                        return LiveLessonStatus(
                            title = "🍽️ Öğle Arasındasınız ($nextLessonIdx. Dersin başlamasına $remaining dk kaldı)",
                            subtitle = "Gelecek Ders: $nextLesson (Giriş Zili: ${item.endTime})",
                            iconType = "LUNCH",
                            isLive = true,
                            remainingMinutes = remaining,
                            activeDayKey = currentDayKey
                        )
                    }
                }
            }
        }

        return LiveLessonStatus(
            title = "📚 Ders Programı",
            subtitle = "Günlük ders akışı aktif.",
            iconType = "LESSON",
            isLive = true,
            activeDayKey = currentDayKey
        )
    }

    /**
     * Öğretmen Ana Sayfası için güncel zamana göre "Şimdiki Ders & Sonraki Ders" özetini hesaplar.
     */
    fun calculateNowAndNextSnapshot(
        config: ScheduleConfig,
        allLessons: List<ScheduleLesson>,
        cal: java.util.Calendar = java.util.Calendar.getInstance()
    ): ScheduleNowNextSnapshot {
        fun parseTimeToMinutes(timeStr: String): Int {
            val parts = timeStr.split(":")
            return (parts.getOrNull(0)?.toIntOrNull() ?: 0) * 60 + (parts.getOrNull(1)?.toIntOrNull() ?: 0)
        }

        fun resolveNextSchoolDayKey(dayKey: String): String = when (dayKey) {
            "PZT" -> "SAL"
            "SAL" -> "ÇAR"
            "ÇAR" -> "PER"
            "PER" -> "CUM"
            else -> "PZT"
        }

        fun firstLessonSummaryForDay(dayKey: String): String {
            val dayName = DAY_NAMES[dayKey] ?: "Pazartesi"
            val eff = config.effectiveForDay(dayKey)
            val firstLesson = allLessons
                .filter { isSameScheduleDay(it.dayOfWeek, dayKey) && it.lessonIndex <= eff.dailyLessonCount }
                .minByOrNull { it.lessonIndex }
            val subject = firstLesson?.subjectName?.trim().orEmpty()
            return if (subject.isNotEmpty()) {
                "$dayName ${eff.firstLessonStartTime} • $subject"
            } else {
                "$dayName ilk ders ${eff.firstLessonStartTime}"
            }
        }

        val currentDayKey = getTodayScheduleDayKey(cal)
        if (currentDayKey == null) {
            val weekendDayName = when (cal.get(java.util.Calendar.DAY_OF_WEEK)) {
                java.util.Calendar.SATURDAY -> "Cumartesi"
                else -> "Pazar"
            }
            return ScheduleNowNextSnapshot(
                dayLabel = weekendDayName,
                phase = ScheduleDayPhase.WEEKEND,
                statusBadge = "HAFTA SONU",
                currentSlot = null,
                nextSlot = null,
                summaryTitle = "Hafta Sonu Dinlenme",
                summarySubtitle = "Sonraki: ${firstLessonSummaryForDay("PZT")}",
                totalLessonsToday = 0
            )
        }

        val dayLabel = DAY_NAMES[currentDayKey] ?: "Pazartesi"
        val eff = config.effectiveForDay(currentDayKey)
        val todayLessons = allLessons
            .filter { isSameScheduleDay(it.dayOfWeek, currentDayKey) && it.lessonIndex <= eff.dailyLessonCount }
            .sortedBy { it.lessonIndex }

        if (todayLessons.isEmpty()) {
            return ScheduleNowNextSnapshot(
                dayLabel = dayLabel,
                phase = ScheduleDayPhase.NO_LESSONS,
                statusBadge = dayLabel.uppercase(TurkishTextHelper.TR_LOCALE),
                currentSlot = null,
                nextSlot = null,
                summaryTitle = "Bugün için ders tanımlanmamış",
                summarySubtitle = "Haftalık programı düzenlemek için dokunun",
                totalLessonsToday = 0
            )
        }

        val timeline = calculateTimeline(config, todayLessons, currentDayKey)
        val lessonSlots = timeline.filterIsInstance<ScheduleTimelineItem.LessonSlot>()
        val firstSlot = lessonSlots.firstOrNull()
        val lastSlot = lessonSlots.lastOrNull()
        if (firstSlot == null || lastSlot == null) {
            return ScheduleNowNextSnapshot(
                dayLabel = dayLabel,
                phase = ScheduleDayPhase.NO_LESSONS,
                statusBadge = dayLabel.uppercase(TurkishTextHelper.TR_LOCALE),
                currentSlot = null,
                nextSlot = null,
                summaryTitle = "Ders programı bulunamadı",
                summarySubtitle = "Düzenlemek için dokunun",
                totalLessonsToday = 0
            )
        }

        val currentMinutes = cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE)
        val firstStartMin = parseTimeToMinutes(firstSlot.startTime)
        val lastEndMin = parseTimeToMinutes(lastSlot.endTime)

        fun slotToPreview(
            slot: ScheduleTimelineItem.LessonSlot,
            label: String,
            remainingMinutes: Int? = null,
            progress: Float? = null
        ): ScheduleSlotPreview {
            val subject = slot.lesson?.subjectName?.trim()?.ifBlank { null } ?: "${slot.lessonIndex}. Ders"
            val (primaryHex, _) = getColorsForTheme(slot.lesson?.colorTheme)
            return ScheduleSlotPreview(
                label = label,
                title = subject,
                timeRange = "${slot.startTime} - ${slot.endTime}",
                remainingMinutes = remainingMinutes,
                progress = progress,
                accentHex = primaryHex
            )
        }

        // 1. Dersler başlamadan önce
        if (currentMinutes < firstStartMin) {
            val remaining = maxOf(1, firstStartMin - currentMinutes)
            val badge = if (remaining >= 60) {
                val hours = remaining / 60
                val mins = remaining % 60
                if (mins > 0) "$hours SA $mins DK" else "$hours SAAT SONRA"
            } else {
                "$remaining DK SONRA"
            }
            val secondSlot = lessonSlots.getOrNull(1)
            return ScheduleNowNextSnapshot(
                dayLabel = dayLabel,
                phase = ScheduleDayPhase.BEFORE_SCHOOL,
                statusBadge = badge,
                currentSlot = slotToPreview(firstSlot, "İLK DERS • 1. DERS"),
                nextSlot = secondSlot?.let { slotToPreview(it, "SONRAKİ • ${it.lessonIndex}. DERS") },
                totalLessonsToday = eff.dailyLessonCount
            )
        }

        // 2. Gün tamamlandıktan sonra
        if (currentMinutes >= lastEndMin) {
            val nextDayKey = resolveNextSchoolDayKey(currentDayKey)
            return ScheduleNowNextSnapshot(
                dayLabel = dayLabel,
                phase = ScheduleDayPhase.AFTER_SCHOOL,
                statusBadge = "TAMAMLANDI",
                currentSlot = null,
                nextSlot = null,
                summaryTitle = "Bugünkü dersler tamamlandı",
                summarySubtitle = "Sonraki: ${firstLessonSummaryForDay(nextDayKey)}",
                totalLessonsToday = eff.dailyLessonCount
            )
        }

        // 3. Aktif ders / teneffüs / öğle arası
        for (item in timeline) {
            when (item) {
                is ScheduleTimelineItem.LessonSlot -> {
                    val start = parseTimeToMinutes(item.startTime)
                    val end = parseTimeToMinutes(item.endTime)
                    if (currentMinutes in start until end) {
                        val duration = maxOf(1, end - start)
                        val remaining = maxOf(1, end - currentMinutes)
                        val progress = ((currentMinutes - start).coerceIn(0, duration)).toFloat() / duration.toFloat()
                        val nextLessonSlot = lessonSlots.firstOrNull { it.lessonIndex == item.lessonIndex + 1 }
                        return ScheduleNowNextSnapshot(
                            dayLabel = dayLabel,
                            phase = ScheduleDayPhase.IN_LESSON,
                            statusBadge = "CANLI • ${item.lessonIndex}. DERS",
                            currentSlot = slotToPreview(
                                slot = item,
                                label = "ŞİMDİKİ DERS",
                                remainingMinutes = remaining,
                                progress = progress
                            ),
                            nextSlot = nextLessonSlot?.let {
                                slotToPreview(it, "SONRAKİ • ${it.lessonIndex}. DERS")
                            } ?: ScheduleSlotPreview(
                                label = "GÜNÜN SON DERSİ",
                                title = "Dersler Tamamlanıyor",
                                timeRange = "Bitiş ${item.endTime}",
                                accentHex = "#0D9488"
                            ),
                            totalLessonsToday = eff.dailyLessonCount
                        )
                    }
                }
                is ScheduleTimelineItem.RecessSlot -> {
                    val start = parseTimeToMinutes(item.startTime)
                    val end = parseTimeToMinutes(item.endTime)
                    if (currentMinutes in start until end) {
                        val duration = maxOf(1, end - start)
                        val remaining = maxOf(1, end - currentMinutes)
                        val progress = ((currentMinutes - start).coerceIn(0, duration)).toFloat() / duration.toFloat()
                        val nextLessonSlot = lessonSlots.firstOrNull { it.lessonIndex == item.recessIndex + 1 }
                        return ScheduleNowNextSnapshot(
                            dayLabel = dayLabel,
                            phase = ScheduleDayPhase.IN_RECESS,
                            statusBadge = "TENEFFÜS",
                            currentSlot = ScheduleSlotPreview(
                                label = "ŞU AN",
                                title = "Teneffüs Arası",
                                timeRange = "${item.startTime} - ${item.endTime}",
                                remainingMinutes = remaining,
                                progress = progress,
                                accentHex = "#D97706"
                            ),
                            nextSlot = nextLessonSlot?.let {
                                slotToPreview(it, "SONRAKİ • ${it.lessonIndex}. DERS")
                            },
                            totalLessonsToday = eff.dailyLessonCount
                        )
                    }
                }
                is ScheduleTimelineItem.LunchBreakSlot -> {
                    val start = parseTimeToMinutes(item.startTime)
                    val end = parseTimeToMinutes(item.endTime)
                    if (currentMinutes in start until end) {
                        val duration = maxOf(1, end - start)
                        val remaining = maxOf(1, end - currentMinutes)
                        val progress = ((currentMinutes - start).coerceIn(0, duration)).toFloat() / duration.toFloat()
                        val nextLessonSlot = lessonSlots.firstOrNull { it.lessonIndex == item.afterLessonIndex + 1 }
                        return ScheduleNowNextSnapshot(
                            dayLabel = dayLabel,
                            phase = ScheduleDayPhase.IN_LUNCH,
                            statusBadge = "ÖĞLE ARASI",
                            currentSlot = ScheduleSlotPreview(
                                label = "ŞU AN",
                                title = "Öğle Arası",
                                timeRange = "${item.startTime} - ${item.endTime}",
                                remainingMinutes = remaining,
                                progress = progress,
                                accentHex = "#0D9488"
                            ),
                            nextSlot = nextLessonSlot?.let {
                                slotToPreview(it, "SONRAKİ • ${it.lessonIndex}. DERS")
                            },
                            totalLessonsToday = eff.dailyLessonCount
                        )
                    }
                }
            }
        }

        val secondSlot = lessonSlots.getOrNull(1)
        return ScheduleNowNextSnapshot(
            dayLabel = dayLabel,
            phase = ScheduleDayPhase.BEFORE_SCHOOL,
            statusBadge = dayLabel.uppercase(TurkishTextHelper.TR_LOCALE),
            currentSlot = slotToPreview(firstSlot, "1. DERS"),
            nextSlot = secondSlot?.let { slotToPreview(it, "2. DERS") },
            totalLessonsToday = eff.dailyLessonCount
        )
    }
}

enum class ScheduleDayPhase {
    BEFORE_SCHOOL,
    IN_LESSON,
    IN_RECESS,
    IN_LUNCH,
    AFTER_SCHOOL,
    WEEKEND,
    NO_LESSONS
}

data class ScheduleSlotPreview(
    val label: String,
    val title: String,
    val timeRange: String,
    val remainingMinutes: Int? = null,
    val progress: Float? = null,
    val accentHex: String? = null
)

data class ScheduleNowNextSnapshot(
    val dayLabel: String,
    val phase: ScheduleDayPhase,
    val statusBadge: String,
    val currentSlot: ScheduleSlotPreview?,
    val nextSlot: ScheduleSlotPreview?,
    val summaryTitle: String? = null,
    val summarySubtitle: String? = null,
    val totalLessonsToday: Int = 0
)

data class LiveLessonStatus(
    val title: String,
    val subtitle: String,
    val iconType: String,
    val isLive: Boolean,
    val activeLessonIndex: Int? = null,
    val activeRecessIndex: Int? = null,
    val remainingMinutes: Int? = null,
    val activeDayKey: String? = null
)
