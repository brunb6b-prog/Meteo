package com.example.ui.components

import androidx.compose.ui.graphics.Color
import com.example.domain.model.LightPhase
import com.example.domain.model.WeatherCategory

/**
 * ATMOS signature living-sky palettes.
 * Mineral, calm, warm-ivory atmospheric tones responding to real light phases
 * (alvorada, pleno dia, hora dourada, crepúsculo, noite) without harsh digital saturation.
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
    val canvasBg: Color = Color(0xFF1E3A54),
    val cardBg: Color = Color(0x2E142230),
    val cardBgAlt: Color = Color(0x1EFAF7F2),
    val divider: Color = Color(0x24FAF7F2),
    val track: Color = Color(0x2E0B141F),
    val posterBg: Color = Color(0xFF2B4F72),
    val posterAccent: Color = Color(0xFFECC174),
    val onPoster: Color = Color(0xFFFAF7F2),
    val onPosterMuted: Color = Color(0xE0FAF7F2),
    val onAccent: Color = Color(0xFF121C29),
    val inkPrimary: Color = Color(0xFFFAF7F2)
)

object AtmospherePalettes {
    fun resolve(
        category: WeatherCategory,
        isDay: Boolean,
        temperatureC: Double = 22.0,
        lightPhase: LightPhase = if (isDay) LightPhase.DAY else LightPhase.NIGHT
    ): AtmosphericPalette {
        val isStorm = category == WeatherCategory.THUNDERSTORM
        val isWet = category == WeatherCategory.RAIN ||
            category == WeatherCategory.HEAVY_RAIN ||
            category == WeatherCategory.DRIZZLE

        return when {
            // Storms retain dramatic quiet graphite-indigo regardless of sun angle
            isStorm && !isDay -> skyPalette(
                skyTop = Color(0xFF10151F),
                skyMiddle = Color(0xFF1C2330),
                skyBottom = Color(0xFF2E3847),
                horizonGlow = Color(0xFF4A5666),
                cardBg = Color(0x3D121822),
                accent = Color(0xFFCAD5E0),
                onAccent = Color(0xFF10151F)
            )
            isStorm -> skyPalette(
                skyTop = Color(0xFF1E2630),
                skyMiddle = Color(0xFF303945),
                skyBottom = Color(0xFF4B5561),
                horizonGlow = Color(0xFF727C85),
                cardBg = Color(0x361A212B),
                accent = Color(0xFFE2CFC0),
                onAccent = Color(0xFF1B2129)
            )

            // Living twilight & warm-light phases
            lightPhase == LightPhase.DAWN && !isWet && category != WeatherCategory.FOG -> skyPalette(
                skyTop = Color(0xFF3C4D6B),
                skyMiddle = Color(0xFF6B6378),
                skyBottom = Color(0xFFC29284),
                horizonGlow = Color(0xFFEAB99C),
                cardBg = Color(0x302C2A3B),
                accent = Color(0xFFF2D2B1),
                onAccent = Color(0xFF2B2433)
            )
            lightPhase == LightPhase.GOLDEN_HOUR && !isWet && category != WeatherCategory.FOG -> skyPalette(
                skyTop = Color(0xFF2D4963),
                skyMiddle = Color(0xFF5C626E),
                skyBottom = Color(0xFFB5835F),
                horizonGlow = Color(0xFFE5B17D),
                cardBg = Color(0x32262C38),
                accent = Color(0xFFF3D29C),
                onAccent = Color(0xFF241E17)
            )
            lightPhase == LightPhase.DUSK -> skyPalette(
                skyTop = Color(0xFF1A2236),
                skyMiddle = Color(0xFF38344E),
                skyBottom = Color(0xFF6B4C5E),
                horizonGlow = Color(0xFFA6747E),
                cardBg = Color(0x381A1D2E),
                accent = Color(0xFFE2C7B5),
                onAccent = Color(0xFF1C1726)
            )

            // Quiet velvet night
            !isDay || lightPhase == LightPhase.NIGHT -> skyPalette(
                skyTop = Color(0xFF0F1724),
                skyMiddle = Color(0xFF1A283B),
                skyBottom = Color(0xFF2C4059),
                horizonGlow = Color(0xFF475F7A),
                cardBg = Color(0x3B111C2B),
                accent = Color(0xFFC7D6E4),
                onAccent = Color(0xFF0F1724)
            )

            // Rain / Drizzle — poetic blue-green slate wash
            isWet -> skyPalette(
                skyTop = Color(0xFF263640),
                skyMiddle = Color(0xFF3B4F5A),
                skyBottom = Color(0xFF576D77),
                horizonGlow = Color(0xFF83979E),
                cardBg = Color(0x341D2B33),
                accent = Color(0xFFBED2D9),
                onAccent = Color(0xFF1A272E)
            )

            // Warm limestone fog
            category == WeatherCategory.FOG -> skyPalette(
                skyTop = Color(0xFF505B61),
                skyMiddle = Color(0xFF697478),
                skyBottom = Color(0xFF8C9494),
                horizonGlow = Color(0xFFC7C9C4),
                cardBg = Color(0x34333C40),
                accent = Color(0xFFF0ECE4),
                onAccent = Color(0xFF2A3236)
            )

            // Calm pewter overcast
            category == WeatherCategory.CLOUDY -> skyPalette(
                skyTop = Color(0xFF3A4C5C),
                skyMiddle = Color(0xFF546878),
                skyBottom = Color(0xFF798B98),
                horizonGlow = Color(0xFFAAB8C2),
                cardBg = Color(0x32253340),
                accent = Color(0xFFE0E5E8),
                onAccent = Color(0xFF212D38)
            )

            // Quiet alpine snow
            category == WeatherCategory.SNOW -> skyPalette(
                skyTop = Color(0xFF435769),
                skyMiddle = Color(0xFF627687),
                skyBottom = Color(0xFF8FA1AD),
                horizonGlow = Color(0xFFD1DADF),
                cardBg = Color(0x322B3B4A),
                accent = Color(0xFFF4F1EB),
                onAccent = Color(0xFF243340)
            )

            // Sun-washed warm mineral day
            temperatureC >= 30.0 -> skyPalette(
                skyTop = Color(0xFF335F88),
                skyMiddle = Color(0xFF62849E),
                skyBottom = Color(0xFFB39B84),
                horizonGlow = Color(0xFFEED3AE),
                cardBg = Color(0x2E223A52),
                accent = Color(0xFFF2D49C),
                onAccent = Color(0xFF213142)
            )

            // Serene coastal mineral sky
            else -> skyPalette(
                skyTop = Color(0xFF245685),
                skyMiddle = Color(0xFF3E75A3),
                skyBottom = Color(0xFF78A1BD),
                horizonGlow = Color(0xFFE8D8BE),
                cardBg = Color(0x2C183857),
                accent = Color(0xFFEDE2CE),
                onAccent = Color(0xFF14314D)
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
        glassTintBottom = cardBg.copy(alpha = (cardBg.alpha * 0.88f).coerceAtLeast(0.16f)),
        glassEdgeTop = Color(0x20FAF7F2),
        accent = accent,
        textPrimary = Color(0xFFFAF7F2),
        textSecondary = Color(0xE0F4EFE7),
        textMuted = Color(0xA6EAE3D7),
        isLightSurface = false,
        canvasBg = skyTop,
        cardBg = cardBg,
        cardBgAlt = Color(0x1EFAF7F2),
        divider = Color(0x22FAF7F2),
        track = Color(0x30091420),
        posterBg = skyMiddle,
        posterAccent = Color(0xFFBFD4E6),
        onPoster = Color(0xFFFAF7F2),
        onPosterMuted = Color(0xE0F4EFE7),
        onAccent = onAccent,
        inkPrimary = Color(0xFFFAF7F2)
    )
}
