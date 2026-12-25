package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizBorder
import com.example.ui.theme.BirizDarkCardBorder
import com.example.ui.theme.BirizDarkSurfaceGlass
import com.example.ui.theme.BirizDarkTextPrimary
import com.example.ui.theme.BirizDarkTextSecondary
import com.example.ui.theme.BirizNavyDark
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizSuccess
import com.example.ui.theme.BirizTextPrimary
import com.example.ui.theme.BirizTextSecondary
import com.example.ui.theme.BirizTurquoise
import com.example.util.WeeklyClassroomSummaryHelper

/**
 * Tek Dokunuşla Haftalık Sınıf Özeti (Veli Bülteni) Önizleme & Yayınlama Diyaloğu.
 * Editorial kart tasarımı, net özet metrikleri ve kırpılmayan modern aksiyon çubuğu ile.
 */
@Composable
fun WeeklyClassroomSummaryDialog(
    summary: WeeklyClassroomSummaryHelper.WeeklyClassroomSummary,
    isDarkTheme: Boolean,
    isSyncingWeeklyQuizzes: Boolean = false,
    onDismiss: () -> Unit,
    onEditBeforePublish: (String, String) -> Unit,
    onPublishImmediately: (String, String) -> Unit
) {
    val surfaceBg = if (isDarkTheme) BirizDarkSurfaceGlass else Color.White
    val borderCol = if (isDarkTheme) BirizDarkCardBorder else BirizBorder
    val primaryText = if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
    val innerCardBg = if (isDarkTheme) Color(0xFF0F172A) else Color(0xFFF8FAFC)

    val booksDisplay = WeeklyClassroomSummaryHelper.formatTrNumber(summary.weeklyBooksCompleted)
    val pagesDisplay = if (summary.weeklyPagesRead > 0) {
        "${WeeklyClassroomSummaryHelper.formatTrNumber(summary.weeklyPagesRead)} sayfa"
    } else {
        "Bu hafta"
    }
    val quizPrimaryDisplay = if (summary.weeklyQuizParticipationPercent > 0) {
        "%${summary.weeklyQuizParticipationPercent}"
    } else if (summary.weeklyQuizSubmissionsCount > 0) {
        "${summary.weeklyQuizSubmissionsCount}"
    } else {
        "—"
    }
    val quizSubDisplay = when {
        summary.weeklyQuizzesCount > 0 && summary.weeklyQuizAccuracyPercent > 0 ->
            "${summary.weeklyQuizzesCount} görev • %${summary.weeklyQuizAccuracyPercent}"
        summary.weeklyQuizzesCount > 0 ->
            "${summary.weeklyQuizzesCount} görev"
        else -> "Katılım"
    }
    val starsDisplay = WeeklyClassroomSummaryHelper.formatTrNumber(summary.weeklyStarsTotal)
    val topCategoryShort = summary.topStarCategories.firstOrNull()
        ?.let { WeeklyClassroomSummaryHelper.shortCategoryLabel(it.categoryName) }
        ?: "Genel"

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = surfaceBg,
            border = BorderStroke(1.dp, borderCol),
            shadowElevation = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 18.dp)
                .testTag("weekly_classroom_summary_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // --- 1. MARKALI GRADIENT ÜST BAŞLIK BANNERI ---
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = if (isDarkTheme) {
                                    listOf(Color(0xFF102A43), Color(0xFF0E4F5C))
                                } else {
                                    listOf(BirizNavyPrimary, Color(0xFF0D7387))
                                }
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(13.dp),
                            color = Color.White.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = "Haftalık Sınıf Özeti",
                                    tint = Color(0xFF7CEEF5),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Haftalık Sınıf Bülteni",
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color.White.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = "📅 ${summary.weekRangeLabel}",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFFE2F8FA),
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFF10B981).copy(alpha = 0.24f),
                                    border = BorderStroke(0.8.dp, Color(0xFF6EE7B7).copy(alpha = 0.45f))
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Lock,
                                            contentDescription = null,
                                            tint = Color(0xFFA7F3D0),
                                            modifier = Modifier.size(10.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = "KVKK",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFA7F3D0),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        IconButton(onClick = onDismiss) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Kapat",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // --- 2. KAYDIRILABİLİR İÇERİK ALANI ---
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Arka planda haftanın eski görev çözümleri senkronize ediliyorsa zarif bilgi şeridi
                    AnimatedVisibility(visible = isSyncingWeeklyQuizzes) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF0EA5E9).copy(alpha = if (isDarkTheme) 0.18f else 0.10f),
                            border = BorderStroke(1.dp, Color(0xFF0EA5E9).copy(alpha = 0.30f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = Color(0xFF0EA5E9)
                                )
                                Text(
                                    text = "Bu haftaki tüm Günün Soruları çözümleri doğrulanıyor...",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isDarkTheme) Color(0xFF7DD3FC) else Color(0xFF0369A1)
                                )
                            }
                        }
                    }

                    // 3'lü Modern Özet KPI Kartları
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WeeklySummaryMetricCard(
                            emoji = "📚",
                            label = "Okunan Kitap",
                            value = booksDisplay,
                            subValue = pagesDisplay,
                            accent = BirizSuccess,
                            isDarkTheme = isDarkTheme,
                            modifier = Modifier.weight(1f)
                        )
                        WeeklySummaryMetricCard(
                            emoji = "🧠",
                            label = "Günün Soruları",
                            value = quizPrimaryDisplay,
                            subValue = quizSubDisplay,
                            accent = Color(0xFF0284C7),
                            isDarkTheme = isDarkTheme,
                            modifier = Modifier.weight(1f)
                        )
                        WeeklySummaryMetricCard(
                            emoji = "⭐",
                            label = "Sınıf Yıldızı",
                            value = starsDisplay,
                            subValue = topCategoryShort,
                            accent = BirizAmber,
                            isDarkTheme = isDarkTheme,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Telafi çözümü varsa küçük açıklayıcı rozet
                    if (summary.catchUpQuizSubmissionsCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = BirizTurquoise.copy(alpha = if (isDarkTheme) 0.14f else 0.08f),
                            border = BorderStroke(1.dp, BirizTurquoise.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "ℹ️ Katılım oranı yalnızca bu hafta yayınlanan ${summary.weeklyQuizzesCount} görev üzerinden hesaplandı (+${summary.catchUpQuizSubmissionsCount} önceki haftalardan telafi çözümü ayrı eklendi).",
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                color = secondaryText,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }

                    // Editorial Veli Bülteni Önizleme Kartı
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = innerCardBg,
                        border = BorderStroke(1.dp, borderCol),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            // İnce üst şerit + etiket
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (isDarkTheme) Color(0xFF1E293B) else Color(0xFFF1F5F9)
                                    )
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "VELİ BÜLTENİ ÖNİZLEMESİ",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.8.sp,
                                    color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                                )
                                Text(
                                    text = "Tüm Sınıf Velileri",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = secondaryText
                                )
                            }

                            HorizontalDivider(color = borderCol, thickness = 0.8.dp)

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 13.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = summary.suggestedTitle,
                                    fontSize = 14.sp,
                                    lineHeight = 19.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                                )

                                HorizontalDivider(
                                    color = if (isDarkTheme) BirizTurquoise.copy(alpha = 0.22f) else BirizNavyPrimary.copy(alpha = 0.10f),
                                    thickness = 1.dp
                                )

                                StyledWeeklyBulletinBody(
                                    body = summary.suggestedBody,
                                    isDarkTheme = isDarkTheme,
                                    primaryText = primaryText,
                                    secondaryText = secondaryText
                                )
                            }
                        }
                    }
                }

                // --- 3. ALT AKSİYON ÇUBUĞU (Kırpılmayan, 48dp+ Dokunma Hedefli) ---
                HorizontalDivider(color = borderCol, thickness = 0.8.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { onEditBeforePublish(summary.suggestedTitle, summary.suggestedBody) },
                        shape = RoundedCornerShape(13.dp),
                        border = BorderStroke(1.2.dp, if (isDarkTheme) BirizTurquoise.copy(alpha = 0.6f) else BirizNavyPrimary.copy(alpha = 0.35f)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(0.92f)
                            .heightIn(min = 48.dp)
                            .testTag("weekly_summary_edit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            tint = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Düzenle",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                            maxLines = 1
                        )
                    }

                    Button(
                        onClick = { onPublishImmediately(summary.suggestedTitle, summary.suggestedBody) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BirizTurquoise,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(13.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1.38f)
                            .heightIn(min = 48.dp)
                            .testTag("weekly_summary_publish_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Send,
                            contentDescription = null,
                            tint = BirizNavyDark,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(7.dp))
                        Text(
                            text = "Duyuruyu Yayınla",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = BirizNavyDark,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/**
 * Bülten gövdesindeki bölüm başlıklarını, madde işaretlerini ve ayırıcı çizgileri
 * önizleme kartında tipografik olarak zenginleştirilmiş biçimde çizer.
 */
@Composable
private fun StyledWeeklyBulletinBody(
    body: String,
    isDarkTheme: Boolean,
    primaryText: Color,
    secondaryText: Color
) {
    val lines = body.split("\n")
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        lines.forEach { rawLine ->
            val trimmed = rawLine.trim()
            when {
                trimmed.isEmpty() -> {
                    Spacer(modifier = Modifier.height(3.dp))
                }
                trimmed.startsWith("━━") -> {
                    HorizontalDivider(
                        color = if (isDarkTheme) Color.White.copy(alpha = 0.10f) else Color(0xFFE2E8F0),
                        thickness = 1.dp,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
                trimmed.startsWith("📚 ") || trimmed.startsWith("🧠 ") || trimmed.startsWith("🏅 ") -> {
                    val accentColor = when {
                        trimmed.startsWith("📚 ") -> BirizSuccess
                        trimmed.startsWith("🧠 ") -> Color(0xFF0284C7)
                        else -> BirizAmber
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 2.dp, bottom = 1.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(14.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(accentColor)
                        )
                        Spacer(modifier = Modifier.width(7.dp))
                        Text(
                            text = trimmed,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.4.sp,
                            color = if (isDarkTheme) accentColor else BirizNavyPrimary
                        )
                    }
                }
                trimmed.startsWith("• ") -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 6.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "•",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Black,
                            color = BirizTurquoise,
                            modifier = Modifier.padding(end = 6.dp)
                        )
                        Text(
                            text = trimmed.removePrefix("• ").trim(),
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            color = primaryText,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                trimmed == "Değerli velilerimiz," || trimmed == "Sevgilerle," -> {
                    Text(
                        text = trimmed,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                    )
                }
                trimmed.contains("Sınıf Öğretmeni") -> {
                    Text(
                        text = trimmed,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = secondaryText
                    )
                }
                else -> {
                    Text(
                        text = trimmed,
                        fontSize = 12.5.sp,
                        lineHeight = 18.5.sp,
                        color = primaryText
                    )
                }
            }
        }
    }
}

@Composable
private fun WeeklySummaryMetricCard(
    emoji: String,
    label: String,
    value: String,
    subValue: String,
    accent: Color,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = if (isDarkTheme) 0.16f else 0.09f),
        border = BorderStroke(1.dp, accent.copy(alpha = if (isDarkTheme) 0.34f else 0.26f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 7.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = "$emoji $label",
                fontSize = 9.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontSize = 17.sp,
                fontWeight = FontWeight.Black,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subValue,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isDarkTheme) BirizDarkTextPrimary.copy(alpha = 0.82f) else BirizTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
