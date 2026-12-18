package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.GiftEventClaim
import com.example.data.model.GiftEventConfig
import com.example.data.model.GiftEventEngine
import com.example.data.model.GiftEventTheme
import com.example.data.model.GiftEventWindowStatus
import com.example.data.model.GiftParticleStyle
import com.example.data.model.GiftSharingRule
import com.example.data.model.StarRewardRecord
import com.example.data.model.Student
import com.example.data.repository.GiftEventPersistenceHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Veli Ana Sayfası'nın en üstünde görünen canlı tema uyumlu Sürpriz Hediye kartı.
 * - Açılış saati gelmediyse heyecan artırıcı geri sayım gösterir.
 * - Aktifse kutu açma veya kalan arkadaş paylaşım hakkını ve bitiş geri sayımını gösterir.
 */
@Composable
fun ParentGiftEventHomeBanner(
    config: GiftEventConfig,
    claim: GiftEventClaim?,
    studentId: String,
    onOpenGiftEvent: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!GiftEventEngine.isVisibleForStudent(config, studentId)) return

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(config.campaignId, config.scheduledRevealAtMs, config.endAtMs) {
        while (true) {
            delay(30_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val status = GiftEventEngine.resolveWindowStatus(config, nowMs)
    if (status == GiftEventWindowStatus.DISABLED) return

    val theme = config.theme
    val bgTop = Color(theme.bgTopHex)
    val bgBottom = Color(theme.bgBottomHex)
    val accent = Color(theme.accentHex)

    val pulseTransition = rememberInfiniteTransition(label = "gift_banner_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "gift_icon_scale"
    )

    val subtitleText = when (status) {
        GiftEventWindowStatus.SCHEDULED_LOCKED -> {
            val left = GiftEventEngine.formatRemainingCountdown(config.scheduledRevealAtMs, nowMs)
            "Açılışa kalan süre: $left (${GiftEventEngine.formatShortDateTimeTr(config.scheduledRevealAtMs)})"
        }
        GiftEventWindowStatus.ENDED -> {
            if (claim?.isOpened == true) {
                "Etkinlik sona erdi • +${claim.wonStars} ⭐ kazandın, hatıralarını gör!"
            } else {
                "Etkinlik süresi sona erdi • Gelen hediyelerini görüntüle"
            }
        }
        GiftEventWindowStatus.ACTIVE -> {
            when {
                claim == null || !claim.isOpened ->
                    "4 sürpriz kutudan birini seç, yıldız kazan ve arkadaşlarınla paylaş!"
                claim.remainingShareStars > 0 ->
                    "+${claim.wonStars} ⭐ kazandın! Arkadaşlarınla paylaşılacak ${claim.remainingShareStars} ⭐ hakkın var."
                else ->
                    "Harikasın! +${claim.wonStars} ⭐ kazandın ve tüm hediyelerini paylaştın."
            }
        }
        GiftEventWindowStatus.DISABLED -> ""
    }

    val ctaLabel = when (status) {
        GiftEventWindowStatus.SCHEDULED_LOCKED -> "Geri Sayımı Gör"
        GiftEventWindowStatus.ENDED -> "Hatıraları Gör"
        GiftEventWindowStatus.ACTIVE -> when {
            claim == null || !claim.isOpened -> "Kutunu Aç!"
            claim.remainingShareStars > 0 -> "Paylaş (${claim.remainingShareStars} ⭐)"
            else -> "Hediyelerim"
        }
        GiftEventWindowStatus.DISABLED -> ""
    }

    Surface(
        onClick = onOpenGiftEvent,
        modifier = modifier
            .fillMaxWidth()
            .testTag("parent_gift_event_home_banner"),
        shape = RoundedCornerShape(22.dp),
        shadowElevation = 6.dp,
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.7f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(bgTop, bgBottom)))
        ) {
            GiftParticlesCanvas(
                style = theme.particleStyle,
                accentColor = accent,
                modifier = Modifier.matchParentSize(),
                particleCount = 16
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .graphicsLayer {
                                if (status == GiftEventWindowStatus.ACTIVE && (claim == null || !claim.isOpened)) {
                                    scaleX = pulseScale
                                    scaleY = pulseScale
                                }
                            }
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(theme.emoji, fontSize = 26.sp)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = config.effectiveTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (config.testOnlyStudentId.isNotBlank()) {
                                Surface(
                                    color = accent.copy(alpha = 0.25f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "TEST",
                                        color = accent,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = subtitleText,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.88f),
                            lineHeight = 17.sp
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (status == GiftEventWindowStatus.ACTIVE && config.hasEndTime && config.endAtMs > nowMs) {
                        val endLeft = GiftEventEngine.formatRemainingCountdown(config.endAtMs, nowMs)
                        Surface(
                            color = Color.White.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Default.Schedule,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Kalan: $endLeft",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    Surface(
                        color = accent,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = ctaLabel,
                            color = Color(0xFF1E1B18),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Tam ekran Sürpriz Hediye & Arkadaş Paylaşımı deneyimi.
 * Hem gerçek veli/öğrenci akışında hem de öğretmenin "Veli Gözüyle Canlı Önizle" (sandbox) modunda çalışır.
 */
@Composable
fun ParentGiftEventSubScreen(
    classId: String,
    teacherName: String,
    student: Student,
    allStudents: List<Student>,
    config: GiftEventConfig,
    initialClaim: GiftEventClaim?,
    incomingStarRecords: List<StarRewardRecord>,
    isPreviewSandbox: Boolean = false,
    onClaimUpdated: (GiftEventClaim) -> Unit,
    onStarsAwardedLocally: () -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val theme = config.theme
    val bgTop = Color(theme.bgTopHex)
    val bgBottom = Color(theme.bgBottomHex)
    val accent = Color(theme.accentHex)

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(config.campaignId) {
        while (true) {
            delay(30_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val effectiveStatus = if (isPreviewSandbox) {
        GiftEventWindowStatus.ACTIVE
    } else {
        GiftEventEngine.resolveWindowStatus(config, nowMs)
    }

    var claim by remember(initialClaim, config.campaignId, student.id) { mutableStateOf(initialClaim) }
    var greetingAcknowledged by remember(config.campaignId, student.id) {
        mutableStateOf(initialClaim?.isOpened == true)
    }
    var isOpeningBox by remember { mutableStateOf(false) }
    var openingBoxIndex by remember { mutableStateOf(-1) }
    var showConfettiBurst by remember { mutableStateOf(false) }

    // Paylaşım taslağı (çoklu oturum destekli — bu oturumda eklenecek delta yıldızlar)
    var draftDeltaMap by remember(config.campaignId, student.id) { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var selectedWishTag by remember(config.theme) {
        mutableStateOf(config.theme.wishTags.firstOrNull().orEmpty())
    }
    var classmateSearch by remember { mutableStateOf("") }
    var isSendingBatch by remember { mutableStateOf(false) }
    var lastBatchBannerMsg by remember { mutableStateOf<String?>(null) }

    // Gerçek modda açıldığında tek seferlik güncel claim'i tazele
    LaunchedEffect(classId, config.campaignId, student.id, isPreviewSandbox) {
        if (!isPreviewSandbox && classId.isNotBlank() && config.campaignId.isNotBlank()) {
            val fresh = GiftEventPersistenceHelper.fetchStudentClaimIfStale(
                context = context,
                classId = classId,
                campaignId = config.campaignId,
                studentId = student.id,
                force = false
            )
            if (fresh != null) {
                claim = fresh
                if (fresh.isOpened) greetingAcknowledged = true
                onClaimUpdated(fresh)
            }
        }
    }

    val classmates = remember(allStudents, student.id) {
        allStudents
            .filter { it.id.isNotBlank() && it.id != student.id }
            .sortedWith(
                compareBy<Student> { it.studentNumber.toIntOrNull() ?: Int.MAX_VALUE }
                    .thenBy { it.fullName.lowercase() }
            )
    }
    val classmateIds = remember(classmates) { classmates.map { it.id } }

    // Gelen arkadaş hediyeleri (mevcut star records'tan bu kampanyaya ait olanlar)
    val incomingPeerGifts = remember(incomingStarRecords, student.id, config.campaignId) {
        incomingStarRecords.filter { rec ->
            rec.studentId == student.id &&
                rec.categoryId == GiftEventEngine.GIFT_CATEGORY_ID &&
                rec.id.startsWith("giftshare_${config.campaignId}_")
        }.sortedByDescending { it.timestamp }
    }

    val totalDraftStars = remember(draftDeltaMap) { draftDeltaMap.values.sum() }
    val remainingAfterDraft = remember(claim, totalDraftStars) {
        ((claim?.remainingShareStars ?: 0) - totalDraftStars).coerceAtLeast(0)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        GiftParticlesCanvas(
            style = theme.particleStyle,
            accentColor = accent,
            modifier = Modifier.fillMaxSize(),
            particleCount = 34
        )

        if (showConfettiBurst) {
            GiftConfettiBurstOverlay(
                colors = theme.boxPaletteHex.map { Color(it) } + accent + Color.White,
                modifier = Modifier.fillMaxSize()
            )
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // --- ÜST BAŞLIK ÇUBUĞU ---
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("gift_event_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Geri Dön",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${theme.emoji} ${config.effectiveTitle}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (effectiveStatus == GiftEventWindowStatus.ACTIVE && config.hasEndTime && config.endAtMs > nowMs) {
                        Text(
                            text = "⏳ Paylaşım için kalan süre: ${GiftEventEngine.formatRemainingCountdown(config.endAtMs, nowMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Text(
                            text = student.fullName,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                    }
                }
            }

            // --- ÖĞRETMEN ÖNİZLEME (SANDBOX) UYARI ŞERİDİ ---
            if (isPreviewSandbox) {
                Surface(
                    color = accent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = Color(0xFF1E1B18),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "ÖNİZLEME MODU — Gerçek yıldız yazılmaz, velilere bildirim gitmez.",
                            color = Color(0xFF1E1B18),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // --- ANA İÇERİK AKIŞI ---
            when {
                effectiveStatus == GiftEventWindowStatus.SCHEDULED_LOCKED -> {
                    GiftScheduledCountdownView(
                        config = config,
                        nowMs = nowMs,
                        studentName = student.fullName,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp)
                    )
                }

                effectiveStatus == GiftEventWindowStatus.DISABLED -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Bu etkinlik şu an aktif değil.",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // ADIM 1: ÖĞRETMENDEN KİŞİYE ÖZEL TEBRİK ZARFI (kutu henüz açılmadıysa ve bitmediyse)
                !greetingAcknowledged && (claim == null || !claim!!.isOpened) && effectiveStatus == GiftEventWindowStatus.ACTIVE -> {
                    GiftTeacherGreetingCardStage(
                        config = config,
                        teacherName = teacherName,
                        studentName = student.fullName,
                        accentColor = accent,
                        onContinueToBoxes = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            greetingAcknowledged = true
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                    )
                }

                // ADIM 2: 4 SÜRPRİZ HEDİYE KUTUSU SEÇİMİ (henüz açılmadıysa ve aktifse)
                (claim == null || !claim!!.isOpened) && effectiveStatus == GiftEventWindowStatus.ACTIVE -> {
                    GiftBoxSelectionStage(
                        config = config,
                        studentName = student.fullName,
                        isOpening = isOpeningBox,
                        openingBoxIndex = openingBoxIndex,
                        accentColor = accent,
                        onSelectBox = { boxIdx ->
                            if (isOpeningBox) return@GiftBoxSelectionStage
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            isOpeningBox = true
                            openingBoxIndex = boxIdx

                            if (isPreviewSandbox) {
                                scope.launch {
                                    delay(550L)
                                    val shuffled = GiftEventEngine.shuffleBoxesForStudent(
                                        boxValues = config.safeBoxValues,
                                        campaignId = config.campaignId.ifBlank { "preview" },
                                        studentId = student.id
                                    )
                                    val mockClaim = GiftEventClaim(
                                        id = "preview_${student.id}",
                                        campaignId = config.campaignId.ifBlank { "preview" },
                                        studentId = student.id,
                                        studentName = student.fullName,
                                        selectedBoxIndex = boxIdx,
                                        shuffledBoxValues = shuffled,
                                        wonStars = shuffled[boxIdx],
                                        openedAt = System.currentTimeMillis()
                                    )
                                    claim = mockClaim
                                    isOpeningBox = false
                                    showConfettiBurst = true
                                    delay(2400L)
                                    showConfettiBurst = false
                                }
                            } else {
                                scope.launch {
                                    val res = GiftEventPersistenceHelper.openGiftBoxAtomic(
                                        context = context,
                                        classId = classId,
                                        config = config,
                                        student = student,
                                        selectedBoxIndex = boxIdx
                                    )
                                    isOpeningBox = false
                                    if (res.success && res.claim != null) {
                                        claim = res.claim
                                        onClaimUpdated(res.claim)
                                        onStarsAwardedLocally()
                                        showConfettiBurst = true
                                        Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                                        delay(2400L)
                                        showConfettiBurst = false
                                    } else {
                                        openingBoxIndex = -1
                                        Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }

                // ADIM 3 & 4: KAZANILAN HEDİYE + KADEMELİ ARKADAŞ PAYLAŞIMI + GELEN HEDİYELER
                else -> {
                    val activeClaim = claim
                    val canShareMore = effectiveStatus == GiftEventWindowStatus.ACTIVE &&
                        activeClaim != null &&
                        activeClaim.isOpened &&
                        activeClaim.remainingShareStars > 0 &&
                        classmates.isNotEmpty()

                    val filteredClassmates = remember(classmates, classmateSearch) {
                        val q = classmateSearch.trim().lowercase()
                        if (q.isBlank()) classmates
                        else classmates.filter {
                            it.fullName.lowercase().contains(q) || it.studentNumber.contains(q)
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 8.dp,
                                bottom = if (canShareMore && totalDraftStars > 0) 108.dp else 28.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // 1. Açılan Kutu & Diğer 3 Kutunun Sürpriz Özeti
                            if (activeClaim != null && activeClaim.isOpened) {
                                item(key = "won_summary_card") {
                                    GiftRevealedSummaryCard(
                                        config = config,
                                        claim = activeClaim,
                                        accentColor = accent,
                                        isEnded = effectiveStatus == GiftEventWindowStatus.ENDED
                                    )
                                }
                            } else if (effectiveStatus == GiftEventWindowStatus.ENDED) {
                                item(key = "ended_unopened") {
                                    Surface(
                                        color = Color.White.copy(alpha = 0.12f),
                                        shape = RoundedCornerShape(18.dp),
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f))
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth().padding(18.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text("⏳", fontSize = 32.sp)
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = "Etkinlik süresi sona erdi",
                                                color = Color.White,
                                                fontWeight = FontWeight.ExtraBold,
                                                style = MaterialTheme.typography.titleMedium
                                            )
                                            Text(
                                                text = "Arkadaşlarından sana gelen hediyeleri aşağıda hatıra olarak görebilirsin.",
                                                color = Color.White.copy(alpha = 0.82f),
                                                style = MaterialTheme.typography.bodySmall,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }

                            // Son gönderim kutlama bandı
                            if (!lastBatchBannerMsg.isNullOrBlank()) {
                                item(key = "last_batch_success") {
                                    Surface(
                                        color = Color(0xFF059669),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Text(
                                                text = lastBatchBannerMsg!!,
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(onClick = { lastBatchBannerMsg = null }) {
                                                Icon(
                                                    Icons.Default.Close,
                                                    contentDescription = "Kapat",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 2. Paylaşmak Güzeldir — Çoklu Oturumlu Yıldız Dağıtım Bölümü
                            if (activeClaim != null && activeClaim.isOpened) {
                                item(key = "sharing_header") {
                                    GiftSharingBudgetCard(
                                        config = config,
                                        claim = activeClaim,
                                        remainingAfterDraft = remainingAfterDraft,
                                        totalDraftStars = totalDraftStars,
                                        canShareMore = canShareMore,
                                        accentColor = accent,
                                        nowMs = nowMs,
                                        onPreFillEveryoneOne = {
                                            val filled = GiftEventEngine.buildPreFillEveryoneOneStarDraft(
                                                classmateIds = classmateIds,
                                                wonStars = activeClaim.wonStars,
                                                alreadySentMap = activeClaim.sharedAllocations,
                                                currentDraftMap = draftDeltaMap,
                                                maxPerFriend = config.maxStarsPerFriend
                                            )
                                            draftDeltaMap = filled
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        },
                                        onClearDraft = {
                                            draftDeltaMap = emptyMap()
                                        }
                                    )
                                }
                            }

                            if (canShareMore && activeClaim != null) {
                                // İyi Dilek Etiketi Seçici
                                item(key = "wish_chips") {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = "💬 Hediye İyi Dilek Notun",
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            theme.wishTags.forEach { tag ->
                                                val isSel = selectedWishTag == tag
                                                Surface(
                                                    onClick = {
                                                        selectedWishTag = if (isSel) "" else tag
                                                    },
                                                    shape = RoundedCornerShape(14.dp),
                                                    color = if (isSel) accent else Color.White.copy(alpha = 0.14f),
                                                    border = BorderStroke(
                                                        1.dp,
                                                        if (isSel) accent else Color.White.copy(alpha = 0.24f)
                                                    )
                                                ) {
                                                    Box(
                                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            text = tag,
                                                            color = if (isSel) Color(0xFF1E1B18) else Color.White,
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // Arkadaş Arama Kutusu (kalabalık sınıflarda kolaylık)
                                if (classmates.size >= 8) {
                                    item(key = "search_classmates") {
                                        OutlinedTextField(
                                            value = classmateSearch,
                                            onValueChange = { classmateSearch = it },
                                            placeholder = {
                                                Text(
                                                    "Arkadaş ara...",
                                                    color = Color.White.copy(alpha = 0.65f)
                                                )
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Default.Search,
                                                    contentDescription = null,
                                                    tint = accent
                                                )
                                            },
                                            trailingIcon = if (classmateSearch.isNotBlank()) {
                                                {
                                                    IconButton(onClick = { classmateSearch = "" }) {
                                                        Icon(
                                                            Icons.Default.Close,
                                                            contentDescription = "Temizle",
                                                            tint = Color.White
                                                        )
                                                    }
                                                }
                                            } else null,
                                            singleLine = true,
                                            shape = RoundedCornerShape(14.dp),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedTextColor = Color.White,
                                                unfocusedTextColor = Color.White,
                                                focusedBorderColor = accent,
                                                unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
                                                focusedContainerColor = Color.White.copy(alpha = 0.1f),
                                                unfocusedContainerColor = Color.White.copy(alpha = 0.08f)
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("gift_classmate_search_input")
                                        )
                                    }
                                }

                                // Sınıf Arkadaşları Listesi
                                items(filteredClassmates, key = { "friend_${it.id}" }) { friend ->
                                    val alreadySent = activeClaim.sharedAllocations[friend.id] ?: 0
                                    val draftAdded = draftDeltaMap[friend.id] ?: 0
                                    val maxMore = GiftEventEngine.maxAddableStarsForFriend(
                                        friendId = friend.id,
                                        classmateIds = classmateIds,
                                        wonStars = activeClaim.wonStars,
                                        alreadySentMap = activeClaim.sharedAllocations,
                                        draftDeltaMap = draftDeltaMap,
                                        sharingRule = config.sharingRule,
                                        maxPerFriend = config.maxStarsPerFriend
                                    )
                                    GiftClassmateRow(
                                        friend = friend,
                                        alreadySent = alreadySent,
                                        draftAdded = draftAdded,
                                        canIncrement = maxMore > 0 && !isSendingBatch,
                                        canDecrement = draftAdded > 0 && !isSendingBatch,
                                        maxPerFriend = config.maxStarsPerFriend,
                                        accentColor = accent,
                                        onIncrement = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            draftDeltaMap = draftDeltaMap + (friend.id to (draftAdded + 1))
                                        },
                                        onDecrement = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            val next = draftAdded - 1
                                            draftDeltaMap = if (next <= 0) {
                                                draftDeltaMap - friend.id
                                            } else {
                                                draftDeltaMap + (friend.id to next)
                                            }
                                        }
                                    )
                                }
                            } else if (activeClaim != null && activeClaim.isOpened && activeClaim.sharedAllocations.isNotEmpty()) {
                                // Gönderilen Hediyeler Hatıra Özeti (paylaşım bitti veya süre doldu)
                                item(key = "sent_gifts_recap") {
                                    GiftSentRecapCard(
                                        claim = activeClaim,
                                        allStudents = allStudents,
                                        accentColor = accent
                                    )
                                }
                            }

                            // 3. Arkadaşlarından Sana Gelen Hediyeler
                            item(key = "incoming_gifts_section") {
                                GiftIncomingGiftsCard(
                                    incomingRecords = incomingPeerGifts,
                                    theme = theme,
                                    accentColor = accent
                                )
                            }
                        }

                        // --- ALT SABİT GÖNDER BUTONU (Kısmi veya Tam Gönderim) ---
                        androidx.compose.animation.AnimatedVisibility(
                            visible = canShareMore && totalDraftStars > 0,
                            enter = fadeIn() + scaleIn(initialScale = 0.95f),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                shadowElevation = 10.dp,
                                color = accent
                            ) {
                                Button(
                                    onClick = {
                                        if (isSendingBatch || activeClaim == null) return@Button
                                        val cleanDelta = draftDeltaMap.filterValues { it > 0 }
                                        val validationErr = GiftEventEngine.validateSendBatch(
                                            senderId = student.id,
                                            classmateIds = classmateIds,
                                            wonStars = activeClaim.wonStars,
                                            alreadySentMap = activeClaim.sharedAllocations,
                                            draftDeltaMap = cleanDelta,
                                            sharingRule = config.sharingRule,
                                            maxPerFriend = config.maxStarsPerFriend
                                        )
                                        if (validationErr != null) {
                                            Toast.makeText(context, validationErr, Toast.LENGTH_LONG).show()
                                            return@Button
                                        }

                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        isSendingBatch = true

                                        if (isPreviewSandbox) {
                                            scope.launch {
                                                delay(400L)
                                                val merged = activeClaim.sharedAllocations.toMutableMap()
                                                val mergedWish = activeClaim.sharedWishTags.toMutableMap()
                                                cleanDelta.forEach { (k, v) ->
                                                    merged[k] = (merged[k] ?: 0) + v
                                                    if (selectedWishTag.isNotBlank()) mergedWish[k] = selectedWishTag
                                                }
                                                val updated = activeClaim.copy(
                                                    sharedAllocations = merged,
                                                    sharedWishTags = mergedWish,
                                                    sendBatchCount = activeClaim.sendBatchCount + 1,
                                                    lastSharedAt = System.currentTimeMillis()
                                                )
                                                claim = updated
                                                draftDeltaMap = emptyMap()
                                                isSendingBatch = false
                                                lastBatchBannerMsg = "Önizleme: ${cleanDelta.size} arkadaşına +$totalDraftStars ⭐ gönderildi!"
                                                showConfettiBurst = true
                                                delay(2000L)
                                                showConfettiBurst = false
                                            }
                                        } else {
                                            scope.launch {
                                                val res = GiftEventPersistenceHelper.sendPeerGiftBatchAtomic(
                                                    context = context,
                                                    classId = classId,
                                                    config = config,
                                                    sender = student,
                                                    allStudents = allStudents,
                                                    draftDeltaMap = cleanDelta,
                                                    wishTag = selectedWishTag
                                                )
                                                isSendingBatch = false
                                                if (res.success && res.claim != null) {
                                                    claim = res.claim
                                                    draftDeltaMap = emptyMap()
                                                    onClaimUpdated(res.claim)
                                                    onStarsAwardedLocally()
                                                    lastBatchBannerMsg = res.message
                                                    showConfettiBurst = true
                                                    delay(2200L)
                                                    showConfettiBurst = false
                                                } else {
                                                    Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                                                }
                                            }
                                        }
                                    },
                                    enabled = !isSendingBatch,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = accent,
                                        contentColor = Color(0xFF1E1B18)
                                    ),
                                    contentPadding = PaddingValues(vertical = 15.dp, horizontal = 18.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("gift_send_peer_stars_button")
                                ) {
                                    if (isSendingBatch) {
                                        CircularProgressIndicator(
                                            color = Color(0xFF1E1B18),
                                            strokeWidth = 2.5.dp,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text("Hediyeler Gönderiliyor...", fontWeight = FontWeight.ExtraBold)
                                    } else {
                                        Icon(
                                            Icons.AutoMirrored.Filled.Send,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Seçilen ${draftDeltaMap.count { it.value > 0 }} Arkadaşa Gönder (+$totalDraftStars ⭐)",
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 15.sp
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

// =============================================================================
// Alt Bileşenler: Geri Sayım, Tebrik Zarfı, 4 Animasyonlu Hediye Kutusu, Paylaşım
// =============================================================================

@Composable
private fun GiftScheduledCountdownView(
    config: GiftEventConfig,
    nowMs: Long,
    studentName: String,
    modifier: Modifier = Modifier
) {
    val accent = Color(config.theme.accentHex)
    val leftText = GiftEventEngine.formatRemainingCountdown(config.scheduledRevealAtMs, nowMs)
    val dateLabel = GiftEventEngine.formatShortDateTimeTr(config.scheduledRevealAtMs)

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            color = Color.White.copy(alpha = 0.12f),
            shape = RoundedCornerShape(28.dp),
            border = BorderStroke(1.5.dp, accent.copy(alpha = 0.65f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(config.theme.emoji, fontSize = 44.sp)
                }
                Text(
                    text = "Heyecan Başlıyor, ${studentName.substringBefore(" ")}!",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Öğretmenin senin için 4 sürpriz hediye kutusu hazırladı. Açılış zamanı geldiğinde kutunu seçebileceksin!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.88f),
                    textAlign = TextAlign.Center
                )
                Surface(
                    color = accent,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = null,
                            tint = Color(0xFF1E1B18),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Kalan Süre: $leftText",
                            color = Color(0xFF1E1B18),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp
                        )
                    }
                }
                Text(
                    text = "Açılış Zamanı: $dateLabel",
                    style = MaterialTheme.typography.labelLarge,
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun GiftTeacherGreetingCardStage(
    config: GiftEventConfig,
    teacherName: String,
    studentName: String,
    accentColor: Color,
    onContinueToBoxes: () -> Unit,
    modifier: Modifier = Modifier
) {
    val personalizedMessage = remember(config.effectiveGreeting, studentName) {
        GiftEventEngine.formatTeacherGreeting(config.effectiveGreeting, studentName)
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            color = Color.White.copy(alpha = 0.96f),
            shape = RoundedCornerShape(28.dp),
            shadowElevation = 14.dp,
            border = BorderStroke(2.dp, accentColor)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(config.theme.emoji, fontSize = 38.sp)
                }
                Surface(
                    color = accentColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "✉️ ÖĞRETMENİNDEN MESAJ VAR",
                        color = Color(0xFF78350F),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
                Text(
                    text = personalizedMessage,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color(0xFF1E293B),
                    textAlign = TextAlign.Center,
                    lineHeight = 24.sp
                )
                Text(
                    text = "— ${teacherName.ifBlank { "Öğretmenin" }}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(config.theme.bgTopHex)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = onContinueToBoxes,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(config.theme.bgTopHex),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(vertical = 15.dp, horizontal = 24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gift_open_boxes_stage_button")
                ) {
                    Icon(Icons.Default.CardGiftcard, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Sürpriz Hediye Kutularını Gör!",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun GiftBoxSelectionStage(
    config: GiftEventConfig,
    studentName: String,
    isOpening: Boolean,
    openingBoxIndex: Int,
    accentColor: Color,
    onSelectBox: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val boxNames = listOf("1. Kutu", "2. Kutu", "3. Kutu", "4. Kutu")
    val boxColors = config.theme.boxPaletteHex.map { Color(it) }
    val ribbonColors = config.theme.ribbonPaletteHex.map { Color(it) }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Bir Hediye Kutusu Seç, ${studentName.substringBefore(" ")}!",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Her kutunun içinde farklı bir sürpriz yıldız saklı! Kazandığın yıldız kadarını arkadaşlarınla da paylaşabileceksin.",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.86f),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))

        // 2x2 Farklı Renk & Tasarımlı Animasyonlu Hediye Kutuları
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            for (row in 0..1) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    for (col in 0..1) {
                        val idx = row * 2 + col
                        AnimatedThemedGiftBoxCard(
                            boxIndex = idx,
                            label = boxNames[idx],
                            boxColor = boxColors[idx % boxColors.size],
                            ribbonColor = ribbonColors[idx % ribbonColors.size],
                            accentColor = accentColor,
                            isOpeningThis = isOpening && openingBoxIndex == idx,
                            enabled = !isOpening,
                            onClick = { onSelectBox(idx) },
                            modifier = Modifier
                                .weight(1f)
                                .height(178.dp)
                                .testTag("gift_mystery_box_$idx")
                        )
                    }
                }
            }
        }
    }
}

/**
 * 4 farklı desen (çapraz şerit, yıldızlı puantiye, kraliyet baklava, klasik kurdele) ve
 * birbirinden farklı fazda salınım + parlama animasyonuna sahip özel Canvas hediye kutusu.
 */
@Composable
private fun AnimatedThemedGiftBoxCard(
    boxIndex: Int,
    label: String,
    boxColor: Color,
    ribbonColor: Color,
    accentColor: Color,
    isOpeningThis: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "box_anim_$boxIndex")
    val phaseOffset = boxIndex * 180
    val wobbleAngle by infinite.animateFloat(
        initialValue = -2.8f,
        targetValue = 2.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400 + phaseOffset, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "wobble_$boxIndex"
    )
    val floatOffsetY by infinite.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600 + phaseOffset, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "float_$boxIndex"
    )
    val openingScale by animateFloatAsState(
        targetValue = if (isOpeningThis) 1.08f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "open_scale_$boxIndex"
    )

    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(24.dp),
        color = Color.White.copy(alpha = 0.13f),
        border = BorderStroke(1.5.dp, ribbonColor.copy(alpha = 0.65f)),
        shadowElevation = 6.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .graphicsLayer {
                        rotationZ = if (isOpeningThis) wobbleAngle * 3.2f else wobbleAngle
                        translationY = floatOffsetY
                        scaleX = openingScale
                        scaleY = openingScale
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(104.dp)) {
                    val w = size.width
                    val h = size.height
                    val bodyTop = h * 0.34f
                    val bodyH = h * 0.58f
                    val bodyLeft = w * 0.12f
                    val bodyW = w * 0.76f

                    // Yumuşak gölge
                    drawOval(
                        color = Color.Black.copy(alpha = 0.25f),
                        topLeft = Offset(w * 0.14f, h * 0.88f),
                        size = Size(w * 0.72f, h * 0.1f)
                    )

                    // Kutu Gövdesi
                    drawRoundRect(
                        color = boxColor,
                        topLeft = Offset(bodyLeft, bodyTop),
                        size = Size(bodyW, bodyH),
                        cornerRadius = CornerRadius(14f, 14f)
                    )

                    // 4 farklı kutu deseni (her kutu kendine özgü!)
                    when (boxIndex % 4) {
                        0 -> {
                            // Yıldızlı Işıltı Deseni
                            val dotColor = Color.White.copy(alpha = 0.25f)
                            listOf(
                                Offset(bodyLeft + bodyW * 0.22f, bodyTop + bodyH * 0.28f),
                                Offset(bodyLeft + bodyW * 0.78f, bodyTop + bodyH * 0.28f),
                                Offset(bodyLeft + bodyW * 0.24f, bodyTop + bodyH * 0.72f),
                                Offset(bodyLeft + bodyW * 0.76f, bodyTop + bodyH * 0.72f)
                            ).forEach { pt ->
                                drawCircle(dotColor, radius = 6f, center = pt)
                            }
                        }
                        1 -> {
                            // Çapraz Şeker Şeritleri
                            val stripeColor = Color.White.copy(alpha = 0.2f)
                            for (i in 0..3) {
                                val startX = bodyLeft + (bodyW * 0.22f * i)
                                drawLine(
                                    color = stripeColor,
                                    start = Offset(startX, bodyTop + 6f),
                                    end = Offset((startX + 24f).coerceAtMost(bodyLeft + bodyW - 4f), bodyTop + bodyH - 6f),
                                    strokeWidth = 7f,
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                        2 -> {
                            // Altın Çerçeveli Kraliyet Deseni
                            drawRoundRect(
                                color = ribbonColor.copy(alpha = 0.45f),
                                topLeft = Offset(bodyLeft + 8f, bodyTop + 8f),
                                size = Size(bodyW - 16f, bodyH - 16f),
                                cornerRadius = CornerRadius(10f, 10f),
                                style = Stroke(width = 3f)
                            )
                        }
                        else -> {
                            // Kar Tanesi / Baklava Çizgileri
                            val p = Path().apply {
                                moveTo(w * 0.5f, bodyTop + 10f)
                                lineTo(bodyLeft + bodyW - 10f, bodyTop + bodyH * 0.5f)
                                lineTo(w * 0.5f, bodyTop + bodyH - 10f)
                                lineTo(bodyLeft + 10f, bodyTop + bodyH * 0.5f)
                                close()
                            }
                            drawPath(p, color = Color.White.copy(alpha = 0.22f), style = Stroke(width = 3.5f))
                        }
                    }

                    // Dikey & Yatay Kurdele
                    drawRect(
                        color = ribbonColor,
                        topLeft = Offset(w * 0.43f, bodyTop),
                        size = Size(w * 0.14f, bodyH)
                    )
                    drawRect(
                        color = ribbonColor.copy(alpha = 0.9f),
                        topLeft = Offset(bodyLeft, bodyTop + bodyH * 0.42f),
                        size = Size(bodyW, h * 0.1f)
                    )

                    // Kutu Kapağı
                    val lidTop = h * 0.20f
                    val lidH = h * 0.17f
                    drawRoundRect(
                        color = boxColor.copy(alpha = 0.95f),
                        topLeft = Offset(w * 0.07f, lidTop),
                        size = Size(w * 0.86f, lidH),
                        cornerRadius = CornerRadius(10f, 10f)
                    )
                    drawRect(
                        color = ribbonColor,
                        topLeft = Offset(w * 0.43f, lidTop),
                        size = Size(w * 0.14f, lidH)
                    )

                    // Fiyonk (Sol ve Sağ halka + Orta düğüm)
                    drawOval(
                        color = ribbonColor,
                        topLeft = Offset(w * 0.24f, h * 0.05f),
                        size = Size(w * 0.25f, h * 0.17f),
                        style = Stroke(width = 7f)
                    )
                    drawOval(
                        color = ribbonColor,
                        topLeft = Offset(w * 0.51f, h * 0.05f),
                        size = Size(w * 0.25f, h * 0.17f),
                        style = Stroke(width = 7f)
                    )
                    drawCircle(
                        color = ribbonColor,
                        radius = w * 0.08f,
                        center = Offset(w * 0.5f, h * 0.18f)
                    )
                }

                if (isOpeningThis) {
                    CircularProgressIndicator(
                        color = accentColor,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }

            Surface(
                color = ribbonColor.copy(alpha = 0.22f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = if (isOpeningThis) "Açılıyor..." else "$label • Seç",
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun GiftRevealedSummaryCard(
    config: GiftEventConfig,
    claim: GiftEventClaim,
    accentColor: Color,
    isEnded: Boolean
) {
    Surface(
        color = Color.White.copy(alpha = 0.14f),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.75f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "${config.theme.emoji} Sürpriz Kutundan Çıkan Hediye",
                color = accentColor,
                fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.labelLarge
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    Icons.Default.Star,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(34.dp)
                )
                Text(
                    text = "+${claim.wonStars} Yıldız",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Black,
                    color = Color.White
                )
            }
            Text(
                text = if (isEnded) {
                    "Kendi yıldız hanene işlendi. Etkinlik süresi tamamlandı."
                } else {
                    "Kendi yıldız hanene eklendi! Şimdi kazandığın ${claim.wonStars} yıldız kadarını arkadaşlarına hediye edebilirsin."
                },
                color = Color.White.copy(alpha = 0.86f),
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center
            )

            // 4 kutunun hepsinin şeffaf gösterimi (seçilen vurgulu, diğer 3'ü meraka özel açık)
            if (claim.shuffledBoxValues.size == 4) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    claim.shuffledBoxValues.forEachIndexed { idx, value ->
                        val isChosen = idx == claim.selectedBoxIndex
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            color = if (isChosen) accentColor else Color.White.copy(alpha = 0.1f),
                            border = if (isChosen) BorderStroke(2.dp, Color.White) else null
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = if (isChosen) "Seçimin" else "${idx + 1}. Kutu",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isChosen) Color(0xFF1E1B18) else Color.White.copy(alpha = 0.7f)
                                )
                                Text(
                                    text = "$value ⭐",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isChosen) Color(0xFF1E1B18) else Color.White.copy(alpha = 0.82f)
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
private fun GiftSharingBudgetCard(
    config: GiftEventConfig,
    claim: GiftEventClaim,
    remainingAfterDraft: Int,
    totalDraftStars: Int,
    canShareMore: Boolean,
    accentColor: Color,
    nowMs: Long,
    onPreFillEveryoneOne: () -> Unit,
    onClearDraft: () -> Unit
) {
    Surface(
        color = Color.White.copy(alpha = 0.96f),
        shape = RoundedCornerShape(20.dp),
        shadowElevation = 6.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "🤝 Paylaşmak Güzeldir!",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF0F172A)
                    )
                    Text(
                        text = if (config.sharingRule == GiftSharingRule.EVERYONE_AT_LEAST_ONE) {
                            "Her arkadaşına en az 1, en çok ${config.maxStarsPerFriend} ⭐ verebilirsin. İster tek seferde, ister parça parça gönder!"
                        } else {
                            "Dilediğin arkadaşlarına kişi başı en az 1, en çok ${config.maxStarsPerFriend} ⭐ gönderebilirsin. Kaldığın yerden devam edebilirsin!"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF475569)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    color = Color(0xFFFEF3C7),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Kalan Hakkın", fontSize = 11.sp, color = Color(0xFF92400E), fontWeight = FontWeight.Bold)
                        Text(
                            text = "$remainingAfterDraft / ${claim.wonStars} ⭐",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF78350F)
                        )
                    }
                }
                Surface(
                    modifier = Modifier.weight(1f),
                    color = Color(0xFFD1FAE5),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Gönderilen", fontSize = 11.sp, color = Color(0xFF065F46), fontWeight = FontWeight.Bold)
                        Text(
                            text = "${claim.totalSharedStars} ⭐ (${claim.sharedRecipientCount} kişi)",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF064E3B)
                        )
                    }
                }
            }

            if (config.hasEndTime && config.endAtMs > nowMs && canShareMore) {
                Text(
                    text = "⏳ Paylaşım bitişine kalan: ${GiftEventEngine.formatRemainingCountdown(config.endAtMs, nowMs)}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFB45309)
                )
            }

            if (canShareMore) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (config.sharingRule == GiftSharingRule.EVERYONE_AT_LEAST_ONE) {
                        Button(
                            onClick = onPreFillEveryoneOne,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(config.theme.bgTopHex),
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("gift_prefill_everyone_button")
                        ) {
                            Text("✨ Herkese 1 ⭐ Hazırla", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                    if (totalDraftStars > 0) {
                        OutlinedButton(
                            onClick = onClearDraft,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFFCBD5E1))
                        ) {
                            Text("Seçimi Sıfırla", fontSize = 12.sp, color = Color(0xFF475569))
                        }
                    }
                }
            } else if (claim.isFullyShared) {
                Surface(
                    color = Color(0xFFECFDF5),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "🎉 Harika! Tüm paylaşım yıldızlarını arkadaşlarına hediye ettin.",
                        color = Color(0xFF065F46),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun GiftClassmateRow(
    friend: Student,
    alreadySent: Int,
    draftAdded: Int,
    canIncrement: Boolean,
    canDecrement: Boolean,
    maxPerFriend: Int,
    accentColor: Color,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit
) {
    val totalForFriend = alreadySent + draftAdded
    Surface(
        color = if (draftAdded > 0) Color.White else Color.White.copy(alpha = 0.93f),
        shape = RoundedCornerShape(16.dp),
        border = if (draftAdded > 0) BorderStroke(2.dp, accentColor) else null
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (totalForFriend > 0) accentColor.copy(alpha = 0.22f)
                        else Color(0xFFE2E8F0)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = friend.studentNumber.ifBlank { friend.fullName.take(1).uppercase() },
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp,
                    color = Color(0xFF0F172A)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = friend.fullName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val statusHint = when {
                    alreadySent >= maxPerFriend -> "En üst sınıra ulaştı ($alreadySent/$maxPerFriend ⭐)"
                    alreadySent > 0 && draftAdded > 0 -> "Önceki: $alreadySent ⭐  •  Yeni: +$draftAdded ⭐"
                    alreadySent > 0 -> "Daha önce $alreadySent ⭐ gönderildi"
                    draftAdded > 0 -> "Gönderime hazır: +$draftAdded ⭐"
                    else -> "Henüz hediye gönderilmedi"
                }
                Text(
                    text = statusHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (totalForFriend > 0) Color(0xFF047857) else Color(0xFF64748B)
                )
            }

            // 48dp erişilebilir - / + sayaç butonları
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onDecrement,
                    enabled = canDecrement,
                    modifier = Modifier.testTag("gift_dec_${friend.id}")
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(
                                if (canDecrement) Color(0xFFFEE2E2) else Color(0xFFF1F5F9)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Remove,
                            contentDescription = "Yıldız Azalt",
                            tint = if (canDecrement) Color(0xFFDC2626) else Color(0xFFCBD5E1),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Text(
                    text = "$totalForFriend",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = if (draftAdded > 0) Color(0xFFB45309) else Color(0xFF0F172A),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(26.dp)
                )

                IconButton(
                    onClick = onIncrement,
                    enabled = canIncrement,
                    modifier = Modifier.testTag("gift_inc_${friend.id}")
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(
                                if (canIncrement) accentColor else Color(0xFFF1F5F9)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = "Yıldız Artır",
                            tint = if (canIncrement) Color(0xFF1E1B18) else Color(0xFFCBD5E1),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GiftSentRecapCard(
    claim: GiftEventClaim,
    allStudents: List<Student>,
    accentColor: Color
) {
    val nameById = remember(allStudents) { allStudents.associate { it.id to it.fullName } }
    Surface(
        color = Color.White.copy(alpha = 0.13f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "🎁 Gönderdiğin Hediyeler (${claim.totalSharedStars} ⭐)",
                color = accentColor,
                fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.titleSmall
            )
            claim.sharedAllocations.entries
                .sortedByDescending { it.value }
                .forEach { (rid, stars) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = nameById[rid] ?: "Sınıf Arkadaşı",
                            color = Color.White,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "+$stars ⭐",
                            color = accentColor,
                            fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
        }
    }
}

@Composable
private fun GiftIncomingGiftsCard(
    incomingRecords: List<StarRewardRecord>,
    theme: GiftEventTheme,
    accentColor: Color
) {
    Surface(
        color = Color.White.copy(alpha = 0.12f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "💌 Arkadaşlarından Sana Gelen Hediyeler (${incomingRecords.sumOf { it.starCount }} ⭐)",
                color = accentColor,
                fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.titleSmall
            )
            if (incomingRecords.isEmpty()) {
                Text(
                    text = "Arkadaşların hediye yıldızlarını gönderdikçe burada ve Yıldız Geçmişi ekranında görünecek! ${theme.emoji}",
                    color = Color.White.copy(alpha = 0.78f),
                    style = MaterialTheme.typography.bodySmall
                )
            } else {
                incomingRecords.forEach { rec ->
                    Surface(
                        color = Color.White.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = rec.note.ifBlank { rec.categoryName },
                                color = Color.White,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "+${rec.starCount} ⭐",
                                color = accentColor,
                                fontWeight = FontWeight.ExtraBold,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    }
}

// =============================================================================
// Özel Canvas Tema Parçacıkları (Kar, Yıldız, Işıltı, Konfeti) & Patlama Efekti
// =============================================================================

@Composable
private fun GiftParticlesCanvas(
    style: GiftParticleStyle,
    accentColor: Color,
    modifier: Modifier = Modifier,
    particleCount: Int = 28
) {
    val infinite = rememberInfiniteTransition(label = "gift_particles")
    val tick by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "particle_tick"
    )
    val seeds = remember(particleCount) {
        List(particleCount) { i ->
            val x = ((i * 37 + 13) % 100) / 100f
            val y = ((i * 53 + 7) % 100) / 100f
            val r = 2.5f + (i % 5) * 1.4f
            val speed = 0.6f + (i % 4) * 0.25f
            floatArrayOf(x, y, r, speed)
        }
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val confettiColors = listOf(accentColor, Color(0xFFF43F5E), Color(0xFF38BDF8), Color(0xFF34D399), Color.White)

        seeds.forEachIndexed { idx, s ->
            val progressY = (s[1] + tick * s[3]) % 1f
            val driftX = sin((tick * 2f * PI + idx).toDouble()).toFloat() * 14f
            val cx = (s[0] * w + driftX).coerceIn(0f, w)
            val cy = progressY * h
            when (style) {
                GiftParticleStyle.SNOW -> {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.42f),
                        radius = s[2],
                        center = Offset(cx, cy)
                    )
                }
                GiftParticleStyle.STARS, GiftParticleStyle.SPARKLES -> {
                    val alpha = (0.25f + 0.55f * ((sin((tick * 4f * PI + idx).toDouble()).toFloat() + 1f) / 2f))
                    val c = if (idx % 2 == 0) accentColor.copy(alpha = alpha) else Color.White.copy(alpha = alpha)
                    drawLine(c, Offset(cx - s[2] * 1.5f, cy), Offset(cx + s[2] * 1.5f, cy), strokeWidth = 2f)
                    drawLine(c, Offset(cx, cy - s[2] * 1.5f), Offset(cx, cy + s[2] * 1.5f), strokeWidth = 2f)
                }
                GiftParticleStyle.CONFETTI -> {
                    drawRoundRect(
                        color = confettiColors[idx % confettiColors.size].copy(alpha = 0.45f),
                        topLeft = Offset(cx, cy),
                        size = Size(s[2] * 2.1f, s[2] * 1.1f),
                        cornerRadius = CornerRadius(3f, 3f)
                    )
                }
            }
        }
    }
}

@Composable
private fun GiftConfettiBurstOverlay(
    colors: List<Color>,
    modifier: Modifier = Modifier
) {
    val progress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
        label = "confetti_burst"
    )
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val p = if (started) progress else 0f

    Canvas(modifier = modifier) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.36f
        val maxR = size.minDimension * 0.65f
        val alpha = (1f - p).coerceIn(0f, 1f)
        for (i in 0 until 42) {
            val angle = (i / 42.0) * 2.0 * PI
            val speed = 0.45f + (i % 6) * 0.14f
            val dist = p * maxR * speed
            val x = cx + (cos(angle) * dist).toFloat()
            val y = cy + (sin(angle) * dist).toFloat() + (p * p * 180f)
            val color = colors[i % colors.size].copy(alpha = alpha)
            drawRoundRect(
                color = color,
                topLeft = Offset(x, y),
                size = Size(12f, 7f),
                cornerRadius = CornerRadius(3f, 3f)
            )
        }
    }
}
