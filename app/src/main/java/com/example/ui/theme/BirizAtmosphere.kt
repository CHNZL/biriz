package com.example.ui.theme

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import java.util.Calendar

fun birizAtmosphericCanvasColors(isDarkTheme: Boolean): List<Color> = if (isDarkTheme) {
    listOf(
        Color(0xFF071022),
        Color(0xFF0B1730),
        Color(0xFF060C1A)
    )
} else {
    listOf(
        Color(0xFFF9F6EE),
        Color(0xFFF1F6FB),
        Color(0xFFEBF2F9)
    )
}

fun Modifier.birizAtmosphericBackground(isDarkTheme: Boolean): Modifier =
    this.drawBehind {
        drawRect(
            brush = Brush.verticalGradient(
                colors = birizAtmosphericCanvasColors(isDarkTheme)
            )
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    BirizTurquoise.copy(alpha = if (isDarkTheme) 0.16f else 0.12f),
                    Color.Transparent
                ),
                center = Offset(size.width * 0.90f, size.height * 0.08f),
                radius = size.width * 0.72f
            ),
            radius = size.width * 0.72f,
            center = Offset(size.width * 0.90f, size.height * 0.08f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    BirizAmber.copy(alpha = if (isDarkTheme) 0.09f else 0.09f),
                    Color.Transparent
                ),
                center = Offset(size.width * 0.06f, size.height * 0.42f),
                radius = size.width * 0.65f
            ),
            radius = size.width * 0.65f,
            center = Offset(size.width * 0.06f, size.height * 0.42f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF6366F1).copy(alpha = if (isDarkTheme) 0.12f else 0.08f),
                    Color.Transparent
                ),
                center = Offset(size.width * 0.88f, size.height * 0.86f),
                radius = size.width * 0.70f
            ),
            radius = size.width * 0.70f,
            center = Offset(size.width * 0.88f, size.height * 0.86f)
        )
    }

fun birizTintedCardBrush(
    accentColor: Color,
    isDarkTheme: Boolean,
    lightMix: Float = 0.10f,
    darkMix: Float = 0.24f
): Brush {
    return if (isDarkTheme) {
        val base = Color(0xFF101D38)
        Brush.linearGradient(
            colors = listOf(
                base,
                lerp(base, accentColor, darkMix * 0.65f),
                lerp(base, accentColor, darkMix)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.White,
                lerp(Color.White, accentColor, lightMix * 0.70f),
                lerp(Color.White, accentColor, lightMix * 1.45f)
            )
        )
    }
}

fun birizVibrantIconBrush(accentColor: Color, isDarkTheme: Boolean): Brush {
    val start = lerp(accentColor, Color.White, if (isDarkTheme) 0.10f else 0.14f)
    val end = lerp(accentColor, Color(0xFF0F172A), if (isDarkTheme) 0.22f else 0.16f)
    return Brush.linearGradient(listOf(start, accentColor, end))
}

data class BirizTimeGreeting(
    val emoji: String,
    val title: String
)

fun birizTimeGreeting(
    isTeacher: Boolean,
    hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
): BirizTimeGreeting {
    return when (hourOfDay) {
        in 5..11 -> BirizTimeGreeting(
            emoji = "☀️",
            title = if (isTeacher) "Günaydın, Öğretmenim" else "Günaydın!"
        )
        in 12..16 -> BirizTimeGreeting(
            emoji = "📚",
            title = if (isTeacher) "Verimli Dersler" else "Keyifli Bir Gün!"
        )
        in 17..21 -> BirizTimeGreeting(
            emoji = "🌤️",
            title = if (isTeacher) "İyi Akşamlar, Öğretmenim" else "İyi Akşamlar!"
        )
        else -> BirizTimeGreeting(
            emoji = "🌙",
            title = if (isTeacher) "İyi Geceler, Öğretmenim" else "İyi Geceler!"
        )
    }
}
