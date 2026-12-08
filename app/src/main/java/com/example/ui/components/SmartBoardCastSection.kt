package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizBorder
import com.example.ui.theme.BirizDarkCardBorder
import com.example.ui.theme.BirizDarkCardGlass
import com.example.ui.theme.BirizDarkTextMuted
import com.example.ui.theme.BirizDarkTextPrimary
import com.example.ui.theme.BirizDarkTextSecondary
import com.example.ui.theme.BirizError
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizSuccess
import com.example.ui.theme.BirizSurfaceVariant
import com.example.ui.theme.BirizTextMuted
import com.example.ui.theme.BirizTextSecondary
import com.example.ui.theme.BirizTurquoise
import com.example.util.InstalledAppInfo
import com.example.util.InstalledAppsHelper

private data class QuickEduProgram(
    val emoji: String,
    val title: String,
    val url: String
)

private val PRESET_EDU_PROGRAMS = listOf(
    QuickEduProgram("📐", "GeoGebra", "https://www.geogebra.org/classic"),
    QuickEduProgram("🧪", "PhET Fen", "https://phet.colorado.edu/tr/"),
    QuickEduProgram("🐱", "Scratch", "https://scratch.mit.edu/projects/editor/"),
    QuickEduProgram("🎯", "Wordwall", "https://wordwall.net/tr"),
    QuickEduProgram("🎵", "Music Lab", "https://musiclab.chromeexperiments.com/"),
    QuickEduProgram("🧮", "Toy Theater", "https://toytheater.com/category/math/"),
    QuickEduProgram("🇹🇷", "EBA", "https://www.eba.gov.tr"),
    QuickEduProgram("🌍", "Earth", "https://earth.google.com/web/")
)

private val QUICK_URL_HINTS = listOf(
    "YouTube" to "https://www.youtube.com",
    "Kahoot" to "https://kahoot.it",
    "Wordwall" to "https://wordwall.net",
    "EBA" to "https://www.eba.gov.tr"
)

@Composable
fun SmartBoardCastSection(
    isDarkTheme: Boolean,
    activeCastTitle: String?,
    activeCastType: String?,
    isBroadcasting: Boolean,
    uploadProgress: Float,
    statusMessage: String?,
    isScreenMirrorPaused: Boolean = false,
    screenMirrorPauseReason: String? = null,
    screenMirrorPackageName: String? = null,
    onCastFile: (Uri) -> Unit,
    onCastUrlOrProgram: (url: String, title: String, isProgram: Boolean) -> Unit,
    onStartAppMirror: (packageName: String, appName: String, resultCode: Int, data: Intent) -> Unit = { _, _, _, _ -> },
    onStopCast: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var selectedTab by remember { mutableIntStateOf(0) }
    var urlInput by remember { mutableStateOf("") }
    var urlTitleInput by remember { mutableStateOf("") }
    var programUrlInput by remember { mutableStateOf("") }
    var programNameInput by remember { mutableStateOf("") }

    var installedApps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var isLoadingApps by remember { mutableStateOf(false) }
    var appSearchQuery by remember { mutableStateOf("") }
    var hasUsageAccess by remember { mutableStateOf(InstalledAppsHelper.hasUsageStatsPermission(context)) }
    // 0: Telefon Uygulamaları, 1: Web Eğitim Araçları
    var programSubTab by remember { mutableIntStateOf(0) }

    var pendingMirrorTarget by remember { mutableStateOf<Pair<String, String>?>(null) }

    val primaryText = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
    val mutedText = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted
    val cardBg = if (isDarkTheme) BirizDarkCardGlass else BirizSurfaceVariant.copy(alpha = 0.7f)
    val cardBorder = if (isDarkTheme) BirizDarkCardBorder else BirizBorder.copy(alpha = 0.65f)
    val tileBg = if (isDarkTheme) Color(0x22FFFFFF) else Color.White

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasUsageAccess = InstalledAppsHelper.hasUsageStatsPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(selectedTab, programSubTab) {
        if (selectedTab == 2 && programSubTab == 0 && installedApps.isEmpty() && !isLoadingApps) {
            isLoadingApps = true
            installedApps = InstalledAppsHelper.loadLaunchableApps(context)
            isLoadingApps = false
        }
    }

    val screenCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val target = pendingMirrorTarget
        pendingMirrorTarget = null
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null && target != null) {
            onStartAppMirror(target.first, target.second, result.resultCode, data)
        }
    }

    val requestScreenMirrorForApp: (String, String) -> Unit = { pkg, appName ->
        val pm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
        if (pm != null) {
            pendingMirrorTarget = pkg to appName
            screenCaptureLauncher.launch(pm.createScreenCaptureIntent())
        }
    }

    // Sıfır izinli dosya seçici (SAF OpenDocument)
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onCastFile(uri)
        }
    }

    // Sıfır izinli Android Photo Picker (Fotoğraf & Video)
    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onCastFile(uri)
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // ─────────────────────────────────────────────────────────────────
        // AKTİF YAYIN DURUMU (Varsa en üstte belirgin vurgu şeridi)
        // ─────────────────────────────────────────────────────────────────
        if (!activeCastTitle.isNullOrBlank()) {
            val isMirror = activeCastType == "SCREEN_MIRROR"
            val accentColor = when {
                isMirror && !isScreenMirrorPaused -> BirizSuccess
                else -> BirizAmber
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = accentColor.copy(alpha = if (isDarkTheme) 0.18f else 0.12f),
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(accentColor)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                val typeBadge = when {
                                    isMirror && isScreenMirrorPaused -> "Son Görüntü Tahtada Sabit"
                                    isMirror -> "Canlı Uygulama Yansıtılıyor"
                                    activeCastType == "FILE" -> "Dosya Paylaşımda"
                                    activeCastType == "PROGRAM" -> "Web Programı Paylaşımda"
                                    else -> "URL Paylaşımda"
                                }
                                Text(
                                    text = typeBadge,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isMirror && !isScreenMirrorPaused) {
                                        if (isDarkTheme) Color(0xFF6EE7B7) else Color(0xFF047857)
                                    } else {
                                        if (isDarkTheme) Color(0xFFFCD34D) else Color(0xFFB45309)
                                    }
                                )
                                Text(
                                    text = activeCastTitle,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = primaryText
                                )
                            }
                        }
                        Button(
                            onClick = onStopCast,
                            modifier = Modifier
                                .height(36.dp)
                                .testTag("smart_board_stop_cast_button"),
                            shape = RoundedCornerShape(9.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BirizError,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Stop,
                                contentDescription = "Paylaşımı Durdur",
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Durdur", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (isMirror && isScreenMirrorPaused) {
                        if (!screenMirrorPauseReason.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = screenMirrorPauseReason,
                                fontSize = 10.5.sp,
                                lineHeight = 13.5.sp,
                                color = secondaryText
                            )
                        }
                        if (!screenMirrorPackageName.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = {
                                    requestScreenMirrorForApp(screenMirrorPackageName, activeCastTitle)
                                },
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                border = BorderStroke(1.dp, BirizTurquoise)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Yeniden Yansıt",
                                    modifier = Modifier.size(14.dp),
                                    tint = BirizTurquoise
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Uygulamayı Yeniden Yansıt",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BirizTurquoise
                                )
                            }
                        }
                    }
                }
            }
        }

        // Yükleme İlerleme & Durum Bildirimi
        if (isBroadcasting) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = BirizTurquoise.copy(alpha = 0.10f),
                border = BorderStroke(1.dp, BirizTurquoise.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Tahtaya gönderiliyor...",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = BirizTurquoise
                        )
                        Text(
                            text = "%${(uploadProgress * 100).toInt().coerceIn(1, 100)}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = BirizTurquoise
                        )
                    }
                    Spacer(modifier = Modifier.height(5.dp))
                    LinearProgressIndicator(
                        progress = { uploadProgress.coerceIn(0.05f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = BirizTurquoise,
                        trackColor = BirizTurquoise.copy(alpha = 0.2f)
                    )
                }
            }
        }

        if (!statusMessage.isNullOrBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(9.dp),
                color = if (statusMessage.startsWith("✅")) BirizSuccess.copy(alpha = 0.12f) else BirizError.copy(alpha = 0.12f)
            ) {
                Text(
                    text = statusMessage,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (statusMessage.startsWith("✅")) BirizSuccess else BirizError,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        // ─────────────────────────────────────────────────────────────────
        // ANA PAYLAŞIM KARTI (Belirgin Başlık + 3 Kategori Sekmesi)
        // ─────────────────────────────────────────────────────────────────
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = cardBg,
            border = BorderStroke(1.dp, cardBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
            ) {
                // Bölüm Başlığı
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Cast,
                            contentDescription = null,
                            tint = BirizTurquoise,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "PAYLAŞIM MERKEZİ",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp,
                            letterSpacing = 0.7.sp,
                            color = primaryText
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = BirizTurquoise.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "Paylaşım Sayfası",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = BirizTurquoise,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(9.dp))

                // 3 Sekme: Dosya | URL | Program
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isDarkTheme) Color(0x28FFFFFF) else Color(0xFFE2E8F0).copy(alpha = 0.75f))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    CastTabChip(
                        icon = Icons.Default.Description,
                        label = "Dosya",
                        selected = selectedTab == 0,
                        isDarkTheme = isDarkTheme,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("cast_tab_file"),
                        onClick = { selectedTab = 0 }
                    )
                    CastTabChip(
                        icon = Icons.Default.Language,
                        label = "Web / URL",
                        selected = selectedTab == 1,
                        isDarkTheme = isDarkTheme,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("cast_tab_url"),
                        onClick = { selectedTab = 1 }
                    )
                    CastTabChip(
                        icon = Icons.Default.Apps,
                        label = "Program",
                        selected = selectedTab == 2,
                        isDarkTheme = isDarkTheme,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("cast_tab_program"),
                        onClick = { selectedTab = 2 }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                when (selectedTab) {
                    // ── TAB 0: DOSYA & GALERİ (Yan Yana 2 Kart — Sıfır Kaydırma) ──
                    0 -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CastActionTile(
                                icon = Icons.Default.AttachFile,
                                title = "Dosya Seç",
                                subtitle = "PDF, Sunum, Ses, Video",
                                accentColor = BirizTurquoise,
                                enabled = !isBroadcasting,
                                isDarkTheme = isDarkTheme,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("cast_pick_document_button"),
                                onClick = { filePickerLauncher.launch(arrayOf("*/*")) }
                            )
                            CastActionTile(
                                icon = Icons.Default.PhotoLibrary,
                                title = "Galeri",
                                subtitle = "Fotoğraf & Video",
                                accentColor = if (isDarkTheme) Color(0xFF60A5FA) else BirizNavyPrimary,
                                enabled = !isBroadcasting,
                                isDarkTheme = isDarkTheme,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("cast_pick_media_button"),
                                onClick = {
                                    mediaPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                    )
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "Seçilen içerik tahtadaki Paylaşım ekranında otomatik açılır.",
                            fontSize = 10.5.sp,
                            color = mutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // ── TAB 1: URL / VİDEO YAYINLA (Kompakt, Sıfır Kaydırma) ──
                    1 -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            QUICK_URL_HINTS.forEach { (label, sampleUrl) ->
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = BirizTurquoise.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, BirizTurquoise.copy(alpha = 0.35f)),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable {
                                            urlInput = sampleUrl
                                            if (urlTitleInput.isBlank()) urlTitleInput = label
                                        }
                                ) {
                                    Text(
                                        text = "+ $label",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = BirizTurquoise,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = urlInput,
                            onValueChange = { urlInput = it },
                            label = { Text("Web Adresi (URL / YouTube / PDF)", fontSize = 11.5.sp) },
                            placeholder = { Text("https://www.youtube.com/watch?v=...", fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cast_url_input"),
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = BirizTurquoise,
                                focusedLabelColor = BirizTurquoise
                            )
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        OutlinedTextField(
                            value = urlTitleInput,
                            onValueChange = { urlTitleInput = it },
                            label = { Text("Tahta Başlığı (İsteğe bağlı)", fontSize = 11.5.sp) },
                            placeholder = { Text("Örn: Kesirler Konu Anlatım Videosu", fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cast_url_title_input"),
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = BirizTurquoise,
                                focusedLabelColor = BirizTurquoise
                            )
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Button(
                            onClick = {
                                onCastUrlOrProgram(urlInput, urlTitleInput, false)
                            },
                            enabled = urlInput.isNotBlank() && !isBroadcasting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 46.dp)
                                .testTag("cast_send_url_button"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BirizTurquoise,
                                contentColor = Color.White
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.Language,
                                contentDescription = "URL Yayınla",
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "URL'yi Tahtada Yayınla",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // ── TAB 2: PROGRAM YANSITMA & HAZIR WEB ARAÇLARI (2 Alt Sekme) ──
                    else -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ProgramSubPill(
                                label = "Telefon Uygulamaları",
                                selected = programSubTab == 0,
                                isDarkTheme = isDarkTheme,
                                modifier = Modifier.weight(1f),
                                onClick = { programSubTab = 0 }
                            )
                            ProgramSubPill(
                                label = "Web Eğitim Araçları",
                                selected = programSubTab == 1,
                                isDarkTheme = isDarkTheme,
                                modifier = Modifier.weight(1f),
                                onClick = { programSubTab = 1 }
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        if (programSubTab == 0) {
                            // Gizlilik Dondurma Koruması (Tek Kompakt Satır)
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(9.dp),
                                color = if (hasUsageAccess) BirizSuccess.copy(alpha = 0.10f) else BirizAmber.copy(alpha = 0.12f),
                                border = BorderStroke(
                                    1.dp,
                                    if (hasUsageAccess) BirizSuccess.copy(alpha = 0.35f) else BirizAmber.copy(alpha = 0.45f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 9.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Security,
                                            contentDescription = "Gizlilik Dondurma Koruması",
                                            tint = if (hasUsageAccess) BirizSuccess else BirizAmber,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (hasUsageAccess) {
                                                "Otomatik Dondurma Açık (Çıkınca tahta donar)"
                                            } else {
                                                "Program dışına çıkınca tahtayı dondurmak için izin verin"
                                            },
                                            fontSize = 10.sp,
                                            lineHeight = 13.sp,
                                            color = primaryText,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (!hasUsageAccess) {
                                        Surface(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(7.dp))
                                                .clickable { InstalledAppsHelper.openUsageStatsSettings(context) },
                                            shape = RoundedCornerShape(7.dp),
                                            color = BirizAmber.copy(alpha = 0.16f),
                                            border = BorderStroke(1.dp, BirizAmber)
                                        ) {
                                            Text(
                                                text = "İzin Ver",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isDarkTheme) Color(0xFFFCD34D) else Color(0xFFB45309),
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(7.dp))

                            OutlinedTextField(
                                value = appSearchQuery,
                                onValueChange = { appSearchQuery = it },
                                placeholder = { Text("Uygulama ara...", fontSize = 12.sp) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = "Program Ara",
                                        modifier = Modifier.size(17.dp)
                                    )
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("cast_app_search_input"),
                                shape = RoundedCornerShape(10.dp)
                            )

                            Spacer(modifier = Modifier.height(7.dp))

                            val filteredApps = remember(installedApps, appSearchQuery) {
                                val q = appSearchQuery.trim().lowercase()
                                if (q.isBlank()) installedApps
                                else installedApps.filter {
                                    it.appName.lowercase().contains(q) || it.packageName.lowercase().contains(q)
                                }
                            }

                            if (isLoadingApps) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 14.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = BirizTurquoise
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Uygulamalar yükleniyor...",
                                        fontSize = 11.sp,
                                        color = secondaryText
                                    )
                                }
                            } else if (filteredApps.isEmpty()) {
                                Text(
                                    text = "Eşleşen uygulama bulunamadı.",
                                    fontSize = 11.sp,
                                    color = secondaryText,
                                    modifier = Modifier.padding(vertical = 10.dp)
                                )
                            } else {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 160.dp)
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    filteredApps.forEach { app ->
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable(enabled = !isBroadcasting) {
                                                    requestScreenMirrorForApp(app.packageName, app.appName)
                                                }
                                                .testTag("cast_installed_app_${app.packageName}"),
                                            shape = RoundedCornerShape(10.dp),
                                            color = tileBg,
                                            border = BorderStroke(1.dp, cardBorder)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 9.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .padding(end = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    if (app.icon != null) {
                                                        Image(
                                                            bitmap = app.icon,
                                                            contentDescription = app.appName,
                                                            modifier = Modifier
                                                                .size(28.dp)
                                                                .clip(RoundedCornerShape(7.dp))
                                                        )
                                                    } else {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(28.dp)
                                                                .clip(RoundedCornerShape(7.dp))
                                                                .background(BirizTurquoise.copy(alpha = 0.15f)),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.Apps,
                                                                contentDescription = app.appName,
                                                                tint = BirizTurquoise,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                    }
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text(
                                                        text = app.appName,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        color = primaryText
                                                    )
                                                }

                                                Surface(
                                                    shape = RoundedCornerShape(7.dp),
                                                    color = BirizTurquoise.copy(alpha = 0.15f)
                                                ) {
                                                    Text(
                                                        text = "Yansıt",
                                                        fontSize = 10.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = BirizTurquoise,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            // Hazır Web Eğitim Araçları (2x4 Kompakt Izgara + Özel Web Programı)
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                PRESET_EDU_PROGRAMS.chunked(2).forEach { rowItems ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        rowItems.forEach { prog ->
                                            Surface(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(9.dp))
                                                    .clickable(enabled = !isBroadcasting) {
                                                        onCastUrlOrProgram(prog.url, prog.title, true)
                                                    }
                                                    .testTag("cast_preset_${prog.title}"),
                                                shape = RoundedCornerShape(9.dp),
                                                color = tileBg,
                                                border = BorderStroke(1.dp, cardBorder)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(prog.emoji, fontSize = 13.sp)
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = prog.title,
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        color = primaryText
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedTextField(
                                    value = programNameInput,
                                    onValueChange = { programNameInput = it },
                                    label = { Text("Program Adı", fontSize = 11.sp) },
                                    placeholder = { Text("Wordwall", fontSize = 11.5.sp) },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(0.44f)
                                        .testTag("cast_program_name_input"),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                OutlinedTextField(
                                    value = programUrlInput,
                                    onValueChange = { programUrlInput = it },
                                    label = { Text("Web Linki", fontSize = 11.sp) },
                                    placeholder = { Text("https://...", fontSize = 11.5.sp) },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(0.56f)
                                        .testTag("cast_program_url_input"),
                                    shape = RoundedCornerShape(10.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(7.dp))

                            Button(
                                onClick = {
                                    onCastUrlOrProgram(programUrlInput, programNameInput, true)
                                },
                                enabled = programUrlInput.isNotBlank() && !isBroadcasting,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 44.dp)
                                    .testTag("cast_send_program_button"),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BirizTurquoise,
                                    contentColor = Color.White
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Programı Yayınla",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Web Programını Tahtada Aç", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CastActionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentColor: Color,
    enabled: Boolean,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (isDarkTheme) accentColor.copy(alpha = 0.14f) else Color.White,
        border = BorderStroke(1.2.dp, accentColor.copy(alpha = if (isDarkTheme) 0.50f else 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 10.sp,
                color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CastTabChip(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(
                when {
                    selected -> BirizTurquoise
                    else -> Color.Transparent
                }
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = when {
                selected -> Color.White
                isDarkTheme -> BirizDarkTextPrimary
                else -> BirizNavyPrimary
            },
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = when {
                selected -> Color.White
                isDarkTheme -> BirizDarkTextPrimary
                else -> BirizNavyPrimary
            }
        )
    }
}

@Composable
private fun ProgramSubPill(
    label: String,
    selected: Boolean,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = when {
            selected -> BirizNavyPrimary.copy(alpha = if (isDarkTheme) 0.85f else 1f)
            isDarkTheme -> Color(0x1EFFFFFF)
            else -> Color.White
        },
        border = BorderStroke(
            1.dp,
            if (selected) BirizNavyPrimary else if (isDarkTheme) BirizDarkCardBorder else BirizBorder
        )
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = when {
                    selected -> Color.White
                    isDarkTheme -> BirizDarkTextPrimary
                    else -> BirizNavyPrimary
                }
            )
        }
    }
}
