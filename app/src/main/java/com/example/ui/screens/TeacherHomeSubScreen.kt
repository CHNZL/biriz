package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.platform.LocalContext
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
import com.example.data.repository.StarRewardPersistenceHelper
import com.example.ui.components.ClassroomDutyRotationDialog
import com.example.ui.components.SilenceBarometerDialog
import com.example.ui.components.TeacherHomeHeroCard
import com.example.ui.components.TeacherLiveScheduleCard
import com.example.ui.components.TeacherShortcutGridSection
import com.example.ui.components.TeacherShortcutItem
import com.example.ui.viewmodel.DashboardSubPage
import com.example.util.ScheduleHelper
import com.example.util.SilenceBarometerService
import com.example.util.SmartBoardHelper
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
    val classId = classRoom.id

    var showDutyRotationDialog by remember { mutableStateOf(false) }
    var showSilenceBarometerDialog by remember { mutableStateOf(false) }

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

    // Öğrenci & Veli Özet Metrikleri (ek Firestore okuması açmaz)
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

    // Kısayol Grupları: Yalnızca Simge + Başlık (Sade & Hızlı Erişim)
    val classroomTools = remember(onSelectSubPage) {
        listOf(
            TeacherShortcutItem(
                title = "Oturma Planı",
                icon = Icons.Rounded.EventSeat,
                accentColor = Color(0xFF0D9488),
                testTag = "teacher_bento_seating_plan",
                onClick = { onSelectSubPage(DashboardSubPage.OTURMA_PLANI) }
            ),
            TeacherShortcutItem(
                title = "Grup Oluştur",
                icon = Icons.Rounded.Diversity3,
                accentColor = Color(0xFFEA580C),
                testTag = "teacher_bento_groups",
                onClick = { onSelectSubPage(DashboardSubPage.GRUP_OLUSTURMA) }
            ),
            TeacherShortcutItem(
                title = "Şanslı Öğrenci",
                icon = Icons.Rounded.Casino,
                accentColor = Color(0xFF059669),
                testTag = "teacher_bento_lucky_student",
                onClick = { onSelectSubPage(DashboardSubPage.SANSLI_OGRENCI) }
            ),
            TeacherShortcutItem(
                title = "Sınıf Nöbetçisi",
                icon = Icons.Rounded.WorkspacePremium,
                accentColor = Color(0xFF7C3AED),
                testTag = "teacher_home_duty_rotation_card",
                onClick = { showDutyRotationDialog = true }
            ),
            TeacherShortcutItem(
                title = "Yıldızlar Sınıfı",
                icon = Icons.Rounded.Stars,
                accentColor = Color(0xFFD97706),
                testTag = "teacher_bento_stars",
                onClick = { onSelectSubPage(DashboardSubPage.YILDIZLAR_SINIFI) }
            ),
            TeacherShortcutItem(
                title = "Sınıf Kitaplığı",
                icon = Icons.Rounded.MenuBook,
                accentColor = Color(0xFF4F46E5),
                testTag = "teacher_bento_library",
                onClick = { onSelectSubPage(DashboardSubPage.KITAPLIK_LISTE) }
            )
        )
    }

    val assessmentAndCommTools = remember(onSelectSubPage, unreadParentMessagesCount) {
        listOf(
            TeacherShortcutItem(
                title = "Günün Soruları",
                icon = Icons.Rounded.Quiz,
                accentColor = Color(0xFF2563EB),
                testTag = "teacher_home_daily_quiz_card",
                onClick = { onSelectSubPage(DashboardSubPage.GUNUN_SORULARI) }
            ),
            TeacherShortcutItem(
                title = "Optik Sınav",
                icon = Icons.Rounded.DocumentScanner,
                accentColor = Color(0xFF0891B2),
                testTag = "teacher_home_optical_exam_card",
                onClick = { onSelectSubPage(DashboardSubPage.ASISTAN_OPTIK) }
            ),
            TeacherShortcutItem(
                title = "Turnuvalar",
                icon = Icons.Rounded.EmojiEvents,
                accentColor = Color(0xFFE11D48),
                testTag = "teacher_bento_tournaments",
                onClick = { onSelectSubPage(DashboardSubPage.TURNUVA_DEVAM_EDENLER) }
            ),
            TeacherShortcutItem(
                title = "Sürpriz Hediye",
                icon = Icons.Rounded.CardGiftcard,
                accentColor = Color(0xFFD97706),
                testTag = "teacher_home_gift_event_card",
                onClick = { onSelectSubPage(DashboardSubPage.SURPRIZ_HEDIYE) }
            ),
            TeacherShortcutItem(
                title = "Duyurular",
                icon = Icons.Rounded.Campaign,
                accentColor = Color(0xFF0284C7),
                testTag = "teacher_home_announcements_card",
                onClick = { onSelectSubPage(DashboardSubPage.ILETISIM_DUYURULAR) }
            ),
            TeacherShortcutItem(
                title = "Veli Mesajları",
                icon = Icons.Rounded.Forum,
                accentColor = Color(0xFFDB2777),
                testTag = "teacher_home_communication_card",
                badgeCount = unreadParentMessagesCount,
                onClick = { onSelectSubPage(DashboardSubPage.ILETISIM_MESAJLAR) }
            )
        )
    }

    val canvasBackground = if (isDarkTheme) Color(0xFF070D1A) else Color(0xFFF3F6FA)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(canvasBackground)
    ) {
        val shortcutColumns = when {
            maxWidth >= 680.dp -> 6
            maxWidth >= 520.dp -> 4
            else -> 3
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

                // 3. Sınıf & Ders Araçları (Simge + Başlık Kısayol Izgarası)
                item(key = "classroom_tools_grid") {
                    TeacherShortcutGridSection(
                        sectionTitle = "SINIF & DERS ARAÇLARI",
                        items = classroomTools,
                        columns = shortcutColumns,
                        isDarkTheme = isDarkTheme
                    )
                }

                // 4. Ölçme, Etkinlik & İletişim (Simge + Başlık Kısayol Izgarası)
                item(key = "assessment_comm_grid") {
                    TeacherShortcutGridSection(
                        sectionTitle = "ÖLÇME, ETKİNLİK & İLETİŞİM",
                        items = assessmentAndCommTools,
                        columns = shortcutColumns,
                        isDarkTheme = isDarkTheme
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
