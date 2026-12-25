package com.example.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.BirthdayGiftScheduleConfig
import com.example.data.model.ClassRoom
import com.example.data.model.GiftEventConfig
import com.example.data.model.GiftEventEngine
import com.example.data.model.GiftEventTheme
import com.example.data.model.GiftEventWindowStatus
import com.example.data.model.GiftSharingRule
import com.example.data.model.Student
import com.example.data.model.TeacherGiftTrackingSnapshot
import com.example.data.repository.BirthdayGiftPersistenceHelper
import com.example.data.repository.GiftEventPersistenceHelper
import com.example.ui.components.ThemedGiftBoxArtwork
import kotlinx.coroutines.launch
import java.util.Calendar

@Composable
fun TeacherGiftEventSubScreen(
    classRoom: ClassRoom,
    teacherName: String,
    students: List<Student>,
    isDarkTheme: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val sortedStudents = remember(students) {
        students.sortedWith(
            compareBy<Student> { it.studentNumber.toIntOrNull() ?: Int.MAX_VALUE }
                .thenBy { it.fullName.lowercase() }
        )
    }

    var activeTab by rememberSaveable(classRoom.id) { mutableIntStateOf(0) } // 0 = Etkinlik, 1 = Doğum Günü, 2 = Birleşik Takip
    var config by remember(classRoom.id) {
        mutableStateOf(
            GiftEventPersistenceHelper.loadConfigLocal(context, classRoom.id)
                ?: GiftEventConfig.createInitial(sortedStudents.size)
        )
    }
    var savedConfig by remember(classRoom.id) { mutableStateOf(config) }
    var trackingSnapshot by remember(classRoom.id) {
        mutableStateOf(BirthdayGiftPersistenceHelper.loadTeacherTrackingSnapshotLocal(context, classRoom.id))
    }
    var birthdayConfigForTrack by remember(classRoom.id) {
        mutableStateOf(
            BirthdayGiftPersistenceHelper.loadBirthdayConfigLocal(context, classRoom.id)
                ?: BirthdayGiftScheduleConfig()
        )
    }

    var isLoadingConfig by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var isLoadingClaims by remember { mutableStateOf(false) }
    var isSyncingBirthdayStars by remember { mutableStateOf(false) }
    var showPreviewSandbox by remember { mutableStateOf(false) }
    var showResetConfirmDialog by remember { mutableStateOf(false) }
    var showTestStudentMenu by remember { mutableStateOf(false) }

    // İlk açılışta 1 belgelik güncel ayarı çek
    LaunchedEffect(classRoom.id) {
        isLoadingConfig = true
        val remote = GiftEventPersistenceHelper.fetchConfigIfStale(
            context = context,
            classId = classRoom.id,
            force = true
        )
        if (remote != null) {
            config = remote
            savedConfig = remote
        }
        isLoadingConfig = false
    }

    // Birleşik Takip sekmesine geçildiğinde tek koleksiyon sorgusuyla (30 sn cooldown korumalı)
    // tüm etkinlikler + doğum günleri + arkadaş hediyelerini çek
    LaunchedEffect(activeTab, classRoom.id) {
        if (activeTab == 2) {
            isLoadingClaims = true
            BirthdayGiftPersistenceHelper.loadBirthdayConfigLocal(context, classRoom.id)?.let {
                birthdayConfigForTrack = it
            }
            trackingSnapshot = BirthdayGiftPersistenceHelper.fetchUnifiedTeacherGiftTracking(
                context = context,
                classId = classRoom.id,
                force = false
            )
            val reconcileResult = BirthdayGiftPersistenceHelper.reconcileMissingBirthdayGiftStarRecordsForTeacherDetailed(
                context = context,
                classId = classRoom.id,
                students = sortedStudents,
                trackingSnapshotOverride = trackingSnapshot,
                force = true
            )
            if (reconcileResult.totalVisibleRestored > 0 || reconcileResult.failedCount > 0) {
                Toast.makeText(context, reconcileResult.buildUserFeedbackMessage(), Toast.LENGTH_LONG).show()
            }
            BirthdayGiftPersistenceHelper.fetchBirthdayConfigIfStale(
                context = context,
                classId = classRoom.id,
                force = false
            )?.let { birthdayConfigForTrack = it }
            isLoadingClaims = false
        }
    }

    val boxValidationError = remember(config.boxStarValues, config.sharingRule, sortedStudents.size) {
        GiftEventEngine.validateConfigBoxes(
            boxValues = config.boxStarValues,
            sharingRule = config.sharingRule,
            studentCount = sortedStudents.size
        )
    }

    val theme = config.theme
    val surfaceColor = MaterialTheme.colorScheme.surface
    val cardBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)
    val accentColor = Color(theme.accentHex)

    fun openDateTimePicker(initialMs: Long, onPicked: (Long) -> Unit) {
        val cal = Calendar.getInstance().apply {
            timeInMillis = if (initialMs > 0L) initialMs else System.currentTimeMillis()
        }
        DatePickerDialog(
            context,
            { _, year, month, day ->
                TimePickerDialog(
                    context,
                    { _, hour, minute ->
                        val pickedCal = Calendar.getInstance().apply {
                            set(year, month, day, hour, minute, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        onPicked(pickedCal.timeInMillis)
                    },
                    cal.get(Calendar.HOUR_OF_DAY),
                    cal.get(Calendar.MINUTE),
                    true
                ).show()
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    fun persistConfig(newConfig: GiftEventConfig, notifyNow: Boolean, successToast: String) {
        val err = GiftEventEngine.validateConfigBoxes(
            boxValues = newConfig.boxStarValues,
            sharingRule = newConfig.sharingRule,
            studentCount = sortedStudents.size
        )
        if (err != null) {
            Toast.makeText(context, err, Toast.LENGTH_LONG).show()
            return
        }
        if (newConfig.hasEndTime && newConfig.endAtMs > 0L && !newConfig.openImmediately &&
            newConfig.endAtMs <= newConfig.scheduledRevealAtMs
        ) {
            Toast.makeText(context, "Bitiş zamanı açılış zamanından sonra olmalıdır.", Toast.LENGTH_LONG).show()
            return
        }
        isSaving = true
        scope.launch {
            val ok = GiftEventPersistenceHelper.saveConfig(
                context = context,
                classId = classRoom.id,
                config = newConfig,
                notifyParentsNow = notifyNow
            )
            isSaving = false
            if (ok) {
                config = newConfig
                savedConfig = newConfig
                Toast.makeText(context, successToast, Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(context, "Ayarlar kaydedilemedi, internet bağlantısını kontrol edin.", Toast.LENGTH_LONG).show()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        // --- ÜST HERO BAŞLIK + SEKME SEÇİCİ ---
        Surface(
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 10.dp),
            shadowElevation = 6.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            listOf(Color(theme.bgTopHex), Color(theme.bgBottomHex))
                        )
                    )
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 28.dp, y = (-26).dp)
                        .size(120.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.14f))
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(x = (-22).dp, y = 24.dp)
                        .size(90.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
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
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(theme.emoji, fontSize = 24.sp)
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = config.effectiveTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val status = GiftEventEngine.resolveWindowStatus(savedConfig)
                            val statusLabel = when (status) {
                                GiftEventWindowStatus.DISABLED -> "Kapalı"
                                GiftEventWindowStatus.SCHEDULED_LOCKED ->
                                    "Planlı • ${GiftEventEngine.formatShortDateTimeTr(savedConfig.scheduledRevealAtMs)}"
                                GiftEventWindowStatus.ACTIVE ->
                                    if (savedConfig.testOnlyStudentId.isNotBlank()) "Aktif • Test Modu"
                                    else "Aktif • Kutular Açık"
                                GiftEventWindowStatus.ENDED -> "Süresi Doldu"
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color.White.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = statusLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accentColor,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                        }
                        if (isLoadingConfig) {
                            CircularProgressIndicator(
                                color = accentColor,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // 3 Sekmeli Geçiş Barı: Etkinlik | Doğum Günü | Takip
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.Black.copy(alpha = 0.18f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf("🎁 Etkinlik", "🎂 Doğum Günü", "📊 Takip").forEachIndexed { idx, label ->
                                val selected = activeTab == idx
                                Surface(
                                    onClick = { activeTab = idx },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("teacher_gift_tab_$idx"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) accentColor else Color.Transparent,
                                    shadowElevation = if (selected) 2.dp else 0.dp
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            color = if (selected) Color(0xFF1E1B18) else Color.White.copy(alpha = 0.9f),
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (activeTab == 0) {
            // =====================================================================
            // SEKME 1: AYARLAR & KONTROL
            // =====================================================================
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Etkinlik Aç/Kapa & Zamanlama
                item(key = "master_control") {
                    Surface(
                        color = surfaceColor,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, cardBorderColor)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Etkinliği Aktif Et",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = if (config.isEnabled) "Veli portalında görünür" else "Velilere gizli",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = config.isEnabled,
                                    onCheckedChange = { checked ->
                                        config = config.copy(isEnabled = checked)
                                    },
                                    modifier = Modifier.testTag("teacher_gift_enabled_switch")
                                )
                            }

                            // Açılış Modu: Planlı Tarih/Saat vs Şimdi Aç
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    false to "📅 Tarih Planla",
                                    true to "⚡ Şimdi Aç"
                                ).forEach { (immediate, label) ->
                                    val sel = config.openImmediately == immediate
                                    Surface(
                                        onClick = { config = config.copy(openImmediately = immediate) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp),
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                        border = BorderStroke(1.dp, if (sel) MaterialTheme.colorScheme.primary else cardBorderColor)
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = label,
                                                color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                }
                            }

                            if (!config.openImmediately) {
                                OutlinedButton(
                                    onClick = {
                                        openDateTimePicker(config.scheduledRevealAtMs) { picked ->
                                            val updatedEnd = if (config.hasEndTime && config.endAtMs <= picked) {
                                                GiftEventConfig.defaultEndTimeAfter(picked)
                                            } else config.endAtMs
                                            config = config.copy(scheduledRevealAtMs = picked, endAtMs = updatedEnd)
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Açılış & Bildirim: ${GiftEventEngine.formatShortDateTimeTr(config.scheduledRevealAtMs)}",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // Opsiyonel Bitiş Süresi
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Bitiş Süresi Belirle",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Açıkken çocuklara hediye ve paylaşım için kalan süre geri sayımı gösterilir.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = config.hasEndTime,
                                    onCheckedChange = { enabled ->
                                        val nextEnd = if (enabled && config.endAtMs <= 0L) {
                                            GiftEventConfig.defaultEndTimeAfter(
                                                if (config.openImmediately) System.currentTimeMillis() else config.scheduledRevealAtMs
                                            )
                                        } else config.endAtMs
                                        config = config.copy(hasEndTime = enabled, endAtMs = nextEnd)
                                    }
                                )
                            }

                            if (config.hasEndTime) {
                                OutlinedButton(
                                    onClick = {
                                        val base = config.endAtMs.takeIf { it > 0L }
                                            ?: GiftEventConfig.defaultEndTimeAfter(config.scheduledRevealAtMs)
                                        openDateTimePicker(base) { picked ->
                                            config = config.copy(endAtMs = picked)
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Bitiş Zamanı: ${GiftEventEngine.formatShortDateTimeTr(config.endAtMs)}",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Özel Gün & Bayram Teması Seçici
                item(key = "theme_picker") {
                    Surface(
                        color = surfaceColor,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, cardBorderColor)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "🎨 Etkinlik Teması",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                TextButton(
                                    onClick = {
                                        config = config.copy(
                                            customTitle = config.theme.defaultTitle,
                                            teacherGreetingMessage = config.theme.defaultGreetingTemplate
                                        )
                                    }
                                ) {
                                    Text("Varsayılan Metin", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                GiftEventTheme.entries.forEach { itemTheme ->
                                    val isSel = config.theme == itemTheme
                                    Surface(
                                        onClick = {
                                            val oldTheme = config.theme
                                            val nextTitle = if (config.customTitle.isBlank() || config.customTitle == oldTheme.defaultTitle) {
                                                itemTheme.defaultTitle
                                            } else config.customTitle
                                            val nextGreeting = if (config.teacherGreetingMessage.isBlank() ||
                                                config.teacherGreetingMessage == oldTheme.defaultGreetingTemplate
                                            ) {
                                                itemTheme.defaultGreetingTemplate
                                            } else config.teacherGreetingMessage
                                            config = config.copy(
                                                theme = itemTheme,
                                                customTitle = nextTitle,
                                                teacherGreetingMessage = nextGreeting
                                            )
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (isSel) Color(itemTheme.bgTopHex) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        border = BorderStroke(
                                            1.5.dp,
                                            if (isSel) Color(itemTheme.accentHex) else cardBorderColor
                                        ),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("teacher_gift_theme_${itemTheme.name}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(itemTheme.emoji, fontSize = 18.sp)
                                            Text(
                                                text = itemTheme.shortLabel,
                                                color = if (isSel) Color.White else MaterialTheme.colorScheme.onSurface,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. 4 Hediye Kutusu Yıldız Değerleri
                item(key = "box_values") {
                    Surface(
                        color = surfaceColor,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, cardBorderColor)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "🎁 4 Sürpriz Kutunun Yıldız Değerleri",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = {
                                        config = config.copy(
                                            boxStarValues = GiftEventEngine.recommendedBoxValuesForClassSize(sortedStudents.size)
                                        )
                                    }
                                ) {
                                    Text("Mevcuda Göre Ayarla", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Text(
                                text = "Sınıf mevcudu: ${sortedStudents.size} öğrenci. Kutuların sırası her öğrenci için bağımsız ve rastgele karıştırılır.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            val boxes = config.safeBoxValues
                            val boxColors = theme.boxPaletteHex.map { Color(it) }
                            val ribbonColors = theme.ribbonPaletteHex.map { Color(it) }
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                boxes.forEachIndexed { idx, value ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(Color(theme.bgTopHex)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                ThemedGiftBoxArtwork(
                                                    theme = theme,
                                                    boxIndex = idx,
                                                    boxColor = boxColors[idx % boxColors.size],
                                                    ribbonColor = ribbonColors[idx % ribbonColors.size],
                                                    modifier = Modifier.size(34.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = "${idx + 1}. ${theme.boxLabels.getOrElse(idx) { "Hediye Kutusu" }}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(
                                                onClick = {
                                                    val updated = boxes.toMutableList()
                                                    updated[idx] = (value - 5).coerceAtLeast(5)
                                                    config = config.copy(boxStarValues = updated)
                                                }
                                            ) {
                                                Icon(Icons.Default.Remove, contentDescription = "5 Azalt", modifier = Modifier.size(20.dp))
                                            }
                                            Text(
                                                text = "$value ⭐",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Black,
                                                modifier = Modifier.width(56.dp),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            IconButton(
                                                onClick = {
                                                    val updated = boxes.toMutableList()
                                                    updated[idx] = (value + 5).coerceAtMost(250)
                                                    config = config.copy(boxStarValues = updated)
                                                }
                                            ) {
                                                Icon(Icons.Default.Add, contentDescription = "5 Artır", modifier = Modifier.size(20.dp))
                                            }
                                        }
                                    }
                                }
                            }

                            if (boxValidationError != null) {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Warning,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = boxValidationError,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Paylaşım Kuralı Seçimi
                item(key = "sharing_rule") {
                    Surface(
                        color = surfaceColor,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, cardBorderColor)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "🤝 Arkadaşa Yıldız Paylaşım Kuralı",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                            GiftSharingRule.entries.forEach { rule ->
                                val selected = config.sharingRule == rule
                                Surface(
                                    onClick = { config = config.copy(sharingRule = rule) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f) else Color.Transparent,
                                    border = BorderStroke(
                                        1.5.dp,
                                        if (selected) MaterialTheme.colorScheme.primary else cardBorderColor
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RadioButton(
                                            selected = selected,
                                            onClick = { config = config.copy(sharingRule = rule) }
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = rule.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = rule.subtitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. Başlık & Öğretmen Tebrik Mesajı
                item(key = "greeting_editor") {
                    Surface(
                        color = surfaceColor,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, cardBorderColor)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "✉️ Etkinlik Başlığı & Öğretmen Tebrik Kartı",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                            OutlinedTextField(
                                value = config.customTitle,
                                onValueChange = { config = config.copy(customTitle = it) },
                                label = { Text("Etkinlik Başlığı") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = config.teacherGreetingMessage,
                                onValueChange = { config = config.copy(teacherGreetingMessage = it) },
                                label = { Text("Öğrencilere Özel Tebrik Mesajı") },
                                supportingText = { Text("[Öğrenci Adı] yazdığınız yer her çocuğun kendi adıyla otomatik değişir.") },
                                minLines = 3,
                                maxLines = 6,
                                modifier = Modifier.fillMaxWidth()
                            )
                            TextButton(
                                onClick = {
                                    config = config.copy(
                                        teacherGreetingMessage = config.teacherGreetingMessage + " [Öğrenci Adı]"
                                    )
                                }
                            ) {
                                Text("+ [Öğrenci Adı] Yer Tutucusu Ekle", fontSize = 12.sp)
                            }
                        }
                    }
                }

                // 6. Sessiz Test & Veli Gözüyle Canlı Önizleme
                item(key = "silent_test_section") {
                    Surface(
                        color = surfaceColor,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.65f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "🔒 Güvenli Test & Canlı Önizleme",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Button(
                                onClick = { showPreviewSandbox = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(theme.bgTopHex),
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(vertical = 13.dp, horizontal = 16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("teacher_gift_preview_sandbox_button")
                            ) {
                                Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Veli Gözüyle Canlı Önizle", fontWeight = FontWeight.ExtraBold)
                            }

                            // Opsiyonel: Sadece tek test öğrencisine açma (sessiz bulut testi)
                            val selectedTestStudent = sortedStudents.firstOrNull { it.id == config.testOnlyStudentId }
                            Box {
                                OutlinedButton(
                                    onClick = { showTestStudentMenu = true },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (selectedTestStudent != null) {
                                            "Hedef: Sadece ${selectedTestStudent.fullName} (Test)"
                                        } else {
                                            "Hedef: Tüm Sınıf"
                                        },
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                DropdownMenu(
                                    expanded = showTestStudentMenu,
                                    onDismissRequest = { showTestStudentMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("🌍 Tüm Sınıf (Normal Yayın)", fontWeight = FontWeight.Bold) },
                                        onClick = {
                                            config = config.copy(testOnlyStudentId = "")
                                            showTestStudentMenu = false
                                        }
                                    )
                                    sortedStudents.forEach { st ->
                                        DropdownMenuItem(
                                            text = { Text("🔒 Sadece ${st.fullName} (Sessiz Test)") },
                                            onClick = {
                                                config = config.copy(testOnlyStudentId = st.id)
                                                showTestStudentMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 7. Kaydet & Yeni Kampanya Başlat Butonları
                item(key = "save_actions") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CommGradientActionButton(
                            text = if (isSaving) "Kaydediliyor..." else "Ayarları Kaydet ve Uygula",
                            icon = Icons.Default.Save,
                            gradient = CommDesignTokens.heroGradient(isDarkTheme),
                            enabled = !isSaving && boxValidationError == null,
                            onClick = {
                                val shouldNotifyNow = config.isEnabled &&
                                    config.openImmediately &&
                                    (!savedConfig.isEnabled || !savedConfig.openImmediately || savedConfig.campaignId != config.campaignId)
                                persistConfig(
                                    newConfig = config,
                                    notifyNow = shouldNotifyNow,
                                    successToast = when {
                                        !config.isEnabled -> "Etkinlik kapatıldı ve kaydedildi."
                                        config.openImmediately -> "Etkinlik hemen açıldı ve kaydedildi!"
                                        else -> "Etkinlik ${GiftEventEngine.formatShortDateTimeTr(config.scheduledRevealAtMs)} için planlandı!"
                                    }
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("teacher_gift_save_button")
                        )

                        OutlinedButton(
                            onClick = { showResetConfirmDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Yeni Etkinlik Turu Başlat", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else if (activeTab == 1) {
            // =====================================================================
            // SEKME 2: GİZLİ PLANLAMALI DOĞUM GÜNÜ HEDİYELERİ
            // =====================================================================
            TeacherBirthdayGiftTab(
                classRoom = classRoom,
                teacherName = teacherName,
                sortedStudents = sortedStudents,
                onConfigUpdated = { updated -> birthdayConfigForTrack = updated },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // =====================================================================
            // SEKME 3: BİRLEŞİK HEDİYE TAKİP MERKEZİ (ETKİNLİK + DOĞUM GÜNÜ + ARKADAŞ)
            // =====================================================================
            TeacherGiftTrackingTab(
                classRoom = classRoom,
                savedConfig = savedConfig,
                birthdayConfig = birthdayConfigForTrack,
                trackingSnapshot = trackingSnapshot,
                sortedStudents = sortedStudents,
                isLoading = isLoadingClaims,
                isSyncingStars = isSyncingBirthdayStars,
                onSyncMissingStars = {
                    if (isSyncingBirthdayStars) return@TeacherGiftTrackingTab
                    isSyncingBirthdayStars = true
                    scope.launch {
                        val freshTracking = BirthdayGiftPersistenceHelper.fetchUnifiedTeacherGiftTracking(
                            context = context,
                            classId = classRoom.id,
                            force = true,
                            ignoreCooldown = true
                        )
                        trackingSnapshot = freshTracking
                        val result = BirthdayGiftPersistenceHelper.reconcileMissingBirthdayGiftStarRecordsForTeacherDetailed(
                            context = context,
                            classId = classRoom.id,
                            students = sortedStudents,
                            trackingSnapshotOverride = freshTracking,
                            force = true,
                            ignoreCooldown = true
                        )
                        isSyncingBirthdayStars = false
                        Toast.makeText(context, result.buildUserFeedbackMessage(), Toast.LENGTH_LONG).show()
                    }
                },
                onRefreshAll = {
                    if (isLoadingClaims) return@TeacherGiftTrackingTab
                    isLoadingClaims = true
                    scope.launch {
                        trackingSnapshot = BirthdayGiftPersistenceHelper.fetchUnifiedTeacherGiftTracking(
                            context = context,
                            classId = classRoom.id,
                            force = true,
                            ignoreCooldown = true
                        )
                        val result = BirthdayGiftPersistenceHelper.reconcileMissingBirthdayGiftStarRecordsForTeacherDetailed(
                            context = context,
                            classId = classRoom.id,
                            students = sortedStudents,
                            trackingSnapshotOverride = trackingSnapshot,
                            force = true,
                            ignoreCooldown = true
                        )
                        if (result.totalVisibleRestored > 0 || result.failedCount > 0) {
                            Toast.makeText(context, result.buildUserFeedbackMessage(), Toast.LENGTH_LONG).show()
                        }
                        BirthdayGiftPersistenceHelper.fetchBirthdayConfigIfStale(
                            context = context,
                            classId = classRoom.id,
                            force = true
                        )?.let { birthdayConfigForTrack = it }
                        isLoadingClaims = false
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }

    // --- VELİ GÖZÜYLE CANLI ÖNİZLEME (SANDBOX) DİYALOĞU ---
    if (showPreviewSandbox) {
        val sampleStudent = sortedStudents.firstOrNull() ?: Student(
            id = "preview_student",
            fullName = "Örnek Öğrenci",
            gender = "Kız",
            studentNumber = "1"
        )
        Dialog(
            onDismissRequest = { showPreviewSandbox = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            ParentGiftEventSubScreen(
                classId = classRoom.id,
                teacherName = teacherName,
                student = sampleStudent,
                allStudents = sortedStudents.ifEmpty {
                    listOf(
                        sampleStudent,
                        Student(id = "demo_2", fullName = "Ayşe Demir", gender = "Kız", studentNumber = "2"),
                        Student(id = "demo_3", fullName = "Mehmet Kaya", gender = "Erkek", studentNumber = "3"),
                        Student(id = "demo_4", fullName = "Zeynep Yılmaz", gender = "Kız", studentNumber = "4")
                    )
                },
                config = config.copy(isEnabled = true, openImmediately = true),
                initialClaim = null,
                incomingStarRecords = emptyList(),
                isPreviewSandbox = true,
                onClaimUpdated = {},
                onBack = { showPreviewSandbox = false }
            )
        }
    }

    // --- YENİ KAMPANYA / SIFIRLAMA ONAY DİYALOĞU ---
    if (showResetConfirmDialog) {
        Dialog(
            onDismissRequest = { showResetConfirmDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .widthIn(max = 460.dp),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 16.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    CommGradientDialogHeader(
                        title = "Yeni Etkinlik Turu",
                        subtitle = "Eski yıldızlar korunur",
                        icon = Icons.Default.RestartAlt,
                        gradient = CommDesignTokens.amberGradient(isDarkTheme),
                        onDismiss = { showResetConfirmDialog = false }
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = "Yeni kampanya kimliği oluşturulur ve tüm öğrenciler tekrar kutu açabilir. Önceki yıldızlar Yıldız Geçmişi'nde korunur.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showResetConfirmDialog = false },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Vazgeç", fontWeight = FontWeight.Bold)
                            }
                            CommGradientActionButton(
                                text = "Yeni Tur Başlat",
                                icon = Icons.Default.CardGiftcard,
                                gradient = CommDesignTokens.amberGradient(isDarkTheme),
                                onClick = {
                                    showResetConfirmDialog = false
                                    val freshCampaign = config.copy(
                                        campaignId = "gift_${System.currentTimeMillis()}",
                                        isEnabled = false
                                    )
                                    persistConfig(
                                        newConfig = freshCampaign,
                                        notifyNow = false,
                                        successToast = "Yeni etkinlik turu hazırlandı (şimdilik kapalı). Hazır olunca aktif edebilirsiniz."
                                    )
                                },
                                modifier = Modifier.weight(1.3f)
                            )
                        }
                    }
                }
            }
        }
    }
}
