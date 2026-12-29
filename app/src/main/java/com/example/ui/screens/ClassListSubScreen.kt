package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import com.example.BuildConfig
import com.example.util.AppUpdateManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ClassRoom
import com.example.data.model.Student
import com.example.ui.components.BatchWhatsAppQueueDialog
import com.example.ui.components.BatchWhatsAppQueueItem
import com.example.ui.components.ParentDownloadQrDialog
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizBorder
import com.example.ui.theme.BirizDarkCardBorder
import com.example.ui.theme.BirizDarkCardGlass
import com.example.ui.theme.BirizDarkTextMuted
import com.example.ui.theme.BirizDarkTextPrimary
import com.example.ui.theme.BirizDarkTextSecondary
import com.example.ui.theme.BirizError
import com.example.ui.theme.BirizNavyDark
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizTextMuted
import com.example.ui.theme.BirizTextPrimary
import com.example.ui.theme.BirizTextSecondary
import com.example.ui.theme.BirizTurquoise
import com.example.util.DirectWhatsAppHelper
import com.example.util.ExcelPdfHelper
import com.example.util.StudentReportCardPdfHelper
import com.example.util.TurkishTextHelper

enum class ClassListTopTab {
    NONE,
    CLASS_SUMMARY,
    STUDENT_REGISTRATION
}

enum class StudentEntryMode {
    SINGLE_ENTRY,
    BATCH_EXCEL
}

enum class StudentSortFilter {
    BY_NUMBER,
    ALPHABETICAL,
    UNLINKED_ONLY
}

/**
 * Kompakt Tek Satır Giriş Kutucuğu (48dp dokunma dostu)
 */
@Composable
fun BirizCompactInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    testTag: String = ""
) {
    var isFocused by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isDarkTheme) Color(0x350A162B) else Color.White,
        border = BorderStroke(
            width = if (isFocused) 1.5.dp else 1.dp,
            color = if (isFocused) BirizTurquoise else if (isDarkTheme) BirizDarkCardBorder else BirizBorder
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted,
                        maxLines = 1
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isDarkTheme) Color.White else BirizTextPrimary
                    ),
                    cursorBrush = SolidColor(BirizTurquoise),
                    keyboardOptions = keyboardOptions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { isFocused = it.isFocused }
                )
            }
        }
    }
}

@Composable
fun ClassListSubScreen(
    classRoom: ClassRoom,
    students: List<Student>,
    isDarkTheme: Boolean,
    onAddStudent: (Int, String, String) -> Unit,
    onEditStudent: (String, Int, String, String) -> Unit,
    onDeleteStudent: (Student) -> Unit,
    onImportStudents: (List<Triple<Int, String, String>>) -> Unit,
    onCopyParentCode: (String) -> Unit,
    onUpdateParentInfo: ((studentId: String, name: String?, email: String?, linkedAt: String?, lastLoginAt: String?) -> Unit)? = null,
    onUpdateParentPhone: ((studentId: String, parentEmail: String?, rawPhone: String, relationship: String?) -> Unit)? = null,
    onTogglePriority: ((studentId: String) -> Unit)? = null
) {
    val context = LocalContext.current

    var entryMode by remember { mutableStateOf(StudentEntryMode.SINGLE_ENTRY) }
    var inputStudentNo by remember { mutableStateOf("") }
    var inputFirstName by remember { mutableStateOf("") }
    var inputLastName by remember { mutableStateOf("") }
    var inputGender by remember { mutableStateOf("Erkek") }
    var formError by remember { mutableStateOf<String?>(null) }

    var editingStudent by remember { mutableStateOf<Student?>(null) }
    var selectedStudentForDetail by remember { mutableStateOf<Student?>(null) }
    var studentToDelete by remember { mutableStateOf<Student?>(null) }
    var isShareMenuOpen by remember { mutableStateOf(false) }
    var showParentQrDialog by remember { mutableStateOf(false) }
    var showBatchWhatsAppQueue by remember { mutableStateOf(false) }
    var activeTopTab by remember { mutableStateOf(ClassListTopTab.NONE) }
    var activeFilter by remember { mutableStateOf(StudentSortFilter.BY_NUMBER) }

    val turkishCollator = remember { java.text.Collator.getInstance(java.util.Locale("tr", "TR")) }
    val displayedStudents = remember(students, activeFilter) {
        when (activeFilter) {
            StudentSortFilter.BY_NUMBER -> students.sortedBy { it.studentNumber.toIntOrNull() ?: Int.MAX_VALUE }
            StudentSortFilter.ALPHABETICAL -> students.sortedWith(compareBy(turkishCollator) { it.fullName })
            StudentSortFilter.UNLINKED_ONLY -> students.filter { !it.isParentLinked }.sortedBy { it.studentNumber.toIntOrNull() ?: Int.MAX_VALUE }
        }
    }

    val totalStudents = students.size
    val femaleCount = students.count { it.gender.equals("Kız", ignoreCase = true) }
    val maleCount = students.count { it.gender.equals("Erkek", ignoreCase = true) }
    val parentLinkedCount = students.count { it.isParentLinked }
    val parentLinkedPercent = if (totalStudents > 0) (parentLinkedCount * 100) / totalStudents else 0
    val unlinkedCount = totalStudents - parentLinkedCount
    val isPreviewBuild = remember { AppUpdateManager.isPreviewBuild() }
    val recordedParentVersionCount = remember(students) {
        students.count { s -> s.isParentLinked && s.resolvedParentAppVersion() != null }
    }
    val upToDateParentVersionCount = remember(students, isPreviewBuild) {
        if (isPreviewBuild) 0
        else students.count { s ->
            val ver = s.resolvedParentAppVersion()
            s.isParentLinked && ver != null && ver.second >= BuildConfig.VERSION_CODE
        }
    }
    val outdatedParentVersionCount = remember(students, isPreviewBuild) {
        if (isPreviewBuild) 0
        else students.count { s ->
            val ver = s.resolvedParentAppVersion()
            s.isParentLinked && ver != null && ver.second in 1 until BuildConfig.VERSION_CODE
        }
    }
    val unreportedParentVersionCount = (parentLinkedCount - recordedParentVersionCount).coerceAtLeast(0)

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val parseResult = ExcelPdfHelper.parseStudentsFile(context, uri)
            parseResult.onSuccess { parsedList ->
                onImportStudents(parsedList)
                Toast.makeText(context, "${parsedList.size} öğrenci dosyadan aktarılıyor...", Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                Toast.makeText(context, "Hata: ${err.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // --- 1. LUMINOUS OCEAN-TEAL HERO STUDIO CARD ---
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.Transparent,
                    shadowElevation = if (isDarkTheme) 0.dp else 8.dp,
                    border = BorderStroke(
                        1.dp,
                        if (isDarkTheme) BirizTurquoise.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.16f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CommDesignTokens.heroGradient(isDarkTheme))
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(140.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f))
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .size(92.dp)
                                .clip(CircleShape)
                                .background(BirizTurquoise.copy(alpha = 0.14f))
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Üst Satır: Sınıf Adı + Hızlı QR & Paylaş İkon Butonları
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(13.dp),
                                        color = Color.White.copy(alpha = 0.16f),
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                                        modifier = Modifier.size(42.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.Group,
                                                contentDescription = null,
                                                tint = Color(0xFF7CEEF5),
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${classRoom.gradeLevel}/${classRoom.section} Sınıf Listesi",
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (classRoom.schoolName.isNotBlank()) {
                                            Text(
                                                text = classRoom.schoolName,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = Color.White.copy(alpha = 0.78f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    CommIconActionButton(
                                        icon = Icons.Default.QrCode2,
                                        contentDescription = "Veli İndirme Karekodu",
                                        onClick = { showParentQrDialog = true },
                                        containerColor = Color.White.copy(alpha = 0.16f),
                                        tint = Color.White
                                    )

                                    Box {
                                        CommIconActionButton(
                                            icon = Icons.Default.Share,
                                            contentDescription = "Paylaş & Dışa Aktar",
                                            onClick = { isShareMenuOpen = true },
                                            containerColor = BirizTurquoise.copy(alpha = 0.30f),
                                            tint = Color.White,
                                            modifier = Modifier.testTag("classlist_share_button")
                                        )

                                        DropdownMenu(
                                            expanded = isShareMenuOpen,
                                            onDismissRequest = { isShareMenuOpen = false }
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("💚 Toplu Veli Gönderimi (WhatsApp & Gmail)", fontSize = 12.5.sp, fontWeight = FontWeight.Bold) },
                                                onClick = {
                                                    isShareMenuOpen = false
                                                    if (students.isEmpty()) {
                                                        Toast.makeText(context, "Önce listeye en az 1 öğrenci eklemelisiniz.", Toast.LENGTH_SHORT).show()
                                                        return@DropdownMenuItem
                                                    }
                                                    showBatchWhatsAppQueue = true
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("📋 WhatsApp / SMS Metni Kopyala", fontSize = 12.5.sp) },
                                                onClick = {
                                                    isShareMenuOpen = false
                                                    if (students.isEmpty()) {
                                                        Toast.makeText(context, "Önce listeye en az 1 öğrenci eklemelisiniz.", Toast.LENGTH_SHORT).show()
                                                        return@DropdownMenuItem
                                                    }
                                                    val shareText = ExcelPdfHelper.generateClassListShareText(classRoom, students)
                                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                    clipboard.setPrimaryClip(ClipData.newPlainText("Sınıf Listesi", shareText))
                                                    Toast.makeText(context, "Sınıf listesi panoya kopyalandı! 📋", Toast.LENGTH_SHORT).show()
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("📊 Excel (.xlsx) İndir / Paylaş", fontSize = 12.5.sp) },
                                                onClick = {
                                                    isShareMenuOpen = false
                                                    if (students.isEmpty()) {
                                                        Toast.makeText(context, "Önce listeye en az 1 öğrenci eklemelisiniz.", Toast.LENGTH_SHORT).show()
                                                        return@DropdownMenuItem
                                                    }
                                                    try {
                                                        val excelUri = ExcelPdfHelper.exportStudentsToExcel(context, classRoom, students)
                                                        ExcelPdfHelper.shareFile(
                                                            context = context,
                                                            uri = excelUri,
                                                            mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                                            chooserTitle = "Sınıf Listesi Excel Belgesini Aç / Paylaş"
                                                        )
                                                    } catch (e: Exception) {
                                                        Toast.makeText(context, "Hata: ${e.message}", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("🖨️ PDF İndir / Yazdır", fontSize = 12.5.sp) },
                                                onClick = {
                                                    isShareMenuOpen = false
                                                    if (students.isEmpty()) {
                                                        Toast.makeText(context, "Önce listeye en az 1 öğrenci eklemelisiniz.", Toast.LENGTH_SHORT).show()
                                                        return@DropdownMenuItem
                                                    }
                                                    try {
                                                        val pdfUri = ExcelPdfHelper.exportStudentsToPdf(context, classRoom, students)
                                                        ExcelPdfHelper.shareFile(
                                                            context = context,
                                                            uri = pdfUri,
                                                            mimeType = "application/pdf",
                                                            chooserTitle = "Sınıf Listesi PDF Belgesini Aç / Paylaş"
                                                        )
                                                    } catch (e: Exception) {
                                                        Toast.makeText(context, "Hata: ${e.message}", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("🎟️ Veli Katılım Kartları (PDF)", fontSize = 12.5.sp) },
                                                onClick = {
                                                    isShareMenuOpen = false
                                                    if (students.isEmpty()) {
                                                        Toast.makeText(context, "Kupon oluşturmak için listeye en az 1 öğrenci eklemelisiniz.", Toast.LENGTH_SHORT).show()
                                                        return@DropdownMenuItem
                                                    }
                                                    try {
                                                        val cardsUri = ExcelPdfHelper.exportParentInviteCardsPdf(context, classRoom, students)
                                                        ExcelPdfHelper.shareFile(
                                                            context = context,
                                                            uri = cardsUri,
                                                            mimeType = "application/pdf",
                                                            chooserTitle = "Veli Katılım Kartlarını (PDF) Aç / Yazdır / Paylaş"
                                                        )
                                                    } catch (e: Exception) {
                                                        Toast.makeText(context, "Hata: ${e.message}", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("📄 Öğrenci Gelişim Karneleri (PDF)", fontSize = 12.5.sp) },
                                                onClick = {
                                                    isShareMenuOpen = false
                                                    if (students.isEmpty()) {
                                                        Toast.makeText(context, "Karne oluşturmak için listeye en az 1 öğrenci eklemelisiniz.", Toast.LENGTH_SHORT).show()
                                                        return@DropdownMenuItem
                                                    }
                                                    try {
                                                        val reportUri = StudentReportCardPdfHelper.exportClassReportCardsPdf(context, classRoom, students)
                                                        ExcelPdfHelper.shareFile(
                                                            context = context,
                                                            uri = reportUri,
                                                            mimeType = "application/pdf",
                                                            chooserTitle = "Dönem Sonu Öğrenci Gelişim Karneleri (PDF) Aç / Paylaş"
                                                        )
                                                    } catch (e: Exception) {
                                                        Toast.makeText(context, "Karne PDF hatası: ${e.message}", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("📲 Veli İndirme Karekodu (QR)", fontSize = 12.5.sp) },
                                                onClick = {
                                                    isShareMenuOpen = false
                                                    showParentQrDialog = true
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            // 3'lü Frosted Glass KPI Şeridi
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.10f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("student_stats_summary_bar")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(IntrinsicSize.Min)
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ClassHeroKpiCell(
                                        value = "$totalStudents",
                                        label = "${femaleCount}K · ${maleCount}E",
                                        accent = Color(0xFF7DD3FC),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(1.dp)
                                            .fillMaxHeight()
                                            .padding(vertical = 4.dp)
                                            .background(Color.White.copy(alpha = 0.16f))
                                    )
                                    ClassHeroKpiCell(
                                        value = "$parentLinkedCount",
                                        label = "%$parentLinkedPercent Bağlı",
                                        accent = Color(0xFF6EE7B7),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(1.dp)
                                            .fillMaxHeight()
                                            .padding(vertical = 4.dp)
                                            .background(Color.White.copy(alpha = 0.16f))
                                    )
                                    ClassHeroKpiCell(
                                        value = "$unlinkedCount",
                                        label = "Bekleyen",
                                        accent = if (unlinkedCount > 0) Color(0xFFFBBF24) else Color(0xFF6EE7B7),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            if (parentLinkedCount > 0) {
                                val hasOutdated = !isPreviewBuild && outdatedParentVersionCount > 0
                                val allUpToDate = !isPreviewBuild && recordedParentVersionCount == parentLinkedCount && outdatedParentVersionCount == 0
                                val bannerText = when {
                                    isPreviewBuild && recordedParentVersionCount > 0 ->
                                        "Veli Sürüm Takibi: $recordedParentVersionCount/$parentLinkedCount veli sürüm bildirdi"
                                    isPreviewBuild ->
                                        "Veli Sürüm Takibi Aktif • Yeni sürüm yüklendikçe rozetler görünür"
                                    recordedParentVersionCount == 0 ->
                                        "Veli Sürüm Takibi Aktif • $parentLinkedCount veli henüz yeni sürümle giriş yapmadı"
                                    allUpToDate ->
                                        "✓ $upToDateParentVersionCount/$parentLinkedCount veli güncel sürümde (v${BuildConfig.VERSION_NAME})"
                                    else -> buildList {
                                        if (upToDateParentVersionCount > 0) add("$upToDateParentVersionCount güncel")
                                        if (outdatedParentVersionCount > 0) add("$outdatedParentVersionCount eski sürüm")
                                        if (unreportedParentVersionCount > 0) add("$unreportedParentVersionCount bekleniyor")
                                    }.joinToString(" • ", prefix = "Veli Sürümü: ")
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = when {
                                        hasOutdated -> Color(0x33F59E0B)
                                        allUpToDate -> Color(0x2810B981)
                                        else -> Color.White.copy(alpha = 0.12f)
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        when {
                                            hasOutdated -> Color(0x66FBBF24)
                                            allUpToDate -> Color(0x556EE7B7)
                                            else -> Color.White.copy(alpha = 0.20f)
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("parent_app_version_summary_banner")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = bannerText,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = when {
                                                hasOutdated -> Color(0xFFFDE68A)
                                                allUpToDate -> Color(0xFFA7F3D0)
                                                else -> Color.White.copy(alpha = 0.92f)
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            // 2 Açılır Aksiyon Sekmesi (48dp)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val isClassActive = activeTopTab == ClassListTopTab.CLASS_SUMMARY
                                val isRegActive = activeTopTab == ClassListTopTab.STUDENT_REGISTRATION

                                Surface(
                                    onClick = {
                                        activeTopTab = if (isClassActive) ClassListTopTab.NONE else ClassListTopTab.CLASS_SUMMARY
                                    },
                                    shape = RoundedCornerShape(13.dp),
                                    color = if (isClassActive) Color.White else Color.White.copy(alpha = 0.14f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isClassActive) Color.White else Color.White.copy(alpha = 0.24f)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("tab_class_summary")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.PictureAsPdf,
                                                contentDescription = null,
                                                tint = if (isClassActive) BirizNavyPrimary else Color(0xFF7CEEF5),
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Kupon & PDF",
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (isClassActive) BirizNavyPrimary else Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Icon(
                                            imageVector = if (isClassActive) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = if (isClassActive) "Kapat" else "Aç",
                                            tint = if (isClassActive) BirizNavyPrimary else Color.White.copy(alpha = 0.85f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                Surface(
                                    onClick = {
                                        activeTopTab = if (isRegActive) ClassListTopTab.NONE else ClassListTopTab.STUDENT_REGISTRATION
                                    },
                                    shape = RoundedCornerShape(13.dp),
                                    color = if (isRegActive) Color.White else BirizTurquoise,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("tab_student_registration")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.PersonAdd,
                                                contentDescription = null,
                                                tint = BirizNavyDark,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Öğrenci Ekle",
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = BirizNavyDark,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Icon(
                                            imageVector = if (isRegActive) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = if (isRegActive) "Kapat" else "Aç",
                                            tint = BirizNavyDark,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // AÇILIR PANEL 1: KUPON & BELGE KISAYOLLARI
                AnimatedVisibility(visible = activeTopTab == ClassListTopTab.CLASS_SUMMARY) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (isDarkTheme) BirizDarkCardGlass else Color.White,
                        border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CommGradientActionButton(
                                text = "Veli Katılım Kuponları (PDF)",
                                icon = Icons.Default.ContentCut,
                                gradient = CommDesignTokens.amberGradient(isDarkTheme),
                                onClick = {
                                    if (students.isEmpty()) {
                                        Toast.makeText(context, "Kupon oluşturmak için listeye en az 1 öğrenci eklemelisiniz.", Toast.LENGTH_SHORT).show()
                                        return@CommGradientActionButton
                                    }
                                    val cardsUri = ExcelPdfHelper.exportParentInviteCardsPdf(context, classRoom, students)
                                    ExcelPdfHelper.shareFile(
                                        context = context,
                                        uri = cardsUri,
                                        mimeType = "application/pdf",
                                        chooserTitle = "Veli Katılım Kartlarını (PDF) Aç / Yazdır / Paylaş"
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("btn_export_invite_cards_pdf")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        if (students.isEmpty()) {
                                            Toast.makeText(context, "Karne oluşturmak için listeye en az 1 öğrenci eklemelisiniz.", Toast.LENGTH_SHORT).show()
                                            return@OutlinedButton
                                        }
                                        try {
                                            val reportUri = StudentReportCardPdfHelper.exportClassReportCardsPdf(context, classRoom, students)
                                            ExcelPdfHelper.shareFile(
                                                context = context,
                                                uri = reportUri,
                                                mimeType = "application/pdf",
                                                chooserTitle = "Öğrenci Gelişim Karneleri (PDF)"
                                            )
                                        } catch (e: Exception) {
                                            Toast.makeText(context, "Karne PDF hatası: ${e.message}", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    shape = RoundedCornerShape(13.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PictureAsPdf,
                                        contentDescription = null,
                                        tint = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "Karneler PDF",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDarkTheme) Color.White else BirizNavyPrimary,
                                        maxLines = 1
                                    )
                                }

                                OutlinedButton(
                                    onClick = { showParentQrDialog = true },
                                    shape = RoundedCornerShape(13.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.QrCode2,
                                        contentDescription = null,
                                        tint = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "İndirme QR",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDarkTheme) Color.White else BirizNavyPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // AÇILIR PANEL 2: ÖĞRENCİ KAYIT PANELİ
                AnimatedVisibility(visible = activeTopTab == ClassListTopTab.STUDENT_REGISTRATION) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (isDarkTheme) Color(0xFF0C1F38) else Color.White,
                        border = BorderStroke(
                            1.4.dp,
                            if (isDarkTheme) BirizTurquoise.copy(alpha = 0.55f) else BirizTurquoise.copy(alpha = 0.45f)
                        ),
                        shadowElevation = if (isDarkTheme) 0.dp else 4.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("student_entry_panel")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Segmented Controller (48dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isDarkTheme) Color(0x50061224) else Color(0xFFF1F5F9))
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                val singleSelected = entryMode == StudentEntryMode.SINGLE_ENTRY
                                Surface(
                                    onClick = {
                                        entryMode = StudentEntryMode.SINGLE_ENTRY
                                        formError = null
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (singleSelected) {
                                        if (isDarkTheme) BirizNavyDark else Color.White
                                    } else Color.Transparent,
                                    shadowElevation = if (singleSelected) 2.dp else 0.dp,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("tab_single_student_entry")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = null,
                                            tint = if (singleSelected) {
                                                if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                                            } else if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = "Tek Öğrenci",
                                            fontSize = 12.sp,
                                            fontWeight = if (singleSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                            color = if (singleSelected) {
                                                if (isDarkTheme) Color.White else BirizNavyPrimary
                                            } else if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
                                        )
                                    }
                                }

                                val batchSelected = entryMode == StudentEntryMode.BATCH_EXCEL
                                Surface(
                                    onClick = {
                                        entryMode = StudentEntryMode.BATCH_EXCEL
                                        formError = null
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (batchSelected) {
                                        if (isDarkTheme) BirizNavyDark else Color.White
                                    } else Color.Transparent,
                                    shadowElevation = if (batchSelected) 2.dp else 0.dp,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("tab_batch_excel_entry")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.TableChart,
                                            contentDescription = null,
                                            tint = if (batchSelected) {
                                                if (isDarkTheme) BirizAmber else BirizNavyPrimary
                                            } else if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = "Excel Aktar",
                                            fontSize = 12.sp,
                                            fontWeight = if (batchSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                            color = if (batchSelected) {
                                                if (isDarkTheme) Color.White else BirizNavyPrimary
                                            } else if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
                                        )
                                    }
                                }
                            }

                            if (entryMode == StudentEntryMode.SINGLE_ENTRY) {
                                val uppercaseFirstName = TurkishTextHelper.toTurkishUpperCase(inputFirstName)
                                val uppercaseLastName = TurkishTextHelper.toTurkishUpperCase(inputLastName)

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    GenderSegmentToggle(
                                        selectedGender = inputGender,
                                        onSelect = { inputGender = it },
                                        isDarkTheme = isDarkTheme,
                                        kizTestTag = "gender_select_kiz",
                                        erkekTestTag = "gender_select_erkek",
                                        modifier = Modifier
                                            .weight(1.1f)
                                            .fillMaxHeight()
                                    )

                                    BirizCompactInputField(
                                        value = inputStudentNo,
                                        onValueChange = {
                                            if (it.all { c -> c.isDigit() } && it.length <= 6) {
                                                inputStudentNo = it
                                                formError = null
                                            }
                                        },
                                        placeholder = "Okul No",
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        isDarkTheme = isDarkTheme,
                                        testTag = "input_student_no",
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    BirizCompactInputField(
                                        value = uppercaseFirstName,
                                        onValueChange = {
                                            inputFirstName = it
                                            formError = null
                                        },
                                        placeholder = "Öğrenci Adı",
                                        isDarkTheme = isDarkTheme,
                                        testTag = "input_student_first_name",
                                        modifier = Modifier.weight(1f)
                                    )

                                    BirizCompactInputField(
                                        value = uppercaseLastName,
                                        onValueChange = {
                                            inputLastName = it
                                            formError = null
                                        },
                                        placeholder = "Soyadı",
                                        isDarkTheme = isDarkTheme,
                                        testTag = "input_student_last_name",
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                if (formError != null) {
                                    Text(
                                        text = formError ?: "",
                                        color = BirizError,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                CommGradientActionButton(
                                    text = "Öğrenciyi Listeye Ekle",
                                    icon = Icons.Default.Add,
                                    gradient = CommDesignTokens.emeraldGradient(isDarkTheme),
                                    onClick = {
                                        val no = inputStudentNo.toIntOrNull()
                                        if (no == null || no <= 0) {
                                            formError = "Lütfen geçerli ve sayısal bir Okul No giriniz."
                                            return@CommGradientActionButton
                                        }
                                        if (uppercaseFirstName.trim().length < 2) {
                                            formError = "Lütfen öğrencinin Adını giriniz."
                                            return@CommGradientActionButton
                                        }
                                        if (uppercaseLastName.trim().length < 2) {
                                            formError = "Lütfen öğrencinin Soyadını giriniz."
                                            return@CommGradientActionButton
                                        }
                                        val fullStudentName = "${uppercaseFirstName.trim()} ${uppercaseLastName.trim()}"
                                        if (students.any { it.studentNumber == no.toString() }) {
                                            formError = "$no numaralı öğrenci sınıf listesinde zaten kayıtlıdır!"
                                            return@CommGradientActionButton
                                        }

                                        onAddStudent(no, fullStudentName, inputGender)
                                        inputStudentNo = ""
                                        inputFirstName = ""
                                        inputLastName = ""
                                        formError = null
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("btn_submit_student")
                                )
                            } else {
                                // TOPLU EXCEL AKTARIMI
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .border(
                                            BorderStroke(1.2.dp, BirizAmber.copy(alpha = 0.5f)),
                                            RoundedCornerShape(16.dp)
                                        )
                                        .background(if (isDarkTheme) Color(0x25E67E22) else Color(0xFFFFFBEB))
                                        .padding(14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "No • Adı • Soyadı • Cinsiyet",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDarkTheme) Color(0xFFFBBF24) else Color(0xFFB45309)
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                val templateUri = ExcelPdfHelper.createSampleTemplateFile(context)
                                                ExcelPdfHelper.shareFile(
                                                    context = context,
                                                    uri = templateUri,
                                                    mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                                    chooserTitle = "Örnek Excel Şablonunu Kaydet / Paylaş"
                                                )
                                                Toast.makeText(context, "Örnek Excel şablonu (.xlsx) hazırlandı.", Toast.LENGTH_SHORT).show()
                                            },
                                            shape = RoundedCornerShape(13.dp),
                                            border = BorderStroke(1.2.dp, BirizAmber),
                                            contentPadding = PaddingValues(horizontal = 8.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("btn_download_template")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.FileDownload,
                                                contentDescription = null,
                                                tint = BirizAmber,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Şablon (.xlsx)",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = BirizAmber,
                                                maxLines = 1
                                            )
                                        }

                                        CommGradientActionButton(
                                            text = "Liste Yükle",
                                            icon = Icons.Default.FileUpload,
                                            gradient = CommDesignTokens.amberGradient(isDarkTheme),
                                            onClick = { filePickerLauncher.launch("*/*") },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("btn_pick_excel_file")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // --- 2. AKILLI SIRALAMA & FİLTRELEME PİLLERİ (48dp) ---
        if (students.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ClassFilterPill(
                        label = "Numara",
                        selected = activeFilter == StudentSortFilter.BY_NUMBER,
                        accentColor = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                        isDarkTheme = isDarkTheme,
                        onClick = { activeFilter = StudentSortFilter.BY_NUMBER },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("filter_chip_number")
                    )

                    ClassFilterPill(
                        label = "A–Z",
                        selected = activeFilter == StudentSortFilter.ALPHABETICAL,
                        accentColor = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                        isDarkTheme = isDarkTheme,
                        onClick = { activeFilter = StudentSortFilter.ALPHABETICAL },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("filter_chip_alpha")
                    )

                    ClassFilterPill(
                        label = "Bekleyen ($unlinkedCount)",
                        selected = activeFilter == StudentSortFilter.UNLINKED_ONLY,
                        accentColor = BirizAmber,
                        isDarkTheme = isDarkTheme,
                        onClick = { activeFilter = StudentSortFilter.UNLINKED_ONLY },
                        modifier = Modifier
                            .weight(1.35f)
                            .testTag("filter_chip_unlinked")
                    )
                }
            }
        }

        // --- 3. ÖĞRENCİ LİSTESİ KARTLARI ---
        if (students.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = if (isDarkTheme) BirizDarkCardGlass else Color.White,
                    border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp, horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = BirizAmber.copy(alpha = 0.16f),
                            border = BorderStroke(1.5.dp, BirizAmber),
                            modifier = Modifier.size(56.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Group,
                                    contentDescription = null,
                                    tint = BirizAmber,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }

                        Text(
                            text = "Henüz Öğrenci Eklenmedi",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp,
                            color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                        )

                        CommGradientActionButton(
                            text = "İlk Öğrenciyi Ekle",
                            icon = Icons.Default.PersonAdd,
                            gradient = CommDesignTokens.heroGradient(isDarkTheme),
                            onClick = { activeTopTab = ClassListTopTab.STUDENT_REGISTRATION }
                        )
                    }
                }
            }
        } else if (displayedStudents.isEmpty() && activeFilter == StudentSortFilter.UNLINKED_ONLY) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (isDarkTheme) Color(0x2510B981) else Color(0xFFDCFCE7),
                    border = BorderStroke(1.2.dp, Color(0xFF10B981)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .testTag("all_parents_linked_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = Color(0xFF10B981),
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "Tüm Veliler Bağlandı",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkTheme) Color.White else Color(0xFF14532D)
                        )
                    }
                }
            }
        } else {
            itemsIndexed(displayedStudents, key = { _, stu -> stu.id }) { index, student ->
                StudentRowItem(
                    student = student,
                    index = index,
                    isDark = isDarkTheme,
                    onClick = { selectedStudentForDetail = student }
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(84.dp))
        }
    }

    // --- 1. ÖĞRENCİ DETAY PENCERESİ ---
    selectedStudentForDetail?.let { currentModalStudent ->
        val student = students.find { it.id == currentModalStudent.id } ?: currentModalStudent
        StudentDetailDialog(
            student = student,
            classRoom = classRoom,
            isDarkTheme = isDarkTheme,
            onDismiss = { selectedStudentForDetail = null },
            onEdit = {
                editingStudent = student
                selectedStudentForDetail = null
            },
            onDelete = {
                studentToDelete = student
                selectedStudentForDetail = null
            },
            onCopyCode = {
                val inviteMessage = buildString {
                    appendLine("Sayın Velimiz,")
                    appendLine()
                    appendLine("BİRİZ İlkokul Dijital Sınıf ve Veli Yönetim Sistemi üzerinden öğrencimiz ${student.fullName} (${classRoom.gradeLevel}/${classRoom.section} Sınıfı - ${classRoom.schoolName}) için veli katılım kodunuz:")
                    appendLine()
                    appendLine("🔑 Veli Katılım Kodu: ${student.parentInviteCode}")
                    appendLine()
                    appendLine("BİRİZ uygulamasını indirip bu kod ile giriş yaparak öğrencimizin ders programı, oturma planı ve sınıf duyurularını anlık takip edebilirsiniz.")
                    appendLine("📲 Uygulama İndirme Linki: https://github.com/CHNZL/biriz/releases/latest/download/Biriz.apk")
                }
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("Veli Katılım Kodu", inviteMessage))
                Toast.makeText(context, "${student.fullName} için Veli Kodu ve davet mesajı kopyalandı! 📋 Paylaşılıyor...", Toast.LENGTH_SHORT).show()

                try {
                    val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(android.content.Intent.EXTRA_SUBJECT, "${student.fullName} - BİRİZ Veli Katılım Kodu")
                        putExtra(android.content.Intent.EXTRA_TEXT, inviteMessage)
                    }
                    val chooser = android.content.Intent.createChooser(shareIntent, "${student.fullName} Veli Katılım Kodunu Paylaş")
                    context.startActivity(chooser)
                } catch (_: Exception) {}
            },
            onTogglePriority = {
                onTogglePriority?.invoke(student.id)
                selectedStudentForDetail = student.copy(isPriority = !student.isPriority)
            },
            onSimulateOrUpdateParent = { name, email ->
                val nowTime = java.text.SimpleDateFormat("dd MMMM yyyy, HH:mm", java.util.Locale("tr")).format(java.util.Date())
                onUpdateParentInfo?.invoke(student.id, name, email, nowTime, nowTime)
                selectedStudentForDetail = student.copy(
                    parentName = name,
                    parentEmail = email,
                    parentLinkedAt = nowTime,
                    parentLastLoginAt = nowTime,
                    parentIsOnline = true,
                    parentLastActiveMillis = System.currentTimeMillis()
                )
                Toast.makeText(context, "$name sisteme başarıyla bağlandı.", Toast.LENGTH_SHORT).show()
            },
            onDisconnectParent = {
                onUpdateParentInfo?.invoke(student.id, null, null, null, null)
                selectedStudentForDetail = student.copy(
                    parentName = null,
                    parentEmail = null,
                    parentLinkedAt = null,
                    parentLastLoginAt = null,
                    parentIsOnline = false,
                    parentLastActiveMillis = null,
                    linkedParents = emptyList()
                )
                Toast.makeText(context, "${student.fullName} veli bağlantısı kaldırıldı.", Toast.LENGTH_SHORT).show()
            },
            onSaveParentPhone = if (onUpdateParentPhone != null) {
                { targetEmail, rawPhone, relationship ->
                    onUpdateParentPhone(student.id, targetEmail, rawPhone, relationship)
                }
            } else null
        )
    }

    if (showBatchWhatsAppQueue) {
        val queueItems = remember(displayedStudents, classRoom) {
            displayedStudents.map { student ->
                val contacts = DirectWhatsAppHelper.resolveParentContacts(student)
                val emailContacts = DirectWhatsAppHelper.resolveParentEmailContacts(student)
                val firstParentName = contacts.firstOrNull()?.name
                    ?: emailContacts.firstOrNull()?.name
                    ?: "Sayın Velimiz"
                BatchWhatsAppQueueItem(
                    id = student.id,
                    studentId = student.id,
                    studentNumber = student.studentNumber,
                    studentName = student.fullName,
                    subtitle = if (student.isParentLinked) "Veli Bağlı" else "Katılım Kodu: ${student.parentInviteCode}",
                    contacts = contacts,
                    emailContacts = emailContacts,
                    emailSubject = "${student.fullName} — ${classRoom.gradeLevel}/${classRoom.section} Gelişim Karnesi",
                    defaultTextMessage = "Sayın $firstParentName, ${student.fullName} (${classRoom.gradeLevel}/${classRoom.section}) hakkında bilgilendirme yapmak istedim.",
                    pdfCaption = "Sayın Velimiz, ${student.fullName} gelişim karnesi ektedir.",
                    studentRef = student
                )
            }
        }
        BatchWhatsAppQueueDialog(
            title = "Sıralı Veli Gönderimi",
            subtitle = "${classRoom.gradeLevel}/${classRoom.section} • WhatsApp & Gmail (0 Kota)",
            classRoom = classRoom,
            items = queueItems,
            isDarkTheme = isDarkTheme,
            pdfActionLabel = "WA Karne",
            gmailActionLabel = "Gmail PDF",
            textActionLabel = "WA Mesaj",
            supportsPdf = true,
            allowCustomMessageTemplate = true,
            onGeneratePdfUri = { item ->
                val targetStudent = students.find { it.id == item.studentId }
                    ?: item.studentRef
                    ?: error("Öğrenci bulunamadı")
                StudentReportCardPdfHelper.exportStudentReportCardPdf(
                    context = context,
                    classRoom = classRoom,
                    student = targetStudent
                )
            },
            onSaveParentPhone = onUpdateParentPhone,
            onDismiss = { showBatchWhatsAppQueue = false }
        )
    }

    // --- 2. SİLME ONAY DİYALOĞU ---
    studentToDelete?.let { student ->
        DeleteStudentConfirmDialog(
            student = student,
            isDarkTheme = isDarkTheme,
            onDismiss = { studentToDelete = null },
            onConfirm = {
                onDeleteStudent(student)
                studentToDelete = null
                Toast.makeText(context, "${student.fullName} listeden silindi.", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // --- 3. ÖĞRENCİ DÜZENLEME DİYALOĞU ---
    editingStudent?.let { student ->
        EditStudentDialog(
            student = student,
            isDarkTheme = isDarkTheme,
            onDismiss = { editingStudent = null },
            onConfirm = { newNo, newName, newGender ->
                onEditStudent(student.id, newNo, newName, newGender)
                editingStudent = null
                Toast.makeText(context, "Öğrenci bilgileri güncellendi.", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // --- 4. VELİ UYGULAMA İNDİRME KAREKODU DİYALOĞU ---
    if (showParentQrDialog) {
        ParentDownloadQrDialog(
            isDarkTheme = isDarkTheme,
            onDismiss = { showParentQrDialog = false },
            onPrintParentCards = {
                if (students.isNotEmpty()) {
                    try {
                        val cardsUri = ExcelPdfHelper.exportParentInviteCardsPdf(context, classRoom, students)
                        ExcelPdfHelper.shareFile(
                            context = context,
                            uri = cardsUri,
                            mimeType = "application/pdf",
                            chooserTitle = "Veli Katılım Kartlarını (PDF) Aç / Yazdır / Paylaş"
                        )
                    } catch (e: Exception) {
                        Toast.makeText(context, "Hata: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    Toast.makeText(context, "Kupon oluşturmak için listeye en az 1 öğrenci eklemelisiniz.", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }
}

@Composable
private fun ClassHeroKpiCell(
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            fontSize = 17.sp,
            fontWeight = FontWeight.Black,
            color = accent,
            maxLines = 1
        )
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White.copy(alpha = 0.82f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ClassFilterPill(
    label: String,
    selected: Boolean,
    accentColor: Color,
    isDarkTheme: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(13.dp),
        color = when {
            selected -> accentColor
            else -> if (isDarkTheme) BirizDarkCardGlass else Color.White
        },
        border = BorderStroke(
            1.dp,
            if (selected) Color.Transparent else if (isDarkTheme) BirizDarkCardBorder else BirizBorder
        ),
        shadowElevation = if (selected && !isDarkTheme) 2.dp else 0.dp,
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
        ) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = if (selected) {
                    if (isDarkTheme && accentColor == BirizTurquoise) BirizNavyDark else Color.White
                } else {
                    if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Modern Sol Şeritli Öğrenci Kartı (48dp+ Dokunma Hedefi)
 */
@Composable
fun StudentRowItem(
    student: Student,
    index: Int,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val isKiz = student.gender.equals("Kız", ignoreCase = true)
    val genderAccent = if (isKiz) Color(0xFFEC4899) else Color(0xFF0284C7)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(15.dp),
        color = if (isDark) BirizDarkCardGlass else Color.White,
        border = BorderStroke(
            1.dp,
            if (student.isParentLinked) {
                Color(0xFF10B981).copy(alpha = if (isDark) 0.35f else 0.28f)
            } else {
                if (isDark) BirizDarkCardBorder else Color(0xFFE2E8F0)
            }
        ),
        shadowElevation = if (isDark) 0.dp else 1.5.dp,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .testTag("student_card_${student.studentNumber}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 4dp Sol Cinsiyet/Kimlik Şeridi
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(genderAccent)
            )

            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 11.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = if (isKiz) {
                            if (isDark) Color(0x30EC4899) else Color(0xFFFCE7F3)
                        } else {
                            if (isDark) Color(0x300284C7) else Color(0xFFE0F2FE)
                        }
                    ) {
                        Text(
                            text = student.studentNumber,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isKiz) {
                                if (isDark) Color(0xFFF472B6) else Color(0xFFBE185D)
                            } else {
                                if (isDark) Color(0xFF38BDF8) else Color(0xFF0369A1)
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = student.fullName,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDark) Color.White else BirizNavyPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (student.isParentLinked || student.isPriority) {
                            Spacer(modifier = Modifier.height(3.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (student.isParentLinked) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (isDark) Color(0x2810B981) else Color(0xFFDCFCE7)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(5.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFF10B981))
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Veli Bağlı",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isDark) Color(0xFF6EE7B7) else Color(0xFF15803D)
                                            )
                                        }
                                    }
                                    val parentVer = student.resolvedParentAppVersion()
                                    if (parentVer != null) {
                                        val isPreview = AppUpdateManager.isPreviewBuild()
                                        val isUpToDate = !isPreview && parentVer.second >= BuildConfig.VERSION_CODE
                                        val isOutdated = !isPreview && parentVer.second < BuildConfig.VERSION_CODE
                                        val pillBg = when {
                                            isUpToDate -> if (isDark) Color(0x2814B8A6) else Color(0xFFCCFBF1)
                                            isOutdated -> if (isDark) Color(0x33F59E0B) else Color(0xFFFEF3C7)
                                            else -> if (isDark) Color(0x2294A3B8) else Color(0xFFF1F5F9)
                                        }
                                        val pillFg = when {
                                            isUpToDate -> if (isDark) Color(0xFF5EEAD4) else Color(0xFF0F766E)
                                            isOutdated -> if (isDark) BirizAmber else Color(0xFFB45309)
                                            else -> if (isDark) Color(0xFFCBD5E1) else Color(0xFF475569)
                                        }
                                        val pillLabel = when {
                                            isUpToDate -> "✓ v${parentVer.first}"
                                            isOutdated -> "⬆ v${parentVer.first}"
                                            else -> "v${parentVer.first}"
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = pillBg,
                                            modifier = Modifier.testTag("student_parent_version_badge_${student.id}")
                                        ) {
                                            Text(
                                                text = pillLabel,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = pillFg,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                if (student.isPriority) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (isDark) Color(0x30F59E0B) else Color(0xFFFEF3C7)
                                    ) {
                                        Text(
                                            text = "👓 Ön Sıra",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isDark) BirizAmber else Color(0xFFB45309),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isKiz) "♀" else "♂",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = genderAccent
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Öğrenci Detayı",
                        tint = if (isDark) BirizDarkTextMuted else BirizTextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/**
 * Uyumluluk için korunan Bento Öğrenci Kartı
 */
@Composable
fun StudentBentoCardItem(
    student: Student,
    isDark: Boolean,
    onClick: () -> Unit
) {
    StudentRowItem(
        student = student,
        index = 0,
        isDark = isDark,
        onClick = onClick
    )
}
