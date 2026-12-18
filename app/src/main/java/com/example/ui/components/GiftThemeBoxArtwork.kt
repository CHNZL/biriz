package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.data.model.GiftEventTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Her [GiftEventTheme] ve kutu indeksi (0..3) için temaya özgü özel Canvas çizimi.
 * - MILLI_BAYRAM: Kırmızı-beyaz ve beyaz-kırmızı, tümü Türk Bayraklı ve Ay-Yıldızlı kutular
 * - DINI_BAYRAM: Baklava tepsisi, yaprak sarma tabağı, bayram çikolatası kutusu, billur şekerlik
 * - YILBASI: Kar taneli, çam ağaçlı, altın yıldızlı, kardan adamlı yılbaşı kutuları
 * - OKUL_ACILIS: Okul çantası, renkli kalemlik, hikaye kitabı, boya paleti
 * - KARNE_KAPANIS: Başarı belgesi, 3 toplu dondurma, yaz güneşi ve deniz, tatil bavulu
 * - OGRETMENLER_GUNU: Çiçek buketi, sevgi kalbi kutusu, teşekkür zarfı, hatıra kupası
 * - STANDART: Yıldız kutusu, hazine sandığı, uçan balonlar, konfeti kutusu
 */
@Composable
fun ThemedGiftBoxArtwork(
    theme: GiftEventTheme,
    boxIndex: Int,
    boxColor: Color,
    ribbonColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        when (theme) {
            GiftEventTheme.MILLI_BAYRAM -> drawMilliBayramFlagBox(boxIndex, boxColor, ribbonColor)
            GiftEventTheme.DINI_BAYRAM -> drawDiniBayramTreat(boxIndex)
            GiftEventTheme.YILBASI -> drawYilbasiGiftBox(boxIndex, boxColor, ribbonColor)
            GiftEventTheme.OKUL_ACILIS -> drawOkulAcilisSurprise(boxIndex)
            GiftEventTheme.KARNE_KAPANIS -> drawKarneKapanisSurprise(boxIndex)
            GiftEventTheme.OGRETMENLER_GUNU -> drawOzelGunSurprise(boxIndex)
            GiftEventTheme.STANDART -> drawStandartSurprise(boxIndex, boxColor, ribbonColor)
        }
    }
}

// =============================================================================
// 1. MİLLİ BAYRAM — Kırmızı-Beyaz / Beyaz-Kırmızı & Hepsi Türk Bayraklı Kutular
// =============================================================================

private fun DrawScope.drawMilliBayramFlagBox(
    boxIndex: Int,
    boxColor: Color,
    ribbonColor: Color
) {
    val w = size.width
    val h = size.height
    val turkeyRed = Color(0xFFE30A17)
    val deepRed = Color(0xFFB91C1C)
    val crispWhite = Color(0xFFFFFFFF)
    val gold = Color(0xFFFACC15)

    val isWhiteBox = (boxIndex % 2 == 1)
    val bodyFill = if (isWhiteBox) crispWhite else boxColor
    val ribbonFill = if (isWhiteBox) turkeyRed else crispWhite

    // Yumuşak zemin gölgesi
    drawOval(
        color = Color.Black.copy(alpha = 0.24f),
        topLeft = Offset(w * 0.14f, h * 0.89f),
        size = Size(w * 0.72f, h * 0.09f)
    )

    // Üstte dalgalanan Türk Bayrağı (her kutunun üstünde gururla dalgalanır!)
    val flagOnLeft = (boxIndex % 2 == 0)
    drawWavingTurkishFlag(
        poleBaseX = if (flagOnLeft) w * 0.24f else w * 0.62f,
        poleBaseY = h * 0.31f,
        poleHeight = h * 0.29f,
        flagWidth = w * 0.34f,
        flagHeight = h * 0.21f
    )

    val bodyTop = h * 0.42f
    val bodyH = h * 0.50f
    val bodyLeft = w * 0.13f
    val bodyW = w * 0.74f

    // Kutu gövdesi
    drawRoundRect(
        color = bodyFill,
        topLeft = Offset(bodyLeft, bodyTop),
        size = Size(bodyW, bodyH),
        cornerRadius = CornerRadius(w * 0.10f, w * 0.10f)
    )
    if (isWhiteBox) {
        drawRoundRect(
            color = turkeyRed.copy(alpha = 0.45f),
            topLeft = Offset(bodyLeft, bodyTop),
            size = Size(bodyW, bodyH),
            cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
            style = Stroke(width = w * 0.022f)
        )
    }

    // Her kutuya özgü kırmızı-beyaz desen
    when (boxIndex % 4) {
        0 -> {
            // Al kırmızı kutu + yumuşak beyaz parlama noktaları
            val dotColor = crispWhite.copy(alpha = 0.24f)
            drawCircle(dotColor, radius = w * 0.03f, center = Offset(bodyLeft + bodyW * 0.20f, bodyTop + bodyH * 0.26f))
            drawCircle(dotColor, radius = w * 0.03f, center = Offset(bodyLeft + bodyW * 0.80f, bodyTop + bodyH * 0.26f))
            drawCircle(dotColor, radius = w * 0.03f, center = Offset(bodyLeft + bodyW * 0.20f, bodyTop + bodyH * 0.78f))
            drawCircle(dotColor, radius = w * 0.03f, center = Offset(bodyLeft + bodyW * 0.80f, bodyTop + bodyH * 0.78f))
        }
        1 -> {
            // Beyaz kutu + kırmızı iç çerçeve
            drawRoundRect(
                color = turkeyRed.copy(alpha = 0.25f),
                topLeft = Offset(bodyLeft + w * 0.05f, bodyTop + h * 0.04f),
                size = Size(bodyW - w * 0.10f, bodyH - h * 0.08f),
                cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
                style = Stroke(width = w * 0.02f)
            )
        }
        2 -> {
            // Koyu al kırmızı kutu + çapraz şeritler
            val stripeColor = crispWhite.copy(alpha = 0.18f)
            for (i in 0..3) {
                val sx = bodyLeft + bodyW * (0.14f + i * 0.22f)
                drawLine(
                    color = stripeColor,
                    start = Offset(sx, bodyTop + h * 0.04f),
                    end = Offset((sx + w * 0.14f).coerceAtMost(bodyLeft + bodyW - w * 0.04f), bodyTop + bodyH - h * 0.04f),
                    strokeWidth = w * 0.04f,
                    cap = StrokeCap.Round
                )
            }
        }
        else -> {
            // İnci beyazı kutu + kırmızı minik yıldızlar
            val starTint = turkeyRed.copy(alpha = 0.22f)
            drawFivePointStar(Offset(bodyLeft + bodyW * 0.20f, bodyTop + bodyH * 0.26f), w * 0.045f, w * 0.02f, starTint)
            drawFivePointStar(Offset(bodyLeft + bodyW * 0.80f, bodyTop + bodyH * 0.26f), w * 0.045f, w * 0.02f, starTint)
            drawFivePointStar(Offset(bodyLeft + bodyW * 0.20f, bodyTop + bodyH * 0.76f), w * 0.045f, w * 0.02f, starTint)
            drawFivePointStar(Offset(bodyLeft + bodyW * 0.80f, bodyTop + bodyH * 0.76f), w * 0.045f, w * 0.02f, starTint)
        }
    }

    // Dikey & yatay kurdele
    drawRect(
        color = ribbonFill,
        topLeft = Offset(w * 0.44f, bodyTop),
        size = Size(w * 0.12f, bodyH)
    )
    drawRect(
        color = ribbonFill.copy(alpha = 0.92f),
        topLeft = Offset(bodyLeft, bodyTop + bodyH * 0.42f),
        size = Size(bodyW, h * 0.09f)
    )

    // Ortada Türk Bayrağı Rozeti (Ay-Yıldız)
    val badgeCenter = Offset(w * 0.50f, bodyTop + bodyH * 0.47f)
    val badgeR = w * 0.17f
    drawCircle(color = gold, radius = badgeR + w * 0.022f, center = badgeCenter)
    drawCircle(color = turkeyRed, radius = badgeR, center = badgeCenter)
    drawTurkishCrescentAndStar(
        center = badgeCenter,
        radius = badgeR * 0.62f,
        foreground = crispWhite,
        background = turkeyRed
    )

    // Kutu kapağı
    val lidTop = h * 0.30f
    val lidH = h * 0.14f
    drawRoundRect(
        color = if (isWhiteBox) crispWhite else deepRed,
        topLeft = Offset(w * 0.08f, lidTop),
        size = Size(w * 0.84f, lidH),
        cornerRadius = CornerRadius(w * 0.07f, w * 0.07f)
    )
    if (isWhiteBox) {
        drawRoundRect(
            color = turkeyRed.copy(alpha = 0.55f),
            topLeft = Offset(w * 0.08f, lidTop),
            size = Size(w * 0.84f, lidH),
            cornerRadius = CornerRadius(w * 0.07f, w * 0.07f),
            style = Stroke(width = w * 0.022f)
        )
    }
    drawRect(
        color = ribbonFill,
        topLeft = Offset(w * 0.44f, lidTop),
        size = Size(w * 0.12f, lidH)
    )

    // Fiyonk
    drawRibbonBow(
        centerX = w * 0.50f,
        baseY = lidTop + h * 0.01f,
        bowWidth = w * 0.36f,
        bowHeight = h * 0.12f,
        color = ribbonColor
    )
}

private fun DrawScope.drawWavingTurkishFlag(
    poleBaseX: Float,
    poleBaseY: Float,
    poleHeight: Float,
    flagWidth: Float,
    flagHeight: Float
) {
    val poleTopY = poleBaseY - poleHeight
    val turkeyRed = Color(0xFFE30A17)
    val gold = Color(0xFFFACC15)

    // Altın bayrak direği
    drawLine(
        color = gold,
        start = Offset(poleBaseX, poleBaseY),
        end = Offset(poleBaseX, poleTopY),
        strokeWidth = size.width * 0.032f,
        cap = StrokeCap.Round
    )
    drawCircle(
        color = Color(0xFFFEF08A),
        radius = size.width * 0.032f,
        center = Offset(poleBaseX, poleTopY)
    )

    // Dalgalı bayrak yüzeyi
    val fx = poleBaseX + size.width * 0.015f
    val fy = poleTopY + size.height * 0.01f
    val wave = size.height * 0.022f
    val flagPath = Path().apply {
        moveTo(fx, fy)
        quadraticTo(fx + flagWidth * 0.35f, fy - wave, fx + flagWidth * 0.65f, fy + wave * 0.6f)
        quadraticTo(fx + flagWidth * 0.85f, fy + wave * 1.1f, fx + flagWidth, fy)
        lineTo(fx + flagWidth, fy + flagHeight)
        quadraticTo(fx + flagWidth * 0.82f, fy + flagHeight + wave, fx + flagWidth * 0.58f, fy + flagHeight + wave * 0.5f)
        quadraticTo(fx + flagWidth * 0.30f, fy + flagHeight - wave, fx, fy + flagHeight)
        close()
    }
    drawPath(flagPath, color = turkeyRed)
    drawPath(flagPath, color = Color.White.copy(alpha = 0.55f), style = Stroke(width = size.width * 0.012f))

    // Bayrak üstündeki Ay-Yıldız
    drawTurkishCrescentAndStar(
        center = Offset(fx + flagWidth * 0.44f, fy + flagHeight * 0.52f),
        radius = flagHeight * 0.34f,
        foreground = Color.White,
        background = turkeyRed
    )
}

private fun DrawScope.drawTurkishCrescentAndStar(
    center: Offset,
    radius: Float,
    foreground: Color,
    background: Color
) {
    // Dış hilal dairesi
    val crescentCenter = Offset(center.x - radius * 0.22f, center.y)
    drawCircle(color = foreground, radius = radius, center = crescentCenter)
    // İç oyuk dairesi (hilal formu)
    drawCircle(
        color = background,
        radius = radius * 0.78f,
        center = Offset(crescentCenter.x + radius * 0.28f, crescentCenter.y)
    )
    // 5 köşeli Türk bayrağı yıldızı
    drawFivePointStar(
        center = Offset(center.x + radius * 0.52f, center.y),
        outerRadius = radius * 0.42f,
        innerRadius = radius * 0.17f,
        color = foreground,
        rotationDeg = -18f
    )
}

// =============================================================================
// 2. DİNİ BAYRAM — Bayram İkramları (Baklava, Sarma, Çikolata, Bayram Şekeri)
// =============================================================================

private fun DrawScope.drawDiniBayramTreat(boxIndex: Int) {
    when (boxIndex % 4) {
        0 -> drawBaklavaTray()
        1 -> drawSarmaPlate()
        2 -> drawBayramChocolateBox()
        else -> drawBayramCandyBowl()
    }
}

/** 0: Altın Tepside Antep Fıstıklı Baklava */
private fun DrawScope.drawBaklavaTray() {
    val w = size.width
    val h = size.height

    // Zemin gölgesi
    drawOval(
        color = Color.Black.copy(alpha = 0.25f),
        topLeft = Offset(w * 0.10f, h * 0.78f),
        size = Size(w * 0.80f, h * 0.14f)
    )

    // İşlemeli altın / pirinç baklava tepsisi
    drawOval(
        color = Color(0xFFB45309),
        topLeft = Offset(w * 0.06f, h * 0.48f),
        size = Size(w * 0.88f, h * 0.40f)
    )
    drawOval(
        color = Color(0xFFFDE68A),
        topLeft = Offset(w * 0.09f, h * 0.50f),
        size = Size(w * 0.82f, h * 0.34f)
    )
    drawOval(
        color = Color(0xFFD97706),
        topLeft = Offset(w * 0.14f, h * 0.53f),
        size = Size(w * 0.72f, h * 0.27f)
    )

    // 5 adet baklava dilimi (önlü arkalı katmanlı dizilim)
    val slices = listOf(
        Offset(w * 0.34f, h * 0.44f),
        Offset(w * 0.64f, h * 0.44f),
        Offset(w * 0.50f, h * 0.34f),
        Offset(w * 0.32f, h * 0.60f),
        Offset(w * 0.66f, h * 0.60f),
        Offset(w * 0.49f, h * 0.56f)
    )
    val sliceW = w * 0.28f
    val sliceH = h * 0.16f

    slices.forEach { c ->
        // Yan katman (yufka kalınlığı)
        val sidePath = Path().apply {
            moveTo(c.x - sliceW * 0.5f, c.y)
            lineTo(c.x, c.y + sliceH * 0.52f)
            lineTo(c.x + sliceW * 0.5f, c.y)
            lineTo(c.x + sliceW * 0.5f, c.y + sliceH * 0.55f)
            lineTo(c.x, c.y + sliceH * 1.05f)
            lineTo(c.x - sliceW * 0.5f, c.y + sliceH * 0.55f)
            close()
        }
        drawPath(sidePath, color = Color(0xFF92400E))

        // İnce yufka şerbet çizgisi
        drawLine(
            color = Color(0xFFF59E0B).copy(alpha = 0.7f),
            start = Offset(c.x - sliceW * 0.42f, c.y + sliceH * 0.30f),
            end = Offset(c.x, c.y + sliceH * 0.76f),
            strokeWidth = w * 0.015f
        )

        // Üst altın kızarmış baklava yüzeyi
        val topPath = Path().apply {
            moveTo(c.x, c.y - sliceH * 0.52f)
            lineTo(c.x + sliceW * 0.5f, c.y)
            lineTo(c.x, c.y + sliceH * 0.52f)
            lineTo(c.x - sliceW * 0.5f, c.y)
            close()
        }
        drawPath(topPath, color = Color(0xFFF59E0B))
        drawPath(topPath, color = Color(0xFFFEF3C7), style = Stroke(width = w * 0.014f))

        // Antep fıstığı serpintisi
        drawCircle(Color(0xFF15803D), radius = w * 0.036f, center = Offset(c.x, c.y - sliceH * 0.02f))
        drawCircle(Color(0xFF22C55E), radius = w * 0.022f, center = Offset(c.x - w * 0.025f, c.y + sliceH * 0.06f))
        drawCircle(Color(0xFF4ADE80), radius = w * 0.018f, center = Offset(c.x + w * 0.028f, c.y - sliceH * 0.04f))
    }

    // Şerbet ışıltıları
    drawSparkle(Offset(w * 0.22f, h * 0.24f), w * 0.055f, Color(0xFFFEF08A))
    drawSparkle(Offset(w * 0.80f, h * 0.22f), w * 0.045f, Color(0xFFFEF08A))
}

/** 1: Çini Tabakta Limonlu Yaprak Sarma */
private fun DrawScope.drawSarmaPlate() {
    val w = size.width
    val h = size.height

    // Zemin gölgesi
    drawOval(
        color = Color.Black.copy(alpha = 0.24f),
        topLeft = Offset(w * 0.10f, h * 0.78f),
        size = Size(w * 0.80f, h * 0.14f)
    )

    // İznik çinisi kenarlı beyaz porselen tabak
    drawOval(
        color = Color(0xFF0E7490),
        topLeft = Offset(w * 0.06f, h * 0.46f),
        size = Size(w * 0.88f, h * 0.42f)
    )
    drawOval(
        color = Color(0xFFFFFFFF),
        topLeft = Offset(w * 0.10f, h * 0.49f),
        size = Size(w * 0.80f, h * 0.35f)
    )
    drawOval(
        color = Color(0xFF22D3EE).copy(alpha = 0.45f),
        topLeft = Offset(w * 0.13f, h * 0.51f),
        size = Size(w * 0.74f, h * 0.30f),
        style = Stroke(width = w * 0.018f)
    )

    // Piramit şeklinde dizilmiş parlak zeytinyağlı yaprak sarmalar
    fun drawSarmaRoll(cx: Float, cy: Float, angleDeg: Float) {
        rotate(degrees = angleDeg, pivot = Offset(cx, cy)) {
            val rw = w * 0.32f
            val rh = h * 0.115f
            drawRoundRect(
                color = Color(0xFF3F6212),
                topLeft = Offset(cx - rw * 0.5f, cy - rh * 0.5f),
                size = Size(rw, rh),
                cornerRadius = CornerRadius(rh * 0.48f, rh * 0.48f)
            )
            // Üst yaprak parlaklığı
            drawRoundRect(
                color = Color(0xFF65A30D),
                topLeft = Offset(cx - rw * 0.45f, cy - rh * 0.42f),
                size = Size(rw * 0.90f, rh * 0.45f),
                cornerRadius = CornerRadius(rh * 0.4f, rh * 0.4f)
            )
            // Yaprak katlama çizgisi & zeytinyağı ışıltısı
            drawLine(
                color = Color(0xFF1A2E05).copy(alpha = 0.55f),
                start = Offset(cx - rw * 0.25f, cy - rh * 0.32f),
                end = Offset(cx + rw * 0.22f, cy + rh * 0.34f),
                strokeWidth = w * 0.014f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color(0xFFECFCCB).copy(alpha = 0.65f),
                start = Offset(cx - rw * 0.26f, cy - rh * 0.18f),
                end = Offset(cx + rw * 0.12f, cy - rh * 0.18f),
                strokeWidth = w * 0.016f,
                cap = StrokeCap.Round
            )
        }
    }

    // Alt sıra (3 sarma)
    drawSarmaRoll(w * 0.34f, h * 0.64f, -12f)
    drawSarmaRoll(w * 0.66f, h * 0.64f, 12f)
    drawSarmaRoll(w * 0.50f, h * 0.67f, 2f)
    // Orta sıra (2 sarma)
    drawSarmaRoll(w * 0.40f, h * 0.54f, -8f)
    drawSarmaRoll(w * 0.60f, h * 0.54f, 9f)
    // Üst sıra (1 sarma)
    drawSarmaRoll(w * 0.50f, h * 0.44f, -3f)

    // Yanlarda taze sarı limon dilimleri
    fun drawLemonWedge(cx: Float, cy: Float, angleDeg: Float) {
        rotate(degrees = angleDeg, pivot = Offset(cx, cy)) {
            val r = w * 0.115f
            drawArc(
                color = Color(0xFFFACC15),
                startAngle = 0f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(cx - r, cy - r),
                size = Size(r * 2f, r * 2f)
            )
            drawArc(
                color = Color(0xFFFEF9C3),
                startAngle = 10f,
                sweepAngle = 160f,
                useCenter = true,
                topLeft = Offset(cx - r * 0.80f, cy - r * 0.80f),
                size = Size(r * 1.6f, r * 1.6f)
            )
            drawArc(
                color = Color(0xFFFDE047),
                startAngle = 20f,
                sweepAngle = 140f,
                useCenter = true,
                topLeft = Offset(cx - r * 0.62f, cy - r * 0.62f),
                size = Size(r * 1.24f, r * 1.24f)
            )
        }
    }
    drawLemonWedge(w * 0.22f, h * 0.55f, 35f)
    drawLemonWedge(w * 0.78f, h * 0.54f, -38f)

    // Taze nane yaprağı dokunuşu
    drawOval(
        color = Color(0xFF16A34A),
        topLeft = Offset(w * 0.45f, h * 0.30f),
        size = Size(w * 0.11f, h * 0.08f)
    )
    drawSparkle(Offset(w * 0.78f, h * 0.28f), w * 0.045f, Color(0xFFFEF08A))
}

/** 2: Açık Altın Kurdeleli Bayram Madlen Çikolata Kutusu */
private fun DrawScope.drawBayramChocolateBox() {
    val w = size.width
    val h = size.height

    // Zemin gölgesi
    drawOval(
        color = Color.Black.copy(alpha = 0.25f),
        topLeft = Offset(w * 0.12f, h * 0.84f),
        size = Size(w * 0.76f, h * 0.10f)
    )

    // Açık duran arka kapak (bordo & altın astarlı)
    drawRoundRect(
        color = Color(0xFF991B1B),
        topLeft = Offset(w * 0.14f, h * 0.16f),
        size = Size(w * 0.72f, h * 0.30f),
        cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
    )
    drawRoundRect(
        color = Color(0xFFFEF3C7),
        topLeft = Offset(w * 0.18f, h * 0.20f),
        size = Size(w * 0.64f, h * 0.22f),
        cornerRadius = CornerRadius(w * 0.05f, w * 0.05f)
    )
    // Kapak üstü altın fiyonk
    drawRibbonBow(
        centerX = w * 0.50f,
        baseY = h * 0.18f,
        bowWidth = w * 0.32f,
        bowHeight = h * 0.11f,
        color = Color(0xFFFACC15)
    )

    // Alt çikolata kutusu tabanı
    drawRoundRect(
        color = Color(0xFF7F1D1D),
        topLeft = Offset(w * 0.10f, h * 0.42f),
        size = Size(w * 0.80f, h * 0.46f),
        cornerRadius = CornerRadius(w * 0.09f, w * 0.09f)
    )
    drawRoundRect(
        color = Color(0xFFF59E0B),
        topLeft = Offset(w * 0.10f, h * 0.42f),
        size = Size(w * 0.80f, h * 0.46f),
        cornerRadius = CornerRadius(w * 0.09f, w * 0.09f),
        style = Stroke(width = w * 0.025f)
    )
    // İç bölme tepsisi
    drawRoundRect(
        color = Color(0xFF451A03),
        topLeft = Offset(w * 0.15f, h * 0.47f),
        size = Size(w * 0.70f, h * 0.36f),
        cornerRadius = CornerRadius(w * 0.05f, w * 0.05f)
    )

    // 3x2 Madlen Çikolatalar (bitter, sütlü, altın folyo, yakut folyo)
    val chocoColors = listOf(
        Color(0xFF78350F), Color(0xFFF59E0B), Color(0xFF5C280E),
        Color(0xFFDC2626), Color(0xFF78350F), Color(0xFFFBBF24)
    )
    val cellW = w * 0.19f
    val cellH = h * 0.14f
    for (r in 0..1) {
        for (c in 0..2) {
            val idx = r * 3 + c
            val x = w * 0.185f + c * (cellW + w * 0.03f)
            val y = h * 0.50f + r * (cellH + h * 0.03f)
            val col = chocoColors[idx]
            drawRoundRect(
                color = col,
                topLeft = Offset(x, y),
                size = Size(cellW, cellH),
                cornerRadius = CornerRadius(w * 0.035f, w * 0.035f)
            )
            // Çikolata üst süslemesi (çapraz sos veya folyo parlaması)
            drawLine(
                color = Color.White.copy(alpha = 0.42f),
                start = Offset(x + cellW * 0.18f, y + cellH * 0.25f),
                end = Offset(x + cellW * 0.82f, y + cellH * 0.75f),
                strokeWidth = w * 0.016f,
                cap = StrokeCap.Round
            )
        }
    }
    drawSparkle(Offset(w * 0.84f, h * 0.28f), w * 0.05f, Color(0xFFFEF08A))
}

/** 3: Kristal Şekerlikte Renkli Bayram Şekerleri */
private fun DrawScope.drawBayramCandyBowl() {
    val w = size.width
    val h = size.height

    // Zemin gölgesi
    drawOval(
        color = Color.Black.copy(alpha = 0.24f),
        topLeft = Offset(w * 0.22f, h * 0.86f),
        size = Size(w * 0.56f, h * 0.09f)
    )

    // Şekerlik içindeki renkli ambalajlı bayram şekerleri (kâsenin ağzından taşan!)
    fun drawWrappedCandy(cx: Float, cy: Float, angleDeg: Float, candyColor: Color, stripeColor: Color) {
        rotate(degrees = angleDeg, pivot = Offset(cx, cy)) {
            val cw = w * 0.20f
            val ch = h * 0.12f
            // Sol ambalaj bükümü
            val leftTail = Path().apply {
                moveTo(cx - cw * 0.45f, cy)
                lineTo(cx - cw * 0.88f, cy - ch * 0.50f)
                lineTo(cx - cw * 0.88f, cy + ch * 0.50f)
                close()
            }
            // Sağ ambalaj bükümü
            val rightTail = Path().apply {
                moveTo(cx + cw * 0.45f, cy)
                lineTo(cx + cw * 0.88f, cy - ch * 0.50f)
                lineTo(cx + cw * 0.88f, cy + ch * 0.50f)
                close()
            }
            drawPath(leftTail, color = candyColor.copy(alpha = 0.90f))
            drawPath(rightTail, color = candyColor.copy(alpha = 0.90f))
            // Şeker gövdesi
            drawOval(
                color = candyColor,
                topLeft = Offset(cx - cw * 0.52f, cy - ch * 0.52f),
                size = Size(cw * 1.04f, ch * 1.04f)
            )
            // Şeker şeridi ve parlama
            drawLine(
                color = stripeColor,
                start = Offset(cx - cw * 0.18f, cy - ch * 0.36f),
                end = Offset(cx + cw * 0.18f, cy + ch * 0.36f),
                strokeWidth = w * 0.025f,
                cap = StrokeCap.Round
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.65f),
                radius = w * 0.022f,
                center = Offset(cx - cw * 0.18f, cy - ch * 0.18f)
            )
        }
    }

    drawWrappedCandy(w * 0.30f, h * 0.38f, -26f, Color(0xFFEF4444), Color(0xFFFDE047))
    drawWrappedCandy(w * 0.70f, h * 0.38f, 24f, Color(0xFF10B981), Color(0xFFFEF3C7))
    drawWrappedCandy(w * 0.50f, h * 0.28f, -5f, Color(0xFFF59E0B), Color(0xFFFFFFFF))
    drawWrappedCandy(w * 0.38f, h * 0.47f, 15f, Color(0xFF8B5CF6), Color(0xFFFBCFE8))
    drawWrappedCandy(w * 0.62f, h * 0.47f, -16f, Color(0xFFEC4899), Color(0xFFFEF08A))
    drawWrappedCandy(w * 0.50f, h * 0.42f, 8f, Color(0xFF06B6D4), Color(0xFFFFFFFF))

    // Kristal şekerlik gövdesi (yarı saydam cam efektli)
    val bowlPath = Path().apply {
        moveTo(w * 0.14f, h * 0.48f)
        quadraticTo(w * 0.18f, h * 0.78f, w * 0.50f, h * 0.78f)
        quadraticTo(w * 0.82f, h * 0.78f, w * 0.86f, h * 0.48f)
        close()
    }
    drawPath(bowlPath, color = Color(0xFFE0F2FE).copy(alpha = 0.78f))
    drawPath(bowlPath, color = Color.White.copy(alpha = 0.90f), style = Stroke(width = w * 0.026f))

    // Kristal faset çizgileri
    drawLine(
        color = Color.White.copy(alpha = 0.65f),
        start = Offset(w * 0.30f, h * 0.52f),
        end = Offset(w * 0.38f, h * 0.74f),
        strokeWidth = w * 0.02f
    )
    drawLine(
        color = Color.White.copy(alpha = 0.65f),
        start = Offset(w * 0.70f, h * 0.52f),
        end = Offset(w * 0.62f, h * 0.74f),
        strokeWidth = w * 0.02f
    )

    // Şekerlik ayağı
    drawRoundRect(
        color = Color(0xFFBAE6FD),
        topLeft = Offset(w * 0.43f, h * 0.76f),
        size = Size(w * 0.14f, h * 0.09f),
        cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
    )
    drawOval(
        color = Color(0xFFE0F2FE),
        topLeft = Offset(w * 0.28f, h * 0.82f),
        size = Size(w * 0.44f, h * 0.08f)
    )
    drawOval(
        color = Color.White.copy(alpha = 0.85f),
        topLeft = Offset(w * 0.28f, h * 0.82f),
        size = Size(w * 0.44f, h * 0.08f),
        style = Stroke(width = w * 0.018f)
    )

    drawSparkle(Offset(w * 0.20f, h * 0.22f), w * 0.05f, Color(0xFFFEF08A))
    drawSparkle(Offset(w * 0.82f, h * 0.24f), w * 0.045f, Color(0xFFFFFFFF))
}

// =============================================================================
// 3. YILBAŞI — Kar Taneli, Çam Ağaçlı, Altın Yıldızlı, Kardan Adamlı Kutular
// =============================================================================

private fun DrawScope.drawYilbasiGiftBox(
    boxIndex: Int,
    boxColor: Color,
    ribbonColor: Color
) {
    val w = size.width
    val h = size.height
    drawClassicGiftBoxBase(boxColor = boxColor, ribbonColor = ribbonColor)

    val emblemCenter = Offset(w * 0.50f, h * 0.62f)
    val badgeR = w * 0.175f
    drawCircle(color = Color.White.copy(alpha = 0.94f), radius = badgeR, center = emblemCenter)
    drawCircle(color = ribbonColor, radius = badgeR, center = emblemCenter, style = Stroke(width = w * 0.022f))

    when (boxIndex % 4) {
        0 -> {
            // Kar Tanesi (6 kollu)
            val snowColor = Color(0xFF0284C7)
            for (i in 0..2) {
                val rad = (i * 60.0) * PI / 180.0
                val dx = (cos(rad) * badgeR * 0.66f).toFloat()
                val dy = (sin(rad) * badgeR * 0.66f).toFloat()
                drawLine(
                    color = snowColor,
                    start = Offset(emblemCenter.x - dx, emblemCenter.y - dy),
                    end = Offset(emblemCenter.x + dx, emblemCenter.y + dy),
                    strokeWidth = w * 0.025f,
                    cap = StrokeCap.Round
                )
            }
            drawCircle(color = Color(0xFF38BDF8), radius = w * 0.032f, center = emblemCenter)
        }
        1 -> {
            // Mini Yılbaşı Çam Ağacı
            val tree = Path().apply {
                moveTo(emblemCenter.x, emblemCenter.y - badgeR * 0.68f)
                lineTo(emblemCenter.x + badgeR * 0.54f, emblemCenter.y + badgeR * 0.36f)
                lineTo(emblemCenter.x - badgeR * 0.54f, emblemCenter.y + badgeR * 0.36f)
                close()
            }
            drawPath(tree, color = Color(0xFF15803D))
            drawRect(
                color = Color(0xFF78350F),
                topLeft = Offset(emblemCenter.x - w * 0.025f, emblemCenter.y + badgeR * 0.36f),
                size = Size(w * 0.05f, badgeR * 0.26f)
            )
            drawFivePointStar(
                center = Offset(emblemCenter.x, emblemCenter.y - badgeR * 0.64f),
                outerRadius = w * 0.042f,
                innerRadius = w * 0.02f,
                color = Color(0xFFF59E0B)
            )
            drawCircle(Color(0xFFEF4444), radius = w * 0.02f, center = Offset(emblemCenter.x - w * 0.03f, emblemCenter.y + w * 0.01f))
            drawCircle(Color(0xFFFACC15), radius = w * 0.02f, center = Offset(emblemCenter.x + w * 0.035f, emblemCenter.y + w * 0.03f))
        }
        2 -> {
            // Altın Yılbaşı Yıldızı
            drawFivePointStar(
                center = emblemCenter,
                outerRadius = badgeR * 0.68f,
                innerRadius = badgeR * 0.30f,
                color = Color(0xFFF59E0B)
            )
            drawCircle(Color(0xFFFEF08A), radius = w * 0.03f, center = emblemCenter)
        }
        else -> {
            // Kardan Adam Yüzü + Kırmızı Atkı
            drawCircle(Color(0xFF1E293B), radius = w * 0.022f, center = Offset(emblemCenter.x - w * 0.055f, emblemCenter.y - w * 0.04f))
            drawCircle(Color(0xFF1E293B), radius = w * 0.022f, center = Offset(emblemCenter.x + w * 0.055f, emblemCenter.y - w * 0.04f))
            // Havuç burun
            val nose = Path().apply {
                moveTo(emblemCenter.x, emblemCenter.y - w * 0.01f)
                lineTo(emblemCenter.x + w * 0.095f, emblemCenter.y + w * 0.015f)
                lineTo(emblemCenter.x, emblemCenter.y + w * 0.038f)
                close()
            }
            drawPath(nose, color = Color(0xFFF97316))
            // Kırmızı atkı şeridi
            drawRoundRect(
                color = Color(0xFFDC2626),
                topLeft = Offset(emblemCenter.x - badgeR * 0.68f, emblemCenter.y + badgeR * 0.36f),
                size = Size(badgeR * 1.36f, w * 0.045f),
                cornerRadius = CornerRadius(w * 0.02f, w * 0.02f)
            )
        }
    }
}

// =============================================================================
// 4. OKULA HOŞ GELDİN — Okul Çantası, Kalemlik, Hikaye Kitabı, Boya Paleti
// =============================================================================

private fun DrawScope.drawOkulAcilisSurprise(boxIndex: Int) {
    val w = size.width
    val h = size.height
    drawOval(
        color = Color.Black.copy(alpha = 0.22f),
        topLeft = Offset(w * 0.16f, h * 0.86f),
        size = Size(w * 0.68f, h * 0.09f)
    )

    when (boxIndex % 4) {
        0 -> {
            // Okul Çantası
            drawArc(
                color = Color(0xFF1D4ED8),
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(w * 0.36f, h * 0.10f),
                size = Size(w * 0.28f, h * 0.22f),
                style = Stroke(width = w * 0.055f, cap = StrokeCap.Round)
            )
            drawRoundRect(
                color = Color(0xFF2563EB),
                topLeft = Offset(w * 0.18f, h * 0.22f),
                size = Size(w * 0.64f, h * 0.66f),
                cornerRadius = CornerRadius(w * 0.20f, w * 0.20f)
            )
            // Üst kapak
            drawRoundRect(
                color = Color(0xFF1D4ED8),
                topLeft = Offset(w * 0.20f, h * 0.24f),
                size = Size(w * 0.60f, h * 0.28f),
                cornerRadius = CornerRadius(w * 0.16f, w * 0.16f)
            )
            // Ön cep
            drawRoundRect(
                color = Color(0xFFFACC15),
                topLeft = Offset(w * 0.26f, h * 0.56f),
                size = Size(w * 0.48f, h * 0.24f),
                cornerRadius = CornerRadius(w * 0.09f, w * 0.09f)
            )
            drawLine(
                color = Color(0xFFB45309),
                start = Offset(w * 0.32f, h * 0.62f),
                end = Offset(w * 0.68f, h * 0.62f),
                strokeWidth = w * 0.025f,
                cap = StrokeCap.Round
            )
            drawFivePointStar(Offset(w * 0.50f, h * 0.38f), w * 0.10f, w * 0.045f, Color(0xFFFEF08A))
        }
        1 -> {
            // Renkli Kalemlik
            // Arkada duran renkli kalemler & cetvel
            drawRoundRect(
                color = Color(0xFFFACC15),
                topLeft = Offset(w * 0.22f, h * 0.14f),
                size = Size(w * 0.13f, h * 0.42f),
                cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
            )
            fun drawPencil(px: Float, topY: Float, bodyCol: Color) {
                drawRect(color = bodyCol, topLeft = Offset(px, topY + h * 0.10f), size = Size(w * 0.10f, h * 0.35f))
                val tip = Path().apply {
                    moveTo(px, topY + h * 0.10f)
                    lineTo(px + w * 0.05f, topY)
                    lineTo(px + w * 0.10f, topY + h * 0.10f)
                    close()
                }
                drawPath(tip, color = Color(0xFFFDE68A))
                drawCircle(Color(0xFF1E293B), radius = w * 0.018f, center = Offset(px + w * 0.05f, topY + h * 0.02f))
            }
            drawPencil(w * 0.39f, h * 0.10f, Color(0xFFEF4444))
            drawPencil(w * 0.53f, h * 0.14f, Color(0xFF10B981))
            drawPencil(w * 0.66f, h * 0.18f, Color(0xFF8B5CF6))
            // Kalemlik gövdesi
            drawRoundRect(
                color = Color(0xFF0EA5E9),
                topLeft = Offset(w * 0.18f, h * 0.44f),
                size = Size(w * 0.64f, h * 0.44f),
                cornerRadius = CornerRadius(w * 0.10f, w * 0.10f)
            )
            drawRect(color = Color(0xFFFEF08A), topLeft = Offset(w * 0.18f, h * 0.54f), size = Size(w * 0.64f, h * 0.07f))
            drawFivePointStar(Offset(w * 0.50f, h * 0.72f), w * 0.085f, w * 0.038f, Color.White)
        }
        2 -> {
            // Hikaye Kitabı
            drawRoundRect(
                color = Color(0xFF059669),
                topLeft = Offset(w * 0.20f, h * 0.14f),
                size = Size(w * 0.62f, h * 0.74f),
                cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
            )
            // Cilt sırtı
            drawRoundRect(
                color = Color(0xFF065F46),
                topLeft = Offset(w * 0.20f, h * 0.14f),
                size = Size(w * 0.13f, h * 0.74f),
                cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
            )
            // Alt sayfa kenarı
            drawRoundRect(
                color = Color(0xFFFEF9C3),
                topLeft = Offset(w * 0.26f, h * 0.80f),
                size = Size(w * 0.52f, h * 0.06f),
                cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
            )
            // Altın ayraç kurdelesi
            val ribbon = Path().apply {
                moveTo(w * 0.64f, h * 0.84f)
                lineTo(w * 0.64f, h * 0.96f)
                lineTo(w * 0.69f, h * 0.91f)
                lineTo(w * 0.74f, h * 0.96f)
                lineTo(w * 0.74f, h * 0.84f)
                close()
            }
            drawPath(ribbon, color = Color(0xFFEF4444))
            // Kapak süs çerçevesi ve yıldız
            drawRoundRect(
                color = Color(0xFFFDE047),
                topLeft = Offset(w * 0.38f, h * 0.22f),
                size = Size(w * 0.38f, h * 0.50f),
                cornerRadius = CornerRadius(w * 0.05f, w * 0.05f),
                style = Stroke(width = w * 0.025f)
            )
            drawFivePointStar(Offset(w * 0.57f, h * 0.45f), w * 0.12f, w * 0.055f, Color(0xFFFACC15))
        }
        else -> {
            // Boya Paleti + Fırça
            drawOval(
                color = Color(0xFFFDE68A),
                topLeft = Offset(w * 0.10f, h * 0.22f),
                size = Size(w * 0.78f, h * 0.62f)
            )
            drawOval(
                color = Color(0xFFD97706),
                topLeft = Offset(w * 0.10f, h * 0.22f),
                size = Size(w * 0.78f, h * 0.62f),
                style = Stroke(width = w * 0.025f)
            )
            // Başparmak deliği
            drawCircle(color = Color(0xFF1E3A8A), radius = w * 0.085f, center = Offset(w * 0.68f, h * 0.64f))
            // Renkli boya damlaları
            drawCircle(Color(0xFFEF4444), radius = w * 0.075f, center = Offset(w * 0.28f, h * 0.44f))
            drawCircle(Color(0xFFF59E0B), radius = w * 0.075f, center = Offset(w * 0.44f, h * 0.34f))
            drawCircle(Color(0xFF10B981), radius = w * 0.075f, center = Offset(w * 0.64f, h * 0.38f))
            drawCircle(Color(0xFF3B82F6), radius = w * 0.075f, center = Offset(w * 0.30f, h * 0.64f))
            drawCircle(Color(0xFFEC4899), radius = w * 0.075f, center = Offset(w * 0.47f, h * 0.72f))
            // Çapraz fırça
            drawLine(
                color = Color(0xFF92400E),
                start = Offset(w * 0.54f, h * 0.56f),
                end = Offset(w * 0.88f, h * 0.18f),
                strokeWidth = w * 0.055f,
                cap = StrokeCap.Round
            )
            drawCircle(Color(0xFFEC4899), radius = w * 0.06f, center = Offset(w * 0.52f, h * 0.58f))
        }
    }
}

// =============================================================================
// 5. KARNE & TATİL — Başarı Belgesi, Dondurma, Yaz Güneşi, Tatil Bavulu
// =============================================================================

private fun DrawScope.drawKarneKapanisSurprise(boxIndex: Int) {
    val w = size.width
    val h = size.height
    drawOval(
        color = Color.Black.copy(alpha = 0.22f),
        topLeft = Offset(w * 0.16f, h * 0.86f),
        size = Size(w * 0.68f, h * 0.09f)
    )

    when (boxIndex % 4) {
        0 -> {
            // Başarı Belgesi / Karne Rulosu & Altın Madalya
            drawRoundRect(
                color = Color(0xFFFFFBEB),
                topLeft = Offset(w * 0.16f, h * 0.18f),
                size = Size(w * 0.68f, h * 0.66f),
                cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
            )
            drawRoundRect(
                color = Color(0xFFF59E0B),
                topLeft = Offset(w * 0.21f, h * 0.23f),
                size = Size(w * 0.58f, h * 0.56f),
                cornerRadius = CornerRadius(w * 0.05f, w * 0.05f),
                style = Stroke(width = w * 0.024f)
            )
            // Belge satır çizgileri
            for (i in 0..2) {
                val ly = h * (0.33f + i * 0.09f)
                drawLine(
                    color = Color(0xFF94A3B8),
                    start = Offset(w * 0.30f, ly),
                    end = Offset(w * 0.70f, ly),
                    strokeWidth = w * 0.025f,
                    cap = StrokeCap.Round
                )
            }
            // Kırmızı kurdele & altın yıldız mühür
            val tail1 = Path().apply {
                moveTo(w * 0.44f, h * 0.66f)
                lineTo(w * 0.36f, h * 0.90f)
                lineTo(w * 0.48f, h * 0.84f)
                close()
            }
            val tail2 = Path().apply {
                moveTo(w * 0.56f, h * 0.66f)
                lineTo(w * 0.64f, h * 0.90f)
                lineTo(w * 0.52f, h * 0.84f)
                close()
            }
            drawPath(tail1, color = Color(0xFFDC2626))
            drawPath(tail2, color = Color(0xFFDC2626))
            drawCircle(Color(0xFFF59E0B), radius = w * 0.13f, center = Offset(w * 0.50f, h * 0.66f))
            drawFivePointStar(Offset(w * 0.50f, h * 0.66f), w * 0.085f, w * 0.038f, Color(0xFFFEF08A))
        }
        1 -> {
            // 3 Toplu Dondurma Külahı
            val cone = Path().apply {
                moveTo(w * 0.30f, h * 0.48f)
                lineTo(w * 0.70f, h * 0.48f)
                lineTo(w * 0.50f, h * 0.90f)
                close()
            }
            drawPath(cone, color = Color(0xFFD97706))
            drawLine(Color(0xFFB45309), Offset(w * 0.36f, h * 0.54f), Offset(w * 0.58f, h * 0.74f), strokeWidth = w * 0.018f)
            drawLine(Color(0xFFB45309), Offset(w * 0.64f, h * 0.54f), Offset(w * 0.42f, h * 0.74f), strokeWidth = w * 0.018f)
            // 3 Dondurma topu (fıstık, çilek, vanilya)
            drawCircle(Color(0xFF4ADE80), radius = w * 0.16f, center = Offset(w * 0.37f, h * 0.44f))
            drawCircle(Color(0xFFFB7185), radius = w * 0.16f, center = Offset(w * 0.63f, h * 0.44f))
            drawCircle(Color(0xFFFEF3C7), radius = w * 0.17f, center = Offset(w * 0.50f, h * 0.29f))
            // Kiraz
            drawCircle(Color(0xFFDC2626), radius = w * 0.055f, center = Offset(w * 0.50f, h * 0.13f))
            // Renkli şekerlemeler
            drawCircle(Color(0xFFEC4899), radius = w * 0.02f, center = Offset(w * 0.44f, h * 0.27f))
            drawCircle(Color(0xFF0EA5E9), radius = w * 0.02f, center = Offset(w * 0.56f, h * 0.29f))
            drawCircle(Color(0xFFF59E0B), radius = w * 0.02f, center = Offset(w * 0.50f, h * 0.34f))
        }
        2 -> {
            // Yaz Güneşi & Deniz Dalgaları
            val sunCenter = Offset(w * 0.50f, h * 0.40f)
            for (i in 0..7) {
                val rad = (i * 45.0) * PI / 180.0
                drawLine(
                    color = Color(0xFFFDE047),
                    start = Offset(sunCenter.x + (cos(rad) * w * 0.22f).toFloat(), sunCenter.y + (sin(rad) * w * 0.22f).toFloat()),
                    end = Offset(sunCenter.x + (cos(rad) * w * 0.33f).toFloat(), sunCenter.y + (sin(rad) * w * 0.33f).toFloat()),
                    strokeWidth = w * 0.042f,
                    cap = StrokeCap.Round
                )
            }
            drawCircle(Color(0xFFFACC15), radius = w * 0.20f, center = sunCenter)
            drawCircle(Color(0xFFFEF08A), radius = w * 0.14f, center = sunCenter)
            // Turkuaz dalgalar
            drawRoundRect(
                color = Color(0xFF0284C7),
                topLeft = Offset(w * 0.10f, h * 0.62f),
                size = Size(w * 0.80f, h * 0.24f),
                cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
            )
            val wave = Path().apply {
                moveTo(w * 0.14f, h * 0.72f)
                quadraticTo(w * 0.32f, h * 0.64f, w * 0.50f, h * 0.72f)
                quadraticTo(w * 0.68f, h * 0.80f, w * 0.86f, h * 0.72f)
            }
            drawPath(wave, color = Color(0xFF7DD3FC), style = Stroke(width = w * 0.04f, cap = StrokeCap.Round))
        }
        else -> {
            // Tatil Bavulu
            drawRoundRect(
                color = Color(0xFFE2E8F0),
                topLeft = Offset(w * 0.36f, h * 0.12f),
                size = Size(w * 0.28f, h * 0.16f),
                cornerRadius = CornerRadius(w * 0.05f, w * 0.05f),
                style = Stroke(width = w * 0.045f)
            )
            drawRoundRect(
                color = Color(0xFFF97316),
                topLeft = Offset(w * 0.14f, h * 0.26f),
                size = Size(w * 0.72f, h * 0.58f),
                cornerRadius = CornerRadius(w * 0.11f, w * 0.11f)
            )
            // Bavul kayışları
            drawRect(color = Color(0xFFFEF08A), topLeft = Offset(w * 0.28f, h * 0.26f), size = Size(w * 0.08f, h * 0.58f))
            drawRect(color = Color(0xFFFEF08A), topLeft = Offset(w * 0.64f, h * 0.26f), size = Size(w * 0.08f, h * 0.58f))
            // Tatil çıkartmaları
            drawCircle(Color(0xFF0EA5E9), radius = w * 0.08f, center = Offset(w * 0.50f, h * 0.48f))
            drawFivePointStar(Offset(w * 0.50f, h * 0.48f), w * 0.055f, w * 0.025f, Color.White)
            drawCircle(Color(0xFF10B981), radius = w * 0.06f, center = Offset(w * 0.50f, h * 0.68f))
        }
    }
}

// =============================================================================
// 6. ÖZEL GÜN — Çiçek Buketi, Sevgi Kalbi, Teşekkür Zarfı, Hatıra Kupası
// =============================================================================

private fun DrawScope.drawOzelGunSurprise(boxIndex: Int) {
    val w = size.width
    val h = size.height
    drawOval(
        color = Color.Black.copy(alpha = 0.22f),
        topLeft = Offset(w * 0.18f, h * 0.86f),
        size = Size(w * 0.64f, h * 0.09f)
    )

    when (boxIndex % 4) {
        0 -> {
            // Çiçek Buketi
            val wrap = Path().apply {
                moveTo(w * 0.24f, h * 0.46f)
                lineTo(w * 0.76f, h * 0.46f)
                lineTo(w * 0.50f, h * 0.90f)
                close()
            }
            drawPath(wrap, color = Color(0xFFFDE68A))
            drawPath(wrap, color = Color(0xFFF59E0B), style = Stroke(width = w * 0.02f))
            // Yeşil yapraklar
            drawOval(Color(0xFF16A34A), topLeft = Offset(w * 0.16f, h * 0.34f), size = Size(w * 0.22f, h * 0.16f))
            drawOval(Color(0xFF16A34A), topLeft = Offset(w * 0.62f, h * 0.34f), size = Size(w * 0.22f, h * 0.16f))
            // 4 Renkli Çiçek
            fun drawFlower(cx: Float, cy: Float, petalCol: Color) {
                val r = w * 0.065f
                for (i in 0..4) {
                    val rad = (i * 72.0) * PI / 180.0
                    drawCircle(
                        color = petalCol,
                        radius = r,
                        center = Offset(cx + (cos(rad) * r * 0.9f).toFloat(), cy + (sin(rad) * r * 0.9f).toFloat())
                    )
                }
                drawCircle(Color(0xFFFEF08A), radius = r * 0.65f, center = Offset(cx, cy))
            }
            drawFlower(w * 0.34f, h * 0.34f, Color(0xFFEC4899))
            drawFlower(w * 0.66f, h * 0.34f, Color(0xFF8B5CF6))
            drawFlower(w * 0.50f, h * 0.22f, Color(0xFFEF4444))
            drawFlower(w * 0.50f, h * 0.42f, Color(0xFFFB7185))
            // Buket fiyongu
            drawRibbonBow(w * 0.50f, h * 0.66f, w * 0.28f, h * 0.10f, Color(0xFFDB2777))
        }
        1 -> {
            // Sevgi Kalbi Kutusu
            val heart = Path().apply {
                moveTo(w * 0.50f, h * 0.84f)
                cubicTo(w * 0.10f, h * 0.58f, w * 0.08f, h * 0.22f, w * 0.32f, h * 0.20f)
                cubicTo(w * 0.44f, h * 0.19f, w * 0.50f, h * 0.30f, w * 0.50f, h * 0.33f)
                cubicTo(w * 0.50f, h * 0.30f, w * 0.56f, h * 0.19f, w * 0.68f, h * 0.20f)
                cubicTo(w * 0.92f, h * 0.22f, w * 0.90f, h * 0.58f, w * 0.50f, h * 0.84f)
                close()
            }
            drawPath(heart, color = Color(0xFFE11D48))
            drawPath(heart, color = Color(0xFFFBCFE8), style = Stroke(width = w * 0.028f))
            // Üstten kurdele şeridi & fiyonk
            drawLine(
                color = Color(0xFFFDE047),
                start = Offset(w * 0.24f, h * 0.46f),
                end = Offset(w * 0.76f, h * 0.46f),
                strokeWidth = w * 0.075f
            )
            drawRibbonBow(w * 0.50f, h * 0.45f, w * 0.32f, h * 0.12f, Color(0xFFFACC15))
            drawSparkle(Offset(w * 0.80f, h * 0.20f), w * 0.055f, Color(0xFFFEF08A))
        }
        2 -> {
            // Altın Mühürlü Teşekkür Zarfı
            drawRoundRect(
                color = Color(0xFFFFFBEB),
                topLeft = Offset(w * 0.12f, h * 0.28f),
                size = Size(w * 0.76f, h * 0.54f),
                cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
            )
            val flap = Path().apply {
                moveTo(w * 0.14f, h * 0.30f)
                lineTo(w * 0.50f, h * 0.60f)
                lineTo(w * 0.86f, h * 0.30f)
            }
            drawPath(flap, color = Color(0xFFFDE68A), style = Stroke(width = w * 0.032f, join = StrokeJoin.Round))
            // Kırmızı & altın balmumu yıldız mühür
            drawCircle(Color(0xFFDC2626), radius = w * 0.12f, center = Offset(w * 0.50f, h * 0.57f))
            drawFivePointStar(Offset(w * 0.50f, h * 0.57f), w * 0.075f, w * 0.035f, Color(0xFFFEF08A))
            drawSparkle(Offset(w * 0.20f, h * 0.18f), w * 0.05f, Color(0xFFFBCFE8))
            drawSparkle(Offset(w * 0.80f, h * 0.18f), w * 0.05f, Color(0xFFFEF08A))
        }
        else -> {
            // Hatıra Kupası
            // Kulp
            drawArc(
                color = Color(0xFFA78BFA),
                startAngle = -90f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(w * 0.60f, h * 0.44f),
                size = Size(w * 0.26f, h * 0.28f),
                style = Stroke(width = w * 0.065f, cap = StrokeCap.Round)
            )
            // Kupa gövdesi
            drawRoundRect(
                color = Color(0xFF7C3AED),
                topLeft = Offset(w * 0.18f, h * 0.36f),
                size = Size(w * 0.54f, h * 0.50f),
                cornerRadius = CornerRadius(w * 0.10f, w * 0.10f)
            )
            drawOval(color = Color(0xFFDDD6FE), topLeft = Offset(w * 0.18f, h * 0.32f), size = Size(w * 0.54f, h * 0.11f))
            drawFivePointStar(Offset(w * 0.45f, h * 0.61f), w * 0.12f, w * 0.055f, Color(0xFFFDE047))
            // Buhar kıvrımları
            drawSparkle(Offset(w * 0.36f, h * 0.20f), w * 0.05f, Color(0xFFF9A8D4))
            drawSparkle(Offset(w * 0.54f, h * 0.16f), w * 0.055f, Color(0xFFFEF08A))
        }
    }
}

// =============================================================================
// 7. STANDART — Yıldız Kutusu, Hazine Sandığı, Uçan Balonlar, Konfeti Kutusu
// =============================================================================

private fun DrawScope.drawStandartSurprise(
    boxIndex: Int,
    boxColor: Color,
    ribbonColor: Color
) {
    val w = size.width
    val h = size.height
    when (boxIndex % 4) {
        0 -> {
            drawClassicGiftBoxBase(boxColor = boxColor, ribbonColor = ribbonColor)
            drawCircle(Color.White.copy(alpha = 0.94f), radius = w * 0.16f, center = Offset(w * 0.50f, h * 0.62f))
            drawFivePointStar(Offset(w * 0.50f, h * 0.62f), w * 0.115f, w * 0.05f, Color(0xFFF59E0B))
        }
        1 -> {
            // Hazine Sandığı
            drawOval(
                color = Color.Black.copy(alpha = 0.24f),
                topLeft = Offset(w * 0.12f, h * 0.85f),
                size = Size(w * 0.76f, h * 0.10f)
            )
            // Üst kapak
            drawArc(
                color = Color(0xFFB45309),
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(w * 0.12f, h * 0.20f),
                size = Size(w * 0.76f, h * 0.44f)
            )
            // Altın ışıltı şeridi (aralık)
            drawRect(color = Color(0xFFFEF08A), topLeft = Offset(w * 0.14f, h * 0.40f), size = Size(w * 0.72f, h * 0.07f))
            // Alt sandık gövdesi
            drawRoundRect(
                color = Color(0xFF92400E),
                topLeft = Offset(w * 0.12f, h * 0.45f),
                size = Size(w * 0.76f, h * 0.42f),
                cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
            )
            // Altın çerçeveler & kilit
            drawRect(color = Color(0xFFF59E0B), topLeft = Offset(w * 0.26f, h * 0.45f), size = Size(w * 0.07f, h * 0.42f))
            drawRect(color = Color(0xFFF59E0B), topLeft = Offset(w * 0.67f, h * 0.45f), size = Size(w * 0.07f, h * 0.42f))
            drawRoundRect(
                color = Color(0xFFFACC15),
                topLeft = Offset(w * 0.42f, h * 0.41f),
                size = Size(w * 0.16f, h * 0.18f),
                cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
            )
            drawSparkle(Offset(w * 0.50f, h * 0.16f), w * 0.065f, Color(0xFFFEF08A))
            drawSparkle(Offset(w * 0.24f, h * 0.22f), w * 0.045f, Color(0xFFFEF08A))
        }
        2 -> {
            // Uçan Renkli Balonlar
            val balloons = listOf(
                Triple(Offset(w * 0.30f, h * 0.36f), Color(0xFFEF4444), w * 0.17f),
                Triple(Offset(w * 0.70f, h * 0.36f), Color(0xFF10B981), w * 0.17f),
                Triple(Offset(w * 0.50f, h * 0.26f), Color(0xFFF59E0B), w * 0.19f),
                Triple(Offset(w * 0.50f, h * 0.46f), Color(0xFF8B5CF6), w * 0.16f)
            )
            // İpler
            balloons.forEach { (c, _, r) ->
                drawLine(
                    color = Color.White.copy(alpha = 0.75f),
                    start = Offset(c.x, c.y + r),
                    end = Offset(w * 0.50f, h * 0.88f),
                    strokeWidth = w * 0.018f
                )
            }
            balloons.forEach { (c, col, r) ->
                drawOval(color = col, topLeft = Offset(c.x - r, c.y - r * 1.15f), size = Size(r * 2f, r * 2.25f))
                drawCircle(Color.White.copy(alpha = 0.45f), radius = r * 0.26f, center = Offset(c.x - r * 0.34f, c.y - r * 0.42f))
            }
            drawRibbonBow(w * 0.50f, h * 0.84f, w * 0.22f, h * 0.08f, Color(0xFFFACC15))
        }
        else -> {
            // Konfeti Kutusu
            drawClassicGiftBoxBase(boxColor = boxColor, ribbonColor = ribbonColor)
            drawSparkle(Offset(w * 0.22f, h * 0.14f), w * 0.055f, Color(0xFFFACC15))
            drawSparkle(Offset(w * 0.78f, h * 0.14f), w * 0.055f, Color(0xFFF472B6))
            drawCircle(Color(0xFF38BDF8), radius = w * 0.032f, center = Offset(w * 0.28f, h * 0.54f))
            drawCircle(Color(0xFFFACC15), radius = w * 0.032f, center = Offset(w * 0.72f, h * 0.54f))
            drawCircle(Color(0xFF4ADE80), radius = w * 0.032f, center = Offset(w * 0.28f, h * 0.76f))
            drawCircle(Color(0xFFF472B6), radius = w * 0.032f, center = Offset(w * 0.72f, h * 0.76f))
        }
    }
}

// =============================================================================
// Ortak Çizim Yardımcıları
// =============================================================================

private fun DrawScope.drawClassicGiftBoxBase(
    boxColor: Color,
    ribbonColor: Color
) {
    val w = size.width
    val h = size.height
    val bodyTop = h * 0.35f
    val bodyH = h * 0.56f
    val bodyLeft = w * 0.12f
    val bodyW = w * 0.76f

    drawOval(
        color = Color.Black.copy(alpha = 0.24f),
        topLeft = Offset(w * 0.14f, h * 0.88f),
        size = Size(w * 0.72f, h * 0.09f)
    )
    drawRoundRect(
        color = boxColor,
        topLeft = Offset(bodyLeft, bodyTop),
        size = Size(bodyW, bodyH),
        cornerRadius = CornerRadius(w * 0.11f, w * 0.11f)
    )
    // Kurdele
    drawRect(color = ribbonColor, topLeft = Offset(w * 0.43f, bodyTop), size = Size(w * 0.14f, bodyH))
    drawRect(color = ribbonColor.copy(alpha = 0.90f), topLeft = Offset(bodyLeft, bodyTop + bodyH * 0.42f), size = Size(bodyW, h * 0.10f))
    // Kapak
    val lidTop = h * 0.21f
    val lidH = h * 0.16f
    drawRoundRect(
        color = boxColor.copy(alpha = 0.95f),
        topLeft = Offset(w * 0.07f, lidTop),
        size = Size(w * 0.86f, lidH),
        cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
    )
    drawRect(color = ribbonColor, topLeft = Offset(w * 0.43f, lidTop), size = Size(w * 0.14f, lidH))
    drawRibbonBow(w * 0.50f, lidTop + h * 0.01f, w * 0.42f, h * 0.14f, ribbonColor)
}

private fun DrawScope.drawRibbonBow(
    centerX: Float,
    baseY: Float,
    bowWidth: Float,
    bowHeight: Float,
    color: Color
) {
    val loopW = bowWidth * 0.48f
    drawOval(
        color = color,
        topLeft = Offset(centerX - loopW - bowWidth * 0.02f, baseY - bowHeight),
        size = Size(loopW, bowHeight),
        style = Stroke(width = size.width * 0.055f)
    )
    drawOval(
        color = color,
        topLeft = Offset(centerX + bowWidth * 0.02f, baseY - bowHeight),
        size = Size(loopW, bowHeight),
        style = Stroke(width = size.width * 0.055f)
    )
    drawCircle(
        color = color,
        radius = size.width * 0.065f,
        center = Offset(centerX, baseY - bowHeight * 0.22f)
    )
}

private fun DrawScope.drawFivePointStar(
    center: Offset,
    outerRadius: Float,
    innerRadius: Float,
    color: Color,
    rotationDeg: Float = -90f
) {
    val path = Path()
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) outerRadius else innerRadius
        val angleRad = (rotationDeg + i * 36.0) * PI / 180.0
        val x = center.x + (cos(angleRad) * r).toFloat()
        val y = center.y + (sin(angleRad) * r).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color = color)
}

private fun DrawScope.drawSparkle(
    center: Offset,
    radius: Float,
    color: Color
) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticTo(center.x, center.y, center.x + radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y + radius)
        quadraticTo(center.x, center.y, center.x - radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y - radius)
        close()
    }
    drawPath(path, color = color)
}
