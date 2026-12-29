package com.example.data.model

/**
 * BİRİZ Kullanıcı Rolleri:
 * - UYE: Sisteme giriş yapmış ancak henüz rol seçmemiş varsayılan kullanıcı
 * - TEACHER: Sınıf kurmuş veya kurmakta olan yetkili sınıf öğretmeni
 * - PARENT: Veli rolü (Şu an kilitli / yakında aktif)
 */
enum class UserRole(val code: String, val displayName: String, val description: String) {
    MEMBER("UYE", "Üye", "Henüz bir rol seçilmemiş başlangıç hesabı"),
    TEACHER("OGRETMEN", "Öğretmen", "Sınıf yöneticisi, ödev ve veli iletişim koordinatörü"),
    PARENT("VELI", "Veli", "Öğrenci gelişim takibi ve öğretmen iletişimi");

    companion object {
        fun fromCode(code: String): UserRole {
            val trimmed = code.trim()
            return entries.firstOrNull {
                it.code.equals(trimmed, ignoreCase = true) || it.name.equals(trimmed, ignoreCase = true)
            } ?: MEMBER
        }
    }
}

data class City(
    val id: String, // Plaka kodu, örn: "58"
    val name: String, // İl adı, örn: "Sivas"
    val districts: List<String>
) {
    val plateCode: String get() = id
}

data class School(
    val id: String,
    val name: String, // Her zaman Türkçe BÜYÜK HARFLERLE saklanır
    val cityName: String,
    val districtName: String,
    val cityId: String = "",
    val isCustomAdded: Boolean = false
)

data class ClassRoom(
    val id: String,
    val cityName: String,
    val districtName: String,
    val schoolName: String,
    val gradeLevel: Int, // 1, 2, 3, 4
    val section: String, // "A" .. "Z"
    val teacherId: String = "",
    val teacherName: String,
    val teacherEmail: String = "",
    val inviteCode: String = "",
    val studentCount: Int = 0,
    val isOccupied: Boolean = true,
    val teacherIsOnline: Boolean = false,
    val teacherLastActiveMillis: Long? = null,
    val parentNotificationDeferral: com.example.util.ParentNotificationDeferralConfig = com.example.util.ParentNotificationDeferralConfig()
) {
    /**
     * Öğretmenin şu an sistemde gerçekten bağlı olup olmadığını döndürür.
     * Canlı WebSocket aktifken anlık (~0-1 sn) güncellenir; yedek Firestore modunda
     * 5 dakikalık (300 sn) kalp atışı + 1 dk tolerans (360 sn) penceresini ve arka plan çıkışını kullanır.
     */
    fun isTeacherCurrentlyActive(nowMillis: Long = System.currentTimeMillis()): Boolean {
        return teacherIsOnline &&
            teacherLastActiveMillis != null &&
            (nowMillis - teacherLastActiveMillis) in -60_000L..PRESENCE_ACTIVE_WINDOW_MS
    }
}

const val PRESENCE_FALLBACK_HEARTBEAT_INTERVAL_MS: Long = 300_000L
const val PRESENCE_ONLINE_WRITE_COOLDOWN_MS: Long = 270_000L
const val PRESENCE_ACTIVE_WINDOW_MS: Long = 360_000L
const val PRESENCE_BACKGROUND_OFFLINE_DEBOUNCE_MS: Long = 10_000L

data class LinkedParentAccount(
    val email: String,
    val name: String,
    val phone: String = "",
    val relationship: String = "Veli", // "Anne", "Baba", "Veli"
    val linkedAt: String = "Bağlandı",
    val lastLoginAt: String? = null,
    val isOnline: Boolean = false,
    val lastActiveMillis: Long? = null,
    val appVersionName: String? = null,
    val appVersionCode: Int = 0
) {
    fun isCurrentlyActive(nowMillis: Long = System.currentTimeMillis()): Boolean {
        return isOnline &&
            lastActiveMillis != null &&
            (nowMillis - lastActiveMillis) in -60_000L..PRESENCE_ACTIVE_WINDOW_MS
    }
}

data class Student(
    val id: String,
    val studentNumber: String,
    val fullName: String, // Her zaman Türkçe BÜYÜK HARFLERLE
    val gender: String, // "KIZ" veya "ERKEK"
    val parentInviteCode: String = "",
    val isPriority: Boolean = false, // Ön sıra önceliği (gözlük, dikkat, işitme, boy)
    val isFixed: Boolean = false,    // Sıraya sabitlenmiş mi?
    val createdAt: Long = System.currentTimeMillis(),
    val parentName: String? = null,
    val parentEmail: String? = null,
    val parentPhone: String? = null,
    val parentLinkedAt: String? = null,
    val parentLastLoginAt: String? = null,
    val parentIsOnline: Boolean = false,
    val parentLastActiveMillis: Long? = null,
    val parentAppVersionName: String? = null,
    val parentAppVersionCode: Int = 0,
    val linkedParents: List<LinkedParentAccount> = emptyList()
) {
    val allLinkedParents: List<LinkedParentAccount> get() {
        val list = linkedParents.toMutableList()
        val hasParentInfo = !parentEmail.isNullOrBlank() || !parentName.isNullOrBlank()
        if (hasParentInfo && (parentEmail.isNullOrBlank() || list.none { it.email.equals(parentEmail, ignoreCase = true) })) {
            list.add(
                0,
                LinkedParentAccount(
                    email = parentEmail ?: "veli@biriz.app",
                    name = parentName ?: "Öğrenci Velisi",
                    phone = parentPhone.orEmpty(),
                    linkedAt = parentLinkedAt ?: "Bağlandı",
                    lastLoginAt = parentLastLoginAt,
                    isOnline = parentIsOnline,
                    lastActiveMillis = parentLastActiveMillis,
                    appVersionName = parentAppVersionName,
                    appVersionCode = parentAppVersionCode
                )
            )
        }
        return list
    }

    val isParentLinked: Boolean get() = allLinkedParents.isNotEmpty()

    /**
     * Bağlı velinin en güncel kaydedilmiş uygulama sürümünü (versionName, versionCode) döndürür.
     */
    fun resolvedParentAppVersion(): Pair<String, Int>? {
        val candidates = buildList {
            val topName = parentAppVersionName?.trim().orEmpty()
            if (topName.isNotBlank() && parentAppVersionCode > 0) {
                add(topName to parentAppVersionCode)
            }
            allLinkedParents.forEach { p ->
                val pName = p.appVersionName?.trim().orEmpty()
                if (pName.isNotBlank() && p.appVersionCode > 0) {
                    add(pName to p.appVersionCode)
                }
            }
        }
        return candidates.maxByOrNull { it.second }
    }

    /**
     * Velinin şu an sistemde gerçekten aktif olup olmadığını döndürür.
     * Canlı WebSocket aktifken anlık güncellenir; yedek Firestore modunda 5 dakikalık (300 sn)
     * kalp atışı + 1 dk tolerans (360 sn) penceresini ve arka plan çıkışını kullanır.
     */
    fun isParentCurrentlyActive(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!isParentLinked) return false
        val anyLinkedActive = allLinkedParents.any { it.isCurrentlyActive(nowMillis) }
        if (anyLinkedActive) return true
        val primary = allLinkedParents.firstOrNull()
        val onlineFlag = if (!parentIsOnline) false else (primary?.isOnline ?: parentIsOnline)
        val activeTs = parentLastActiveMillis ?: primary?.lastActiveMillis
        return onlineFlag && activeTs != null && (nowMillis - activeTs) in -60_000L..PRESENCE_ACTIVE_WINDOW_MS
    }

    /**
     * Belirli bir veli hesabının anlık olarak bağlı olup olmadığını döndürür.
     */
    fun isParentAccountCurrentlyActive(
        parentEmail: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (!isParentLinked) return false
        val cleanEmail = parentEmail.trim()
        val matched = if (cleanEmail.isNotBlank()) {
            allLinkedParents.firstOrNull { it.email.trim().equals(cleanEmail, ignoreCase = true) }
        } else null
        if (matched != null) {
            if (matched.isCurrentlyActive(nowMillis)) return true
            if (allLinkedParents.size <= 1 && parentIsOnline && parentLastActiveMillis != null) {
                return (nowMillis - parentLastActiveMillis) in -60_000L..PRESENCE_ACTIVE_WINDOW_MS
            }
            return false
        }
        return isParentCurrentlyActive(nowMillis)
    }

    /**
     * Velinin gerçek son giriş / son aktiflik tarih ve saatini döndürür (sanal veri üretmez).
     */
    fun resolvedParentLastLoginDisplay(): String {
        val primary = allLinkedParents.firstOrNull()
        val activeTs = parentLastActiveMillis ?: primary?.lastActiveMillis
        if (activeTs != null && activeTs > 0L) {
            return java.text.SimpleDateFormat("dd MMMM yyyy, HH:mm", java.util.Locale("tr"))
                .format(java.util.Date(activeTs))
        }
        val rawLogin = parentLastLoginAt ?: primary?.lastLoginAt
        if (!rawLogin.isNullOrBlank()) return rawLogin
        val rawLinked = primary?.linkedAt ?: parentLinkedAt
        if (!rawLinked.isNullOrBlank()) return rawLinked
        return "Henüz giriş kaydı yok"
    }
}

data class BranchStatus(
    val section: String,
    val isOccupied: Boolean,
    val assignedTeacherName: String? = null,
    val assignedTeacherEmail: String? = null
)

/**
 * Belirli bir güne özel ders programı zamanlama geçersiz kılma (override) ayarları.
 * Null bırakılan alanlar genel haftalık ScheduleConfig değerlerini devralır.
 */
data class DayScheduleOverride(
    val dailyLessonCount: Int? = null,
    val firstLessonStartTime: String? = null,
    val lessonDurationMinutes: Int? = null,
    val recessDurations: List<Int>? = null,
    val isLunchBreakActive: Boolean? = null,
    val lunchAfterLessonIndex: Int? = null,
    val lunchDurationMinutes: Int? = null
) {
    fun hasAnyCustomSetting(): Boolean {
        return dailyLessonCount != null ||
            firstLessonStartTime != null ||
            lessonDurationMinutes != null ||
            recessDurations != null ||
            isLunchBreakActive != null ||
            lunchAfterLessonIndex != null ||
            lunchDurationMinutes != null
    }
}

/**
 * Esnek Ders Programı Zaman ve Ders Ayarları
 */
data class ScheduleConfig(
    val dailyLessonCount: Int = 6, // 1..10
    val firstLessonStartTime: String = "08:30",
    val lessonDurationMinutes: Int = 40,
    val recessDurations: List<Int> = listOf(15, 15, 10, 15, 15), // Her teneffüs için ayrı esnek süre
    val isLunchBreakActive: Boolean = true,
    val lunchAfterLessonIndex: Int = 4, // Kaçıncı dersten sonra öğle arası (Örn: 4. veya 3. ders)
    val lunchDurationMinutes: Int = 50,
    val isConfigured: Boolean = true,
    val dayOverrides: Map<String, DayScheduleOverride> = emptyMap() // Örn: "CUM" -> DayScheduleOverride(lunchDurationMinutes = 65)
) {
    /**
     * Verilen gün anahtarı ("PZT", "SAL", "ÇAR", "PER", "CUM") için etkin (birleştirilmiş) konfigürasyonu döndürür.
     */
    fun effectiveForDay(dayKey: String?): ScheduleConfig {
        if (dayKey.isNullOrBlank() || dayOverrides.isEmpty()) return this
        val normalizedKey = dayKey.trim().uppercase(java.util.Locale("tr", "TR")).let {
            if (it == "CAR") "ÇAR" else it
        }
        val override = dayOverrides[normalizedKey]
            ?: (if (normalizedKey == "ÇAR") dayOverrides["CAR"] else null)
            ?: return this
        if (!override.hasAnyCustomSetting()) return this

        val effCount = (override.dailyLessonCount ?: dailyLessonCount).coerceIn(1, 10)
        val effRecesses = (override.recessDurations ?: recessDurations).let { base ->
            val needed = maxOf(0, effCount - 1)
            val list = base.toMutableList()
            while (list.size < needed) list.add(15)
            list.take(needed)
        }
        val effLunchActive = override.isLunchBreakActive ?: isLunchBreakActive
        val effLunchAfter = (override.lunchAfterLessonIndex ?: lunchAfterLessonIndex).coerceIn(1, maxOf(1, effCount - 1))
        val effLunchDur = (override.lunchDurationMinutes ?: lunchDurationMinutes).coerceIn(5, 180)

        return ScheduleConfig(
            dailyLessonCount = effCount,
            firstLessonStartTime = override.firstLessonStartTime ?: firstLessonStartTime,
            lessonDurationMinutes = (override.lessonDurationMinutes ?: lessonDurationMinutes).coerceIn(15, 90),
            recessDurations = effRecesses,
            isLunchBreakActive = effLunchActive,
            lunchAfterLessonIndex = effLunchAfter,
            lunchDurationMinutes = effLunchDur,
            isConfigured = isConfigured,
            dayOverrides = emptyMap()
        )
    }

    fun getOverrideForDay(dayKey: String?): DayScheduleOverride? {
        if (dayKey.isNullOrBlank() || dayOverrides.isEmpty()) return null
        val normalizedKey = dayKey.trim().uppercase(java.util.Locale("tr", "TR")).let {
            if (it == "CAR") "ÇAR" else it
        }
        return dayOverrides[normalizedKey]
            ?: (if (normalizedKey == "ÇAR") dayOverrides["CAR"] else null)
    }

    fun hasOverrideForDay(dayKey: String?): Boolean {
        return getOverrideForDay(dayKey)?.hasAnyCustomSetting() == true
    }
}

/**
 * Haftalık Ders Programındaki Tekil Ders Kaydı
 */
data class ScheduleLesson(
    val dayOfWeek: String, // "PZT", "SAL", "ÇAR", "PER", "CUM"
    val lessonIndex: Int, // 1..dailyLessonCount
    val subjectName: String,
    val topicOrNotes: String = "",
    val teacherName: String = "",
    val colorTheme: String = "NAVY" // "NAVY", "AMBER", "TURQUOISE", "PURPLE"
)

sealed class ScheduleTimelineItem {
    data class LessonSlot(
        val lessonIndex: Int,
        val startTime: String,
        val endTime: String,
        val lesson: ScheduleLesson?
    ) : ScheduleTimelineItem()

    data class RecessSlot(
        val recessIndex: Int,
        val startTime: String,
        val endTime: String,
        val durationMinutes: Int
    ) : ScheduleTimelineItem()

    data class LunchBreakSlot(
        val afterLessonIndex: Int,
        val startTime: String,
        val endTime: String,
        val durationMinutes: Int
    ) : ScheduleTimelineItem()
}

/**
 * Sıra Düzeni ve Oturma Planı Konfigürasyonu
 */
enum class WindowPosition(val title: String) {
    LEFT("Sol Cephe"),
    RIGHT("Sağ Cephe"),
    BACK("Arka Cephe"),
    NONE("Penceresiz")
}

enum class DoorPosition(val title: String, val facade: String, val positionOnFacade: String) {
    SOL_ON("Sol Cephe - Ön", "Sol", "Ön"),
    SOL_ARKA("Sol Cephe - Arka", "Sol", "Arka"),
    SAG_ON("Sağ Cephe - Ön", "Sağ", "Ön"),
    SAG_ARKA("Sağ Cephe - Arka", "Sağ", "Arka"),
    ON_SOL("Ön Cephe - Sol", "Ön", "Sol"),
    ON_SAG("Ön Cephe - Sağ", "Ön", "Sağ"),
    ARKA_SOL("Arka Cephe - Sol", "Arka", "Sol"),
    ARKA_SAG("Arka Cephe - Sağ", "Arka", "Sağ"),
    NONE("Kapısız", "Yok", "Yok");

    companion object {
        val LEFT get() = SOL_ARKA
        val RIGHT get() = SAG_ON
    }
}

enum class DeskPosition(val title: String) {
    LEFT("Sol Ön"),
    CENTER("Orta Ön"),
    RIGHT("Sağ Ön")
}

enum class SeatingPlacementMode(val title: String, val description: String) {
    PLANNED("Planlı Yerleştirme", "Açılan pencerede gerekli ayarlar yapılarak yerleştirme yapılır."),
    RANDOM("Rastgele Dağıt", "Tüm Öğrenciler rastgele dağıtılır."),
    GENDER_BALANCED("Kız-Erkek Dengeli", "Kız ve erkek öğrencileri sıralara dengeli ve yan yana yerleştirir"),
    ALPHABETICAL("İsme Göre", "Öğrencileri ad ve soyadlarına göre alfabetik sırayla yerleştirir"),
    NUMBER_ORDER("Numaraya Göre", "Öğrencileri okul numarası sırasına göre yerleştirir"),
    ROTATE_FRONT_TO_BACK("Önden Arkaya Kaydır", "Sıralar 1 kademe arkaya kayar, en arkadaki öğrenciler en öne geçer."),
    ROTATE_GROUPS_SHIFT("Grupları Yana Kaydır", "Gruplar sırayla yana kayar (Sol → Orta → Sağ), tahta görme açısı eşitlenir."),
    MANUAL("Elle Yerleştirme", "Öğrenciler tek tek öğretmenin tercihine göre yerleştirilir."),
    PRIORITY_FRONT("Önceliklileri Öne Al", "Gözlük, dikkat veya işitme önceliği olan öğrencileri en ön sıralara yerleştirir")
}

data class PlannedSeatingRules(
    val genderMixed: Boolean = true,      // Kız / Erkek karışık otursun
    val differentGroup: Boolean = true,   // Her öğrenci farklı gruba yerleştirilsin
    val differentRow: Boolean = true,     // Her öğrenci farklı sıraya yerleştirilsin
    val differentNeighbor: Boolean = true, // Her öğrenci farklı kişi ile otursun
    val incompatiblePairs: List<Pair<String, String>> = emptyList() // Yan yana / aynı sıraya oturmaması gereken öğrenci çiftleri
)

data class FixedStudentPlacement(
    val studentId: String,
    val groupIndex: Int,
    val rowIndex: Int,
    val seatIndex: Int
) {
    val seatId: String get() = "g$groupIndex-r$rowIndex-s$seatIndex"
}

data class ArchivedSeatingPlan(
    val id: String = java.util.UUID.randomUUID().toString(),
    val name: String,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val planState: SeatingPlanState
)

data class SeatingConfig(
    val groupCount: Int = 3, // Kolon / Grup sayısı (Varsayılan 3)
    val peoplePerRow: Int = 2, // Sıra başına oturan öğrenci sayısı (1: Tekli, 2: İkili, 3: Üçlü, 4: Dörtlü)
    val rowsPerGroup: List<Int> = listOf(5, 5, 5), // Her grubun satır/sıra sayısı
    val windowPosition: WindowPosition = WindowPosition.LEFT,
    val doorPosition: DoorPosition = DoorPosition.SAG_ON,
    val deskPosition: DeskPosition = DeskPosition.LEFT
) {
    val totalSeats: Int
        get() = rowsPerGroup.take(groupCount).sum() * peoplePerRow
}

data class SeatingPlanState(
    val config: SeatingConfig = SeatingConfig(),
    // Map of seatId ("g{group}-r{row}-s{seat}") -> studentId
    val assignments: Map<String, String> = emptyMap(),
    // Sabitlenmiş öğrenci kimlikleri (otomatik dağıtımlarda yeri değişmez)
    val pinnedStudents: Set<String> = emptySet(),
    // Öncelikli öğrenci kimlikleri (gözlük, dikkat, işitme vb.)
    val priorityStudents: Set<String> = emptySet(),
    // Aktif Planın Adı (Ekranda gösterilir, yazdırılan PDF krokisinde yer almaz)
    val activePlanName: String = "Varsayılan Plan"
)

/**
 * Akıllı Grup Oluşturucu (Team & Group Maker) Veri Modelleri
 */
enum class GroupColorTheme(
    val id: String,
    val title: String,
    val primaryHex: String,
    val bgHex: String,
    val borderHex: String,
    val badgeHex: String
) {
    INDIGO("indigo", "İndigo", "#4F46E5", "#EEF2FF", "#C7D2FE", "#3730A3"),
    EMERALD("emerald", "Zümrüt", "#10B981", "#ECFDF5", "#A7F3D0", "#065F46"),
    SKY("sky", "Gökyüzü", "#0284C7", "#E0F2FE", "#BAE6FD", "#075985"),
    PURPLE("purple", "Mor", "#9333EA", "#FAF5FF", "#E9D5FF", "#6B21A8"),
    AMBER("amber", "Kehribar", "#D97706", "#FFFBEB", "#FDE68A", "#92400E"),
    ROSE("rose", "Gül", "#E11D48", "#FFF1F2", "#FECDD3", "#9F1239"),
    TEAL("teal", "Turkuaz", "#0D9488", "#F0FDFA", "#99F6E4", "#115E59"),
    ORANGE("orange", "Turuncu", "#EA580C", "#FFF7ED", "#FED7AA", "#9A3412");

    companion object {
        fun fromId(id: String): GroupColorTheme = values().firstOrNull { it.id.equals(id, ignoreCase = true) } ?: INDIGO
    }
}

enum class GroupDistributionMode(val title: String, val description: String) {
    BY_GROUP_COUNT("Grup Sayısına Göre", "Toplam grup sayısını belirlersiniz, öğrenciler eşit bölünür."),
    BY_STUDENTS_PER_GROUP("Kişi Sayısına Göre", "Her grupta kaç öğrenci olacağını belirlersiniz, grup adedi hesaplanır.")
}

data class GroupDistributionConfig(
    val mode: GroupDistributionMode = GroupDistributionMode.BY_GROUP_COUNT,
    val targetGroupCount: Int = 4,
    val targetStudentsPerGroup: Int = 5,
    val balanceGender: Boolean = true,
    val excludedStudentIds: Set<String> = emptySet()
)

data class GroupTeam(
    val id: String,
    val name: String,
    val colorTheme: GroupColorTheme = GroupColorTheme.INDIGO,
    val studentIds: List<String> = emptyList(),
    val leaderStudentId: String? = null
)

data class GroupMakerState(
    val groups: List<GroupTeam> = emptyList(),
    val unassignedStudentIds: List<String> = emptyList(),
    val config: GroupDistributionConfig = GroupDistributionConfig(),
    val isPresenterMode: Boolean = false,
    val isWizardOpen: Boolean = false,
    val activeSwapStudentId: String? = null
)

/**
 * Akıllı Sınıf Kitaplığı & Okuma Takip Modelleri
 */
data class ActiveAssignment(
    val studentId: String,
    val studentName: String,
    val assignmentDate: Long = System.currentTimeMillis()
)

data class Book(
    val id: String,
    val registrationNo: Int, // Demirbaş / Sıra No (Otomatik 1, 2, 3...)
    val name: String,        // Kitap Adı (Benzersiz)
    val author: String = "",
    val pageCount: Int = 0,
    val status: String = "Rafta", // "Rafta" veya "Okunuyor"
    val activeAssignments: List<ActiveAssignment> = emptyList(),
    val currentStudentId: String? = null,
    val currentStudentName: String? = null,
    val assignmentDate: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class ReadingRecord(
    val id: String,
    val bookId: String,
    val bookName: String,
    val pageCount: Int = 0,
    val studentId: String,
    val studentName: String,
    val studentNumber: String = "",
    val startDate: Long,
    val endDate: Long,
    val earnedStars: Int = 1, // Kitap Kurdu Yıldızı
    val teacherUid: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

data class StudentReadingSummary(
    val studentId: String,
    val totalBooksRead: Int = 0,
    val totalPagesRead: Int = 0,
    val totalReadingStars: Int = 0,
    val readBookIdCounts: Map<String, Int> = emptyMap(),
    val readBookNameCounts: Map<String, Int> = emptyMap(),
    val recentRecords: List<ReadingRecord> = emptyList(),
    val updatedAt: Long = 0L,
    val initializedByTeacher: Boolean = false
)

enum class LibraryRequestType {
    START_BOOK,
    FINISH_BOOK
}

enum class LibraryRequestStatus {
    PENDING,
    APPROVED,
    REJECTED
}

data class LibraryBookRequest(
    val id: String,
    val classId: String,
    val studentId: String,
    val studentName: String,
    val studentNumber: String = "",
    val parentEmail: String = "",
    val parentName: String = "",
    val requestType: LibraryRequestType = LibraryRequestType.START_BOOK,
    val status: LibraryRequestStatus = LibraryRequestStatus.PENDING,
    val existingBookId: String? = null,
    val bookName: String,
    val author: String = "",
    val pageCount: Int = 0,
    val startDate: Long = 0L,
    val endDate: Long? = null,
    val earnedStarsPreview: Int = 0,
    val rejectionReason: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val reviewedAt: Long? = null,
    val reviewedByTeacherUid: String = ""
)


