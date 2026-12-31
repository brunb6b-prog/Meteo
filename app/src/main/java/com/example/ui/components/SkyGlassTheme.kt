package com.example.ui.components

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.domain.model.WeatherCategory

/**
 * Luminous frosted-sky design tokens crafted to sit gracefully over the live
 * painted AtmosphericBackground. Inspired by modern flagship Android weather apps
 * (One UI Weather / Pixel Weather): calm, breathable, alive, high contrast.
 */
@Immutable
data class SkyGlassTheme(
    val scrimMid: Color,
    val scrimBottom: Color,
    val cardFill: Color,
    val cardBorder: Color,
    val cardFillHighlight: Color,
    val hairline: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val accent: Color,
    val onAccent: Color,
    val rainTint: Color,
    val positiveTint: Color,
    val warnTint: Color,
    val alertTint: Color,
    val dockFill: Color,
    val dockActiveBg: Color,
    val dockActiveInk: Color
) {
    /** Adapts this sky glass palette into [AtmosphericPalette] for shared banners & charts. */
    fun toAtmosphericPalette(): AtmosphericPalette = AtmosphericPalette(
        skyTop = scrimBottom.copy(alpha = 0.72f),
        skyMiddle = scrimMid.copy(alpha = 0.65f),
        skyBottom = scrimBottom.copy(alpha = 0.84f),
        horizonGlow = accent.copy(alpha = 0.25f),
        glassTintTop = cardFill,
        glassTintBottom = cardFill.copy(alpha = (cardFill.alpha * 0.82f).coerceAtLeast(0.10f)),
        glassEdgeTop = cardBorder,
        accent = accent,
        textPrimary = inkPrimary,
        textSecondary = inkSecondary,
        textMuted = inkMuted,
        isLightSurface = false,
        canvasBg = scrimBottom,
        cardBg = cardFill,
        cardBgAlt = cardFillHighlight,
        divider = hairline,
        track = inkPrimary.copy(alpha = 0.16f),
        posterBg = scrimMid,
        posterAccent = accent,
        onPoster = inkPrimary,
        onPosterMuted = inkSecondary,
        onAccent = onAccent,
        inkPrimary = inkPrimary
    )
}

object SkyGlassThemes {

    fun resolve(category: WeatherCategory, isDay: Boolean): SkyGlassTheme {
        return when {
            category == WeatherCategory.THUNDERSTORM -> storm()
            !isDay -> night()
            category == WeatherCategory.HEAVY_RAIN ||
                category == WeatherCategory.RAIN ||
                category == WeatherCategory.DRIZZLE -> rain()
            category == WeatherCategory.CLOUDY ||
                category == WeatherCategory.FOG ||
                category == WeatherCategory.SNOW -> cloudy()
            else -> clearDay()
        }
    }

    private fun clearDay() = SkyGlassTheme(
        scrimMid = Color(0x5217497A),
        scrimBottom = Color(0xA6133B63),
        cardFill = Color(0x2AFFFFFF),
        cardBorder = Color(0x42FFFFFF),
        cardFillHighlight = Color(0x36FFFFFF),
        hairline = Color(0x24FFFFFF),
        inkPrimary = Color(0xFFFAFBFD),
        inkSecondary = Color(0xE8F1F6FC),
        inkMuted = Color(0xBFE4EEF8),
        accent = Color(0xFFD8E6F4),
        onAccent = Color(0xFF153A60),
        rainTint = Color(0xFFC4DFF2),
        positiveTint = Color(0xFFC4DDE0),
        warnTint = Color(0xFFDED7C8),
        alertTint = Color(0xFFD6AFAE),
        dockFill = Color(0xCC16416E),
        dockActiveBg = Color(0xFFF6F8FB),
        dockActiveInk = Color(0xFF153E69)
    )

    private fun cloudy() = SkyGlassTheme(
        scrimMid = Color(0x4F2A3E52),
        scrimBottom = Color(0x9E243547),
        cardFill = Color(0x29FFFFFF),
        cardBorder = Color(0x3DFFFFFF),
        cardFillHighlight = Color(0x34FFFFFF),
        hairline = Color(0x22FFFFFF),
        inkPrimary = Color(0xFFFAFBFD),
        inkSecondary = Color(0xE6EEF2F7),
        inkMuted = Color(0xBADFE7F0),
        accent = Color(0xFFDCE4EC),
        onAccent = Color(0xFF233344),
        rainTint = Color(0xFFC2D7E8),
        positiveTint = Color(0xFFC3D7DA),
        warnTint = Color(0xFFDAD3C6),
        alertTint = Color(0xFFD0A9A8),
        dockFill = Color(0xCC243647),
        dockActiveBg = Color(0xFFF6F8FA),
        dockActiveInk = Color(0xFF223344)
    )

    private fun rain() = SkyGlassTheme(
        scrimMid = Color(0x4A182D3B),
        scrimBottom = Color(0x9E142531),
        cardFill = Color(0x2C122633),
        cardBorder = Color(0x34FFFFFF),
        cardFillHighlight = Color(0x34FFFFFF),
        hairline = Color(0x22FFFFFF),
        inkPrimary = Color(0xFFF7FAFC),
        inkSecondary = Color(0xE2E5EEF2),
        inkMuted = Color(0xB8CFE0E8),
        accent = Color(0xFFBDD8E6),
        onAccent = Color(0xFF122736),
        rainTint = Color(0xFFB3D3E3),
        positiveTint = Color(0xFFB8D4D6),
        warnTint = Color(0xFFD4CFC2),
        alertTint = Color(0xFFCDA5A4),
        dockFill = Color(0xD4142733),
        dockActiveBg = Color(0xFFF4F8FA),
        dockActiveInk = Color(0xFF132836)
    )

    private fun night() = SkyGlassTheme(
        scrimMid = Color(0x420B1322),
        scrimBottom = Color(0x9409101E),
        cardFill = Color(0x36132033),
        cardBorder = Color(0x30D6E6FA),
        cardFillHighlight = Color(0x2BFFFFFF),
        hairline = Color(0x1ED6E6FA),
        inkPrimary = Color(0xFFF6F8FB),
        inkSecondary = Color(0xDEDBE5F0),
        inkMuted = Color(0xB0BACADE),
        accent = Color(0xFFC8DAEE),
        onAccent = Color(0xFF0E1929),
        rainTint = Color(0xFFB6CEE6),
        positiveTint = Color(0xFFBDD2D6),
        warnTint = Color(0xFFD6D0C4),
        alertTint = Color(0xFFCFA5A4),
        dockFill = Color(0xDC0E192B),
        dockActiveBg = Color(0xFFF2F5FA),
        dockActiveInk = Color(0xFF0E1A2C)
    )

    private fun storm() = SkyGlassTheme(
        scrimMid = Color(0x4A12161E),
        scrimBottom = Color(0x9C0F1218),
        cardFill = Color(0x3E181D26),
        cardBorder = Color(0x30E4E0D8),
        cardFillHighlight = Color(0x28FFFFFF),
        hairline = Color(0x20E4E0D8),
        inkPrimary = Color(0xFFF6F5F2),
        inkSecondary = Color(0xE0E0DFDB),
        inkMuted = Color(0xB5BEBCB6),
        accent = Color(0xFFD8D3C9),
        onAccent = Color(0xFF181C22),
        rainTint = Color(0xFFBACAD6),
        positiveTint = Color(0xFFBFCECE),
        warnTint = Color(0xFFD9D1C3),
        alertTint = Color(0xFFCFA6A2),
        dockFill = Color(0xDC141820),
        dockActiveBg = Color(0xFFF5F4F0),
        dockActiveInk = Color(0xFF181C22)
    )
}
