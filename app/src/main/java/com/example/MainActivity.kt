package com.example

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Build
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.data.repository.ClassRegistryRepository
import com.example.ui.components.AppUpdateDialog
import com.example.ui.screens.GoogleSignInScreen
import com.example.ui.screens.ParentPortalSubScreen
import com.example.ui.screens.ParentPortalTab
import com.example.ui.screens.RoleSelectionScreen
import com.example.ui.screens.SetupSuccessScreen
import com.example.ui.screens.TeacherDashboardScreen
import com.example.ui.screens.TeacherSetupWizardScreen
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizTheme
import androidx.compose.material3.LinearProgressIndicator
import com.example.ui.viewmodel.BirizViewModel
import com.example.ui.viewmodel.BirizViewModelFactory
import com.example.ui.viewmodel.ScreenState
import com.example.util.AppCrashDiagnosticsHelper
import com.example.util.AppUpdateDownloadController
import com.example.util.AppUpdateManager
import com.example.util.AppUpdateNotificationHelper
import com.example.util.BackgroundUpdateState
import com.example.util.ChatNotificationHelper
import com.example.util.SystemActivityNotificationHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : ComponentActivity() {

    private val viewModel: BirizViewModel by viewModels {
        BirizViewModelFactory(ClassRegistryRepository(applicationContext), applicationContext)
    }

    private lateinit var apkInstallLauncher: ActivityResultLauncher<Intent>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        enableEdgeToEdge()

        apkInstallLauncher = registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->
            verifyInstallerOutcomeAfterDelay(
                resultCode = result.resultCode,
                delayMs = 850L
            )
        }
        AppUpdateManager.registerInstallerHost(this, apkInstallLauncher)

        // Hafif otomatik çökme/hata izleyiciyi kur ve varsa önceki oturumun bekleyen raporunu arka planda ilet
        AppCrashDiagnosticsHelper.install(applicationContext)
        AppCrashDiagnosticsHelper.flushPendingCrashesAsync(applicationContext)

        // Android 8.0+ bildirim kanallarını açılışta garantiye al
        AppUpdateNotificationHelper.createNotificationChannel(applicationContext)
        ChatNotificationHelper.createNotificationChannel(applicationContext)
        SystemActivityNotificationHelper.createNotificationChannels(applicationContext)

        // Cihaz hafızasında eski APK kalıntılarının birikmesini önlemek için temizle
        com.example.util.AppUpdateManager.cleanOldApkFiles(applicationContext)

        // Bildirim çubuğundan tıklandıysa güncelleme veya sohbet ekranını doğrudan aç
        handleNotificationIntents(intent)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            BirizTheme(darkTheme = uiState.isDarkTheme) {
                BirizApp(viewModel = viewModel)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        AppUpdateDownloadController.isAppInForeground = true
        viewModel.onAppForegrounded()
    }

    override fun onResume() {
        super.onResume()
        AppUpdateDownloadController.isAppInForeground = true
        AppUpdateManager.registerInstallerHost(this, apkInstallLauncher)
        viewModel.triggerLiveUpdateCheck()
        AppUpdateDownloadController.restoreCachedUpdateIfReady(
            applicationContext,
            viewModel.uiState.value.availableUpdateInfo
        )

        val pendingReady = AppUpdateDownloadController.consumePendingPermissionAndGetReadyState(this)
        if (pendingReady != null) {
            AppUpdateNotificationHelper.cancelUpdateNotification(applicationContext)
            AppUpdateDownloadController.launchValidatedInstallFromForeground(
                context = this,
                info = pendingReady.info,
                apkFile = pendingReady.apkFile
            )
            return
        }

        val currentInstalling = AppUpdateDownloadController.state.value as? BackgroundUpdateState.Installing
        if (currentInstalling != null) {
            val elapsedMs = System.currentTimeMillis() - AppUpdateDownloadController.installingStartedAtMs
            if (elapsedMs >= 1500L) {
                verifyInstallerOutcomeAfterDelay(
                    resultCode = Activity.RESULT_CANCELED,
                    delayMs = 850L
                )
            }
            return
        }

        val readyAfterResume = AppUpdateDownloadController.state.value as? BackgroundUpdateState.ReadyToInstall
        if (readyAfterResume != null &&
            AppUpdateDownloadController.lastAutoPromptedVersionCode != readyAfterResume.info.latestVersionCode &&
            AppUpdateManager.canInstallPackages(this)
        ) {
            AppUpdateNotificationHelper.cancelUpdateNotification(applicationContext)
            AppUpdateDownloadController.launchValidatedInstallFromForeground(
                context = this,
                info = readyAfterResume.info,
                apkFile = readyAfterResume.apkFile
            )
        }
    }

    private fun verifyInstallerOutcomeAfterDelay(resultCode: Int, delayMs: Long) {
        lifecycleScope.launch {
            delay(delayMs)
            val currentState = AppUpdateDownloadController.state.value
            val targetCode = when (currentState) {
                is BackgroundUpdateState.Installing -> currentState.info.latestVersionCode
                is BackgroundUpdateState.ReadyToInstall -> currentState.info.latestVersionCode
                else -> AppUpdateManager.activeInstallTargetVersionCode
            }
            if (targetCode <= 0) return@launch
            val installedCode = AppUpdateManager.getInstalledVersionCode(applicationContext)
            if (installedCode >= targetCode.toLong()) {
                AppUpdateManager.cleanOldApkFiles(applicationContext)
                AppUpdateDownloadController.markIdle()
                return@launch
            }
            if (currentState is BackgroundUpdateState.Installing) {
                val reason = if (resultCode == Activity.RESULT_CANCELED) {
                    "Kurulum penceresi tamamlanmadan kapatıldı. Cihaz güvenliği veya MIUI Optimizasyonu yüklemeyi durdurmuş olabilir."
                } else {
                    "Sistem yükleyicisi kapandı ancak uygulama sürümü güncellenmedi (Play Protect veya cihaz koruması engellemiş olabilir)."
                }
                AppUpdateDownloadController.markInstallAttention(
                    apkPath = currentState.apkFile.absolutePath,
                    versionCode = targetCode,
                    reason = reason
                )
            }
        }
    }

    override fun onStop() {
        AppUpdateDownloadController.isAppInForeground = false
        viewModel.onAppBackgrounded()
        super.onStop()
    }

    override fun onDestroy() {
        AppUpdateManager.unregisterInstallerHost(this)
        viewModel.onAppBackgrounded()
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntents(intent)
    }

    private fun handleNotificationIntents(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(AppUpdateNotificationHelper.EXTRA_INSTALL_READY_APK, false)) {
            val pathFromIntent = intent.getStringExtra(AppUpdateNotificationHelper.EXTRA_INSTALL_APK_PATH)
            val readyFile = pathFromIntent?.let { File(it) }?.takeIf { it.exists() }
                ?: (AppUpdateDownloadController.state.value as? BackgroundUpdateState.ReadyToInstall)?.apkFile?.takeIf { it.exists() }
                ?: viewModel.uiState.value.availableUpdateInfo?.let {
                    AppUpdateManager.getDownloadedApkForVersion(applicationContext, it.latestVersionCode)
                }
            if (readyFile != null && readyFile.exists()) {
                AppUpdateNotificationHelper.cancelUpdateNotification(applicationContext)
                val availableInfo = viewModel.uiState.value.availableUpdateInfo
                val targetCode = availableInfo?.latestVersionCode ?: -1
                if (availableInfo != null) {
                    AppUpdateDownloadController.launchValidatedInstallFromForeground(this, availableInfo, readyFile)
                } else {
                    AppUpdateManager.installApk(this, readyFile, targetCode)
                }
            } else {
                viewModel.startDirectUpdate(this)
            }
            intent.removeExtra(AppUpdateNotificationHelper.EXTRA_INSTALL_READY_APK)
            intent.removeExtra(AppUpdateNotificationHelper.EXTRA_INSTALL_APK_PATH)
        } else if (intent.getBooleanExtra(AppUpdateNotificationHelper.EXTRA_DIRECT_INSTALL_UPDATE, false)) {
            AppUpdateNotificationHelper.cancelUpdateNotification(applicationContext)
            viewModel.startDirectUpdate(this)
            intent.removeExtra(AppUpdateNotificationHelper.EXTRA_DIRECT_INSTALL_UPDATE)
        } else if (intent.getBooleanExtra(AppUpdateNotificationHelper.EXTRA_OPEN_UPDATE_DIALOG, false)) {
            viewModel.openGlobalUpdateDialog()
            intent.removeExtra(AppUpdateNotificationHelper.EXTRA_OPEN_UPDATE_DIALOG)
        }
        val chatStudentId = intent.getStringExtra(ChatNotificationHelper.EXTRA_OPEN_CHAT_STUDENT_ID)
        if (!chatStudentId.isNullOrBlank()) {
            val isTeacherTarget = if (intent.hasExtra(ChatNotificationHelper.EXTRA_OPEN_CHAT_IS_TEACHER)) {
                intent.getBooleanExtra(ChatNotificationHelper.EXTRA_OPEN_CHAT_IS_TEACHER, false)
            } else null
            viewModel.openChatFromNotification(chatStudentId, isTeacherTarget)
            intent.removeExtra(ChatNotificationHelper.EXTRA_OPEN_CHAT_STUDENT_ID)
            intent.removeExtra(ChatNotificationHelper.EXTRA_OPEN_CHAT_IS_TEACHER)
        }
        val sysNotifType = intent.getStringExtra(SystemActivityNotificationHelper.EXTRA_OPEN_NOTIF_TYPE)
        if (!sysNotifType.isNullOrBlank()) {
            val sysNotifId = intent.getStringExtra(SystemActivityNotificationHelper.EXTRA_OPEN_NOTIF_ID)
            val sysSubPage = intent.getStringExtra(SystemActivityNotificationHelper.EXTRA_OPEN_NOTIF_SUBPAGE)
            val sysTargetId = intent.getStringExtra(SystemActivityNotificationHelper.EXTRA_OPEN_NOTIF_TARGET_ID)
            val sysIsTeacher = if (intent.hasExtra(SystemActivityNotificationHelper.EXTRA_OPEN_NOTIF_IS_TEACHER)) {
                intent.getBooleanExtra(SystemActivityNotificationHelper.EXTRA_OPEN_NOTIF_IS_TEACHER, false)
            } else null
            viewModel.openNotificationFromSystemBar(
                notifId = sysNotifId,
                typeName = sysNotifType,
                targetSubPageName = sysSubPage,
                targetId = sysTargetId,
                isTeacherTarget = sysIsTeacher
            )
            intent.removeExtra(SystemActivityNotificationHelper.EXTRA_OPEN_NOTIF_ID)
            intent.removeExtra(SystemActivityNotificationHelper.EXTRA_OPEN_NOTIF_TYPE)
            intent.removeExtra(SystemActivityNotificationHelper.EXTRA_OPEN_NOTIF_SUBPAGE)
            intent.removeExtra(SystemActivityNotificationHelper.EXTRA_OPEN_NOTIF_TARGET_ID)
            intent.removeExtra(SystemActivityNotificationHelper.EXTRA_OPEN_NOTIF_IS_TEACHER)
        }
        if (intent.getBooleanExtra(SystemActivityNotificationHelper.EXTRA_OPEN_NOTIFICATION_CENTER, false)) {
            viewModel.setNotificationCenterOpen(true)
            intent.removeExtra(SystemActivityNotificationHelper.EXTRA_OPEN_NOTIFICATION_CENTER)
        }
    }
}

@Composable
fun BirizApp(viewModel: BirizViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val matchingSchools by viewModel.matchingSchools.collectAsStateWithLifecycle()
    val branchStatuses by viewModel.branchStatuses.collectAsStateWithLifecycle()
    val bgUpdateState by AppUpdateDownloadController.state.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    var isFullscreenQuizFocus by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.currentScreen, uiState.currentSubPage) {
        if (uiState.currentScreen != ScreenState.PARENT_PORTAL) {
            isFullscreenQuizFocus = false
        }
        val roleTag = when (uiState.currentScreen) {
            ScreenState.TEACHER_DASHBOARD, ScreenState.SETUP_SUCCESS -> "teacher"
            ScreenState.PARENT_PORTAL -> "parent"
            else -> "guest"
        }
        val screenTag = if (uiState.currentScreen == ScreenState.TEACHER_DASHBOARD) {
            "TEACHER_${uiState.currentSubPage.name}"
        } else {
            uiState.currentScreen.name
        }
        AppCrashDiagnosticsHelper.recordScreenBreadcrumb(screenTag, roleTag)
    }
    val effectiveQuizFocus = isFullscreenQuizFocus && uiState.currentScreen == ScreenState.PARENT_PORTAL

    LaunchedEffect(uiState.availableUpdateInfo) {
        AppUpdateDownloadController.restoreCachedUpdateIfReady(context, uiState.availableUpdateInfo)
    }

    // Android 13+ (API 33) için Bildirim İzni İsteme (Güncelleme bildirimlerinin çubuğa düşmesi için)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val permissionLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { isGranted ->
            if (isGranted) {
                uiState.availableUpdateInfo?.let { update ->
                    AppUpdateNotificationHelper.showUpdateNotification(context, update)
                }
            }
        }
        LaunchedEffect(Unit) {
            val currentPerm = ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            )
            if (currentPerm != PackageManager.PERMISSION_GRANTED) {
                permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { _ ->
            viewModel.refreshCurrentUser()
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    // Geri tuşu yönetimi (BackHandler)
    val canGoBack = uiState.currentScreen != ScreenState.GOOGLE_SIGN_IN &&
                    uiState.currentScreen != ScreenState.ROLE_AND_KVKK &&
                    !(uiState.currentScreen == ScreenState.TEACHER_DASHBOARD && uiState.currentSubPage == com.example.ui.viewmodel.DashboardSubPage.ANA_SAYFA) &&
                    uiState.currentScreen != ScreenState.PARENT_PORTAL
    BackHandler(enabled = canGoBack) {
        when (uiState.currentScreen) {
            ScreenState.TEACHER_SETUP -> viewModel.resetToRoleSelection()
            ScreenState.SETUP_SUCCESS -> viewModel.navigateToTeacherDashboard()
            ScreenState.TEACHER_DASHBOARD -> {
                if (uiState.currentSubPage != com.example.ui.viewmodel.DashboardSubPage.ANA_SAYFA) {
                    viewModel.selectSubPage(com.example.ui.viewmodel.DashboardSubPage.ANA_SAYFA)
                }
            }
            else -> {}
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
        ) {
            when (uiState.currentScreen) {
                ScreenState.GOOGLE_SIGN_IN -> {
                    val hasActiveFbUser = try { Firebase.auth.currentUser != null } catch (_: Throwable) { false }
                    GoogleSignInScreen(
                        onSignInSuccess = {
                            viewModel.refreshCurrentUser(forceRetry = true)
                        },
                        onTestSignIn = {
                            viewModel.launchTestSignIn()
                        },
                        isDarkTheme = uiState.isDarkTheme,
                        onToggleTheme = { viewModel.toggleTheme() },
                        isAuthResolving = uiState.isAuthResolving,
                        hasActiveFirebaseSession = hasActiveFbUser,
                        onRetrySessionResolve = {
                            viewModel.refreshCurrentUser(forceRetry = true)
                        }
                    )
                }

                ScreenState.ROLE_AND_KVKK -> {
                    if (uiState.isAuthResolving) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.padding(24.dp)
                            ) {
                                CircularProgressIndicator()
                                Text(
                                    text = "Hesabınız ve rolünüz doğrulanıyor...",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    } else {
                        RoleSelectionScreen(
                            currentRole = uiState.currentRole,
                            isKvkkAccepted = uiState.isKvkkAccepted,
                            isKvkkDialogVisible = uiState.isKvkkDialogVisible,
                            onKvkkCheckedChanged = { viewModel.onKvkkCheckedChanged(it) },
                            onOpenKvkkDialog = { viewModel.openKvkkDialog() },
                            onCloseKvkkDialog = { viewModel.dismissKvkkDialog() },
                            onSelectTeacher = { viewModel.selectTeacherRole() },
                            onSelectParentAttempt = { viewModel.onParentRoleAttempt() },
                            currentUser = uiState.currentUser,
                            onLogout = { viewModel.signOut(context) },
                            onDeleteEntireAccount = { viewModel.deleteEntireAccount(context) },
                            isDarkTheme = uiState.isDarkTheme,
                            onToggleTheme = { viewModel.toggleTheme() }
                        )
                    }
                }

                ScreenState.TEACHER_SETUP -> {
                    TeacherSetupWizardScreen(
                        cities = viewModel.cities,
                        selectedCity = uiState.selectedCity,
                        selectedDistrict = uiState.selectedDistrict,
                        rawSchoolInput = uiState.rawSchoolInput,
                        selectedSchool = uiState.selectedSchool,
                        matchingSchools = matchingSchools,
                        selectedGradeLevel = uiState.selectedGradeLevel,
                        selectedSection = uiState.selectedSection,
                        branchStatuses = branchStatuses,
                        currentUser = uiState.currentUser,
                        conflictError = uiState.conflictError,
                        occupiedClassRoom = uiState.occupiedClassRoom,
                        onCitySelected = { viewModel.onCitySelected(it) },
                        onDistrictSelected = { viewModel.onDistrictSelected(it) },
                        onSchoolInputChanged = { viewModel.onSchoolInputChanged(it) },
                        onSchoolSelectedFromList = { viewModel.onSchoolSelected(it) },
                        onAddNewSchool = { viewModel.onSchoolInputChanged(it) },
                        onGradeLevelSelected = { viewModel.onGradeLevelSelected(it) },
                        onSectionSelected = { viewModel.onSectionSelected(it) },
                        onSubmit = { viewModel.submitTeacherRegistration() },
                        onBackToRoles = { viewModel.resetToRoleSelection() },
                        isDarkTheme = uiState.isDarkTheme,
                        onToggleTheme = { viewModel.toggleTheme() }
                    )
                }

                ScreenState.SETUP_SUCCESS -> {
                    val classRoom = uiState.activeClassRoom
                    if (classRoom != null) {
                        SetupSuccessScreen(
                            classRoom = classRoom,
                            onNavigateToDashboard = { viewModel.navigateToTeacherDashboard() },
                            onTestAnotherClass = { viewModel.testAnotherClass() },
                            isDarkTheme = uiState.isDarkTheme,
                            onToggleTheme = { viewModel.toggleTheme() }
                        )
                    } else {
                        viewModel.resetToRoleSelection()
                    }
                }

                ScreenState.TEACHER_DASHBOARD -> {
                    val classRoom = uiState.activeClassRoom
                    val students by viewModel.students.collectAsStateWithLifecycle()
                    if (classRoom != null) {
                        val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
                        DisposableEffect(classRoom.id) {
                            viewModel.syncLivePresenceSocket()
                            onDispose {
                                viewModel.markTeacherOfflineIfFirestoreUsed()
                            }
                        }

                        LaunchedEffect(lifecycleOwner, classRoom.id) {
                            lifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
                                viewModel.syncLivePresenceSocket()
                                while (true) {
                                    kotlinx.coroutines.delay(com.example.data.model.PRESENCE_FALLBACK_HEARTBEAT_INTERVAL_MS)
                                    viewModel.sendTeacherPresenceHeartbeatIfNeeded()
                                }
                            }
                        }

                        TeacherDashboardScreen(
                            classRoom = classRoom,
                            students = students,
                            currentSubPage = uiState.currentSubPage,
                            isAddStudentDialogOpen = uiState.isAddStudentDialogOpen,
                            isDeleting = uiState.isDeleting,
                            isDarkTheme = uiState.isDarkTheme,
                            scheduleConfig = uiState.scheduleConfig,
                            scheduleLessons = uiState.scheduleLessons,
                            isScheduleSettingsActive = uiState.isScheduleSettingsStepActive,
                            activeScheduleDay = uiState.activeScheduleDay,
                            seatingPlanState = uiState.seatingPlanState,
                            isSeatingConfigOpen = uiState.isSeatingConfigOpen,
                            groupMakerState = uiState.groupMakerState,
                            onToggleTheme = { viewModel.toggleTheme() },
                            onSelectSubPage = { viewModel.selectSubPage(it) },
                            onOpenAddStudentDialog = { viewModel.openAddStudentDialog() },
                            onDismissAddStudentDialog = { viewModel.dismissAddStudentDialog() },
                            onAddStudent = { no, name, gender -> viewModel.addStudent(no, name, gender) },
                            onEditStudent = { id, no, name, gender -> viewModel.editStudent(id, no, name, gender) },
                            onImportStudents = { list -> viewModel.importStudents(list) },
                            onUpdateStudentParent = { id, name, email, linkedAt, lastLoginAt -> viewModel.updateStudentParent(id, name, email, linkedAt, lastLoginAt) },
                            onUpdateStudentParentPhone = { id, email, phone, rel -> viewModel.updateStudentParentPhone(id, email, phone, rel) },
                            onSaveScheduleConfig = { viewModel.updateScheduleConfig(it) },
                            onSaveScheduleLesson = { viewModel.updateScheduleLesson(it) },
                            onToggleScheduleSettings = { viewModel.setScheduleSettingsStepActive(it) },
                            onSelectScheduleDay = { viewModel.setActiveScheduleDay(it) },
                            onOpenSeatingConfig = { viewModel.setSeatingConfigDialogOpen(true) },
                            onCloseSeatingConfig = { viewModel.setSeatingConfigDialogOpen(false) },
                            onSaveSeatingConfig = { viewModel.updateSeatingConfig(it) },
                            onAutoAssignSeating = { viewModel.autoAssignSeating(it) },
                            onApplyPlannedSeating = { viewModel.applyPlannedSeating(it) },
                            onApplyArchivedPlan = { viewModel.applyArchivedPlan(it) },
                            onAssignStudentToSeat = { seatId, studentId -> viewModel.assignStudentToSeat(seatId, studentId) },
                            onSwapSeats = { s1, s2 -> viewModel.swapSeats(s1, s2) },
                            onTogglePinStudent = { viewModel.togglePinStudent(it) },
                            onTogglePriorityStudent = { viewModel.togglePriorityStudent(it) },
                            onClearSeatingPlan = { viewModel.clearSeatingPlan(it) },
                            onOpenGroupWizard = { viewModel.openGroupWizard() },
                            onCloseGroupWizard = { viewModel.closeGroupWizard() },
                            onSaveGroupConfig = { viewModel.saveGroupConfig(it) },
                            onDistributeGroups = { viewModel.distributeGroups(it) },
                            onReshuffleGroups = { viewModel.reshuffleGroups() },
                            onDistributeUnassignedGroups = { viewModel.distributeUnassignedGroups() },
                            onPickRandomLeadersForAllGroups = { viewModel.pickRandomLeadersForAllGroups() },
                            onPickRandomLeaderForGroup = { viewModel.pickRandomLeaderForSingleGroup(it) },
                            onToggleGroupLeader = { gId, sId -> viewModel.toggleStudentLeader(gId, sId) },
                            onRenameGroup = { gId, name -> viewModel.renameGroup(gId, name) },
                            onChangeGroupColor = { gId, theme -> viewModel.changeGroupColorTheme(gId, theme) },
                            onAddNewGroup = { viewModel.addNewGroup() },
                            onDeleteGroup = { viewModel.deleteGroup(it) },
                            onOpenGroupSwapModal = { viewModel.openSwapModal(it) },
                            onCloseGroupSwapModal = { viewModel.closeSwapModal() },
                            onSwapGroupStudents = { s1, s2 -> viewModel.swapStudents(s1, s2) },
                            onMoveGroupStudent = { sId, gId -> viewModel.moveStudentToGroup(sId, gId) },
                            onRemoveGroupStudent = { viewModel.removeStudentFromGroup(it) },
                            onResetGroups = { viewModel.resetGroups() },
                            onToggleGroupPresenterMode = { viewModel.togglePresenterMode() },
                            announcements = uiState.announcements,
                            chatMessages = uiState.chatMessages,
                            notifications = uiState.notifications,
                            activeChatStudentId = uiState.activeChatStudentId,
                            isNotificationCenterOpen = uiState.isNotificationCenterOpen,
                            onSaveAnnouncement = { viewModel.saveAnnouncement(it) },
                            onEditAnnouncement = { id, title, content, poll, type, sIds, sNames ->
                                viewModel.editAnnouncement(id, title, content, poll, type, sIds, sNames)
                            },
                            onDeleteAnnouncement = { viewModel.deleteAnnouncement(it) },
                            onVotePollOption = { aId, oId, voter -> viewModel.votePollOption(aId, oId, voter) },
                            onSendChatMessage = { sId, text, isTeacher, email, name, replyTo, scheduledFor ->
                                viewModel.sendChatMessage(sId, text, isTeacher, email, name, replyTo, scheduledFor)
                            },
                            onSendBulkChatMessage = { recipients, text, scheduledFor ->
                                viewModel.sendBulkChatMessages(recipients, text, scheduledFor)
                            },
                            onToggleChatReaction = { msgId, emoji -> viewModel.toggleChatMessageReaction(msgId, emoji) },
                            onDeliverScheduledMessageNow = { msgId -> viewModel.deliverScheduledMessageNow(msgId) },
                            onUpdateScheduledMessage = { msgId, text, scheduledFor ->
                                viewModel.updateScheduledMessage(msgId, text, scheduledFor)
                            },
                            onCancelScheduledMessage = { msgId -> viewModel.cancelScheduledMessage(msgId) },
                            onSimulateParentReply = { sId, text -> viewModel.simulateParentReply(sId, text) },
                            onMarkChatAsRead = { sId, email -> viewModel.markChatMessagesAsRead(sId, email) },
                            onDeleteChatMessagesForMe = { viewModel.deleteChatMessagesForMe(it) },
                            onDeleteChatMessagesForEveryone = { viewModel.deleteChatMessagesForEveryone(it) },
                            onClearChatHistoryForMe = { sId, email -> viewModel.clearChatHistoryForMe(sId, email) },
                            onPermanentlyClearChats = { studentIds, clearAll ->
                                viewModel.permanentlyClearChatsByTeacher(studentIds, clearAll)
                            },
                            hasMoreOlderAnnouncements = uiState.hasMoreOlderAnnouncements,
                            isLoadingOlderAnnouncements = uiState.isLoadingOlderAnnouncements,
                            onLoadOlderAnnouncements = { viewModel.loadOlderAnnouncements() },
                            onOpenNotificationCenter = { viewModel.setNotificationCenterOpen(true) },
                            onCloseNotificationCenter = { viewModel.setNotificationCenterOpen(false) },
                            onMarkNotificationAsRead = { viewModel.markNotificationAsRead(it) },
                            onMarkAllNotificationsAsRead = { viewModel.markAllNotificationsAsRead() },
                            onSetActiveChatStudent = { viewModel.setActiveChatStudent(it) },
                            onOpenUpdateDialog = { viewModel.openGlobalUpdateDialog(forceCheck = true) },
                            connectedBoardSessionCode = uiState.connectedBoardSessionCode,
                            isLiveBoardMirrorActive = uiState.isLiveBoardMirrorActive,
                            isSmartBoardDialogOpen = uiState.isSmartBoardDialogOpen,
                            isConnectingBoard = uiState.isConnectingBoard,
                            smartBoardMessage = uiState.smartBoardMessage,
                            activeBoardCastTitle = uiState.activeBoardCastTitle,
                            activeBoardCastType = uiState.activeBoardCastType,
                            isBroadcastingToBoard = uiState.isBroadcastingToBoard,
                            boardCastProgress = uiState.boardCastProgress,
                            isScreenMirrorPaused = uiState.isScreenMirrorPaused,
                            screenMirrorPauseReason = uiState.screenMirrorPauseReason,
                            screenMirrorPackageName = uiState.screenMirrorPackageName,
                            smartBoardDailyNote = uiState.smartBoardDailyNote,
                            smartBoardDailyNoteLabel = uiState.smartBoardDailyNoteLabel,
                            activeSmartBoardPoll = uiState.activeSmartBoardPoll,
                            smartBoardPollVotedCount = uiState.smartBoardPollVotedCount,
                            smartBoardPollTotalCount = uiState.smartBoardPollTotalCount,
                            onOpenSmartBoardDialog = { viewModel.openSmartBoardDialog() },
                            onDismissSmartBoardDialog = { viewModel.dismissSmartBoardDialog() },
                            onConnectSmartBoard = { viewModel.connectSmartBoard(it) },
                            onToggleLiveBoardMirror = { viewModel.toggleLiveBoardMirror(it) },
                            onDisconnectSmartBoard = { viewModel.disconnectSmartBoard() },
                            onSaveSmartBoardDailyNote = { label, text ->
                                viewModel.saveSmartBoardDailyNote(label, text)
                            },
                            onClearSmartBoardDailyNote = { viewModel.clearSmartBoardDailyNote() },
                            onStartSmartBoardPoll = { title, category, options, showNames ->
                                viewModel.startSmartBoardPoll(title, category, options, showNames)
                            },
                            onSetSmartBoardPollPhase = { viewModel.setSmartBoardPollPhase(it) },
                            onSetSmartBoardPollShowVoterNames = { viewModel.setSmartBoardPollShowVoterNames(it) },
                            onResetSmartBoardPollVotes = { viewModel.resetSmartBoardPollVotes() },
                            onCloseSmartBoardPoll = { viewModel.closeSmartBoardPoll() },
                            onCastFileToBoard = { viewModel.castFileToSmartBoard(it) },
                            onCastUrlOrProgramToBoard = { url, title, isProgram ->
                                viewModel.castUrlToSmartBoard(url, title, isProgram)
                            },
                            onStartAppMirror = { pkg, appName, resCode, resData ->
                                viewModel.startAppScreenMirror(pkg, appName, resCode, resData)
                            },
                            onStopBoardCast = { viewModel.stopSmartBoardCast() },
                            onDeleteStudent = { viewModel.deleteStudent(it) },
                            onDeleteTeacherRoleAndClass = { viewModel.deleteTeacherRoleAndClassroom() },
                            onDeleteEntireAccount = { viewModel.deleteEntireAccount(context) },
                            onLogout = { viewModel.signOut(context) },
                            currentUser = uiState.currentUser,
                            notificationPreferences = uiState.notificationPreferences,
                            onToggleNotificationCategory = { category, enabled ->
                                viewModel.toggleNotificationCategory(category, enabled)
                            },
                            onSetAllNotificationCategories = { enabled ->
                                viewModel.setAllNotificationCategories(enabled)
                            },
                            quietHoursConfig = uiState.quietHoursConfig,
                            deferredQuietCount = uiState.deferredQuietCount,
                            onToggleQuietHours = { viewModel.toggleQuietHours(it) },
                            onUpdateQuietHoursWindow = { sH, sM, eH, eM ->
                                viewModel.updateQuietHoursWindow(sH, sM, eH, eM)
                            },
                            teacherParentDeferralConfig = uiState.teacherParentDeferralConfig,
                            onToggleTeacherParentDeferral = { viewModel.toggleTeacherParentDeferral(it) },
                            onUpdateTeacherParentDeferralWindow = { sH, sM, dH, dM ->
                                viewModel.updateTeacherParentDeferralWindow(sH, sM, dH, dM)
                            },
                            onSyncWebMigrationData = { customJson ->
                                viewModel.syncWebMigrationDataNow(customJson)
                            },
                            onAcademicYearTransition = { plan, onFinished ->
                                viewModel.executeAcademicYearTransition(plan, onFinished)
                            },
                            pendingLibraryRequestsCount = uiState.pendingLibraryRequestsCount
                        )
                    } else {
                        viewModel.resetToRoleSelection()
                    }
                }

                ScreenState.PARENT_PORTAL -> {
                    val students by viewModel.students.collectAsStateWithLifecycle()
                    val linkedStudents = students.filter { it.id in uiState.linkedParentStudentIds && it.isParentLinked }
                    val activeStudent = linkedStudents.firstOrNull { it.id == uiState.activeParentStudentId } ?: linkedStudents.firstOrNull()

                    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
                    DisposableEffect(uiState.linkedParentStudentIds) {
                        viewModel.syncLivePresenceSocket()
                        onDispose {
                            viewModel.markParentOfflineIfFirestoreUsed()
                        }
                    }

                    LaunchedEffect(lifecycleOwner, uiState.linkedParentStudentIds) {
                        lifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
                            viewModel.syncLivePresenceSocket()
                            while (true) {
                                kotlinx.coroutines.delay(com.example.data.model.PRESENCE_FALLBACK_HEARTBEAT_INTERVAL_MS)
                                viewModel.sendParentPresenceHeartbeatIfNeeded()
                            }
                        }
                    }

                    ParentPortalSubScreen(
                        classRoom = uiState.activeClassRoom,
                        allStudents = students,
                        linkedStudents = linkedStudents,
                        activeStudent = activeStudent,
                        announcements = uiState.announcements,
                        chatMessages = uiState.chatMessages,
                        scheduleConfig = uiState.scheduleConfig,
                        scheduleLessons = uiState.scheduleLessons,
                        seatingPlanState = uiState.seatingPlanState,
                        currentUser = uiState.currentUser,
                        notifications = uiState.notifications,
                        isNotificationCenterOpen = uiState.isNotificationCenterOpen,
                        isDarkTheme = uiState.isDarkTheme,
                        onToggleTheme = { viewModel.toggleTheme() },
                        onLinkStudentByCode = { viewModel.linkStudentByParentCode(it) },
                        onUnlinkStudent = { viewModel.unlinkStudentFromParent(it) },
                        onSelectActiveStudent = { viewModel.selectActiveParentStudent(it) },
                        onDeleteRole = { viewModel.deleteParentRole() },
                        onDeleteEntireAccount = { viewModel.deleteEntireAccount(context) },
                        onOpenNotificationCenter = { viewModel.setNotificationCenterOpen(true) },
                        onCloseNotificationCenter = { viewModel.setNotificationCenterOpen(false) },
                        onMarkNotificationAsRead = { viewModel.markNotificationAsRead(it) },
                        onMarkAllNotificationsAsRead = { viewModel.markAllNotificationsAsRead() },
                        onOpenUpdateDialog = { viewModel.openGlobalUpdateDialog(forceCheck = true) },
                        onLogout = { viewModel.signOut(context) },
                        onVotePoll = { aId, oId -> viewModel.votePollOption(aId, oId, uiState.currentUser.fullName.ifBlank { "Veli" }) },
                        onSendChatMessage = { sId, text, replyTo ->
                            viewModel.sendChatMessage(sId, text, false, uiState.currentUser.email, uiState.currentUser.fullName, replyTo = replyTo)
                        },
                        onToggleChatReaction = { msgId, emoji -> viewModel.toggleChatMessageReaction(msgId, emoji) },
                        onMarkAnnouncementRead = { aId -> viewModel.markAnnouncementReadByParent(aId, uiState.currentUser.fullName) },
                        requestedTab = uiState.requestedParentTabName?.let { tabName ->
                            try { ParentPortalTab.valueOf(tabName) } catch (_: Exception) { null }
                        },
                        requestedCommIsChat = uiState.requestedParentCommIsChat,
                        onRequestedTabConsumed = { viewModel.consumeRequestedParentTab() },
                        onCommunicationTabStateChanged = { isComm, isChat ->
                            viewModel.setParentCommunicationScreenState(isComm, isChat)
                        },
                        onMarkChatAsRead = { sId ->
                            viewModel.markChatMessagesAsRead(sId, viewerIsTeacher = false)
                        },
                        onDeleteChatMessagesForMe = { viewModel.deleteChatMessagesForMe(it) },
                        onDeleteChatMessagesForEveryone = { viewModel.deleteChatMessagesForEveryone(it) },
                        onClearChatHistoryForMe = { sId -> viewModel.clearChatHistoryForMe(sId) },
                        hasMoreOlderChatMessages = uiState.hasMoreOlderChatMessages,
                        isLoadingOlderChatMessages = uiState.isLoadingOlderChatMessages,
                        onLoadOlderChatMessages = { viewModel.loadOlderParentChatMessages() },
                        hasMoreOlderAnnouncements = uiState.hasMoreOlderAnnouncements,
                        isLoadingOlderAnnouncements = uiState.isLoadingOlderAnnouncements,
                        onLoadOlderAnnouncements = { viewModel.loadOlderAnnouncements() },
                        notificationPreferences = uiState.notificationPreferences,
                        onToggleNotificationCategory = { category, enabled ->
                            viewModel.toggleNotificationCategory(category, enabled)
                        },
                        onSetAllNotificationCategories = { enabled ->
                            viewModel.setAllNotificationCategories(enabled)
                        },
                        quietHoursConfig = uiState.quietHoursConfig,
                        deferredQuietCount = uiState.deferredQuietCount,
                        onToggleQuietHours = { viewModel.toggleQuietHours(it) },
                        onUpdateQuietHoursWindow = { sH, sM, eH, eM ->
                            viewModel.updateQuietHoursWindow(sH, sM, eH, eM)
                        },
                        onFullscreenFocusModeChanged = { isFullscreen ->
                            isFullscreenQuizFocus = isFullscreen
                        },
                        onUpdateOwnParentPhone = { phone, rel ->
                            viewModel.updateOwnParentPhone(phone, rel)
                        }
                    )
                }
            }

            // 🚀 Canlı Yayınlanan / İndirilen / Doğrudan Kurulan / Kurtarma Gerektiren Güncelleme Banner'ı
            val isBgDownloading = bgUpdateState is BackgroundUpdateState.Downloading && !uiState.isGlobalUpdateDialogOpen
            val isBgInstalling = bgUpdateState is BackgroundUpdateState.Installing && !uiState.isGlobalUpdateDialogOpen
            val isBgReady = bgUpdateState is BackgroundUpdateState.ReadyToInstall && !uiState.isGlobalUpdateDialogOpen
            val isBgAttention = bgUpdateState is BackgroundUpdateState.InstallAttention && !uiState.isGlobalUpdateDialogOpen
            val showBanner = !effectiveQuizFocus && (
                isBgDownloading || isBgInstalling || isBgReady || isBgAttention ||
                    (!uiState.isGlobalUpdateDialogOpen && uiState.availableUpdateInfo?.isUpdateAvailable == true && !uiState.isUpdateBannerDismissed)
                )

            AnimatedVisibility(
                visible = showBanner,
                enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                val readyState = bgUpdateState as? BackgroundUpdateState.ReadyToInstall
                val installingState = bgUpdateState as? BackgroundUpdateState.Installing
                val downloadingState = bgUpdateState as? BackgroundUpdateState.Downloading
                val attentionState = bgUpdateState as? BackgroundUpdateState.InstallAttention
                val updateInfo = installingState?.info ?: attentionState?.info ?: readyState?.info ?: downloadingState?.info ?: uiState.availableUpdateInfo

                updateInfo?.let { info ->
                    val isMandatoryBanner = info.isMandatoryUpdate()
                    val borderAccent = when {
                        attentionState != null -> Color(0xFFF59E0B)
                        readyState != null || installingState != null -> com.example.ui.theme.BirizSuccess
                        isMandatoryBanner -> Color(0xFFF59E0B)
                        else -> com.example.ui.theme.BirizTurquoise
                    }
                    var isNotesExpanded by remember(info.latestVersionCode) { mutableStateOf(false) }
                    val releaseItems = remember(info) { info.parsedReleaseItems() }
                    val isIdleAnnouncement = installingState == null && downloadingState == null && readyState == null && attentionState == null

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = when {
                            attentionState != null || isMandatoryBanner -> Color(0xFF1F1607)
                            uiState.isDarkTheme -> Color(0xFF0A2540)
                            else -> Color(0xFF0B1E36)
                        },
                        border = BorderStroke(1.6.dp, borderAccent),
                        shadowElevation = 12.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize()
                            .testTag("global_app_update_banner")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 11.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = borderAccent.copy(alpha = 0.24f),
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = if (attentionState != null) Icons.Default.Warning else Icons.Default.SystemUpdate,
                                                contentDescription = null,
                                                tint = borderAccent,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        val titleStr = when {
                                            attentionState != null -> if (attentionState.isSignatureMismatch) {
                                                "⚠️ İmza Uyuşmazlığı (v${info.latestVersionName})"
                                            } else {
                                                "⚠️ Kurulum Tamamlanmadı (v${info.latestVersionName})"
                                            }
                                            installingState != null -> "⚙️ BİRİZ v${info.latestVersionName} Yükleyici Açılıyor..."
                                            readyState != null -> "✅ BİRİZ v${info.latestVersionName} Hazır!"
                                            downloadingState != null -> "⬇️ v${info.latestVersionName} Yükleniyor (%${(downloadingState.progress * 100).toInt()})"
                                            isMandatoryBanner -> "🔒 Zorunlu Güncelleme: v${info.latestVersionName}"
                                            else -> "🚀 Yeni Güncelleme: v${info.currentVersionName} → v${info.latestVersionName}"
                                        }
                                        val subStr = when {
                                            attentionState != null -> "Alternatif yükleyici veya Tarayıcıdan İndir için dokunun"
                                            installingState != null -> "Açılan sistem ekranında Yükle / Güncelle butonuna dokunun"
                                            readyState != null -> "Kurulumu tamamlamak için dokunun"
                                            downloadingState != null -> if (downloadingState.totalBytes > 0L) {
                                                "${AppUpdateDownloadController.formatBytesMb(downloadingState.downloadedBytes)} / ${AppUpdateDownloadController.formatBytesMb(downloadingState.totalBytes)} • İndikten sonra kurulur"
                                            } else {
                                                "İndirme tamamlanınca otomatik kurulur"
                                            }
                                            isMandatoryBanner -> info.releaseTitle.ifBlank { "Devam etmek için tek dokunuşla güncelleyin" }
                                            else -> info.releaseTitle.ifBlank { "Tek dokunuşla indir ve otomatik kur" }
                                        }
                                        Text(
                                            text = titleStr,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = subStr,
                                            fontSize = 11.sp,
                                            color = if (attentionState != null || isMandatoryBanner) Color(0xFFFDE68A) else Color(0xFFCBD5E1),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    when {
                                        attentionState != null -> {
                                            Button(
                                                onClick = { viewModel.openGlobalUpdateDialog(info) },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("banner_resolve_update_button")
                                            ) {
                                                Text("Çöz / Kur", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                                            }
                                        }

                                        installingState != null -> {
                                            // Kurulum sistem tarafından açılırken ek pencere açma
                                        }

                                        readyState != null -> {
                                            Button(
                                                onClick = {
                                                    AppUpdateNotificationHelper.cancelUpdateNotification(context)
                                                    AppUpdateDownloadController.launchValidatedInstallFromForeground(
                                                        context = context,
                                                        info = readyState.info,
                                                        apkFile = readyState.apkFile
                                                    )
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = com.example.ui.theme.BirizSuccess),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("banner_install_update_button")
                                            ) {
                                                Text("Şimdi Kur", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                                            }
                                        }

                                        downloadingState != null -> {
                                            IconButton(
                                                onClick = { AppUpdateDownloadController.cancelDownload(context) },
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = "İndirmeyi İptal Et",
                                                    tint = Color(0xFFCBD5E1),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }

                                        else -> {
                                            Button(
                                                onClick = {
                                                    viewModel.startDirectUpdate(context, info)
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = if (isMandatoryBanner) Color(0xFFD97706) else com.example.ui.theme.BirizTurquoise
                                                ),
                                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("banner_start_update_button")
                                            ) {
                                                Text("Güncelle", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                                            }

                                            if (!isMandatoryBanner) {
                                                IconButton(
                                                    onClick = { viewModel.dismissUpdateBanner() },
                                                    modifier = Modifier
                                                        .size(48.dp)
                                                        .testTag("banner_dismiss_update_button")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Close,
                                                        contentDescription = "Kapat",
                                                        tint = Color(0xFF94A3B8),
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (isIdleAnnouncement && releaseItems.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                val visibleItems = if (isNotesExpanded) releaseItems else releaseItems.take(2)
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0x16FFFFFF),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        visibleItems.forEach { item ->
                                            Text(
                                                text = buildAnnotatedString {
                                                    withStyle(SpanStyle(color = com.example.ui.theme.BirizTurquoise, fontWeight = FontWeight.Bold)) {
                                                        append("• ${item.title}: ")
                                                    }
                                                    withStyle(SpanStyle(color = Color(0xFFE2E8F0))) {
                                                        append(item.summary)
                                                    }
                                                },
                                                fontSize = 10.8.sp,
                                                lineHeight = 14.5.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (releaseItems.size > 2) {
                                            Text(
                                                text = if (isNotesExpanded) "▲ Daralt" else "▼ Tüm yenilikler (+${releaseItems.size - 2})",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = com.example.ui.theme.BirizTurquoise,
                                                modifier = Modifier
                                                    .padding(top = 2.dp)
                                                    .clickable { isNotesExpanded = !isNotesExpanded }
                                            )
                                        }
                                    }
                                }
                            }

                            if (downloadingState != null) {
                                Spacer(modifier = Modifier.height(6.dp))
                                if (downloadingState.totalBytes > 0L) {
                                    LinearProgressIndicator(
                                        progress = { downloadingState.progress },
                                        modifier = Modifier.fillMaxWidth().height(4.dp),
                                        color = com.example.ui.theme.BirizTurquoise,
                                        trackColor = Color(0x30FFFFFF)
                                    )
                                } else {
                                    LinearProgressIndicator(
                                        modifier = Modifier.fillMaxWidth().height(4.dp),
                                        color = com.example.ui.theme.BirizTurquoise,
                                        trackColor = Color(0x30FFFFFF)
                                    )
                                }
                            } else if (installingState != null) {
                                Spacer(modifier = Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth().height(4.dp),
                                    color = com.example.ui.theme.BirizSuccess,
                                    trackColor = Color(0x30FFFFFF)
                                )
                            }
                        }
                    }
                }
            }

            val bgMandatoryInfo = when (val st = bgUpdateState) {
                is BackgroundUpdateState.Downloading -> st.info
                is BackgroundUpdateState.ReadyToInstall -> st.info
                is BackgroundUpdateState.Installing -> st.info
                is BackgroundUpdateState.InstallAttention -> st.info
                is BackgroundUpdateState.Failed -> st.info
                else -> null
            }?.takeIf { it.isUpdateAvailable && it.isMandatoryUpdate() }
            val mandatoryUpdateInfo = bgMandatoryInfo
                ?: uiState.availableUpdateInfo?.takeIf { it.isUpdateAvailable && it.isMandatoryUpdate() }
            val isMandatoryBlockingUpdate = mandatoryUpdateInfo != null && !uiState.isDeleting

            // Global Güncelleme Yükleme Penceresi (İsteğe bağlıysa soru çözümünü bölmemek için odak modunda ertelenir; zorunluysa her durumda engeller)
            if ((uiState.isGlobalUpdateDialogOpen && !effectiveQuizFocus) || isMandatoryBlockingUpdate) {
                AppUpdateDialog(
                    isDarkTheme = uiState.isDarkTheme,
                    initialInfo = mandatoryUpdateInfo ?: uiState.availableUpdateInfo,
                    autoStartDownload = uiState.isAutoDownloadOnOpen,
                    onUpdateDiscovered = { viewModel.onManualUpdateDiscovered(it) },
                    onDismiss = { viewModel.dismissGlobalUpdateDialog() }
                )
            }

            // Global Kalıcı Hesap Silme İlerleme Kaplaması (tüm ekranlarda görünür, dokunuşları engeller)
            if (uiState.isDeleting) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x99020617))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (uiState.isDarkTheme) Color(0xFF0F172A) else Color.White,
                        border = BorderStroke(1.dp, Color(0xFFDC2626).copy(alpha = 0.5f)),
                        shadowElevation = 16.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 32.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(
                                color = Color(0xFFDC2626),
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = "Hesap Kalıcı Olarak Siliniyor",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (uiState.isDarkTheme) Color.White else BirizNavyPrimary
                            )
                            Text(
                                text = uiState.deletingStatusMessage,
                                fontSize = 12.5.sp,
                                color = if (uiState.isDarkTheme) Color(0xFFCBD5E1) else Color(0xFF475569),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}
