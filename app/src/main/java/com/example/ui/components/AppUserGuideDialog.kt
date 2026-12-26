package com.example.ui.components

import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TipsAndUpdates
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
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
import com.example.ui.screens.CommDesignTokens
import com.example.ui.screens.CommIconActionButton
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizBorder
import com.example.ui.theme.BirizDarkCardBorder
import com.example.ui.theme.BirizDarkTextMuted
import com.example.ui.theme.BirizDarkTextPrimary
import com.example.ui.theme.BirizDarkTextSecondary
import com.example.ui.theme.BirizNavyDark
import com.example.ui.theme.BirizNavyLight
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizSuccess
import com.example.ui.theme.BirizTextMuted
import com.example.ui.theme.BirizTextSecondary
import com.example.ui.theme.BirizTurquoise
import com.example.util.AppUserGuideContent
import com.example.util.AppUserGuidePdfHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Tanıtım ve Kullanım Kılavuzu'nu açan renkli, dikkat çekici tıklanabilir ikon butonu.
 * Profil menüsünün mavi başlık alanında, giriş ekranında ve rol seçimi ekranında ortak kullanılır.
 */
@Composable
fun AppUserGuideIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showLabel: Boolean = false,
    isDarkTheme: Boolean = false,
    testTagName: String = "btn_open_user_guide"
) {
    val birizAccentGradient = remember {
        Brush.linearGradient(
            colors = listOf(
                BirizTurquoise,
                Color(0xFF0EA5E9),
                BirizAmber
            )
        )
    }

    if (showLabel) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(14.dp),
            color = if (isDarkTheme) Color(0x3028B8C2) else Color(0xFFEAF7F8),
            border = BorderStroke(
                width = 1.dp,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        BirizTurquoise.copy(alpha = if (isDarkTheme) 0.85f else 0.75f),
                        BirizAmber.copy(alpha = if (isDarkTheme) 0.8f else 0.7f)
                    )
                )
            ),
            modifier = modifier
                .minimumInteractiveComponentSize()
                .heightIn(min = 48.dp)
                .testTag(testTagName)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(birizAccentGradient)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                        contentDescription = "Tanıtım ve Kullanım Kılavuzu",
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                }
                Text(
                    text = "Kılavuz",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDarkTheme) Color(0xFFE0F7FA) else BirizNavyPrimary,
                    letterSpacing = 0.3.sp
                )
            }
        }
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .clickable(onClick = onClick)
                .testTag(testTagName)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .shadow(elevation = 4.dp, shape = CircleShape, spotColor = BirizTurquoise)
                    .clip(CircleShape)
                    .background(birizAccentGradient)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Transparent,
                    border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.75f)),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.MenuBook,
                            contentDescription = "Tanıtım ve Kullanım Kılavuzu",
                            tint = Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Uygulama içi açılır pencerede çalışan "BİRİZ — Tanıtım ve Kullanım Kılavuzu" penceresi.
 * Güncelleme tarihini ilk sayfada gösterir ve tüm kılavuzu PDF olarak indirme/paylaşma imkânı sunar.
 */
@Composable
fun AppUserGuideDialog(
    isDarkTheme: Boolean,
    onDismissRequest: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var selectedSectionId by remember { mutableStateOf<String?>(null) }
    var isExportingPdf by remember { mutableStateOf(false) }
    var downloadedResult by remember { mutableStateOf<AppUserGuidePdfHelper.PdfExportResult?>(null) }
    var exportError by remember { mutableStateOf<String?>(null) }

    val displayedSections = remember(selectedSectionId) {
        if (selectedSectionId == null) {
            AppUserGuideContent.sections
        } else {
            AppUserGuideContent.sections.filter { it.id == selectedSectionId }
        }
    }

    val cardBg = if (isDarkTheme) Color(0xFF0F172A) else Color.White
    val subCardBg = if (isDarkTheme) Color(0xFF162238) else Color(0xFFF8FAFC)
    val borderColor = if (isDarkTheme) BirizDarkCardBorder else Color(0xFFE2E8F0)
    val textPrimary = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
    val textSecondary = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
    val textMuted = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.90f)
                .testTag("app_user_guide_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = cardBg,
            shadowElevation = 20.dp,
            border = BorderStroke(1.2.dp, if (isDarkTheme) BirizTurquoise.copy(alpha = 0.45f) else Color(0xFFCBD5E1))
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // =========================================================================
                // 1. ÜST RENKLİ BAŞLIK BARI
                // =========================================================================
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CommDesignTokens.heroGradient(isDarkTheme))
                        .drawBehind {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.09f),
                                radius = size.height * 0.95f,
                                center = Offset(size.width * 0.92f, size.height * 0.14f)
                            )
                            drawCircle(
                                color = CommDesignTokens.TurquoiseGlow.copy(alpha = 0.09f),
                                radius = size.height * 0.65f,
                                center = Offset(size.width * 0.12f, size.height * 1.1f)
                            )
                        }
                        .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)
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
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(BirizTurquoise, Color(0xFF0EA5E9), BirizAmber)
                                        )
                                    )
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = AppUserGuideContent.GUIDE_TITLE,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${AppUserGuideContent.BRAND_TITLE} • ${AppUserGuideContent.GUIDE_SUBTITLE}",
                                    fontSize = 11.sp,
                                    color = Color(0xFFBAE6FD),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        CommIconActionButton(
                            icon = Icons.Default.Close,
                            contentDescription = "Kılavuzu Kapat",
                            onClick = onDismissRequest,
                            tint = Color.White,
                            containerColor = Color.White.copy(alpha = 0.16f),
                            visualSize = 36.dp,
                            iconSize = 19.dp,
                            modifier = Modifier.testTag("guide_close_button")
                        )
                    }
                }

                // =========================================================================
                // 2. HIZLI BÖLÜM FİLTRE ÇUBUĞU
                // =========================================================================
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isDarkTheme) Color(0xFF0B1324) else Color(0xFFF1F5F9))
                        .padding(vertical = 9.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        val isAllSelected = selectedSectionId == null
                        GuideFilterChip(
                            label = "📖 Tümü (${AppUserGuideContent.sections.size})",
                            isSelected = isAllSelected,
                            accentColor = BirizTurquoise,
                            isDarkTheme = isDarkTheme,
                            onClick = {
                                selectedSectionId = null
                                scope.launch { listState.animateScrollToItem(0) }
                            }
                        )
                    }
                    items(AppUserGuideContent.sections, key = { it.id }) { section ->
                        val isSelected = selectedSectionId == section.id
                        GuideFilterChip(
                            label = "${section.emoji} ${section.shortLabel}",
                            isSelected = isSelected,
                            accentColor = Color(section.accentColorHex),
                            isDarkTheme = isDarkTheme,
                            onClick = {
                                selectedSectionId = if (isSelected) null else section.id
                                scope.launch { listState.animateScrollToItem(0) }
                            }
                        )
                    }
                }

                HorizontalDivider(color = borderColor, thickness = 0.8.dp)

                // =========================================================================
                // 3. KAYDIRILABİLİR KILAVUZ İÇERİĞİ (İLK SAYFA BİLGİSİ + BÖLÜMLER)
                // =========================================================================
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // İlk Sayfa: Kılavuz Güncelleme Tarihi, Tanıtım ve Yenilikler
                    if (selectedSectionId == null) {
                        item(key = "guide_cover_hero") {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = if (isDarkTheme) Color(0xFF162440) else Color(0xFFF0F9FF),
                                border = BorderStroke(
                                    1.dp,
                                    if (isDarkTheme) BirizTurquoise.copy(alpha = 0.4f) else Color(0xFFBAE6FD)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    // Güncelleme Tarihi & Sürüm Rozet Satırı (İlk Sayfada Belirgin)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (isDarkTheme) BirizAmber.copy(alpha = 0.22f) else Color(0xFFFEF3C7),
                                            border = BorderStroke(1.dp, BirizAmber.copy(alpha = 0.6f))
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.CalendarMonth,
                                                    contentDescription = null,
                                                    tint = if (isDarkTheme) Color(0xFFFCD34D) else Color(0xFFB45309),
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = "Güncelleme: ${AppUserGuideContent.LAST_UPDATED_DATE}",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF92400E)
                                                )
                                            }
                                        }

                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (isDarkTheme) BirizTurquoise.copy(alpha = 0.22f) else Color(0xFFE0F2FE),
                                            border = BorderStroke(1.dp, BirizTurquoise.copy(alpha = 0.55f))
                                        ) {
                                            Text(
                                                text = AppUserGuideContent.appVersionLabel,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (isDarkTheme) Color(0xFF7DD3FC) else Color(0xFF0369A1),
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = "BİRİZ'e Hoş Geldiniz",
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.Black,
                                        color = textPrimary
                                    )

                                    Text(
                                        text = AppUserGuideContent.WELCOME_INTRO,
                                        fontSize = 12.5.sp,
                                        lineHeight = 18.5.sp,
                                        color = textSecondary
                                    )

                                    // Son Güncellemeler Özet Kartı
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isDarkTheme) Color(0xFF0F172A) else Color.White,
                                        border = BorderStroke(0.8.dp, borderColor),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(11.dp),
                                            verticalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.TipsAndUpdates,
                                                    contentDescription = null,
                                                    tint = BirizTurquoise,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Text(
                                                    text = "Kılavuzdaki Son Güncellemeler",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = textPrimary
                                                )
                                            }
                                            AppUserGuideContent.LATEST_HIGHLIGHTS.forEach { bullet ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.Top
                                                ) {
                                                    Text(
                                                        text = "•",
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Black,
                                                        color = BirizTurquoise,
                                                        modifier = Modifier.padding(end = 6.dp)
                                                    )
                                                    Text(
                                                        text = bullet,
                                                        fontSize = 11.5.sp,
                                                        lineHeight = 16.5.sp,
                                                        color = textSecondary,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Kılavuz Bölümleri
                    items(displayedSections, key = { it.id }) { section ->
                        GuideSectionCard(
                            section = section,
                            isDarkTheme = isDarkTheme,
                            cardBg = subCardBg,
                            borderColor = borderColor,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            textMuted = textMuted
                        )
                    }
                }

                // =========================================================================
                // 4. ALT SABİT PDF İNDİRME VE PAYLAŞMA ÇUBUĞU
                // =========================================================================
                HorizontalDivider(color = borderColor, thickness = 0.8.dp)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isDarkTheme) Color(0xFF0B1324) else Color(0xFFF8FAFC))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Başarılı İndirme Bildirim Şeridi
                    AnimatedVisibility(
                        visible = downloadedResult != null,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        val res = downloadedResult
                        if (res != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isDarkTheme) Color(0x2810B981) else Color(0xFFDCFCE7),
                                border = BorderStroke(1.dp, BirizSuccess.copy(alpha = 0.65f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = BirizSuccess,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (res.savedToDownloads) {
                                                "İndirilenler/BIRIZ klasörüne kaydedildi"
                                            } else {
                                                "PDF kılavuz hazırlandı"
                                            },
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isDarkTheme) Color(0xFF6EE7B7) else Color(0xFF065F46),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(
                                        onClick = { AppUserGuidePdfHelper.openPdfUri(context, res.uri) },
                                        shape = RoundedCornerShape(10.dp),
                                        color = BirizSuccess,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("guide_open_downloaded_pdf_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.OpenInNew,
                                                contentDescription = "PDF'i Aç",
                                                tint = Color.White,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = "Aç",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Hata Mesajı (Varsa)
                    AnimatedVisibility(
                        visible = exportError != null,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Text(
                            text = exportError ?: "",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFEF4444)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Ana Buton: PDF İndir
                        Surface(
                            onClick = {
                                if (isExportingPdf) return@Surface
                                isExportingPdf = true
                                exportError = null
                                scope.launch {
                                    try {
                                        val result = withContext(Dispatchers.IO) {
                                            AppUserGuidePdfHelper.downloadGuidePdf(context)
                                        }
                                        downloadedResult = result
                                        if (result.savedToDownloads) {
                                            Toast.makeText(
                                                context,
                                                "Kılavuz PDF indirildi: İndirilenler/BIRIZ/${result.fileName}",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        } else {
                                            AppUserGuidePdfHelper.sharePdfUri(context, result.uri)
                                        }
                                    } catch (e: Exception) {
                                        exportError = "PDF oluşturulamadı: ${e.localizedMessage ?: "Bilinmeyen hata"}"
                                    } finally {
                                        isExportingPdf = false
                                    }
                                }
                            },
                            enabled = !isExportingPdf,
                            shape = RoundedCornerShape(14.dp),
                            color = Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("guide_download_pdf_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .background(CommDesignTokens.crimsonGradient(isDarkTheme))
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isExportingPdf) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "PDF Hazırlanıyor...",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.PictureAsPdf,
                                        contentDescription = "PDF İndir",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(7.dp))
                                    Text(
                                        text = "PDF İndir",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        // Yardımcı Buton: PDF Paylaş
                        OutlinedButton(
                            onClick = {
                                if (isExportingPdf) return@OutlinedButton
                                isExportingPdf = true
                                exportError = null
                                scope.launch {
                                    try {
                                        val uri: Uri = withContext(Dispatchers.IO) {
                                            AppUserGuidePdfHelper.generateShareableGuidePdf(context).first
                                        }
                                        AppUserGuidePdfHelper.sharePdfUri(context, uri)
                                    } catch (e: Exception) {
                                        exportError = "PDF paylaşılamadı: ${e.localizedMessage ?: "Bilinmeyen hata"}"
                                    } finally {
                                        isExportingPdf = false
                                    }
                                }
                            },
                            enabled = !isExportingPdf,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.2.dp,
                                if (isDarkTheme) BirizTurquoise.copy(alpha = 0.6f) else BirizNavyPrimary.copy(alpha = 0.35f)
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("guide_share_pdf_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Kılavuzu Paylaş",
                                tint = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Paylaş",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideFilterChip(
    label: String,
    isSelected: Boolean,
    accentColor: Color,
    isDarkTheme: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (isSelected) {
            accentColor
        } else if (isDarkTheme) {
            Color(0xFF1E293B)
        } else {
            Color.White
        },
        border = BorderStroke(
            1.dp,
            if (isSelected) accentColor else (if (isDarkTheme) BirizDarkCardBorder else Color(0xFFCBD5E1))
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 38.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            Text(
                text = label,
                fontSize = 11.5.sp,
                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = if (isSelected) {
                    Color.White
                } else if (isDarkTheme) {
                    Color(0xFFE2E8F0)
                } else {
                    BirizNavyPrimary
                }
            )
        }
    }
}

@Composable
private fun GuideSectionCard(
    section: AppUserGuideContent.GuideSection,
    isDarkTheme: Boolean,
    cardBg: Color,
    borderColor: Color,
    textPrimary: Color,
    textSecondary: Color,
    textMuted: Color
) {
    val accent = Color(section.accentColorHex)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = cardBg,
        border = BorderStroke(1.dp, if (isDarkTheme) accent.copy(alpha = 0.35f) else borderColor),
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
                    .background(accent)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
            // Bölüm Başlığı
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(11.dp),
                        color = accent.copy(alpha = if (isDarkTheme) 0.24f else 0.14f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(text = section.emoji, fontSize = 16.sp)
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "BÖLÜM ${section.order}",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = accent,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = section.title,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary,
                            lineHeight = 18.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accent.copy(alpha = if (isDarkTheme) 0.22f else 0.12f)
                ) {
                    Text(
                        text = section.audienceBadge,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDarkTheme) accent.copy(alpha = 0.95f) else accent,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            // Bölüm Özeti
            Text(
                text = section.summary,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = textMuted
            )

            HorizontalDivider(color = borderColor.copy(alpha = 0.7f), thickness = 0.6.dp)

            // Alt Özellik Maddeleri
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                section.items.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 6.dp)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                        Spacer(modifier = Modifier.width(9.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.heading,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = item.description,
                                fontSize = 12.sp,
                                lineHeight = 17.5.sp,
                                color = textSecondary
                            )
                        }
                    }
                }
            }

            // İpucu Kutusu
            section.tips.forEach { tip ->
                Surface(
                    shape = RoundedCornerShape(11.dp),
                    color = if (isDarkTheme) Color(0x22F59E0B) else Color(0xFFFFFBEB),
                    border = BorderStroke(
                        0.9.dp,
                        if (isDarkTheme) BirizAmber.copy(alpha = 0.4f) else Color(0xFFFDE68A)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lightbulb,
                            contentDescription = null,
                            tint = BirizAmber,
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(7.dp))
                        Text(
                            text = tip,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF92400E),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            }
        }
    }
}
