package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ClassRoom
import com.example.data.model.Student
import com.example.ui.screens.CommDesignTokens
import com.example.ui.screens.CommGradientActionButton
import com.example.ui.screens.CommGradientDialogHeader
import com.example.ui.screens.CommIconActionButton
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizBorder
import com.example.ui.theme.BirizDarkCardBorder
import com.example.ui.theme.BirizDarkSurfaceGlass
import com.example.ui.theme.BirizDarkTextPrimary
import com.example.ui.theme.BirizDarkTextSecondary
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizSuccess
import com.example.ui.theme.BirizTextPrimary
import com.example.ui.theme.BirizTextSecondary
import com.example.ui.theme.BirizTurquoise
import com.example.util.ClassroomDutyRotationHelper
import java.util.UUID

/**
 * Akıllı Tahta "Sınıf Nöbetçisi & Görevli Rotasyonu" yönetim diyaloğu.
 * Öğretmen bu haftanın görevlilerini görebilir, tek tıkla adil rotasyon başlatabilir,
 * görevleri özelleştirebilir, mazeretli öğrenciyi değiştirebilir ve Akıllı Tahta mini kartını açıp kapatabilir.
 */
@Composable
fun ClassroomDutyRotationDialog(
    classRoom: ClassRoom,
    students: List<Student>,
    isDarkTheme: Boolean,
    isSmartBoardConnected: Boolean,
    onDutyStateChanged: (ClassroomDutyRotationHelper.DutyRotationState) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var dutyState by remember(classRoom.id, students.size) {
        mutableStateOf(
            ClassroomDutyRotationHelper.loadOrAutoRotateForCurrentWeek(
                context = context,
                classId = classRoom.id,
                students = students
            )
        )
    }
    var roleToSwap by remember { mutableStateOf<ClassroomDutyRotationHelper.DutyAssignment?>(null) }
    var roleToDelete by remember { mutableStateOf<ClassroomDutyRotationHelper.DutyRole?>(null) }
    var showRoleCustomizer by remember { mutableStateOf(false) }
    var newRoleTitle by remember { mutableStateOf("") }

    val surfaceBg = if (isDarkTheme) BirizDarkSurfaceGlass else Color.White
    val borderCol = if (isDarkTheme) BirizDarkCardBorder else BirizBorder
    val primaryText = if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
    val innerBg = if (isDarkTheme) Color(0xFF0F172A) else Color(0xFFF8FAFC)

    val roleAccents = remember {
        listOf(
            BirizTurquoise,
            BirizAmber,
            Color(0xFF8B5CF6),
            BirizSuccess,
            Color(0xFF2563EB)
        )
    }

    fun persistAndNotify(updated: ClassroomDutyRotationHelper.DutyRotationState) {
        dutyState = updated
        ClassroomDutyRotationHelper.saveState(context, classRoom.id, updated)
        onDutyStateChanged(updated)
    }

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
                .testTag("classroom_duty_rotation_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = "Nöbetçi & Görevliler",
                    subtitle = "${classRoom.gradeLevel}/${classRoom.section} • ${dutyState.weekLabel.ifBlank { "Bu Hafta" }}",
                    icon = Icons.Default.EmojiEvents,
                    gradient = CommDesignTokens.violetGradient(isDarkTheme),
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
                    // Akıllı Tahta Mini Kart Anahtarı
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (dutyState.showOnSmartBoard) {
                            BirizTurquoise.copy(alpha = if (isDarkTheme) 0.16f else 0.09f)
                        } else {
                            innerBg
                        },
                        border = BorderStroke(
                            1.dp,
                            if (dutyState.showOnSmartBoard) BirizTurquoise.copy(alpha = 0.45f) else borderCol
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (dutyState.showOnSmartBoard) {
                                    BirizTurquoise.copy(alpha = 0.18f)
                                } else {
                                    secondaryText.copy(alpha = 0.12f)
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Tv,
                                        contentDescription = null,
                                        tint = if (dutyState.showOnSmartBoard) BirizTurquoise else secondaryText,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Akıllı Tahtada Göster",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = primaryText
                                )
                                Text(
                                    text = if (isSmartBoardConnected) "Bağlı • Anlık yansır" else "Bağlandığında üst şeritte",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (isSmartBoardConnected) BirizSuccess else secondaryText
                                )
                            }
                            Switch(
                                checked = dutyState.showOnSmartBoard,
                                onCheckedChange = { checked ->
                                    persistAndNotify(dutyState.copy(showOnSmartBoard = checked))
                                },
                                colors = SwitchDefaults.colors(checkedTrackColor = BirizTurquoise),
                                modifier = Modifier.testTag("duty_smartboard_visibility_switch")
                            )
                        }
                    }

                    // Bu Haftanın Görevlileri
                    if (students.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = innerBg,
                            border = BorderStroke(1.dp, borderCol),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Önce Sınıf Listesi'ne öğrenci ekleyin.",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = secondaryText,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            dutyState.assignments.forEachIndexed { index, assignment ->
                                val servedTimes = dutyState.assignmentCounts[assignment.studentId] ?: 1
                                val accent = roleAccents[index % roleAccents.size]
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = innerBg,
                                    border = BorderStroke(1.dp, accent.copy(alpha = if (isDarkTheme) 0.34f else 0.24f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(IntrinsicSize.Min),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(4.dp)
                                                .fillMaxHeight()
                                                .background(accent)
                                        )
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = accent.copy(alpha = 0.16f),
                                                modifier = Modifier.size(38.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(assignment.roleEmoji, fontSize = 18.sp)
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = assignment.roleTitle,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = accent
                                                )
                                                Text(
                                                    text = assignment.studentName,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = primaryText,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "No ${assignment.studentNumber.ifBlank { "-" }} • ${servedTimes}x",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = secondaryText
                                                )
                                            }
                                            CommIconActionButton(
                                                icon = Icons.Default.SwapHoriz,
                                                contentDescription = "Öğrenci Değiştir",
                                                onClick = { roleToSwap = assignment },
                                                containerColor = accent.copy(alpha = if (isDarkTheme) 0.20f else 0.12f),
                                                tint = if (isDarkTheme) accent else BirizNavyPrimary,
                                                modifier = Modifier.testTag("duty_swap_${assignment.roleId}")
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Aksiyon Satırı: Adil Rotasyon + Görevleri Düzenle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CommGradientActionButton(
                                text = "Adil Rotasyon Yap",
                                icon = Icons.Default.Refresh,
                                gradient = CommDesignTokens.violetGradient(isDarkTheme),
                                onClick = {
                                    val next = ClassroomDutyRotationHelper.rotateFairly(
                                        currentState = dutyState,
                                        students = students
                                    )
                                    persistAndNotify(next)
                                },
                                modifier = Modifier
                                    .weight(1.28f)
                                    .testTag("duty_rotate_fairly_button")
                            )

                            OutlinedButton(
                                onClick = { showRoleCustomizer = !showRoleCustomizer },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    1.2.dp,
                                    if (showRoleCustomizer) BirizTurquoise else borderCol
                                ),
                                modifier = Modifier
                                    .weight(0.92f)
                                    .heightIn(min = 48.dp)
                                    .testTag("duty_customize_roles_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Görevler",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                                    maxLines = 1
                                )
                            }
                        }

                        // Görev Rollerini Özelleştirme Paneli
                        if (showRoleCustomizer) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = innerBg,
                                border = BorderStroke(1.dp, borderCol),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "Görev Tanımları (${dutyState.roles.size})",
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = primaryText
                                        )
                                        Text(
                                            text = "Göreve dokunarak aktif/pasif yapın veya sağdaki simgeden silin.",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = secondaryText
                                        )
                                    }

                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        val canDeleteRole = dutyState.roles.size > 1
                                        dutyState.roles.forEach { role ->
                                            val rowBg = if (role.enabled) {
                                                BirizTurquoise.copy(alpha = if (isDarkTheme) 0.16f else 0.10f)
                                            } else {
                                                surfaceBg
                                            }
                                            val rowBorder = if (role.enabled) {
                                                BirizTurquoise.copy(alpha = 0.45f)
                                            } else {
                                                borderCol
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(13.dp),
                                                color = rowBg,
                                                border = BorderStroke(1.dp, rowBorder),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .heightIn(min = 48.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .heightIn(min = 48.dp)
                                                            .clip(RoundedCornerShape(topStart = 13.dp, bottomStart = 13.dp))
                                                            .clickable {
                                                                val updated = ClassroomDutyRotationHelper.toggleRoleEnabled(
                                                                    state = dutyState,
                                                                    roleId = role.id,
                                                                    students = students
                                                                )
                                                                if (updated !== dutyState) {
                                                                    persistAndNotify(updated)
                                                                }
                                                            }
                                                            .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
                                                            .testTag("duty_toggle_role_${role.id}"),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Surface(
                                                            shape = CircleShape,
                                                            color = if (role.enabled) BirizTurquoise else Color.Transparent,
                                                            border = if (role.enabled) null else BorderStroke(1.5.dp, secondaryText.copy(alpha = 0.45f)),
                                                            modifier = Modifier.size(22.dp)
                                                        ) {
                                                            if (role.enabled) {
                                                                Box(contentAlignment = Alignment.Center) {
                                                                    Icon(
                                                                        imageVector = Icons.Default.Check,
                                                                        contentDescription = null,
                                                                        tint = Color.White,
                                                                        modifier = Modifier.size(14.dp)
                                                                    )
                                                                }
                                                            }
                                                        }
                                                        Spacer(modifier = Modifier.width(8.dp))
                                                        Text(
                                                            text = role.emoji,
                                                            fontSize = 15.sp
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(
                                                            text = role.title,
                                                            fontSize = 13.sp,
                                                            fontWeight = if (role.enabled) FontWeight.Bold else FontWeight.Medium,
                                                            color = if (role.enabled) primaryText else secondaryText,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Surface(
                                                            shape = RoundedCornerShape(999.dp),
                                                            color = if (role.enabled) {
                                                                BirizTurquoise.copy(alpha = 0.22f)
                                                            } else {
                                                                secondaryText.copy(alpha = 0.12f)
                                                            }
                                                        ) {
                                                            Text(
                                                                text = if (role.enabled) "Aktif" else "Pasif",
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.ExtraBold,
                                                                color = if (role.enabled) {
                                                                    if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                                                                } else {
                                                                    secondaryText
                                                                },
                                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                    }
                                                    IconButton(
                                                        onClick = { roleToDelete = role },
                                                        enabled = canDeleteRole,
                                                        modifier = Modifier.testTag("duty_delete_role_${role.id}")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.DeleteOutline,
                                                            contentDescription = "${role.title} görevini sil",
                                                            tint = if (canDeleteRole) {
                                                                Color(0xFFDC2626)
                                                            } else {
                                                                secondaryText.copy(alpha = 0.35f)
                                                            },
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = newRoleTitle,
                                            onValueChange = { if (it.length <= 28) newRoleTitle = it },
                                            placeholder = { Text("Yeni görev (örn. Beslenme)", fontSize = 12.sp) },
                                            singleLine = true,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("duty_new_role_input")
                                        )
                                        Button(
                                            onClick = {
                                                val clean = newRoleTitle.trim()
                                                if (clean.isBlank()) return@Button
                                                val newRole = ClassroomDutyRotationHelper.DutyRole(
                                                    id = "custom_${UUID.randomUUID().toString().take(6)}",
                                                    title = clean,
                                                    emoji = "🌟",
                                                    enabled = true
                                                )
                                                val updated = ClassroomDutyRotationHelper.addRole(
                                                    state = dutyState,
                                                    role = newRole,
                                                    students = students
                                                )
                                                newRoleTitle = ""
                                                persistAndNotify(updated)
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = BirizNavyPrimary),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("duty_add_role_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Add,
                                                contentDescription = "Görev Ekle",
                                                tint = Color.White,
                                                modifier = Modifier.size(19.dp)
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

    // Tek Görevde Öğrenci Değiştirme Diyaloğu
    val swapping = roleToSwap
    if (swapping != null) {
        val sortedStudents = remember(students) {
            students.sortedWith(
                compareBy(
                    { it.studentNumber.trim().toIntOrNull() ?: Int.MAX_VALUE },
                    { it.fullName }
                )
            )
        }
        Dialog(
            onDismissRequest = { roleToSwap = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = surfaceBg,
                border = BorderStroke(1.dp, borderCol),
                shadowElevation = 14.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 20.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    CommGradientDialogHeader(
                        title = "${swapping.roleEmoji} ${swapping.roleTitle}",
                        subtitle = "Öğrenci Seç",
                        icon = Icons.Default.SwapHoriz,
                        gradient = CommDesignTokens.heroGradient(isDarkTheme),
                        onDismiss = { roleToSwap = null }
                    )

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(sortedStudents, key = { it.id }) { stu ->
                            val count = dutyState.assignmentCounts[stu.id] ?: 0
                            val isCurrent = stu.id == swapping.studentId
                            Surface(
                                shape = RoundedCornerShape(13.dp),
                                color = if (isCurrent) BirizTurquoise.copy(alpha = 0.16f) else innerBg,
                                border = BorderStroke(1.dp, if (isCurrent) BirizTurquoise else borderCol),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .clickable {
                                        val updated = ClassroomDutyRotationHelper.replaceStudentForRole(
                                            state = dutyState,
                                            roleId = swapping.roleId,
                                            newStudent = stu
                                        )
                                        persistAndNotify(updated)
                                        roleToSwap = null
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${stu.studentNumber.ifBlank { "-" }}. ${stu.fullName}",
                                        fontSize = 13.5.sp,
                                        fontWeight = if (isCurrent) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = primaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (isCurrent) {
                                            BirizTurquoise.copy(alpha = 0.22f)
                                        } else {
                                            secondaryText.copy(alpha = 0.12f)
                                        }
                                    ) {
                                        Text(
                                            text = "${count}x",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isCurrent) BirizTurquoise else secondaryText,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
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

    // Görev Tanımı Silme Onayı
    val deleting = roleToDelete
    if (deleting != null) {
        AlertDialog(
            onDismissRequest = { roleToDelete = null },
            containerColor = surfaceBg,
            title = {
                Text(
                    text = "Görevi Sil",
                    fontWeight = FontWeight.ExtraBold,
                    color = primaryText
                )
            },
            text = {
                Text(
                    text = "\"${deleting.emoji} ${deleting.title}\" görev tanımını listeden kalıcı olarak silmek istiyor musunuz?",
                    fontSize = 13.5.sp,
                    color = secondaryText
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val updated = ClassroomDutyRotationHelper.removeRole(
                            state = dutyState,
                            roleId = deleting.id,
                            students = students
                        )
                        persistAndNotify(updated)
                        roleToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("confirm_delete_duty_role_button")
                ) {
                    Text("Sil", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { roleToDelete = null },
                    modifier = Modifier.testTag("cancel_delete_duty_role_button")
                ) {
                    Text("Vazgeç", color = secondaryText, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}
