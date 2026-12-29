package com.example.ui.components

import androidx.compose.ui.graphics.Color
import com.example.domain.model.WeatherCategory

/**
 * Authentic Apple Weather inspired living sky palettes.
 * Full-bleed luminous skies with crisp translucent tinted modules and pure white text.
 */
data class AtmosphericPalette(
    val skyTop: Color,
    val skyMiddle: Color,
    val skyBottom: Color,
    val horizonGlow: Color,
    val glassTintTop: Color,
    val glassTintBottom: Color,
    val glassEdgeTop: Color,
    val accent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val isLightSurface: Boolean = false,
    val canvasBg: Color = Color(0xFF144B8A),
    val cardBg: Color = Color(0x380E2D54),
    val cardBgAlt: Color = Color(0x28FFFFFF),
    val divider: Color = Color(0x28FFFFFF),
    val track: Color = Color(0x3008182E),
    val posterBg: Color = Color(0xFF1F6EBE),
    val posterAccent: Color = Color(0xFFFFD65A),
    val onPoster: Color = Color(0xFFFFFFFF),
    val onPosterMuted: Color = Color(0xE0FFFFFF),
    val onAccent: Color = Color(0xFF0A1D36),
    val inkPrimary: Color = Color(0xFFFFFFFF)
)

object AtmospherePalettes {
    fun resolve(category: WeatherCategory, isDay: Boolean, temperatureC: Double = 22.0): AtmosphericPalette {
        return when {
            !isDay && category == WeatherCategory.THUNDERSTORM -> skyPalette(
                skyTop = Color(0xFF0A101E),
                skyMiddle = Color(0xFF141E33),
                skyBottom = Color(0xFF23324D),
                horizonGlow = Color(0xFF3E5980),
                cardBg = Color(0x4710192B),
                accent = Color(0xFF7EC8FF),
                onAccent = Color(0xFF091220)
            )
            !isDay -> skyPalette(
                skyTop = Color(0xFF0A1633),
                skyMiddle = Color(0xFF142850),
                skyBottom = Color(0xFF264270),
                horizonGlow = Color(0xFF42679E),
                cardBg = Color(0x440D1E40),
                accent = Color(0xFF7EC8FF),
                onAccent = Color(0xFF0A1833)
            )
            category == WeatherCategory.THUNDERSTORM -> skyPalette(
                skyTop = Color(0xFF1C2736),
                skyMiddle = Color(0xFF2E3D50),
                skyBottom = Color(0xFF485A6F),
                horizonGlow = Color(0xFF6A7E96),
                cardBg = Color(0x42182332),
                accent = Color(0xFF7FD0FF),
                onAccent = Color(0xFF121C29)
            )
            category in setOf(WeatherCategory.RAIN, WeatherCategory.HEAVY_RAIN, WeatherCategory.DRIZZLE) -> skyPalette(
                skyTop = Color(0xFF243A52),
                skyMiddle = Color(0xFF36526E),
                skyBottom = Color(0xFF52708B),
                horizonGlow = Color(0xFF7999B3),
                cardBg = Color(0x3B1A2F46),
                accent = Color(0xFF83D4FF),
                onAccent = Color(0xFF142638)
            )
            category == WeatherCategory.FOG -> skyPalette(
                skyTop = Color(0xFF4E5E6B),
                skyMiddle = Color(0xFF657684),
                skyBottom = Color(0xFF8596A3),
                horizonGlow = Color(0xFFB3C1CC),
                cardBg = Color(0x3B303E4A),
                accent = Color(0xFFE6F2FA),
                onAccent = Color(0xFF263440)
            )
            category == WeatherCategory.CLOUDY -> skyPalette(
                skyTop = Color(0xFF364D64),
                skyMiddle = Color(0xFF4F6882),
                skyBottom = Color(0xFF708BA6),
                horizonGlow = Color(0xFF9EB6CC),
                cardBg = Color(0x3822364C),
                accent = Color(0xFF8FD4FF),
                onAccent = Color(0xFF1B2C3E)
            )
            category == WeatherCategory.SNOW -> skyPalette(
                skyTop = Color(0xFF3D5975),
                skyMiddle = Color(0xFF597896),
                skyBottom = Color(0xFF82A1BD),
                horizonGlow = Color(0xFFC2D7E8),
                cardBg = Color(0x38264059),
                accent = Color(0xFFEAF6FF),
                onAccent = Color(0xFF1F354B)
            )
            temperatureC >= 30.0 -> skyPalette(
                skyTop = Color(0xFF2C6EB8),
                skyMiddle = Color(0xFF5593C9),
                skyBottom = Color(0xFF9BBCD4),
                horizonGlow = Color(0xFFFFD8A3),
                cardBg = Color(0x361A4D85),
                accent = Color(0xFFFFD666),
                onAccent = Color(0xFF1C3A5E)
            )
            else -> skyPalette(
                skyTop = Color(0xFF1A6AC2),
                skyMiddle = Color(0xFF3488DA),
                skyBottom = Color(0xFF69B1EB),
                horizonGlow = Color(0xFFAAD8FA),
                cardBg = Color(0x34124A8C),
                accent = Color(0xFF8CD5FF),
                onAccent = Color(0xFF0D3361)
            )
        }
    }

    private fun skyPalette(
        skyTop: Color,
        skyMiddle: Color,
        skyBottom: Color,
        horizonGlow: Color,
        cardBg: Color,
        accent: Color,
        onAccent: Color
    ) = AtmosphericPalette(
        skyTop = skyTop,
        skyMiddle = skyMiddle,
        skyBottom = skyBottom,
        horizonGlow = horizonGlow,
        glassTintTop = cardBg,
        glassTintBottom = cardBg.copy(alpha = (cardBg.alpha * 0.92f).coerceAtLeast(0.18f)),
        glassEdgeTop = Color(0x28FFFFFF),
        accent = accent,
        textPrimary = Color(0xFFFFFFFF),
        textSecondary = Color(0xE0FFFFFF),
        textMuted = Color(0xA6FFFFFF),
        isLightSurface = false,
        canvasBg = skyTop,
        cardBg = cardBg,
        cardBgAlt = Color(0x22FFFFFF),
        divider = Color(0x29FFFFFF),
        track = Color(0x36081A33),
        posterBg = skyMiddle,
        posterAccent = Color(0xFFFFD866),
        onPoster = Color(0xFFFFFFFF),
        onPosterMuted = Color(0xE0FFFFFF),
        onAccent = onAccent,
        inkPrimary = Color(0xFFFFFFFF)
    )
}
