package com.example.ui.components

import androidx.compose.ui.graphics.Color
import com.example.domain.model.WeatherCategory

/**
 * Rich, sculptural sky palettes tailored to each weather condition and time of day,
 * with crisp text contrast and soft frosted tonal surface layers.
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
    val textMuted: Color
)

object AtmospherePalettes {
    fun resolve(category: WeatherCategory, isDay: Boolean, temperatureC: Double = 22.0): AtmosphericPalette {
        return when {
            !isDay && category == WeatherCategory.THUNDERSTORM -> AtmosphericPalette(
                skyTop = Color(0xFF06080E),
                skyMiddle = Color(0xFF101522),
                skyBottom = Color(0xFF1D2334),
                horizonGlow = Color(0xFF475C85),
                glassTintTop = Color(0x1DFFFFFF),
                glassTintBottom = Color(0x0D0B101B),
                glassEdgeTop = Color(0x2EE0EAFA),
                accent = Color(0xFFA8C8F2),
                textPrimary = Color(0xFFF5F7FA),
                textSecondary = Color(0xFFD0DAE8),
                textMuted = Color(0xFF99A6BA)
            )
            !isDay -> AtmosphericPalette(
                skyTop = Color(0xFF060A15),
                skyMiddle = Color(0xFF0E172A),
                skyBottom = Color(0xFF192742),
                horizonGlow = Color(0xFF364F7D),
                glassTintTop = Color(0x1CFFFFFF),
                glassTintBottom = Color(0x0D08101E),
                glassEdgeTop = Color(0x2CDCE7F7),
                accent = Color(0xFFB5CCF0),
                textPrimary = Color(0xFFF6F8FC),
                textSecondary = Color(0xFFD2DCEB),
                textMuted = Color(0xFF9AAABF)
            )
            category == WeatherCategory.THUNDERSTORM -> AtmosphericPalette(
                skyTop = Color(0xFF0E131D),
                skyMiddle = Color(0xFF1A2230),
                skyBottom = Color(0xFF2B3547),
                horizonGlow = Color(0xFF4D607D),
                glassTintTop = Color(0x1EFFFFFF),
                glassTintBottom = Color(0x0E0B1018),
                glassEdgeTop = Color(0x2EE3EBF5),
                accent = Color(0xFFA6C9F0),
                textPrimary = Color(0xFFF6F8FB),
                textSecondary = Color(0xFFD6DFEB),
                textMuted = Color(0xFFA3B0C2)
            )
            category in setOf(WeatherCategory.RAIN, WeatherCategory.HEAVY_RAIN, WeatherCategory.DRIZZLE) -> AtmosphericPalette(
                skyTop = Color(0xFF0B161F),
                skyMiddle = Color(0xFF152936),
                skyBottom = Color(0xFF244052),
                horizonGlow = Color(0xFF3B6A82),
                glassTintTop = Color(0x1EFFFFFF),
                glassTintBottom = Color(0x0F0A1822),
                glassEdgeTop = Color(0x2ED7EDF5),
                accent = Color(0xFF8FD4E6),
                textPrimary = Color(0xFFF5F9FB),
                textSecondary = Color(0xFFD2E2E9),
                textMuted = Color(0xFF9FB5BF)
            )
            category == WeatherCategory.FOG -> AtmosphericPalette(
                skyTop = Color(0xFF182128),
                skyMiddle = Color(0xFF26323B),
                skyBottom = Color(0xFF3C4B57),
                horizonGlow = Color(0xFF6B7F8F),
                glassTintTop = Color(0x21FFFFFF),
                glassTintBottom = Color(0x12141B21),
                glassEdgeTop = Color(0x32E7EEF3),
                accent = Color(0xFFC8DBE8),
                textPrimary = Color(0xFFF7F9FA),
                textSecondary = Color(0xFFDBE3E9),
                textMuted = Color(0xFFAEBCC7)
            )
            category == WeatherCategory.CLOUDY -> AtmosphericPalette(
                skyTop = Color(0xFF151E28),
                skyMiddle = Color(0xFF23313F),
                skyBottom = Color(0xFF37495A),
                horizonGlow = Color(0xFF5D768E),
                glassTintTop = Color(0x20FFFFFF),
                glassTintBottom = Color(0x10101822),
                glassEdgeTop = Color(0x30E4EDF5),
                accent = Color(0xFFBDD4E8),
                textPrimary = Color(0xFFF6F8FA),
                textSecondary = Color(0xFFD8E2EC),
                textMuted = Color(0xFFAAB8C7)
            )
            category == WeatherCategory.SNOW -> AtmosphericPalette(
                skyTop = Color(0xFF1B2734),
                skyMiddle = Color(0xFF2E4054),
                skyBottom = Color(0xFF4B6075),
                horizonGlow = Color(0xFF8AA5BF),
                glassTintTop = Color(0x23FFFFFF),
                glassTintBottom = Color(0x1215212E),
                glassEdgeTop = Color(0x36F0F5FA),
                accent = Color(0xFFCDE6FC),
                textPrimary = Color(0xFFF8FAFC),
                textSecondary = Color(0xFFE0EAF3),
                textMuted = Color(0xFFB5C7D8)
            )
            temperatureC >= 31.0 -> AtmosphericPalette(
                skyTop = Color(0xFF182032),
                skyMiddle = Color(0xFF36313E),
                skyBottom = Color(0xFF6B4E42),
                horizonGlow = Color(0xFFC98A5B),
                glassTintTop = Color(0x20FFFFFF),
                glassTintBottom = Color(0x12141016),
                glassEdgeTop = Color(0x32F7E7D5),
                accent = Color(0xFFF5C588),
                textPrimary = Color(0xFFFBF8F4),
                textSecondary = Color(0xFFE8DDD0),
                textMuted = Color(0xFFC2B4A4)
            )
            else -> AtmosphericPalette(
                skyTop = Color(0xFF0C2038),
                skyMiddle = Color(0xFF193C60),
                skyBottom = Color(0xFF2E5C82),
                horizonGlow = Color(0xFF6897B8),
                glassTintTop = Color(0x20FFFFFF),
                glassTintBottom = Color(0x100A1929),
                glassEdgeTop = Color(0x30E4F0FA),
                accent = Color(0xFFF3D29B),
                textPrimary = Color(0xFFF7F9FC),
                textSecondary = Color(0xFFD8E4F0),
                textMuted = Color(0xFFACC0D4)
            )
        }
    }
}
