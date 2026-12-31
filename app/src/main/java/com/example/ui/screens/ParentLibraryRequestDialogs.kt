package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.Book
import com.example.data.model.LibraryBookRequest
import com.example.data.model.ReadingRecord
import com.example.data.model.Student
import com.example.data.model.StudentReadingSummary
import com.example.ui.theme.BirizGold
import com.example.util.LibraryPersistenceHelper
import com.example.util.LibraryRequestPersistenceHelper
import com.example.util.TurkishTextHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun parseTurkishDateToMillis(dateStr: String): Long? {
    val trimmed = dateStr.trim()
    if (trimmed.isBlank()) return null
    return try {
        val sdf = SimpleDateFormat("dd.MM.yyyy", Locale("tr")).apply { isLenient = false }
        sdf.parse(trimmed)?.time
    } catch (_: Exception) {
        null
    }
}

/**
 * Veli > Öğrenci Yeni Kitap Girişi & Okumaya Başlama Talebi Diyaloğu.
 * Kitap sınıf kitaplığında zaten kayıtlıysa adı, yazarı ve sayfa sayısı otomatik dolar
 * ve sayfa sayısı veli tarafından değiştirilemez (salt okunur / kilitli).
 */
@Composable
internal fun ParentAddBookRequestDialog(
    student: Student,
    classBooks: List<Book>,
    studentRecords: List<ReadingRecord> = emptyList(),
    readingSummary: StudentReadingSummary? = null,
    existingRequests: List<LibraryBookRequest>,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (bookName: String, author: String, pageCount: Int, startDateMs: Long) -> Unit
) {
    val todayMs = remember { System.currentTimeMillis() }
    val minStartDateMs = remember(todayMs) {
        LibraryRequestPersistenceHelper.subtractOneCalendarMonthStart(todayMs)
    }
    val todayDateStr = remember(todayMs) { SimpleDateFormat("dd.MM.yyyy", Locale("tr")).format(Date(todayMs)) }
    var bookName by remember { mutableStateOf("") }
    var author by remember { mutableStateOf("") }
    var pageCountStr by remember { mutableStateOf("") }
    var startDateStr by remember { mutableStateOf(todayDateStr) }

    val matchedBook = remember(bookName, classBooks) {
        LibraryRequestPersistenceHelper.findMatchingLibraryBook(classBooks, bookName)
    }

    LaunchedEffect(matchedBook?.id) {
        if (matchedBook != null) {
            author = matchedBook.author
            pageCountStr = matchedBook.pageCount.toString()
        }
    }

    val bookSuggestions = remember(bookName, classBooks, matchedBook) {
        val query = bookName.trim()
        if (query.length < 2) emptyList() else {
            classBooks
                .filter { b ->
                    b.id != matchedBook?.id &&
                        TurkishTextHelper.toTurkishUpperCase(b.name).contains(TurkishTextHelper.toTurkishUpperCase(query))
                }
                .distinctBy { TurkishTextHelper.toTurkishUpperCase(it.name.trim()) }
                .take(4)
        }
    }

    val startDateMs = remember(startDateStr) { parseTurkishDateToMillis(startDateStr) }
    val effectivePageCount = matchedBook?.pageCount ?: (pageCountStr.toIntOrNull() ?: 0)
    val previousReadCount = remember(readingSummary, studentRecords, student.id, matchedBook?.id, matchedBook?.name, bookName) {
        LibraryPersistenceHelper.countPreviousReadsForBookWithSummary(
            summary = readingSummary,
            records = studentRecords,
            studentId = student.id,
            bookId = matchedBook?.id,
            bookName = matchedBook?.name ?: bookName
        )
    }
    val validation = remember(student.id, bookName, author, effectivePageCount, startDateMs, classBooks, existingRequests, todayMs) {
        if (startDateMs == null) {
            null
        } else {
            LibraryRequestPersistenceHelper.validateStartBookRequest(
                studentId = student.id,
                rawBookName = bookName,
                rawAuthor = author,
                enteredPageCount = effectivePageCount,
                startDateMs = startDateMs,
                classBooks = classBooks,
                existingRequests = existingRequests,
                nowMs = todayMs
            )
        }
    }

    val canSubmit = validation?.isValid == true && startDateMs != null
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)
    val cardBorder = CommDesignTokens.cardBorder(isDarkTheme)
    val brandAccent = if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanTeal

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .padding(horizontal = 14.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            val maxDialogHeight = maxHeight * 0.90f

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .heightIn(max = maxDialogHeight),
                shape = RoundedCornerShape(24.dp),
                color = CommDesignTokens.dialogSurface(isDarkTheme),
                border = BorderStroke(1.dp, cardBorder),
                shadowElevation = 10.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    CommGradientDialogHeader(
                        title = "Yeni Kitap Girişi",
                        subtitle = student.fullName,
                        icon = Icons.Default.MenuBook,
                        gradient = CommDesignTokens.heroGradient(isDarkTheme),
                        onDismiss = onDismiss
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // 1. Kitap Adı + Kitaplık Önerileri
                        Column {
                            OutlinedTextField(
                                value = bookName,
                                onValueChange = { bookName = it },
                                label = { Text("Kitabın Adı *", fontWeight = FontWeight.SemiBold) },
                                placeholder = { Text("Örn: Küçük Prens", fontSize = 12.sp) },
                                leadingIcon = {
                                    Icon(Icons.Default.Book, contentDescription = null, tint = brandAccent, modifier = Modifier.size(19.dp))
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(13.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = brandAccent,
                                    unfocusedBorderColor = cardBorder,
                                    focusedLabelColor = brandAccent,
                                    focusedTextColor = primaryText,
                                    unfocusedTextColor = primaryText
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("parent_book_request_name_input")
                            )

                            if (bookSuggestions.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    bookSuggestions.forEach { suggestedBook ->
                                        val suggestedPrevCount = LibraryPersistenceHelper.countPreviousReadsForBookWithSummary(
                                            summary = readingSummary,
                                            records = studentRecords,
                                            studentId = student.id,
                                            bookId = suggestedBook.id,
                                            bookName = suggestedBook.name
                                        )
                                        val chipAccent = if (suggestedPrevCount > 0) CommDesignTokens.CoralAmber else CommDesignTokens.Sky
                                        Surface(
                                            onClick = {
                                                bookName = suggestedBook.name
                                                author = suggestedBook.author
                                                pageCountStr = suggestedBook.pageCount.toString()
                                            },
                                            shape = RoundedCornerShape(11.dp),
                                            color = chipAccent.copy(alpha = if (isDarkTheme) 0.22f else 0.11f),
                                            border = BorderStroke(1.dp, chipAccent.copy(alpha = 0.45f)),
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Text(
                                                text = if (suggestedPrevCount > 0) {
                                                    "${suggestedBook.name} • ${suggestedBook.pageCount}s (Okudu)"
                                                } else {
                                                    "${suggestedBook.name} • ${suggestedBook.pageCount}s"
                                                },
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = chipAccent,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            if (matchedBook != null) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(11.dp),
                                    color = CommDesignTokens.Turquoise.copy(alpha = if (isDarkTheme) 0.20f else 0.10f),
                                    border = BorderStroke(1.dp, CommDesignTokens.Turquoise.copy(alpha = 0.55f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Lock,
                                            contentDescription = "Kitaplıktan kilitli bilgi",
                                            tint = brandAccent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Kitaplıkta kayıtlı (#${matchedBook.registrationNo}) • Sayfa sayısı kilitli",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = brandAccent
                                        )
                                    }
                                }
                            }
                        }

                        // 2. Sayfa Sayısı (Kayıtlı kitapta KİLİTLİ)
                        val isLockedFromLibrary = matchedBook != null
                        Column {
                            OutlinedTextField(
                                value = if (isLockedFromLibrary) matchedBook!!.pageCount.toString() else pageCountStr,
                                onValueChange = { input ->
                                    if (!isLockedFromLibrary) {
                                        pageCountStr = input.filter { ch -> ch.isDigit() }
                                    }
                                },
                                readOnly = isLockedFromLibrary,
                                label = {
                                    Text(
                                        text = if (isLockedFromLibrary) "Sayfa Sayısı (Kilitli)" else "Sayfa Sayısı *",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                },
                                placeholder = { Text("Örn: 80", fontSize = 12.sp) },
                                leadingIcon = {
                                    Icon(Icons.Default.AutoStories, contentDescription = null, tint = CommDesignTokens.Amber, modifier = Modifier.size(19.dp))
                                },
                                trailingIcon = if (isLockedFromLibrary) {
                                    {
                                        Icon(
                                            imageVector = Icons.Default.Lock,
                                            contentDescription = "Değiştirilemez",
                                            tint = brandAccent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                } else null,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = RoundedCornerShape(13.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = brandAccent,
                                    unfocusedBorderColor = if (isLockedFromLibrary) brandAccent.copy(alpha = 0.45f) else cardBorder,
                                    unfocusedContainerColor = if (isLockedFromLibrary) brandAccent.copy(alpha = 0.08f) else Color.Transparent,
                                    focusedContainerColor = if (isLockedFromLibrary) brandAccent.copy(alpha = 0.08f) else Color.Transparent,
                                    focusedTextColor = primaryText,
                                    unfocusedTextColor = primaryText
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("parent_book_request_pages_input")
                            )

                            if (previousReadCount > 0) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = CommDesignTokens.CoralAmber.copy(alpha = if (isDarkTheme) 0.22f else 0.10f),
                                    border = BorderStroke(1.dp, CommDesignTokens.CoralAmber.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("parent_add_book_repeat_read_notice")
                                ) {
                                    Text(
                                        text = "Daha önce ${previousReadCount}x okudu • Tekrar okumada 0 ★ verilir",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF9A3412),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                    )
                                }
                            } else if (effectivePageCount > 0) {
                                val stars = LibraryPersistenceHelper.calculateReadingStars(effectivePageCount)
                                Spacer(modifier = Modifier.height(5.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = BirizGold.copy(alpha = if (isDarkTheme) 0.20f else 0.14f),
                                    border = BorderStroke(1.dp, BirizGold.copy(alpha = 0.55f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "★ Tamamlanınca +$stars Kitap Kurdu yıldızı",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFB45309),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        // 3. Yazar Adı
                        OutlinedTextField(
                            value = if (isLockedFromLibrary) matchedBook!!.author else author,
                            onValueChange = { if (!isLockedFromLibrary) author = it },
                            readOnly = isLockedFromLibrary,
                            label = {
                                Text(
                                    text = if (isLockedFromLibrary) "Yazar (Kitaplıktan)" else "Yazar (İsteğe bağlı)",
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            placeholder = { Text("Yazar adı...", fontSize = 12.sp) },
                            leadingIcon = {
                                Icon(Icons.Default.PersonOutline, contentDescription = null, tint = secondaryText, modifier = Modifier.size(19.dp))
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(13.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = brandAccent,
                                unfocusedBorderColor = cardBorder,
                                focusedTextColor = primaryText,
                                unfocusedTextColor = primaryText
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        // 4. Okumaya Başlama Tarihi
                        BirizDatePickerField(
                            label = "Başlama Tarihi *",
                            dateStr = startDateStr,
                            onDateChange = { startDateStr = it },
                            isDarkTheme = isDarkTheme,
                            minDateMs = minStartDateMs,
                            maxDateMs = todayMs
                        )

                        val startDateError = remember(startDateMs, minStartDateMs, todayMs) {
                            when {
                                startDateMs == null -> "Geçerli bir tarih seçin (gg.aa.yyyy)."
                                LibraryRequestPersistenceHelper.normalizeCalendarDayStart(startDateMs) >
                                    LibraryRequestPersistenceHelper.normalizeCalendarDayStart(todayMs) ->
                                    "Başlama tarihi bugünden ileri bir tarih olamaz."
                                LibraryRequestPersistenceHelper.normalizeCalendarDayStart(startDateMs) <
                                    minStartDateMs ->
                                    "Başlama tarihi bugünden en fazla 1 ay önce olabilir."
                                else -> null
                            }
                        }
                        val showError = when {
                            startDateError != null -> startDateError
                            bookName.isNotBlank() && validation != null && !validation.isValid &&
                                (matchedBook != null || pageCountStr.isNotBlank()) -> validation.errorMessage
                            else -> null
                        }
                        if (!showError.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(11.dp),
                                color = CommDesignTokens.Rose.copy(alpha = if (isDarkTheme) 0.22f else 0.10f),
                                border = BorderStroke(1.dp, CommDesignTokens.Rose.copy(alpha = 0.50f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = showError,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDarkTheme) Color(0xFFFCA5A5) else Color(0xFFB91C1C),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = cardBorder.copy(alpha = 0.7f))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(13.dp),
                            border = BorderStroke(1.dp, cardBorder),
                            modifier = Modifier
                                .weight(0.9f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Vazgeç", fontWeight = FontWeight.Bold, color = secondaryText)
                        }

                        CommGradientActionButton(
                            text = "Öğretmene Gönder",
                            icon = Icons.AutoMirrored.Filled.Send,
                            gradient = CommDesignTokens.primaryActionGradient(isDarkTheme),
                            enabled = canSubmit,
                            onClick = {
                                if (canSubmit && startDateMs != null) {
                                    onSubmit(
                                        matchedBook?.name ?: bookName.trim(),
                                        matchedBook?.author ?: author.trim(),
                                        effectivePageCount,
                                        startDateMs
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1.45f)
                                .testTag("parent_submit_book_request_button")
                        )
                    }
                }
            }
        }
    }
}

/**
 * Veli > Okumakta Olunan Kitap İçin 'Kitap Bitti' Talebi Diyaloğu.
 */
@Composable
internal fun ParentFinishBookRequestDialog(
    student: Student,
    book: Book,
    startDateMs: Long,
    studentRecords: List<ReadingRecord> = emptyList(),
    readingSummary: StudentReadingSummary? = null,
    existingRequests: List<LibraryBookRequest>,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (endDateMs: Long) -> Unit
) {
    val dateFmt = remember { SimpleDateFormat("dd.MM.yyyy", Locale("tr")) }
    val todayMs = remember { System.currentTimeMillis() }
    val todayDateStr = remember(todayMs) { dateFmt.format(Date(todayMs)) }
    var endDateStr by remember { mutableStateOf(todayDateStr) }

    val endDateMs = remember(endDateStr) { parseTurkishDateToMillis(endDateStr) }
    val validation = remember(student.id, book.id, startDateMs, endDateMs, existingRequests, todayMs) {
        if (endDateMs == null) null else {
            LibraryRequestPersistenceHelper.validateFinishBookRequest(
                studentId = student.id,
                book = book,
                startDateMs = startDateMs,
                endDateMs = endDateMs,
                existingRequests = existingRequests,
                nowMs = todayMs
            )
        }
    }

    val previousReadCount = remember(readingSummary, studentRecords, student.id, book.id, book.name) {
        LibraryPersistenceHelper.countPreviousReadsForBookWithSummary(
            summary = readingSummary,
            records = studentRecords,
            studentId = student.id,
            bookId = book.id,
            bookName = book.name
        )
    }
    val expectedStars = remember(book.pageCount, previousReadCount) {
        if (previousReadCount > 0) 0 else LibraryPersistenceHelper.calculateReadingStars(book.pageCount)
    }
    val canSubmit = validation?.isValid == true && endDateMs != null
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)
    val cardBorder = CommDesignTokens.cardBorder(isDarkTheme)
    val subtleBg = CommDesignTokens.subtleSurface(isDarkTheme)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 500.dp)
                    .heightIn(max = maxHeight * 0.85f),
                shape = RoundedCornerShape(24.dp),
                color = CommDesignTokens.dialogSurface(isDarkTheme),
                border = BorderStroke(1.dp, cardBorder),
                shadowElevation = 10.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    CommGradientDialogHeader(
                        title = "Kitap Bitti Bildirimi",
                        subtitle = student.fullName,
                        icon = Icons.Default.CheckCircle,
                        gradient = CommDesignTokens.emeraldGradient(isDarkTheme),
                        onDismiss = onDismiss
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Kitap Özet Kartı
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = subtleBg,
                            border = BorderStroke(1.dp, cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = TurkishTextHelper.toTurkishTitleCase(book.name),
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = primaryText
                                )
                                Text(
                                    text = "${book.pageCount} syf • Başlama: ${dateFmt.format(Date(startDateMs))}",
                                    fontSize = 11.5.sp,
                                    color = secondaryText
                                )
                                if (previousReadCount > 0) {
                                    Surface(
                                        shape = RoundedCornerShape(9.dp),
                                        color = CommDesignTokens.CoralAmber.copy(alpha = if (isDarkTheme) 0.22f else 0.10f),
                                        border = BorderStroke(1.dp, CommDesignTokens.CoralAmber.copy(alpha = 0.45f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("parent_finish_book_repeat_read_notice")
                                    ) {
                                        Text(
                                            text = "Daha önce ${previousReadCount}x okudu • Tekrar okumada 0 ★ verilir",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF9A3412),
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                        )
                                    }
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(9.dp),
                                        color = BirizGold.copy(alpha = if (isDarkTheme) 0.20f else 0.14f),
                                        border = BorderStroke(1.dp, BirizGold.copy(alpha = 0.55f))
                                    ) {
                                        Text(
                                            text = "★ Onaylanınca +$expectedStars Kitap Kurdu yıldızı",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isDarkTheme) Color(0xFFFCD34D) else Color(0xFFB45309),
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Bitiş Tarihi Seçici
                        BirizDatePickerField(
                            label = "Bitiş Tarihi *",
                            dateStr = endDateStr,
                            onDateChange = { endDateStr = it },
                            isDarkTheme = isDarkTheme,
                            minDateMs = startDateMs.takeIf { it > 0L },
                            maxDateMs = todayMs
                        )

                        val errorText = when {
                            endDateMs == null -> "Geçerli bir bitiş tarihi girin (gg.aa.yyyy)."
                            validation != null && !validation.isValid -> validation.errorMessage
                            else -> null
                        }
                        if (!errorText.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(11.dp),
                                color = CommDesignTokens.Rose.copy(alpha = if (isDarkTheme) 0.22f else 0.10f),
                                border = BorderStroke(1.dp, CommDesignTokens.Rose.copy(alpha = 0.50f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = errorText,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDarkTheme) Color(0xFFFCA5A5) else Color(0xFFB91C1C),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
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
                                border = BorderStroke(1.dp, cardBorder),
                                modifier = Modifier
                                    .weight(0.9f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Vazgeç", fontWeight = FontWeight.Bold, color = secondaryText)
                            }

                            CommGradientActionButton(
                                text = "Öğretmene Gönder",
                                icon = Icons.AutoMirrored.Filled.Send,
                                gradient = CommDesignTokens.emeraldGradient(isDarkTheme),
                                enabled = canSubmit,
                                onClick = {
                                    if (canSubmit && endDateMs != null) {
                                        onSubmit(endDateMs)
                                    }
                                },
                                modifier = Modifier
                                    .weight(1.45f)
                                    .testTag("parent_submit_finish_request_button")
                            )
                        }
                    }
                }
            }
        }
    }
}
