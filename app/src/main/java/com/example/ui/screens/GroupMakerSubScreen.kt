package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PersonAddAlt1
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ClassRoom
import com.example.data.model.GroupColorTheme
import com.example.data.model.GroupDistributionConfig
import com.example.data.model.GroupDistributionMode
import com.example.data.model.GroupMakerState
import com.example.data.model.GroupTeam
import com.example.data.model.Student
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizDarkCardBorder
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizTurquoise
import com.example.util.ExcelPdfHelper
import com.example.util.GroupMakerHelper
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GroupMakerSubScreen(
    classRoom: ClassRoom,
    students: List<Student>,
    groupMakerState: GroupMakerState,
    isDarkTheme: Boolean,
    onOpenWizard: () -> Unit,
    onCloseWizard: () -> Unit,
    onSaveConfig: (GroupDistributionConfig) -> Unit,
    onDistribute: (GroupDistributionConfig?) -> Unit,
    onReshuffle: () -> Unit,
    onDistributeUnassigned: () -> Unit,
    onPickRandomLeadersForAll: () -> Unit,
    onPickRandomLeaderForGroup: (String) -> Unit,
    onToggleLeader: (String, String) -> Unit,
    onRenameGroup: (String, String) -> Unit,
    onChangeGroupColor: (String, GroupColorTheme) -> Unit,
    onAddNewGroup: () -> Unit,
    onDeleteGroup: (String) -> Unit,
    onOpenSwapModal: (String) -> Unit,
    onCloseSwapModal: () -> Unit,
    onSwapStudents: (String, String) -> Unit,
    onMoveStudent: (String, String) -> Unit,
    onRemoveStudent: (String) -> Unit,
    onResetGroups: () -> Unit = {},
    onBackToClassList: () -> Unit
) {
    val context = LocalContext.current
    var isExportMenuOpen by remember { mutableStateOf(false) }
    var groupToRename by remember { mutableStateOf<GroupTeam?>(null) }
    var groupToChangeColor by remember { mutableStateOf<GroupTeam?>(null) }
    var showUnassignedDrawer by remember { mutableStateOf(false) }
    var showLiveDrawDialog by remember { mutableStateOf(false) }
    var showResetConfirmDialog by remember { mutableStateOf(false) }
    var selectedUnassignedStudentForGroup by remember { mutableStateOf<Student?>(null) }

    BackHandler {
        onBackToClassList()
    }

    val assignedCount = groupMakerState.groups.sumOf { it.studentIds.size }
    val unassignedCount = groupMakerState.unassignedStudentIds.size
    val canResetGroups = groupMakerState.groups.isNotEmpty() || unassignedCount > 0
    val activeSwapStudent = students.firstOrNull { it.id == groupMakerState.activeSwapStudentId }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 80.dp)
        ) {
            // 1. CANLI GRUP STÜDYOSU HERO BAŞLIK & AKSİYON BARI
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Transparent,
                shadowElevation = if (isDarkTheme) 0.dp else 5.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CommDesignTokens.heroGradient(isDarkTheme))
                        .drawBehind {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.08f),
                                radius = size.height * 0.9f,
                                center = Offset(size.width * 0.92f, size.height * 0.1f)
                            )
                            drawCircle(
                                color = CommDesignTokens.TurquoiseGlow.copy(alpha = 0.09f),
                                radius = size.height * 0.55f,
                                center = Offset(size.width * 0.12f, size.height * 1.05f)
                            )
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        // Üst Satır: Başlık + İstatistik Hapları + İkon Aksiyonlar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = "Çalışma Grupları",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    GroupHeroStatPill(
                                        text = "${groupMakerState.groups.size} Grup",
                                        containerColor = Color.White.copy(alpha = 0.16f),
                                        contentColor = Color.White
                                    )
                                    GroupHeroStatPill(
                                        text = "$assignedCount Yerleşti",
                                        containerColor = CommDesignTokens.EmeraldBright.copy(alpha = 0.28f),
                                        contentColor = Color(0xFFA7F3D0)
                                    )
                                    if (unassignedCount > 0) {
                                        Surface(
                                            onClick = { showUnassignedDrawer = true },
                                            shape = RoundedCornerShape(8.dp),
                                            color = CommDesignTokens.AmberGold.copy(alpha = 0.28f),
                                            border = BorderStroke(1.dp, CommDesignTokens.AmberGold.copy(alpha = 0.65f))
                                        ) {
                                            Text(
                                                text = "$unassignedCount Kalan",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color(0xFFFEF08A),
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Sağ İkon Aksiyonları (48.dp dokunma alanı)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                CommIconActionButton(
                                    icon = Icons.Default.Casino,
                                    contentDescription = "Canlı Kura",
                                    onClick = { showLiveDrawDialog = true },
                                    enabled = groupMakerState.groups.isNotEmpty(),
                                    tint = Color.White,
                                    containerColor = Color(0xFF7C3AED).copy(alpha = 0.72f),
                                    borderColor = Color.White.copy(alpha = 0.25f),
                                    visualSize = 36.dp,
                                    iconSize = 18.dp,
                                    modifier = Modifier.testTag("btn_live_group_draw")
                                )

                                Box {
                                    CommIconActionButton(
                                        icon = Icons.Default.Share,
                                        contentDescription = "Paylaş",
                                        onClick = { isExportMenuOpen = true },
                                        tint = Color.White,
                                        containerColor = Color.White.copy(alpha = 0.16f),
                                        borderColor = Color.White.copy(alpha = 0.24f),
                                        visualSize = 36.dp,
                                        iconSize = 18.dp,
                                        modifier = Modifier.testTag("group_export_button")
                                    )

                                    DropdownMenu(
                                        expanded = isExportMenuOpen,
                                        onDismissRequest = { isExportMenuOpen = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("WhatsApp / Metin Kopyala", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold) },
                                            onClick = {
                                                isExportMenuOpen = false
                                                val shareText = GroupMakerHelper.generateShareText(classRoom, groupMakerState.groups, students)
                                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                clipboard.setPrimaryClip(ClipData.newPlainText("Grup Listesi", shareText))
                                                Toast.makeText(context, "Grup listesi panoya kopyalandı", Toast.LENGTH_SHORT).show()
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Excel (.xlsx) Paylaş", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold) },
                                            onClick = {
                                                isExportMenuOpen = false
                                                try {
                                                    val uri = ExcelPdfHelper.exportGroupListExcel(context, classRoom, groupMakerState.groups, students)
                                                    ExcelPdfHelper.shareFile(
                                                        context = context,
                                                        uri = uri,
                                                        mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                                        chooserTitle = "Grup Listesi Excel Dosyasını Paylaş"
                                                    )
                                                } catch (e: Exception) {
                                                    Toast.makeText(context, "Hata: ${e.message}", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("PDF Krokisi Paylaş", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold) },
                                            onClick = {
                                                isExportMenuOpen = false
                                                try {
                                                    val uri = ExcelPdfHelper.exportGroupListPdf(context, classRoom, groupMakerState.groups, students)
                                                    ExcelPdfHelper.shareFile(
                                                        context = context,
                                                        uri = uri,
                                                        mimeType = "application/pdf",
                                                        chooserTitle = "Grup Listesi PDF Dosyasını Paylaş"
                                                    )
                                                } catch (e: Exception) {
                                                    Toast.makeText(context, "Hata: ${e.message}", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        )
                                    }
                                }

                                CommIconActionButton(
                                    icon = Icons.Default.DeleteOutline,
                                    contentDescription = "Grupları Sıfırla",
                                    onClick = { showResetConfirmDialog = true },
                                    enabled = canResetGroups,
                                    tint = Color(0xFFFCA5A5),
                                    containerColor = Color(0xFFEF4444).copy(alpha = 0.22f),
                                    borderColor = Color(0xFFFCA5A5).copy(alpha = 0.35f),
                                    visualSize = 36.dp,
                                    iconSize = 18.dp,
                                    modifier = Modifier.testTag("btn_reset_groups")
                                )
                            }
                        }

                        // Alt Satır: Akıllı Dağıt CTA + Hızlı Araç Hapları
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = onOpenWizard,
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White,
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .heightIn(min = 38.dp)
                                    .testTag("open_group_wizard_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = CommDesignTokens.OceanTeal,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Akıllı Dağıt",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Black,
                                        color = CommDesignTokens.OceanNavy
                                    )
                                }
                            }

                            GroupGlassActionChip(
                                label = "Karıştır",
                                icon = Icons.Default.Shuffle,
                                enabled = groupMakerState.groups.isNotEmpty(),
                                onClick = onReshuffle
                            )

                            GroupGlassActionChip(
                                label = "Lider Seç",
                                icon = Icons.Default.EmojiEvents,
                                enabled = groupMakerState.groups.isNotEmpty(),
                                onClick = onPickRandomLeadersForAll
                            )

                            if (unassignedCount > 0 && groupMakerState.groups.isNotEmpty()) {
                                GroupGlassActionChip(
                                    label = "Dağıt ($unassignedCount)",
                                    icon = Icons.Default.Bolt,
                                    enabled = true,
                                    highlighted = true,
                                    onClick = onDistributeUnassigned
                                )
                            }

                            GroupGlassActionChip(
                                label = "Grup Ekle",
                                icon = Icons.Default.Add,
                                enabled = true,
                                onClick = onAddNewGroup
                            )
                        }
                    }
                }
            }

            // 2. ATANMAMIŞ ÖĞRENCİ HAVUZU ŞERİDİ (Kompakt, Canlı)
            if (unassignedCount > 0) {
                Surface(
                    onClick = { showUnassignedDrawer = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = if (isDarkTheme) CommDesignTokens.AmberSoftDark else CommDesignTokens.AmberSoftLight,
                    border = BorderStroke(1.dp, CommDesignTokens.AmberGold.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Inventory2,
                                contentDescription = null,
                                tint = CommDesignTokens.AmberGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "$unassignedCount öğrenci atanmayı bekliyor",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF92400E),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "Aç ❯",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFB45309)
                        )
                    }
                }
            }

            // 3. GRUP KARTLARI LİSTESİ
            if (groupMakerState.groups.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = CommDesignTokens.cardSurface(isDarkTheme),
                        border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                        shadowElevation = if (isDarkTheme) 0.dp else 3.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(CommDesignTokens.heroGradient(isDarkTheme)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Group,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                            Text(
                                text = "Henüz Grup Yok",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Black,
                                color = CommDesignTokens.primaryText(isDarkTheme)
                            )
                            CommGradientActionButton(
                                text = "Akıllı Dağıtımı Başlat",
                                icon = Icons.Default.AutoAwesome,
                                gradient = CommDesignTokens.primaryActionGradient(isDarkTheme),
                                onClick = onOpenWizard,
                                modifier = Modifier.fillMaxWidth(0.78f)
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp)
                ) {
                    items(groupMakerState.groups, key = { it.id }) { group ->
                        GroupCard(
                            group = group,
                            allStudents = students,
                            isDarkTheme = isDarkTheme,
                            onRenameClick = { groupToRename = group },
                            onChangeColorClick = { groupToChangeColor = group },
                            onPickLeaderClick = { onPickRandomLeaderForGroup(group.id) },
                            onDeleteClick = { onDeleteGroup(group.id) },
                            onStudentClick = { studentId -> onOpenSwapModal(studentId) },
                            onToggleLeaderClick = { studentId -> onToggleLeader(group.id, studentId) }
                        )
                    }
                }
            }
        }

        // --- DİYALOGLAR VE MODALLAR ---

        if (groupMakerState.isWizardOpen) {
            DistributionWizardDialog(
                students = students,
                currentConfig = groupMakerState.config,
                isDarkTheme = isDarkTheme,
                onDismiss = onCloseWizard,
                onApply = { newConfig ->
                    onSaveConfig(newConfig)
                    onDistribute(newConfig)
                }
            )
        }

        if (activeSwapStudent != null) {
            StudentTouchModal(
                student = activeSwapStudent,
                groups = groupMakerState.groups,
                allStudents = students,
                isDarkTheme = isDarkTheme,
                onDismiss = onCloseSwapModal,
                onMoveToGroup = { targetGroupId -> onMoveStudent(activeSwapStudent.id, targetGroupId) },
                onSwapWithStudent = { targetStudentId -> onSwapStudents(activeSwapStudent.id, targetStudentId) },
                onRemoveFromGroup = { onRemoveStudent(activeSwapStudent.id) },
                onToggleLeader = {
                    val currentGroup = groupMakerState.groups.firstOrNull { it.studentIds.contains(activeSwapStudent.id) }
                    if (currentGroup != null) {
                        onToggleLeader(currentGroup.id, activeSwapStudent.id)
                    }
                }
            )
        }

        if (groupToRename != null) {
            val group = groupToRename!!
            RenameGroupDialog(
                currentName = group.name,
                isDarkTheme = isDarkTheme,
                onDismiss = { groupToRename = null },
                onConfirm = { newName ->
                    onRenameGroup(group.id, newName)
                    groupToRename = null
                }
            )
        }

        if (groupToChangeColor != null) {
            val group = groupToChangeColor!!
            ChangeColorThemeDialog(
                currentTheme = group.colorTheme,
                isDarkTheme = isDarkTheme,
                onDismiss = { groupToChangeColor = null },
                onSelect = { newTheme ->
                    onChangeGroupColor(group.id, newTheme)
                    groupToChangeColor = null
                }
            )
        }

        if (showUnassignedDrawer) {
            UnassignedStudentsDialog(
                unassignedStudentIds = groupMakerState.unassignedStudentIds,
                allStudents = students,
                groups = groupMakerState.groups,
                isDarkTheme = isDarkTheme,
                onDismiss = { showUnassignedDrawer = false },
                onDistributeAll = {
                    onDistributeUnassigned()
                    showUnassignedDrawer = false
                },
                onSelectStudentToAssign = { student ->
                    selectedUnassignedStudentForGroup = student
                }
            )
        }

        if (selectedUnassignedStudentForGroup != null) {
            val st = selectedUnassignedStudentForGroup!!
            AssignToGroupDialog(
                student = st,
                groups = groupMakerState.groups,
                isDarkTheme = isDarkTheme,
                onDismiss = { selectedUnassignedStudentForGroup = null },
                onSelectGroup = { targetGroupId ->
                    onMoveStudent(st.id, targetGroupId)
                    selectedUnassignedStudentForGroup = null
                }
            )
        }

        if (showLiveDrawDialog) {
            LiveGroupDrawDialog(
                groups = groupMakerState.groups,
                students = students,
                isDarkTheme = isDarkTheme,
                onDismiss = { showLiveDrawDialog = false },
                onReshuffleAndDraw = { onReshuffle() }
            )
        }

        if (showResetConfirmDialog) {
            Dialog(onDismissRequest = { showResetConfirmDialog = false }) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = CommDesignTokens.dialogSurface(isDarkTheme),
                    border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        CommGradientDialogHeader(
                            title = "Grupları Sıfırla",
                            subtitle = "${groupMakerState.groups.size} grup temizlenecek",
                            icon = Icons.Default.DeleteOutline,
                            gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                            onDismiss = { showResetConfirmDialog = false }
                        )
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = "Tüm grup yerleşimleri sıfırlanacak.",
                                fontSize = 13.sp,
                                color = CommDesignTokens.secondaryText(isDarkTheme)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { showResetConfirmDialog = false },
                                    shape = RoundedCornerShape(13.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text("Vazgeç", fontWeight = FontWeight.Bold)
                                }
                                CommGradientActionButton(
                                    text = "Sıfırla",
                                    icon = Icons.Default.Delete,
                                    gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                                    onClick = {
                                        showResetConfirmDialog = false
                                        showUnassignedDrawer = false
                                        onResetGroups()
                                    },
                                    modifier = Modifier
                                        .weight(1.2f)
                                        .testTag("confirm_reset_groups_button")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupHeroStatPill(
    text: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = containerColor
    ) {
        Text(
            text = text,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun GroupGlassActionChip(
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    val bg = when {
        !enabled -> Color.White.copy(alpha = 0.08f)
        highlighted -> CommDesignTokens.AmberGold
        else -> Color.White.copy(alpha = 0.16f)
    }
    val fg = when {
        !enabled -> Color.White.copy(alpha = 0.42f)
        highlighted -> Color.White
        else -> Color.White
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(
            1.dp,
            if (highlighted) Color.White.copy(alpha = 0.35f) else Color.White.copy(alpha = if (enabled) 0.24f else 0.10f)
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 38.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = fg,
                maxLines = 1
            )
        }
    }
}

/**
 * Tek bir Grup Kartı Bileşeni (Canlı Degrade Başlık + Erişilebilir Kontroller)
 */
@Composable
private fun GroupCard(
    group: GroupTeam,
    allStudents: List<Student>,
    isDarkTheme: Boolean,
    onRenameClick: () -> Unit,
    onChangeColorClick: () -> Unit,
    onPickLeaderClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onStudentClick: (String) -> Unit,
    onToggleLeaderClick: (String) -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    val members = group.studentIds.mapNotNull { sid -> allStudents.firstOrNull { it.id == sid } }
    val girlCount = members.count { it.gender.equals("KIZ", ignoreCase = true) }
    val boyCount = members.count { it.gender.equals("ERKEK", ignoreCase = true) }

    val theme = group.colorTheme
    val primaryColor = try {
        Color(android.graphics.Color.parseColor(theme.primaryHex))
    } catch (_: Exception) {
        BirizNavyPrimary
    }
    val deeperPrimary = lerp(primaryColor, Color.Black, 0.24f)
    val cardBg = CommDesignTokens.cardSurface(isDarkTheme)
    val cardBorder = if (isDarkTheme) primaryColor.copy(alpha = 0.38f) else primaryColor.copy(alpha = 0.26f)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("group_card_${group.name.lowercase().replace(" ", "_")}"),
        shape = RoundedCornerShape(18.dp),
        color = cardBg,
        border = BorderStroke(1.2.dp, cardBorder),
        shadowElevation = if (isDarkTheme) 0.dp else 3.dp
    ) {
        Column {
            // DEGRADE GRUP BAŞLIĞI
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(primaryColor, deeperPrimary)))
                    .drawBehind {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.12f),
                            radius = size.height * 0.9f,
                            center = Offset(size.width * 0.92f, size.height * 0.2f)
                        )
                    }
                    .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onRenameClick() }
                            .padding(vertical = 4.dp)
                    ) {
                        Text(
                            text = group.name,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Düzenle",
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(14.dp)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.Black.copy(alpha = 0.22f)
                        ) {
                            Text(
                                text = "${members.size}  •  ♀$girlCount  ♂$boyCount",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        Box {
                            IconButton(onClick = { showMenu = true }) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "Grup seçenekleri",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            DropdownMenu(
                                expanded = showMenu,
                                onDismissRequest = { showMenu = false }
                            ) {
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    text = { Text("İsmi Değiştir", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold) },
                                    onClick = {
                                        showMenu = false
                                        onRenameClick()
                                    }
                                )
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Default.Palette, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    text = { Text("Renk Teması", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold) },
                                    onClick = {
                                        showMenu = false
                                        onChangeColorClick()
                                    }
                                )
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Default.EmojiEvents, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    text = { Text("Rastgele Lider", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold) },
                                    onClick = {
                                        showMenu = false
                                        onPickLeaderClick()
                                    }
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = CommDesignTokens.Rose, modifier = Modifier.size(18.dp)) },
                                    text = { Text("Grubu Sil", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = CommDesignTokens.Rose) },
                                    onClick = {
                                        showMenu = false
                                        onDeleteClick()
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // ÖĞRENCİ LİSTESİ
            if (members.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp, horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Henüz öğrenci atanmadı",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = CommDesignTokens.mutedText(isDarkTheme)
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    members.forEachIndexed { index, student ->
                        val isLeader = student.id == group.leaderStudentId
                        val isGirl = student.gender.equals("KIZ", ignoreCase = true)
                        val isEven = index % 2 == 1
                        val rowBg = when {
                            isLeader -> if (isDarkTheme) Color(0x2EF59E0B) else Color(0xFFFFFBEB)
                            isEven -> if (isDarkTheme) Color(0x12FFFFFF) else Color(0xFFF8FAFC)
                            else -> Color.Transparent
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(rowBg)
                                .clickable { onStudentClick(student.id) }
                                .testTag("group_student_item_${student.studentNumber}")
                                .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "${index + 1}.",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CommDesignTokens.mutedText(isDarkTheme),
                                    modifier = Modifier.width(20.dp)
                                )

                                Surface(
                                    shape = CircleShape,
                                    color = if (isDarkTheme) {
                                        if (isGirl) Color(0x30DB2777) else Color(0x300284C7)
                                    } else {
                                        if (isGirl) Color(0xFFFCE7F3) else Color(0xFFE0F2FE)
                                    },
                                    border = BorderStroke(1.dp, if (isGirl) Color(0xFFF472B6) else Color(0xFF38BDF8)),
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = student.studentNumber,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Black,
                                            color = if (isGirl) Color(0xFFDB2777) else Color(0xFF0284C7)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(9.dp))

                                Text(
                                    text = student.fullName,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (isLeader) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = CommDesignTokens.primaryText(isDarkTheme),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )

                                if (isLeader) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = CommDesignTokens.AmberGold.copy(alpha = if (isDarkTheme) 0.25f else 0.18f),
                                        border = BorderStroke(1.dp, CommDesignTokens.AmberGold)
                                    ) {
                                        Text(
                                            text = "Lider",
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFB45309),
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                                        )
                                    }
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isGirl) "♀" else "♂",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isGirl) Color(0xFFEC4899) else Color(0xFF0EA5E9)
                                )

                                IconButton(onClick = { onToggleLeaderClick(student.id) }) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (isLeader) CommDesignTokens.AmberGold else Color.Transparent,
                                        border = if (isLeader) null else BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.EmojiEvents,
                                                contentDescription = if (isLeader) "Liderliği kaldır" else "Lider yap",
                                                tint = if (isLeader) Color.White else CommDesignTokens.mutedText(isDarkTheme),
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (index < members.size - 1) {
                            HorizontalDivider(
                                color = CommDesignTokens.cardBorder(isDarkTheme).copy(alpha = 0.55f),
                                thickness = 0.7.dp
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Dokunmatik Öğrenci Takas & Taşıma Modalı
 */
@Composable
private fun StudentTouchModal(
    student: Student,
    groups: List<GroupTeam>,
    allStudents: List<Student>,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onMoveToGroup: (String) -> Unit,
    onSwapWithStudent: (String) -> Unit,
    onRemoveFromGroup: () -> Unit,
    onToggleLeader: () -> Unit
) {
    var mode by remember { mutableStateOf("MAIN") }
    val currentGroup = groups.firstOrNull { it.studentIds.contains(student.id) }
    val isLeader = currentGroup?.leaderStudentId == student.id

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = CommDesignTokens.dialogSurface(isDarkTheme),
            border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = student.fullName,
                    subtitle = "No: ${student.studentNumber} • ${currentGroup?.name ?: "Atanmamış"}",
                    badgeText = if (isLeader) "LİDER" else null,
                    icon = Icons.Default.SwapHoriz,
                    gradient = CommDesignTokens.heroGradient(isDarkTheme),
                    onDismiss = onDismiss
                )

                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (mode) {
                        "MAIN" -> {
                            CommGradientActionButton(
                                text = "Başka Gruba Taşı",
                                icon = Icons.Default.PersonAddAlt1,
                                gradient = CommDesignTokens.primaryActionGradient(isDarkTheme),
                                onClick = { mode = "MOVE" },
                                modifier = Modifier.fillMaxWidth()
                            )

                            CommGradientActionButton(
                                text = "Öğrenciyle Takas Et",
                                icon = Icons.Default.SwapHoriz,
                                gradient = CommDesignTokens.royalGradient(isDarkTheme),
                                onClick = { mode = "SWAP" },
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedButton(
                                onClick = {
                                    onToggleLeader()
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(13.dp),
                                border = BorderStroke(1.dp, CommDesignTokens.AmberGold),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.EmojiEvents,
                                    contentDescription = null,
                                    tint = CommDesignTokens.AmberGold,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isLeader) "Liderliği Kaldır" else "Grup Lideri Yap",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFB45309)
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    onRemoveFromGroup()
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(13.dp),
                                border = BorderStroke(1.dp, CommDesignTokens.Rose.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PersonRemove,
                                    contentDescription = null,
                                    tint = CommDesignTokens.Rose,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Gruptan Çıkar",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CommDesignTokens.Rose
                                )
                            }
                        }

                        "MOVE" -> {
                            Text(
                                text = "Hedef Grubu Seçin",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = CommDesignTokens.primaryText(isDarkTheme)
                            )
                            val otherGroups = groups.filter { it.id != currentGroup?.id }
                            if (otherGroups.isEmpty()) {
                                Text(
                                    text = "Başka grup yok.",
                                    fontSize = 12.sp,
                                    color = CommDesignTokens.mutedText(isDarkTheme)
                                )
                            } else {
                                LazyColumn(
                                    modifier = Modifier.heightIn(max = 220.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    items(otherGroups) { targetGroup ->
                                        val gColor = try {
                                            Color(android.graphics.Color.parseColor(targetGroup.colorTheme.primaryHex))
                                        } catch (_: Exception) {
                                            BirizNavyPrimary
                                        }
                                        Surface(
                                            onClick = {
                                                onMoveToGroup(targetGroup.id)
                                                onDismiss()
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            color = CommDesignTokens.subtleSurface(isDarkTheme),
                                            border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(10.dp)
                                                            .clip(CircleShape)
                                                            .background(gColor)
                                                    )
                                                    Text(
                                                        text = targetGroup.name,
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = CommDesignTokens.primaryText(isDarkTheme)
                                                    )
                                                }
                                                Text(
                                                    text = "${targetGroup.studentIds.size} kişi",
                                                    fontSize = 11.5.sp,
                                                    color = CommDesignTokens.mutedText(isDarkTheme)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            TextButton(onClick = { mode = "MAIN" }, modifier = Modifier.align(Alignment.End)) {
                                Text("Geri", fontWeight = FontWeight.Bold)
                            }
                        }

                        "SWAP" -> {
                            Text(
                                text = "Takas Edilecek Öğrenci",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = CommDesignTokens.primaryText(isDarkTheme)
                            )
                            val otherStudents = allStudents.filter { st ->
                                st.id != student.id && groups.any { it.studentIds.contains(st.id) && it.id != currentGroup?.id }
                            }
                            if (otherStudents.isEmpty()) {
                                Text(
                                    text = "Takas edilecek öğrenci yok.",
                                    fontSize = 12.sp,
                                    color = CommDesignTokens.mutedText(isDarkTheme)
                                )
                            } else {
                                LazyColumn(
                                    modifier = Modifier.heightIn(max = 240.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    items(otherStudents) { targetStudent ->
                                        val targetG = groups.firstOrNull { it.studentIds.contains(targetStudent.id) }
                                        Surface(
                                            onClick = {
                                                onSwapWithStudent(targetStudent.id)
                                                onDismiss()
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            color = CommDesignTokens.subtleSurface(isDarkTheme),
                                            border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "${targetStudent.studentNumber} • ${targetStudent.fullName}",
                                                        fontSize = 12.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = CommDesignTokens.primaryText(isDarkTheme),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = targetG?.name ?: "",
                                                        fontSize = 10.5.sp,
                                                        color = CommDesignTokens.mutedText(isDarkTheme)
                                                    )
                                                }
                                                Icon(
                                                    imageVector = Icons.Default.SwapHoriz,
                                                    contentDescription = "Takas",
                                                    tint = CommDesignTokens.OceanTeal,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            TextButton(onClick = { mode = "MAIN" }, modifier = Modifier.align(Alignment.End)) {
                                Text("Geri", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Akıllı Dağıtım Sihirbazı Modalı
 */
@Composable
private fun DistributionWizardDialog(
    students: List<Student>,
    currentConfig: GroupDistributionConfig,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onApply: (GroupDistributionConfig) -> Unit
) {
    var mode by remember { mutableStateOf(currentConfig.mode) }
    var targetGroupCount by remember { mutableIntStateOf(currentConfig.targetGroupCount) }
    var targetStudentsPerGroup by remember { mutableIntStateOf(currentConfig.targetStudentsPerGroup) }
    var balanceGender by remember { mutableStateOf(currentConfig.balanceGender) }
    var excludedStudentIds by remember { mutableStateOf(currentConfig.excludedStudentIds.toMutableSet()) }

    val activeCount = students.size - excludedStudentIds.size
    val estimatedGroups = when (mode) {
        GroupDistributionMode.BY_GROUP_COUNT -> targetGroupCount
        GroupDistributionMode.BY_STUDENTS_PER_GROUP ->
            kotlin.math.ceil(activeCount.toDouble() / targetStudentsPerGroup).toInt().coerceAtLeast(1)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.86f)
                .padding(vertical = 12.dp),
            shape = RoundedCornerShape(22.dp),
            color = CommDesignTokens.dialogSurface(isDarkTheme),
            border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme))
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                CommGradientDialogHeader(
                    title = "Akıllı Dağıtım",
                    subtitle = "$activeCount öğrenci • ~$estimatedGroups grup",
                    icon = Icons.Default.AutoAwesome,
                    gradient = CommDesignTokens.heroGradient(isDarkTheme),
                    onDismiss = onDismiss
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Dağıtım Yöntemi Segmented Pill
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CommDesignTokens.subtleSurface(isDarkTheme),
                        border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                GroupDistributionMode.BY_GROUP_COUNT to "Grup Sayısı",
                                GroupDistributionMode.BY_STUDENTS_PER_GROUP to "Kişi Sayısı"
                            ).forEach { (itemMode, label) ->
                                val selected = mode == itemMode
                                Surface(
                                    onClick = { mode = itemMode },
                                    shape = RoundedCornerShape(11.dp),
                                    color = if (selected) CommDesignTokens.OceanNavy else Color.Transparent,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 42.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = label,
                                            fontSize = 12.sp,
                                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                            color = if (selected) Color.White else CommDesignTokens.secondaryText(isDarkTheme)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Stepper Kartı
                    if (mode == GroupDistributionMode.BY_GROUP_COUNT) {
                        StepperCard(
                            label = "Toplam Grup",
                            valueText = "$targetGroupCount Grup",
                            subText = "~${if (targetGroupCount > 0) activeCount / targetGroupCount else 0} kişi/grup",
                            onMinus = { if (targetGroupCount > 2) targetGroupCount-- },
                            onPlus = { if (targetGroupCount < 12) targetGroupCount++ },
                            isDarkTheme = isDarkTheme
                        )
                    } else {
                        StepperCard(
                            label = "Grup Başına Kişi",
                            valueText = "$targetStudentsPerGroup Kişi",
                            subText = "~$estimatedGroups grup",
                            onMinus = { if (targetStudentsPerGroup > 2) targetStudentsPerGroup-- },
                            onPlus = { if (targetStudentsPerGroup < 15) targetStudentsPerGroup++ },
                            isDarkTheme = isDarkTheme
                        )
                    }

                    // Cinsiyet Dengesi
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CommDesignTokens.subtleSurface(isDarkTheme),
                        border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Balance,
                                    contentDescription = null,
                                    tint = CommDesignTokens.OceanTeal,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Kız / Erkek Dengesi",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CommDesignTokens.primaryText(isDarkTheme)
                                )
                            }
                            Switch(
                                checked = balanceGender,
                                onCheckedChange = { balanceGender = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = CommDesignTokens.OceanTeal
                                )
                            )
                        }
                    }

                    // Katılımcı Seçimi Başlık + Haplar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Katılımcılar",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = CommDesignTokens.primaryText(isDarkTheme)
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = CommDesignTokens.OceanTeal.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "$activeCount / ${students.size}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = CommDesignTokens.OceanTeal,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CommFilterPill(
                                label = "Tümü",
                                selected = excludedStudentIds.isEmpty(),
                                isDark = isDarkTheme,
                                accentColor = CommDesignTokens.Emerald,
                                onClick = { excludedStudentIds = mutableSetOf() }
                            )
                            CommFilterPill(
                                label = "Temizle",
                                selected = false,
                                isDark = isDarkTheme,
                                accentColor = CommDesignTokens.Rose,
                                onClick = { excludedStudentIds = students.map { it.id }.toMutableSet() }
                            )
                        }
                    }

                    // Öğrenci Listesi
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CommDesignTokens.subtleSurface(isDarkTheme),
                        border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(students, key = { it.id }) { student ->
                                val isIncluded = !excludedStudentIds.contains(student.id)
                                val isGirl = student.gender.equals("KIZ", ignoreCase = true)

                                Surface(
                                    onClick = {
                                        val next = excludedStudentIds.toMutableSet()
                                        if (isIncluded) next.add(student.id) else next.remove(student.id)
                                        excludedStudentIds = next
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isIncluded) CommDesignTokens.cardSurface(isDarkTheme) else Color.Transparent,
                                    border = if (isIncluded) BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)) else null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 44.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = isIncluded,
                                            onCheckedChange = { checked ->
                                                val next = excludedStudentIds.toMutableSet()
                                                if (checked) next.remove(student.id) else next.add(student.id)
                                                excludedStudentIds = next
                                            },
                                            colors = CheckboxDefaults.colors(checkedColor = CommDesignTokens.OceanTeal)
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (isGirl) Color(0xFFFCE7F3) else Color(0xFFE0F2FE)
                                        ) {
                                            Text(
                                                text = student.studentNumber,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (isGirl) Color(0xFFDB2777) else Color(0xFF0284C7),
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = student.fullName,
                                            fontSize = 12.sp,
                                            color = if (isIncluded) CommDesignTokens.primaryText(isDarkTheme) else CommDesignTokens.mutedText(isDarkTheme),
                                            fontWeight = if (isIncluded) FontWeight.SemiBold else FontWeight.Normal,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (isGirl) "♀" else "♂",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isGirl) Color(0xFFEC4899) else Color(0xFF0EA5E9)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Alt Aksiyonlar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(13.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Vazgeç", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }

                        CommGradientActionButton(
                            text = "Grupları Oluştur ($activeCount)",
                            icon = Icons.Default.AutoAwesome,
                            gradient = CommDesignTokens.primaryActionGradient(isDarkTheme),
                            onClick = {
                                val newConfig = GroupDistributionConfig(
                                    mode = mode,
                                    targetGroupCount = targetGroupCount,
                                    targetStudentsPerGroup = targetStudentsPerGroup,
                                    balanceGender = balanceGender,
                                    excludedStudentIds = excludedStudentIds
                                )
                                onApply(newConfig)
                            },
                            modifier = Modifier
                                .weight(1.8f)
                                .testTag("wizard_apply_distribution_button")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StepperCard(
    label: String,
    valueText: String,
    subText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    isDarkTheme: Boolean
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CommDesignTokens.subtleSurface(isDarkTheme),
        border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = CommDesignTokens.primaryText(isDarkTheme)
                )
                Text(
                    text = subText,
                    fontSize = 10.5.sp,
                    color = CommDesignTokens.mutedText(isDarkTheme)
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onMinus) {
                    Surface(
                        shape = CircleShape,
                        color = CommDesignTokens.cardSurface(isDarkTheme),
                        border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "–",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = CommDesignTokens.primaryText(isDarkTheme)
                            )
                        }
                    }
                }

                Text(
                    text = valueText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Black,
                    color = CommDesignTokens.OceanTeal,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )

                IconButton(onClick = onPlus) {
                    Surface(
                        shape = CircleShape,
                        color = CommDesignTokens.OceanTeal,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "+",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RenameGroupDialog(
    currentName: String,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember { mutableStateOf(currentName) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = CommDesignTokens.dialogSurface(isDarkTheme),
            border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = "Grup İsmi",
                    icon = Icons.Default.Edit,
                    gradient = CommDesignTokens.heroGradient(isDarkTheme),
                    onDismiss = onDismiss
                )
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        label = { Text("Grup Adı") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GroupMakerHelper.FUN_GROUP_NAMES.take(6).forEach { suggestion ->
                            CommFilterPill(
                                label = suggestion,
                                selected = text == suggestion,
                                isDark = isDarkTheme,
                                accentColor = CommDesignTokens.OceanTeal,
                                onClick = { text = suggestion }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(13.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Vazgeç", fontWeight = FontWeight.Bold)
                        }
                        CommGradientActionButton(
                            text = "Kaydet",
                            icon = Icons.Default.Check,
                            gradient = CommDesignTokens.primaryActionGradient(isDarkTheme),
                            enabled = text.isNotBlank(),
                            onClick = { if (text.isNotBlank()) onConfirm(text.trim()) },
                            modifier = Modifier.weight(1.2f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChangeColorThemeDialog(
    currentTheme: GroupColorTheme,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onSelect: (GroupColorTheme) -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = CommDesignTokens.dialogSurface(isDarkTheme),
            border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = "Renk Teması",
                    icon = Icons.Default.Palette,
                    gradient = CommDesignTokens.heroGradient(isDarkTheme),
                    onDismiss = onDismiss
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                        .padding(16.dp)
                ) {
                    items(GroupColorTheme.values()) { theme ->
                        val color = try {
                            Color(android.graphics.Color.parseColor(theme.primaryHex))
                        } catch (_: Exception) {
                            Color.Gray
                        }
                        val isSelected = theme == currentTheme

                        Surface(
                            onClick = { onSelect(theme) },
                            shape = RoundedCornerShape(14.dp),
                            color = color,
                            border = if (isSelected) BorderStroke(3.dp, Color.White) else null,
                            shadowElevation = if (isSelected) 4.dp else 1.dp,
                            modifier = Modifier.size(56.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Seçili",
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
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

@Composable
private fun UnassignedStudentsDialog(
    unassignedStudentIds: List<String>,
    allStudents: List<Student>,
    groups: List<GroupTeam>,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onDistributeAll: () -> Unit,
    onSelectStudentToAssign: (Student) -> Unit
) {
    val unassignedList = allStudents.filter { unassignedStudentIds.contains(it.id) }
    var search by remember { mutableStateOf("") }
    val filtered = unassignedList.filter {
        search.isEmpty() || it.fullName.contains(search, ignoreCase = true) || it.studentNumber.contains(search)
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = CommDesignTokens.dialogSurface(isDarkTheme),
            border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = "Atanmamış Öğrenciler",
                    subtitle = "${unassignedList.size} kişi bekliyor",
                    icon = Icons.Default.Inventory2,
                    gradient = CommDesignTokens.amberGradient(isDarkTheme),
                    onDismiss = onDismiss
                )

                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("Öğrenci ara...", fontSize = 12.5.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (groups.isNotEmpty()) {
                        CommGradientActionButton(
                            text = "Kalanları Dengeli Dağıt",
                            icon = Icons.Default.Bolt,
                            gradient = CommDesignTokens.amberGradient(isDarkTheme),
                            onClick = onDistributeAll,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    LazyColumn(
                        modifier = Modifier.heightIn(max = 240.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filtered) { student ->
                            Surface(
                                onClick = {
                                    onSelectStudentToAssign(student)
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = CommDesignTokens.subtleSurface(isDarkTheme),
                                border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = student.studentNumber,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Black,
                                            color = CommDesignTokens.OceanTeal
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = student.fullName,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = CommDesignTokens.primaryText(isDarkTheme),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = "Ata ❯",
                                        fontSize = 11.5.sp,
                                        color = CommDesignTokens.OceanTeal,
                                        fontWeight = FontWeight.ExtraBold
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

@Composable
private fun AssignToGroupDialog(
    student: Student,
    groups: List<GroupTeam>,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onSelectGroup: (String) -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = CommDesignTokens.dialogSurface(isDarkTheme),
            border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = "Gruba Ata",
                    subtitle = student.fullName,
                    icon = Icons.Default.PersonAddAlt1,
                    gradient = CommDesignTokens.heroGradient(isDarkTheme),
                    onDismiss = onDismiss
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(groups) { group ->
                        val gColor = try {
                            Color(android.graphics.Color.parseColor(group.colorTheme.primaryHex))
                        } catch (_: Exception) {
                            BirizNavyPrimary
                        }
                        Surface(
                            onClick = { onSelectGroup(group.id) },
                            shape = RoundedCornerShape(12.dp),
                            color = CommDesignTokens.subtleSurface(isDarkTheme),
                            border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(gColor)
                                    )
                                    Text(
                                        text = group.name,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = CommDesignTokens.primaryText(isDarkTheme)
                                    )
                                }
                                Text(
                                    text = "${group.studentIds.size} kişi",
                                    fontSize = 11.5.sp,
                                    color = CommDesignTokens.mutedText(isDarkTheme)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveGroupDrawDialog(
    groups: List<GroupTeam>,
    students: List<Student>,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onReshuffleAndDraw: () -> Unit
) {
    val studentMap = remember(students) { students.associateBy { it.id } }
    var isDrawing by remember { mutableStateOf(false) }
    var currentDrawStudentName by remember { mutableStateOf("Çekilişe Hazır") }
    var currentTargetGroupTitle by remember { mutableStateOf("Başlatmak için dokunun") }
    var revealedMemberCount by remember { mutableIntStateOf(0) }
    var drawSpeedMs by remember { mutableLongStateOf(600L) }

    val allMembersToDraw = remember(groups) {
        val list = mutableListOf<Pair<Student, GroupTeam>>()
        groups.forEach { group ->
            group.studentIds.forEach { sId ->
                studentMap[sId]?.let { student ->
                    list.add(Pair(student, group))
                }
            }
        }
        list.shuffled()
    }

    LaunchedEffect(isDrawing) {
        if (isDrawing && allMembersToDraw.isNotEmpty()) {
            revealedMemberCount = 0
            for (i in 0 until allMembersToDraw.size) {
                if (!isDrawing) break
                val (student, group) = allMembersToDraw[i]
                currentTargetGroupTitle = "${group.name} (${i + 1}/${allMembersToDraw.size})"

                for (t in 0..6) {
                    val randomDummy = students.randomOrNull()?.fullName ?: "???"
                    currentDrawStudentName = randomDummy
                    delay(50L)
                }

                currentDrawStudentName = "${student.fullName} → ${group.name}"
                revealedMemberCount = i + 1
                delay(drawSpeedMs)
            }
            currentTargetGroupTitle = "Tamamlandı"
            currentDrawStudentName = "Tüm gruplar hazır"
            isDrawing = false
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = CommDesignTokens.dialogSurface(isDarkTheme),
            border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = "Canlı Kura Sahnesi",
                    subtitle = "$revealedMemberCount / ${allMembersToDraw.size} öğrenci",
                    icon = Icons.Default.Casino,
                    gradient = CommDesignTokens.violetGradient(isDarkTheme),
                    onDismiss = onDismiss
                )

                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Sahne Ekranı
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.5.dp, Color(0xFFA78BFA)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0xFF1E1B4B), Color(0xFF0F172A))
                                    )
                                )
                                .padding(18.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = currentTargetGroupTitle,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFDE047),
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, Color(0xFF818CF8))
                                ) {
                                    Text(
                                        text = currentDrawStudentName,
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color.White,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Hız Seçimi
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                    ) {
                        listOf(
                            "Hızlı" to 300L,
                            "Normal" to 600L,
                            "Yavaş" to 1200L
                        ).forEach { (label, speed) ->
                            CommFilterPill(
                                label = label,
                                selected = drawSpeedMs == speed,
                                isDark = isDarkTheme,
                                accentColor = Color(0xFF7C3AED),
                                onClick = { drawSpeedMs = speed }
                            )
                        }
                    }

                    // Aksiyonlar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CommGradientActionButton(
                            text = "Kura Çek",
                            icon = Icons.Default.PlayArrow,
                            gradient = CommDesignTokens.violetGradient(isDarkTheme),
                            enabled = !isDrawing,
                            onClick = {
                                onReshuffleAndDraw()
                                isDrawing = true
                            },
                            modifier = Modifier.weight(1f)
                        )

                        if (isDrawing) {
                            OutlinedButton(
                                onClick = {
                                    isDrawing = false
                                    revealedMemberCount = allMembersToDraw.size
                                    currentTargetGroupTitle = "Tamamlandı"
                                    currentDrawStudentName = "Tüm üyeler açıklandı"
                                },
                                shape = RoundedCornerShape(13.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.FastForward, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Atla", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
