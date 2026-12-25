package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AirlineSeatReclineNormal
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EventSeat
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ArchivedSeatingPlan
import com.example.data.model.ClassRoom
import com.example.data.model.DeskPosition
import com.example.data.model.DoorPosition
import com.example.data.model.SeatingConfig
import com.example.data.model.SeatingPlacementMode
import com.example.data.model.SeatingPlanState
import com.example.data.model.Student
import com.example.data.model.WindowPosition
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizBorder
import com.example.ui.theme.BirizDarkCardBorder
import com.example.ui.theme.BirizDarkTextPrimary
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizTurquoise
import com.example.util.ExcelPdfHelper
import com.example.util.SeatingPlanHelper
import com.example.util.TurkishTextHelper

/**
 * Akıllı Sınıf Oturma Planı (Seating Plan) Stüdyo Ekranı
 */
@Composable
fun SeatingPlanSubScreen(
    classRoom: ClassRoom,
    students: List<Student>,
    seatingPlanState: SeatingPlanState,
    isConfigDialogOpen: Boolean,
    isDarkTheme: Boolean,
    onOpenConfigDialog: () -> Unit,
    onCloseConfigDialog: () -> Unit,
    onSaveConfig: (SeatingConfig) -> Unit,
    onAutoAssign: (SeatingPlacementMode) -> Unit,
    onApplyPlannedSeating: (SeatingPlanState) -> Unit = {},
    onApplyArchivedPlan: (ArchivedSeatingPlan) -> Unit = {},
    onAssignStudentToSeat: (seatId: String, studentId: String?) -> Unit,
    onSwapSeats: (seatId1: String, seatId2: String) -> Unit,
    onTogglePin: (studentId: String) -> Unit,
    onTogglePriority: (studentId: String) -> Unit,
    onClearPlan: (clearFixed: Boolean) -> Unit,
    onBackToClassList: () -> Unit
) {
    val context = LocalContext.current

    var swapSourceSeatId by remember { mutableStateOf<String?>(null) }
    var selectedStandingStudentId by remember { mutableStateOf<String?>(null) }
    var selectedSeatForDetail by remember { mutableStateOf<String?>(null) }
    var selectedSeatForAssignment by remember { mutableStateOf<String?>(null) }
    var showAutoAssignDialog by remember { mutableStateOf(false) }
    var showManualModeOptionsDialog by remember { mutableStateOf(false) }
    var isShareMenuOpen by remember { mutableStateOf(false) }
    var isPlannedWizardOpen by remember { mutableStateOf(false) }
    var isArchiveDialogOpen by remember { mutableStateOf(false) }
    var showClearConfirmDialog by remember { mutableStateOf(false) }

    val effectivePlanState = remember(seatingPlanState, students) {
        SeatingPlanHelper.reconcileAndSanitizePlan(seatingPlanState, students)
    }

    val assignedStudentIds = remember(effectivePlanState.assignments, students) {
        val validStudentIds = students.map { it.id }.toSet()
        effectivePlanState.assignments.values.filter { it.isNotBlank() && validStudentIds.contains(it) }.toSet()
    }
    val unassignedStudents = remember(students, assignedStudentIds) {
        students
            .filter { !assignedStudentIds.contains(it.id) }
            .sortedBy { it.studentNumber.toIntOrNull() ?: 9999 }
    }
    val seatedCount = assignedStudentIds.size
    val totalSeats = effectivePlanState.config.totalSeats
    val emptySeats = (totalSeats - seatedCount).coerceAtLeast(0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("seating_plan_sub_screen")
    ) {
        // --- 1. LUMINOUS HERO STÜDYO PANELİ ---
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            shape = RoundedCornerShape(22.dp),
            shadowElevation = 6.dp,
            color = Color.Transparent
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CommDesignTokens.heroGradient(isDarkTheme))
            ) {
                // Dekoratif ışık küreleri
                Box(
                    modifier = Modifier
                        .size(130.dp)
                        .align(Alignment.TopEnd)
                        .offset(x = 36.dp, y = (-32).dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                )
                Box(
                    modifier = Modifier
                        .size(90.dp)
                        .align(Alignment.BottomStart)
                        .offset(x = (-24).dp, y = 26.dp)
                        .clip(CircleShape)
                        .background(BirizTurquoise.copy(alpha = 0.14f))
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Üst Satır: 4'lü Frosted KPI Şeridi + Ayarlar & Paylaş (48.dp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                HeroSeatingMetric(
                                    icon = Icons.Default.People,
                                    count = students.size,
                                    tint = Color.White,
                                    contentDescription = "Mevcut"
                                )
                                HeroMetricDivider()
                                HeroSeatingMetric(
                                    icon = Icons.Default.AirlineSeatReclineNormal,
                                    count = seatedCount,
                                    tint = Color(0xFF5EEAD4),
                                    contentDescription = "Oturan"
                                )
                                HeroMetricDivider()
                                HeroSeatingMetric(
                                    icon = Icons.Default.Person,
                                    count = unassignedStudents.size,
                                    tint = if (unassignedStudents.isNotEmpty()) Color(0xFFFDA4AF) else Color.White.copy(alpha = 0.7f),
                                    contentDescription = "Ayakta"
                                )
                                HeroMetricDivider()
                                HeroSeatingMetric(
                                    icon = Icons.Default.EventSeat,
                                    count = emptySeats,
                                    tint = Color(0xFFFDE68A),
                                    contentDescription = "Boş Koltuk"
                                )
                            }
                        }

                        CommIconActionButton(
                            icon = Icons.Default.Settings,
                            contentDescription = "Sıra Düzeni Ayarları",
                            onClick = onOpenConfigDialog,
                            containerColor = Color.White.copy(alpha = 0.16f),
                            tint = Color.White,
                            modifier = Modifier.testTag("seating_config_open_button")
                        )

                        Box {
                            CommIconActionButton(
                                icon = Icons.Default.Share,
                                contentDescription = "Paylaş",
                                onClick = { isShareMenuOpen = true },
                                containerColor = Color.White.copy(alpha = 0.22f),
                                tint = Color.White,
                                modifier = Modifier.testTag("seating_share_button")
                            )

                            DropdownMenu(
                                expanded = isShareMenuOpen,
                                onDismissRequest = { isShareMenuOpen = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("📋 WhatsApp / SMS Metni Kopyala", fontSize = 12.5.sp) },
                                    onClick = {
                                        isShareMenuOpen = false
                                        val shareText = ExcelPdfHelper.generateSeatingPlanShareText(classRoom, seatingPlanState, students)
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        clipboard.setPrimaryClip(ClipData.newPlainText("Oturma Planı", shareText))
                                        Toast.makeText(context, "Oturma planı panoya kopyalandı", Toast.LENGTH_SHORT).show()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("📊 Excel (.xlsx) İndir / Paylaş", fontSize = 12.5.sp) },
                                    onClick = {
                                        isShareMenuOpen = false
                                        try {
                                            val uri = ExcelPdfHelper.exportSeatingPlanExcel(context, classRoom, seatingPlanState, students)
                                            ExcelPdfHelper.shareFile(
                                                context = context,
                                                uri = uri,
                                                mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                                chooserTitle = "Oturma Planı Excel Dosyasını Paylaş"
                                            )
                                        } catch (e: Exception) {
                                            Toast.makeText(context, "Hata: ${e.message}", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("🖨️ PDF Krokisi İndir / Yazdır", fontSize = 12.5.sp) },
                                    onClick = {
                                        isShareMenuOpen = false
                                        try {
                                            val uri = ExcelPdfHelper.exportSeatingPlanPdf(
                                                context = context,
                                                classRoom = classRoom,
                                                seatingPlanState = seatingPlanState,
                                                students = students
                                            )
                                            ExcelPdfHelper.shareFile(
                                                context = context,
                                                uri = uri,
                                                mimeType = "application/pdf",
                                                chooserTitle = "Oturma Planı PDF Dosyasını Paylaş"
                                            )
                                        } catch (e: Exception) {
                                            Toast.makeText(context, "PDF oluşturulamadı: ${e.message}", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("🏷️ Sıra Üstü İsimlikler (PDF)", fontSize = 12.5.sp) },
                                    onClick = {
                                        isShareMenuOpen = false
                                        try {
                                            val uri = ExcelPdfHelper.exportDeskNameTagsPdf(
                                                context = context,
                                                classRoom = classRoom,
                                                seatingPlanState = seatingPlanState,
                                                students = students
                                            )
                                            ExcelPdfHelper.shareFile(
                                                context = context,
                                                uri = uri,
                                                mimeType = "application/pdf",
                                                chooserTitle = "Sıra Üstü İsimlikleri Paylaş / Yazdır"
                                            )
                                        } catch (e: Exception) {
                                            Toast.makeText(context, "İsimlik PDF oluşturulamadı: ${e.message}", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                )
                            }
                        }
                    }

                    // Orta Satır: Akıllı Dağıt + Arşiv + Sıfırla (Tam 48.dp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = { showAutoAssignDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White,
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("seating_auto_assign_menu_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = BirizNavyPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Akıllı Dağıt",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = BirizNavyPrimary,
                                    maxLines = 1
                                )
                            }
                        }

                        Surface(
                            onClick = { isArchiveDialogOpen = true },
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("seating_archive_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Archive,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Arşiv",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }

                        CommIconActionButton(
                            icon = Icons.Default.Delete,
                            contentDescription = "Planı Sıfırla",
                            onClick = { showClearConfirmDialog = true },
                            containerColor = Color(0x45EF4444),
                            tint = Color(0xFFFECACA),
                            modifier = Modifier.testTag("seating_clear_plan_menu_button")
                        )
                    }

                    // Aktif Plan Şeridi (Tıklayınca Arşiv Açılır)
                    Surface(
                        onClick = { isArchiveDialogOpen = true },
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Bookmark,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = Color(0xFF5EEAD4)
                                )
                                Text(
                                    text = seatingPlanState.activePlanName.ifBlank { "Varsayılan Plan" },
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Arşiv",
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // --- 2. TAKAS (SWAP) ŞERİDİ ---
        AnimatedVisibility(
            visible = swapSourceSeatId != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            val sourceStudentId = effectivePlanState.assignments[swapSourceSeatId]
            val sourceStudent = students.firstOrNull { it.id == sourceStudentId }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                shape = RoundedCornerShape(14.dp),
                color = if (isDarkTheme) Color(0xD078350F) else Color(0xFFFEF3C7),
                border = BorderStroke(1.dp, Color(0xFFF59E0B))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.SwapHoriz,
                            contentDescription = null,
                            tint = Color(0xFFB45309),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${sourceStudent?.fullName ?: "Seçilen koltuk"} → Hedef sıraya dokunun",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkTheme) Color.White else Color(0xFF78350F),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    TextButton(
                        onClick = { swapSourceSeatId = null },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("İptal", fontWeight = FontWeight.Bold, color = Color(0xFFB45309))
                    }
                }
            }
        }

        // --- 2B. ELLE YERLEŞTİRME ŞERİDİ ---
        AnimatedVisibility(
            visible = selectedStandingStudentId != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            val selectedStudent = students.firstOrNull { it.id == selectedStandingStudentId }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                shape = RoundedCornerShape(14.dp),
                color = if (isDarkTheme) Color(0xD00D4A56) else Color(0xFFE6FAF8),
                border = BorderStroke(1.dp, BirizTurquoise)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.TouchApp,
                            contentDescription = null,
                            tint = if (isDarkTheme) Color(0xFF5EEAD4) else Color(0xFF0F766E),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${selectedStudent?.studentNumber ?: ""} ${selectedStudent?.fullName ?: ""}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkTheme) Color.White else Color(0xFF0F766E),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = {
                                val st = selectedStudent ?: return@TextButton
                                val allSeatIds = SeatingPlanHelper.generateAllSeatIdsFrontToBack(effectivePlanState.config)
                                val firstEmptySeatId = allSeatIds.firstOrNull { seatId ->
                                    val occId = effectivePlanState.assignments[seatId]
                                    occId.isNullOrBlank() || students.none { it.id == occId }
                                }
                                if (firstEmptySeatId != null) {
                                    onAssignStudentToSeat(firstEmptySeatId, st.id)
                                    selectedStandingStudentId = null
                                } else {
                                    Toast.makeText(context, "Boş koltuk kalmadı.", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(
                                "İlk Boşa",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkTheme) BirizTurquoise else Color(0xFF0F766E)
                            )
                        }

                        TextButton(
                            onClick = { selectedStandingStudentId = null },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("İptal", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE11D48))
                        }
                    }
                }
            }
        }

        // --- 3. ANA İÇERİK: SINIF KROKİSİ VE OTURMA PLANI ---
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 84.dp)
            ) {
                Spacer(modifier = Modifier.height(6.dp))

                ClassroomFrontArchBanner(
                    config = effectivePlanState.config,
                    isDarkTheme = isDarkTheme
                )

                Spacer(modifier = Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        val config = effectivePlanState.config
                        for (groupIndex in 0 until config.groupCount) {
                            val rowsInGroup = config.rowsPerGroup.getOrElse(groupIndex) { 5 }

                            GroupColumn(
                                groupIndex = groupIndex,
                                totalRows = rowsInGroup,
                                peoplePerRow = config.peoplePerRow,
                                seatingPlanState = effectivePlanState,
                                students = students,
                                swapSourceSeatId = swapSourceSeatId,
                                isStandingPlacementActive = selectedStandingStudentId != null,
                                isDarkTheme = isDarkTheme,
                                onSeatClick = { seatId ->
                                    if (swapSourceSeatId != null) {
                                        if (swapSourceSeatId != seatId) {
                                            onSwapSeats(swapSourceSeatId!!, seatId)
                                        }
                                        swapSourceSeatId = null
                                    } else if (selectedStandingStudentId != null) {
                                        onAssignStudentToSeat(seatId, selectedStandingStudentId)
                                        selectedStandingStudentId = null
                                    } else {
                                        val occupantId = effectivePlanState.assignments[seatId]
                                        val occupantStudent = students.firstOrNull { it.id == occupantId }
                                        if (occupantStudent != null) {
                                            selectedSeatForDetail = seatId
                                        } else {
                                            selectedSeatForAssignment = seatId
                                        }
                                    }
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                ClassroomBackArchBanner(
                    config = effectivePlanState.config,
                    isDarkTheme = isDarkTheme
                )

                Spacer(modifier = Modifier.height(16.dp))

                if (unassignedStudents.isNotEmpty()) {
                    UnassignedStudentsSection(
                        unassignedStudents = unassignedStudents,
                        selectedStandingStudentId = selectedStandingStudentId,
                        isDarkTheme = isDarkTheme,
                        onStudentClick = { student ->
                            if (selectedStandingStudentId == student.id) {
                                selectedStandingStudentId = null
                            } else {
                                swapSourceSeatId = null
                                selectedStandingStudentId = student.id
                            }
                        }
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    // --- DİYALOGLAR (Modüler SeatingPlanDialogs.kt + PlannedSeatingDialogs.kt) ---

    selectedSeatForDetail?.let { seatId ->
        val studentId = effectivePlanState.assignments[seatId]
        val student = students.firstOrNull { it.id == studentId }

        if (student != null) {
            SeatDetailDialog(
                seatId = seatId,
                student = student,
                isPinned = effectivePlanState.pinnedStudents.contains(student.id),
                isPriority = effectivePlanState.priorityStudents.contains(student.id),
                isDarkTheme = isDarkTheme,
                onDismiss = { selectedSeatForDetail = null },
                onStartSwap = {
                    swapSourceSeatId = seatId
                    selectedStandingStudentId = null
                    selectedSeatForDetail = null
                },
                onChangeStudentForSeat = {
                    selectedSeatForDetail = null
                    selectedSeatForAssignment = seatId
                },
                onTogglePin = { onTogglePin(student.id) },
                onTogglePriority = { onTogglePriority(student.id) },
                onEmptySeat = {
                    onAssignStudentToSeat(seatId, null)
                    selectedSeatForDetail = null
                }
            )
        } else {
            selectedSeatForDetail = null
            selectedSeatForAssignment = seatId
        }
    }

    selectedSeatForAssignment?.let { seatId ->
        AssignStudentDialog(
            seatId = seatId,
            unassignedStudents = unassignedStudents,
            allStudents = students,
            seatingPlanState = effectivePlanState,
            isDarkTheme = isDarkTheme,
            onDismiss = { selectedSeatForAssignment = null },
            onSelectStudent = { studentId, shouldPin ->
                onAssignStudentToSeat(seatId, studentId)
                if (shouldPin && !effectivePlanState.pinnedStudents.contains(studentId)) {
                    onTogglePin(studentId)
                }
                selectedStandingStudentId = null
                selectedSeatForAssignment = null
            }
        )
    }

    if (isConfigDialogOpen) {
        SeatingConfigDialog(
            currentConfig = effectivePlanState.config,
            isDarkTheme = isDarkTheme,
            onDismiss = onCloseConfigDialog,
            onSave = { newConfig ->
                onSaveConfig(newConfig)
                onCloseConfigDialog()
            }
        )
    }

    if (isPlannedWizardOpen) {
        PlannedSeatingWizardDialog(
            classRoom = classRoom,
            students = students,
            currentState = effectivePlanState,
            isDarkTheme = isDarkTheme,
            onDismiss = { isPlannedWizardOpen = false },
            onApplyPlannedPlan = { newPlanState ->
                onApplyPlannedSeating(newPlanState)
                isPlannedWizardOpen = false
                Toast.makeText(context, "Yeni oturma planı uygulandı", Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (isArchiveDialogOpen) {
        SeatingPlanArchiveDialog(
            classRoom = classRoom,
            students = students,
            isDarkTheme = isDarkTheme,
            onDismiss = { isArchiveDialogOpen = false },
            onApplyPlan = { archivedPlan ->
                onApplyArchivedPlan(archivedPlan)
                isArchiveDialogOpen = false
                Toast.makeText(context, "'${archivedPlan.name}' yüklendi", Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (showAutoAssignDialog) {
        AutoAssignModalDialog(
            isDarkTheme = isDarkTheme,
            onDismiss = { showAutoAssignDialog = false },
            onSelectMode = { mode ->
                if (mode == SeatingPlacementMode.MANUAL) {
                    if (seatedCount > 0) {
                        showManualModeOptionsDialog = true
                    } else {
                        Toast.makeText(context, "Boş koltuğa dokunarak öğrenci seçebilirsiniz.", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    onAutoAssign(mode)
                }
            },
            onOpenPlannedWizard = { isPlannedWizardOpen = true }
        )
    }

    if (showManualModeOptionsDialog) {
        ManualModeOptionsDialog(
            seatedCount = seatedCount,
            unassignedCount = unassignedStudents.size,
            hasPinnedStudents = effectivePlanState.pinnedStudents.isNotEmpty(),
            isDarkTheme = isDarkTheme,
            onDismiss = { showManualModeOptionsDialog = false },
            onClearAll = {
                showManualModeOptionsDialog = false
                onClearPlan(true)
            },
            onKeepPinned = {
                showManualModeOptionsDialog = false
                onClearPlan(false)
            },
            onEditCurrent = {
                showManualModeOptionsDialog = false
                Toast.makeText(context, "Koltuklara dokunarak düzenleyebilirsiniz.", Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (showClearConfirmDialog) {
        ClearSeatingPlanConfirmDialog(
            isDarkTheme = isDarkTheme,
            onDismiss = { showClearConfirmDialog = false },
            onClearKeepPinned = {
                showClearConfirmDialog = false
                onClearPlan(false)
            },
            onClearAll = {
                showClearConfirmDialog = false
                onClearPlan(true)
            }
        )
    }
}

@Composable
private fun HeroSeatingMetric(
    icon: ImageVector,
    count: Int,
    tint: Color,
    contentDescription: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = "$count",
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            color = tint
        )
    }
}

@Composable
private fun HeroMetricDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(16.dp)
            .background(Color.White.copy(alpha = 0.22f))
    )
}

/**
 * Sınıf Ön Cephesi: Akıllı Tahta, Öğretmen Masası, Pencere ve Kapı
 */
@Composable
private fun ClassroomFrontArchBanner(
    config: SeatingConfig,
    isDarkTheme: Boolean
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        shape = RoundedCornerShape(14.dp),
        color = if (isDarkTheme) Color(0xFF13223D) else Color.White,
        border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else Color(0xFFE2E8F0)),
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (config.doorPosition == DoorPosition.ON_SOL || config.doorPosition == DoorPosition.SOL_ON) {
                    ArchitecturalBadge(label = "🚪 Kapı", isDarkTheme = isDarkTheme, isDoor = true)
                }
                if (config.windowPosition == WindowPosition.LEFT) {
                    ArchitecturalBadge(label = "🪟 Pencere", isDarkTheme = isDarkTheme)
                }
                if (config.deskPosition == DeskPosition.LEFT) {
                    TeacherDeskBadge(isDarkTheme = isDarkTheme)
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF0F2942), Color(0xFF145369))
                            )
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "AKILLI TAHTA",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.6.sp,
                        color = Color.White,
                        maxLines = 1
                    )
                }
                if (config.deskPosition == DeskPosition.CENTER) {
                    TeacherDeskBadge(isDarkTheme = isDarkTheme)
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (config.deskPosition == DeskPosition.RIGHT) {
                    TeacherDeskBadge(isDarkTheme = isDarkTheme)
                }
                if (config.windowPosition == WindowPosition.RIGHT) {
                    ArchitecturalBadge(label = "🪟 Pencere", isDarkTheme = isDarkTheme)
                }
                if (config.doorPosition == DoorPosition.ON_SAG || config.doorPosition == DoorPosition.SAG_ON) {
                    ArchitecturalBadge(label = "🚪 Kapı", isDarkTheme = isDarkTheme, isDoor = true)
                }
            }
        }
    }
}

/**
 * Sınıf Arka Cephesi
 */
@Composable
private fun ClassroomBackArchBanner(
    config: SeatingConfig,
    isDarkTheme: Boolean
) {
    val hasBackDoor = config.doorPosition == DoorPosition.ARKA_SOL ||
        config.doorPosition == DoorPosition.SOL_ARKA ||
        config.doorPosition == DoorPosition.ARKA_SAG ||
        config.doorPosition == DoorPosition.SAG_ARKA
    val hasBackWindow = config.windowPosition == WindowPosition.BACK
    if (!hasBackDoor && !hasBackWindow) return

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        shape = RoundedCornerShape(14.dp),
        color = if (isDarkTheme) Color(0xFF13223D) else Color.White,
        border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else Color(0xFFE2E8F0))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            contentAlignment = Alignment.Center
        ) {
            if (config.doorPosition == DoorPosition.ARKA_SOL || config.doorPosition == DoorPosition.SOL_ARKA) {
                Box(modifier = Modifier.align(Alignment.CenterStart)) {
                    ArchitecturalBadge(label = "🚪 Kapı (${config.doorPosition.positionOnFacade})", isDarkTheme = isDarkTheme, isDoor = true)
                }
            }
            if (hasBackWindow) {
                ArchitecturalBadge(label = "🪟 Arka Pencereler", isDarkTheme = isDarkTheme)
            }
            if (config.doorPosition == DoorPosition.ARKA_SAG || config.doorPosition == DoorPosition.SAG_ARKA) {
                Box(modifier = Modifier.align(Alignment.CenterEnd)) {
                    ArchitecturalBadge(label = "🚪 Kapı (${config.doorPosition.positionOnFacade})", isDarkTheme = isDarkTheme, isDoor = true)
                }
            }
        }
    }
}

@Composable
private fun ArchitecturalBadge(label: String, isDarkTheme: Boolean, isDoor: Boolean = false) {
    val accent = if (isDoor) Color(0xFFD97706) else Color(0xFF0284C7)
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = accent.copy(alpha = if (isDarkTheme) 0.22f else 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f))
    ) {
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (isDarkTheme) Color.White else accent,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun TeacherDeskBadge(isDarkTheme: Boolean) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color(0xFFF59E0B).copy(alpha = if (isDarkTheme) 0.24f else 0.14f),
        border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.6f))
    ) {
        Text(
            text = "👩‍🏫 Kürsü",
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFB45309),
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
        )
    }
}

/**
 * Grup Kolonu
 */
@Composable
private fun GroupColumn(
    groupIndex: Int,
    totalRows: Int,
    peoplePerRow: Int,
    seatingPlanState: SeatingPlanState,
    students: List<Student>,
    swapSourceSeatId: String?,
    isStandingPlacementActive: Boolean = false,
    isDarkTheme: Boolean,
    onSeatClick: (String) -> Unit
) {
    val columnWidth = when (peoplePerRow) {
        1 -> 136.dp
        2 -> 236.dp
        3 -> 316.dp
        else -> 386.dp
    }

    Column(
        modifier = Modifier.width(columnWidth),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(11.dp))
                .background(
                    Brush.horizontalGradient(
                        if (isDarkTheme) listOf(Color(0xFF172C50), Color(0xFF13405C))
                        else listOf(Color(0xFF0F2647), Color(0xFF0E6B7D))
                    )
                )
                .padding(vertical = 7.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "${groupIndex + 1}. GRUP • $totalRows SIRA",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.5.sp,
                color = Color.White,
                textAlign = TextAlign.Center
            )
        }

        for (rowIndex in 0 until totalRows) {
            DeskCard(
                groupIndex = groupIndex,
                rowIndex = rowIndex,
                peoplePerRow = peoplePerRow,
                seatingPlanState = seatingPlanState,
                students = students,
                swapSourceSeatId = swapSourceSeatId,
                isStandingPlacementActive = isStandingPlacementActive,
                isDarkTheme = isDarkTheme,
                onSeatClick = onSeatClick
            )
        }
    }
}

/**
 * Okul Sırası Kartı
 */
@Composable
private fun DeskCard(
    groupIndex: Int,
    rowIndex: Int,
    peoplePerRow: Int,
    seatingPlanState: SeatingPlanState,
    students: List<Student>,
    swapSourceSeatId: String?,
    isStandingPlacementActive: Boolean = false,
    isDarkTheme: Boolean,
    onSeatClick: (String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isDarkTheme) Color(0xFF13203E) else Color.White
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else Color(0xFFE2E8F0)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(7.dp)) {
            Text(
                text = if (rowIndex == 0) "1. Sıra • Ön" else "${rowIndex + 1}. Sıra",
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (rowIndex == 0) BirizAmber else if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B),
                modifier = Modifier.padding(start = 3.dp, bottom = 5.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (seatIndex in 0 until peoplePerRow) {
                    val seatId = "g$groupIndex-r$rowIndex-s$seatIndex"
                    val studentId = seatingPlanState.assignments[seatId]
                    val student = students.firstOrNull { it.id == studentId }
                    val isSelectedForSwap = swapSourceSeatId == seatId

                    SeatItem(
                        seatId = seatId,
                        student = student,
                        isPinned = student != null && seatingPlanState.pinnedStudents.contains(student.id),
                        isPriority = student != null && seatingPlanState.priorityStudents.contains(student.id),
                        isSelectedForSwap = isSelectedForSwap,
                        isStandingTarget = student == null && isStandingPlacementActive,
                        isDarkTheme = isDarkTheme,
                        modifier = Modifier.weight(1f),
                        onClick = { onSeatClick(seatId) }
                    )
                }
            }
        }
    }
}

/**
 * Bireysel Koltuk / Öğrenci Kartı
 */
@Composable
private fun SeatItem(
    seatId: String,
    student: Student?,
    isPinned: Boolean,
    isPriority: Boolean,
    isSelectedForSwap: Boolean,
    isStandingTarget: Boolean = false,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val isGirl = student?.gender.equals("Kız", ignoreCase = true)
    val accentRibbon = when {
        isSelectedForSwap -> BirizAmber
        isStandingTarget -> BirizTurquoise
        student == null -> Color.Transparent
        isGirl -> Color(0xFFEC4899)
        else -> Color(0xFF0EA5E9)
    }

    val backgroundColor = when {
        isSelectedForSwap -> if (isDarkTheme) Color(0xFF78350F) else Color(0xFFFEF3C7)
        isStandingTarget -> if (isDarkTheme) Color(0x3528B8C2) else Color(0xFFE6FAF8)
        student == null -> if (isDarkTheme) Color(0x22334E68) else Color(0xFFF8FAFC)
        isGirl -> if (isDarkTheme) Color(0x30BE185D) else Color(0xFFFDF2F8)
        else -> if (isDarkTheme) Color(0x300284C7) else Color(0xFFEFF6FF)
    }

    val borderColor = when {
        isSelectedForSwap -> BirizAmber
        isStandingTarget -> BirizTurquoise
        student == null -> if (isDarkTheme) Color(0x5564748B) else Color(0xFFCBD5E1)
        isGirl -> Color(0xFFF472B6).copy(alpha = if (isDarkTheme) 0.75f else 0.65f)
        else -> Color(0xFF60A5FA).copy(alpha = if (isDarkTheme) 0.75f else 0.65f)
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = backgroundColor,
        border = BorderStroke(if (isSelectedForSwap || isStandingTarget) 2.dp else 1.dp, borderColor),
        modifier = modifier
            .height(60.dp)
            .testTag("seat_item_$seatId")
    ) {
        if (student != null) {
            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .width(3.5.dp)
                        .fillMaxHeight()
                        .background(accentRibbon)
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = 5.dp, vertical = 5.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = student.studentNumber,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp,
                            color = if (isGirl) {
                                if (isDarkTheme) Color(0xFFF9A8D4) else Color(0xFFBE185D)
                            } else {
                                if (isDarkTheme) Color(0xFF93C5FD) else Color(0xFF0369A1)
                            }
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            if (isPinned) Text(text = "🔒", fontSize = 10.sp)
                            if (isPriority) Text(text = "👓", fontSize = 10.sp)
                        }
                    }

                    Text(
                        text = TurkishTextHelper.toTurkishUpperCase(student.fullName),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDarkTheme) BirizDarkTextPrimary else Color(0xFF0F172A),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = if (isStandingTarget) {
                            if (isDarkTheme) Color(0xFF5EEAD4) else Color(0xFF0F766E)
                        } else {
                            if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)
                        },
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = if (isStandingTarget) "Oturt" else "Boş",
                        fontSize = 10.5.sp,
                        color = if (isStandingTarget) {
                            if (isDarkTheme) Color(0xFF5EEAD4) else Color(0xFF0F766E)
                        } else {
                            if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/**
 * Yerleşmemiş (Ayaktaki) Öğrenciler Tepsisi
 */
@Composable
private fun UnassignedStudentsSection(
    unassignedStudents: List<Student>,
    selectedStandingStudentId: String? = null,
    isDarkTheme: Boolean,
    onStudentClick: (Student) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        shape = RoundedCornerShape(16.dp),
        color = if (isDarkTheme) Color(0xFF13223D) else Color.White,
        border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else Color(0xFFE2E8F0)),
        shadowElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFE11D48))
                    )
                    Text(
                        text = "Ayaktakiler (${unassignedStudents.size})",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                    )
                }
                Text(
                    text = if (selectedStandingStudentId != null) "Boş koltuğa dokunun" else "Yerleştirmek için dokunun",
                    fontSize = 11.sp,
                    fontWeight = if (selectedStandingStudentId != null) FontWeight.Bold else FontWeight.Medium,
                    color = if (selectedStandingStudentId != null) BirizTurquoise else if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(end = 4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(unassignedStudents, key = { it.id }) { student ->
                    val isGirl = student.gender.equals("Kız", ignoreCase = true)
                    val accent = if (isGirl) Color(0xFFEC4899) else Color(0xFF0EA5E9)
                    val isSelected = selectedStandingStudentId == student.id
                    Surface(
                        onClick = { onStudentClick(student) },
                        shape = RoundedCornerShape(12.dp),
                        color = when {
                            isSelected -> if (isDarkTheme) Color(0x4528B8C2) else Color(0xFFCCFBF1)
                            else -> if (isDarkTheme) Color(0xFF1A2D4F) else Color(0xFFF8FAFC)
                        },
                        border = BorderStroke(
                            if (isSelected) 2.dp else 1.dp,
                            if (isSelected) BirizTurquoise else accent.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("unassigned_student_${student.studentNumber}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = accent.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = student.studentNumber,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = accent,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = TurkishTextHelper.toTurkishUpperCase(student.fullName),
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                fontSize = 11.5.sp,
                                color = if (isDarkTheme) Color.White else Color(0xFF0F172A)
                            )
                        }
                    }
                }
            }
        }
    }
}
