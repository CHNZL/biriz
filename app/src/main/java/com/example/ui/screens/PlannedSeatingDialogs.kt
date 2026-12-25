package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ArchivedSeatingPlan
import com.example.data.model.ClassRoom
import com.example.data.model.FixedStudentPlacement
import com.example.data.model.PlannedSeatingRules
import com.example.data.model.SeatingPlanState
import com.example.data.model.Student
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizBorder
import com.example.ui.theme.BirizDarkCardBorder
import com.example.ui.theme.BirizDarkTextPrimary
import com.example.ui.theme.BirizDarkTextSecondary
import com.example.ui.theme.BirizError
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizTurquoise
import com.example.util.SeatingPlanHelper
import com.example.util.SeatingPlanPersistenceHelper
import com.example.util.TurkishTextHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Planlı Yerleştirme Sihirbazı (4 Adımlı Stüdyo Penceresi)
 */
@Composable
fun PlannedSeatingWizardDialog(
    classRoom: ClassRoom,
    students: List<Student>,
    currentState: SeatingPlanState,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onApplyPlannedPlan: (SeatingPlanState) -> Unit
) {
    val context = LocalContext.current
    var currentStep by remember { mutableIntStateOf(1) }

    val archivedPlans = remember {
        SeatingPlanPersistenceHelper.getArchivedPlans(context, classRoom.id)
    }

    // Adım 1 State'leri
    var selectedReferencePlan by remember {
        mutableStateOf<SeatingPlanState?>(
            if (currentState.assignments.isNotEmpty()) currentState else archivedPlans.firstOrNull()?.planState
        )
    }
    var selectedReferenceName by remember {
        mutableStateOf(
            if (currentState.assignments.isNotEmpty()) "Mevcut Plan (${currentState.activePlanName})"
            else archivedPlans.firstOrNull()?.name ?: "Referansız"
        )
    }
    var ruleGenderMixed by remember { mutableStateOf(true) }
    var ruleDifferentGroup by remember { mutableStateOf(true) }
    var ruleDifferentRow by remember { mutableStateOf(true) }
    var ruleDifferentNeighbor by remember { mutableStateOf(true) }
    val incompatiblePairs = remember { mutableStateListOf<Pair<String, String>>() }
    var selectedIncompatStudent1 by remember { mutableStateOf<Student?>(null) }
    var selectedIncompatStudent2 by remember { mutableStateOf<Student?>(null) }

    // Adım 2 State'leri
    val fixedPlacements = remember { mutableStateListOf<FixedStudentPlacement>() }
    var selectedFixedStudent by remember { mutableStateOf<Student?>(null) }
    var selectedGroupIdx by remember { mutableIntStateOf(0) }
    var selectedRowIdx by remember { mutableIntStateOf(0) }
    var selectedSeatIdx by remember { mutableIntStateOf(0) }

    // Adım 3 State'leri
    val priorityStudentIds = remember {
        mutableStateListOf<String>().apply {
            val autoPriorities = (currentState.priorityStudents + students.filter { it.isPriority }.map { it.id }).distinct()
            addAll(autoPriorities)
        }
    }

    // Adım 4 State'leri
    var planNameInput by remember {
        mutableStateOf(SeatingPlanPersistenceHelper.generateDefaultPlanName())
    }

    val surfaceBg = if (isDarkTheme) Color(0xFF0F1E36) else Color.White
    val cardBg = if (isDarkTheme) Color(0xFF162744) else Color(0xFFF8FAFC)
    val cardBorder = if (isDarkTheme) BirizDarkCardBorder else Color(0xFFE2E8F0)
    val textPrimary = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
    val textSecondary = if (isDarkTheme) BirizDarkTextSecondary else Color(0xFF64748B)

    val stepTitle = when (currentStep) {
        1 -> "Referans & Kurallar"
        2 -> "Sabit Öğrenciler"
        3 -> "Ön Sıra Önceliği"
        else -> "Özet & Onay"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = surfaceBg,
            border = BorderStroke(1.dp, cardBorder),
            shadowElevation = 20.dp,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .padding(horizontal = 12.dp)
                .widthIn(max = 560.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                CommGradientDialogHeader(
                    title = "Planlı Yerleştirme",
                    subtitle = "Adım $currentStep / 4 • $stepTitle",
                    icon = Icons.Default.AutoAwesome,
                    gradient = CommDesignTokens.violetGradient(isDarkTheme),
                    onDismiss = onDismiss
                )

                // 4-Adımlı İlerleme Çubuğu
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (step in 1..4) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(
                                    if (step <= currentStep) Color(0xFF7C3AED)
                                    else if (isDarkTheme) Color(0x30FFFFFF)
                                    else Color(0xFFE2E8F0)
                                )
                        )
                    }
                }

                // Adım İçeriği
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    when (currentStep) {
                        1 -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("Referans Plan", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = textSecondary)

                                var showRefMenu by remember { mutableStateOf(false) }
                                Box {
                                    Surface(
                                        onClick = { showRefMenu = true },
                                        shape = RoundedCornerShape(14.dp),
                                        color = cardBg,
                                        border = BorderStroke(1.5.dp, BirizTurquoise.copy(alpha = 0.7f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(50.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Bookmark,
                                                    contentDescription = null,
                                                    tint = BirizTurquoise,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = selectedReferenceName,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text("Değiştir ▾", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = BirizTurquoise)
                                        }
                                    }

                                    DropdownMenu(
                                        expanded = showRefMenu,
                                        onDismissRequest = { showRefMenu = false }
                                    ) {
                                        if (currentState.assignments.isNotEmpty()) {
                                            DropdownMenuItem(
                                                text = { Text("📍 Mevcut Plan (${currentState.activePlanName})") },
                                                onClick = {
                                                    selectedReferencePlan = currentState
                                                    selectedReferenceName = "Mevcut Plan (${currentState.activePlanName})"
                                                    showRefMenu = false
                                                }
                                            )
                                        }
                                        archivedPlans.forEach { archived ->
                                            DropdownMenuItem(
                                                text = { Text("📁 ${archived.name}") },
                                                onClick = {
                                                    selectedReferencePlan = archived.planState
                                                    selectedReferenceName = archived.name
                                                    showRefMenu = false
                                                }
                                            )
                                        }
                                        DropdownMenuItem(
                                            text = { Text("⚪ Referansız Dağıtım") },
                                            onClick = {
                                                selectedReferencePlan = null
                                                selectedReferenceName = "Referansız"
                                                showRefMenu = false
                                            }
                                        )
                                    }
                                }

                                Text("Yerleştirme Kuralları", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = textSecondary)

                                WizardRuleItem(
                                    title = "👫 Kız / Erkek Karışık",
                                    desc = "Sıralarda dengeli dağılım",
                                    accent = Color(0xFFEC4899),
                                    checked = ruleGenderMixed,
                                    isDark = isDarkTheme,
                                    onCheckedChange = { ruleGenderMixed = it }
                                )

                                WizardRuleItem(
                                    title = "🔀 Farklı Grup",
                                    desc = "Önceki gruptan farklı kolona",
                                    accent = Color(0xFF3B82F6),
                                    checked = ruleDifferentGroup,
                                    isDark = isDarkTheme,
                                    onCheckedChange = { ruleDifferentGroup = it }
                                )

                                WizardRuleItem(
                                    title = "↕️ Farklı Sıra",
                                    desc = "Önceki satırdan farklı sıraya",
                                    accent = Color(0xFF0D9488),
                                    checked = ruleDifferentRow,
                                    isDark = isDarkTheme,
                                    onCheckedChange = { ruleDifferentRow = it }
                                )

                                WizardRuleItem(
                                    title = "🤝 Farklı Sıra Arkadaşı",
                                    desc = "Önceki arkadaşla eşleşmez",
                                    accent = Color(0xFF8B5CF6),
                                    checked = ruleDifferentNeighbor,
                                    isDark = isDarkTheme,
                                    onCheckedChange = { ruleDifferentNeighbor = it }
                                )

                                HorizontalDivider(color = cardBorder)

                                // Uyumsuz İkililer
                                Text(
                                    text = "🚫 Yan Yana Oturmaması Gerekenler",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textPrimary
                                )

                                var showIncompatMenu1 by remember { mutableStateOf(false) }
                                var showIncompatMenu2 by remember { mutableStateOf(false) }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        OutlinedButton(
                                            onClick = { showIncompatMenu1 = true },
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                        ) {
                                            Text(
                                                text = selectedIncompatStudent1?.let {
                                                    "${it.studentNumber} ${TurkishTextHelper.toTurkishUpperCase(it.fullName)}"
                                                } ?: "1. Öğrenci",
                                                fontSize = 11.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        DropdownMenu(
                                            expanded = showIncompatMenu1,
                                            onDismissRequest = { showIncompatMenu1 = false }
                                        ) {
                                            students.forEach { s ->
                                                DropdownMenuItem(
                                                    text = { Text("${s.studentNumber} • ${TurkishTextHelper.toTurkishUpperCase(s.fullName)}") },
                                                    onClick = {
                                                        selectedIncompatStudent1 = s
                                                        showIncompatMenu1 = false
                                                    }
                                                )
                                            }
                                        }
                                    }

                                    Box(modifier = Modifier.weight(1f)) {
                                        OutlinedButton(
                                            onClick = { showIncompatMenu2 = true },
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                        ) {
                                            Text(
                                                text = selectedIncompatStudent2?.let {
                                                    "${it.studentNumber} ${TurkishTextHelper.toTurkishUpperCase(it.fullName)}"
                                                } ?: "2. Öğrenci",
                                                fontSize = 11.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        DropdownMenu(
                                            expanded = showIncompatMenu2,
                                            onDismissRequest = { showIncompatMenu2 = false }
                                        ) {
                                            students.forEach { s ->
                                                DropdownMenuItem(
                                                    text = { Text("${s.studentNumber} • ${TurkishTextHelper.toTurkishUpperCase(s.fullName)}") },
                                                    onClick = {
                                                        selectedIncompatStudent2 = s
                                                        showIncompatMenu2 = false
                                                    }
                                                )
                                            }
                                        }
                                    }

                                    val canAddPair = selectedIncompatStudent1 != null &&
                                        selectedIncompatStudent2 != null &&
                                        selectedIncompatStudent1?.id != selectedIncompatStudent2?.id
                                    CommIconActionButton(
                                        icon = Icons.Default.Add,
                                        contentDescription = "İkili Ekle",
                                        onClick = {
                                            val s1 = selectedIncompatStudent1
                                            val s2 = selectedIncompatStudent2
                                            if (s1 != null && s2 != null && s1.id != s2.id) {
                                                val exists = incompatiblePairs.any { (a, b) ->
                                                    (a == s1.id && b == s2.id) || (a == s2.id && b == s1.id)
                                                }
                                                if (!exists) {
                                                    incompatiblePairs.add(Pair(s1.id, s2.id))
                                                    selectedIncompatStudent1 = null
                                                    selectedIncompatStudent2 = null
                                                }
                                            }
                                        },
                                        containerColor = if (canAddPair) Color(0xFFEF4444) else cardBorder,
                                        tint = Color.White
                                    )
                                }

                                if (incompatiblePairs.isNotEmpty()) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        incompatiblePairs.forEach { (id1, id2) ->
                                            val st1 = students.firstOrNull { it.id == id1 }
                                            val st2 = students.firstOrNull { it.id == id2 }
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (isDarkTheme) Color(0x28EF4444) else Color(0xFFFEF2F2),
                                                border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(start = 12.dp, end = 4.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = "${st1?.fullName ?: id1} ⚡ ${st2?.fullName ?: id2}",
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = if (isDarkTheme) Color.White else Color(0xFF991B1B),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    IconButton(onClick = { incompatiblePairs.remove(Pair(id1, id2)) }) {
                                                        Icon(
                                                            imageVector = Icons.Default.Close,
                                                            contentDescription = "Sil",
                                                            tint = Color(0xFFEF4444),
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))
                            }
                        }

                        2 -> {
                            val availableForFix = students.filter { s -> fixedPlacements.none { it.studentId == s.id } }
                            val config = currentState.config

                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isDarkTheme) Color(0x2828B8C2) else Color(0xFFE6FAF8),
                                    border = BorderStroke(1.dp, BirizTurquoise.copy(alpha = 0.6f))
                                ) {
                                    Text(
                                        text = "Yeri değişmemesi gereken öğrencileri isteğe bağlı sabitleyebilirsiniz.",
                                        fontSize = 12.sp,
                                        color = if (isDarkTheme) Color.White else Color(0xFF0F766E),
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }

                                var showStudentMenu by remember { mutableStateOf(false) }
                                Box {
                                    OutlinedButton(
                                        onClick = { showStudentMenu = true },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(50.dp)
                                    ) {
                                        Icon(imageVector = Icons.Default.Person, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = selectedFixedStudent?.let {
                                                "${it.studentNumber} - ${TurkishTextHelper.toTurkishUpperCase(it.fullName)}"
                                            } ?: "Öğrenci Seç (${availableForFix.size} serbest)",
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    DropdownMenu(
                                        expanded = showStudentMenu,
                                        onDismissRequest = { showStudentMenu = false }
                                    ) {
                                        availableForFix.forEach { student ->
                                            DropdownMenuItem(
                                                text = {
                                                    Text("${student.studentNumber} • ${TurkishTextHelper.toTurkishUpperCase(student.fullName)}")
                                                },
                                                onClick = {
                                                    selectedFixedStudent = student
                                                    showStudentMenu = false
                                                }
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    var showGroupMenu by remember { mutableStateOf(false) }
                                    Box(modifier = Modifier.weight(1f)) {
                                        OutlinedButton(
                                            onClick = { showGroupMenu = true },
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 6.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                        ) {
                                            Text("${selectedGroupIdx + 1}. Grup", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                        DropdownMenu(expanded = showGroupMenu, onDismissRequest = { showGroupMenu = false }) {
                                            for (g in 0 until config.groupCount) {
                                                DropdownMenuItem(
                                                    text = { Text("${g + 1}. Grup") },
                                                    onClick = {
                                                        selectedGroupIdx = g
                                                        showGroupMenu = false
                                                    }
                                                )
                                            }
                                        }
                                    }

                                    val rowCountForGroup = config.rowsPerGroup.getOrElse(selectedGroupIdx) { 5 }
                                    var showRowMenu by remember { mutableStateOf(false) }
                                    Box(modifier = Modifier.weight(1f)) {
                                        OutlinedButton(
                                            onClick = { showRowMenu = true },
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 6.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                        ) {
                                            Text("${selectedRowIdx + 1}. Sıra", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                        DropdownMenu(expanded = showRowMenu, onDismissRequest = { showRowMenu = false }) {
                                            for (r in 0 until rowCountForGroup) {
                                                DropdownMenuItem(
                                                    text = { Text("${r + 1}. Sıra") },
                                                    onClick = {
                                                        selectedRowIdx = r
                                                        showRowMenu = false
                                                    }
                                                )
                                            }
                                        }
                                    }

                                    var showSeatMenu by remember { mutableStateOf(false) }
                                    Box(modifier = Modifier.weight(1f)) {
                                        OutlinedButton(
                                            onClick = { showSeatMenu = true },
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 6.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                        ) {
                                            Text("${selectedSeatIdx + 1}. Koltuk", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                        DropdownMenu(expanded = showSeatMenu, onDismissRequest = { showSeatMenu = false }) {
                                            for (s in 0 until config.peoplePerRow) {
                                                DropdownMenuItem(
                                                    text = { Text("${s + 1}. Koltuk") },
                                                    onClick = {
                                                        selectedSeatIdx = s
                                                        showSeatMenu = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }

                                CommGradientActionButton(
                                    text = "Öğrenciyi Sabitle",
                                    icon = Icons.Default.Lock,
                                    gradient = CommDesignTokens.heroGradient(isDarkTheme),
                                    onClick = {
                                        val student = selectedFixedStudent
                                        if (student == null) {
                                            Toast.makeText(context, "Önce bir öğrenci seçin.", Toast.LENGTH_SHORT).show()
                                            return@CommGradientActionButton
                                        }
                                        val targetSeatId = "g$selectedGroupIdx-r$selectedRowIdx-s$selectedSeatIdx"
                                        fixedPlacements.removeAll { it.seatId == targetSeatId || it.studentId == student.id }
                                        fixedPlacements.add(
                                            FixedStudentPlacement(
                                                studentId = student.id,
                                                groupIndex = selectedGroupIdx,
                                                rowIndex = selectedRowIdx,
                                                seatIndex = selectedSeatIdx
                                            )
                                        )
                                        selectedFixedStudent = null
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )

                                if (fixedPlacements.isNotEmpty()) {
                                    Text(
                                        text = "Sabitlenenler (${fixedPlacements.size})",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = BirizTurquoise
                                    )

                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        fixedPlacements.forEach { placement ->
                                            val st = students.firstOrNull { it.id == placement.studentId }
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = cardBg,
                                                border = BorderStroke(1.dp, cardBorder),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(start = 12.dp, end = 4.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Lock,
                                                            contentDescription = null,
                                                            tint = BirizTurquoise,
                                                            modifier = Modifier.size(15.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(8.dp))
                                                        Text(
                                                            text = "${st?.fullName ?: "Öğrenci"} → ${placement.groupIndex + 1}.G ${placement.rowIndex + 1}.S ${placement.seatIndex + 1}.K",
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = textPrimary,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }

                                                    IconButton(onClick = { fixedPlacements.remove(placement) }) {
                                                        Icon(
                                                            imageVector = Icons.Default.Close,
                                                            contentDescription = "Sil",
                                                            tint = BirizError,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        3 -> {
                            var searchQuery by remember { mutableStateOf("") }
                            val filteredStudents = remember(searchQuery, students) {
                                if (searchQuery.isBlank()) students
                                else students.filter {
                                    it.fullName.contains(searchQuery, ignoreCase = true) || it.studentNumber.contains(searchQuery)
                                }
                            }

                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = { Text("Öğrenci adı veya no ara...", fontSize = 12.5.sp) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Search,
                                            contentDescription = null,
                                            tint = BirizTurquoise,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = BirizTurquoise,
                                        unfocusedBorderColor = cardBorder
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "👓 Seçilen Öncelikli: ${priorityStudentIds.size}",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = BirizAmber
                                    )
                                    if (priorityStudentIds.isNotEmpty()) {
                                        TextButton(
                                            onClick = { priorityStudentIds.clear() },
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text("Temizle", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BirizError)
                                        }
                                    }
                                }

                                LazyColumn(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(filteredStudents, key = { it.id }) { student ->
                                        val isPriority = priorityStudentIds.contains(student.id)
                                        val isGirl = student.gender.equals("Kız", ignoreCase = true)
                                        val accent = if (isPriority) BirizAmber else if (isGirl) Color(0xFFEC4899) else Color(0xFF0EA5E9)

                                        Surface(
                                            onClick = {
                                                if (isPriority) priorityStudentIds.remove(student.id)
                                                else priorityStudentIds.add(student.id)
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (isPriority) {
                                                if (isDarkTheme) Color(0x30F59E0B) else Color(0xFFFEF3C7)
                                            } else cardBg,
                                            border = BorderStroke(if (isPriority) 1.5.dp else 1.dp, if (isPriority) BirizAmber else cardBorder),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 52.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(4.dp)
                                                        .height(52.dp)
                                                        .background(accent)
                                                )
                                                Row(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier.weight(1f)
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
                                                        Spacer(modifier = Modifier.width(8.dp))
                                                        Text(
                                                            text = TurkishTextHelper.toTurkishUpperCase(student.fullName),
                                                            fontSize = 12.5.sp,
                                                            fontWeight = if (isPriority) FontWeight.Bold else FontWeight.SemiBold,
                                                            color = textPrimary,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }

                                                    Checkbox(
                                                        checked = isPriority,
                                                        onCheckedChange = { checked ->
                                                            if (checked) priorityStudentIds.add(student.id)
                                                            else priorityStudentIds.remove(student.id)
                                                        },
                                                        colors = CheckboxDefaults.colors(checkedColor = BirizAmber)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        4 -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedTextField(
                                    value = planNameInput,
                                    onValueChange = { planNameInput = it },
                                    label = { Text("Plan Adı") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = BirizTurquoise,
                                        unfocusedBorderColor = cardBorder
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = cardBg,
                                    border = BorderStroke(1.dp, cardBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(modifier = Modifier.fillMaxWidth()) {
                                        Box(
                                            modifier = Modifier
                                                .width(4.dp)
                                                .padding(vertical = 12.dp)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(Color(0xFF7C3AED))
                                        )
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            SummaryRow("Referans", selectedReferenceName, textPrimary, textSecondary)
                                            SummaryRow("Kız / Erkek", if (ruleGenderMixed) "Aktif" else "Pasif", textPrimary, textSecondary)
                                            SummaryRow("Farklı Grup", if (ruleDifferentGroup) "Aktif" else "Pasif", textPrimary, textSecondary)
                                            SummaryRow("Farklı Sıra", if (ruleDifferentRow) "Aktif" else "Pasif", textPrimary, textSecondary)
                                            SummaryRow("Farklı Arkadaş", if (ruleDifferentNeighbor) "Aktif" else "Pasif", textPrimary, textSecondary)
                                            SummaryRow("Sabitlenen", "${fixedPlacements.size} Öğrenci", textPrimary, textSecondary)
                                            SummaryRow("Ön Sıra Önceliği", "${priorityStudentIds.size} Öğrenci", textPrimary, textSecondary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = cardBorder)

                // Alt Gezinme Çubuğu (48.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (currentStep > 1) {
                        OutlinedButton(
                            onClick = { currentStep-- },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, cardBorder),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Geri", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("İptal", color = BirizError, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    if (currentStep < 4) {
                        CommGradientActionButton(
                            text = "İleri",
                            icon = Icons.AutoMirrored.Filled.ArrowForward,
                            gradient = CommDesignTokens.violetGradient(isDarkTheme),
                            onClick = { currentStep++ },
                            modifier = Modifier.widthIn(min = 132.dp)
                        )
                    } else {
                        CommGradientActionButton(
                            text = "Oluştur & Uygula",
                            icon = Icons.Default.Check,
                            gradient = CommDesignTokens.emeraldGradient(isDarkTheme),
                            onClick = {
                                val rules = PlannedSeatingRules(
                                    genderMixed = ruleGenderMixed,
                                    differentGroup = ruleDifferentGroup,
                                    differentRow = ruleDifferentRow,
                                    differentNeighbor = ruleDifferentNeighbor,
                                    incompatiblePairs = incompatiblePairs.toList()
                                )
                                val generatedPlan = SeatingPlanHelper.generatePlannedSeating(
                                    students = students,
                                    config = currentState.config,
                                    referencePlanState = selectedReferencePlan,
                                    rules = rules,
                                    fixedPlacements = fixedPlacements.toList(),
                                    priorityStudentIds = priorityStudentIds.toList(),
                                    planName = planNameInput.trim().ifBlank { SeatingPlanPersistenceHelper.generateDefaultPlanName() }
                                )
                                onApplyPlannedPlan(generatedPlan)
                                Toast.makeText(context, "Yeni plan oluşturuldu ve arşivlendi.", Toast.LENGTH_SHORT).show()
                                onDismiss()
                            },
                            modifier = Modifier.widthIn(min = 176.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WizardRuleItem(
    title: String,
    desc: String,
    accent: Color,
    checked: Boolean,
    isDark: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        onClick = { onCheckedChange(!checked) },
        shape = RoundedCornerShape(14.dp),
        color = if (checked) {
            accent.copy(alpha = if (isDark) 0.18f else 0.08f)
        } else {
            if (isDark) Color(0xFF162744) else Color(0xFFF8FAFC)
        },
        border = BorderStroke(
            1.dp,
            if (checked) accent.copy(alpha = 0.65f) else if (isDark) BirizDarkCardBorder else Color(0xFFE2E8F0)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(58.dp)
                    .background(if (checked) accent else Color.Transparent)
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDark) Color.White else BirizNavyPrimary
                    )
                    Text(
                        text = desc,
                        fontSize = 11.sp,
                        color = if (isDark) BirizDarkTextSecondary else Color(0xFF64748B)
                    )
                }

                Switch(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = accent
                    )
                )
            }
        }
    }
}

@Composable
private fun SummaryRow(
    title: String,
    value: String,
    textPrimary: Color,
    textSecondary: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = title, fontSize = 12.sp, color = textSecondary, fontWeight = FontWeight.Medium)
        Text(
            text = value,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Oturma Planı Arşiv Penceresi
 */
@Composable
fun SeatingPlanArchiveDialog(
    classRoom: ClassRoom,
    students: List<Student>,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onApplyPlan: (ArchivedSeatingPlan) -> Unit
) {
    val context = LocalContext.current
    var plansList by remember {
        mutableStateOf(SeatingPlanPersistenceHelper.getArchivedPlans(context, classRoom.id))
    }
    val selectedIds = remember { mutableStateListOf<String>() }

    var planToDeleteSingle by remember { mutableStateOf<ArchivedSeatingPlan?>(null) }
    var showDeleteMultipleConfirm by remember { mutableStateOf(false) }
    var showClearAllConfirm by remember { mutableStateOf(false) }
    var planToConfirmApply by remember { mutableStateOf<ArchivedSeatingPlan?>(null) }

    val surfaceBg = if (isDarkTheme) Color(0xFF0F1E36) else Color.White
    val cardBg = if (isDarkTheme) Color(0xFF162744) else Color(0xFFF8FAFC)
    val cardBorder = if (isDarkTheme) BirizDarkCardBorder else Color(0xFFE2E8F0)
    val textPrimary = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
    val textSecondary = if (isDarkTheme) BirizDarkTextSecondary else Color(0xFF64748B)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = surfaceBg,
            border = BorderStroke(1.dp, cardBorder),
            shadowElevation = 20.dp,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .padding(horizontal = 12.dp)
                .widthIn(max = 540.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                CommGradientDialogHeader(
                    title = "Plan Arşivi",
                    subtitle = "${plansList.size} kayıtlı oturma planı",
                    icon = Icons.Default.Archive,
                    gradient = CommDesignTokens.heroGradient(isDarkTheme),
                    onDismiss = onDismiss
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (plansList.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val isAllSelected = selectedIds.size == plansList.size
                            TextButton(
                                onClick = {
                                    if (isAllSelected) selectedIds.clear()
                                    else {
                                        selectedIds.clear()
                                        selectedIds.addAll(plansList.map { it.id })
                                    }
                                },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text(
                                    text = if (isAllSelected) "Seçimi Kaldır" else "Tümünü Seç",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BirizTurquoise
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (selectedIds.isNotEmpty()) {
                                    OutlinedButton(
                                        onClick = { showDeleteMultipleConfirm = true },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = BirizError),
                                        border = BorderStroke(1.dp, BirizError),
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Icon(imageVector = Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Sil (${selectedIds.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }

                                CommIconActionButton(
                                    icon = Icons.Default.DeleteSweep,
                                    contentDescription = "Tümünü Sil",
                                    onClick = { showClearAllConfirm = true },
                                    containerColor = if (isDarkTheme) Color(0x30EF4444) else Color(0xFFFEE2E2),
                                    tint = BirizError
                                )
                            }
                        }
                    }

                    if (plansList.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Archive,
                                    contentDescription = null,
                                    tint = textSecondary.copy(alpha = 0.6f),
                                    modifier = Modifier.size(46.dp)
                                )
                                Text(
                                    text = "Arşivlenmiş plan bulunmuyor",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textSecondary
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(plansList, key = { it.id }) { plan ->
                                val isChecked = selectedIds.contains(plan.id)
                                val placedCount = plan.planState.assignments.values.filter { it.isNotBlank() }.distinct().size
                                val totalSeats = plan.planState.config.totalSeats
                                val dateStr = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("tr")).format(Date(plan.createdAtMillis))

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = cardBg,
                                    border = BorderStroke(
                                        width = if (isChecked) 1.5.dp else 1.dp,
                                        color = if (isChecked) BirizTurquoise else cardBorder
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(4.dp)
                                                .height(66.dp)
                                                .background(if (isChecked) BirizTurquoise else BirizNavyPrimary)
                                        )
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(horizontal = 8.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Checkbox(
                                                    checked = isChecked,
                                                    onCheckedChange = { checked ->
                                                        if (checked) selectedIds.add(plan.id)
                                                        else selectedIds.remove(plan.id)
                                                    },
                                                    colors = CheckboxDefaults.colors(checkedColor = BirizTurquoise)
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = plan.name,
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = textPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "$dateStr • $placedCount/$totalSeats",
                                                        fontSize = 11.sp,
                                                        color = textSecondary
                                                    )
                                                }
                                            }

                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Surface(
                                                    onClick = { planToConfirmApply = plan },
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = BirizNavyPrimary,
                                                    modifier = Modifier.height(48.dp)
                                                ) {
                                                    Box(
                                                        contentAlignment = Alignment.Center,
                                                        modifier = Modifier.padding(horizontal = 12.dp)
                                                    ) {
                                                        Text(
                                                            text = "Uygula",
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = Color.White
                                                        )
                                                    }
                                                }

                                                CommIconActionButton(
                                                    icon = Icons.Default.Delete,
                                                    contentDescription = "Planı Sil",
                                                    onClick = { planToDeleteSingle = plan },
                                                    containerColor = if (isDarkTheme) Color(0x28EF4444) else Color(0xFFFEE2E2),
                                                    tint = BirizError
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
    }

    // --- ONAY PENCERELERİ ---

    planToConfirmApply?.let { plan ->
        ArchiveConfirmModal(
            title = "Planı Uygula",
            subtitle = plan.name,
            message = "Mevcut oturma düzeni bu plana göre güncellenecektir.",
            confirmText = "Uygula",
            icon = Icons.Default.Check,
            gradient = CommDesignTokens.emeraldGradient(isDarkTheme),
            isDarkTheme = isDarkTheme,
            onDismiss = { planToConfirmApply = null },
            onConfirm = {
                onApplyPlan(plan)
                planToConfirmApply = null
                onDismiss()
            }
        )
    }

    planToDeleteSingle?.let { plan ->
        ArchiveConfirmModal(
            title = "Planı Sil",
            subtitle = plan.name,
            message = "Bu oturma planı arşivden kalıcı olarak silinsin mi?",
            confirmText = "Sil",
            icon = Icons.Default.Delete,
            gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
            isDarkTheme = isDarkTheme,
            onDismiss = { planToDeleteSingle = null },
            onConfirm = {
                SeatingPlanPersistenceHelper.deleteArchivedPlan(context, classRoom.id, plan.id)
                plansList = SeatingPlanPersistenceHelper.getArchivedPlans(context, classRoom.id)
                selectedIds.remove(plan.id)
                planToDeleteSingle = null
            }
        )
    }

    if (showDeleteMultipleConfirm) {
        ArchiveConfirmModal(
            title = "Seçilenleri Sil",
            subtitle = "${selectedIds.size} oturma planı",
            message = "Seçilen planlar arşivden kalıcı olarak silinsin mi?",
            confirmText = "Sil",
            icon = Icons.Default.Delete,
            gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
            isDarkTheme = isDarkTheme,
            onDismiss = { showDeleteMultipleConfirm = false },
            onConfirm = {
                SeatingPlanPersistenceHelper.deleteMultipleArchivedPlans(context, classRoom.id, selectedIds.toSet())
                plansList = SeatingPlanPersistenceHelper.getArchivedPlans(context, classRoom.id)
                selectedIds.clear()
                showDeleteMultipleConfirm = false
            }
        )
    }

    if (showClearAllConfirm) {
        ArchiveConfirmModal(
            title = "Tüm Arşivi Temizle",
            subtitle = "${plansList.size} kayıtlı plan",
            message = "Arşivdeki tüm planlar kalıcı olarak silinecektir.",
            confirmText = "Tümünü Sil",
            icon = Icons.Default.DeleteSweep,
            gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
            isDarkTheme = isDarkTheme,
            onDismiss = { showClearAllConfirm = false },
            onConfirm = {
                SeatingPlanPersistenceHelper.clearAllArchivedPlans(context, classRoom.id)
                plansList = emptyList()
                selectedIds.clear()
                showClearAllConfirm = false
            }
        )
    }
}

@Composable
private fun ArchiveConfirmModal(
    title: String,
    subtitle: String,
    message: String,
    confirmText: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    gradient: Brush,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val surfaceBg = if (isDarkTheme) Color(0xFF0F1E36) else Color.White
    val cardBorder = if (isDarkTheme) BirizDarkCardBorder else Color(0xFFE2E8F0)
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF475569)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = surfaceBg,
            border = BorderStroke(1.dp, cardBorder),
            shadowElevation = 20.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 420.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = title,
                    subtitle = subtitle,
                    icon = icon,
                    gradient = gradient,
                    onDismiss = onDismiss
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = message,
                        fontSize = 13.sp,
                        color = textSecondary,
                        lineHeight = 18.sp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Vazgeç", fontWeight = FontWeight.SemiBold, color = textSecondary)
                        }

                        CommGradientActionButton(
                            text = confirmText,
                            icon = icon,
                            gradient = gradient,
                            onClick = onConfirm,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
