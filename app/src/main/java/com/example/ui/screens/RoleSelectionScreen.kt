package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.UserRole
import com.example.ui.components.AppUserGuideDialog
import com.example.ui.components.AppUserGuideIconButton
import com.example.ui.components.BentoCard
import com.example.ui.components.BirizOfficialLogo
import com.example.ui.components.KvkkDialog
import com.example.ui.components.TermsOfServiceDialog
import com.example.ui.components.ThemeToggleIconButton
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizDarkBgBottom
import com.example.ui.theme.BirizDarkBgTop
import com.example.ui.theme.BirizDarkTextPrimary
import com.example.ui.theme.BirizDarkTextSecondary
import com.example.ui.theme.BirizNavyDark
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizSuccess
import com.example.ui.theme.BirizTextSecondary
import com.example.ui.theme.BirizTurquoise
import com.example.ui.theme.BirizTurquoiseSoft

@Composable
fun RoleSelectionScreen(
    currentRole: UserRole,
    isKvkkAccepted: Boolean,
    isKvkkDialogVisible: Boolean,
    onKvkkCheckedChanged: (Boolean) -> Unit,
    onOpenKvkkDialog: () -> Unit,
    onCloseKvkkDialog: () -> Unit,
    onSelectTeacher: () -> Unit,
    onSelectParentAttempt: () -> Unit,
    currentUser: com.example.ui.viewmodel.AuthenticatedUser = com.example.ui.viewmodel.AuthenticatedUser(),
    onLogout: () -> Unit = {},
    onDeleteEntireAccount: () -> Unit = {},
    isDarkTheme: Boolean = false,
    onToggleTheme: () -> Unit = {}
) {
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var showTermsDialog by remember { mutableStateOf(false) }
    var showUserGuideDialog by remember { mutableStateOf(false) }

    if (showDeleteAccountDialog) {
        Dialog(
            onDismissRequest = { showDeleteAccountDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = CommDesignTokens.dialogSurface(isDarkTheme),
                border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                shadowElevation = 18.dp,
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .widthIn(max = 440.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    CommGradientDialogHeader(
                        title = "Hesabı Kalıcı Sil",
                        subtitle = "Geri alınamayan işlem",
                        icon = Icons.Default.DeleteForever,
                        gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                        onDismiss = { showDeleteAccountDialog = false }
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "BİRİZ hesabınız ve bulut profil verileriniz kalıcı olarak silinecektir. Bu işlem geri alınamaz.",
                            fontSize = 13.5.sp,
                            lineHeight = 20.sp,
                            color = CommDesignTokens.secondaryText(isDarkTheme)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showDeleteAccountDialog = false },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(0.9f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text(
                                    "Vazgeç",
                                    color = CommDesignTokens.primaryText(isDarkTheme),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            CommGradientActionButton(
                                text = "Kalıcı Sil",
                                icon = Icons.Default.DeleteForever,
                                gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                                onClick = {
                                    showDeleteAccountDialog = false
                                    onDeleteEntireAccount()
                                },
                                modifier = Modifier
                                    .weight(1.1f)
                                    .testTag("confirm_role_screen_delete_account_button")
                            )
                        }
                    }
                }
            }
        }
    }

    if (isKvkkDialogVisible) {
        KvkkDialog(
            onDismissRequest = onCloseKvkkDialog,
            onAcceptAndClose = {
                onKvkkCheckedChanged(true)
                onCloseKvkkDialog()
            },
            isDarkTheme = isDarkTheme
        )
    }

    if (showTermsDialog) {
        TermsOfServiceDialog(
            onDismissRequest = { showTermsDialog = false },
            onAcceptAndClose = {
                onKvkkCheckedChanged(true)
                showTermsDialog = false
            },
            isDarkTheme = isDarkTheme,
            isReadOnly = false
        )
    }

    if (showUserGuideDialog) {
        AppUserGuideDialog(
            isDarkTheme = isDarkTheme,
            onDismissRequest = { showUserGuideDialog = false }
        )
    }

    val backgroundBrush = if (isDarkTheme) {
        Brush.verticalGradient(
            listOf(
                Color(0xFF070E20),
                BirizDarkBgTop,
                Color(0xFF091228),
                BirizDarkBgBottom
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color(0xFFF8FAFC),
                Color(0xFFF1F5F9),
                Color(0xFFEDF2F7)
            )
        )
    }

    val textColorPrimary = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
    val textColorSecondary = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundBrush)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // Üst Bar & Logo Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(CommDesignTokens.heroGradient(isDarkTheme))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BirizOfficialLogo(size = 44.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "BİRİZ",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = "Rol Seçim Portali",
                            fontSize = 11.sp,
                            color = BirizTurquoise,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppUserGuideIconButton(
                        onClick = { showUserGuideDialog = true },
                        showLabel = false,
                        testTagName = "role_screen_user_guide_button"
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    ThemeToggleIconButton(
                        isDark = isDarkTheme,
                        onToggle = onToggleTheme
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    CommIconActionButton(
                        icon = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = "Çıkış Yap / Hesap Değiştir",
                        onClick = onLogout,
                        tint = Color.White,
                        containerColor = Color.White.copy(alpha = 0.16f),
                        visualSize = 36.dp,
                        iconSize = 19.dp,
                        modifier = Modifier.testTag("role_screen_logout_button")
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
        ) {
            Spacer(modifier = Modifier.height(4.dp))

            // Hoş Geldiniz Başlığı
            Text(
                text = "Hoş Geldiniz 👋",
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                color = textColorPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "İlkokul sınıfınızı dijital dünyaya taşıyın, velilerinizle güvenli bir köprü kurun.",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = textColorSecondary
            )

            // Aktif Giriş Yapan Hesap ve Hesap Değiştirme Rozeti
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isDarkTheme) Color(0x3513294B) else Color(0x1513294B),
                border = BorderStroke(1.dp, if (isDarkTheme) Color(0x6028B8C2) else Color(0x2013294B)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = BirizTurquoise,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = currentUser.avatarInitials,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = BirizNavyDark
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = currentUser.fullName,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = textColorPrimary
                            )
                            if (currentUser.email.isNotBlank()) {
                                Text(
                                    text = currentUser.email,
                                    fontSize = 11.sp,
                                    color = textColorSecondary
                                )
                            }
                        }
                    }
                    TextButton(
                        onClick = onLogout,
                        modifier = Modifier.testTag("switch_account_button")
                    ) {
                        Text(
                            text = "Hesap Değiştir",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkTheme) BirizTurquoise else BirizAmber
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // ZORUNLU KVKK & KULLANIM ŞARTLARI KARTI (Her iki rol için de zorunlu)
            BentoCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("kvkk_card"),
                isDark = isDarkTheme,
                glowColor = if (isKvkkAccepted) BirizSuccess else BirizAmber,
                shape = RoundedCornerShape(20.dp)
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
                            imageVector = if (isKvkkAccepted) Icons.Default.CheckCircle else Icons.Default.Shield,
                            contentDescription = null,
                            tint = if (isKvkkAccepted) BirizSuccess else BirizAmber,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "KVKK & Kullanım Şartları Güvencesi",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            color = textColorPrimary
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isKvkkAccepted) BirizSuccess.copy(alpha = 0.16f) else BirizAmber.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = if (isKvkkAccepted) "Onaylandı" else "Zorunlu",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isKvkkAccepted) BirizSuccess else BirizAmber,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onKvkkCheckedChanged(!isKvkkAccepted) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = isKvkkAccepted,
                        onCheckedChange = onKvkkCheckedChanged,
                        colors = CheckboxDefaults.colors(
                            checkedColor = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                            uncheckedColor = textColorSecondary
                        ),
                        modifier = Modifier.testTag("kvkk_checkbox")
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "KVKK Aydınlatma Metnini ve BİRİZ Kullanım Şartlarını okudum, anladım ve kabul ediyorum.",
                        fontSize = 12.2.sp,
                        lineHeight = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textColorPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // KVKK ve Kullanım Şartları İnceleme Butonları
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = { onOpenKvkkDialog() },
                        shape = RoundedCornerShape(12.dp),
                        color = CommDesignTokens.subtleSurface(isDarkTheme),
                        border = BorderStroke(
                            1.dp,
                            if (isDarkTheme) BirizTurquoise.copy(alpha = 0.4f) else Color(0xFFCBD5E1)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("open_kvkk_details_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "KVKK Metni",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                            )
                        }
                    }

                    Surface(
                        onClick = { showTermsDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        color = CommDesignTokens.subtleSurface(isDarkTheme),
                        border = BorderStroke(
                            1.dp,
                            if (isDarkTheme) BirizTurquoise.copy(alpha = 0.4f) else Color(0xFFCBD5E1)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("open_terms_details_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Description,
                                contentDescription = null,
                                tint = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Kullanım Şartları",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                            )
                        }
                    }
                }

                if (!isKvkkAccepted) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "⚠️ Öğretmen veya Veli rolünü seçebilmek için yukarıdaki onay kutusunu işaretlemeniz zorunludur.",
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = BirizAmber
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // ROL SEÇİMİ (BENTO GRID - YAN YANA İKİ KART, HER İKİSİ DE KVKK ONAYINA BAĞLI)
            Text(
                text = "Rolünüzü Seçin",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = textColorPrimary,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. ÖĞRETMEN KARTI (KVKK Onayı Zorunlu)
                BentoCard(
                    modifier = Modifier
                        .weight(1f)
                        .alpha(if (isKvkkAccepted) 1f else 0.62f)
                        .testTag("teacher_role_card"),
                    isDark = isDarkTheme,
                    glowColor = if (isKvkkAccepted) BirizTurquoise else null,
                    shape = RoundedCornerShape(24.dp),
                    onClick = onSelectTeacher
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (isKvkkAccepted) {
                                if (isDarkTheme) Color(0x3528B8C2) else BirizTurquoiseSoft
                            } else {
                                if (isDarkTheme) Color(0x2564748B) else Color(0xFFF1F5F9)
                            },
                            modifier = Modifier.size(56.dp),
                            border = BorderStroke(
                                1.5.dp,
                                if (isKvkkAccepted) BirizTurquoise else BirizAmber.copy(alpha = 0.55f)
                            )
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isKvkkAccepted) Icons.Default.School else Icons.Default.Lock,
                                    contentDescription = "Öğretmen",
                                    tint = if (isKvkkAccepted) {
                                        if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                                    } else {
                                        BirizAmber
                                    },
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Öğretmen",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp,
                            color = if (isKvkkAccepted) textColorPrimary else textColorSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Sınıf Yöneticisi",
                            fontSize = 11.sp,
                            color = textColorSecondary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isKvkkAccepted) {
                                BirizTurquoise
                            } else {
                                if (isDarkTheme) Color(0x3564748B) else Color(0xFFE2E8F0)
                            }
                        ) {
                            Text(
                                text = if (isKvkkAccepted) "Aktif & Hazır" else "Kilitli",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isKvkkAccepted) {
                                    BirizNavyDark
                                } else {
                                    if (isDarkTheme) Color(0xFFE2E8F0) else Color(0xFF475569)
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                // 2. VELİ KARTI (KVKK Onayı Zorunlu)
                BentoCard(
                    modifier = Modifier
                        .weight(1f)
                        .alpha(if (isKvkkAccepted) 1f else 0.62f)
                        .testTag("parent_role_card"),
                    isDark = isDarkTheme,
                    glowColor = if (isKvkkAccepted) BirizAmber else null,
                    shape = RoundedCornerShape(24.dp),
                    onClick = onSelectParentAttempt
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (isKvkkAccepted) {
                                if (isDarkTheme) Color(0x28E67E22) else Color(0xFFFFF3E0)
                            } else {
                                if (isDarkTheme) Color(0x2564748B) else Color(0xFFF1F5F9)
                            },
                            modifier = Modifier.size(56.dp),
                            border = BorderStroke(
                                1.5.dp,
                                if (isKvkkAccepted) BirizAmber else BirizAmber.copy(alpha = 0.55f)
                            )
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isKvkkAccepted) Icons.Default.FamilyRestroom else Icons.Default.Lock,
                                    contentDescription = "Veli",
                                    tint = BirizAmber,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Veli",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp,
                            color = if (isKvkkAccepted) textColorPrimary else textColorSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Öğrenci Takibi",
                            fontSize = 11.sp,
                            color = textColorSecondary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isKvkkAccepted) {
                                BirizAmber
                            } else {
                                if (isDarkTheme) Color(0x3564748B) else Color(0xFFE2E8F0)
                            }
                        ) {
                            Text(
                                text = if (isKvkkAccepted) "Aktif & Hazır" else "Kilitli",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isKvkkAccepted) {
                                    Color.White
                                } else {
                                    if (isDarkTheme) Color(0xFFE2E8F0) else Color(0xFF475569)
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                TextButton(
                    onClick = { showDeleteAccountDialog = true },
                    modifier = Modifier.testTag("role_screen_delete_account_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteForever,
                        contentDescription = "Hesabımı Kalıcı Olarak Sil",
                        tint = Color(0xFFDC2626),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Hesabımı ve Verilerimi Kalıcı Olarak Sil",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFDC2626)
                    )
                }
            }
        }
    }
}
