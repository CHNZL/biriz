package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ActiveAssignment
import com.example.data.model.Book
import com.example.data.model.ClassRoom
import com.example.data.model.ReadingRecord
import com.example.data.model.Student
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizBorder
import com.example.ui.theme.BirizDarkCardBorder
import com.example.ui.theme.BirizDarkTextPrimary
import com.example.ui.theme.BirizDarkTextSecondary
import com.example.ui.theme.BirizError
import com.example.ui.theme.BirizGold
import com.example.ui.theme.BirizNavyDark
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizSuccess
import com.example.ui.theme.BirizTextPrimary
import com.example.ui.theme.BirizTextSecondary
import com.example.ui.theme.BirizTurquoise
import com.example.util.ExcelPdfHelper
import com.example.util.LibraryPdfReportsHelper
import com.example.util.LibraryPersistenceHelper
import com.example.util.LibraryRequestPersistenceHelper
import com.example.util.OverdueBookReminderHelper
import com.example.util.TurkishTextHelper
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val libraryStudentNumberComparator = compareBy<Student>(
    { it.studentNumber.trim().toIntOrNull() ?: Int.MAX_VALUE },
    { it.studentNumber.trim() },
    { it.fullName.lowercase(Locale("tr")) }
)

private fun libraryDateDiffDays(startDate: Long, endDate: Long): Int {
    val diffMs = endDate - startDate
    return ((diffMs / (1000 * 60 * 60 * 24)).toInt()).coerceAtLeast(1)
}

private fun libraryFormatDate(timestamp: Long?): String {
    if (timestamp == null || timestamp <= 0L) return "-"
    return SimpleDateFormat("dd.MM.yyyy", Locale("tr")).format(Date(timestamp))
}

@Composable
private fun LibraryStudioModalShell(
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    maxWidthFraction: Float = 0.94f,
    maxHeightFraction: Float = 0.90f,
    content: @Composable () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            val maxW = (maxWidth * maxWidthFraction).coerceAtMost(560.dp)
            val maxH = maxHeight * maxHeightFraction
            Surface(
                modifier = Modifier
                    .widthIn(max = maxW)
                    .fillMaxWidth()
                    .heightIn(max = maxH),
                shape = RoundedCornerShape(24.dp),
                color = CommDesignTokens.dialogSurface(isDarkTheme),
                border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                shadowElevation = 12.dp
            ) {
                content()
            }
        }
    }
}

// -------------------------------------------------------------
// BİLEŞEN: TARİH SEÇİCİ (BUGÜN / DÜN / TAKVİM — 48.dp ERİŞİLEBİLİR)
// -------------------------------------------------------------
@Composable
internal fun BirizDatePickerField(
    label: String,
    dateStr: String,
    onDateChange: (String) -> Unit,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
    minDateMs: Long? = null,
    maxDateMs: Long? = null
) {
    val context = LocalContext.current
    val todayStartMs = remember {
        LibraryRequestPersistenceHelper.normalizeCalendarDayStart(System.currentTimeMillis())
    }
    val todayStr = remember(todayStartMs) { SimpleDateFormat("dd.MM.yyyy", Locale("tr")).format(Date(todayStartMs)) }
    val yesterdayStartMs = remember(todayStartMs) {
        val cal = Calendar.getInstance().apply {
            timeInMillis = todayStartMs
            add(Calendar.DAY_OF_MONTH, -1)
        }
        LibraryRequestPersistenceHelper.normalizeCalendarDayStart(cal.timeInMillis)
    }
    val yesterdayStr = remember(yesterdayStartMs) {
        SimpleDateFormat("dd.MM.yyyy", Locale("tr")).format(Date(yesterdayStartMs))
    }

    val normalizedMinStartMs = remember(minDateMs) {
        minDateMs?.takeIf { it > 0L }?.let { LibraryRequestPersistenceHelper.normalizeCalendarDayStart(it) }
    }
    val normalizedMaxStartMs = remember(maxDateMs) {
        maxDateMs?.takeIf { it > 0L }?.let { LibraryRequestPersistenceHelper.normalizeCalendarDayStart(it) }
    }
    val normalizedMaxEndMs = remember(maxDateMs) {
        maxDateMs?.takeIf { it > 0L }?.let { LibraryRequestPersistenceHelper.normalizeCalendarDayEnd(it) }
    }
    val effectiveMinStartMs = remember(normalizedMinStartMs, normalizedMaxStartMs) {
        if (normalizedMinStartMs != null && normalizedMaxStartMs != null && normalizedMinStartMs > normalizedMaxStartMs) {
            normalizedMaxStartMs
        } else {
            normalizedMinStartMs
        }
    }

    val isTodayAllowed = (effectiveMinStartMs == null || todayStartMs >= effectiveMinStartMs) &&
        (normalizedMaxStartMs == null || todayStartMs <= normalizedMaxStartMs)
    val isYesterdayAllowed = (effectiveMinStartMs == null || yesterdayStartMs >= effectiveMinStartMs) &&
        (normalizedMaxStartMs == null || yesterdayStartMs <= normalizedMaxStartMs)

    val openCalendar = {
        val cal = Calendar.getInstance()
        try {
            val parsed = SimpleDateFormat("dd.MM.yyyy", Locale("tr")).apply { isLenient = false }.parse(dateStr)
            if (parsed != null) cal.time = parsed
        } catch (_: Exception) {}
        if (effectiveMinStartMs != null && cal.timeInMillis < effectiveMinStartMs) {
            cal.timeInMillis = effectiveMinStartMs
        }
        if (normalizedMaxEndMs != null && cal.timeInMillis > normalizedMaxEndMs) {
            cal.timeInMillis = normalizedMaxEndMs
        }
        val dialog = android.app.DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                val selectedCal = Calendar.getInstance()
                selectedCal.set(year, month, dayOfMonth)
                onDateChange(SimpleDateFormat("dd.MM.yyyy", Locale("tr")).format(selectedCal.time))
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        )
        effectiveMinStartMs?.let { dialog.datePicker.minDate = it }
        normalizedMaxEndMs?.let { dialog.datePicker.maxDate = it }
        dialog.show()
    }

    val accent = if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanTeal

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
            value = dateStr,
            onValueChange = onDateChange,
            label = { Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
            trailingIcon = {
                IconButton(onClick = openCalendar) {
                    Icon(
                        imageVector = Icons.Default.CalendarToday,
                        contentDescription = "Takvimden Seç",
                        tint = accent,
                        modifier = Modifier.size(19.dp)
                    )
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accent,
                unfocusedBorderColor = CommDesignTokens.cardBorder(isDarkTheme),
                focusedLabelColor = accent
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val isToday = dateStr == todayStr
            val isYesterday = dateStr == yesterdayStr

            if (isTodayAllowed) {
                CommFilterPill(
                    label = "Bugün",
                    selected = isToday,
                    isDark = isDarkTheme,
                    accentColor = accent,
                    onClick = { onDateChange(todayStr) },
                    modifier = Modifier.weight(1f)
                )
            }
            if (isYesterdayAllowed) {
                CommFilterPill(
                    label = "Dün",
                    selected = isYesterday,
                    isDark = isDarkTheme,
                    accentColor = accent,
                    onClick = { onDateChange(yesterdayStr) },
                    modifier = Modifier.weight(1f)
                )
            }
            Surface(
                onClick = openCalendar,
                shape = RoundedCornerShape(22.dp),
                color = if (isDarkTheme) Color(0x2806B6D4) else Color(0xFFE0F2FE),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                modifier = Modifier
                    .weight(1.1f)
                    .minimumInteractiveComponentSize()
                    .heightIn(min = 38.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = accent
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Takvim",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = accent,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

// -------------------------------------------------------------
// 0. GECİKEN KİTAPLAR HATIRLATMA DİYALOĞU
// -------------------------------------------------------------
@Composable
internal fun OverdueReminderDialog(
    overdueLoans: List<OverdueBookReminderHelper.OverdueLoanItem>,
    thresholdDays: Int,
    isDarkTheme: Boolean,
    onThresholdChange: (Int) -> Unit,
    onDismiss: () -> Unit,
    onConfirmSend: () -> Unit
) {
    val linkedCount = remember(overdueLoans) {
        overdueLoans.map { it.studentId to it.isParentLinked }.distinctBy { it.first }.count { it.second }
    }
    val uniqueStudents = remember(overdueLoans) { overdueLoans.map { it.studentId }.distinct().size }
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)

    LibraryStudioModalShell(isDarkTheme = isDarkTheme, onDismiss = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth()) {
            CommGradientDialogHeader(
                title = "Geciken Kitaplar",
                subtitle = "$uniqueStudents öğrenci • ${overdueLoans.size} kitap • $linkedCount bağlı veli",
                badgeText = "$thresholdDays+ GÜN",
                icon = Icons.Default.NotificationsActive,
                gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                onDismiss = onDismiss
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Eşik:", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = secondaryText)
                    listOf(7, 14, 21).forEach { daysOpt ->
                        CommFilterPill(
                            label = "$daysOpt gün",
                            selected = thresholdDays == daysOpt,
                            isDark = isDarkTheme,
                            accentColor = CommDesignTokens.Rose,
                            onClick = { onThresholdChange(daysOpt) }
                        )
                    }
                }

                if (overdueLoans.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CommDesignTokens.subtleSurface(isDarkTheme),
                        border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "$thresholdDays günü aşan ödünç kaydı yok.",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = secondaryText,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                } else {
                    overdueLoans.take(14).forEach { loan ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isDarkTheme) Color(0xFF1A1522) else Color(0xFFFFF5F6),
                            border = BorderStroke(1.dp, CommDesignTokens.Rose.copy(alpha = 0.28f)),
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
                                        .background(CommDesignTokens.Rose)
                                )
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = loan.studentName,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = primaryText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = if (loan.isParentLinked) {
                                                    CommDesignTokens.Emerald.copy(alpha = 0.16f)
                                                } else {
                                                    Color(0xFF64748B).copy(alpha = 0.16f)
                                                }
                                            ) {
                                                Text(
                                                    text = if (loan.isParentLinked) "Veli ✓" else "Bağsız",
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (loan.isParentLinked) CommDesignTokens.Emerald else secondaryText,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = TurkishTextHelper.toTurkishTitleCase(loan.bookName),
                                            fontSize = 11.5.sp,
                                            color = secondaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = CommDesignTokens.Rose
                                    ) {
                                        Text(
                                            text = "${loan.daysElapsed} gün",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = CommDesignTokens.cardBorder(isDarkTheme))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(13.dp),
                    border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                    modifier = Modifier
                        .weight(0.85f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Kapat", fontWeight = FontWeight.Bold, color = secondaryText)
                }
                CommGradientActionButton(
                    text = "Bildirim Gönder ($linkedCount)",
                    icon = Icons.Default.NotificationsActive,
                    gradient = CommDesignTokens.primaryActionGradient(isDarkTheme),
                    enabled = overdueLoans.isNotEmpty() && linkedCount > 0,
                    onClick = onConfirmSend,
                    modifier = Modifier
                        .weight(1.4f)
                        .testTag("library_send_overdue_reminders_confirm")
                )
            }
        }
    }
}

// -------------------------------------------------------------
// 1. KİTAP EKLE / DÜZENLE DİYALOĞU
// -------------------------------------------------------------
@Composable
internal fun AddEditBookDialog(
    existingBooks: List<Book>,
    students: List<Student>,
    bookToEdit: Book?,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onSave: (name: String, author: String, pageCount: Int, registrationNo: Int, assignStudentId: String?, assignDate: String?) -> Unit,
    onAssignExistingBook: (existingBook: Book, studentId: String, assignDate: String) -> Unit = { _, _, _ -> }
) {
    var name by remember { mutableStateOf(bookToEdit?.name ?: "") }
    var author by remember { mutableStateOf(bookToEdit?.author ?: "") }
    var pageCountStr by remember { mutableStateOf(if ((bookToEdit?.pageCount ?: 0) > 0) bookToEdit!!.pageCount.toString() else "") }

    val autoRegNo = remember(existingBooks, bookToEdit) {
        bookToEdit?.registrationNo ?: LibraryPersistenceHelper.findNextAvailableRegistrationNo(existingBooks)
    }

    var assignImmediately by remember { mutableStateOf(false) }
    var selectedStudentId by remember { mutableStateOf<String?>(null) }
    val todayDateStr = remember { SimpleDateFormat("dd.MM.yyyy", Locale("tr")).format(Date()) }
    var assignmentDateStr by remember { mutableStateOf(todayDateStr) }

    val matchedExistingBook = remember(name, bookToEdit, existingBooks) {
        if (bookToEdit != null) null
        else LibraryRequestPersistenceHelper.findMatchingLibraryBook(existingBooks, name)
    }

    val isEditDuplicate = remember(name, bookToEdit, existingBooks) {
        if (bookToEdit == null) false else {
            val trimmedUpper = TurkishTextHelper.toTurkishUpperCase(name.trim())
            trimmedUpper.isNotEmpty() && existingBooks.any { b ->
                b.id != bookToEdit.id && TurkishTextHelper.toTurkishUpperCase(b.name.trim()) == trimmedUpper
            }
        }
    }

    LaunchedEffect(matchedExistingBook?.id) {
        if (matchedExistingBook != null) {
            author = matchedExistingBook.author
            pageCountStr = matchedExistingBook.pageCount.toString()
            if (students.isNotEmpty()) {
                assignImmediately = true
            }
            val alreadyReadingIds = matchedExistingBook.activeAssignments.map { it.studentId }.toSet()
            if (selectedStudentId != null && selectedStudentId in alreadyReadingIds) {
                selectedStudentId = null
            }
        }
    }

    val effectivePageCount = matchedExistingBook?.pageCount ?: (pageCountStr.toIntOrNull() ?: 0)
    val isPageValid = effectivePageCount > 0

    val bookSuggestions = remember(name, bookToEdit, existingBooks, matchedExistingBook) {
        val query = name.trim()
        if (bookToEdit != null || query.length < 2) emptyList() else {
            val upperQuery = TurkishTextHelper.toTurkishUpperCase(query)
            existingBooks
                .filter { b ->
                    b.id != matchedExistingBook?.id &&
                        TurkishTextHelper.toTurkishUpperCase(b.name).contains(upperQuery)
                }
                .distinctBy { TurkishTextHelper.toTurkishUpperCase(it.name.trim()) }
                .take(4)
        }
    }

    val alreadyReadingStudentIds = remember(matchedExistingBook) {
        matchedExistingBook?.activeAssignments?.map { it.studentId }?.toSet().orEmpty()
    }

    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)
    val accent = if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanTeal

    LibraryStudioModalShell(isDarkTheme = isDarkTheme, onDismiss = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth()) {
            CommGradientDialogHeader(
                title = when {
                    bookToEdit != null -> "Kitabı Düzenle"
                    matchedExistingBook != null -> "Kayıtlı Kitabı Ödünç Ver"
                    else -> "Yeni Kitap"
                },
                subtitle = when {
                    bookToEdit != null -> "Demirbaş #${bookToEdit.registrationNo}"
                    matchedExistingBook != null -> "Demirbaş #${matchedExistingBook.registrationNo} • Hızlı ödünç"
                    else -> "Otomatik Demirbaş #$autoRegNo"
                },
                badgeText = "#${matchedExistingBook?.registrationNo ?: autoRegNo}",
                icon = if (matchedExistingBook != null) Icons.Default.BookmarkAdd else Icons.Default.MenuBook,
                gradient = if (matchedExistingBook != null) {
                    CommDesignTokens.emeraldGradient(isDarkTheme)
                } else {
                    CommDesignTokens.heroGradient(isDarkTheme)
                },
                onDismiss = onDismiss
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Kitap Adı *", fontWeight = FontWeight.SemiBold) },
                        placeholder = { Text("Örn: Küçük Prens, Momo", fontSize = 12.sp) },
                        leadingIcon = {
                            Icon(Icons.Default.Book, contentDescription = null, tint = accent, modifier = Modifier.size(19.dp))
                        },
                        isError = isEditDuplicate,
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accent,
                            unfocusedBorderColor = CommDesignTokens.cardBorder(isDarkTheme),
                            focusedLabelColor = accent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_edit_book_name_input")
                    )

                    if (isEditDuplicate) {
                        Text(
                            text = "Bu isimde başka bir kitap zaten kayıtlı.",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = BirizError,
                            modifier = Modifier.padding(start = 6.dp)
                        )
                    }

                    if (matchedExistingBook != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isDarkTheme) CommDesignTokens.EmeraldSoftDark else CommDesignTokens.EmeraldSoftLight,
                            border = BorderStroke(1.dp, CommDesignTokens.Emerald.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("existing_book_quick_assign_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.BookmarkAdd,
                                    contentDescription = null,
                                    tint = CommDesignTokens.Emerald,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Kitaplıkta kayıtlı (#${matchedExistingBook.registrationNo}) • Öğrenci seçip hemen ödünç verin.",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isDarkTheme) Color(0xFF6EE7B7) else Color(0xFF065F46),
                                    lineHeight = 15.sp
                                )
                            }
                        }
                    }

                    if (bookSuggestions.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            bookSuggestions.forEach { suggestedBook ->
                                CommFilterPill(
                                    label = "${suggestedBook.name} • ${suggestedBook.pageCount} s.",
                                    selected = false,
                                    isDark = isDarkTheme,
                                    accentColor = CommDesignTokens.Sky,
                                    showLiveDot = true,
                                    onClick = {
                                        name = suggestedBook.name
                                        author = suggestedBook.author
                                        pageCountStr = suggestedBook.pageCount.toString()
                                        if (students.isNotEmpty()) {
                                            assignImmediately = true
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                val isExistingBookLocked = matchedExistingBook != null

                OutlinedTextField(
                    value = if (isExistingBookLocked) matchedExistingBook!!.author else author,
                    onValueChange = { if (!isExistingBookLocked) author = it },
                    readOnly = isExistingBookLocked,
                    label = {
                        Text(
                            text = if (isExistingBookLocked) "Yazar (Kayıtlı)" else "Yazar (İsteğe bağlı)",
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    placeholder = { Text("Örn: Antoine de Saint-Exupéry", fontSize = 12.sp) },
                    leadingIcon = {
                        Icon(Icons.Default.PersonOutline, contentDescription = null, tint = secondaryText, modifier = Modifier.size(19.dp))
                    },
                    trailingIcon = if (isExistingBookLocked) {
                        {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Kayıtlı kitap bilgisi",
                                tint = accent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = CommDesignTokens.cardBorder(isDarkTheme),
                        focusedLabelColor = accent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedTextField(
                        value = if (isExistingBookLocked) matchedExistingBook!!.pageCount.toString() else pageCountStr,
                        onValueChange = { if (!isExistingBookLocked) pageCountStr = it.filter { ch -> ch.isDigit() } },
                        readOnly = isExistingBookLocked,
                        label = {
                            Text(
                                text = if (isExistingBookLocked) "Sayfa Sayısı (Kayıtlı)" else "Sayfa Sayısı *",
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        placeholder = { Text("Örn: 64", fontSize = 12.sp) },
                        leadingIcon = {
                            Icon(Icons.Default.AutoStories, contentDescription = null, tint = BirizAmber, modifier = Modifier.size(19.dp))
                        },
                        trailingIcon = if (isExistingBookLocked) {
                            {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Kayıtlı sayfa sayısı",
                                    tint = accent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else if (isPageValid) {
                            {
                                val stars = LibraryPersistenceHelper.calculateReadingStars(effectivePageCount)
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = BirizGold.copy(alpha = 0.18f),
                                    modifier = Modifier.padding(end = 8.dp)
                                ) {
                                    Text(
                                        text = "+$stars ⭐",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFB45309),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        } else null,
                        isError = !isExistingBookLocked && pageCountStr.isNotBlank() && !isPageValid,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accent,
                            unfocusedBorderColor = CommDesignTokens.cardBorder(isDarkTheme),
                            focusedLabelColor = accent
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (!isPageValid && pageCountStr.isNotBlank()) {
                        Text(
                            text = "Sayfa sayısı 0'dan büyük olmalıdır.",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = BirizError,
                            modifier = Modifier.padding(start = 6.dp)
                        )
                    }
                }

                if (bookToEdit == null && students.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (assignImmediately) {
                            if (isDarkTheme) Color(0x280D9488) else Color(0xFFF0FDFA)
                        } else {
                            CommDesignTokens.subtleSurface(isDarkTheme)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (assignImmediately) accent.copy(alpha = 0.65f) else CommDesignTokens.cardBorder(isDarkTheme)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(11.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { assignImmediately = !assignImmediately },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (assignImmediately) accent else secondaryText.copy(alpha = 0.16f),
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.BookmarkAdd,
                                                contentDescription = null,
                                                tint = if (assignImmediately) Color.White else secondaryText,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Hemen Öğrenciye Ödünç Ver",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = primaryText
                                    )
                                }

                                Switch(
                                    checked = assignImmediately,
                                    onCheckedChange = { assignImmediately = it },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = accent
                                    )
                                )
                            }

                            if (assignImmediately) {
                                Spacer(modifier = Modifier.height(8.dp))
                                HorizontalDivider(color = CommDesignTokens.cardBorder(isDarkTheme).copy(alpha = 0.7f))
                                Spacer(modifier = Modifier.height(8.dp))

                                val selectedStudent = students.firstOrNull { it.id == selectedStudentId }
                                if (selectedStudent != null) {
                                    val isGirl = selectedStudent.gender.equals("KIZ", ignoreCase = true)
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isDarkTheme) Color(0x350D9488) else Color(0xFFCCFBF1),
                                        border = BorderStroke(1.dp, accent),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = if (isGirl) Color(0xFFFCE7F3) else Color(0xFFE0F2FE),
                                                    modifier = Modifier.size(28.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Text(
                                                            text = selectedStudent.studentNumber,
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = if (isGirl) Color(0xFFDB2777) else Color(0xFF0284C7)
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = selectedStudent.fullName,
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = primaryText,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            CommIconActionButton(
                                                icon = Icons.Default.Close,
                                                contentDescription = "Öğrenciyi Değiştir",
                                                onClick = { selectedStudentId = null },
                                                tint = accent,
                                                containerColor = accent.copy(alpha = 0.14f),
                                                visualSize = 32.dp,
                                                iconSize = 16.dp
                                            )
                                        }
                                    }
                                } else {
                                    var studentFilterText by remember { mutableStateOf("") }
                                    OutlinedTextField(
                                        value = studentFilterText,
                                        onValueChange = { studentFilterText = it },
                                        placeholder = { Text("Öğrenci adı veya no...", fontSize = 12.sp) },
                                        leadingIcon = {
                                            Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(17.dp), tint = secondaryText)
                                        },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    val filteredSt = remember(students, studentFilterText) {
                                        students
                                            .filter {
                                                studentFilterText.isBlank() ||
                                                    it.fullName.contains(studentFilterText, ignoreCase = true) ||
                                                    it.studentNumber.trim() == studentFilterText.trim()
                                            }
                                            .sortedWith(libraryStudentNumberComparator)
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))

                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = CommDesignTokens.cardSurface(isDarkTheme),
                                        border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 52.dp, max = 152.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .verticalScroll(rememberScrollState())
                                        ) {
                                            filteredSt.forEachIndexed { stIndex, st ->
                                                val isAlreadyReading = st.id in alreadyReadingStudentIds
                                                val isGirl = st.gender.equals("KIZ", ignoreCase = true)
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .heightIn(min = 48.dp)
                                                        .background(
                                                            if (isAlreadyReading) CommDesignTokens.subtleSurface(isDarkTheme)
                                                            else Color.Transparent
                                                        )
                                                        .clickable(enabled = !isAlreadyReading) {
                                                            selectedStudentId = st.id
                                                        }
                                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        Surface(
                                                            shape = CircleShape,
                                                            color = if (isGirl) Color(0xFFFCE7F3) else Color(0xFFE0F2FE),
                                                            modifier = Modifier.size(26.dp)
                                                        ) {
                                                            Box(contentAlignment = Alignment.Center) {
                                                                Text(
                                                                    text = st.studentNumber,
                                                                    fontSize = 9.5.sp,
                                                                    fontWeight = FontWeight.ExtraBold,
                                                                    color = if (isGirl) Color(0xFFDB2777) else Color(0xFF0284C7)
                                                                )
                                                            }
                                                        }
                                                        Spacer(modifier = Modifier.width(8.dp))
                                                        Text(
                                                            text = st.fullName,
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = if (isAlreadyReading) secondaryText else primaryText,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    Text(
                                                        text = if (isAlreadyReading) "Okuyor" else "Seç",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = if (isAlreadyReading) BirizAmber else accent
                                                    )
                                                }
                                                if (stIndex < filteredSt.size - 1) {
                                                    HorizontalDivider(
                                                        color = CommDesignTokens.cardBorder(isDarkTheme).copy(alpha = 0.5f),
                                                        thickness = 0.6.dp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                BirizDatePickerField(
                                    label = "Veriliş Tarihi",
                                    dateStr = assignmentDateStr,
                                    onDateChange = { assignmentDateStr = it },
                                    isDarkTheme = isDarkTheme
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = CommDesignTokens.cardBorder(isDarkTheme))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(13.dp),
                    border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                    modifier = Modifier
                        .weight(0.85f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Vazgeç", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = secondaryText)
                }

                val canSave = if (matchedExistingBook != null) {
                    selectedStudentId != null && selectedStudentId !in alreadyReadingStudentIds
                } else {
                    name.isNotBlank() && !isEditDuplicate && isPageValid && (!assignImmediately || selectedStudentId != null)
                }

                CommGradientActionButton(
                    text = when {
                        bookToEdit != null -> "Güncelle"
                        matchedExistingBook != null -> "Ödünç Ver"
                        else -> "Kaydet"
                    },
                    icon = if (matchedExistingBook != null) Icons.Default.BookmarkAdd else Icons.Default.Check,
                    gradient = if (matchedExistingBook != null) {
                        CommDesignTokens.emeraldGradient(isDarkTheme)
                    } else {
                        CommDesignTokens.primaryActionGradient(isDarkTheme)
                    },
                    enabled = canSave,
                    onClick = {
                        if (matchedExistingBook != null && selectedStudentId != null) {
                            onAssignExistingBook(matchedExistingBook, selectedStudentId!!, assignmentDateStr)
                        } else {
                            val assignId = if (assignImmediately) selectedStudentId else null
                            val assignDate = if (assignImmediately && assignId != null) assignmentDateStr else null
                            onSave(name.trim(), author.trim(), effectivePageCount, autoRegNo, assignId, assignDate)
                        }
                    },
                    modifier = Modifier
                        .weight(1.45f)
                        .testTag("add_edit_book_confirm_button")
                )
            }
        }
    }
}

// -------------------------------------------------------------
// 2. KİTAP ÖDÜNÇ VER DİYALOĞU
// -------------------------------------------------------------
@Composable
internal fun BorrowBookDialog(
    book: Book,
    students: List<Student>,
    records: List<ReadingRecord> = emptyList(),
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (selectedStudents: List<Student>, date: String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedStudents by remember { mutableStateOf<Set<String>>(emptySet()) }
    val todayDateStr = remember { SimpleDateFormat("dd.MM.yyyy", Locale("tr")).format(Date()) }
    var assignmentDate by remember { mutableStateOf(todayDateStr) }

    val earnedStars = LibraryPersistenceHelper.calculateReadingStars(book.pageCount)
    val previousReadsByStudent = remember(records, book.id, book.name, students) {
        students.associate { st ->
            st.id to LibraryPersistenceHelper.countPreviousReadsForBook(
                records = records,
                studentId = st.id,
                bookId = book.id,
                bookName = book.name
            )
        }
    }
    val selectedRepeatCount = remember(selectedStudents, previousReadsByStudent) {
        selectedStudents.count { (previousReadsByStudent[it] ?: 0) > 0 }
    }

    val filteredStudents = remember(students, searchQuery) {
        val base = if (searchQuery.isBlank()) students else {
            students.filter {
                it.fullName.contains(searchQuery, ignoreCase = true) ||
                    it.studentNumber.trim() == searchQuery.trim()
            }
        }
        base.sortedWith(libraryStudentNumberComparator)
    }

    val borrowSelectableIds = remember(filteredStudents, book.activeAssignments) {
        val notReadingIds = filteredStudents
            .filter { st -> book.activeAssignments.none { it.studentId == st.id } }
            .map { it.id }
            .toSet()
        if (notReadingIds.isNotEmpty()) notReadingIds else filteredStudents.map { it.id }.toSet()
    }
    val allBorrowTargetSelected = borrowSelectableIds.isNotEmpty() &&
        borrowSelectableIds.all { it in selectedStudents }

    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)
    val accent = if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanTeal

    LibraryStudioModalShell(isDarkTheme = isDarkTheme, onDismiss = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth()) {
            CommGradientDialogHeader(
                title = "Kitap Ödünç Ver",
                subtitle = "${TurkishTextHelper.toTurkishTitleCase(book.name)} • ${book.pageCount} s. (+$earnedStars ⭐)",
                badgeText = "#${book.registrationNo}",
                icon = Icons.Default.BookmarkAdd,
                gradient = CommDesignTokens.heroGradient(isDarkTheme),
                onDismiss = onDismiss
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                BirizDatePickerField(
                    label = "Veriliş Tarihi",
                    dateStr = assignmentDate,
                    onDateChange = { assignmentDate = it },
                    isDarkTheme = isDarkTheme
                )

                if (selectedRepeatCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isDarkTheme) CommDesignTokens.AmberSoftDark else CommDesignTokens.AmberSoftLight,
                        border = BorderStroke(1.dp, CommDesignTokens.AmberGold.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("borrow_repeat_read_notice")
                    ) {
                        Text(
                            text = if (selectedRepeatCount == 1 && selectedStudents.size == 1) {
                                "Tekrar okuma • İadede yıldız eklenmez (0 ⭐)."
                            } else {
                                "$selectedRepeatCount öğrenci daha önce okudu (tekrar okumada 0 ⭐)."
                            },
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF9A3412),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Öğrenciler (${selectedStudents.size}/${students.size})",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = primaryText
                    )
                    if (borrowSelectableIds.isNotEmpty()) {
                        CommFilterPill(
                            label = when {
                                allBorrowTargetSelected -> "Seçimi Temizle"
                                searchQuery.isBlank() -> "Tüm Sınıf (${borrowSelectableIds.size})"
                                else -> "Tümünü Seç (${borrowSelectableIds.size})"
                            },
                            selected = allBorrowTargetSelected,
                            isDark = isDarkTheme,
                            accentColor = if (allBorrowTargetSelected) CommDesignTokens.Rose else accent,
                            onClick = {
                                selectedStudents = if (allBorrowTargetSelected) {
                                    selectedStudents - borrowSelectableIds
                                } else {
                                    selectedStudents + borrowSelectableIds
                                }
                            },
                            modifier = Modifier.testTag("btn_borrow_select_all_class")
                        )
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Öğrenci adı veya no ara...", fontSize = 12.sp) },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp), tint = secondaryText)
                    },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Temizle", modifier = Modifier.size(17.dp))
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(min = 120.dp, max = 260.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                    color = CommDesignTokens.subtleSurface(isDarkTheme)
                ) {
                    if (filteredStudents.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Öğrenci bulunamadı", fontSize = 12.sp, color = secondaryText)
                        }
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxWidth()) {
                            items(filteredStudents, key = { it.id }) { st ->
                                val isChecked = st.id in selectedStudents
                                val isAlreadyReading = book.activeAssignments.any { it.studentId == st.id }
                                val previousReadCount = previousReadsByStudent[st.id] ?: 0

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .background(
                                            if (isChecked) accent.copy(alpha = if (isDarkTheme) 0.22f else 0.12f)
                                            else Color.Transparent
                                        )
                                        .clickable {
                                            selectedStudents = if (isChecked) selectedStudents - st.id else selectedStudents + st.id
                                        }
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .background(
                                                color = if (isChecked) accent else Color.Transparent,
                                                shape = RoundedCornerShape(6.dp)
                                            )
                                            .border(
                                                width = 1.5.dp,
                                                color = if (isChecked) accent else CommDesignTokens.mutedText(isDarkTheme),
                                                shape = RoundedCornerShape(6.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isChecked) {
                                            Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(9.dp))

                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (isDarkTheme) Color(0x3564748B) else Color(0xFFE2E8F0),
                                        modifier = Modifier.widthIn(min = 34.dp)
                                    ) {
                                        Text(
                                            text = st.studentNumber,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isChecked) accent else secondaryText,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = st.fullName,
                                            fontSize = 12.5.sp,
                                            fontWeight = if (isChecked) FontWeight.ExtraBold else FontWeight.SemiBold,
                                            color = primaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (previousReadCount > 0) {
                                            Text(
                                                text = "Tekrar (${previousReadCount}x) • 0 ⭐",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (isDarkTheme) Color(0xFFFBBF24) else Color(0xFFB45309)
                                            )
                                        }
                                    }

                                    if (isAlreadyReading) {
                                        Surface(
                                            shape = RoundedCornerShape(7.dp),
                                            color = if (isDarkTheme) CommDesignTokens.AmberSoftDark else Color(0xFFFEF3C7)
                                        ) {
                                            Text(
                                                text = "Okuyor",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFB45309),
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    } else if (previousReadCount > 0) {
                                        Surface(
                                            shape = RoundedCornerShape(7.dp),
                                            color = if (isDarkTheme) CommDesignTokens.AmberSoftDark else Color(0xFFFFF7ED),
                                            border = BorderStroke(0.7.dp, CommDesignTokens.AmberGold.copy(alpha = 0.5f))
                                        ) {
                                            Text(
                                                text = "Okudu",
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFC2410C),
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = CommDesignTokens.cardBorder(isDarkTheme).copy(alpha = 0.5f)
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = CommDesignTokens.cardBorder(isDarkTheme))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(13.dp),
                    border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                    modifier = Modifier
                        .weight(0.85f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Vazgeç", fontWeight = FontWeight.Bold, color = secondaryText)
                }
                CommGradientActionButton(
                    text = "Ödünç Ver (${selectedStudents.size})",
                    icon = Icons.Default.BookmarkAdd,
                    gradient = CommDesignTokens.primaryActionGradient(isDarkTheme),
                    enabled = selectedStudents.isNotEmpty(),
                    onClick = {
                        val chosen = students.filter { it.id in selectedStudents }
                        onConfirm(chosen, assignmentDate)
                    },
                    modifier = Modifier.weight(1.45f)
                )
            }
        }
    }
}

// -------------------------------------------------------------
// 3. KİTAP İADE AL DİYALOĞU (TEKLİ & TOPLU ÇOKLU SEÇİM)
// -------------------------------------------------------------
@Composable
internal fun ReturnBookDialog(
    book: Book,
    students: List<Student>,
    records: List<ReadingRecord> = emptyList(),
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (selectedStudentIds: Set<String>, returnDate: String) -> Unit
) {
    val studentsById = remember(students) { students.associateBy { it.id } }
    val activeList = remember(book, studentsById) {
        val raw = when {
            book.activeAssignments.isNotEmpty() -> book.activeAssignments
            !book.currentStudentId.isNullOrBlank() -> listOf(
                ActiveAssignment(
                    studentId = book.currentStudentId,
                    studentName = book.currentStudentName ?: studentsById[book.currentStudentId]?.fullName ?: "Öğrenci",
                    assignmentDate = book.assignmentDate ?: System.currentTimeMillis()
                )
            )
            else -> emptyList()
        }
        raw.distinctBy { it.studentId }.sortedWith(
            compareBy<ActiveAssignment>(
                { studentsById[it.studentId]?.studentNumber?.trim()?.toIntOrNull() ?: Int.MAX_VALUE },
                { it.studentName.lowercase(Locale("tr")) }
            )
        )
    }

    val isMultiReader = activeList.size > 1
    var searchQuery by remember { mutableStateOf("") }
    var selectedStudentIds by remember(book.id, activeList) {
        mutableStateOf(
            if (activeList.size == 1) setOf(activeList.first().studentId) else emptySet()
        )
    }

    val todayDateStr = remember { SimpleDateFormat("dd.MM.yyyy", Locale("tr")).format(Date()) }
    var returnDateStr by remember { mutableStateOf(todayDateStr) }

    val earnedStars = LibraryPersistenceHelper.calculateReadingStars(book.pageCount)
    val previousReadsByStudent = remember(records, book.id, book.name, activeList) {
        activeList.associate { item ->
            item.studentId to LibraryPersistenceHelper.countPreviousReadsForBook(
                records = records,
                studentId = item.studentId,
                bookId = book.id,
                bookName = book.name
            )
        }
    }

    val returnDateMs = remember(returnDateStr) {
        try {
            SimpleDateFormat("dd.MM.yyyy", Locale("tr")).parse(returnDateStr)?.time ?: System.currentTimeMillis()
        } catch (_: Exception) { System.currentTimeMillis() }
    }

    val filteredAssignments = remember(activeList, searchQuery, studentsById) {
        if (searchQuery.isBlank()) activeList else {
            val q = searchQuery.trim()
            activeList.filter { item ->
                val studentNo = studentsById[item.studentId]?.studentNumber.orEmpty()
                item.studentName.contains(q, ignoreCase = true) || studentNo.contains(q, ignoreCase = true)
            }
        }
    }

    val selectedCount = selectedStudentIds.size
    val selectedRepeatCount = remember(selectedStudentIds, previousReadsByStudent) {
        selectedStudentIds.count { (previousReadsByStudent[it] ?: 0) > 0 }
    }
    val selectedFirstTimeCount = (selectedCount - selectedRepeatCount).coerceAtLeast(0)
    val totalStarsToAward = selectedFirstTimeCount * earnedStars
    val filteredIds = remember(filteredAssignments) { filteredAssignments.map { it.studentId }.toSet() }
    val allFilteredSelected = filteredIds.isNotEmpty() && filteredIds.all { it in selectedStudentIds }

    val singleSelectedItem = remember(activeList, selectedStudentIds) {
        if (selectedStudentIds.size == 1) {
            val targetId = selectedStudentIds.first()
            activeList.firstOrNull { it.studentId == targetId }
        } else null
    }
    val singleSelectedPrevReads = singleSelectedItem?.let { previousReadsByStudent[it.studentId] ?: 0 } ?: 0

    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)

    LibraryStudioModalShell(isDarkTheme = isDarkTheme, onDismiss = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth()) {
            CommGradientDialogHeader(
                title = "Kitap İade Al",
                subtitle = "${TurkishTextHelper.toTurkishTitleCase(book.name)} • ${book.pageCount} s.",
                badgeText = if (isMultiReader) "${activeList.size} OKUYAN" else "#${book.registrationNo}",
                icon = Icons.Default.SwapHoriz,
                gradient = CommDesignTokens.amberGradient(isDarkTheme),
                onDismiss = onDismiss
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                BirizDatePickerField(
                    label = "İade Tarihi",
                    dateStr = returnDateStr,
                    onDateChange = { returnDateStr = it },
                    isDarkTheme = isDarkTheme
                )

                val isAllSelectedRepeat = selectedCount > 0 && selectedFirstTimeCount == 0
                Surface(
                    shape = RoundedCornerShape(13.dp),
                    color = if (isAllSelectedRepeat) {
                        CommDesignTokens.subtleSurface(isDarkTheme)
                    } else {
                        if (isDarkTheme) CommDesignTokens.AmberSoftDark else CommDesignTokens.AmberSoftLight
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isAllSelectedRepeat) CommDesignTokens.cardBorder(isDarkTheme) else BirizGold.copy(alpha = 0.65f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = if (isAllSelectedRepeat) secondaryText else BirizGold,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            val headline = when {
                                singleSelectedItem != null -> {
                                    val days = libraryDateDiffDays(singleSelectedItem.assignmentDate, returnDateMs)
                                    if (singleSelectedPrevReads > 0) {
                                        "Tekrar okuma ($days gün) • 0 ⭐"
                                    } else {
                                        "${libraryFormatDate(singleSelectedItem.assignmentDate)} → $returnDateStr ($days gün) • +$earnedStars ⭐"
                                    }
                                }
                                selectedCount > 1 -> when {
                                    selectedRepeatCount == 0 -> "$selectedCount öğrenci • Toplam +$totalStarsToAward ⭐"
                                    selectedFirstTimeCount == 0 -> "$selectedRepeatCount tekrar okuma • 0 ⭐"
                                    else -> "$selectedFirstTimeCount ilk (+$totalStarsToAward ⭐) • $selectedRepeatCount tekrar (0 ⭐)"
                                }
                                else -> "İlk okumada +$earnedStars ⭐ • Tekrar okumada 0 ⭐"
                            }
                            Text(
                                text = headline,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isAllSelectedRepeat) secondaryText else if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF92400E)
                            )
                        }
                    }
                }

                if (isMultiReader) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "İade edenler ($selectedCount/${activeList.size})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = primaryText
                        )
                        CommFilterPill(
                            label = when {
                                allFilteredSelected -> "Seçimi Temizle"
                                searchQuery.isBlank() -> "Tüm Sınıf (${filteredAssignments.size})"
                                else -> "Tümünü Seç (${filteredAssignments.size})"
                            },
                            selected = allFilteredSelected,
                            isDark = isDarkTheme,
                            accentColor = if (allFilteredSelected) CommDesignTokens.Rose else CommDesignTokens.Amber,
                            onClick = {
                                selectedStudentIds = if (allFilteredSelected) {
                                    selectedStudentIds - filteredIds
                                } else {
                                    selectedStudentIds + filteredIds
                                }
                            },
                            modifier = Modifier.testTag(
                                if (allFilteredSelected) "btn_return_clear_all" else "btn_return_select_all"
                            )
                        )
                    }

                    if (activeList.size >= 5) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Öğrenci adı veya no ara...", fontSize = 12.sp) },
                            leadingIcon = {
                                Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp), tint = secondaryText)
                            },
                            trailingIcon = if (searchQuery.isNotEmpty()) {
                                {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "Temizle", modifier = Modifier.size(17.dp))
                                    }
                                }
                            } else null,
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_return_search_students")
                        )
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(min = 110.dp, max = 230.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                        color = CommDesignTokens.subtleSurface(isDarkTheme)
                    ) {
                        if (filteredAssignments.isEmpty()) {
                            Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                                Text("Öğrenci bulunamadı", fontSize = 12.sp, color = secondaryText)
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("list_return_book_students")
                            ) {
                                items(filteredAssignments, key = { it.studentId }) { item ->
                                    val isChecked = item.studentId in selectedStudentIds
                                    val studentNo = studentsById[item.studentId]?.studentNumber.orEmpty()
                                    val daysRead = libraryDateDiffDays(item.assignmentDate, returnDateMs)
                                    val prevReads = previousReadsByStudent[item.studentId] ?: 0

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .background(
                                                if (isChecked) Color(0xFFD97706).copy(alpha = if (isDarkTheme) 0.25f else 0.12f)
                                                else Color.Transparent
                                            )
                                            .clickable {
                                                selectedStudentIds = if (isChecked) {
                                                    selectedStudentIds - item.studentId
                                                } else {
                                                    selectedStudentIds + item.studentId
                                                }
                                            }
                                            .padding(horizontal = 10.dp, vertical = 7.dp)
                                            .testTag("return_student_row_${item.studentId}"),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .background(
                                                    color = if (isChecked) Color(0xFFD97706) else Color.Transparent,
                                                    shape = RoundedCornerShape(6.dp)
                                                )
                                                .border(
                                                    width = 1.5.dp,
                                                    color = if (isChecked) Color(0xFFD97706) else CommDesignTokens.mutedText(isDarkTheme),
                                                    shape = RoundedCornerShape(6.dp)
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isChecked) {
                                                Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(8.dp))

                                        if (studentNo.isNotBlank()) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = if (isDarkTheme) Color(0x3564748B) else Color(0xFFE2E8F0),
                                                modifier = Modifier.widthIn(min = 32.dp)
                                            ) {
                                                Text(
                                                    text = studentNo,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = if (isChecked) Color(0xFFD97706) else secondaryText,
                                                    textAlign = TextAlign.Center,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                        }

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.studentName,
                                                fontSize = 12.5.sp,
                                                fontWeight = if (isChecked) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                color = primaryText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (prevReads > 0) {
                                                Text(
                                                    text = "Tekrar (${prevReads}x) • 0 ⭐",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (isDarkTheme) Color(0xFFFBBF24) else Color(0xFFB45309)
                                                )
                                            }
                                        }

                                        Surface(
                                            shape = RoundedCornerShape(7.dp),
                                            color = if (prevReads > 0) {
                                                CommDesignTokens.cardBorder(isDarkTheme).copy(alpha = 0.45f)
                                            } else {
                                                BirizGold.copy(alpha = 0.16f)
                                            }
                                        ) {
                                            Text(
                                                text = if (prevReads > 0) "0 ⭐ • ${daysRead}g" else "+$earnedStars ⭐ • ${daysRead}g",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (prevReads > 0) secondaryText else if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFB45309),
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    HorizontalDivider(
                                        thickness = 0.5.dp,
                                        color = CommDesignTokens.cardBorder(isDarkTheme).copy(alpha = 0.5f)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    val onlyReader = activeList.firstOrNull()
                    val onlyNo = onlyReader?.let { studentsById[it.studentId]?.studentNumber }.orEmpty()
                    val onlyPrevReads = onlyReader?.let { previousReadsByStudent[it.studentId] ?: 0 } ?: 0
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CommDesignTokens.subtleSurface(isDarkTheme),
                        border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = CommDesignTokens.Amber.copy(alpha = 0.18f),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = onlyNo.ifBlank { "•" },
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = CommDesignTokens.Amber
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = onlyReader?.studentName ?: book.currentStudentName ?: "Öğrenci",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.5.sp,
                                    color = primaryText
                                )
                                if (onlyNo.isNotBlank()) {
                                    Text(text = "No: $onlyNo", fontSize = 11.sp, color = secondaryText)
                                }
                            }
                            if (onlyPrevReads > 0) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isDarkTheme) CommDesignTokens.AmberSoftDark else Color(0xFFFFF7ED),
                                    border = BorderStroke(0.8.dp, CommDesignTokens.AmberGold.copy(alpha = 0.55f))
                                ) {
                                    Text(
                                        text = "Tekrar (${onlyPrevReads}x) • 0 ⭐",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF9A3412),
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = CommDesignTokens.cardBorder(isDarkTheme))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(13.dp),
                    border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                    modifier = Modifier
                        .weight(0.8f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Vazgeç", fontWeight = FontWeight.Bold, color = secondaryText)
                }

                CommGradientActionButton(
                    text = when {
                        selectedCount == 0 -> "Öğrenci Seçin"
                        selectedCount == 1 && totalStarsToAward == 0 -> "İade Al (0 ⭐)"
                        selectedCount == 1 -> "İade Al (+$totalStarsToAward ⭐)"
                        totalStarsToAward == 0 -> "$selectedCount İade Al (0 ⭐)"
                        else -> "$selectedCount İade (+$totalStarsToAward ⭐)"
                    },
                    icon = Icons.Default.Check,
                    gradient = CommDesignTokens.amberGradient(isDarkTheme),
                    enabled = selectedStudentIds.isNotEmpty(),
                    onClick = {
                        if (selectedStudentIds.isNotEmpty()) {
                            onConfirm(selectedStudentIds, returnDateStr)
                        }
                    },
                    modifier = Modifier
                        .weight(1.5f)
                        .testTag("btn_confirm_return_book")
                )
            }
        }
    }
}

// -------------------------------------------------------------
// 4. SINIFÇA OKUMA KAYDI DİYALOĞU
// -------------------------------------------------------------
@Composable
internal fun BatchClassReadDialog(
    books: List<Book>,
    students: List<Student>,
    records: List<ReadingRecord> = emptyList(),
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Book, String) -> Unit
) {
    var selectedBookId by remember { mutableStateOf(books.firstOrNull()?.id.orEmpty()) }
    val todayDateStr = remember { SimpleDateFormat("dd.MM.yyyy", Locale("tr")).format(Date()) }
    var readingDate by remember { mutableStateOf(todayDateStr) }

    val selectedBook = books.firstOrNull { it.id == selectedBookId }
    val earnedStars = LibraryPersistenceHelper.calculateReadingStars(selectedBook?.pageCount ?: 0)
    val alreadyReadCount = remember(selectedBook?.id, selectedBook?.name, students, records) {
        if (selectedBook == null) 0 else students.count { st ->
            LibraryPersistenceHelper.hasStudentPreviouslyReadBook(
                records = records,
                studentId = st.id,
                bookId = selectedBook.id,
                bookName = selectedBook.name
            )
        }
    }
    val firstTimeReadersCount = (students.size - alreadyReadCount).coerceAtLeast(0)
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)

    LibraryStudioModalShell(isDarkTheme = isDarkTheme, onDismiss = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth()) {
            CommGradientDialogHeader(
                title = "Sınıfça Okuma Kaydı",
                subtitle = "${students.size} öğrenciye toplu okuma işle",
                icon = Icons.Default.Groups,
                gradient = CommDesignTokens.emeraldGradient(isDarkTheme),
                onDismiss = onDismiss
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 96.dp, max = 180.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = CommDesignTokens.subtleSurface(isDarkTheme),
                    border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme))
                ) {
                    LazyColumn(
                        contentPadding = PaddingValues(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(books, key = { it.id }) { book ->
                            val isSelected = selectedBookId == book.id
                            Surface(
                                onClick = { selectedBookId = book.id },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) CommDesignTokens.Emerald.copy(alpha = 0.16f) else Color.Transparent,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) CommDesignTokens.Emerald else Color.Transparent
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "#${book.registrationNo} • ${TurkishTextHelper.toTurkishTitleCase(book.name)}",
                                        fontSize = 12.5.sp,
                                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                        color = primaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "${book.pageCount} s.",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) CommDesignTokens.Emerald else secondaryText
                                    )
                                }
                            }
                        }
                    }
                }

                BirizDatePickerField(
                    label = "Okunma Tarihi",
                    dateStr = readingDate,
                    onDateChange = { readingDate = it },
                    isDarkTheme = isDarkTheme
                )

                if (selectedBook != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isDarkTheme) CommDesignTokens.AmberSoftDark else CommDesignTokens.AmberSoftLight,
                        border = BorderStroke(1.dp, BirizGold.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (alreadyReadCount > 0) {
                                "$firstTimeReadersCount ilk okuma (+$earnedStars ⭐) • $alreadyReadCount tekrar (0 ⭐)"
                            } else {
                                "Her öğrenciye +$earnedStars ⭐ verilir"
                            },
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF92400E),
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = CommDesignTokens.cardBorder(isDarkTheme))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(13.dp),
                    border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                    modifier = Modifier
                        .weight(0.85f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("İptal", fontWeight = FontWeight.Bold, color = secondaryText)
                }
                CommGradientActionButton(
                    text = "Tüm Sınıfa İşle",
                    icon = Icons.Default.Check,
                    gradient = CommDesignTokens.emeraldGradient(isDarkTheme),
                    enabled = selectedBook != null,
                    onClick = { if (selectedBook != null) onConfirm(selectedBook, readingDate) },
                    modifier = Modifier.weight(1.45f)
                )
            }
        }
    }
}

// -------------------------------------------------------------
// 5. RAPORLAMA VE DIŞA AKTARMA DİYALOĞU (PDF & EXCEL)
// -------------------------------------------------------------
@Composable
internal fun ExportLibraryDialog(
    classRoom: ClassRoom,
    books: List<Book>,
    records: List<ReadingRecord>,
    students: List<Student>,
    isDarkTheme: Boolean,
    onOpenReadingPaceReport: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val accent = if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanTeal

    LibraryStudioModalShell(isDarkTheme = isDarkTheme, onDismiss = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth()) {
            CommGradientDialogHeader(
                title = "Kitaplık Raporları",
                subtitle = "${classRoom.gradeLevel}/${classRoom.section} • A4 PDF & Excel",
                icon = Icons.Default.FileDownload,
                gradient = CommDesignTokens.heroGradient(isDarkTheme),
                onDismiss = onDismiss
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                ReportSectionTitle("TAKİP DEFTERLERİ", accent)

                ReportOptionCard(
                    icon = "📖",
                    title = "Sınıf Okuma Takip Defteri",
                    subtitle = "20 satırlı boş sınıf şablonu",
                    themeColor = Color(0xFF0D9488),
                    isDarkTheme = isDarkTheme,
                    onClick = {
                        val uri = LibraryPdfReportsHelper.exportClassroomReadingTrackerSheetPdf(context, classRoom)
                        ExcelPdfHelper.shareFile(context, uri, "application/pdf", "Sınıf Kitap Okuma Takip Defteri")
                        onDismiss()
                    }
                )
                ReportOptionCard(
                    icon = "👤",
                    title = "Bireysel Okuma Takip Defteri",
                    subtitle = "Her öğrenciye özel A4 sayfaları",
                    themeColor = Color(0xFF0284C7),
                    isDarkTheme = isDarkTheme,
                    onClick = {
                        val uri = LibraryPdfReportsHelper.exportIndividualReadingTrackerDefterPdf(context, classRoom, students)
                        ExcelPdfHelper.shareFile(context, uri, "application/pdf", "Bireysel Kitap Okuma Takip Defteri")
                        onDismiss()
                    }
                )

                ReportSectionTitle("ENVANTER & HAREKETLER", accent)

                ReportOptionCard(
                    icon = "📚",
                    title = "Kitaplık Listesi",
                    subtitle = "Demirbaş no sıralı envanter",
                    themeColor = Color(0xFF6366F1),
                    isDarkTheme = isDarkTheme,
                    onClick = {
                        val uri = LibraryPdfReportsHelper.exportBooksListPdf(context, classRoom, books)
                        ExcelPdfHelper.shareFile(context, uri, "application/pdf", "Kitaplık Listesi")
                        onDismiss()
                    }
                )
                ReportOptionCard(
                    icon = "⏳",
                    title = "Okuma & İade Listesi",
                    subtitle = "Kronolojik hareket dökümü",
                    themeColor = Color(0xFFD97706),
                    isDarkTheme = isDarkTheme,
                    onClick = {
                        val uri = LibraryPdfReportsHelper.exportReadAndReturnHistoryPdf(context, classRoom, records)
                        ExcelPdfHelper.shareFile(context, uri, "application/pdf", "Okuma ve İade Listesi")
                        onDismiss()
                    }
                )
                ReportOptionCard(
                    icon = "🧒",
                    title = "Öğrencinin Okuduğu Kitaplar",
                    subtitle = "Öğrenci bazlı okuma arşivi",
                    themeColor = Color(0xFF8B5CF6),
                    isDarkTheme = isDarkTheme,
                    onClick = {
                        val uri = LibraryPdfReportsHelper.exportStudentReadingLogsPdf(context, classRoom, records, students, books)
                        ExcelPdfHelper.shareFile(context, uri, "application/pdf", "Öğrencinin Okuduğu Kitaplar Listesi")
                        onDismiss()
                    }
                )
                ReportOptionCard(
                    icon = "📘",
                    title = "Kitabı Okuyan Öğrenciler",
                    subtitle = "Kitap bazlı okur listesi",
                    themeColor = Color(0xFF059669),
                    isDarkTheme = isDarkTheme,
                    onClick = {
                        val uri = LibraryPdfReportsHelper.exportBookReadersLogPdf(context, classRoom, books, records, students)
                        ExcelPdfHelper.shareFile(context, uri, "application/pdf", "Kitabı Okuyan Öğrenciler Listesi")
                        onDismiss()
                    }
                )

                ReportSectionTitle("BAŞARI & ANALİTİK", accent)

                ReportOptionCard(
                    icon = "🥇",
                    title = "En Çok Kitap Okuyanlar",
                    subtitle = "Kitap adedi liderlik sıralaması",
                    themeColor = Color(0xFFEA580C),
                    isDarkTheme = isDarkTheme,
                    onClick = {
                        val uri = LibraryPdfReportsHelper.exportTopBookReadersPdf(context, classRoom, records, students)
                        ExcelPdfHelper.shareFile(context, uri, "application/pdf", "En Çok Kitap Okuyan Öğrenciler")
                        onDismiss()
                    }
                )
                ReportOptionCard(
                    icon = "📑",
                    title = "En Çok Sayfa Okuyanlar",
                    subtitle = "Toplam sayfa hacmi sıralaması",
                    themeColor = Color(0xFFE11D48),
                    isDarkTheme = isDarkTheme,
                    onClick = {
                        val uri = LibraryPdfReportsHelper.exportTopPageReadersPdf(context, classRoom, records, students)
                        ExcelPdfHelper.shareFile(context, uri, "application/pdf", "En Çok Sayfa Okuyan Öğrenciler")
                        onDismiss()
                    }
                )
                ReportOptionCard(
                    icon = "⚡",
                    title = "Günlük Ortalama Sayfa",
                    subtitle = "Öğrenci okuma hızı analizi",
                    themeColor = Color(0xFF2563EB),
                    isDarkTheme = isDarkTheme,
                    onClick = {
                        val uri = LibraryPdfReportsHelper.exportDailyAveragePagesPdf(context, classRoom, records, students)
                        ExcelPdfHelper.shareFile(context, uri, "application/pdf", "Günlük Ortalama Okunan Sayfa Sayısı")
                        onDismiss()
                    }
                )
                ReportOptionCard(
                    icon = "🚀",
                    title = "Okuma Hızları & Doğruluk",
                    subtitle = "Çakışmalı gün yükü ve denetim",
                    themeColor = Color(0xFFDC2626),
                    badgeText = "İNCELE",
                    isDarkTheme = isDarkTheme,
                    onClick = onOpenReadingPaceReport
                )

                ReportSectionTitle("EXCEL (.XLSX)", accent)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val uri = ExcelPdfHelper.exportBooksExcel(context, classRoom, books)
                            ExcelPdfHelper.shareFile(context, uri, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "Kitaplık Listesi Excel Tablosu")
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(13.dp),
                        border = BorderStroke(1.2.dp, CommDesignTokens.Emerald),
                        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                            containerColor = if (isDarkTheme) CommDesignTokens.EmeraldSoftDark else CommDesignTokens.EmeraldSoftLight
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = null,
                            tint = CommDesignTokens.Emerald,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Kitaplık",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkTheme) Color(0xFF34D399) else Color(0xFF047857),
                            maxLines = 1
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            val uri = ExcelPdfHelper.exportReadingRecordsExcel(context, classRoom, records)
                            ExcelPdfHelper.shareFile(context, uri, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "Okuma Geçmişi Excel Tablosu")
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(13.dp),
                        border = BorderStroke(1.2.dp, CommDesignTokens.Sky),
                        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                            containerColor = if (isDarkTheme) Color(0x220EA5E9) else CommDesignTokens.SkySoftLight
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = null,
                            tint = CommDesignTokens.Sky,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Okumalar",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkTheme) Color(0xFF38BDF8) else Color(0xFF0369A1),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportSectionTitle(text: String, color: Color) {
    Text(
        text = text,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 0.6.sp,
        color = color,
        modifier = Modifier.padding(top = 4.dp, bottom = 1.dp, start = 2.dp)
    )
}

@Composable
private fun ReportOptionCard(
    icon: String,
    title: String,
    subtitle: String,
    themeColor: Color,
    isDarkTheme: Boolean,
    badgeText: String = "PDF",
    onClick: () -> Unit
) {
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = CommDesignTokens.cardSurface(isDarkTheme),
        border = BorderStroke(1.dp, themeColor.copy(alpha = if (isDarkTheme) 0.35f else 0.22f)),
        shadowElevation = if (isDarkTheme) 0.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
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
                    .background(themeColor)
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 11.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(themeColor.copy(alpha = if (isDarkTheme) 0.24f else 0.13f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = icon, fontSize = 16.sp)
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        fontSize = 10.5.sp,
                        color = secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = themeColor.copy(alpha = if (isDarkTheme) 0.25f else 0.13f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = badgeText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = themeColor
                        )
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = themeColor,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------
// 6. KİTAP ARAMA DİYALOĞU (ANLIK FİLTRELEME + HIZLI İŞLEM)
// -------------------------------------------------------------
@Composable
internal fun LibraryBookSearchDialog(
    books: List<Book>,
    initialQuery: String,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onApplyFilter: (String) -> Unit,
    onBorrowBook: (Book) -> Unit,
    onReturnBook: (Book) -> Unit
) {
    var query by remember { mutableStateOf(initialQuery) }
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)
    val accent = if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanTeal

    val matchingBooks = remember(books, query) {
        val q = query.trim()
        val filtered = if (q.isEmpty()) books else {
            val qLower = q.lowercase(Locale("tr"))
            books.filter { book ->
                book.name.lowercase(Locale("tr")).contains(qLower) ||
                    book.author.lowercase(Locale("tr")).contains(qLower) ||
                    book.registrationNo.toString() == q
            }
        }
        filtered.sortedBy { it.registrationNo }
    }

    LibraryStudioModalShell(isDarkTheme = isDarkTheme, onDismiss = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth()) {
            CommGradientDialogHeader(
                title = "Kitap Ara",
                badgeText = "${matchingBooks.size} KİTAP",
                icon = Icons.Default.Search,
                gradient = CommDesignTokens.heroGradient(isDarkTheme),
                onDismiss = {
                    if (initialQuery.isNotBlank() && query.isBlank()) onApplyFilter("") else onDismiss()
                }
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Kitap adı, yazar veya demirbaş no...", fontSize = 12.5.sp, maxLines = 1) },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = "Ara", tint = accent, modifier = Modifier.size(19.dp))
                    },
                    trailingIcon = if (query.isNotEmpty()) {
                        {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Temizle", modifier = Modifier.size(18.dp))
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = CommDesignTokens.cardBorder(isDarkTheme)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("library_search_dialog_input")
                )

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(min = 120.dp, max = 320.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                    color = CommDesignTokens.subtleSurface(isDarkTheme)
                ) {
                    if (matchingBooks.isEmpty()) {
                        Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            Text("Kitap bulunamadı", fontSize = 12.5.sp, color = secondaryText)
                        }
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxWidth()) {
                            items(matchingBooks, key = { it.id }) { book ->
                                val activeCount = book.activeAssignments.size
                                val isAtStudent = activeCount > 0
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 52.dp)
                                        .clickable { onApplyFilter(book.name) }
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(7.dp),
                                        color = accent.copy(alpha = 0.14f),
                                        modifier = Modifier.widthIn(min = 34.dp)
                                    ) {
                                        Text(
                                            text = "#${book.registrationNo}",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = accent,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 3.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = TurkishTextHelper.toTurkishTitleCase(book.name),
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = primaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val metaLine = buildString {
                                            if (book.author.isNotBlank()) {
                                                append(TurkishTextHelper.toTurkishTitleCase(book.author))
                                                append(" • ")
                                            }
                                            append("${book.pageCount} s. • ")
                                            append(if (isAtStudent) "Öğrencide ($activeCount)" else "Rafta")
                                        }
                                        Text(
                                            text = metaLine,
                                            fontSize = 10.5.sp,
                                            color = if (isAtStudent) CommDesignTokens.Amber else secondaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Surface(
                                            onClick = { onBorrowBook(book) },
                                            shape = RoundedCornerShape(9.dp),
                                            color = accent.copy(alpha = if (isDarkTheme) 0.22f else 0.12f),
                                            border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Text(
                                                text = "Ödünç",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = accent,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                            )
                                        }
                                        if (isAtStudent) {
                                            Surface(
                                                onClick = { onReturnBook(book) },
                                                shape = RoundedCornerShape(9.dp),
                                                color = if (isDarkTheme) CommDesignTokens.AmberSoftDark else Color(0xFFFEF3C7),
                                                border = BorderStroke(1.dp, CommDesignTokens.Amber.copy(alpha = 0.55f)),
                                                modifier = Modifier.minimumInteractiveComponentSize()
                                            ) {
                                                Text(
                                                    text = "İade",
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFB45309),
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = CommDesignTokens.cardBorder(isDarkTheme).copy(alpha = 0.5f)
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = CommDesignTokens.cardBorder(isDarkTheme))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        if (initialQuery.isNotBlank() && query.isBlank()) onApplyFilter("") else onDismiss()
                    },
                    shape = RoundedCornerShape(13.dp),
                    border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                    modifier = Modifier
                        .weight(0.8f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Kapat", fontWeight = FontWeight.Bold, color = secondaryText)
                }
                CommGradientActionButton(
                    text = if (query.isBlank()) "Tümünü Göster" else "Listele (${matchingBooks.size})",
                    icon = Icons.Default.Search,
                    gradient = CommDesignTokens.primaryActionGradient(isDarkTheme),
                    onClick = { onApplyFilter(query.trim()) },
                    modifier = Modifier
                        .weight(1.45f)
                        .testTag("library_search_dialog_apply")
                )
            }
        }
    }
}

// -------------------------------------------------------------
// 7. SİLME & SIFIRLAMA ONAY DİYALOGLARI (KRİMSON STÜDYO)
// -------------------------------------------------------------
@Composable
internal fun DeleteBookConfirmDialog(
    book: Book,
    records: List<ReadingRecord>,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val bookRecords = remember(records, book.id) { records.filter { it.bookId == book.id } }
    val activeReaders = book.activeAssignments
    val totalStarsRevoked = remember(bookRecords) { bookRecords.sumOf { it.earnedStars.coerceAtLeast(0) } }
    val affectedStudentNames = remember(bookRecords) { bookRecords.map { it.studentName }.distinct() }
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)

    LibraryStudioModalShell(isDarkTheme = isDarkTheme, onDismiss = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth()) {
            CommGradientDialogHeader(
                title = "Kitabı Sil",
                subtitle = "#${book.registrationNo} • ${TurkishTextHelper.toTurkishTitleCase(book.name)}",
                icon = Icons.Default.Delete,
                gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                onDismiss = onDismiss
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isDarkTheme) Color(0x30DC2626) else CommDesignTokens.RoseSoftLight,
                    border = BorderStroke(1.dp, CommDesignTokens.Rose.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "Kalıcı Silme Etkisi",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkTheme) Color(0xFFFCA5A5) else Color(0xFFB91C1C)
                        )
                        Text(
                            text = "• ${bookRecords.size} okuma kaydı silinir",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = primaryText
                        )
                        if (totalStarsRevoked > 0) {
                            Text(
                                text = "• $totalStarsRevoked ⭐ Kitap Kurdu yıldızı geri alınır",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFB45309)
                            )
                        }
                        if (activeReaders.isNotEmpty()) {
                            Text(
                                text = "• ${activeReaders.size} aktif ödünç kaydı iptal edilir",
                                fontSize = 12.sp,
                                color = primaryText
                            )
                        }
                        if (affectedStudentNames.isNotEmpty()) {
                            Text(
                                text = "Etkilenenler (${affectedStudentNames.size}): ${affectedStudentNames.take(4).joinToString(", ")}${if (affectedStudentNames.size > 4) "..." else ""}",
                                fontSize = 11.sp,
                                color = secondaryText
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = CommDesignTokens.cardBorder(isDarkTheme))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(13.dp),
                    border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                    modifier = Modifier
                        .weight(0.85f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Vazgeç", fontWeight = FontWeight.Bold, color = secondaryText)
                }
                CommGradientActionButton(
                    text = "Kalıcı Sil",
                    icon = Icons.Default.DeleteForever,
                    gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                    onClick = onConfirm,
                    modifier = Modifier.weight(1.35f)
                )
            }
        }
    }
}

@Composable
internal fun DeleteRecordConfirmDialog(
    record: ReadingRecord,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val starsEarned = record.earnedStars.coerceAtLeast(0)
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)

    LibraryStudioModalShell(isDarkTheme = isDarkTheme, onDismiss = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth()) {
            CommGradientDialogHeader(
                title = "Okuma Kaydını Sil",
                subtitle = record.studentName,
                icon = Icons.Default.Delete,
                gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                onDismiss = onDismiss
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = TurkishTextHelper.toTurkishTitleCase(record.bookName),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = primaryText
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (starsEarned > 0) {
                        if (isDarkTheme) CommDesignTokens.AmberSoftDark else CommDesignTokens.AmberSoftLight
                    } else {
                        CommDesignTokens.subtleSurface(isDarkTheme)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (starsEarned > 0) BirizGold.copy(alpha = 0.55f) else CommDesignTokens.cardBorder(isDarkTheme)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (starsEarned > 0) {
                            "Bu kayıt silinince +$starsEarned ⭐ Kitap Kurdu yıldızı geri alınır."
                        } else {
                            "Tekrar okuma kaydı (0 ⭐) • Yıldızlar etkilenmez."
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (starsEarned > 0) {
                            if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF92400E)
                        } else secondaryText,
                        modifier = Modifier.padding(11.dp)
                    )
                }
            }

            HorizontalDivider(color = CommDesignTokens.cardBorder(isDarkTheme))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(13.dp),
                    border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                    modifier = Modifier
                        .weight(0.9f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("İptal", fontWeight = FontWeight.Bold, color = secondaryText)
                }
                CommGradientActionButton(
                    text = "Sil",
                    icon = Icons.Default.Delete,
                    gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                    onClick = onConfirm,
                    modifier = Modifier.weight(1.3f)
                )
            }
        }
    }
}

@Composable
internal fun BulkDeleteBooksConfirmDialog(
    selectedCount: Int,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)

    LibraryStudioModalShell(isDarkTheme = isDarkTheme, onDismiss = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth()) {
            CommGradientDialogHeader(
                title = "Toplu Kitap Sil",
                badgeText = "$selectedCount KİTAP",
                icon = Icons.Default.DeleteForever,
                gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                onDismiss = onDismiss
            )

            Text(
                text = "Seçilen $selectedCount kitap, bağlı okuma kayıtları ve kazanılan yıldızlar kalıcı olarak silinecek.",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = primaryText,
                lineHeight = 19.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)
            )

            HorizontalDivider(color = CommDesignTokens.cardBorder(isDarkTheme))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(13.dp),
                    border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                    modifier = Modifier
                        .weight(0.85f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Vazgeç", fontWeight = FontWeight.Bold, color = secondaryText)
                }
                CommGradientActionButton(
                    text = "Seçilenleri Sil ($selectedCount)",
                    icon = Icons.Default.DeleteForever,
                    gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                    onClick = onConfirm,
                    modifier = Modifier.weight(1.45f)
                )
            }
        }
    }
}

@Composable
internal fun ClearReadingHistoryConfirmDialog(
    classRoom: ClassRoom,
    books: List<Book>,
    records: List<ReadingRecord>,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (alsoCancelActiveLoans: Boolean) -> Unit
) {
    val totalStarsToRevoke = remember(records) { records.sumOf { it.earnedStars.coerceAtLeast(0) } }
    val affectedStudentsCount = remember(records) { records.map { it.studentId }.distinct().size }
    val activeLoansCount = remember(books) { books.sumOf { it.activeAssignments.size } }

    var isAcknowledged by remember { mutableStateOf(false) }
    var alsoCancelActiveLoans by remember { mutableStateOf(activeLoansCount > 0) }
    var confirmWordInput by remember { mutableStateOf("") }
    val trimmedConfirm = confirmWordInput.trim()
    val isConfirmWordValid = trimmedConfirm.equals("SİL", ignoreCase = true) ||
        trimmedConfirm.equals("SIL", ignoreCase = true)
    val canConfirmDelete = isAcknowledged && isConfirmWordValid

    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)

    LibraryStudioModalShell(isDarkTheme = isDarkTheme, onDismiss = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth()) {
            CommGradientDialogHeader(
                title = "Okuma Geçmişini Sıfırla",
                subtitle = "${classRoom.gradeLevel}/${classRoom.section} • Güvenlik Onaylı",
                icon = Icons.Default.Security,
                gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                onDismiss = onDismiss
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isDarkTheme) Color(0x30DC2626) else CommDesignTokens.RoseSoftLight,
                    border = BorderStroke(1.dp, CommDesignTokens.Rose.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "• ${records.size} tamamlanmış okuma kaydı silinir",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryText
                        )
                        Text(
                            text = "• $affectedStudentsCount öğrenciden $totalStarsToRevoke ⭐ geri alınır",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFB45309)
                        )
                        Text(
                            text = "• Kitaplık envanteri korunur",
                            fontSize = 11.5.sp,
                            color = secondaryText
                        )
                    }
                }

                if (activeLoansCount > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { alsoCancelActiveLoans = !alsoCancelActiveLoans }
                            .padding(end = 6.dp)
                    ) {
                        Checkbox(
                            checked = alsoCancelActiveLoans,
                            onCheckedChange = { alsoCancelActiveLoans = it }
                        )
                        Text(
                            text = "Aktif $activeLoansCount ödünç kaydını da iptal et",
                            fontSize = 12.sp,
                            color = primaryText
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { isAcknowledged = !isAcknowledged }
                        .padding(end = 6.dp)
                ) {
                    Checkbox(
                        checked = isAcknowledged,
                        onCheckedChange = { isAcknowledged = it },
                        colors = CheckboxDefaults.colors(checkedColor = CommDesignTokens.Rose),
                        modifier = Modifier.testTag("clear_history_ack_checkbox")
                    )
                    Text(
                        text = "Geçmişin ve yıldızların kalıcı silineceğini onaylıyorum.",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = primaryText
                    )
                }

                OutlinedTextField(
                    value = confirmWordInput,
                    onValueChange = { confirmWordInput = it },
                    label = { Text("Onaylamak için SİL yazın", fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                    placeholder = { Text("SİL", fontSize = 13.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = if (isConfirmWordValid) CommDesignTokens.Emerald else CommDesignTokens.Rose,
                        unfocusedBorderColor = if (isConfirmWordValid) CommDesignTokens.Emerald else CommDesignTokens.cardBorder(isDarkTheme)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("clear_history_confirm_input")
                )
            }

            HorizontalDivider(color = CommDesignTokens.cardBorder(isDarkTheme))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(13.dp),
                    border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                    modifier = Modifier
                        .weight(0.8f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Vazgeç", fontWeight = FontWeight.Bold, color = secondaryText)
                }
                CommGradientActionButton(
                    text = "Kalıcı Sıfırla",
                    icon = Icons.Default.DeleteForever,
                    gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                    enabled = canConfirmDelete,
                    onClick = { onConfirm(alsoCancelActiveLoans) },
                    modifier = Modifier
                        .weight(1.45f)
                        .testTag("confirm_clear_reading_history_button")
                )
            }
        }
    }
}
