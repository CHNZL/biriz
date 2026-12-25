package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizBorder
import com.example.ui.theme.BirizDarkCardBorder
import com.example.ui.theme.BirizDarkSurface
import com.example.ui.theme.BirizDarkSurfaceGlass
import com.example.ui.theme.BirizDarkTextMuted
import com.example.ui.theme.BirizDarkTextPrimary
import com.example.ui.theme.BirizDarkTextSecondary
import com.example.ui.theme.BirizNavyDark
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizTextMuted
import com.example.ui.theme.BirizTextPrimary
import com.example.ui.theme.BirizTextSecondary
import com.example.ui.theme.BirizTurquoise

/**
 * BİRİZ İletişim Stüdyosu için canlı, sade ve modern tasarım dili.
 * Tüm Duyurular, Mesajlar, Sohbet ve alt pencere/diyaloglarda ortak görsel kimlik sağlar.
 */
object CommDesignTokens {
    val OceanDeep = Color(0xFF0A1D37)
    val OceanNavy = BirizNavyPrimary
    val OceanTeal = Color(0xFF0D7489)
    val Turquoise = BirizTurquoise
    val TurquoiseGlow = Color(0xFF22D3EE)

    val Emerald = Color(0xFF059669)
    val EmeraldBright = Color(0xFF10B981)
    val EmeraldSoftLight = Color(0xFFECFDF5)
    val EmeraldSoftDark = Color(0xFF0B2B23)

    val CoralAmber = Color(0xFFEA580C)
    val Amber = BirizAmber
    val AmberGold = Color(0xFFF59E0B)
    val AmberSoftLight = Color(0xFFFFFBEB)
    val AmberSoftDark = Color(0xFF2B200B)

    val Sky = Color(0xFF0284C7)
    val SkyBright = Color(0xFF38BDF8)
    val SkySoftLight = Color(0xFFF0F9FF)

    val Rose = Color(0xFFE11D48)
    val RoseBright = Color(0xFFFB7185)
    val RoseSoftLight = Color(0xFFFFF1F2)

    val PinkParent = Color(0xFFDB2777)
    val WhatsAppGreen = Color(0xFF16A34A)

    fun heroGradient(isDark: Boolean): Brush = if (isDark) {
        Brush.linearGradient(
            colors = listOf(Color(0xFF0C2242), Color(0xFF0E3D5E), Color(0xFF0D5C6E))
        )
    } else {
        Brush.linearGradient(
            colors = listOf(Color(0xFF0B2545), Color(0xFF0E4D6B), Color(0xFF0F7C8C))
        )
    }

    fun emeraldGradient(isDark: Boolean): Brush = if (isDark) {
        Brush.linearGradient(
            colors = listOf(Color(0xFF064E3B), Color(0xFF047857), Color(0xFF0D9488))
        )
    } else {
        Brush.linearGradient(
            colors = listOf(Color(0xFF047857), Color(0xFF059669), Color(0xFF0D9488))
        )
    }

    fun amberGradient(isDark: Boolean): Brush = if (isDark) {
        Brush.linearGradient(
            colors = listOf(Color(0xFF78350F), Color(0xFFB45309), Color(0xFFD97706))
        )
    } else {
        Brush.linearGradient(
            colors = listOf(Color(0xFFD97706), Color(0xFFEA580C), Color(0xFFF59E0B))
        )
    }

    fun crimsonGradient(isDark: Boolean): Brush = if (isDark) {
        Brush.linearGradient(
            colors = listOf(Color(0xFF7F1D1D), Color(0xFF991B1B), Color(0xFFBE123C))
        )
    } else {
        Brush.linearGradient(
            colors = listOf(Color(0xFFBE123C), Color(0xFFE11D48), Color(0xFFDC2626))
        )
    }

    fun royalGradient(isDark: Boolean): Brush = if (isDark) {
        Brush.linearGradient(
            colors = listOf(Color(0xFF0F2557), Color(0xFF1D4ED8), Color(0xFF0284C7))
        )
    } else {
        Brush.linearGradient(
            colors = listOf(Color(0xFF1E3A8A), Color(0xFF2563EB), Color(0xFF0284C7))
        )
    }

    fun violetGradient(isDark: Boolean): Brush = if (isDark) {
        Brush.linearGradient(
            colors = listOf(Color(0xFF3B0764), Color(0xFF6D28D9), Color(0xFF9333EA))
        )
    } else {
        Brush.linearGradient(
            colors = listOf(Color(0xFF5B21B6), Color(0xFF7C3AED), Color(0xFFA855F7))
        )
    }

    fun primaryActionGradient(isDark: Boolean): Brush = if (isDark) {
        Brush.horizontalGradient(listOf(Color(0xFF0EA5E9), Color(0xFF14B8A6)))
    } else {
        Brush.horizontalGradient(listOf(Color(0xFF0E4D6B), Color(0xFF0D8B99)))
    }

    fun cardSurface(isDark: Boolean): Color = if (isDark) Color(0xFF102038) else Color.White

    fun dialogSurface(isDark: Boolean): Color = if (isDark) BirizDarkSurfaceGlass else Color.White

    fun subtleSurface(isDark: Boolean): Color = if (isDark) Color(0xFF0D1A2E) else Color(0xFFF4F7FB)

    fun cardBorder(isDark: Boolean): Color = if (isDark) BirizDarkCardBorder else Color(0xFFE2E8F0)

    fun primaryText(isDark: Boolean): Color = if (isDark) BirizDarkTextPrimary else BirizNavyPrimary

    fun secondaryText(isDark: Boolean): Color = if (isDark) BirizDarkTextSecondary else BirizTextSecondary

    fun mutedText(isDark: Boolean): Color = if (isDark) BirizDarkTextMuted else BirizTextMuted

    fun chatCanvasBackground(isDark: Boolean): Color = if (isDark) Color(0xFF081222) else Color(0xFFF0F4F9)
}

/**
 * Canlı, dekoratif ışık halkalı gradient diyalog başlığı.
 * Duyuru Oluştur, Okunma Raporu, Toplu Mesaj, Veli Kodu ve Temizle pencerelerinde ortak kullanılır.
 */
@Composable
fun CommGradientDialogHeader(
    title: String,
    icon: ImageVector,
    gradient: Brush,
    subtitle: String? = null,
    badgeText: String? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(gradient)
            .drawBehind {
                drawCircle(
                    color = Color.White.copy(alpha = 0.08f),
                    radius = size.height * 0.95f,
                    center = Offset(size.width * 0.92f, size.height * 0.15f)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.05f),
                    radius = size.height * 0.65f,
                    center = Offset(size.width * 0.12f, size.height * 1.15f)
                )
            }
            .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(13.dp),
                color = Color.White.copy(alpha = 0.18f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (!badgeText.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.White.copy(alpha = 0.20f)
                        ) {
                            Text(
                                text = badgeText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.82f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (trailingContent != null) {
                Spacer(modifier = Modifier.width(4.dp))
                trailingContent()
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("comm_dialog_close_btn")
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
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
}

/**
 * 48.dp erişilebilir dokunma alanlı, görsel olarak zarif ikon aksiyon düğmesi.
 */
@Composable
fun CommIconActionButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    tint: Color,
    containerColor: Color,
    borderColor: Color = Color.Transparent,
    visualSize: Dp = 38.dp,
    iconSize: Dp = 19.dp,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (enabled) containerColor else containerColor.copy(alpha = 0.45f),
            border = if (borderColor != Color.Transparent) BorderStroke(1.dp, borderColor) else null,
            modifier = Modifier.size(visualSize)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = if (enabled) tint else tint.copy(alpha = 0.4f),
                    modifier = Modifier.size(iconSize)
                )
            }
        }
    }
}

/**
 * Canlı, modern filtre hapı (48.dp dokunma alanı, opsiyonel renkli nokta ve sayaç rozeti).
 */
@Composable
fun CommFilterPill(
    label: String,
    selected: Boolean,
    isDark: Boolean,
    accentColor: Color = if (isDark) CommDesignTokens.Turquoise else CommDesignTokens.OceanNavy,
    count: Int? = null,
    showLiveDot: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = when {
        selected -> accentColor
        showLiveDot -> accentColor.copy(alpha = if (isDark) 0.22f else 0.12f)
        else -> if (isDark) Color(0xFF142540) else Color.White
    }
    val borderCol = when {
        selected -> Color.Transparent
        showLiveDot -> accentColor.copy(alpha = 0.55f)
        else -> CommDesignTokens.cardBorder(isDark)
    }
    val textColor = when {
        selected -> if (isDark && accentColor == CommDesignTokens.Turquoise) BirizNavyDark else Color.White
        showLiveDot -> if (isDark) Color(0xFF6EE7B7) else accentColor
        else -> CommDesignTokens.secondaryText(isDark)
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderCol),
        shadowElevation = if (selected && !isDark) 2.dp else 0.dp,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 38.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (showLiveDot && !selected) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
            }
            Text(
                text = label,
                fontSize = 11.5.sp,
                fontWeight = if (selected || showLiveDot) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = textColor,
                maxLines = 1
            )
            if (count != null) {
                Surface(
                    shape = CircleShape,
                    color = if (selected) {
                        Color.White.copy(alpha = 0.24f)
                    } else if (showLiveDot) {
                        accentColor.copy(alpha = 0.18f)
                    } else {
                        if (isDark) Color.White.copy(alpha = 0.09f) else Color(0xFFEFF3F8)
                    }
                ) {
                    Text(
                        text = "$count",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        color = textColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}

/**
 * Canlı degrade ana aksiyon düğmesi (48.dp dokunma alanı).
 */
@Composable
fun CommGradientActionButton(
    text: String,
    icon: ImageVector?,
    gradient: Brush,
    onClick: () -> Unit,
    enabled: Boolean = true,
    contentColor: Color = Color.White,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(13.dp),
        color = Color.Transparent,
        shadowElevation = if (enabled) 3.dp else 0.dp,
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Box(
            modifier = Modifier
                .background(
                    brush = if (enabled) gradient else Brush.horizontalGradient(
                        listOf(Color(0xFF94A3B8).copy(alpha = 0.45f), Color(0xFF94A3B8).copy(alpha = 0.45f))
                    ),
                    shape = RoundedCornerShape(13.dp)
                )
                .padding(contentPadding)
                .heightIn(min = 48.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (enabled) contentColor else contentColor.copy(alpha = 0.6f),
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = text,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (enabled) contentColor else contentColor.copy(alpha = 0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
