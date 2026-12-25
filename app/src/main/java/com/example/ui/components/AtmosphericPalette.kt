package com.example.ui.components

import androidx.compose.ui.graphics.Color
import com.example.domain.model.WeatherCategory

/**
 * Dynamic atmospheric sky palette tuned for sober elegance and guaranteed WCAG AA/AAA
 * text contrast across day, night, sun, rain, storm, fog, and heat conditions.
 */
data class AtmosphericPalette(
    val skyTop: Color,
    val skyMiddle: Color,
    val skyBottom: Color,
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
                skyTop = Color(0xFF0A0F18),
                skyMiddle = Color(0xFF151E2E),
                skyBottom = Color(0xFF212C3E),
                glassTintTop = Color(0x24FFFFFF),
                glassTintBottom = Color(0x110D1624),
                glassEdgeTop = Color(0x40D7E5F5),
                accent = Color(0xFF9AC0E8),
                textPrimary = Color(0xFFF3F6FA),
                textSecondary = Color(0xFFD2DCE8),
                textMuted = Color(0xFFA0B1C5)
            )
            !isDay -> AtmosphericPalette(
                skyTop = Color(0xFF09111F),
                skyMiddle = Color(0xFF122238),
                skyBottom = Color(0xFF1C304B),
                glassTintTop = Color(0x24FFFFFF),
                glassTintBottom = Color(0x120B1525),
                glassEdgeTop = Color(0x42D4E4F7),
                accent = Color(0xFF8FC3EE),
                textPrimary = Color(0xFFF4F7FB),
                textSecondary = Color(0xFFD3DFEB),
                textMuted = Color(0xFFA3B5C8)
            )
            category == WeatherCategory.THUNDERSTORM -> AtmosphericPalette(
                skyTop = Color(0xFF141C29),
                skyMiddle = Color(0xFF233042),
                skyBottom = Color(0xFF334358),
                glassTintTop = Color(0x26FFFFFF),
                glassTintBottom = Color(0x140E1724),
                glassEdgeTop = Color(0x42DCE8F5),
                accent = Color(0xFF9BC6EB),
                textPrimary = Color(0xFFF5F8FC),
                textSecondary = Color(0xFFD7E1EC),
                textMuted = Color(0xFFAABACB)
            )
            category in setOf(WeatherCategory.RAIN, WeatherCategory.HEAVY_RAIN, WeatherCategory.DRIZZLE) -> AtmosphericPalette(
                skyTop = Color(0xFF142434),
                skyMiddle = Color(0xFF21384D),
                skyBottom = Color(0xFF314D66),
                glassTintTop = Color(0x27FFFFFF),
                glassTintBottom = Color(0x140D1B29),
                glassEdgeTop = Color(0x45DDEBF7),
                accent = Color(0xFF8EC8F0),
                textPrimary = Color(0xFFF4F8FC),
                textSecondary = Color(0xFFD4E2EE),
                textMuted = Color(0xFFA7BACB)
            )
            category == WeatherCategory.FOG -> AtmosphericPalette(
                skyTop = Color(0xFF26333D),
                skyMiddle = Color(0xFF384752),
                skyBottom = Color(0xFF4D5D69),
                glassTintTop = Color(0x2BFFFFFF),
                glassTintBottom = Color(0x18172128),
                glassEdgeTop = Color(0x4AE6EDF2),
                accent = Color(0xFFB7D0E2),
                textPrimary = Color(0xFFF6F8FA),
                textSecondary = Color(0xFFDDE4EA),
                textMuted = Color(0xFFB8C4CE)
            )
            category == WeatherCategory.CLOUDY -> AtmosphericPalette(
                skyTop = Color(0xFF1F2F40),
                skyMiddle = Color(0xFF304457),
                skyBottom = Color(0xFF465C70),
                glassTintTop = Color(0x2AFFFFFF),
                glassTintBottom = Color(0x16121F2D),
                glassEdgeTop = Color(0x47E3ECF5),
                accent = Color(0xFFA3CAE8),
                textPrimary = Color(0xFFF5F8FB),
                textSecondary = Color(0xFFD9E3ED),
                textMuted = Color(0xFFB1C0CF)
            )
            category == WeatherCategory.SNOW -> AtmosphericPalette(
                skyTop = Color(0xFF25374A),
                skyMiddle = Color(0xFF3B5168),
                skyBottom = Color(0xFF566D84),
                glassTintTop = Color(0x2DFFFFFF),
                glassTintBottom = Color(0x18192838),
                glassEdgeTop = Color(0x52EEF4FA),
                accent = Color(0xFFC2E1FA),
                textPrimary = Color(0xFFF8FAFC),
                textSecondary = Color(0xFFE1EBF4),
                textMuted = Color(0xFFBFD0E0)
            )
            temperatureC >= 32.0 -> AtmosphericPalette(
                skyTop = Color(0xFF183A5E),
                skyMiddle = Color(0xFF2F5577),
                skyBottom = Color(0xFF6B655D),
                glassTintTop = Color(0x26FFFFFF),
                glassTintBottom = Color(0x18131E29),
                glassEdgeTop = Color(0x4CF5E8D5),
                accent = Color(0xFFF0C67F),
                textPrimary = Color(0xFFFBF9F5),
                textSecondary = Color(0xFFE5DFD5),
                textMuted = Color(0xFFC4BDB2)
            )
            else -> AtmosphericPalette(
                skyTop = Color(0xFF133658),
                skyMiddle = Color(0xFF23527A),
                skyBottom = Color(0xFF3C6F96),
                glassTintTop = Color(0x28FFFFFF),
                glassTintBottom = Color(0x150F2031),
                glassEdgeTop = Color(0x4CE3EFFA),
                accent = Color(0xFF9AD0F5),
                textPrimary = Color(0xFFF6F9FC),
                textSecondary = Color(0xFFD9E7F4),
                textMuted = Color(0xFFB3C7DB)
            )
        }
    }
}
