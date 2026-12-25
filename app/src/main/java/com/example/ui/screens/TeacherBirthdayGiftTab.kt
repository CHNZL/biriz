package com.example.ui.screens

import android.app.DatePickerDialog
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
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
import com.example.data.model.BirthdayGiftClaim
import com.example.data.model.BirthdayGiftEntry
import com.example.data.model.BirthdayGiftScheduleConfig
import com.example.data.model.ClassRoom
import com.example.data.model.GiftEventEngine
import com.example.data.model.Student
import com.example.data.repository.BirthdayGiftPersistenceHelper
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

/**
 * Öğretmen "Sürpriz Hediye -> 🎂 Doğum Günü" sekmesi.
 * - Her öğrenci için önceden gizli hediye tarihi ve yıldız miktarı (varsayılan 100 ⭐) planlanır.
 * - Öğrenci belirlenen gün gelene kadar hiçbir şey görmez; günü gelince sürpriz olarak açılır.
 * - Tüm sınıfın planı TEK Firestore belgesinde (`gift_event_config/birthdays`) saklanır (kota dostu).
 */
@Composable
fun TeacherBirthdayGiftTab(
    classRoom: ClassRoom,
    teacherName: String,
    sortedStudents: List<Student>,
    onConfigUpdated: (BirthdayGiftScheduleConfig) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var config by remember(classRoom.id) {
        mutableStateOf(
            BirthdayGiftPersistenceHelper.loadBirthdayConfigLocal(context, classRoom.id)
                ?: BirthdayGiftScheduleConfig()
        )
    }
    var savedConfig by remember(classRoom.id) { mutableStateOf(config) }
    var claims by remember(classRoom.id) {
        mutableStateOf(BirthdayGiftPersistenceHelper.loadAllBirthdayClaimsLocal(context, classRoom.id))
    }
    var isLoading by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var showPreviewDialog by remember { mutableStateOf(false) }
    var showPeerPreviewDialog by remember { mutableStateOf(false) }

    val latestConfig by rememberUpdatedState(config)
    val latestSavedConfig by rememberUpdatedState(savedConfig)
    val latestOnConfigUpdated by rememberUpdatedState(onConfigUpdated)

    fun autoPersistConfig(nextConfig: BirthdayGiftScheduleConfig, toastMsg: String? = null) {
        val stamped = BirthdayGiftPersistenceHelper.scheduleBirthdayConfigSave(
            context = context,
            classId = classRoom.id,
            config = nextConfig
        )
        config = stamped
        savedConfig = stamped
        onConfigUpdated(stamped)
        if (!toastMsg.isNullOrBlank()) {
            Toast.makeText(context, toastMsg, Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(classRoom.id) {
        isLoading = true
        val remoteCfg = BirthdayGiftPersistenceHelper.fetchBirthdayConfigIfStale(
            context = context,
            classId = classRoom.id,
            force = true
        )
        if (remoteCfg != null && config == savedConfig && remoteCfg.updatedAt >= config.updatedAt) {
            config = remoteCfg
            savedConfig = remoteCfg
            onConfigUpdated(remoteCfg)
        }
        claims = BirthdayGiftPersistenceHelper.fetchAllBirthdayClaimsForTeacher(
            context = context,
            classId = classRoom.id,
            force = false
        )
        isLoading = false
    }

    DisposableEffect(classRoom.id) {
        onDispose {
            if (latestConfig != latestSavedConfig) {
                val flushed = BirthdayGiftPersistenceHelper.scheduleBirthdayConfigSave(
                    context = context.applicationContext,
                    classId = classRoom.id,
                    config = latestConfig
                )
                latestOnConfigUpdated(flushed)
            }
        }
    }

    val claimsByKey = remember(claims) {
        claims.associateBy { "${it.studentId}_${it.scheduledDateYmd}" }
    }
    val todayYmd = remember { GiftEventEngine.todayYmd() }
    val hasUnsavedChanges = config != savedConfig

    val scheduledCount = config.entries.values.count { it.isScheduled }
    val openedCount = config.entries.values.count { e ->
        e.isScheduled && claimsByKey["${e.studentId}_${e.scheduledDateYmd}"]?.isOpened == true
    }
    val awaitingCount = config.entries.values.count { e ->
        e.isScheduled &&
            GiftEventEngine.isBirthdayGiftRevealedToday(e) &&
            claimsByKey["${e.studentId}_${e.scheduledDateYmd}"]?.isOpened != true
    }

    fun pickDateForStudent(student: Student, currentYmd: String) {
        val cal = Calendar.getInstance()
        val parts = currentYmd.split("-")
        if (parts.size == 3) {
            val y = parts[0].toIntOrNull()
            val m = parts[1].toIntOrNull()
            val d = parts[2].toIntOrNull()
            if (y != null && m != null && d != null) {
                cal.set(y, (m - 1).coerceIn(0, 11), d.coerceIn(1, 31))
            }
        }
        DatePickerDialog(
            context,
            { _, year, month, day ->
                val ymd = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, day)
                val existing = config.entries[student.id]
                val updatedEntry = (existing ?: BirthdayGiftEntry(
                    studentId = student.id,
                    starCount = config.defaultStarCount
                )).copy(
                    studentId = student.id,
                    scheduledDateYmd = ymd,
                    updatedAt = System.currentTimeMillis()
                )
                val nextConfig = config.copy(entries = config.entries + (student.id to updatedEntry))
                autoPersistConfig(
                    nextConfig = nextConfig,
                    toastMsg = "${student.fullName} doğum günü kaydedildi (${GiftEventEngine.formatYmdTr(ymd)})."
                )
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    val cardBorder = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)

    Column(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(top = 4.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Birleşik Violet Hero Özet & Hızlı Aksiyon Kartı
            item(key = "bday_summary_bar") {
                val isDark = isSystemInDarkTheme()
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    shadowElevation = 5.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CommDesignTokens.violetGradient(isDark))
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 24.dp, y = (-20).dp)
                                .size(110.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.10f))
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color.White.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("🎂", fontSize = 22.sp)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Gizli Doğum Günü Planı",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Black,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "Günü gelince sürpriz açılır",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.85f)
                                    )
                                }
                                CommIconActionButton(
                                    icon = Icons.Default.Visibility,
                                    contentDescription = "Doğum Günü Önizle",
                                    onClick = { showPreviewDialog = true },
                                    containerColor = Color.White.copy(alpha = 0.18f),
                                    tint = Color.White,
                                    modifier = Modifier.testTag("teacher_birthday_preview_button")
                                )
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color.White.copy(alpha = 0.18f)
                                ) {
                                    IconButton(
                                        onClick = {
                                            scope.launch {
                                                isLoading = true
                                                claims = BirthdayGiftPersistenceHelper.fetchAllBirthdayClaimsForTeacher(
                                                    context = context,
                                                    classId = classRoom.id,
                                                    force = true
                                                )
                                                isLoading = false
                                                Toast.makeText(context, "Doğum günü durumları güncellendi.", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        enabled = !isLoading
                                    ) {
                                        if (isLoading) {
                                            CircularProgressIndicator(
                                                strokeWidth = 2.dp,
                                                color = Color.White,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        } else {
                                            Icon(
                                                Icons.Default.Refresh,
                                                contentDescription = "Durumları Yenile",
                                                tint = Color.White
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                BirthdayHeroStatTile("Planlı", "$scheduledCount/${sortedStudents.size}", Modifier.weight(1f))
                                BirthdayHeroStatTile("Bekleyen", "$awaitingCount", Modifier.weight(1f))
                                BirthdayHeroStatTile("Aldı", "$openedCount", Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // 3. Varsayılan Yıldız & Tebrik Mesajı Ayarı
            item(key = "bday_defaults_card") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Varsayılan Doğum Günü Hediyesi",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "Yeni seçilen her öğrenciye otomatik atanır; aşağıdan kişiye özel değiştirilebilir.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        config = config.copy(defaultStarCount = (config.defaultStarCount - 10).coerceAtLeast(10))
                                    }
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = "10 Azalt", modifier = Modifier.size(18.dp))
                                }
                                Text(
                                    text = "${config.defaultStarCount} ⭐",
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFFB45309),
                                    fontSize = 14.sp
                                )
                                IconButton(
                                    onClick = {
                                        config = config.copy(defaultStarCount = (config.defaultStarCount + 10).coerceAtMost(500))
                                    }
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "10 Artır", modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        OutlinedTextField(
                            value = config.defaultMessageTemplate,
                            onValueChange = { config = config.copy(defaultMessageTemplate = it) },
                            label = { Text("Doğum Günü Tebrik Mesajı ([Öğrenci Adı])") },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // 3b. Arkadaş Doğum Günü Hediyeleşmesi Ayarı + Önizleme
            item(key = "bday_peer_gifting_card") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "🎁 Arkadaş Doğum Günü Hediyeleşmesi",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "Doğum gününden itibaren ${config.peerWindowDays} gün boyunca sınıf arkadaşları kendi yıldızlarından en fazla ${config.maxPeerGiftStars} ⭐ gönderebilir (1 defaya mahsus).",
                                    style = MaterialTheme.typography.labelSmall,
                                    lineHeight = 16.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = config.peerGiftingEnabled,
                                onCheckedChange = { enabled ->
                                    autoPersistConfig(config.copy(peerGiftingEnabled = enabled))
                                },
                                modifier = Modifier.testTag("teacher_birthday_peer_switch")
                            )
                        }
                        OutlinedButton(
                            onClick = { showPeerPreviewDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("teacher_birthday_peer_preview_button")
                        ) {
                            Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Arkadaş Hediyesi Ekranını Önizle", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // 4. Öğrenci Bazlı Doğum Günü Planlama Listesi
            items(sortedStudents, key = { "bday_stu_${it.id}" }) { student ->
                val entry = config.entries[student.id]?.takeIf { it.isScheduled }
                val claim = entry?.let { claimsByKey["${student.id}_${it.scheduledDateYmd}"] }
                val isOpened = claim?.isOpened == true
                val isRevealed = entry != null && entry.scheduledDateYmd <= todayYmd
                val ribbonColor = when {
                    isOpened -> Color(0xFF10B981)
                    isRevealed -> Color(0xFFF59E0B)
                    entry != null -> Color(0xFF7E22CE)
                    else -> MaterialTheme.colorScheme.outlineVariant
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ribbonColor.copy(alpha = 0.35f)),
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .fillMaxHeight()
                                .background(ribbonColor)
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isOpened -> Color(0xFFD1FAE5)
                                            entry != null -> Color(0xFFF3E8FF)
                                            else -> MaterialTheme.colorScheme.surfaceVariant
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = student.studentNumber.ifBlank { student.fullName.take(1).uppercase() },
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp,
                                    color = if (isOpened) Color(0xFF065F46) else Color(0xFF1E293B)
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = student.fullName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val statusText = when {
                                    entry == null -> "Planlanmadı"
                                    isOpened -> "✅ Hediyesini aldı (+${claim?.awardedStars ?: entry.starCount} ⭐ • ${GiftEventEngine.formatYmdTr(entry.scheduledDateYmd)})"
                                    isRevealed -> "🎂 Açılmayı bekliyor (${GiftEventEngine.formatYmdTr(entry.scheduledDateYmd)})"
                                    else -> "⏳ Gizli planlandı: ${GiftEventEngine.formatYmdTr(entry.scheduledDateYmd)}"
                                }
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when {
                                        isOpened -> Color(0xFF059669)
                                        isRevealed -> Color(0xFFB45309)
                                        entry != null -> Color(0xFF7E22CE)
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    fontWeight = if (entry != null) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }

                            Surface(
                                onClick = { pickDateForStudent(student, entry?.scheduledDateYmd.orEmpty()) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (entry != null) Color(0xFFF3E8FF) else MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("bday_pick_date_${student.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Default.CalendarMonth,
                                        contentDescription = "Tarih Seç",
                                        tint = if (entry != null) Color(0xFF6B21A8) else MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (entry != null) "Tarih" else "Tarih Seç",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (entry != null) Color(0xFF6B21A8) else MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }

                        // Tarih seçildiyse kişiye özel yıldız ayarı ve kaldırma tuşu
                        if (entry != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Cake,
                                        contentDescription = null,
                                        tint = Color(0xFFD97706),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Hediye Yıldızı:",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            val updated = entry.copy(
                                                starCount = (entry.starCount - 5).coerceAtLeast(5),
                                                updatedAt = System.currentTimeMillis()
                                            )
                                            config = config.copy(entries = config.entries + (student.id to updated))
                                        },
                                        enabled = !isOpened
                                    ) {
                                        Icon(Icons.Default.Remove, contentDescription = "5 Azalt", modifier = Modifier.size(18.dp))
                                    }
                                    Text(
                                        text = "${entry.starCount} ⭐",
                                        fontWeight = FontWeight.Black,
                                        fontSize = 14.sp,
                                        color = Color(0xFFB45309)
                                    )
                                    IconButton(
                                        onClick = {
                                            val updated = entry.copy(
                                                starCount = (entry.starCount + 5).coerceAtMost(500),
                                                updatedAt = System.currentTimeMillis()
                                            )
                                            config = config.copy(entries = config.entries + (student.id to updated))
                                        },
                                        enabled = !isOpened
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = "5 Artır", modifier = Modifier.size(18.dp))
                                    }
                                    if (!isOpened) {
                                        IconButton(
                                            onClick = {
                                                autoPersistConfig(
                                                    nextConfig = config.copy(entries = config.entries - student.id),
                                                    toastMsg = "${student.fullName} doğum günü planı kaldırıldı."
                                                )
                                            }
                                        ) {
                                            Icon(
                                                Icons.Default.Close,
                                                contentDescription = "Planı Kaldır",
                                                tint = MaterialTheme.colorScheme.error,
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
            }
        }

        // Alt Sabit Kaydet Çubuğu (Tek belgede tüm sınıfı kaydeder — maksimum kota tasarrufu!)
        val isDarkBottom = isSystemInDarkTheme()
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 6.dp,
            border = BorderStroke(1.dp, cardBorder),
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            CommGradientActionButton(
                text = when {
                    isSaving -> "Kaydediliyor..."
                    hasUnsavedChanges -> "Planı Kaydet ($scheduledCount öğrenci)"
                    else -> "Plan Güncel • Kaydet"
                },
                icon = Icons.Default.Save,
                gradient = if (hasUnsavedChanges) CommDesignTokens.violetGradient(isDarkBottom) else CommDesignTokens.heroGradient(isDarkBottom),
                enabled = !isSaving,
                onClick = {
                    if (isSaving) return@CommGradientActionButton
                    isSaving = true
                    scope.launch {
                        val toSave = config
                        val ok = BirthdayGiftPersistenceHelper.saveBirthdayConfig(
                            context = context,
                            classId = classRoom.id,
                            config = toSave
                        )
                        val latestLocal = BirthdayGiftPersistenceHelper.loadBirthdayConfigLocal(context, classRoom.id) ?: toSave
                        config = latestLocal
                        savedConfig = latestLocal
                        onConfigUpdated(latestLocal)
                        isSaving = false
                        if (ok) {
                            Toast.makeText(
                                context,
                                "Doğum günü hediye planı kaydedildi ($scheduledCount öğrenci planlı).",
                                Toast.LENGTH_LONG
                            ).show()
                        } else {
                            Toast.makeText(
                                context,
                                "Plan cihaza kaydedildi; internet bağlanınca buluta aktarılacak.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("teacher_birthday_save_button")
            )
        }
    }

    if (showPreviewDialog) {
        val sampleStudent = sortedStudents.firstOrNull() ?: Student(
            id = "preview_bday_student",
            fullName = "Örnek Öğrenci",
            gender = "Kız",
            studentNumber = "1"
        )
        val previewEntry = config.entries[sampleStudent.id]?.takeIf { it.isScheduled }
            ?: BirthdayGiftEntry(
                studentId = sampleStudent.id,
                scheduledDateYmd = todayYmd,
                starCount = config.defaultStarCount
            )
        Dialog(
            onDismissRequest = { showPreviewDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            ParentBirthdayGiftSubScreen(
                classId = classRoom.id,
                teacherName = teacherName,
                student = sampleStudent,
                scheduleConfig = config,
                entry = previewEntry,
                initialClaim = null,
                isPreviewSandbox = true,
                onClaimOpened = {},
                onBack = { showPreviewDialog = false }
            )
        }
    }

    if (showPeerPreviewDialog) {
        val senderSample = sortedStudents.firstOrNull() ?: Student(
            id = "preview_sender",
            fullName = "Örnek Gönderen",
            gender = "Erkek",
            studentNumber = "1"
        )
        val recipientSample = sortedStudents.drop(1).firstOrNull() ?: Student(
            id = "preview_recipient",
            fullName = "Örnek Doğum Günü Çocuğu",
            gender = "Kız",
            studentNumber = "2"
        )
        val previewEntry = config.entries[recipientSample.id]?.takeIf { it.isScheduled }
            ?: BirthdayGiftEntry(
                studentId = recipientSample.id,
                scheduledDateYmd = todayYmd,
                starCount = config.defaultStarCount
            )
        ParentBirthdayPeerGiftDialog(
            classId = classRoom.id,
            scheduleConfig = config,
            entry = previewEntry,
            sender = senderSample,
            recipient = recipientSample,
            availableStars = 120,
            alreadySentRecord = null,
            isPreviewSandbox = true,
            onGiftSent = {},
            onDismiss = { showPeerPreviewDialog = false }
        )
    }
}

@Composable
private fun BirthdayHeroStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.15f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, fontSize = 16.sp, color = Color.White, fontWeight = FontWeight.Black)
            Text(label, fontSize = 10.5.sp, color = Color.White.copy(alpha = 0.85f), fontWeight = FontWeight.Bold)
        }
    }
}
