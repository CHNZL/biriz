package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.Book
import com.example.data.model.LibraryBookRequest
import com.example.data.model.LibraryRequestStatus
import com.example.data.model.LibraryRequestType
import com.example.data.model.ReadingRecord
import com.example.data.model.Student
import com.example.ui.theme.BirizGold
import com.example.util.LibraryPersistenceHelper
import com.example.util.LibraryRequestPersistenceHelper
import com.example.util.TurkishTextHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class LibraryRequestFilter(val label: String) {
    PENDING("Bekleyenler"),
    APPROVED("Onaylananlar"),
    REJECTED("Reddedilenler"),
    ALL("Tümü")
}

/**
 * LazyColumn öğe anahtarını hem talep durumu hem kimliğiyle oluşturur.
 * Böylece "Tümü" filtresinde en üstteki bekleyen talep onaylanıp aşağıdaki onaylananlar
 * bölümüne geçtiğinde Compose scroll konumunu onaylananlara sıçratmaz; sırada bekleyen
 * diğer taleplerin üzerinde kalır.
 */
internal fun libraryRequestListItemKey(request: LibraryBookRequest): String {
    return "${request.status.name}_${request.id}"
}

/**
 * Öğretmen Kitaplık > Veli Kitap İstekleri Onay Merkezi.
 */
@Composable
internal fun LibraryRequestsManagementView(
    requests: List<LibraryBookRequest>,
    books: List<Book>,
    students: List<Student>,
    records: List<ReadingRecord> = emptyList(),
    isDarkTheme: Boolean,
    pendingOutboxCount: Int = 0,
    needsQuotaRecovery: Boolean = false,
    isQuotaCoolingDown: Boolean = false,
    isSyncing: Boolean = false,
    syncStatusBanner: String? = null,
    lastActionFeedback: Pair<Boolean, String>? = null,
    onSyncNowClick: () -> Unit = {},
    onDismissFeedback: () -> Unit = {},
    onApprove: (LibraryBookRequest) -> Unit,
    onReject: (LibraryBookRequest, String) -> Unit
) {
    var activeFilter by remember { mutableStateOf(LibraryRequestFilter.PENDING) }
    var requestToReject by remember { mutableStateOf<LibraryBookRequest?>(null) }
    var lastActionAtMs by remember { mutableLongStateOf(0L) }
    val listState = rememberLazyListState()

    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)
    val mutedText = CommDesignTokens.mutedText(isDarkTheme)
    val cardBg = CommDesignTokens.cardSurface(isDarkTheme)
    val cardBorder = CommDesignTokens.cardBorder(isDarkTheme)
    val brandAccent = if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanTeal

    val pendingCount = remember(requests) { requests.count { it.status == LibraryRequestStatus.PENDING } }
    val approvedCount = remember(requests) { requests.count { it.status == LibraryRequestStatus.APPROVED } }
    val rejectedCount = remember(requests) { requests.count { it.status == LibraryRequestStatus.REJECTED } }

    val filteredRequests = remember(requests, activeFilter) {
        val base = when (activeFilter) {
            LibraryRequestFilter.PENDING -> requests.filter { it.status == LibraryRequestStatus.PENDING }
            LibraryRequestFilter.APPROVED -> requests.filter { it.status == LibraryRequestStatus.APPROVED }
            LibraryRequestFilter.REJECTED -> requests.filter { it.status == LibraryRequestStatus.REJECTED }
            LibraryRequestFilter.ALL -> requests
        }
        base.sortedWith(
            compareBy<LibraryBookRequest> {
                when (it.status) {
                    LibraryRequestStatus.PENDING -> 0
                    LibraryRequestStatus.APPROVED -> 1
                    LibraryRequestStatus.REJECTED -> 2
                }
            }.thenByDescending { it.reviewedAt ?: it.createdAt }
        )
    }

    LaunchedEffect(activeFilter) {
        listState.scrollToItem(0)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("teacher_library_requests_root")
    ) {
        // Canlı Ocean-Teal Hero Panel + 4 Durum Sekmesi + Yenile
        val selectFilter: (LibraryRequestFilter) -> Unit = { target ->
            activeFilter = target
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.Transparent,
            shadowElevation = if (isDarkTheme) 0.dp else 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CommDesignTokens.heroGradient(isDarkTheme))
                    .drawBehind {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.08f),
                            radius = size.height * 0.72f,
                            center = Offset(size.width * 0.92f, size.height * 0.14f)
                        )
                        drawCircle(
                            color = CommDesignTokens.TurquoiseGlow.copy(alpha = 0.09f),
                            radius = size.height * 0.50f,
                            center = Offset(size.width * 0.10f, size.height * 0.96f)
                        )
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Veli Kitap İstekleri",
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when (activeFilter) {
                                LibraryRequestFilter.PENDING -> "Bekleyen ($pendingCount)"
                                LibraryRequestFilter.APPROVED -> "Onaylanan ($approvedCount)"
                                LibraryRequestFilter.REJECTED -> "Reddedilen ($rejectedCount)"
                                LibraryRequestFilter.ALL -> "Tümü (${requests.size})"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.80f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("library_request_active_filter_hint")
                        )
                    }

                    CommIconActionButton(
                        icon = Icons.Default.Refresh,
                        contentDescription = if (isSyncing) "Kontrol ediliyor" else "İstekleri yenile",
                        onClick = onSyncNowClick,
                        enabled = !isSyncing,
                        tint = Color.White,
                        containerColor = Color.White.copy(alpha = 0.18f),
                        borderColor = Color.White.copy(alpha = 0.28f),
                        modifier = Modifier.testTag("btn_refresh_library_requests")
                    )
                }

                // 4'lü Erişilebilir Durum Sekmeleri
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RequestSummaryChip(
                        title = "Bekleyen",
                        count = pendingCount,
                        dotColor = Color(0xFFFBBF24),
                        isSelected = activeFilter == LibraryRequestFilter.PENDING,
                        onClick = { selectFilter(LibraryRequestFilter.PENDING) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("library_request_filter_pending")
                    )
                    RequestSummaryChip(
                        title = "Onaylı",
                        count = approvedCount,
                        dotColor = Color(0xFF34D399),
                        isSelected = activeFilter == LibraryRequestFilter.APPROVED,
                        onClick = { selectFilter(LibraryRequestFilter.APPROVED) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("library_request_filter_approved")
                    )
                    RequestSummaryChip(
                        title = "Red",
                        count = rejectedCount,
                        dotColor = Color(0xFFFB7185),
                        isSelected = activeFilter == LibraryRequestFilter.REJECTED,
                        onClick = { selectFilter(LibraryRequestFilter.REJECTED) },
                        modifier = Modifier
                            .weight(0.92f)
                            .testTag("library_request_filter_rejected")
                    )
                    RequestSummaryChip(
                        title = "Tümü",
                        count = requests.size,
                        dotColor = Color(0xFF67E8F9),
                        isSelected = activeFilter == LibraryRequestFilter.ALL,
                        onClick = { selectFilter(LibraryRequestFilter.ALL) },
                        modifier = Modifier
                            .weight(0.92f)
                            .testTag("library_request_filter_all")
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Kota Geri Kazanımı / Giden Kutusu Eşitleme Bandı
        val showSyncBanner = pendingOutboxCount > 0 || needsQuotaRecovery || isQuotaCoolingDown || !syncStatusBanner.isNullOrBlank()
        if (showSyncBanner) {
            val isWarningBanner = pendingOutboxCount > 0 || needsQuotaRecovery || isQuotaCoolingDown
            val bannerAccent = if (isWarningBanner) CommDesignTokens.CoralAmber else CommDesignTokens.Sky
            val bannerMessage = when {
                pendingOutboxCount > 0 && needsQuotaRecovery ->
                    "$pendingOutboxCount işlem sırada; kota yenilenince eşitlenecek."
                pendingOutboxCount > 0 ->
                    "$pendingOutboxCount işlem bulut eşitlemesi bekliyor."
                needsQuotaRecovery || isQuotaCoolingDown ->
                    "Kota yenilenince kaçırılan talepler otomatik getirilecek."
                else -> syncStatusBanner.orEmpty()
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = bannerAccent.copy(alpha = if (isDarkTheme) 0.18f else 0.10f),
                border = BorderStroke(1.dp, bannerAccent.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .testTag("library_request_quota_sync_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 11.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = bannerAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = bannerMessage,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = primaryText,
                        lineHeight = 15.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        onClick = onSyncNowClick,
                        enabled = !isSyncing,
                        shape = RoundedCornerShape(10.dp),
                        color = bannerAccent,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_sync_library_requests_now")
                    ) {
                        Text(
                            text = if (isSyncing) "..." else "Eşitle",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        // Son onay/red aksiyonunun anlık geri bildirim şeridi
        if (lastActionFeedback != null && lastActionFeedback.second.isNotBlank()) {
            val (ok, msg) = lastActionFeedback
            val fbAccent = if (ok) CommDesignTokens.Emerald else CommDesignTokens.Rose
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = fbAccent.copy(alpha = if (isDarkTheme) 0.20f else 0.10f),
                border = BorderStroke(1.dp, fbAccent.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .testTag("library_request_action_feedback_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = msg,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = fbAccent,
                        lineHeight = 15.sp,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onDismissFeedback,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = "Kapat",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = mutedText
                        )
                    }
                }
            }
        }

        // Talep Listesi
        if (filteredRequests.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = CommDesignTokens.Emerald.copy(alpha = 0.14f),
                            modifier = Modifier.size(56.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.DoneAll,
                                    contentDescription = null,
                                    tint = CommDesignTokens.Emerald,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                        Text(
                            text = when (activeFilter) {
                                LibraryRequestFilter.PENDING -> "Bekleyen istek yok"
                                LibraryRequestFilter.APPROVED -> "Onaylanan istek yok"
                                LibraryRequestFilter.REJECTED -> "Reddedilen istek yok"
                                LibraryRequestFilter.ALL -> "Henüz kitap isteği yok"
                            },
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = primaryText,
                            textAlign = TextAlign.Center
                        )
                        if (activeFilter != LibraryRequestFilter.ALL && requests.isNotEmpty()) {
                            Surface(
                                onClick = { activeFilter = LibraryRequestFilter.ALL },
                                shape = RoundedCornerShape(12.dp),
                                color = brandAccent.copy(alpha = if (isDarkTheme) 0.22f else 0.12f),
                                border = BorderStroke(1.dp, brandAccent.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("btn_show_all_library_requests")
                            ) {
                                Text(
                                    text = "Tüm Talepler (${requests.size})",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = brandAccent,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("teacher_library_requests_list"),
                contentPadding = PaddingValues(bottom = 22.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredRequests, key = { libraryRequestListItemKey(it) }) { req ->
                    val matchedBook = remember(books, req.existingBookId, req.bookName) {
                        books.firstOrNull { !req.existingBookId.isNullOrBlank() && it.id == req.existingBookId }
                            ?: LibraryRequestPersistenceHelper.findMatchingLibraryBook(books, req.bookName)
                    }
                    val matchedStudent = remember(students, req.studentId) {
                        students.firstOrNull { it.id == req.studentId }
                    }
                    val previousReadCount = remember(records, req.studentId, matchedBook?.id, req.existingBookId, req.bookName) {
                        LibraryPersistenceHelper.countPreviousReadsForBook(
                            records = records,
                            studentId = req.studentId,
                            bookId = matchedBook?.id ?: req.existingBookId,
                            bookName = matchedBook?.name ?: req.bookName
                        )
                    }

                    TeacherLibraryRequestCard(
                        request = req,
                        matchedBook = matchedBook,
                        matchedStudent = matchedStudent,
                        previousReadCount = previousReadCount,
                        isDarkTheme = isDarkTheme,
                        cardBg = cardBg,
                        cardBorder = cardBorder,
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        mutedText = mutedText,
                        onApprove = {
                            val now = System.currentTimeMillis()
                            if (now - lastActionAtMs < 450L) return@TeacherLibraryRequestCard
                            lastActionAtMs = now
                            onApprove(req)
                        },
                        onRejectClick = {
                            val now = System.currentTimeMillis()
                            if (now - lastActionAtMs < 300L) return@TeacherLibraryRequestCard
                            requestToReject = req
                        }
                    )
                }
            }
        }
    }

    if (requestToReject != null) {
        RejectLibraryRequestDialog(
            request = requestToReject!!,
            isDarkTheme = isDarkTheme,
            onDismiss = { requestToReject = null },
            onConfirmReject = { reason ->
                val target = requestToReject!!
                requestToReject = null
                lastActionAtMs = System.currentTimeMillis()
                onReject(target, reason)
            }
        )
    }
}

@Composable
private fun RequestSummaryChip(
    title: String,
    count: Int,
    dotColor: Color,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) Color.White.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.11f),
        border = BorderStroke(
            width = if (isSelected) 1.6.dp else 1.dp,
            color = if (isSelected) dotColor else Color.White.copy(alpha = 0.20f)
        ),
        modifier = modifier
            .heightIn(min = 54.dp)
            .semantics {
                role = Role.Tab
                selected = isSelected
                contentDescription = if (isSelected) {
                    "$title: $count talep, seçili sekme."
                } else {
                    "$title: $count talep. Görmek için dokunun."
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Text(
                    text = count.toString(),
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White
                )
            }
            Text(
                text = title,
                fontSize = 10.sp,
                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = if (isSelected) Color.White else Color.White.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TeacherLibraryRequestCard(
    request: LibraryBookRequest,
    matchedBook: Book?,
    matchedStudent: Student?,
    previousReadCount: Int = 0,
    isDarkTheme: Boolean,
    cardBg: Color,
    cardBorder: Color,
    primaryText: Color,
    secondaryText: Color,
    mutedText: Color,
    onApprove: () -> Unit,
    onRejectClick: () -> Unit
) {
    val dateFmt = remember { SimpleDateFormat("dd.MM.yyyy", Locale("tr")) }
    val dateTimeFmt = remember { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("tr")) }
    val isFinish = request.requestType == LibraryRequestType.FINISH_BOOK
    val isExistingLibraryBook = matchedBook != null || !request.existingBookId.isNullOrBlank()
    val resolvedStudentName = matchedStudent?.fullName?.takeIf { it.isNotBlank() } ?: request.studentName
    val resolvedStudentNumber = matchedStudent?.studentNumber?.takeIf { it.isNotBlank() } ?: request.studentNumber
    val isGirl = matchedStudent?.gender.equals("KIZ", ignoreCase = true)
    val resolvedPages = matchedBook?.pageCount?.takeIf { it > 0 } ?: request.pageCount
    val isRepeatRead = if (request.status == LibraryRequestStatus.PENDING) {
        previousReadCount > 0
    } else {
        request.earnedStarsPreview == 0
    }
    val expectedStars = if (isRepeatRead) {
        0
    } else if (request.earnedStarsPreview > 0) {
        request.earnedStarsPreview
    } else {
        LibraryPersistenceHelper.calculateReadingStars(resolvedPages)
    }

    val typeBadgeColor = when {
        isFinish -> CommDesignTokens.Emerald
        isExistingLibraryBook -> CommDesignTokens.Sky
        else -> Color(0xFF7C3AED)
    }
    val typeBadgeLabel = when {
        isFinish -> "Kitap Bitti"
        isExistingLibraryBook -> "Kitaplıktan Okuma"
        else -> "Yeni Kitap"
    }

    val ribbonColor = when (request.status) {
        LibraryRequestStatus.PENDING -> typeBadgeColor
        LibraryRequestStatus.APPROVED -> CommDesignTokens.Emerald
        LibraryRequestStatus.REJECTED -> CommDesignTokens.Rose
    }

    val subtleBg = CommDesignTokens.subtleSurface(isDarkTheme)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = cardBg,
        border = BorderStroke(
            width = if (request.status == LibraryRequestStatus.PENDING) 1.2.dp else 1.dp,
            color = if (request.status == LibraryRequestStatus.PENDING) ribbonColor.copy(alpha = 0.45f) else cardBorder
        ),
        shadowElevation = if (request.status == LibraryRequestStatus.PENDING && !isDarkTheme) 2.5.dp else 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("teacher_library_request_card_${request.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            // 4.dp Sol Semantik Durum Şeridi
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(ribbonColor)
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(14.dp)
            ) {
                // Üst Satır: Talep Türü + Durum Rozeti
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = typeBadgeColor.copy(alpha = if (isDarkTheme) 0.24f else 0.12f),
                        border = BorderStroke(1.dp, typeBadgeColor.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = typeBadgeLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = typeBadgeColor,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }

                    val (statusColor, statusText) = when (request.status) {
                        LibraryRequestStatus.PENDING -> CommDesignTokens.Amber to "Bekliyor"
                        LibraryRequestStatus.APPROVED -> CommDesignTokens.Emerald to "Onaylandı"
                        LibraryRequestStatus.REJECTED -> CommDesignTokens.Rose to "Reddedildi"
                    }

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = statusColor.copy(alpha = if (isDarkTheme) 0.22f else 0.12f)
                    ) {
                        Text(
                            text = statusText,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Öğrenci & Veli Bilgisi
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isGirl) CommDesignTokens.PinkParent.copy(alpha = if (isDarkTheme) 0.25f else 0.13f)
                                else CommDesignTokens.Sky.copy(alpha = if (isDarkTheme) 0.25f else 0.13f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = resolvedStudentNumber.ifBlank { "•" },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            color = if (isGirl) CommDesignTokens.PinkParent else CommDesignTokens.Sky
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = resolvedStudentName,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${request.parentName.ifBlank { "Veli" }} • ${dateTimeFmt.format(Date(request.createdAt))}",
                            fontSize = 11.sp,
                            color = secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Kitap Detay Paneli
                Surface(
                    shape = RoundedCornerShape(13.dp),
                    color = subtleBg,
                    border = BorderStroke(1.dp, cardBorder.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(11.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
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
                                    imageVector = Icons.Default.MenuBook,
                                    contentDescription = null,
                                    tint = CommDesignTokens.Turquoise,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(7.dp))
                                Text(
                                    text = TurkishTextHelper.toTurkishTitleCase(request.bookName),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = primaryText,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (matchedBook != null) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(7.dp),
                                    color = CommDesignTokens.Sky.copy(alpha = if (isDarkTheme) 0.25f else 0.13f)
                                ) {
                                    Text(
                                        text = "#${matchedBook.registrationNo}",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = CommDesignTokens.Sky,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        if (request.author.isNotBlank()) {
                            Text(
                                text = TurkishTextHelper.toTurkishTitleCase(request.author),
                                fontSize = 11.5.sp,
                                color = secondaryText
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val dateSummary = if (isFinish) {
                                val startText = if (request.startDate > 0L) dateFmt.format(Date(request.startDate)) else "-"
                                val endText = request.endDate?.takeIf { it > 0L }?.let { dateFmt.format(Date(it)) } ?: "-"
                                "$resolvedPages syf • $startText → $endText"
                            } else {
                                val startText = if (request.startDate > 0L) dateFmt.format(Date(request.startDate)) else "-"
                                "$resolvedPages syf • Başlama: $startText"
                            }
                            Text(
                                text = dateSummary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = secondaryText,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = if (isRepeatRead) {
                                    cardBorder.copy(alpha = 0.55f)
                                } else {
                                    BirizGold.copy(alpha = 0.18f)
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isRepeatRead) mutedText.copy(alpha = 0.45f) else BirizGold
                                )
                            ) {
                                Text(
                                    text = if (isRepeatRead) "Tekrar • 0 ★" else "+$expectedStars ★",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isRepeatRead) secondaryText else (if (isDarkTheme) Color(0xFFFCD34D) else Color(0xFFB45309)),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        if (request.status == LibraryRequestStatus.PENDING && previousReadCount > 0) {
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = CommDesignTokens.CoralAmber.copy(alpha = if (isDarkTheme) 0.22f else 0.10f),
                                border = BorderStroke(1.dp, CommDesignTokens.CoralAmber.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Daha önce ${previousReadCount}x okudu • Tekrar okumada 0 ★ verilir",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF9A3412),
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                // Reddetme Notu
                if (request.status == LibraryRequestStatus.REJECTED && request.rejectionReason.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = CommDesignTokens.Rose.copy(alpha = if (isDarkTheme) 0.20f else 0.09f),
                        border = BorderStroke(1.dp, CommDesignTokens.Rose.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Not: ${request.rejectionReason}",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isDarkTheme) Color(0xFFFCA5A5) else Color(0xFFB91C1C),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }

                // Onay / Reddet İşlem Butonları
                if (request.status == LibraryRequestStatus.PENDING) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onRejectClick,
                            shape = RoundedCornerShape(13.dp),
                            border = BorderStroke(1.2.dp, CommDesignTokens.Rose.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .weight(0.95f)
                                .heightIn(min = 48.dp)
                                .testTag("reject_library_request_${request.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Reddet",
                                tint = CommDesignTokens.Rose,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Reddet",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = CommDesignTokens.Rose
                            )
                        }

                        CommGradientActionButton(
                            text = when {
                                isFinish && isRepeatRead -> "Onayla (0 ★)"
                                isFinish -> "Onayla (+$expectedStars ★)"
                                else -> "Onayla"
                            },
                            icon = Icons.Default.Check,
                            gradient = CommDesignTokens.emeraldGradient(isDarkTheme),
                            onClick = onApprove,
                            modifier = Modifier
                                .weight(1.35f)
                                .testTag("approve_library_request_${request.id}")
                        )
                    }
                } else if (request.reviewedAt != null && request.reviewedAt > 0L) {
                    Spacer(modifier = Modifier.height(7.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (request.status == LibraryRequestStatus.APPROVED) Icons.Default.CheckCircle else Icons.Default.Schedule,
                            contentDescription = null,
                            tint = mutedText,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = dateTimeFmt.format(Date(request.reviewedAt)),
                            fontSize = 10.5.sp,
                            color = mutedText
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RejectLibraryRequestDialog(
    request: LibraryBookRequest,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onConfirmReject: (String) -> Unit
) {
    var reason by remember { mutableStateOf("") }
    val quickReasons = remember(request.requestType) {
        if (request.requestType == LibraryRequestType.FINISH_BOOK) {
            listOf(
                "Bitiş tarihi hatalı girilmiş",
                "Kitap henüz tamamlanmamış",
                "Öğrenciyle kontrol edilecek"
            )
        } else {
            listOf(
                "Sayfa sayısı hatalı girilmiş",
                "Kitap adı eksik veya belirsiz",
                "Başlama tarihi hatalı"
            )
        }
    }

    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)
    val cardBorder = CommDesignTokens.cardBorder(isDarkTheme)
    val subtleBg = CommDesignTokens.subtleSurface(isDarkTheme)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 480.dp),
            shape = RoundedCornerShape(24.dp),
            color = CommDesignTokens.dialogSurface(isDarkTheme),
            border = BorderStroke(1.dp, cardBorder),
            shadowElevation = 10.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = "Talebi Reddet",
                    subtitle = "${request.studentName} • ${TurkishTextHelper.toTurkishTitleCase(request.bookName)}",
                    icon = Icons.Default.Close,
                    gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                    onDismiss = onDismiss
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Hızlı Gerekçe",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = secondaryText
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        quickReasons.forEach { quick ->
                            val selected = reason == quick
                            Surface(
                                onClick = { reason = if (selected) "" else quick },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) CommDesignTokens.Rose.copy(alpha = if (isDarkTheme) 0.28f else 0.12f) else subtleBg,
                                border = BorderStroke(1.dp, if (selected) CommDesignTokens.Rose else cardBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = quick,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                        color = if (selected) CommDesignTokens.Rose else primaryText,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = CommDesignTokens.Rose,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = cardBorder.copy(alpha = 0.7f))

                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Veliye Not (İsteğe bağlı)", fontSize = 12.sp) },
                        placeholder = { Text("Kısa açıklama...", fontSize = 12.sp) },
                        maxLines = 3,
                        shape = RoundedCornerShape(13.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CommDesignTokens.Rose,
                            unfocusedBorderColor = cardBorder,
                            focusedTextColor = primaryText,
                            unfocusedTextColor = primaryText
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reject_library_request_reason_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(13.dp),
                            border = BorderStroke(1.dp, cardBorder),
                            modifier = Modifier
                                .weight(0.85f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Vazgeç", fontWeight = FontWeight.Bold, color = secondaryText)
                        }
                        CommGradientActionButton(
                            text = "Reddet ve Bildir",
                            icon = Icons.Default.Close,
                            gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                            onClick = { onConfirmReject(reason.trim()) },
                            modifier = Modifier
                                .weight(1.3f)
                                .testTag("confirm_reject_library_request_button")
                        )
                    }
                }
            }
        }
    }
}
