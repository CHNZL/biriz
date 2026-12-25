package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.data.model.ClassRoom
import com.example.data.model.Student
import com.example.data.model.UserRole
import com.example.data.repository.StarRewardPersistenceHelper
import com.example.ui.components.AcademicYearTransitionWizardDialog
import com.example.ui.components.AppUpdateDialog
import com.example.ui.components.NotificationPreferencesSection
import com.example.ui.components.ParentDownloadQrDialog
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizError
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizSuccess
import com.example.ui.theme.BirizTurquoise
import com.example.util.AcademicYearTransitionHelper
import com.example.util.AppCrashDiagnosticsHelper
import com.example.util.AppUpdateManager
import com.example.util.FullClassArchiveExcelHelper
import com.example.util.LibraryPersistenceHelper
import com.example.util.NotificationCategory
import com.example.util.NotificationPreferencesHelper
import com.example.util.ParentNotificationDeferralConfig
import com.example.util.QuietHoursConfig
import com.example.util.WebDataMigrationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ProfileSettingsSubScreen(
    classRoom: ClassRoom,
    studentCount: Int,
    students: List<Student> = emptyList(),
    isDarkTheme: Boolean,
    notificationPreferences: Map<String, Boolean> = NotificationPreferencesHelper.defaultPreferences(),
    onToggleNotificationCategory: (NotificationCategory, Boolean) -> Unit = { _, _ -> },
    onSetAllNotificationCategories: (Boolean) -> Unit = {},
    quietHoursConfig: QuietHoursConfig = QuietHoursConfig(),
    deferredQuietCount: Int = 0,
    onToggleQuietHours: (Boolean) -> Unit = {},
    onUpdateQuietHoursWindow: (Int, Int, Int, Int) -> Unit = { _, _, _, _ -> },
    teacherParentDeferralConfig: ParentNotificationDeferralConfig = classRoom.parentNotificationDeferral,
    onToggleTeacherParentDeferral: (Boolean) -> Unit = {},
    onUpdateTeacherParentDeferralWindow: (Int, Int, Int, Int) -> Unit = { _, _, _, _ -> },
    onDeleteTeacherRoleAndClass: () -> Unit,
    onDeleteEntireAccount: () -> Unit,
    onBackToClassList: () -> Unit,
    onCopyCode: (String) -> Unit,
    onOpenUpdateDialog: (() -> Unit)? = null,
    onSyncWebMigrationData: (String?) -> Unit = {},
    onAcademicYearTransition: (
        AcademicYearTransitionHelper.TransitionPlan,
        (Boolean, String) -> Unit
    ) -> Unit = { _, cb -> cb(false, "") }
) {
    val context = LocalContext.current
    val archiveScope = rememberCoroutineScope()
    var showUpdateDialog by remember { mutableStateOf(false) }
    var showParentQrDialog by remember { mutableStateOf(false) }
    var showAcademicYearWizard by remember { mutableStateOf(false) }
    var isExportingArchive by remember { mutableStateOf(false) }

    val jsonPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            try {
                val jsonText = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }
                if (!jsonText.isNullOrBlank()) {
                    onSyncWebMigrationData(jsonText)
                }
            } catch (_: Exception) {
            }
        }
    }

    val localBooks = remember(classRoom.id, studentCount) {
        LibraryPersistenceHelper.loadBooks(context, classRoom.id)
    }
    val localRecords = remember(classRoom.id, studentCount) {
        LibraryPersistenceHelper.loadReadingRecords(context, classRoom.id)
    }
    val localStars = remember(classRoom.id, studentCount) {
        StarRewardPersistenceHelper.loadStarRecords(context, classRoom.id)
    }
    val isMigrated = WebDataMigrationHelper.hasCompletedMigration(context, classRoom.id) ||
        (localBooks.size >= 113 && localStars.size >= 1325)
    val activeLoanCount = localBooks.count { it.activeAssignments.isNotEmpty() }
    val totalStarsSum = localStars.sumOf { it.starCount }
    val nextSuggestedGrade = AcademicYearTransitionHelper.suggestNextGradeLevel(classRoom.gradeLevel)

    var crashHistory by remember {
        mutableStateOf(AppCrashDiagnosticsHelper.loadRecentCrashHistory(context))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // ═══════════════════════════════════════════════════════════════════════
        // 1. ÖĞRETMEN KİMLİK & AYARLAR HERO KARTI (Luminous Ocean-Teal)
        // ═══════════════════════════════════════════════════════════════════════
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color.Transparent,
            shadowElevation = if (isDarkTheme) 4.dp else 10.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CommDesignTokens.heroGradient(isDarkTheme))
                    .drawBehind {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.08f),
                            radius = size.height * 0.78f,
                            center = Offset(size.width * 0.92f, size.height * 0.14f)
                        )
                        drawCircle(
                            color = CommDesignTokens.TurquoiseGlow.copy(alpha = 0.10f),
                            radius = size.height * 0.52f,
                            center = Offset(size.width * 0.10f, size.height * 0.98f)
                        )
                    }
                    .padding(horizontal = 14.dp, vertical = 14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CommIconActionButton(
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Sınıf Listesine Dön",
                            onClick = onBackToClassList,
                            tint = Color.White,
                            containerColor = Color.White.copy(alpha = 0.16f),
                            borderColor = Color.White.copy(alpha = 0.28f),
                            visualSize = 38.dp,
                            iconSize = 19.dp
                        )

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.26f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VerifiedUser,
                                    contentDescription = null,
                                    tint = Color(0xFF6EE7B7),
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Sınıf Sahibi • Aktif",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.18f),
                            border = BorderStroke(2.dp, Color(0xFF5EEAD4)),
                            modifier = Modifier.size(56.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = classRoom.teacherName.take(1).uppercase().ifBlank { "Ö" },
                                    color = Color.White,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 23.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = classRoom.teacherName,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = classRoom.teacherEmail,
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.80f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = classRoom.schoolName,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF99F6E4),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Frosted KPI Pills
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HeroKpiPill(
                            label = "Şube",
                            value = "${classRoom.gradeLevel}/${classRoom.section}",
                            modifier = Modifier.weight(1f)
                        )
                        HeroKpiPill(
                            label = "Öğrenci",
                            value = "$studentCount",
                            modifier = Modifier.weight(1f)
                        )
                        HeroKpiPill(
                            label = "Sürüm",
                            value = "v${BuildConfig.VERSION_NAME}",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // ═══════════════════════════════════════════════════════════════════════
        // 2. OKUL, ŞUBE & DÖNEM YÖNETİMİ
        // ═══════════════════════════════════════════════════════════════════════
        ProfileStudioSectionCard(
            title = "Okul ve Şube",
            icon = Icons.Default.School,
            accentColor = CommDesignTokens.Sky,
            badgeText = "${classRoom.gradeLevel}/${classRoom.section}",
            isDark = isDarkTheme
        ) {
            ProfileDetailRow("Okul", classRoom.schoolName, isDark = isDarkTheme)
            ProfileDetailRow("Konum", "${classRoom.cityName} / ${classRoom.districtName}", isDark = isDarkTheme)
            ProfileDetailRow("Mevcut", "$studentCount Öğrenci", isDark = isDarkTheme)
            ProfileDetailRow("Yetki", "Sınıf Sahibi & KVKK", isDark = isDarkTheme)

            Spacer(modifier = Modifier.height(6.dp))

            CommGradientActionButton(
                text = "Yeni Eğitim Yılına Geçiş (${classRoom.gradeLevel}/${classRoom.section} → $nextSuggestedGrade/${classRoom.section})",
                icon = Icons.Default.School,
                gradient = CommDesignTokens.violetGradient(isDarkTheme),
                onClick = { showAcademicYearWizard = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("btn_open_academic_year_wizard")
            )

            OutlinedButton(
                onClick = {
                    if (!isExportingArchive) {
                        isExportingArchive = true
                        archiveScope.launch {
                            val res = withContext(Dispatchers.IO) {
                                runCatching {
                                    FullClassArchiveExcelHelper.exportFullClassArchive(
                                        context = context,
                                        classRoom = classRoom,
                                        students = students
                                    )
                                }
                            }
                            isExportingArchive = false
                            res.onSuccess { exported ->
                                Toast.makeText(
                                    context,
                                    "Tam sınıf yedeği hazır (${exported.studentCount} öğrenci, ${exported.bookCount} kitap).",
                                    Toast.LENGTH_LONG
                                ).show()
                                FullClassArchiveExcelHelper.shareArchiveExcel(
                                    context = context,
                                    result = exported,
                                    classLabel = "${classRoom.gradeLevel}/${classRoom.section}"
                                )
                            }.onFailure { err ->
                                Toast.makeText(
                                    context,
                                    "Yedek oluşturulamadı: ${err.localizedMessage ?: "Hata"}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }
                },
                enabled = !isExportingArchive,
                shape = RoundedCornerShape(13.dp),
                border = BorderStroke(1.2.dp, CommDesignTokens.Emerald.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("btn_export_full_class_archive")
            ) {
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = null,
                    tint = if (isDarkTheme) Color(0xFF6EE7B7) else CommDesignTokens.Emerald,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isExportingArchive) "Excel Yedeği Hazırlanıyor..." else "Tam Sınıf Excel Yedeği",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDarkTheme) Color(0xFF6EE7B7) else CommDesignTokens.Emerald
                )
            }
        }

        if (showAcademicYearWizard) {
            AcademicYearTransitionWizardDialog(
                classRoom = classRoom,
                students = students,
                isDarkTheme = isDarkTheme,
                onDismiss = { showAcademicYearWizard = false },
                onConfirmTransition = onAcademicYearTransition
            )
        }

        // ═══════════════════════════════════════════════════════════════════════
        // 3. BİLDİRİM TERCİHLERİ
        // ═══════════════════════════════════════════════════════════════════════
        ProfileStudioSectionCard(
            title = "Bildirim Tercihleri",
            icon = Icons.Default.Notifications,
            accentColor = BirizTurquoise,
            isDark = isDarkTheme,
            modifier = Modifier.testTag("teacher_notification_preferences_card")
        ) {
            NotificationPreferencesSection(
                role = UserRole.TEACHER,
                preferences = notificationPreferences,
                isDarkTheme = isDarkTheme,
                onToggleCategory = onToggleNotificationCategory,
                onSetAllCategories = onSetAllNotificationCategories,
                quietHoursConfig = quietHoursConfig,
                deferredQuietCount = deferredQuietCount,
                onToggleQuietHours = onToggleQuietHours,
                onUpdateQuietHoursWindow = onUpdateQuietHoursWindow,
                teacherParentDeferralConfig = teacherParentDeferralConfig,
                onToggleTeacherParentDeferral = onToggleTeacherParentDeferral,
                onUpdateTeacherParentDeferralWindow = onUpdateTeacherParentDeferralWindow
            )
        }

        // ═══════════════════════════════════════════════════════════════════════
        // 4. WEB VERİ AKTARIMI
        // ═══════════════════════════════════════════════════════════════════════
        ProfileStudioSectionCard(
            title = "Web Veri Aktarımı",
            icon = Icons.Default.CloudSync,
            accentColor = if (isMigrated) BirizSuccess else BirizTurquoise,
            badgeText = if (isMigrated) "Senkronize" else "Hazır",
            isDark = isDarkTheme,
            modifier = Modifier.testTag("web_data_migration_card")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompactStatTile("Öğrenci", "$studentCount", CommDesignTokens.Sky, isDarkTheme, Modifier.weight(1f))
                CompactStatTile("Kitap", "${localBooks.size}", Color(0xFF7C3AED), isDarkTheme, Modifier.weight(1f))
                CompactStatTile("Okuma", "${localRecords.size}", CommDesignTokens.Emerald, isDarkTheme, Modifier.weight(1f))
                CompactStatTile("Yıldız", "$totalStarsSum", BirizAmber, isDarkTheme, Modifier.weight(1f))
            }

            if (activeLoanCount > 0) {
                ProfileDetailRow(
                    label = "Kitaplık Durumu",
                    value = "${localBooks.size - activeLoanCount} Rafta • $activeLoanCount Okunuyor",
                    isDark = isDarkTheme
                )
            }

            CommGradientActionButton(
                text = "Web Verilerini Eşitle",
                icon = Icons.Default.CloudSync,
                gradient = CommDesignTokens.primaryActionGradient(isDarkTheme),
                onClick = { onSyncWebMigrationData(null) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sync_web_migration_button")
            )

            OutlinedButton(
                onClick = { jsonPickerLauncher.launch("application/json") },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("pick_web_migration_json_button"),
                shape = RoundedCornerShape(13.dp),
                border = BorderStroke(1.2.dp, if (isDarkTheme) BirizTurquoise else BirizNavyPrimary)
            ) {
                Icon(
                    imageVector = Icons.Default.FileOpen,
                    contentDescription = null,
                    tint = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = ".JSON Yedek Dosyası Yükle",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                )
            }
        }

        // ═══════════════════════════════════════════════════════════════════════
        // 5. UYGULAMA SÜRÜMÜ & VELİ KAREKODU
        // ═══════════════════════════════════════════════════════════════════════
        val currentRepo = AppUpdateManager.getGitHubRepo(context).ifEmpty { "Otomatik" }
        ProfileStudioSectionCard(
            title = "Sürüm & Güncelleme",
            icon = Icons.Default.SystemUpdate,
            accentColor = CommDesignTokens.Emerald,
            badgeText = "v${BuildConfig.VERSION_NAME}",
            isDark = isDarkTheme
        ) {
            ProfileDetailRow("Kurulu Sürüm", "v${BuildConfig.VERSION_NAME} (#${BuildConfig.VERSION_CODE})", isDark = isDarkTheme)
            ProfileDetailRow("Güncelleme Kanalı", currentRepo, isDark = isDarkTheme)

            Spacer(modifier = Modifier.height(4.dp))

            CommGradientActionButton(
                text = "Güncellemeleri Denetle",
                icon = Icons.Default.SystemUpdate,
                gradient = CommDesignTokens.emeraldGradient(isDarkTheme),
                onClick = {
                    if (onOpenUpdateDialog != null) {
                        onOpenUpdateDialog()
                    } else {
                        showUpdateDialog = true
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("check_updates_button")
            )

            OutlinedButton(
                onClick = { showParentQrDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("show_parent_qr_button"),
                shape = RoundedCornerShape(13.dp),
                border = BorderStroke(1.2.dp, if (isDarkTheme) BirizTurquoise else BirizNavyPrimary)
            ) {
                Icon(
                    imageVector = Icons.Default.QrCode2,
                    contentDescription = null,
                    tint = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Veli İndirme Karekodu",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                )
            }
        }

        // ═══════════════════════════════════════════════════════════════════════
        // 6. KARARLILIK & HATA İZLEME
        // ═══════════════════════════════════════════════════════════════════════
        ProfileStudioSectionCard(
            title = "Kararlılık İzleme",
            icon = Icons.Default.Security,
            accentColor = if (crashHistory.isEmpty()) BirizSuccess else BirizAmber,
            badgeText = if (crashHistory.isEmpty()) "Sorunsuz" else "${crashHistory.size} Kayıt",
            isDark = isDarkTheme,
            modifier = Modifier.testTag("crash_diagnostics_card")
        ) {
            Text(
                text = if (crashHistory.isEmpty()) {
                    "Cihazda kayıtlı çökme veya kritik hata bulunmuyor."
                } else {
                    "Son olay: ${crashHistory.first().exceptionType} (${crashHistory.first().lastScreen})"
                },
                fontSize = 12.sp,
                color = CommDesignTokens.secondaryText(isDarkTheme),
                lineHeight = 17.sp
            )

            if (crashHistory.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val summary = AppCrashDiagnosticsHelper.formatCrashSummaryForSharing(crashHistory)
                            onCopyCode(summary)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1.2f)
                            .heightIn(min = 48.dp)
                            .testTag("copy_crash_diagnostics_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Raporu Kopyala", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            AppCrashDiagnosticsHelper.clearCrashHistory(context)
                            crashHistory = emptyList()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(0.8f)
                            .heightIn(min = 48.dp)
                            .testTag("clear_crash_diagnostics_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Temizle", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // ═══════════════════════════════════════════════════════════════════════
        // 7. TEHLİKELİ ALAN — ROL & HESAP SİLME
        // ═══════════════════════════════════════════════════════════════════════
        ProfileStudioSectionCard(
            title = "Rol ve Sınıfı Sıfırla",
            icon = Icons.Default.PersonRemove,
            accentColor = CommDesignTokens.CoralAmber,
            isDark = isDarkTheme
        ) {
            Text(
                text = "${classRoom.gradeLevel}/${classRoom.section} sınıfı ve kayıtları kalıcı silinir, Rol Seçimine dönülür.",
                fontSize = 12.sp,
                color = CommDesignTokens.secondaryText(isDarkTheme),
                lineHeight = 16.5.sp
            )

            CommGradientActionButton(
                text = "Öğretmen Rolümü ve Sınıfımı Sil",
                icon = Icons.Default.PersonRemove,
                gradient = CommDesignTokens.amberGradient(isDarkTheme),
                onClick = onDeleteTeacherRoleAndClass,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("delete_teacher_role_button")
            )
        }

        ProfileStudioSectionCard(
            title = "Hesabı Kalıcı Sil",
            icon = Icons.Default.DeleteForever,
            accentColor = BirizError,
            isDark = isDarkTheme
        ) {
            Text(
                text = "KVKK gereği tüm hesap, sınıf ve öğrenci verileri geri alınamaz biçimde silinir.",
                fontSize = 12.sp,
                color = CommDesignTokens.secondaryText(isDarkTheme),
                lineHeight = 16.5.sp
            )

            CommGradientActionButton(
                text = "Hesabımı Kalıcı Olarak Sil",
                icon = Icons.Default.DeleteForever,
                gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                onClick = onDeleteEntireAccount,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("delete_entire_account_button")
            )
        }

        Spacer(modifier = Modifier.height(84.dp))
    }

    if (showUpdateDialog) {
        AppUpdateDialog(
            isDarkTheme = isDarkTheme,
            onDismiss = { showUpdateDialog = false }
        )
    }

    if (showParentQrDialog) {
        ParentDownloadQrDialog(
            isDarkTheme = isDarkTheme,
            onDismiss = { showParentQrDialog = false }
        )
    }
}

@Composable
private fun HeroKpiPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.20f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                fontSize = 14.sp,
                fontWeight = FontWeight.Black,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.76f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CompactStatTile(
    label: String,
    value: String,
    accent: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = if (isDark) 0.16f else 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = if (isDark) 0.35f else 0.22f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Black,
                color = if (isDark) Color.White else accent,
                maxLines = 1
            )
            Text(
                text = label,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = CommDesignTokens.secondaryText(isDark),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ProfileStudioSectionCard(
    title: String,
    icon: ImageVector,
    accentColor: Color,
    isDark: Boolean,
    badgeText: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CommDesignTokens.cardSurface(isDark),
        border = BorderStroke(1.dp, if (isDark) accentColor.copy(alpha = 0.28f) else CommDesignTokens.cardBorder(isDark)),
        shadowElevation = if (isDark) 2.dp else 4.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(accentColor)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(15.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(11.dp),
                            color = accentColor.copy(alpha = if (isDark) 0.22f else 0.12f),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = title,
                                    tint = accentColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = title,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.5.sp,
                            color = CommDesignTokens.primaryText(isDark),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (!badgeText.isNullOrBlank()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = accentColor.copy(alpha = if (isDark) 0.22f else 0.12f)
                        ) {
                            Text(
                                text = badgeText,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = accentColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(
                    thickness = 0.7.dp,
                    color = CommDesignTokens.cardBorder(isDark).copy(alpha = 0.7f)
                )

                content()
            }
        }
    }
}

@Composable
private fun ProfileDetailRow(label: String, value: String, isDark: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 12.5.sp,
            color = CommDesignTokens.secondaryText(isDark)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = CommDesignTokens.primaryText(isDark),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
