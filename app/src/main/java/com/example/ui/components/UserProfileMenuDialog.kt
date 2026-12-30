package com.example.ui.components

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import com.example.BuildConfig
import com.example.data.model.ClassRoom
import com.example.data.model.Student
import com.example.data.model.UserRole
import com.example.ui.screens.CommDesignTokens
import com.example.ui.screens.CommGradientActionButton
import com.example.ui.screens.CommIconActionButton
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizDarkCardBorder
import com.example.ui.theme.BirizError
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizSuccess
import com.example.ui.theme.BirizTurquoise
import com.example.ui.viewmodel.AuthenticatedUser
import com.example.util.AcademicYearTransitionHelper
import com.example.util.AppUpdateManager
import com.example.util.FullClassArchiveExcelHelper
import com.example.util.NotificationCategory
import com.example.util.NotificationPreferencesHelper
import com.example.util.ParentNotificationDeferralConfig
import com.example.util.QuietHoursConfig
import com.example.util.UpdateInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class ProfileMenuScreen {
    DROPDOWN_MENU,
    PROFILE_INFO,
    NOTIFICATION_PREFS,
    VERSION_INFO,
    EXIT_OPTIONS,
    CONFIRM_DELETE_ROLE,
    CONFIRM_DELETE_ACCOUNT
}

private fun exitAppGracefully(context: Context) {
    var ctx: Context? = context
    while (ctx is ContextWrapper) {
        if (ctx is Activity) {
            ctx.finishAffinity()
            return
        }
        ctx = ctx.baseContext
    }
}

@Composable
fun UserAvatarCircle(
    user: AuthenticatedUser,
    isDarkTheme: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 34.dp
) {
    Surface(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .clickable { onClick() }
            .testTag("user_avatar_circle"),
        shape = CircleShape,
        color = if (isDarkTheme) Color(0x35334E68) else Color(0x20FFFFFF),
        border = BorderStroke(1.5.dp, if (isDarkTheme) BirizTurquoise.copy(alpha = 0.7f) else Color(0x66FFFFFF))
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (!user.photoUrl.isNullOrBlank()) {
                SubcomposeAsyncImage(
                    model = user.photoUrl,
                    contentDescription = "Kullanıcı Profil Resmi",
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop,
                    loading = { AvatarInitialsFallback(initials = user.avatarInitials, size = size) },
                    error = { AvatarInitialsFallback(initials = user.avatarInitials, size = size) }
                )
            } else {
                AvatarInitialsFallback(initials = user.avatarInitials, size = size)
            }
        }
    }
}

@Composable
private fun AvatarInitialsFallback(initials: String, size: Dp) {
    Surface(
        shape = CircleShape,
        color = BirizAmber,
        modifier = Modifier.fillMaxSize()
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = initials.ifBlank { "B" },
                fontSize = (size.value * 0.4).sp,
                fontWeight = FontWeight.Black,
                color = Color.White
            )
        }
    }
}

@Composable
fun UserProfileMenuDialog(
    currentUser: AuthenticatedUser,
    currentRole: UserRole,
    classRoom: ClassRoom?,
    linkedStudents: List<Student> = emptyList(),
    isDarkTheme: Boolean,
    notificationPreferences: Map<String, Boolean> = NotificationPreferencesHelper.defaultPreferences(),
    onToggleNotificationCategory: (NotificationCategory, Boolean) -> Unit = { _, _ -> },
    onSetAllNotificationCategories: (Boolean) -> Unit = {},
    quietHoursConfig: QuietHoursConfig = QuietHoursConfig(),
    deferredQuietCount: Int = 0,
    onToggleQuietHours: (Boolean) -> Unit = {},
    onUpdateQuietHoursWindow: (Int, Int, Int, Int) -> Unit = { _, _, _, _ -> },
    teacherParentDeferralConfig: ParentNotificationDeferralConfig = classRoom?.parentNotificationDeferral ?: ParentNotificationDeferralConfig(),
    onToggleTeacherParentDeferral: (Boolean) -> Unit = {},
    onUpdateTeacherParentDeferralWindow: (Int, Int, Int, Int) -> Unit = { _, _, _, _ -> },
    onToggleTheme: () -> Unit,
    onDeleteRole: () -> Unit,
    onDeleteEntireAccount: () -> Unit,
    onCheckUpdate: () -> Unit = {},
    onLogout: () -> Unit,
    onDismissRequest: () -> Unit,
    activeParentStudentId: String? = null,
    onSelectParentStudent: ((String) -> Unit)? = null,
    onAddParentStudentClick: (() -> Unit)? = null,
    onUnlinkParentStudentClick: ((Student) -> Unit)? = null,
    onOpenAcademicYearWizard: (() -> Unit)? = null,
    onUpdateOwnParentPhone: ((phone: String, relationship: String?) -> Unit)? = null
) {
    val context = LocalContext.current
    val menuScope = rememberCoroutineScope()
    var activeScreen by remember { mutableStateOf(ProfileMenuScreen.DROPDOWN_MENU) }
    var showParentQrDialog by remember { mutableStateOf(false) }
    var showUserGuideDialog by remember { mutableStateOf(false) }
    var isExitQuickExpanded by remember { mutableStateOf(false) }
    var isExportingClassArchive by remember { mutableStateOf(false) }

    val triggerFullClassArchiveExport: () -> Unit = {
        val targetClass = classRoom
        if (targetClass != null && !isExportingClassArchive) {
            isExportingClassArchive = true
            menuScope.launch {
                val exportOutcome = withContext(Dispatchers.IO) {
                    runCatching {
                        FullClassArchiveExcelHelper.exportFullClassArchive(
                            context = context,
                            classRoom = targetClass,
                            students = linkedStudents
                        )
                    }
                }
                isExportingClassArchive = false
                exportOutcome.onSuccess { res ->
                    val dlNote = if (res.savedToDownloads) "İndirilenler/BIRIZ klasörüne kaydedildi • " else ""
                    Toast.makeText(
                        context,
                        "${dlNote}${res.studentCount} öğrenci, ${res.bookCount} kitap, ${res.questionBankCount} soru yedeklendi.",
                        Toast.LENGTH_LONG
                    ).show()
                    FullClassArchiveExcelHelper.shareArchiveExcel(
                        context = context,
                        result = res,
                        classLabel = "${targetClass.gradeLevel}/${targetClass.section}"
                    )
                }.onFailure { err ->
                    Toast.makeText(
                        context,
                        "Excel yedeği oluşturulamadı: ${err.localizedMessage ?: "Hata"}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    val displayName = remember(currentUser, classRoom, currentRole) {
        if (currentRole == UserRole.TEACHER && !classRoom?.teacherName.isNullOrBlank() &&
            (currentUser.fullName.isBlank() || currentUser.fullName == "Öğretmen")
        ) {
            classRoom!!.teacherName
        } else if (currentUser.fullName.isBlank() || currentUser.fullName == "Öğretmen") {
            currentUser.email.substringBefore("@").replace(".", " ").split(" ")
                .filter { it.isNotBlank() }
                .joinToString(" ") { it.replaceFirstChar { c -> c.uppercaseChar() } }
                .ifBlank { if (currentRole == UserRole.TEACHER) "Sınıf Öğretmeni" else "Öğrenci Velisi" }
        } else {
            currentUser.fullName
        }
    }

    val displayEmail = remember(currentUser, classRoom) {
        currentUser.email.ifBlank {
            classRoom?.teacherEmail?.ifBlank { "cihan.ozel10@gmail.com" } ?: "cihan.ozel10@gmail.com"
        }
    }

    val roleCategories = remember(currentRole) { NotificationCategory.categoriesForRole(currentRole) }
    val activeCategoryCount = remember(notificationPreferences, roleCategories) {
        roleCategories.count { NotificationPreferencesHelper.isCategoryEnabled(notificationPreferences, it) }
    }

    when (activeScreen) {
        // =========================================================================
        // 1. PROFİL RESMİNE TIKLAYINCA SAĞ ÜSTTE AÇILAN STÜDYO MENÜSÜ
        // =========================================================================
        ProfileMenuScreen.DROPDOWN_MENU -> {
            Dialog(
                onDismissRequest = onDismissRequest,
                properties = DialogProperties(
                    usePlatformDefaultWidth = false,
                    dismissOnBackPress = true,
                    dismissOnClickOutside = true
                )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.30f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onDismissRequest() }
                        .padding(top = 54.dp, end = 12.dp, start = 12.dp, bottom = 16.dp),
                    contentAlignment = Alignment.TopEnd
                ) {
                    Surface(
                        modifier = Modifier
                            .widthIn(min = 304.dp, max = 358.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { /* Menü içi tıklamalar arka planı kapatmasın */ }
                            .testTag("user_profile_menu_dialog"),
                        shape = RoundedCornerShape(26.dp),
                        color = CommDesignTokens.dialogSurface(isDarkTheme),
                        shadowElevation = 20.dp,
                        border = BorderStroke(
                            1.dp,
                            if (isDarkTheme) BirizTurquoise.copy(alpha = 0.42f) else Color(0xFFCBD5E1)
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                        ) {
                            // --- LUMINOUS OCEAN-TEAL KULLANICI BAŞLIĞI ---
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(CommDesignTokens.heroGradient(isDarkTheme))
                                    .drawBehind {
                                        drawCircle(
                                            color = Color.White.copy(alpha = 0.09f),
                                            radius = size.height * 0.9f,
                                            center = Offset(size.width * 0.90f, size.height * 0.14f)
                                        )
                                        drawCircle(
                                            color = CommDesignTokens.TurquoiseGlow.copy(alpha = 0.10f),
                                            radius = size.height * 0.6f,
                                            center = Offset(size.width * 0.10f, size.height * 1.05f)
                                        )
                                    }
                                    .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box {
                                        Surface(
                                            shape = CircleShape,
                                            color = BirizAmber,
                                            border = BorderStroke(2.dp, Color(0xFF5EEAD4)),
                                            modifier = Modifier.size(46.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                if (!currentUser.photoUrl.isNullOrBlank()) {
                                                    AsyncImage(
                                                        model = currentUser.photoUrl,
                                                        contentDescription = "Profil Resmi",
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .clip(CircleShape),
                                                        contentScale = ContentScale.Crop,
                                                        error = rememberVectorPainter(Icons.Default.Person),
                                                        placeholder = rememberVectorPainter(Icons.Default.Person)
                                                    )
                                                } else {
                                                    Text(
                                                        text = currentUser.avatarInitials.ifBlank { "B" },
                                                        fontSize = 17.sp,
                                                        fontWeight = FontWeight.Black,
                                                        color = Color.White
                                                    )
                                                }
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(Color.White)
                                                .padding(2.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFF10B981))
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(11.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = displayName,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = displayEmail,
                                            fontSize = 11.sp,
                                            color = Color.White.copy(alpha = 0.78f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Surface(
                                            shape = RoundedCornerShape(7.dp),
                                            color = Color.White.copy(alpha = 0.16f)
                                        ) {
                                            Text(
                                                text = if (currentRole == UserRole.TEACHER) {
                                                    "Öğretmen" + (classRoom?.let { " • ${it.gradeLevel}/${it.section}" } ?: "")
                                                } else {
                                                    "Veli" + (if (linkedStudents.isNotEmpty()) " • ${linkedStudents.size} Öğrenci" else "")
                                                },
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color(0xFF99F6E4),
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        AppUserGuideIconButton(
                                            onClick = { showUserGuideDialog = true },
                                            showLabel = false,
                                            testTagName = "profile_header_user_guide_button"
                                        )
                                        CommIconActionButton(
                                            icon = Icons.Default.Close,
                                            contentDescription = "Menüyü Kapat",
                                            onClick = onDismissRequest,
                                            tint = Color.White,
                                            containerColor = Color.White.copy(alpha = 0.14f),
                                            visualSize = 34.dp,
                                            iconSize = 18.dp
                                        )
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // --- 1. TEMA GEÇİŞ KARTI (48.dp+) ---
                                Surface(
                                    onClick = { onToggleTheme() },
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isDarkTheme) Color(0xFF1A2438) else Color(0xFFFFFBEB),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isDarkTheme) BirizAmber.copy(alpha = 0.42f) else Color(0xFFFDE68A)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 54.dp)
                                        .testTag("profile_menu_theme_toggle")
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
                                                .background(BirizAmber)
                                        )
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(11.dp),
                                                    color = BirizAmber.copy(alpha = if (isDarkTheme) 0.22f else 0.16f),
                                                    modifier = Modifier.size(36.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = if (isDarkTheme) Icons.Default.DarkMode else Icons.Default.LightMode,
                                                            contentDescription = "Tema Değiştir",
                                                            tint = if (isDarkTheme) BirizAmber else Color(0xFFD97706),
                                                            modifier = Modifier.size(19.dp)
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Column {
                                                    Text(
                                                        text = "Görünüm",
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = CommDesignTokens.primaryText(isDarkTheme)
                                                    )
                                                    Text(
                                                        text = if (isDarkTheme) "Koyu Tema" else "Açık Tema",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = if (isDarkTheme) Color(0xFFFBBF24) else Color(0xFFB45309)
                                                    )
                                                }
                                            }

                                            Surface(
                                                shape = RoundedCornerShape(20.dp),
                                                color = if (isDarkTheme) BirizAmber else BirizNavyPrimary
                                            ) {
                                                Text(
                                                    text = if (isDarkTheme) "Koyu" else "Açık",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                // --- 2. PROFİL BİLGİLERİ ---
                                DropdownMenuActionItem(
                                    icon = Icons.Default.Person,
                                    accentColor = BirizTurquoise,
                                    title = "Profil Bilgileri",
                                    subtitle = if (currentRole == UserRole.TEACHER) {
                                        classRoom?.let { "${it.gradeLevel}/${it.section} • Hesap & Rol" } ?: "Hesap ve rol yönetimi"
                                    } else {
                                        "${linkedStudents.size} öğrenci • Hesap & Rol"
                                    },
                                    isDarkTheme = isDarkTheme,
                                    testTag = "profile_menu_item_profile_info",
                                    onClick = { activeScreen = ProfileMenuScreen.PROFILE_INFO }
                                )

                                // --- 2b. YENİ EĞİTİM YILINA GEÇİŞ SİHİRBAZI (ÖĞRETMEN) ---
                                if (currentRole == UserRole.TEACHER && classRoom != null && onOpenAcademicYearWizard != null) {
                                    val nextSuggestedGrade = AcademicYearTransitionHelper.suggestNextGradeLevel(classRoom.gradeLevel)
                                    DropdownMenuActionItem(
                                        icon = Icons.Default.School,
                                        accentColor = Color(0xFF7C3AED),
                                        title = "Yeni Eğitim Yılı",
                                        subtitle = "Sınıfı yükselt & dönemi arşivle",
                                        badgeText = "${classRoom.gradeLevel}/${classRoom.section}→$nextSuggestedGrade/${classRoom.section}",
                                        isDarkTheme = isDarkTheme,
                                        testTag = "profile_menu_item_academic_year_wizard",
                                        onClick = { onOpenAcademicYearWizard() }
                                    )
                                }

                                // --- 2c. TAM SINIF EXCEL YEDEĞİ (ÖĞRETMEN) ---
                                if (currentRole == UserRole.TEACHER && classRoom != null) {
                                    DropdownMenuActionItem(
                                        icon = Icons.Default.Download,
                                        accentColor = CommDesignTokens.Emerald,
                                        title = if (isExportingClassArchive) "Yedek Hazırlanıyor..." else "Tam Sınıf Excel Yedeği",
                                        subtitle = "Öğrenci, kitaplık, yıldız & sorular",
                                        badgeText = "5 Sekme",
                                        isDarkTheme = isDarkTheme,
                                        testTag = "profile_menu_item_full_class_archive",
                                        onClick = { triggerFullClassArchiveExport() }
                                    )
                                }

                                // --- 3. BİLDİRİM TERCİHLERİ ---
                                DropdownMenuActionItem(
                                    icon = Icons.Default.Notifications,
                                    accentColor = CommDesignTokens.Sky,
                                    title = "Bildirim Tercihleri",
                                    subtitle = if (quietHoursConfig.enabled) "Sessiz saatler açık" else "Kategori & zaman ayarları",
                                    badgeText = "$activeCategoryCount/${roleCategories.size}",
                                    isDarkTheme = isDarkTheme,
                                    testTag = "profile_notification_prefs_toggle",
                                    onClick = { activeScreen = ProfileMenuScreen.NOTIFICATION_PREFS }
                                )

                                // --- 4. SÜRÜM BİLGİSİ ---
                                DropdownMenuActionItem(
                                    icon = Icons.Default.SystemUpdate,
                                    accentColor = CommDesignTokens.EmeraldBright,
                                    title = "Sürüm & Güncelleme",
                                    subtitle = "Yeni sürüm denetle",
                                    badgeText = "v${BuildConfig.VERSION_NAME}",
                                    isDarkTheme = isDarkTheme,
                                    testTag = "profile_check_update_button",
                                    onClick = { activeScreen = ProfileMenuScreen.VERSION_INFO }
                                )

                                HorizontalDivider(
                                    color = CommDesignTokens.cardBorder(isDarkTheme),
                                    modifier = Modifier.padding(vertical = 2.dp)
                                )

                                // --- 5. ÇIKIŞ KARTI (48.dp+ AKSİYONLAR) ---
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isDarkTheme) Color(0xFF281319) else Color(0xFFFEF2F2),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isDarkTheme) Color(0xFF7F1D1D) else Color(0xFFFECACA)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 52.dp)
                                                .clickable { isExitQuickExpanded = !isExitQuickExpanded }
                                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                                .testTag("profile_menu_item_exit"),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(11.dp),
                                                    color = BirizError.copy(alpha = 0.16f),
                                                    modifier = Modifier.size(36.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = Icons.AutoMirrored.Filled.Logout,
                                                            contentDescription = "Çıkış",
                                                            tint = BirizError,
                                                            modifier = Modifier.size(19.dp)
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Column {
                                                    Text(
                                                        text = "Çıkış",
                                                        fontSize = 13.5.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = if (isDarkTheme) Color(0xFFFCA5A5) else Color(0xFFB91C1C)
                                                    )
                                                    Text(
                                                        text = "Kapat veya oturumu sonlandır",
                                                        fontSize = 11.sp,
                                                        color = if (isDarkTheme) Color(0xFFF87171) else Color(0xFF991B1B)
                                                    )
                                                }
                                            }

                                            Icon(
                                                imageVector = if (isExitQuickExpanded) {
                                                    Icons.Default.KeyboardArrowDown
                                                } else {
                                                    Icons.AutoMirrored.Filled.KeyboardArrowRight
                                                },
                                                contentDescription = null,
                                                tint = if (isDarkTheme) Color(0xFFFCA5A5) else BirizError
                                            )
                                        }

                                        AnimatedVisibility(
                                            visible = isExitQuickExpanded,
                                            enter = expandVertically() + fadeIn(),
                                            exit = shrinkVertically() + fadeOut()
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                CommGradientActionButton(
                                                    text = "Uygulamadan Çıkış",
                                                    icon = Icons.Default.PowerSettingsNew,
                                                    gradient = CommDesignTokens.heroGradient(isDarkTheme),
                                                    onClick = {
                                                        onDismissRequest()
                                                        exitAppGracefully(context)
                                                    },
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("profile_exit_app_button")
                                                )

                                                CommGradientActionButton(
                                                    text = "Hesabı Kapat Çık",
                                                    icon = Icons.AutoMirrored.Filled.Logout,
                                                    gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                                                    onClick = {
                                                        onDismissRequest()
                                                        onLogout()
                                                    },
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("profile_logout_button")
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // =========================================================================
        // 2. PROFİL BİLGİLERİ PENCERESİ
        // =========================================================================
        ProfileMenuScreen.PROFILE_INFO -> {
            ProfileSubModalScaffold(
                title = "Profil Bilgileri",
                subtitle = if (currentRole == UserRole.TEACHER) "Öğretmen Profili & Sınıf" else "Veli Profili & Öğrenciler",
                icon = Icons.Default.Person,
                headerGradient = CommDesignTokens.heroGradient(isDarkTheme),
                isDarkTheme = isDarkTheme,
                onBackToMenu = { activeScreen = ProfileMenuScreen.DROPDOWN_MENU },
                onCloseAll = onDismissRequest
            ) {
                // 2.1. Kimlik Kartı
                ProfileSubSectionCard(
                    accentColor = BirizTurquoise,
                    isDarkTheme = isDarkTheme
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
                                color = BirizAmber,
                                border = BorderStroke(1.5.dp, BirizTurquoise),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (!currentUser.photoUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = currentUser.photoUrl,
                                            contentDescription = "Profil",
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(CircleShape),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else {
                                        Text(
                                            text = currentUser.avatarInitials.ifBlank { "B" },
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Black,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = displayName,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = CommDesignTokens.primaryText(isDarkTheme),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (currentRole == UserRole.TEACHER) "Sınıf Öğretmeni" else "Öğrenci Velisi",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BirizTurquoise
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = BirizSuccess.copy(alpha = 0.15f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = BirizSuccess,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Aktif",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BirizSuccess
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = CommDesignTokens.cardBorder(isDarkTheme))

                    ProfileInfoKeyValueRow("Ad Soyad", displayName, isDarkTheme)
                    ProfileInfoKeyValueRow(
                        label = "E-posta",
                        value = displayEmail,
                        isDarkTheme = isDarkTheme,
                        onCopy = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("E-posta", displayEmail))
                            Toast.makeText(context, "E-posta kopyalandı", Toast.LENGTH_SHORT).show()
                        }
                    )
                    ProfileInfoKeyValueRow(
                        label = "Güvenlik",
                        value = "Google Bağlı • KVKK",
                        valueColor = BirizSuccess,
                        isDarkTheme = isDarkTheme
                    )
                }

                // 2.1b. Veli İletişim Telefonu (Her veli hesabı için tek numara — İsteğe Bağlı & 0 Ekstra Okuma)
                if (currentRole == UserRole.PARENT && onUpdateOwnParentPhone != null && linkedStudents.isNotEmpty()) {
                    val existingAccount = remember(linkedStudents, currentUser.email) {
                        linkedStudents.firstNotNullOfOrNull { s ->
                            s.allLinkedParents.firstOrNull { it.email.equals(currentUser.email, ignoreCase = true) }
                        }
                    }
                    val savedPhoneRaw = remember(existingAccount, linkedStudents) {
                        existingAccount?.phone?.trim()?.takeIf { it.isNotBlank() }
                            ?: linkedStudents.firstNotNullOfOrNull { s ->
                                if (s.allLinkedParents.size <= 1) {
                                    s.parentPhone?.trim()?.takeIf { p -> p.isNotBlank() }
                                } else null
                            }
                            ?: ""
                    }
                    val savedDisplayPhone = remember(savedPhoneRaw) {
                        if (savedPhoneRaw.isBlank()) ""
                        else com.example.util.DirectWhatsAppHelper.formatPhoneForDisplay(savedPhoneRaw)
                    }
                    val savedRel = remember(existingAccount) {
                        existingAccount?.relationship?.trim()?.takeIf { it.isNotBlank() } ?: "Veli"
                    }
                    val hasSavedPhone = savedDisplayPhone.isNotBlank()

                    var isEditingPhone by remember(savedDisplayPhone) { mutableStateOf(false) }
                    var confirmDeletePhone by remember(savedDisplayPhone) { mutableStateOf(false) }
                    var phoneInput by remember(savedDisplayPhone, isEditingPhone) {
                        val initText = if (isEditingPhone) {
                            com.example.util.DirectWhatsAppHelper.formatPhoneInputLive(savedDisplayPhone)
                        } else ""
                        mutableStateOf(TextFieldValue(initText, TextRange(initText.length)))
                    }
                    var selectedRelationship by remember(savedRel, isEditingPhone) {
                        mutableStateOf(savedRel)
                    }
                    var phoneError by remember { mutableStateOf<String?>(null) }

                    ProfileSubSectionCard(
                        accentColor = CommDesignTokens.Emerald,
                        isDarkTheme = isDarkTheme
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
                                Icon(
                                    imageVector = Icons.Default.Phone,
                                    contentDescription = null,
                                    tint = CommDesignTokens.Emerald,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "İletişim Numaram",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = CommDesignTokens.primaryText(isDarkTheme)
                                )
                            }
                            if (hasSavedPhone && !isEditingPhone) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = CommDesignTokens.Emerald.copy(alpha = if (isDarkTheme) 0.24f else 0.14f),
                                    border = BorderStroke(1.dp, CommDesignTokens.Emerald.copy(alpha = 0.45f)),
                                    modifier = Modifier.testTag("parent_profile_phone_saved_badge")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = CommDesignTokens.Emerald,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = "Kaydedildi",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = CommDesignTokens.Emerald
                                        )
                                    }
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = CommDesignTokens.Emerald.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = "Sadece Öğretmen",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = CommDesignTokens.Emerald,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        if (hasSavedPhone && !isEditingPhone) {
                            // KAYITLI GÖRÜNÜM (salt okunur — düzenleme ve silme tuşları yanında)
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = CommDesignTokens.Emerald.copy(alpha = if (isDarkTheme) 0.16f else 0.08f),
                                border = BorderStroke(
                                    1.2.dp,
                                    CommDesignTokens.Emerald.copy(alpha = if (isDarkTheme) 0.50f else 0.42f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("parent_profile_phone_saved_card")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .background(
                                                    CommDesignTokens.Emerald.copy(alpha = if (isDarkTheme) 0.25f else 0.16f),
                                                    CircleShape
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = CommDesignTokens.Emerald,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = savedRel,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = CommDesignTokens.secondaryText(isDarkTheme),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = savedDisplayPhone,
                                                fontSize = 14.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                                color = CommDesignTokens.primaryText(isDarkTheme),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                confirmDeletePhone = false
                                                phoneError = null
                                                val editFormatted = com.example.util.DirectWhatsAppHelper.formatPhoneInputLive(savedDisplayPhone)
                                                phoneInput = TextFieldValue(editFormatted, TextRange(editFormatted.length))
                                                selectedRelationship = savedRel
                                                isEditingPhone = true
                                            },
                                            modifier = Modifier.testTag("parent_profile_phone_edit_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = "Numarayı düzenle",
                                                tint = CommDesignTokens.Emerald,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { confirmDeletePhone = !confirmDeletePhone },
                                            modifier = Modifier.testTag("parent_profile_phone_delete_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = "Numarayı sil",
                                                tint = BirizError,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            AnimatedVisibility(visible = confirmDeletePhone) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = BirizError.copy(alpha = if (isDarkTheme) 0.16f else 0.08f),
                                    border = BorderStroke(1.dp, BirizError.copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "Kayıtlı telefon numaranız profilinizden kaldırılsın mı?",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = CommDesignTokens.primaryText(isDarkTheme)
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = { confirmDeletePhone = false },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                            ) {
                                                Text("Vazgeç", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                            Button(
                                                onClick = {
                                                    confirmDeletePhone = false
                                                    phoneError = null
                                                    onUpdateOwnParentPhone("", savedRel)
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = BirizError,
                                                    contentColor = Color.White
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("parent_profile_phone_confirm_delete_button")
                                            ) {
                                                Text("Evet, Sil", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                                            }
                                        }
                                    }
                                }
                            }

                            Text(
                                text = "Bu numara yalnızca çocuğunuzun öğretmeni tarafından görülür. Her veli hesabı için tek numara kaydedilir.",
                                fontSize = 10.5.sp,
                                lineHeight = 14.sp,
                                color = CommDesignTokens.secondaryText(isDarkTheme)
                            )
                        } else {
                            // EKLEME / DÜZENLEME FORMU
                            Text(
                                text = if (isEditingPhone) {
                                    "Kayıtlı numaranızı veya yakınlık bilginizi güncelleyebilirsiniz."
                                } else {
                                    "Öğretmeninizin sınav analiz karnesi (PDF) ve bireysel bilgilendirmeleri WhatsApp'tan ulaştırabilmesi için isteğe bağlı 1 numara ekleyebilirsiniz. Diğer veliler göremez."
                                },
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                color = CommDesignTokens.secondaryText(isDarkTheme)
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf("Anne", "Baba", "Veli").forEach { rel ->
                                    val isSel = selectedRelationship.equals(rel, ignoreCase = true)
                                    Surface(
                                        onClick = { selectedRelationship = rel },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isSel) {
                                            CommDesignTokens.Emerald.copy(alpha = if (isDarkTheme) 0.28f else 0.16f)
                                        } else {
                                            if (isDarkTheme) Color(0xFF0F172A) else Color(0xFFF8FAFC)
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            if (isSel) CommDesignTokens.Emerald else CommDesignTokens.cardBorder(isDarkTheme)
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("parent_profile_rel_${rel.lowercase()}")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = rel,
                                                fontSize = 12.sp,
                                                fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                color = if (isSel) CommDesignTokens.Emerald else CommDesignTokens.primaryText(isDarkTheme)
                                            )
                                        }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = phoneInput,
                                onValueChange = { incoming ->
                                    val (formatted, cursor) = com.example.util.DirectWhatsAppHelper.formatPhoneInputWithCursor(
                                        previousFormatted = phoneInput.text,
                                        newRaw = incoming.text,
                                        newCursorIndex = incoming.selection.end
                                    )
                                    phoneInput = TextFieldValue(
                                        text = formatted,
                                        selection = TextRange(cursor.coerceIn(0, formatted.length))
                                    )
                                    phoneError = null
                                },
                                label = { Text("Cep Telefonu (ör. 0506 381 41 41)", fontSize = 12.sp) },
                                singleLine = true,
                                isError = phoneError != null,
                                supportingText = {
                                    Text(
                                        text = phoneError ?: "Her veli kullanıcısı için yalnızca 1 numara kaydedilebilir.",
                                        fontSize = 11.sp
                                    )
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CommDesignTokens.Emerald,
                                    focusedLabelColor = CommDesignTokens.Emerald
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("parent_profile_phone_input")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (hasSavedPhone) {
                                    OutlinedButton(
                                        onClick = {
                                            phoneError = null
                                            isEditingPhone = false
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(0.85f)
                                            .heightIn(min = 48.dp)
                                            .testTag("parent_profile_phone_cancel_edit_button")
                                    ) {
                                        Text(
                                            text = "Vazgeç",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Button(
                                    onClick = {
                                        val normalizedLive = com.example.util.DirectWhatsAppHelper.formatPhoneInputLive(phoneInput.text)
                                        if (normalizedLive.isEmpty() || !com.example.util.DirectWhatsAppHelper.isValidPhone(normalizedLive)) {
                                            phoneError = "Geçerli bir telefon numarası girin (ör. 0506 381 41 41)."
                                            return@Button
                                        }
                                        val formatted = com.example.util.DirectWhatsAppHelper.formatPhoneForDisplay(normalizedLive)
                                        onUpdateOwnParentPhone(formatted, selectedRelationship)
                                        isEditingPhone = false
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = CommDesignTokens.Emerald,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .weight(1.15f)
                                        .heightIn(min = 48.dp)
                                        .testTag("parent_profile_phone_save_button")
                                ) {
                                    Text(
                                        text = if (hasSavedPhone) "Güncelle" else "Numarayı Kaydet",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                }

                // 2.2. Role Göre Sınıf / Öğrenci Kartı
                ProfileSubSectionCard(
                    accentColor = CommDesignTokens.Sky,
                    isDarkTheme = isDarkTheme
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.School,
                                contentDescription = null,
                                tint = CommDesignTokens.Sky,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (currentRole == UserRole.TEACHER) {
                                    "Tanımlı Sınıf"
                                } else {
                                    "Bağlı Öğrenciler (${linkedStudents.size})"
                                },
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = CommDesignTokens.primaryText(isDarkTheme)
                            )
                        }

                        if (currentRole == UserRole.PARENT && onAddParentStudentClick != null) {
                            Surface(
                                onClick = { onAddParentStudentClick() },
                                shape = RoundedCornerShape(10.dp),
                                color = BirizTurquoise,
                                modifier = Modifier.heightIn(min = 38.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = "Öğrenci Ekle",
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Ekle",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }

                    if (currentRole == UserRole.TEACHER) {
                        if (classRoom != null) {
                            val girlsCount = linkedStudents.count { it.gender.equals("Kız", ignoreCase = true) }
                            val boysCount = linkedStudents.size - girlsCount
                            ProfileInfoKeyValueRow("Okul", classRoom.schoolName, isDarkTheme)
                            ProfileInfoKeyValueRow("Konum", "${classRoom.cityName} / ${classRoom.districtName}", isDarkTheme)
                            ProfileInfoKeyValueRow("Şube", "${classRoom.gradeLevel}/${classRoom.section}", isDarkTheme)
                            ProfileInfoKeyValueRow(
                                label = "Mevcut",
                                value = if (linkedStudents.isNotEmpty()) {
                                    "${linkedStudents.size} ($girlsCount Kız, $boysCount Erkek)"
                                } else {
                                    "Henüz öğrenci yok"
                                },
                                isDarkTheme = isDarkTheme
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            OutlinedButton(
                                onClick = { showParentQrDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.2.dp, if (isDarkTheme) BirizTurquoise else BirizNavyPrimary)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.QrCode2,
                                    contentDescription = null,
                                    tint = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Veli İndirme Karekodu",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                                )
                            }

                            if (onOpenAcademicYearWizard != null) {
                                val nextSuggestedGrade = AcademicYearTransitionHelper.suggestNextGradeLevel(classRoom.gradeLevel)
                                CommGradientActionButton(
                                    text = "Yeni Eğitim Yılı (${classRoom.gradeLevel}/${classRoom.section} → $nextSuggestedGrade/${classRoom.section})",
                                    icon = Icons.Default.School,
                                    gradient = CommDesignTokens.violetGradient(isDarkTheme),
                                    onClick = { onOpenAcademicYearWizard() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("profile_info_academic_year_wizard_button")
                                )
                            }

                            OutlinedButton(
                                onClick = { triggerFullClassArchiveExport() },
                                enabled = !isExportingClassArchive,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("profile_info_full_class_archive_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.2.dp, CommDesignTokens.Emerald.copy(alpha = 0.65f))
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Download,
                                    contentDescription = null,
                                    tint = if (isDarkTheme) Color(0xFF34D399) else CommDesignTokens.Emerald,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isExportingClassArchive) "Excel Yedeği Hazırlanıyor..." else "Tam Sınıf Excel Yedeği",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDarkTheme) Color(0xFF6EE7B7) else CommDesignTokens.Emerald
                                )
                            }
                        } else {
                            Text(
                                text = "Tanımlı sınıf bulunmuyor.",
                                fontSize = 12.sp,
                                color = CommDesignTokens.secondaryText(isDarkTheme)
                            )
                        }
                    } else {
                        if (linkedStudents.isNotEmpty()) {
                            linkedStudents.forEach { student ->
                                val isSelected = activeParentStudentId == student.id
                                val isGirl = student.gender.equals("Kız", ignoreCase = true)
                                Surface(
                                    onClick = { onSelectParentStudent?.invoke(student.id) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isDarkTheme) {
                                        if (isSelected) Color(0xFF16304B) else Color(0xFF0F172A)
                                    } else {
                                        if (isGirl) Color(0xFFFFF1F5) else Color(0xFFF0F9FF)
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSelected) BirizTurquoise else if (isGirl) Color(0xFFFBCFE8) else Color(0xFFBAE6FD)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(text = if (isGirl) "👧" else "👦", fontSize = 20.sp)
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column {
                                                Text(
                                                    text = "${student.fullName} (#${student.studentNumber})",
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = CommDesignTokens.primaryText(isDarkTheme)
                                                )
                                                Text(
                                                    text = classRoom?.let {
                                                        "${it.schoolName} • ${it.gradeLevel}/${it.section}"
                                                    } ?: "Sınıf Kayıtlı",
                                                    fontSize = 11.sp,
                                                    color = CommDesignTokens.secondaryText(isDarkTheme)
                                                )
                                            }
                                        }

                                        if (onUnlinkParentStudentClick != null) {
                                            IconButton(onClick = { onUnlinkParentStudentClick(student) }) {
                                                Icon(
                                                    imageVector = Icons.Default.DeleteOutline,
                                                    contentDescription = "Öğrenci Bağlantısını Kaldır",
                                                    tint = BirizError,
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            Text(
                                text = "Henüz bağlı öğrenci yok. Veli katılım koduyla ekleyebilirsiniz.",
                                fontSize = 12.sp,
                                color = CommDesignTokens.secondaryText(isDarkTheme)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = BirizSuccess.copy(alpha = if (isDarkTheme) 0.16f else 0.08f),
                            border = BorderStroke(1.dp, BirizSuccess.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VerifiedUser,
                                    contentDescription = null,
                                    tint = BirizSuccess,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "KVKK: Yalnızca bağlı öğrencinizin verileri görünür.",
                                    fontSize = 11.sp,
                                    color = if (isDarkTheme) Color(0xFF86EFAC) else Color(0xFF166534)
                                )
                            }
                        }
                    }
                }

                // 2.3. Tehlikeli Alan — Rol ve Hesap Yönetimi
                Surface(
                    onClick = { activeScreen = ProfileMenuScreen.CONFIRM_DELETE_ROLE },
                    shape = RoundedCornerShape(16.dp),
                    color = if (isDarkTheme) Color(0xFF2B1D12) else Color(0xFFFFF7ED),
                    border = BorderStroke(1.dp, if (isDarkTheme) Color(0xFF9A3412) else Color(0xFFFED7AA)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .testTag("profile_delete_role_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PersonRemove,
                                contentDescription = null,
                                tint = CommDesignTokens.CoralAmber,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = if (currentRole == UserRole.TEACHER) "Öğretmen Rolünü Sil" else "Veli Rolünü Sil",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDarkTheme) Color(0xFFFDBA74) else Color(0xFFC2410C)
                                )
                                Text(
                                    text = "Rol sıfırlanır, Rol Seçimine dönülür",
                                    fontSize = 11.sp,
                                    color = if (isDarkTheme) Color(0xFFFED7AA) else Color(0xFF9A3412)
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = CommDesignTokens.CoralAmber
                        )
                    }
                }

                Surface(
                    onClick = { activeScreen = ProfileMenuScreen.CONFIRM_DELETE_ACCOUNT },
                    shape = RoundedCornerShape(16.dp),
                    color = if (isDarkTheme) Color(0xFF2A1215) else Color(0xFFFEF2F2),
                    border = BorderStroke(1.dp, if (isDarkTheme) Color(0xFF991B1B) else Color(0xFFFECACA)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .testTag("profile_delete_account_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteForever,
                                contentDescription = null,
                                tint = BirizError,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Hesabımı Kalıcı Sil",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDarkTheme) Color(0xFFFCA5A5) else Color(0xFFB91C1C)
                                )
                                Text(
                                    text = "Tüm veriler geri alınamaz silinir",
                                    fontSize = 11.sp,
                                    color = if (isDarkTheme) Color(0xFFFECACA) else Color(0xFF991B1B)
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = BirizError
                        )
                    }
                }
            }
        }

        // =========================================================================
        // 3. BİLDİRİM TERCİHLERİ PENCERESİ
        // =========================================================================
        ProfileMenuScreen.NOTIFICATION_PREFS -> {
            ProfileSubModalScaffold(
                title = "Bildirim Tercihleri",
                subtitle = "$activeCategoryCount/${roleCategories.size} kategori aktif",
                icon = Icons.Default.Notifications,
                headerGradient = CommDesignTokens.royalGradient(isDarkTheme),
                isDarkTheme = isDarkTheme,
                onBackToMenu = { activeScreen = ProfileMenuScreen.DROPDOWN_MENU },
                onCloseAll = onDismissRequest
            ) {
                NotificationPreferencesSection(
                    role = currentRole,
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
        }

        // =========================================================================
        // 4. SÜRÜM BİLGİSİ VE GÜNCELLEME DENETLEME PENCERESİ
        // =========================================================================
        ProfileMenuScreen.VERSION_INFO -> {
            val coroutineScope = rememberCoroutineScope()
            var isChecking by remember { mutableStateOf(false) }
            var checkedUpdateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
            var checkError by remember { mutableStateOf<String?>(null) }

            fun triggerInlineCheck() {
                isChecking = true
                checkError = null
                coroutineScope.launch {
                    val repo = AppUpdateManager.getGitHubRepo(context)
                    val info = AppUpdateManager.checkForUpdates(context, repo)
                    isChecking = false
                    if (info == null) {
                        checkError = "Sunucuya bağlanılamadı. İnternet bağlantınızı kontrol edin."
                    } else {
                        checkedUpdateInfo = info
                    }
                }
            }

            LaunchedEffect(Unit) { triggerInlineCheck() }

            ProfileSubModalScaffold(
                title = "Sürüm & Güncelleme",
                subtitle = "BİRİZ v${BuildConfig.VERSION_NAME} (#${BuildConfig.VERSION_CODE})",
                icon = Icons.Default.SystemUpdate,
                headerGradient = CommDesignTokens.emeraldGradient(isDarkTheme),
                isDarkTheme = isDarkTheme,
                onBackToMenu = { activeScreen = ProfileMenuScreen.DROPDOWN_MENU },
                onCloseAll = onDismissRequest
            ) {
                ProfileSubSectionCard(
                    accentColor = BirizTurquoise,
                    isDarkTheme = isDarkTheme
                ) {
                    ProfileInfoKeyValueRow("Kurulu Sürüm", "v${BuildConfig.VERSION_NAME}", isDarkTheme)
                    ProfileInfoKeyValueRow("Yapı Kodu", "#${BuildConfig.VERSION_CODE}", isDarkTheme)
                    ProfileInfoKeyValueRow(
                        label = "Kanal",
                        value = AppUpdateManager.getGitHubRepo(context).ifBlank { "CHNZL/biriz" },
                        isDarkTheme = isDarkTheme
                    )
                }

                ProfileSubSectionCard(
                    accentColor = if (checkedUpdateInfo?.isUpdateAvailable == true) BirizSuccess else CommDesignTokens.Sky,
                    isDarkTheme = isDarkTheme
                ) {
                    when {
                        isChecking -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(vertical = 4.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = BirizTurquoise,
                                    strokeWidth = 2.5.dp
                                )
                                Text(
                                    text = "Güncellemeler denetleniyor...",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CommDesignTokens.primaryText(isDarkTheme)
                                )
                            }
                        }

                        checkError != null -> {
                            Text(
                                text = checkError!!,
                                fontSize = 12.sp,
                                color = CommDesignTokens.CoralAmber,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        checkedUpdateInfo != null -> {
                            val info = checkedUpdateInfo!!
                            if (info.isUpdateAvailable) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "Yeni Sürüm Hazır: v${info.latestVersionName}",
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = BirizSuccess
                                    )
                                    if (info.releaseTitle.isNotBlank()) {
                                        Text(
                                            text = info.releaseTitle,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = CommDesignTokens.primaryText(isDarkTheme)
                                        )
                                    }
                                    val releaseItems = remember(info) { info.parsedReleaseItems() }
                                    if (releaseItems.isNotEmpty()) {
                                        UpdateReleaseNotesCard(
                                            items = releaseItems,
                                            isDarkTheme = isDarkTheme
                                        )
                                    }
                                }
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = BirizSuccess,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Uygulamanız güncel (v${BuildConfig.VERSION_NAME})",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = BirizSuccess
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { triggerInlineCheck() },
                            enabled = !isChecking,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.2.dp, if (isDarkTheme) BirizTurquoise else BirizNavyPrimary)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                tint = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Denetle",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                            )
                        }

                        CommGradientActionButton(
                            text = if (checkedUpdateInfo?.isUpdateAvailable == true) "İndir ve Kur" else "Güncelle",
                            icon = if (checkedUpdateInfo?.isUpdateAvailable == true) Icons.Default.Download else Icons.Default.SystemUpdate,
                            gradient = CommDesignTokens.emeraldGradient(isDarkTheme),
                            onClick = {
                                onDismissRequest()
                                onCheckUpdate()
                            },
                            modifier = Modifier.weight(1.2f)
                        )
                    }
                }
            }
        }

        // =========================================================================
        // 5. ÇIKIŞ SEÇENEKLERİ PENCERESİ
        // =========================================================================
        ProfileMenuScreen.EXIT_OPTIONS -> {
            ProfileSubModalScaffold(
                title = "Çıkış Seçenekleri",
                subtitle = "Kapat veya oturumu sonlandır",
                icon = Icons.AutoMirrored.Filled.Logout,
                headerGradient = CommDesignTokens.heroGradient(isDarkTheme),
                isDarkTheme = isDarkTheme,
                onBackToMenu = { activeScreen = ProfileMenuScreen.DROPDOWN_MENU },
                onCloseAll = onDismissRequest
            ) {
                Surface(
                    onClick = {
                        onDismissRequest()
                        exitAppGracefully(context)
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = CommDesignTokens.cardSurface(isDarkTheme),
                    border = BorderStroke(1.dp, BirizTurquoise.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.PowerSettingsNew, contentDescription = null, tint = BirizTurquoise, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Uygulamadan Çıkış", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = CommDesignTokens.primaryText(isDarkTheme))
                        }
                        Text("Oturum açık kalır, yalnızca uygulama kapatılır.", fontSize = 11.5.sp, color = CommDesignTokens.secondaryText(isDarkTheme))
                    }
                }

                Surface(
                    onClick = {
                        onDismissRequest()
                        onLogout()
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = if (isDarkTheme) Color(0xFF2A1215) else Color(0xFFFEF2F2),
                    border = BorderStroke(1.dp, if (isDarkTheme) Color(0xFF991B1B) else Color(0xFFFECACA)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = BirizError, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Hesabı Kapat Çık", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = if (isDarkTheme) Color(0xFFFCA5A5) else Color(0xFFB91C1C))
                        }
                        Text("Oturum sonlandırılır ve giriş ekranına dönülür.", fontSize = 11.5.sp, color = if (isDarkTheme) Color(0xFFFECACA) else Color(0xFF991B1B))
                    }
                }
            }
        }

        // =========================================================================
        // 6. ROL SİLME ONAY EKRANI
        // =========================================================================
        ProfileMenuScreen.CONFIRM_DELETE_ROLE -> {
            ProfileSubModalScaffold(
                title = if (currentRole == UserRole.TEACHER) "Öğretmen Rolünü Sil" else "Veli Rolünü Sil",
                subtitle = "Rol sıfırlanır ve Rol Seçimine dönülür",
                icon = Icons.Default.PersonRemove,
                headerGradient = CommDesignTokens.amberGradient(isDarkTheme),
                isDarkTheme = isDarkTheme,
                onBackToMenu = { activeScreen = ProfileMenuScreen.PROFILE_INFO },
                onCloseAll = onDismissRequest
            ) {
                ProfileSubSectionCard(
                    accentColor = CommDesignTokens.CoralAmber,
                    isDarkTheme = isDarkTheme
                ) {
                    Text(
                        text = if (currentRole == UserRole.TEACHER) {
                            "Öğretmen rolünüz ve oluşturduğunuz sınıf kalıcı olarak kaldırılır. Google oturumunuz açık kalır."
                        } else {
                            "Veli rolünüz ve bağlı öğrenci bağlantılarınız kaldırılır. Google oturumunuz açık kalır."
                        },
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        color = CommDesignTokens.primaryText(isDarkTheme)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { activeScreen = ProfileMenuScreen.PROFILE_INFO },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(13.dp)
                    ) {
                        Text("Vazgeç", fontWeight = FontWeight.Bold)
                    }
                    CommGradientActionButton(
                        text = "Rolümü Sil",
                        icon = Icons.Default.PersonRemove,
                        gradient = CommDesignTokens.amberGradient(isDarkTheme),
                        onClick = {
                            onDismissRequest()
                            onDeleteRole()
                        },
                        modifier = Modifier
                            .weight(1.3f)
                            .testTag("confirm_delete_role_button")
                    )
                }
            }
        }

        // =========================================================================
        // 7. HESABIMI KALICI OLARAK SİLME ONAY EKRANI
        // =========================================================================
        ProfileMenuScreen.CONFIRM_DELETE_ACCOUNT -> {
            ProfileSubModalScaffold(
                title = "Hesabı Kalıcı Sil",
                subtitle = "Geri alınamaz • Tüm veriler temizlenir",
                icon = Icons.Default.DeleteForever,
                headerGradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                isDarkTheme = isDarkTheme,
                onBackToMenu = { activeScreen = ProfileMenuScreen.PROFILE_INFO },
                onCloseAll = onDismissRequest
            ) {
                ProfileSubSectionCard(
                    accentColor = BirizError,
                    isDarkTheme = isDarkTheme
                ) {
                    Text(
                        text = if (currentRole == UserRole.TEACHER) {
                            "• Profil, kimlik kaydı ve bildirim jetonları\n• Sınıf, öğrenciler, yıldızlar, kitaplık, turnuvalar, ders ve oturma planları\n• Duyurular, mesajlar ve yerel önbellek\n\nkalıcı olarak silinir."
                        } else {
                            "• Profil, kimlik kaydı ve bildirim jetonları\n• Bağlı öğrenciler, mesajlar ve sohbet geçmişi\n• Cihazdaki tüm yerel ayarlar ve önbellek\n\nkalıcı olarak silinir."
                        },
                        fontSize = 12.sp,
                        lineHeight = 17.5.sp,
                        color = CommDesignTokens.primaryText(isDarkTheme)
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CommGradientActionButton(
                        text = "Evet, Hesabımı Kalıcı Sil",
                        icon = Icons.Default.DeleteForever,
                        gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                        onClick = {
                            onDismissRequest()
                            onDeleteEntireAccount()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("confirm_delete_account_button")
                    )

                    OutlinedButton(
                        onClick = { activeScreen = ProfileMenuScreen.PROFILE_INFO },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(13.dp)
                    ) {
                        Text("Vazgeç", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showParentQrDialog) {
        ParentDownloadQrDialog(
            isDarkTheme = isDarkTheme,
            onDismiss = { showParentQrDialog = false }
        )
    }

    if (showUserGuideDialog) {
        AppUserGuideDialog(
            isDarkTheme = isDarkTheme,
            onDismissRequest = { showUserGuideDialog = false }
        )
    }
}

@Composable
private fun DropdownMenuActionItem(
    icon: ImageVector,
    accentColor: Color,
    title: String,
    subtitle: String,
    badgeText: String? = null,
    isDarkTheme: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = CommDesignTokens.cardSurface(isDarkTheme),
        border = BorderStroke(1.dp, if (isDarkTheme) accentColor.copy(alpha = 0.25f) else CommDesignTokens.cardBorder(isDarkTheme)),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .testTag(testTag)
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
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(11.dp),
                        color = accentColor.copy(alpha = if (isDarkTheme) 0.22f else 0.13f),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = icon,
                                contentDescription = title,
                                tint = accentColor,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.padding(end = 6.dp)) {
                        Text(
                            text = title,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = CommDesignTokens.primaryText(isDarkTheme),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle,
                            fontSize = 11.sp,
                            color = CommDesignTokens.secondaryText(isDarkTheme),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!badgeText.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = accentColor.copy(alpha = if (isDarkTheme) 0.22f else 0.14f)
                        ) {
                            Text(
                                text = badgeText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = accentColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(3.dp))
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = CommDesignTokens.mutedText(isDarkTheme),
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileSubModalScaffold(
    title: String,
    subtitle: String,
    icon: ImageVector,
    headerGradient: Brush,
    isDarkTheme: Boolean,
    onBackToMenu: () -> Unit,
    onCloseAll: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onCloseAll,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.93f)
                .widthIn(max = 520.dp)
                .testTag("user_profile_menu_dialog"),
            shape = RoundedCornerShape(26.dp),
            color = CommDesignTokens.dialogSurface(isDarkTheme),
            border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else Color(0xFFCBD5E1)),
            shadowElevation = 20.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Full-bleed Luminous Gradient Header with 48.dp Back + Close
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(headerGradient)
                        .drawBehind {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.08f),
                                radius = size.height * 0.95f,
                                center = Offset(size.width * 0.92f, size.height * 0.15f)
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = 0.05f),
                                radius = size.height * 0.65f,
                                center = Offset(size.width * 0.12f, size.height * 1.15f)
                            )
                        }
                        .padding(horizontal = 6.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CommIconActionButton(
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Menüye Dön",
                            onClick = onBackToMenu,
                            tint = Color.White,
                            containerColor = Color.White.copy(alpha = 0.18f),
                            visualSize = 36.dp,
                            iconSize = 18.dp,
                            modifier = Modifier.testTag("profile_submodal_back_button")
                        )

                        Spacer(modifier = Modifier.width(4.dp))

                        Surface(
                            shape = RoundedCornerShape(11.dp),
                            color = Color.White.copy(alpha = 0.18f),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = subtitle,
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.82f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        CommIconActionButton(
                            icon = Icons.Default.Close,
                            contentDescription = "Kapat",
                            onClick = onCloseAll,
                            tint = Color.White,
                            containerColor = Color.White.copy(alpha = 0.16f),
                            visualSize = 34.dp,
                            iconSize = 18.dp
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 520.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    content = content
                )
            }
        }
    }
}

@Composable
private fun ProfileSubSectionCard(
    accentColor: Color,
    isDarkTheme: Boolean,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = CommDesignTokens.cardSurface(isDarkTheme),
        border = BorderStroke(1.dp, if (isDarkTheme) accentColor.copy(alpha = 0.28f) else CommDesignTokens.cardBorder(isDarkTheme)),
        modifier = Modifier.fillMaxWidth()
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
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content
            )
        }
    }
}

@Composable
private fun ProfileInfoKeyValueRow(
    label: String,
    value: String,
    isDarkTheme: Boolean,
    valueColor: Color? = null,
    onCopy: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = CommDesignTokens.secondaryText(isDarkTheme)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = value,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = valueColor ?: CommDesignTokens.primaryText(isDarkTheme),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (onCopy != null) {
                IconButton(onClick = onCopy) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Kopyala",
                        tint = BirizTurquoise,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
