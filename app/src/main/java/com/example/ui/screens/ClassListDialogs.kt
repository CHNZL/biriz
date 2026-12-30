package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ClassRoom
import com.example.data.model.Student
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizBorder
import com.example.ui.theme.BirizDarkCardBorder
import com.example.ui.theme.BirizDarkSurfaceGlass
import com.example.ui.theme.BirizDarkTextMuted
import com.example.ui.theme.BirizDarkTextPrimary
import com.example.ui.theme.BirizDarkTextSecondary
import com.example.ui.theme.BirizError
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizTextMuted
import com.example.ui.theme.BirizTextPrimary
import com.example.ui.theme.BirizTextSecondary
import com.example.ui.theme.BirizTurquoise
import com.example.BuildConfig
import com.example.util.AppUpdateManager
import com.example.util.DirectWhatsAppHelper
import com.example.util.ExcelPdfHelper
import com.example.util.StudentReportCardPdfHelper
import com.example.util.TurkishTextHelper

/**
 * Veli Bilgi Satırı Elemanı
 */
@Composable
fun ParentDetailRowItem(
    icon: ImageVector,
    label: String,
    value: String,
    isDarkTheme: Boolean,
    actionIcon: ImageVector? = null,
    onAction: (() -> Unit)? = null,
    valueHighlight: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isDarkTheme) Color(0x350A162B) else Color.White,
        border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 11.dp, end = if (actionIcon != null) 4.dp else 11.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = label,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted
                    )
                    Text(
                        text = value,
                        fontSize = 12.5.sp,
                        fontWeight = if (valueHighlight) FontWeight.ExtraBold else FontWeight.Bold,
                        color = if (valueHighlight) {
                            if (isDarkTheme) BirizTurquoise else Color(0xFF0284C7)
                        } else {
                            if (isDarkTheme) Color.White else BirizTextPrimary
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (actionIcon != null && onAction != null) {
                CommIconActionButton(
                    icon = actionIcon,
                    contentDescription = label,
                    onClick = onAction,
                    containerColor = if (isDarkTheme) BirizTurquoise.copy(alpha = 0.16f) else Color(0xFFE0F2FE),
                    tint = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                )
            }
        }
    }
}

/**
 * Öğrenci Detay Penceresi (Modal / Dialog)
 */
@Composable
fun StudentDetailDialog(
    student: Student,
    classRoom: ClassRoom,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onCopyCode: () -> Unit,
    onTogglePriority: (() -> Unit)? = null,
    onSimulateOrUpdateParent: ((String, String) -> Unit)? = null,
    onDisconnectParent: (() -> Unit)? = null,
    onSaveParentPhone: ((targetParentEmail: String?, rawPhone: String, relationship: String?) -> Unit)? = null
) {
    val context = LocalContext.current
    val isKiz = student.gender.equals("Kız", ignoreCase = true)
    val surfaceBg = if (isDarkTheme) BirizDarkSurfaceGlass else Color.White
    val borderCol = if (isDarkTheme) BirizDarkCardBorder else BirizBorder
    val parentContacts = remember(student) { DirectWhatsAppHelper.resolveParentContacts(student) }
    val parentEmailContacts = remember(student) { DirectWhatsAppHelper.resolveParentEmailContacts(student) }
    var showPhoneEditor by remember(student.id) { mutableStateOf(false) }
    var editingTargetEmail by remember(student.id) { mutableStateOf<String?>(null) }
    var editingPhoneDraft by remember(student.id) { mutableStateOf(TextFieldValue("")) }
    var editingRelDraft by remember(student.id) { mutableStateOf("Veli") }
    var editingPhoneError by remember(student.id) { mutableStateOf<String?>(null) }
    var pendingDeleteContact by remember(student.id) { mutableStateOf<DirectWhatsAppHelper.ParentWhatsAppContact?>(null) }
    var showMultiParentPdfPicker by remember(student.id) { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = surfaceBg,
            border = BorderStroke(1.dp, borderCol),
            shadowElevation = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 18.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = student.fullName,
                    subtitle = "No ${student.studentNumber} • ${classRoom.gradeLevel}/${classRoom.section} • ${if (isKiz) "Kız ♀" else "Erkek ♂"}",
                    icon = Icons.Default.Person,
                    gradient = CommDesignTokens.heroGradient(isDarkTheme),
                    onDismiss = onDismiss
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Ön Sıra Önceliği Rozeti (48dp Dokunma Hedefi)
                    Surface(
                        onClick = { onTogglePriority?.invoke() },
                        shape = RoundedCornerShape(13.dp),
                        color = if (student.isPriority) {
                            if (isDarkTheme) Color(0x35F59E0B) else Color(0xFFFEF3C7)
                        } else {
                            if (isDarkTheme) Color(0x20334E68) else Color(0xFFF8FAFC)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (student.isPriority) Color(0xFFF59E0B) else borderCol
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = if (student.isPriority) "👓 Ön Sıra Önceliği Aktif" else "👓 Ön Sıra Önceliği Ekle",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (student.isPriority) {
                                    if (isDarkTheme) BirizAmber else Color(0xFFB45309)
                                } else {
                                    if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                                }
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (student.isPriority) Color(0xFFF59E0B) else borderCol
                            ) {
                                Text(
                                    text = if (student.isPriority) "Aktif" else "Kapalı",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (student.isPriority) Color.White else if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    // --- VELİ BİLGİ ALANI ---
                    if (student.isParentLinked) {
                        val nowMillis by produceState(
                            initialValue = System.currentTimeMillis(),
                            key1 = student.parentIsOnline,
                            key2 = student.parentLastActiveMillis
                        ) {
                            value = System.currentTimeMillis()
                            while (true) {
                                kotlinx.coroutines.delay(3_000L)
                                value = System.currentTimeMillis()
                            }
                        }
                        var showDisconnectConfirmDialog by remember { mutableStateOf(false) }

                        val primaryParent = student.allLinkedParents.firstOrNull()
                        val displayParentName = primaryParent?.name ?: student.parentName ?: "Belirtilmemiş"
                        val displayParentEmail = primaryParent?.email ?: student.parentEmail ?: "Belirtilmemiş"
                        val displayLinkedAt = primaryParent?.linkedAt ?: student.parentLinkedAt ?: "Belirtilmemiş"
                        val displayLastLoginAt = student.resolvedParentLastLoginDisplay()
                        val isParentActiveNow = student.isParentCurrentlyActive(nowMillis)

                        if (showDisconnectConfirmDialog) {
                            Dialog(
                                onDismissRequest = { showDisconnectConfirmDialog = false },
                                properties = DialogProperties(usePlatformDefaultWidth = false)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(24.dp),
                                    color = surfaceBg,
                                    border = BorderStroke(1.dp, borderCol),
                                    shadowElevation = 14.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 18.dp)
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        CommGradientDialogHeader(
                                            title = "Veli Bağlantısını Kes",
                                            subtitle = displayParentName,
                                            icon = Icons.Default.LinkOff,
                                            gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                                            onDismiss = { showDisconnectConfirmDialog = false }
                                        )
                                        Column(
                                            modifier = Modifier.padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(14.dp)
                                        ) {
                                            Text(
                                                text = "${student.fullName} ile veli erişimi anında sonlandırılacak.",
                                                fontSize = 13.5.sp,
                                                lineHeight = 19.sp,
                                                color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                OutlinedButton(
                                                    onClick = { showDisconnectConfirmDialog = false },
                                                    shape = RoundedCornerShape(13.dp),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 48.dp)
                                                        .testTag("btn_confirm_disconnect_parent_no")
                                                ) {
                                                    Text(
                                                        text = "Hayır",
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isDarkTheme) Color.White else BirizNavyPrimary
                                                    )
                                                }
                                                CommGradientActionButton(
                                                    text = "Bağlantıyı Kes",
                                                    icon = Icons.Default.LinkOff,
                                                    gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                                                    onClick = {
                                                        showDisconnectConfirmDialog = false
                                                        onDisconnectParent?.invoke()
                                                    },
                                                    modifier = Modifier
                                                        .weight(1.25f)
                                                        .testTag("btn_confirm_disconnect_parent_yes")
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // BAĞLI VELİ BİLGİLERİ KARTI
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (isDarkTheme) Color(0x2210B981) else Color(0xFFF0FDF4),
                            border = BorderStroke(1.2.dp, if (isDarkTheme) Color(0xFF10B981).copy(alpha = 0.55f) else Color(0xFF86EFAC)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = Color(0xFF10B981),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Bağlı Veli",
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isDarkTheme) Color(0xFF6EE7B7) else Color(0xFF166534)
                                        )
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (isParentActiveNow) {
                                            if (isDarkTheme) Color(0x4010B981) else Color(0xFFDCFCE7)
                                        } else {
                                            if (isDarkTheme) Color(0x35334E68) else Color(0xFFE2E8F0)
                                        }
                                    ) {
                                        Text(
                                            text = if (isParentActiveNow) "● Aktif" else displayLastLoginAt,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isParentActiveNow) {
                                                if (isDarkTheme) Color(0xFF34D399) else Color(0xFF15803D)
                                            } else {
                                                if (isDarkTheme) Color(0xFFCBD5E1) else Color(0xFF334155)
                                            },
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                ParentDetailRowItem(
                                    icon = Icons.Default.Person,
                                    label = "Veli Adı Soyadı",
                                    value = displayParentName,
                                    isDarkTheme = isDarkTheme
                                )

                                ParentDetailRowItem(
                                    icon = Icons.Default.Email,
                                    label = "E-posta",
                                    value = displayParentEmail,
                                    isDarkTheme = isDarkTheme,
                                    actionIcon = Icons.Default.ContentCopy,
                                    onAction = {
                                        if (displayParentEmail != "Belirtilmemiş") {
                                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            clipboard.setPrimaryClip(ClipData.newPlainText("Veli E-posta", displayParentEmail))
                                            Toast.makeText(context, "E-posta kopyalandı: $displayParentEmail", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                )

                                ParentDetailRowItem(
                                    icon = Icons.Default.CalendarToday,
                                    label = "Bağlanma Tarihi",
                                    value = displayLinkedAt,
                                    isDarkTheme = isDarkTheme
                                )

                                ParentDetailRowItem(
                                    icon = Icons.Default.AccessTime,
                                    label = "Son Giriş",
                                    value = if (isParentActiveNow) "Şu An Aktif ($displayLastLoginAt)" else displayLastLoginAt,
                                    isDarkTheme = isDarkTheme,
                                    valueHighlight = true
                                )

                                val recordedParentVer = student.resolvedParentAppVersion()
                                val parentVersionDisplay = if (recordedParentVer != null) {
                                    if (AppUpdateManager.isPreviewBuild()) {
                                        "v${recordedParentVer.first}"
                                    } else if (recordedParentVer.second >= BuildConfig.VERSION_CODE) {
                                        "v${recordedParentVer.first} • Güncel ✓"
                                    } else {
                                        "v${recordedParentVer.first} • Güncelleme Gerekli ⬆"
                                    }
                                } else {
                                    "Henüz bildirilmedi (yeni sürümle giriş bekleniyor)"
                                }
                                ParentDetailRowItem(
                                    icon = Icons.Default.SystemUpdate,
                                    label = "Uygulama Sürümü",
                                    value = parentVersionDisplay,
                                    isDarkTheme = isDarkTheme,
                                    valueHighlight = recordedParentVer != null
                                )

                                // Katılım Kodu Referans Satırı
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isDarkTheme) Color(0x300A162B) else Color.White,
                                    border = BorderStroke(1.dp, borderCol),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 11.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Katılım Kodu",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = student.parentInviteCode,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontFamily = FontFamily.Monospace,
                                                color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                                            )
                                            CommIconActionButton(
                                                icon = Icons.Default.ContentCopy,
                                                contentDescription = "Kodu Kopyala",
                                                onClick = onCopyCode,
                                                containerColor = Color.Transparent,
                                                tint = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                                            )
                                        }
                                    }
                                }

                                if (onDisconnectParent != null) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        Surface(
                                            onClick = { showDisconnectConfirmDialog = true },
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (isDarkTheme) Color(0x25EF4444) else Color(0xFFFEF2F2),
                                            border = BorderStroke(1.dp, BirizError.copy(alpha = 0.5f)),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("btn_disconnect_parent")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.LinkOff,
                                                    contentDescription = "Bağlantıyı Kaldır",
                                                    tint = BirizError,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "Bağlantıyı Kaldır",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = BirizError
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // VELİ BAĞLANTISI BEKLENİYOR KARTI
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (isDarkTheme) Color(0x28E67E22) else Color(0xFFFFFBEB),
                            border = BorderStroke(1.2.dp, BirizAmber.copy(alpha = 0.65f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "VELİ KATILIM KODU",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.6.sp,
                                        color = if (isDarkTheme) Color(0xFFFBBF24) else Color(0xFFB45309)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (isDarkTheme) Color(0x40E67E22) else Color(0xFFFDE68A)
                                    ) {
                                        Text(
                                            text = "⏳ Bekleniyor",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isDarkTheme) Color(0xFFFBBF24) else Color(0xFF92400E),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                val cleanCode = student.parentInviteCode.filter { !it.isWhitespace() }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isDarkTheme) Color(0x350A162B) else Color.White,
                                    border = BorderStroke(1.dp, BirizAmber.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = cleanCode,
                                            fontSize = 24.sp,
                                            fontWeight = FontWeight.Black,
                                            letterSpacing = 2.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = if (isDarkTheme) BirizAmber else Color(0xFF92400E)
                                        )
                                    }
                                }

                                CommGradientActionButton(
                                    text = "Kodu Kopyala & Paylaş",
                                    icon = Icons.Default.Share,
                                    gradient = CommDesignTokens.amberGradient(isDarkTheme),
                                    onClick = onCopyCode,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("btn_detail_copy_code")
                                )
                            }
                        }
                    }

                    // Veli İletişim Telefonu & Doğrudan WhatsApp Kartı (0 Ekstra Firestore Okuması)
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (isDarkTheme) Color(0xFF0E221D) else Color(0xFFECFDF5),
                        border = BorderStroke(
                            1.dp,
                            if (isDarkTheme) Color(0xFF10B981).copy(alpha = 0.45f) else Color(0xFFA7F3D0)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Phone,
                                        contentDescription = null,
                                        tint = if (isDarkTheme) Color(0xFF34D399) else Color(0xFF059669),
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Text(
                                        text = "Veli WhatsApp İletişim",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDarkTheme) Color(0xFF6EE7B7) else Color(0xFF065F46)
                                    )
                                }

                                val canAddAnotherParentPhone = student.allLinkedParents.any { p ->
                                    DirectWhatsAppHelper.normalizePhoneToWhatsAppDigits(p.phone) == null
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (parentContacts.isNotEmpty() && !showPhoneEditor) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color(0xFF10B981).copy(alpha = if (isDarkTheme) 0.24f else 0.14f),
                                            border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.45f)),
                                            modifier = Modifier.testTag("badge_detail_phone_saved")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.CheckCircle,
                                                    contentDescription = null,
                                                    tint = if (isDarkTheme) Color(0xFF34D399) else Color(0xFF059669),
                                                    modifier = Modifier.size(11.dp)
                                                )
                                                Text(
                                                    text = "Kaydedildi",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = if (isDarkTheme) Color(0xFF34D399) else Color(0xFF059669)
                                                )
                                            }
                                        }
                                    }
                                    if (onSaveParentPhone != null && (showPhoneEditor || parentContacts.isEmpty() || canAddAnotherParentPhone)) {
                                        TextButton(
                                            onClick = {
                                                val defaultParent = student.allLinkedParents.firstOrNull {
                                                    DirectWhatsAppHelper.normalizePhoneToWhatsAppDigits(it.phone) == null
                                                } ?: student.allLinkedParents.firstOrNull()
                                                editingTargetEmail = defaultParent?.email
                                                val initialDraft = if (canAddAnotherParentPhone && parentContacts.isNotEmpty()) {
                                                    ""
                                                } else {
                                                    val raw = defaultParent?.phone?.takeIf { it.isNotBlank() }
                                                        ?: student.parentPhone.orEmpty()
                                                    DirectWhatsAppHelper.formatPhoneInputLive(raw)
                                                }
                                                editingPhoneDraft = TextFieldValue(initialDraft, TextRange(initialDraft.length))
                                                editingRelDraft = defaultParent?.relationship?.takeIf { it.isNotBlank() } ?: "Veli"
                                                editingPhoneError = null
                                                pendingDeleteContact = null
                                                showPhoneEditor = !showPhoneEditor
                                            },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("btn_detail_toggle_phone_editor")
                                        ) {
                                            Text(
                                                text = if (showPhoneEditor) "Kapat"
                                                else if (parentContacts.isEmpty()) "+ Telefon Ekle"
                                                else "+ Diğer Veli",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (isDarkTheme) Color(0xFF34D399) else Color(0xFF059669)
                                            )
                                        }
                                    }
                                }
                            }

                            if (parentContacts.isEmpty() && !showPhoneEditor) {
                                Text(
                                    text = "Henüz veli telefon numarası girilmedi. Numara eklerseniz karne/sınav PDF'lerini tek dokunuşla doğrudan velinin WhatsApp hesabına gönderebilirsiniz.",
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp,
                                    color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
                                )
                            } else {
                                parentContacts.forEach { contact ->
                                    val isConfirmingDelete = pendingDeleteContact?.e164Digits == contact.e164Digits &&
                                        pendingDeleteContact?.email == contact.email
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isDarkTheme) Color(0xFF0B1624) else Color.White,
                                        border = BorderStroke(
                                            1.dp,
                                            if (isDarkTheme) Color(0xFF1F3A32) else Color(0xFFA7F3D0)
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("card_detail_saved_phone")
                                    ) {
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    val relHeader = if (contact.name.isNotBlank() && !contact.name.equals(contact.relationship, ignoreCase = true)) {
                                                        "${contact.relationship} • ${contact.name}"
                                                    } else {
                                                        contact.relationship
                                                    }
                                                    Text(
                                                        text = relHeader,
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = contact.displayPhone,
                                                        fontSize = 13.5.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        fontFamily = FontFamily.Monospace,
                                                        color = if (isDarkTheme) Color(0xFF34D399) else Color(0xFF047857)
                                                    )
                                                }
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    if (onSaveParentPhone != null) {
                                                        IconButton(
                                                            onClick = {
                                                                pendingDeleteContact = null
                                                                editingTargetEmail = contact.email
                                                                val formattedEdit = DirectWhatsAppHelper.formatPhoneInputLive(contact.displayPhone)
                                                                editingPhoneDraft = TextFieldValue(formattedEdit, TextRange(formattedEdit.length))
                                                                editingRelDraft = contact.relationship
                                                                editingPhoneError = null
                                                                showPhoneEditor = true
                                                            },
                                                            modifier = Modifier.testTag("btn_detail_edit_parent_phone")
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.Edit,
                                                                contentDescription = "Telefonu Düzenle",
                                                                tint = if (isDarkTheme) Color(0xFF34D399) else Color(0xFF059669),
                                                                modifier = Modifier.size(19.dp)
                                                            )
                                                        }
                                                        IconButton(
                                                            onClick = {
                                                                pendingDeleteContact = if (isConfirmingDelete) null else contact
                                                            },
                                                            modifier = Modifier.testTag("btn_detail_delete_parent_phone")
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.DeleteOutline,
                                                                contentDescription = "Telefonu Sil",
                                                                tint = Color(0xFFDC2626),
                                                                modifier = Modifier.size(19.dp)
                                                            )
                                                        }
                                                    }
                                                    IconButton(
                                                        onClick = {
                                                            val launched = DirectWhatsAppHelper.sendTextToWhatsApp(
                                                                context = context,
                                                                phone = contact.rawPhone,
                                                                message = "Merhaba ${contact.name}, ${student.fullName} hakkında bilgilendirme yapmak istedim."
                                                            )
                                                            if (!launched) {
                                                                Toast.makeText(context, "WhatsApp açılamadı.", Toast.LENGTH_SHORT).show()
                                                            }
                                                        },
                                                        modifier = Modifier.testTag("btn_detail_whatsapp_chat")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.AutoMirrored.Filled.Send,
                                                            contentDescription = "WhatsApp Mesaj Gönder",
                                                            tint = Color(0xFF10B981),
                                                            modifier = Modifier.size(19.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            if (isConfirmingDelete && onSaveParentPhone != null) {
                                                Surface(
                                                    color = Color(0xFFDC2626).copy(alpha = if (isDarkTheme) 0.16f else 0.08f),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                                    shape = RoundedCornerShape(10.dp),
                                                    border = BorderStroke(1.dp, Color(0xFFDC2626).copy(alpha = 0.35f))
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        Text(
                                                            text = "Numara silinsin mi?",
                                                            fontSize = 11.5.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        TextButton(
                                                            onClick = { pendingDeleteContact = null },
                                                            modifier = Modifier.heightIn(min = 48.dp)
                                                        ) {
                                                            Text("Vazgeç", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                                        }
                                                        Button(
                                                            onClick = {
                                                                onSaveParentPhone(contact.email, "", contact.relationship)
                                                                pendingDeleteContact = null
                                                                showPhoneEditor = false
                                                            },
                                                            shape = RoundedCornerShape(9.dp),
                                                            colors = ButtonDefaults.buttonColors(
                                                                containerColor = Color(0xFFDC2626),
                                                                contentColor = Color.White
                                                            ),
                                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                                            modifier = Modifier
                                                                .heightIn(min = 48.dp)
                                                                .testTag("btn_detail_confirm_delete_parent_phone")
                                                        ) {
                                                            Text("Sil", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                if (!student.isParentLinked && parentContacts.isNotEmpty()) {
                                    OutlinedButton(
                                        onClick = {
                                            val firstContact = parentContacts.first()
                                            val inviteMsg = DirectWhatsAppHelper.buildStudentInviteWhatsAppText(classRoom, student)
                                            DirectWhatsAppHelper.sendTextToWhatsApp(
                                                context = context,
                                                phone = firstContact.rawPhone,
                                                message = inviteMsg
                                            )
                                        },
                                        shape = RoundedCornerShape(11.dp),
                                        border = BorderStroke(1.dp, Color(0xFF10B981)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("btn_detail_send_invite_whatsapp")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Send,
                                            contentDescription = null,
                                            tint = Color(0xFF059669),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Katılım Kodunu WhatsApp'tan Gönder",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isDarkTheme) Color(0xFF34D399) else Color(0xFF047857)
                                        )
                                    }
                                }
                            }

                            if (showPhoneEditor && onSaveParentPhone != null) {
                                if (student.allLinkedParents.size > 1) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        student.allLinkedParents.forEach { acc ->
                                            val isPicked = editingTargetEmail.equals(acc.email, ignoreCase = true)
                                            Surface(
                                                onClick = {
                                                    editingTargetEmail = acc.email
                                                    val formattedAcc = DirectWhatsAppHelper.formatPhoneInputLive(acc.phone)
                                                    editingPhoneDraft = TextFieldValue(formattedAcc, TextRange(formattedAcc.length))
                                                    editingRelDraft = acc.relationship.ifBlank { "Veli" }
                                                    editingPhoneError = null
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                color = if (isPicked) Color(0xFF10B981).copy(alpha = 0.2f) else surfaceBg,
                                                border = BorderStroke(1.dp, if (isPicked) Color(0xFF10B981) else borderCol),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier.padding(horizontal = 6.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = acc.name,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        color = if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf("Anne", "Baba", "Veli").forEach { rel ->
                                        val selectedRel = editingRelDraft.equals(rel, ignoreCase = true)
                                        Surface(
                                            onClick = { editingRelDraft = rel },
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (selectedRel) Color(0xFF10B981).copy(alpha = 0.2f) else surfaceBg,
                                            border = BorderStroke(1.dp, if (selectedRel) Color(0xFF10B981) else borderCol),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = rel,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = if (selectedRel) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                    color = if (selectedRel) {
                                                        if (isDarkTheme) Color(0xFF34D399) else Color(0xFF047857)
                                                    } else {
                                                        if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = editingPhoneDraft,
                                    onValueChange = { incoming ->
                                        val (formatted, cursor) = DirectWhatsAppHelper.formatPhoneInputWithCursor(
                                            previousFormatted = editingPhoneDraft.text,
                                            newRaw = incoming.text,
                                            newCursorIndex = incoming.selection.end
                                        )
                                        editingPhoneDraft = TextFieldValue(
                                            text = formatted,
                                            selection = TextRange(cursor.coerceIn(0, formatted.length))
                                        )
                                        editingPhoneError = null
                                    },
                                    label = { Text("Veli Telefonu (0506 381 41 41)", fontSize = 12.sp) },
                                    singleLine = true,
                                    isError = editingPhoneError != null,
                                    supportingText = {
                                        Text(
                                            text = editingPhoneError ?: "Her veli kullanıcısı için yalnızca 1 numara kaydedilebilir.",
                                            fontSize = 11.sp
                                        )
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Color(0xFF10B981),
                                        focusedLabelColor = Color(0xFF10B981)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("input_detail_parent_phone")
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { showPhoneEditor = false },
                                        shape = RoundedCornerShape(11.dp),
                                        modifier = Modifier
                                            .weight(0.8f)
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Text("Vazgeç", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Button(
                                        onClick = {
                                            val normalizedFormatted = DirectWhatsAppHelper.formatPhoneInputLive(editingPhoneDraft.text)
                                            if (normalizedFormatted.isEmpty() || !DirectWhatsAppHelper.isValidPhone(normalizedFormatted)) {
                                                editingPhoneError = "Geçerli bir telefon numarası girin (ör. 0506 381 41 41)."
                                                return@Button
                                            }
                                            editingPhoneDraft = TextFieldValue(normalizedFormatted, TextRange(normalizedFormatted.length))
                                            onSaveParentPhone(editingTargetEmail, normalizedFormatted, editingRelDraft)
                                            showPhoneEditor = false
                                        },
                                        shape = RoundedCornerShape(11.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFF059669),
                                            contentColor = Color.White
                                        ),
                                        modifier = Modifier
                                            .weight(1.2f)
                                            .heightIn(min = 48.dp)
                                            .testTag("btn_detail_save_parent_phone")
                                    ) {
                                        Text("Telefonu Kaydet", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                                    }
                                }
                            }
                        }
                    }

                    // Tek Sayfalık Veli Gelişim Karnesi (PDF + Doğrudan WhatsApp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                try {
                                    val pdfUri = StudentReportCardPdfHelper.exportStudentReportCardPdf(
                                        context = context,
                                        classRoom = classRoom,
                                        student = student
                                    )
                                    ExcelPdfHelper.shareFile(
                                        context = context,
                                        uri = pdfUri,
                                        mimeType = "application/pdf",
                                        chooserTitle = "${student.fullName} — Gelişim Karnesi (PDF)"
                                    )
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Karne PDF oluşturulamadı: ${e.message}", Toast.LENGTH_SHORT).show()
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.2.dp, BirizTurquoise),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (isDarkTheme) BirizTurquoise.copy(alpha = 0.14f) else Color(0xFFF0FDFA)
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_detail_student_report_card_pdf")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PictureAsPdf,
                                contentDescription = "Öğrenci Gelişim Karnesi PDF",
                                tint = if (isDarkTheme) BirizTurquoise else Color(0xFF0F766E),
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Karne PDF",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = if (isDarkTheme) BirizTurquoise else Color(0xFF0F766E)
                            )
                        }

                        Button(
                            onClick = {
                                when {
                                    parentContacts.isEmpty() -> {
                                        showPhoneEditor = true
                                        Toast.makeText(
                                            context,
                                            "Önce veli telefonunu ekleyin; ardından tek dokunuşla WhatsApp'a gönderebilirsiniz.",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                    parentContacts.size == 1 -> {
                                        try {
                                            val pdfUri = StudentReportCardPdfHelper.exportStudentReportCardPdf(
                                                context = context,
                                                classRoom = classRoom,
                                                student = student
                                            )
                                            DirectWhatsAppHelper.sendPdfToWhatsApp(
                                                context = context,
                                                phone = parentContacts.first().rawPhone,
                                                pdfUri = pdfUri,
                                                caption = "Sayın Velimiz, ${student.fullName} gelişim karnesi ektedir."
                                            )
                                        } catch (e: Exception) {
                                            Toast.makeText(context, "Karne PDF oluşturulamadı: ${e.message}", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                    else -> {
                                        showMultiParentPdfPicker = true
                                    }
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF059669),
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1.15f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_detail_student_report_card_whatsapp")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Karne PDF WhatsApp Gönder",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "WhatsApp PDF",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (parentEmailContacts.isNotEmpty()) {
                        Button(
                            onClick = {
                                try {
                                    val pdfUri = StudentReportCardPdfHelper.exportStudentReportCardPdf(
                                        context = context,
                                        classRoom = classRoom,
                                        student = student
                                    )
                                    val ok = DirectWhatsAppHelper.sendEmailWithOptionalPdf(
                                        context = context,
                                        recipientEmails = parentEmailContacts.map { it.email },
                                        subject = "${student.fullName} — ${classRoom.gradeLevel}/${classRoom.section} Gelişim Karnesi",
                                        body = "Sayın Velimiz,\n\nÖğrencimiz ${student.fullName} (${classRoom.gradeLevel}/${classRoom.section}) için hazırlanan güncel gelişim karnesi (PDF) ekte yer almaktadır.\n\nİyi çalışmalar dileriz.",
                                        pdfUri = pdfUri
                                    )
                                    if (!ok) {
                                        Toast.makeText(context, "Gmail uygulaması açılamadı.", Toast.LENGTH_SHORT).show()
                                    }
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Karne PDF oluşturulamadı: ${e.message}", Toast.LENGTH_SHORT).show()
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFDC2626),
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_detail_student_report_card_gmail")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Email,
                                contentDescription = "Karne PDF Gmail ile Gönder",
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (parentEmailContacts.size > 1) {
                                    "Gelişim Karnesi → Gmail PDF (${parentEmailContacts.size} Veli)"
                                } else {
                                    "Gelişim Karnesi → Gmail PDF"
                                },
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (showMultiParentPdfPicker && parentContacts.size > 1) {
                        AlertDialog(
                            onDismissRequest = { showMultiParentPdfPicker = false },
                            title = { Text("Hangi Veliye Gönderilsin?", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp) },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    parentContacts.forEach { contact ->
                                        OutlinedButton(
                                            onClick = {
                                                showMultiParentPdfPicker = false
                                                try {
                                                    val pdfUri = StudentReportCardPdfHelper.exportStudentReportCardPdf(
                                                        context = context,
                                                        classRoom = classRoom,
                                                        student = student
                                                    )
                                                    DirectWhatsAppHelper.sendPdfToWhatsApp(
                                                        context = context,
                                                        phone = contact.rawPhone,
                                                        pdfUri = pdfUri,
                                                        caption = "Sayın Velimiz, ${student.fullName} gelişim karnesi ektedir."
                                                    )
                                                } catch (e: Exception) {
                                                    Toast.makeText(context, "Karne PDF oluşturulamadı: ${e.message}", Toast.LENGTH_SHORT).show()
                                                }
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Text(
                                                text = "${contact.label} • ${contact.displayPhone}",
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            },
                            confirmButton = {},
                            dismissButton = {
                                TextButton(onClick = { showMultiParentPdfPicker = false }) {
                                    Text("İptal")
                                }
                            }
                        )
                    }

                    // Alt Eylem Butonları: Sil ve Düzenle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDelete,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.2.dp, Color(0xFFEF4444)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (isDarkTheme) Color(0x20EF4444) else Color(0xFFFEF2F2)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_detail_delete_student")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = null,
                                tint = Color(0xFFEF4444),
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Sil",
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFEF4444)
                            )
                        }

                        CommGradientActionButton(
                            text = "Düzenle",
                            icon = Icons.Default.Edit,
                            gradient = CommDesignTokens.heroGradient(isDarkTheme),
                            onClick = onEdit,
                            modifier = Modifier
                                .weight(1.3f)
                                .testTag("btn_detail_edit_student")
                        )
                    }
                }
            }
        }
    }
}

/**
 * Öğrenci Silme Onay Diyaloğu (Kazara Silmeyi Önler)
 */
@Composable
fun DeleteStudentConfirmDialog(
    student: Student,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    confirmTestTag: String = "btn_confirm_delete_student"
) {
    val surfaceBg = if (isDarkTheme) BirizDarkSurfaceGlass else Color.White
    val borderCol = if (isDarkTheme) BirizDarkCardBorder else BirizBorder

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = surfaceBg,
            border = BorderStroke(1.dp, borderCol),
            shadowElevation = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = "Öğrenciyi Sil",
                    subtitle = "No ${student.studentNumber} • ${student.fullName}",
                    icon = Icons.Default.Warning,
                    gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                    onDismiss = onDismiss
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "${student.studentNumber} numaralı ${student.fullName} sınıf listesinden kalıcı olarak silinecektir.",
                        fontSize = 13.5.sp,
                        color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary,
                        lineHeight = 19.sp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = "İptal",
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkTheme) Color.White else BirizNavyPrimary
                            )
                        }

                        CommGradientActionButton(
                            text = "Evet, Sil",
                            icon = Icons.Default.Delete,
                            gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                            onClick = onConfirm,
                            modifier = Modifier
                                .weight(1.25f)
                                .testTag(confirmTestTag)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Öğrenci Bilgilerini Düzenleme Modal Diyaloğu
 */
@Composable
fun EditStudentDialog(
    student: Student,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Int, String, String) -> Unit
) {
    val initialParts = student.fullName.trim().split(" ")
    val initialFirst = if (initialParts.size > 1) initialParts.dropLast(1).joinToString(" ") else initialParts.firstOrNull() ?: ""
    val initialLast = if (initialParts.size > 1) initialParts.last() else ""

    var editNoInput by remember { mutableStateOf(student.studentNumber) }
    var editFirstNameInput by remember { mutableStateOf(initialFirst) }
    var editLastNameInput by remember { mutableStateOf(initialLast) }
    var editGender by remember { mutableStateOf(student.gender) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val uppercaseFirstName = TurkishTextHelper.toTurkishUpperCase(editFirstNameInput)
    val uppercaseLastName = TurkishTextHelper.toTurkishUpperCase(editLastNameInput)
    val surfaceBg = if (isDarkTheme) BirizDarkSurfaceGlass else Color.White
    val borderCol = if (isDarkTheme) BirizDarkCardBorder else BirizBorder

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = surfaceBg,
            border = BorderStroke(1.dp, borderCol),
            shadowElevation = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = "Öğrenciyi Düzenle",
                    subtitle = "No ${student.studentNumber} • ${student.fullName}",
                    icon = Icons.Default.Edit,
                    gradient = CommDesignTokens.royalGradient(isDarkTheme),
                    onDismiss = onDismiss
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GenderSegmentToggle(
                            selectedGender = editGender,
                            onSelect = { editGender = it },
                            isDarkTheme = isDarkTheme,
                            modifier = Modifier
                                .weight(1.1f)
                                .fillMaxHeight()
                        )

                        OutlinedTextField(
                            value = editNoInput,
                            onValueChange = {
                                if (it.all { c -> c.isDigit() } && it.length <= 6) {
                                    editNoInput = it
                                    errorMessage = null
                                }
                            },
                            label = { Text("Okul No") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = if (isDarkTheme) Color.White else BirizTextPrimary,
                                unfocusedTextColor = if (isDarkTheme) Color.White else BirizTextPrimary,
                                focusedBorderColor = BirizTurquoise,
                                unfocusedBorderColor = borderCol
                            )
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = uppercaseFirstName,
                            onValueChange = {
                                editFirstNameInput = it
                                errorMessage = null
                            },
                            label = { Text("Adı") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = if (isDarkTheme) Color.White else BirizTextPrimary,
                                unfocusedTextColor = if (isDarkTheme) Color.White else BirizTextPrimary,
                                focusedBorderColor = BirizTurquoise,
                                unfocusedBorderColor = borderCol
                            )
                        )

                        OutlinedTextField(
                            value = uppercaseLastName,
                            onValueChange = {
                                editLastNameInput = it
                                errorMessage = null
                            },
                            label = { Text("Soyadı") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = if (isDarkTheme) Color.White else BirizTextPrimary,
                                unfocusedTextColor = if (isDarkTheme) Color.White else BirizTextPrimary,
                                focusedBorderColor = BirizTurquoise,
                                unfocusedBorderColor = borderCol
                            )
                        )
                    }

                    if (errorMessage != null) {
                        Text(
                            text = errorMessage ?: "",
                            color = BirizError,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("İptal", fontWeight = FontWeight.Bold, color = if (isDarkTheme) Color.White else BirizNavyPrimary)
                        }

                        CommGradientActionButton(
                            text = "Güncelle",
                            icon = Icons.Default.Edit,
                            gradient = CommDesignTokens.royalGradient(isDarkTheme),
                            onClick = {
                                val no = editNoInput.toIntOrNull()
                                if (no == null || no <= 0) {
                                    errorMessage = "Lütfen geçerli bir numara giriniz."
                                    return@CommGradientActionButton
                                }
                                if (uppercaseFirstName.trim().length < 2) {
                                    errorMessage = "Lütfen öğrenci adını giriniz."
                                    return@CommGradientActionButton
                                }
                                if (uppercaseLastName.trim().length < 2) {
                                    errorMessage = "Lütfen öğrenci soyadını giriniz."
                                    return@CommGradientActionButton
                                }
                                val updatedFullName = "${uppercaseFirstName.trim()} ${uppercaseLastName.trim()}"
                                onConfirm(no, updatedFullName, editGender)
                            },
                            modifier = Modifier.weight(1.4f)
                        )
                    }
                }
            }
        }
    }
}

/**
 * FAB ve harici tetikleyiciler için Açılır Öğrenci Ekleme Diyaloğu
 */
@Composable
fun AddStudentDialog(
    gradeLevel: Int,
    section: String,
    isDarkTheme: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (Int, String, String) -> Unit
) {
    var studentNoInput by remember { mutableStateOf("") }
    var firstNameInput by remember { mutableStateOf("") }
    var lastNameInput by remember { mutableStateOf("") }
    var selectedGender by remember { mutableStateOf("Erkek") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val uppercaseFirstName = TurkishTextHelper.toTurkishUpperCase(firstNameInput)
    val uppercaseLastName = TurkishTextHelper.toTurkishUpperCase(lastNameInput)
    val surfaceBg = if (isDarkTheme) BirizDarkSurfaceGlass else Color.White
    val borderCol = if (isDarkTheme) BirizDarkCardBorder else BirizBorder

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = surfaceBg,
            border = BorderStroke(1.dp, borderCol),
            shadowElevation = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = "Yeni Öğrenci Ekle",
                    subtitle = "$gradeLevel/$section Şubesi",
                    icon = Icons.Default.PersonAdd,
                    gradient = CommDesignTokens.heroGradient(isDarkTheme),
                    onDismiss = onDismiss
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GenderSegmentToggle(
                            selectedGender = selectedGender,
                            onSelect = { selectedGender = it },
                            isDarkTheme = isDarkTheme,
                            modifier = Modifier
                                .weight(1.1f)
                                .fillMaxHeight()
                        )

                        OutlinedTextField(
                            value = studentNoInput,
                            onValueChange = {
                                if (it.all { c -> c.isDigit() } && it.length <= 6) {
                                    studentNoInput = it
                                    validationError = null
                                }
                            },
                            label = { Text("Okul No") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = if (isDarkTheme) Color.White else BirizTextPrimary,
                                unfocusedTextColor = if (isDarkTheme) Color.White else BirizTextPrimary,
                                focusedBorderColor = BirizTurquoise,
                                unfocusedBorderColor = borderCol
                            )
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = uppercaseFirstName,
                            onValueChange = {
                                firstNameInput = it
                                validationError = null
                            },
                            label = { Text("Adı") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = if (isDarkTheme) Color.White else BirizTextPrimary,
                                unfocusedTextColor = if (isDarkTheme) Color.White else BirizTextPrimary,
                                focusedBorderColor = BirizTurquoise,
                                unfocusedBorderColor = borderCol
                            )
                        )

                        OutlinedTextField(
                            value = uppercaseLastName,
                            onValueChange = {
                                lastNameInput = it
                                validationError = null
                            },
                            label = { Text("Soyadı") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = if (isDarkTheme) Color.White else BirizTextPrimary,
                                unfocusedTextColor = if (isDarkTheme) Color.White else BirizTextPrimary,
                                focusedBorderColor = BirizTurquoise,
                                unfocusedBorderColor = borderCol
                            )
                        )
                    }

                    if (validationError != null) {
                        Text(
                            text = validationError ?: "",
                            color = BirizError,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("İptal", fontWeight = FontWeight.Bold, color = if (isDarkTheme) Color.White else BirizNavyPrimary)
                        }

                        CommGradientActionButton(
                            text = "Kaydet",
                            icon = Icons.Default.PersonAdd,
                            gradient = CommDesignTokens.emeraldGradient(isDarkTheme),
                            onClick = {
                                val no = studentNoInput.toIntOrNull()
                                if (no == null || no <= 0) {
                                    validationError = "Lütfen geçerli bir okul numarası giriniz."
                                    return@CommGradientActionButton
                                }
                                if (uppercaseFirstName.trim().length < 2) {
                                    validationError = "Lütfen ad giriniz."
                                    return@CommGradientActionButton
                                }
                                if (uppercaseLastName.trim().length < 2) {
                                    validationError = "Lütfen soyad giriniz."
                                    return@CommGradientActionButton
                                }
                                val full = "${uppercaseFirstName.trim()} ${uppercaseLastName.trim()}"
                                onConfirm(no, full, selectedGender)
                            },
                            modifier = Modifier.weight(1.45f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun GenderSegmentToggle(
    selectedGender: String,
    onSelect: (String) -> Unit,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
    kizTestTag: String? = null,
    erkekTestTag: String? = null
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isDarkTheme) Color(0x350F172A) else Color(0xFFF8FAFC),
        border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val isKiz = selectedGender.equals("Kız", ignoreCase = true)
            Surface(
                onClick = { onSelect("Kız") },
                shape = RoundedCornerShape(10.dp),
                color = if (isKiz) Color(0xFFDB2777) else Color.Transparent,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .then(if (kizTestTag != null) Modifier.testTag(kizTestTag) else Modifier)
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Kız ♀",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isKiz) Color.White else if (isDarkTheme) Color(0xFFF472B6) else Color(0xFF9D174D)
                    )
                }
            }

            val isErkek = selectedGender.equals("Erkek", ignoreCase = true)
            Surface(
                onClick = { onSelect("Erkek") },
                shape = RoundedCornerShape(10.dp),
                color = if (isErkek) Color(0xFF0284C7) else Color.Transparent,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .then(if (erkekTestTag != null) Modifier.testTag(erkekTestTag) else Modifier)
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Erkek ♂",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isErkek) Color.White else if (isDarkTheme) Color(0xFF38BDF8) else Color(0xFF0369A1)
                    )
                }
            }
        }
    }
}
