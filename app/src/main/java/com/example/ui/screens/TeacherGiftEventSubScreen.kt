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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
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
import com.example.data.model.ClassRoom
import com.example.data.model.GiftEventClaim
import com.example.data.model.GiftEventConfig
import com.example.data.model.GiftEventEngine
import com.example.data.model.GiftEventTheme
import com.example.data.model.GiftEventWindowStatus
import com.example.data.model.GiftSharingRule
import com.example.data.model.Student
import com.example.data.repository.GiftEventPersistenceHelper
import com.example.ui.components.ThemedGiftBoxArtwork
import kotlinx.coroutines.launch
import java.util.Calendar

private enum class TeacherGiftTrackFilter(val label: String) {
    ALL("Tümü"),
    UNOPENED("Açmadı"),
    SHARING_PENDING("Paylaşım Bekliyor"),
    COMPLETED("Tamamladı")
}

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

    var activeTab by remember { mutableIntStateOf(0) } // 0 = Ayarlar & Kontrol, 1 = Canlı Takip
    var config by remember(classRoom.id) {
        mutableStateOf(
            GiftEventPersistenceHelper.loadConfigLocal(context, classRoom.id)
                ?: GiftEventConfig.createInitial(sortedStudents.size)
        )
    }
    var savedConfig by remember(classRoom.id) { mutableStateOf(config) }
    var claims by remember(classRoom.id, config.campaignId) {
        mutableStateOf(GiftEventPersistenceHelper.loadClassClaimsLocal(context, classRoom.id, config.campaignId))
    }

    var isLoadingConfig by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var isLoadingClaims by remember { mutableStateOf(false) }
    var trackFilter by remember { mutableStateOf(TeacherGiftTrackFilter.ALL) }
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

    // Canlı Takip sekmesine geçildiğinde tek seferlik (cooldown korumalı) katılım listesini çek
    LaunchedEffect(activeTab, classRoom.id, savedConfig.campaignId) {
        if (activeTab == 2 && savedConfig.campaignId.isNotBlank()) {
            isLoadingClaims = true
            claims = GiftEventPersistenceHelper.fetchClassClaimsForTeacher(
                context = context,
                classId = classRoom.id,
                campaignId = savedConfig.campaignId,
                force = false
            )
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
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 10.dp),
            shadowElevation = 4.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            listOf(Color(theme.bgTopHex), Color(theme.bgBottomHex))
                        )
                    )
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(accentColor.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(theme.emoji, fontSize = 24.sp)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = config.effectiveTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val status = GiftEventEngine.resolveWindowStatus(savedConfig)
                            val statusLabel = when (status) {
                                GiftEventWindowStatus.DISABLED -> "Kapalı — Veliler görmüyor"
                                GiftEventWindowStatus.SCHEDULED_LOCKED ->
                                    "Planlı — ${GiftEventEngine.formatShortDateTimeTr(savedConfig.scheduledRevealAtMs)}"
                                GiftEventWindowStatus.ACTIVE ->
                                    if (savedConfig.testOnlyStudentId.isNotBlank()) "Aktif (Sadece 1 Test Öğrencisi)"
                                    else "Aktif — Öğrenciler kutularını açabilir!"
                                GiftEventWindowStatus.ENDED -> "Süresi Doldu (Hatıra Görünümü)"
                            }
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = accentColor,
                                fontWeight = FontWeight.Bold
                            )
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                                color = if (selected) accentColor else Color.White.copy(alpha = 0.14f)
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        color = if (selected) Color(0xFF1E1B18) else Color.White,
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
                                        text = if (config.isEnabled) {
                                            "Açık: Ayarlanan zamana göre veli portalında görünür."
                                        } else {
                                            "Kapalı: Veliler hiçbir şey görmez, bildirim gitmez."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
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
                                    false to "📅 Tarih/Saat Planla",
                                    true to "⚡ Şimdi Hemen Aç"
                                ).forEach { (immediate, label) ->
                                    val sel = config.openImmediately == immediate
                                    Surface(
                                        onClick = { config = config.copy(openImmediately = immediate) },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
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
                            Text(
                                text = "🎨 Etkinlik Teması (Tasarım & Bildirim Dili)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Seçtiğiniz tema; arka plan animasyonlarını, hediye kutularının renklerini, iyi dilek etiketlerini ve bildirim metinlerini otomatik uyarlar.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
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
                                        color = if (isSel) Color(itemTheme.bgTopHex) else MaterialTheme.colorScheme.surfaceVariant,
                                        border = BorderStroke(
                                            1.5.dp,
                                            if (isSel) Color(itemTheme.accentHex) else cardBorderColor
                                        ),
                                        modifier = Modifier.testTag("teacher_gift_theme_${itemTheme.name}")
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
                            TextButton(
                                onClick = {
                                    config = config.copy(
                                        customTitle = config.theme.defaultTitle,
                                        teacherGreetingMessage = config.theme.defaultGreetingTemplate
                                    )
                                }
                            ) {
                                Text("Seçili temanın varsayılan başlık ve tebrik metnini yükle", fontSize = 12.sp)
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
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.65f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "🔒 Sürprizi Bozmadan Güvenli Test & Önizleme",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Velilere hiçbir bildirim göndermeden ve gerçek yıldız yazmadan tüm akışı kendi ekranınızda deneyebilirsiniz.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = { showPreviewSandbox = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(theme.bgTopHex),
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("teacher_gift_preview_sandbox_button")
                            ) {
                                Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Veli Gözüyle Canlı Önizle (0 Bildirim, 0 Kayıt)", fontWeight = FontWeight.ExtraBold)
                            }

                            // Opsiyonel: Sadece tek test öğrencisine açma (sessiz bulut testi)
                            val selectedTestStudent = sortedStudents.firstOrNull { it.id == config.testOnlyStudentId }
                            Box {
                                OutlinedButton(
                                    onClick = { showTestStudentMenu = true },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (selectedTestStudent != null) {
                                            "Hedef Kitle: Sadece ${selectedTestStudent.fullName} (Sessiz Test)"
                                        } else {
                                            "Hedef Kitle: Tüm Sınıf (Normal Yayın)"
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
                        Button(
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
                            enabled = !isSaving && boxValidationError == null,
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(vertical = 15.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("teacher_gift_save_button")
                        ) {
                            if (isSaving) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Kaydediliyor...", fontWeight = FontWeight.ExtraBold)
                            } else {
                                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Ayarları Kaydet ve Uygula", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                            }
                        }

                        OutlinedButton(
                            onClick = { showResetConfirmDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Yeni Etkinlik Turu Başlat (Eski Yıldızlar Korunur)", fontSize = 13.sp)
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
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // =====================================================================
            // SEKME 3: CANLI TAKİP & HEDEFLİ HATIRLATMA
            // =====================================================================
            val claimsByStudentId = remember(claims) { claims.associateBy { it.studentId } }
            val openedList = remember(sortedStudents, claimsByStudentId) {
                sortedStudents.filter { claimsByStudentId[it.id]?.isOpened == true }
            }
            val unopenedList = remember(sortedStudents, claimsByStudentId) {
                sortedStudents.filter { claimsByStudentId[it.id]?.isOpened != true }
            }
            val sharingPendingList = remember(sortedStudents, claimsByStudentId) {
                sortedStudents.filter { st ->
                    val c = claimsByStudentId[st.id]
                    c != null && c.isOpened && c.remainingShareStars > 0
                }
            }
            val completedList = remember(sortedStudents, claimsByStudentId) {
                sortedStudents.filter { claimsByStudentId[it.id]?.isFullyShared == true }
            }
            val totalSharedStarsAll = remember(claims) { claims.sumOf { it.totalSharedStars } }

            val visibleStudents = remember(sortedStudents, claimsByStudentId, trackFilter) {
                when (trackFilter) {
                    TeacherGiftTrackFilter.ALL -> sortedStudents
                    TeacherGiftTrackFilter.UNOPENED -> unopenedList
                    TeacherGiftTrackFilter.SHARING_PENDING -> sharingPendingList
                    TeacherGiftTrackFilter.COMPLETED -> completedList
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Özet Sayaçlar + Yenile
                item(key = "track_kpis") {
                    Surface(
                        color = surfaceColor,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, cardBorderColor)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Sınıf Katılım Özeti",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                IconButton(
                                    onClick = {
                                        if (isLoadingClaims) return@IconButton
                                        isLoadingClaims = true
                                        scope.launch {
                                            claims = GiftEventPersistenceHelper.fetchClassClaimsForTeacher(
                                                context = context,
                                                classId = classRoom.id,
                                                campaignId = savedConfig.campaignId,
                                                force = true
                                            )
                                            isLoadingClaims = false
                                        }
                                    },
                                    modifier = Modifier.testTag("teacher_gift_refresh_claims_button")
                                ) {
                                    if (isLoadingClaims) {
                                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                    } else {
                                        Icon(Icons.Default.Refresh, contentDescription = "Yenile", modifier = Modifier.size(22.dp))
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                GiftKpiPill("Kutu Açan", "${openedList.size}/${sortedStudents.size}", Color(0xFF2563EB), Modifier.weight(1f))
                                GiftKpiPill("Tamamlayan", "${completedList.size}/${sortedStudents.size}", Color(0xFF059669), Modifier.weight(1f))
                                GiftKpiPill("Paylaşılan", "$totalSharedStarsAll ⭐", Color(0xFFD97706), Modifier.weight(1f))
                            }

                            // Toplu Hedefli Hatırlatma Butonları
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        val count = GiftEventPersistenceHelper.sendTargetedReminderPush(
                                            classId = classRoom.id,
                                            config = savedConfig,
                                            targetStudentIds = unopenedList.map { it.id },
                                            isForSharing = false
                                        )
                                        Toast.makeText(
                                            context,
                                            if (count > 0) "$count öğrenciye kutu açma hatırlatması gönderildi!"
                                            else "Hatırlatılacak öğrenci bulunmuyor.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    enabled = savedConfig.isEnabled && unopenedList.isNotEmpty(),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("teacher_gift_remind_unopened_button")
                                ) {
                                    Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Açmayanlara (${unopenedList.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }

                                OutlinedButton(
                                    onClick = {
                                        val count = GiftEventPersistenceHelper.sendTargetedReminderPush(
                                            classId = classRoom.id,
                                            config = savedConfig,
                                            targetStudentIds = sharingPendingList.map { it.id },
                                            isForSharing = true
                                        )
                                        Toast.makeText(
                                            context,
                                            if (count > 0) "$count öğrenciye yıldız paylaşımı hatırlatması gönderildi!"
                                            else "Paylaşımı bekleyen öğrenci yok.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    enabled = savedConfig.isEnabled && sharingPendingList.isNotEmpty(),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("teacher_gift_remind_unshared_button")
                                ) {
                                    Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Paylaşmayan (${sharingPendingList.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Filtre Çipleri
                item(key = "track_filters") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TeacherGiftTrackFilter.entries.forEach { f ->
                            val sel = trackFilter == f
                            Surface(
                                onClick = { trackFilter = f },
                                shape = RoundedCornerShape(12.dp),
                                color = if (sel) MaterialTheme.colorScheme.primary else surfaceColor,
                                border = BorderStroke(1.dp, if (sel) MaterialTheme.colorScheme.primary else cardBorderColor)
                            ) {
                                Text(
                                    text = f.label,
                                    color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }

                // Öğrenci Durum Listesi
                items(visibleStudents, key = { "track_${it.id}" }) { st ->
                    val stClaim = claimsByStudentId[st.id]
                    val isOpened = stClaim?.isOpened == true
                    val isDone = stClaim?.isFullyShared == true
                    val badgeColor = when {
                        isDone -> Color(0xFF059669)
                        isOpened -> Color(0xFFD97706)
                        else -> Color(0xFF64748B)
                    }
                    val statusDesc = when {
                        isDone -> "Tamamladı • +${stClaim!!.wonStars} ⭐ kazandı, ${stClaim.totalSharedStars} ⭐ paylaştı (${stClaim.sharedRecipientCount} kişi)"
                        isOpened -> "Açtı (+${stClaim!!.wonStars} ⭐) • ${stClaim.totalSharedStars} ⭐ paylaştı, ${stClaim.remainingShareStars} ⭐ kaldı"
                        else -> "Henüz hediye kutusunu açmadı"
                    }

                    Surface(
                        color = surfaceColor,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, cardBorderColor)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(badgeColor.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isDone) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = badgeColor, modifier = Modifier.size(20.dp))
                                } else {
                                    Text(
                                        text = st.studentNumber.ifBlank { st.fullName.take(1) },
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 12.sp,
                                        color = badgeColor
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = st.fullName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = statusDesc,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeColor
                                )
                            }
                            if (!isDone && savedConfig.isEnabled) {
                                IconButton(
                                    onClick = {
                                        val sent = GiftEventPersistenceHelper.sendTargetedReminderPush(
                                            classId = classRoom.id,
                                            config = savedConfig,
                                            targetStudentIds = listOf(st.id),
                                            isForSharing = isOpened
                                        )
                                        Toast.makeText(
                                            context,
                                            if (sent > 0) "${st.fullName} için hatırlatma gönderildi!"
                                            else "Hatırlatma gönderilemedi (test kısıtı aktif olabilir).",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                ) {
                                    Icon(
                                        Icons.Default.NotificationsActive,
                                        contentDescription = "Hatırlatma Gönder",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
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
        AlertDialog(
            onDismissRequest = { showResetConfirmDialog = false },
            title = { Text("Yeni Hediye Etkinliği Başlat", fontWeight = FontWeight.ExtraBold) },
            text = {
                Text(
                    "Yeni bir kampanya kimliği oluşturulur ve tüm öğrenciler yeni etkinlikte tekrar kutu açabilir. " +
                        "Önceki etkinlikte kazanılan yıldızlar kesinlikle silinmez, Yıldız Geçmişi'nde korunur."
                )
            },
            confirmButton = {
                Button(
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
                        claims = emptyList()
                    }
                ) {
                    Text("Yeni Tur Oluştur")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirmDialog = false }) {
                    Text("Vazgeç")
                }
            }
        )
    }
}

@Composable
private fun GiftKpiPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = accent.copy(alpha = 0.1f),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = label, fontSize = 11.sp, color = accent, fontWeight = FontWeight.Bold)
            Text(text = value, fontSize = 15.sp, color = accent, fontWeight = FontWeight.Black)
        }
    }
}
