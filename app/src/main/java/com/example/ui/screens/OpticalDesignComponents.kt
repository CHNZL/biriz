package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizDarkCardBorder
import com.example.ui.theme.BirizDarkSurface
import com.example.ui.theme.BirizError
import com.example.ui.theme.BirizNavyDark
import com.example.ui.theme.BirizNavyLight
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizSuccess
import com.example.ui.theme.BirizTurquoise
import com.example.ui.theme.BirizWarning

/**
 * Optik Sınav Merkezi için BİRİZ kurumsal kimliğiyle tam uyumlu tasarım tokenları.
 */
object OpticalDesignTokens {
    val NavyDeep = BirizNavyDark
    val Navy = BirizNavyPrimary
    val NavyMid = BirizNavyLight
    val Turquoise = BirizTurquoise
    val Emerald = Color(0xFF059669)
    val EmeraldBright = BirizSuccess
    val Blue = Color(0xFF2563EB)
    val Amber = BirizAmber
    val Warning = BirizWarning
    val Crimson = Color(0xFFDC2626)
    val Error = BirizError
    val Rose = Color(0xFFB81D4D)
    val Slate = Color(0xFF64748B)
    val GoldMedal = Color(0xFFD97706)
    val SilverMedal = Color(0xFF64748B)
    val BronzeMedal = Color(0xFFB45309)

    fun heroGradient(isDark: Boolean): Brush = if (isDark) {
        Brush.linearGradient(
            listOf(Color(0xFF0E1F3D), Color(0xFF132D52), Color(0xFF103A4B))
        )
    } else {
        Brush.linearGradient(
            listOf(BirizNavyDark, BirizNavyPrimary, Color(0xFF164B68))
        )
    }

    fun scanActionGradient(isDark: Boolean): Brush = if (isDark) {
        Brush.horizontalGradient(listOf(Color(0xFF0F766E), Color(0xFF0284C7)))
    } else {
        Brush.horizontalGradient(listOf(BirizNavyPrimary, Color(0xFF165B7A)))
    }

    @Composable
    fun cardSurface(isDark: Boolean): Color =
        if (isDark) BirizDarkSurface else MaterialTheme.colorScheme.surface

    @Composable
    fun cardBorder(isDark: Boolean): Color =
        if (isDark) BirizDarkCardBorder else MaterialTheme.colorScheme.outline.copy(alpha = 0.24f)

    @Composable
    fun subtleFill(isDark: Boolean): Color =
        if (isDark) Color(0xFF1B2B4E).copy(alpha = 0.7f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
}

/**
 * Profesyonel başlık ikonu, alt açıklama ve sağ aksiyon destekli standart optik kart konteyneri.
 */
@Composable
fun OpticalStudioCard(
    isDark: Boolean,
    modifier: Modifier = Modifier,
    accentBorder: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = OpticalDesignTokens.cardSurface(isDark),
        border = BorderStroke(1.dp, accentBorder ?: OpticalDesignTokens.cardBorder(isDark)),
        shadowElevation = if (isDark) 0.dp else 1.5.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

/**
 * Kart içi tutarlı bölüm başlığı (ikon + başlık + isteğe bağlı sağ rozet/aksiyon).
 */
@Composable
fun OpticalSectionHeader(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconTint.copy(alpha = 0.13f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailing != null) {
            trailing()
        }
    }
}

/**
 * Küçük ama okunaklı durum/bilgi rozeti (pill).
 */
@Composable
fun OpticalStatusPill(
    text: String,
    accent: Color,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    icon: ImageVector? = null
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = if (filled) accent else accent.copy(alpha = 0.13f),
        border = if (filled) null else BorderStroke(1.dp, accent.copy(alpha = 0.28f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (filled) Color.White else accent,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = text,
                color = if (filled) Color.White else accent,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * 4 Aşamalı Rehberli İş Akışı Sekme Çubuğu (1 Form → 2 Anahtar → 3 Oku → 4 Analiz).
 * Her aşamanın üzerinde canlı durum göstergesi (tamamlandı tiki, eksik uyarısı veya sayı rozeti) sunar.
 */
data class OpticalWorkflowStepItem(
    val index: Int,
    val label: String,
    val icon: ImageVector,
    val badgeText: String? = null,
    val isComplete: Boolean = false,
    val needsAttention: Boolean = false
)

@Composable
fun OpticalWorkflowTabBar(
    steps: List<OpticalWorkflowStepItem>,
    activeIndex: Int,
    isDark: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        // Kompakt görsel sekme zemini (38.dp yükseklik)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp),
            shape = RoundedCornerShape(12.dp),
            color = OpticalDesignTokens.subtleFill(isDark),
            border = BorderStroke(1.dp, OpticalDesignTokens.cardBorder(isDark)),
            shadowElevation = if (isDark) 0.dp else 1.dp
        ) {}

        // 48.dp erişilebilir dokunma alanlı sekme satırı
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            steps.forEach { step ->
                val selected = step.index == activeIndex
                val fgColor = if (selected) {
                    Color.White
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.76f)
                }
                val activeBrush = if (isDark) {
                    Brush.horizontalGradient(listOf(Color(0xFF0D9488), OpticalDesignTokens.Turquoise))
                } else {
                    Brush.horizontalGradient(listOf(OpticalDesignTokens.Navy, Color(0xFF165B7A)))
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelect(step.index) }
                        .testTag("optical_main_tab_${step.index}")
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(32.dp),
                        shape = RoundedCornerShape(9.dp),
                        color = Color.Transparent,
                        border = if (selected) {
                            BorderStroke(
                                1.dp,
                                if (isDark) Color.White.copy(alpha = 0.45f)
                                else OpticalDesignTokens.Turquoise.copy(alpha = 0.65f)
                            )
                        } else null,
                        shadowElevation = if (selected && !isDark) 3.dp else 0.dp
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(if (selected) Modifier.background(activeBrush) else Modifier)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.Center)
                                    .padding(horizontal = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Box(
                                    modifier = Modifier.size(16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = step.icon,
                                        contentDescription = step.label,
                                        tint = fgColor,
                                        modifier = Modifier.size(if (selected) 14.dp else 13.dp)
                                    )
                                    when {
                                        step.isComplete -> {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = if (selected) Color(0xFF6EE7B7) else OpticalDesignTokens.Emerald,
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(7.5.dp)
                                            )
                                        }
                                        step.needsAttention -> {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (selected) Color(0xFFFDE68A)
                                                        else OpticalDesignTokens.Warning
                                                    )
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.width(2.5.dp))
                                Text(
                                    text = "${step.index + 1}.${step.label}",
                                    color = fgColor,
                                    fontWeight = if (selected) FontWeight.Black else FontWeight.Medium,
                                    fontSize = if (selected) 10.5.sp else 9.8.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                                if (!step.badgeText.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Surface(
                                        shape = CircleShape,
                                        color = if (selected) {
                                            Color.White.copy(alpha = 0.24f)
                                        } else {
                                            OpticalDesignTokens.Turquoise.copy(alpha = 0.2f)
                                        }
                                    ) {
                                        Text(
                                            text = step.badgeText,
                                            color = if (selected) Color.White else MaterialTheme.colorScheme.primary,
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Black,
                                            modifier = Modifier.padding(horizontal = 3.5.dp, vertical = 0.5.dp)
                                        )
                                    }
                                }
                            }

                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(horizontal = 12.dp, vertical = 1.5.dp)
                                        .fillMaxWidth()
                                        .height(2.5.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(
                                            if (isDark) Color.White.copy(alpha = 0.92f)
                                            else Color(0xFF38BDF8)
                                        )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Temiz ve dengeli KPI kartçığı (Analiz ve Karne ekranlarında ortak).
 */
@Composable
fun OpticalMetricTile(
    label: String,
    value: String,
    accent: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    subLabel: String? = null
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = if (isDark) 0.16f else 0.09f),
        border = BorderStroke(1.dp, accent.copy(alpha = if (isDark) 0.30f else 0.18f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                fontSize = 10.sp,
                color = if (isDark) accent.copy(alpha = 0.95f) else accent,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontSize = 16.sp,
                color = if (isDark) Color.White else accent,
                fontWeight = FontWeight.Black,
                maxLines = 1
            )
            if (!subLabel.isNullOrBlank()) {
                Text(
                    text = subLabel,
                    fontSize = 9.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * 4 Bantlı Görsel Yatay Yığılmış Başarı Dağılım Çubuğu + Açıklama Şeridi.
 */
@Composable
fun OpticalScoreDistributionBar(
    scoreBuckets: Map<String, Int>,
    totalParticipants: Int,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val ordered = listOf(
        Triple("85-100", "Çok İyi", OpticalDesignTokens.Emerald),
        Triple("70-84", "İyi", OpticalDesignTokens.Blue),
        Triple("50-69", "Orta", OpticalDesignTokens.Amber),
        Triple("0-49", "Destek", OpticalDesignTokens.Crimson)
    )
    val safeTotal = totalParticipants.coerceAtLeast(1)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Yatay yığılmış görsel bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(OpticalDesignTokens.subtleFill(isDark)),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            ordered.forEach { (band, _, color) ->
                val count = scoreBuckets[band] ?: 0
                if (count > 0) {
                    Box(
                        modifier = Modifier
                            .weight(count.toFloat() / safeTotal.toFloat())
                            .height(10.dp)
                            .background(color)
                    )
                }
            }
        }

        // 4 bant etiketi
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ordered.forEach { (band, desc, color) ->
                val count = scoreBuckets[band] ?: 0
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    color = color.copy(alpha = if (isDark) 0.15f else 0.08f),
                    border = BorderStroke(1.dp, color.copy(alpha = 0.22f))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(color)
                            )
                            Text(
                                text = band,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = color,
                                maxLines = 1
                            )
                        }
                        Text(
                            text = "$count kişi",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDark) Color.White else color,
                            maxLines = 1
                        )
                        Text(
                            text = desc,
                            fontSize = 9.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
