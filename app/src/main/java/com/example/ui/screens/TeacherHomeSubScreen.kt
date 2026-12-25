package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Diversity3
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.EventSeat
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Announcement
import com.example.data.model.ChatMessage
import com.example.data.model.ClassRoom
import com.example.data.model.GroupMakerState
import com.example.data.model.MessageStatus
import com.example.data.model.ScheduleConfig
import com.example.data.model.ScheduleLesson
import com.example.data.model.SeatingPlanState
import com.example.data.model.StarCategory
import com.example.data.model.StarRewardRecord
import com.example.data.model.Student
import com.example.data.repository.OpticalExamPersistenceHelper
import com.example.data.repository.StarRewardPersistenceHelper
import com.example.ui.components.ClassroomDutyRotationDialog
import com.example.ui.components.CustomizableTeacherShortcutGrid
import com.example.ui.components.SilenceBarometerDialog
import com.example.ui.components.TeacherHomeHeroCard
import com.example.ui.components.TeacherLiveScheduleCard
import com.example.ui.components.TeacherShortcutItem
import com.example.ui.theme.birizAtmosphericBackground
import com.example.ui.viewmodel.DashboardSubPage
import com.example.util.DailyQuizAnalyticsHelper
import com.example.util.DailyQuizPersistenceHelper
import com.example.util.LibraryPersistenceHelper
import com.example.util.ScheduleHelper
import com.example.util.SilenceBarometerService
import com.example.util.SmartBoardHelper
import com.example.util.TeacherHomeLayoutConfig
import com.example.util.TeacherHomeLayoutHelper
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.UUID

@Composable
fun TeacherHomeSubScreen(
    classRoom: ClassRoom,
    students: List<Student>,
    scheduleConfig: ScheduleConfig,
    scheduleLessons: List<ScheduleLesson>,
    seatingPlanState: SeatingPlanState,
    groupMakerState: GroupMakerState,
    announcements: List<Announcement>,
    chatMessages: List<ChatMessage>,
    isDarkTheme: Boolean,
    connectedBoardSessionCode: String? = null,
    onSelectSubPage: (DashboardSubPage) -> Unit,
    onOpenAddStudentDialog: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val classId = classRoom.id

    var showDutyRotationDialog by remember { mutableStateOf(false) }
    var showSilenceBarometerDialog by remember { mutableStateOf(false) }

    // Özelleştirilebilir Kısayol Düzeni Durumu (Yalnızca cihaz içi tercih — 0 Firestore okuması)
    var layoutConfig by remember(context) {
        mutableStateOf(TeacherHomeLayoutHelper.loadLayoutConfig(context))
    }
    var isEditingShortcuts by remember { mutableStateOf(false) }
    var selectedEditId by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = isEditingShortcuts) {
        isEditingShortcuts = false
        selectedEditId = null
    }

    fun updateLayout(updated: TeacherHomeLayoutConfig) {
        layoutConfig = updated
        TeacherHomeLayoutHelper.saveLayoutConfig(context, updated)
    }

    remember(context) {
        SilenceBarometerService.ensurePreferencesLoaded(context)
        true
    }
    val barometerState by SilenceBarometerService.state.collectAsStateWithLifecycle()

    // Canlı zamanlayıcı: veli çevrimiçi durumu + güncel ders saati akışı
    val nowMillis by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            delay(10_000L)
            value = System.currentTimeMillis()
        }
    }

    // Öğrenci & Veli Özet Metrikleri
    val girlsCount = remember(students) { students.count { it.gender.equals("Kız", ignoreCase = true) } }
    val boysCount = remember(students, girlsCount) { students.size - girlsCount }
    val linkedStudentsCount = remember(students) { students.count { it.isParentLinked } }
    val activeOnlineParentsCount = remember(students, nowMillis) {
        students.count { it.isParentCurrentlyActive(nowMillis) }
    }
    val unreadParentMessagesCount = remember(chatMessages) {
        chatMessages.count { !it.isFromTeacher && it.status != MessageStatus.READ }
    }

    val locationHeader = remember(classRoom.cityName, classRoom.districtName) {
        listOf(classRoom.cityName, classRoom.districtName)
            .filter { it.isNotBlank() }
            .joinToString(" • ")
    }

    // Güncel zamana göre Şimdiki & Sonraki Ders Özeti
    val scheduleTick = nowMillis / 15_000L
    val liveScheduleSnapshot = remember(scheduleConfig, scheduleLessons, scheduleTick) {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        ScheduleHelper.calculateNowAndNextSnapshot(
            config = scheduleConfig,
            allLessons = scheduleLessons,
            cal = cal
        )
    }

    // Yerel önbellekten sıfır-okumalı mikro durum etiketleri (0 Firestore okuması)
    val localBookCount = remember(context, classId) {
        LibraryPersistenceHelper.loadBooks(context, classId).size
    }
    val localExamCount = remember(context, classId) {
        OpticalExamPersistenceHelper.loadExamsLocal(context, classId).size
    }
    val hasActiveQuizToday = remember(context, classId) {
        val todayKey = DailyQuizAnalyticsHelper.todayDateKey()
        DailyQuizAnalyticsHelper.findActiveTodayQuizzes(
            DailyQuizPersistenceHelper.loadQuizzes(context, classId),
            todayKey
        ).isNotEmpty()
    }
    val seatedCount = seatingPlanState.assignments.size
    val groupCount = groupMakerState.groups.size
    val announcementsCount = announcements.size

    // Tüm Kısayol Kataloğu (Yalnızca Simge + Başlık + Sıfır-Okumalı Canlı Mikro Rozet — Uzun basarak özelleştirilebilir)
    val shortcutCatalogById = remember(
        onSelectSubPage,
        unreadParentMessagesCount,
        seatedCount,
        groupCount,
        localBookCount,
        localExamCount,
        hasActiveQuizToday,
        announcementsCount,
        linkedStudentsCount
    ) {
        listOf(
            TeacherShortcutItem(
                id = "seating_plan",
                title = "Oturma Planı",
                icon = Icons.Rounded.EventSeat,
                accentColor = Color(0xFF0D9488),
                testTag = "teacher_bento_seating_plan",
                statusTag = if (seatedCount > 0) "$seatedCount Yer" else null,
                onClick = { onSelectSubPage(DashboardSubPage.OTURMA_PLANI) }
            ),
            TeacherShortcutItem(
                id = "groups",
                title = "Grup Oluştur",
                icon = Icons.Rounded.Diversity3,
                accentColor = Color(0xFFEA580C),
                testTag = "teacher_bento_groups",
                statusTag = if (groupCount > 0) "$groupCount Grup" else null,
                onClick = { onSelectSubPage(DashboardSubPage.GRUP_OLUSTURMA) }
            ),
            TeacherShortcutItem(
                id = "lucky_student",
                title = "Şanslı Öğrenci",
                icon = Icons.Rounded.Casino,
                accentColor = Color(0xFF059669),
                testTag = "teacher_bento_lucky_student",
                onClick = { onSelectSubPage(DashboardSubPage.SANSLI_OGRENCI) }
            ),
            TeacherShortcutItem(
                id = "duty_rotation",
                title = "Sınıf Nöbetçisi",
                icon = Icons.Rounded.WorkspacePremium,
                accentColor = Color(0xFF7C3AED),
                testTag = "teacher_home_duty_rotation_card",
                onClick = { showDutyRotationDialog = true }
            ),
            TeacherShortcutItem(
                id = "stars",
                title = "Yıldızlar Sınıfı",
                icon = Icons.Rounded.Stars,
                accentColor = Color(0xFFD97706),
                testTag = "teacher_bento_stars",
                onClick = { onSelectSubPage(DashboardSubPage.YILDIZLAR_SINIFI) }
            ),
            TeacherShortcutItem(
                id = "library",
                title = "Sınıf Kitaplığı",
                icon = Icons.Rounded.MenuBook,
                accentColor = Color(0xFF4F46E5),
                testTag = "teacher_bento_library",
                statusTag = if (localBookCount > 0) "$localBookCount Kitap" else null,
                onClick = { onSelectSubPage(DashboardSubPage.KITAPLIK_LISTE) }
            ),
            TeacherShortcutItem(
                id = "daily_quiz",
                title = "Günün Soruları",
                icon = Icons.Rounded.Quiz,
                accentColor = Color(0xFF2563EB),
                testTag = "teacher_home_daily_quiz_card",
                statusTag = if (hasActiveQuizToday) "Bugün Aktif" else null,
                onClick = { onSelectSubPage(DashboardSubPage.GUNUN_SORULARI) }
            ),
            TeacherShortcutItem(
                id = "optical_exam",
                title = "Optik Sınav",
                icon = Icons.Rounded.DocumentScanner,
                accentColor = Color(0xFF0891B2),
                testTag = "teacher_home_optical_exam_card",
                statusTag = if (localExamCount > 0) "$localExamCount Sınav" else null,
                onClick = { onSelectSubPage(DashboardSubPage.ASISTAN_OPTIK) }
            ),
            TeacherShortcutItem(
                id = "tournaments",
                title = "Turnuvalar",
                icon = Icons.Rounded.EmojiEvents,
                accentColor = Color(0xFFE11D48),
                testTag = "teacher_bento_tournaments",
                onClick = { onSelectSubPage(DashboardSubPage.TURNUVA_DEVAM_EDENLER) }
            ),
            TeacherShortcutItem(
                id = "gift_event",
                title = "Sürpriz Hediye",
                icon = Icons.Rounded.CardGiftcard,
                accentColor = Color(0xFFD97706),
                testTag = "teacher_home_gift_event_card",
                onClick = { onSelectSubPage(DashboardSubPage.SURPRIZ_HEDIYE) }
            ),
            TeacherShortcutItem(
                id = "announcements",
                title = "Duyurular",
                icon = Icons.Rounded.Campaign,
                accentColor = Color(0xFF0284C7),
                testTag = "teacher_home_announcements_card",
                statusTag = if (announcementsCount > 0) "$announcementsCount Duyuru" else null,
                onClick = { onSelectSubPage(DashboardSubPage.ILETISIM_DUYURULAR) }
            ),
            TeacherShortcutItem(
                id = "parent_messages",
                title = "Veli Mesajları",
                icon = Icons.Rounded.Forum,
                accentColor = Color(0xFFDB2777),
                testTag = "teacher_home_communication_card",
                badgeCount = unreadParentMessagesCount,
                statusTag = if (unreadParentMessagesCount == 0 && linkedStudentsCount > 0) "$linkedStudentsCount Veli" else null,
                onClick = { onSelectSubPage(DashboardSubPage.ILETISIM_MESAJLAR) }
            )
        ).associateBy { it.id }
    }

    val visibleShortcuts = remember(layoutConfig, shortcutCatalogById) {
        layoutConfig.orderedIds
            .filter { it !in layoutConfig.hiddenIds }
            .mapNotNull { shortcutCatalogById[it] }
    }
    val hiddenShortcuts = remember(layoutConfig, shortcutCatalogById) {
        layoutConfig.orderedIds
            .filter { it in layoutConfig.hiddenIds }
            .mapNotNull { shortcutCatalogById[it] }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .birizAtmosphericBackground(isDarkTheme)
    ) {
        val isCompactPhone = maxWidth < 520.dp
        val shortcutColumns = when {
            maxWidth >= 680.dp -> 6
            maxWidth >= 520.dp -> 4
            else -> layoutConfig.compactColumns
        }

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 820.dp)
                    .padding(horizontal = 12.dp),
                contentPadding = PaddingValues(top = 10.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Yönetici Sınıf Hero Kartı (+ Akıllı Zamanlayıcı & Sessizlik Sayacı Simgeleri)
                item(key = "hero_card") {
                    TeacherHomeHeroCard(
                        gradeLabel = "${classRoom.gradeLevel}/${classRoom.section}",
                        locationHeader = locationHeader,
                        schoolName = classRoom.schoolName,
                        totalStudents = students.size,
                        girlsCount = girlsCount,
                        boysCount = boysCount,
                        linkedStudentsCount = linkedStudentsCount,
                        activeOnlineParentsCount = activeOnlineParentsCount,
                        unreadParentMessagesCount = unreadParentMessagesCount,
                        announcementsCount = announcements.size,
                        isBarometerListening = barometerState.isListening,
                        isDarkTheme = isDarkTheme,
                        onOpenClassList = { onSelectSubPage(DashboardSubPage.SINIF_LISTESI) },
                        onOpenAddStudent = onOpenAddStudentDialog,
                        onOpenCommunication = {
                            if (unreadParentMessagesCount > 0) {
                                onSelectSubPage(DashboardSubPage.ILETISIM_MESAJLAR)
                            } else {
                                onSelectSubPage(DashboardSubPage.ILETISIM_DUYURULAR)
                            }
                        },
                        onOpenTimer = { onSelectSubPage(DashboardSubPage.ZAMANLAYICI) },
                        onOpenSilenceBarometer = { showSilenceBarometerDialog = true }
                    )
                }

                // 2. Canlı "Şimdiki & Sonraki Ders" Kompakt Program Şeridi
                item(key = "live_schedule_card") {
                    TeacherLiveScheduleCard(
                        snapshot = liveScheduleSnapshot,
                        isDarkTheme = isDarkTheme,
                        onClick = { onSelectSubPage(DashboardSubPage.DERS_PROGRAMI) }
                    )
                }

                // 3. Uzun Basınca Özelleştirilebilen Kısayol Izgarası (Sürükle-Bırak, Yer Değiştir, Gizle/Göster, 2'li/3'lü)
                item(key = "customizable_shortcuts_grid") {
                    CustomizableTeacherShortcutGrid(
                        visibleItems = visibleShortcuts,
                        hiddenItems = hiddenShortcuts,
                        columns = shortcutColumns,
                        compactColumnsPreference = layoutConfig.compactColumns,
                        showDensityToggle = isCompactPhone,
                        isEditMode = isEditingShortcuts,
                        selectedEditId = selectedEditId,
                        isDarkTheme = isDarkTheme,
                        onEnterEditMode = { initialId ->
                            isEditingShortcuts = true
                            selectedEditId = initialId
                        },
                        onExitEditMode = {
                            isEditingShortcuts = false
                            selectedEditId = null
                        },
                        onSelectEditTile = { tappedId ->
                            val currentSelected = selectedEditId
                            when {
                                currentSelected == null -> {
                                    selectedEditId = tappedId
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                currentSelected == tappedId -> {
                                    selectedEditId = null
                                }
                                else -> {
                                    val swapped = TeacherHomeLayoutHelper.swapItems(
                                        order = layoutConfig.orderedIds,
                                        firstId = currentSelected,
                                        secondId = tappedId
                                    )
                                    updateLayout(layoutConfig.copy(orderedIds = swapped))
                                    selectedEditId = null
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        },
                        onFocusTileForDrag = { draggedId ->
                            selectedEditId = draggedId
                        },
                        onMoveItem = { fromId, toId ->
                            val moved = TeacherHomeLayoutHelper.moveItem(
                                order = layoutConfig.orderedIds,
                                fromId = fromId,
                                toId = toId
                            )
                            if (moved != layoutConfig.orderedIds) {
                                updateLayout(layoutConfig.copy(orderedIds = moved))
                            }
                        },
                        onShiftSelected = { delta ->
                            val targetId = selectedEditId ?: return@CustomizableTeacherShortcutGrid
                            val shifted = TeacherHomeLayoutHelper.shiftVisibleItem(
                                config = layoutConfig,
                                itemId = targetId,
                                delta = delta
                            )
                            if (shifted != layoutConfig) {
                                updateLayout(shifted)
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        },
                        onToggleHideItem = { itemId ->
                            val updated = TeacherHomeLayoutHelper.toggleHidden(layoutConfig, itemId)
                            if (updated != layoutConfig) {
                                updateLayout(updated)
                                if (selectedEditId == itemId && itemId in updated.hiddenIds) {
                                    selectedEditId = null
                                }
                            }
                        },
                        onChangeCompactColumns = { newCols ->
                            if (layoutConfig.compactColumns != newCols) {
                                updateLayout(layoutConfig.copy(compactColumns = newCols))
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        },
                        onResetLayout = {
                            layoutConfig = TeacherHomeLayoutHelper.resetLayoutConfig(context)
                            selectedEditId = null
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            Toast.makeText(context, "Kısayol düzeni varsayılana sıfırlandı.", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }
    }

    if (showDutyRotationDialog) {
        ClassroomDutyRotationDialog(
            classRoom = classRoom,
            students = students,
            isDarkTheme = isDarkTheme,
            isSmartBoardConnected = !connectedBoardSessionCode.isNullOrBlank(),
            onDutyStateChanged = {
                SmartBoardHelper.triggerDeltaRefresh(context, classId, students)
            },
            onDismiss = { showDutyRotationDialog = false }
        )
    }

    if (showSilenceBarometerDialog) {
        SilenceBarometerDialog(
            classRoom = classRoom,
            students = students,
            isDarkTheme = isDarkTheme,
            connectedBoardSessionCode = connectedBoardSessionCode,
            onAwardWholeClassResponsibilityStar = { calmMinutes, rewardStars, selectedStudents ->
                if (selectedStudents.isNotEmpty()) {
                    val safeStars = rewardStars.coerceIn(1, 50)
                    val sorumluluk = StarCategory.findById("sorumluluk")
                    val now = System.currentTimeMillis()
                    val records = selectedStudents.map { student ->
                        StarRewardRecord(
                            id = "star_silence_${UUID.randomUUID().toString().take(8)}",
                            classId = classId,
                            studentId = student.id,
                            studentName = student.fullName,
                            studentNumber = student.studentNumber,
                            categoryId = sorumluluk.id,
                            categoryName = sorumluluk.name,
                            starCount = safeStars,
                            note = "Sessizlik Barometresi ($calmMinutes dk odaklanma • +$safeStars ⭐)",
                            timestamp = now
                        )
                    }
                    StarRewardPersistenceHelper.addStarRecords(context, classId, records)
                    SmartBoardHelper.triggerDeltaRefresh(context, classId, students)
                    val msg = if (selectedStudents.size == students.size) {
                        "Tüm sınıfa (${selectedStudents.size} öğrenci) +$safeStars Sorumluluk Yıldızı verildi."
                    } else {
                        "Seçilen ${selectedStudents.size} / ${students.size} öğrenciye +$safeStars Sorumluluk Yıldızı verildi."
                    }
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                }
            },
            onDismiss = { showSilenceBarometerDialog = false }
        )
    }
}
