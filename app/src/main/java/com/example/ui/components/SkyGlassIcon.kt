package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.model.WeatherCategory
import com.example.domain.model.WeatherCodeMapper

/**
 * Soft-shaded layered dimensional weather icon drawn natively on Compose Canvas
 * (clean One UI / Pixel Weather aesthetic — zero harsh outlines, zero cartoon eyes).
 */
@Composable
fun SkyGlassIcon(
    weatherCode: Int,
    isDay: Boolean,
    size: Dp = 64.dp,
    modifier: Modifier = Modifier
) {
    val category = WeatherCodeMapper.toCategory(weatherCode)
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        fun drawSunSphere(center: Offset, radius: Float, withHalo: Boolean = true) {
            if (withHalo) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x4DF5ECD7), Color.Transparent),
                        center = center,
                        radius = radius * 1.95f
                    ),
                    radius = radius * 1.95f,
                    center = center
                )
            }
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFFAF5E8), Color(0xFFE3CFA8)),
                    start = Offset(center.x - radius, center.y - radius),
                    end = Offset(center.x + radius, center.y + radius)
                ),
                radius = radius,
                center = center
            )
        }

        fun drawMoonCrescent(center: Offset, radius: Float) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x55DCEBFF), Color.Transparent),
                    center = center,
                    radius = radius * 1.85f
                ),
                radius = radius * 1.85f,
                center = center
            )
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFF6F9FF), Color(0xFFBBD0EE)),
                    start = Offset(center.x - radius, center.y - radius),
                    end = Offset(center.x + radius, center.y + radius)
                ),
                radius = radius,
                center = center
            )
            // Soft cutout shadow sphere creating crescent feel
            drawCircle(
                color = Color(0xFF172740),
                radius = radius * 0.80f,
                center = Offset(center.x + radius * 0.42f, center.y - radius * 0.28f)
            )
        }

        fun drawSoftCloud(topY: Float, scale: Float = 1f, dark: Boolean = false) {
            val topColor = if (dark) Color(0xFFD5DCE6) else Color(0xFFFFFFFF)
            val botColor = if (dark) Color(0xFF93A1B5) else Color(0xFFDCE7F3)
            val cloudBrush = Brush.verticalGradient(
                colors = listOf(topColor, botColor),
                startY = topY,
                endY = topY + h * 0.44f * scale
            )
            val baseW = w * 0.72f * scale
            val baseH = h * 0.25f * scale
            val startX = (w - baseW) * 0.50f
            val baseY = topY + h * 0.20f * scale

            drawCircle(brush = cloudBrush, radius = h * 0.16f * scale, center = Offset(startX + baseW * 0.30f, baseY + baseH * 0.08f))
            drawCircle(brush = cloudBrush, radius = h * 0.22f * scale, center = Offset(startX + baseW * 0.56f, baseY - baseH * 0.10f))
            drawRoundRect(
                brush = cloudBrush,
                topLeft = Offset(startX, baseY),
                size = Size(baseW, baseH),
                cornerRadius = CornerRadius(baseH * 0.5f, baseH * 0.5f)
            )
        }

        fun drawRainStreaks(startY: Float, count: Int) {
            val gap = w * 0.17f
            val firstX = w * 0.5f - (gap * (count - 1)) / 2f
            for (i in 0 until count) {
                val x = firstX + i * gap
                val offsetY = if (i % 2 == 1) h * 0.06f else 0f
                drawLine(
                    brush = Brush.verticalGradient(listOf(Color(0xFFC4DFF2), Color(0xFF8BB2CE))),
                    start = Offset(x, startY + offsetY),
                    end = Offset(x - w * 0.055f, startY + offsetY + h * 0.16f),
                    strokeWidth = w * 0.068f,
                    cap = StrokeCap.Round
                )
            }
        }

        when (category) {
            WeatherCategory.CLEAR -> {
                if (isDay) drawSunSphere(Offset(w * 0.5f, h * 0.5f), w * 0.27f)
                else drawMoonCrescent(Offset(w * 0.5f, h * 0.5f), w * 0.27f)
            }

            WeatherCategory.PARTLY_CLOUDY -> {
                if (isDay) drawSunSphere(Offset(w * 0.65f, h * 0.36f), w * 0.19f)
                else drawMoonCrescent(Offset(w * 0.66f, h * 0.34f), w * 0.18f)
                drawSoftCloud(topY = h * 0.40f, scale = 0.94f)
            }

            WeatherCategory.CLOUDY, WeatherCategory.FOG -> {
                drawSoftCloud(topY = h * 0.24f, scale = 0.78f, dark = true)
                drawSoftCloud(topY = h * 0.39f, scale = 0.96f, dark = false)
            }

            WeatherCategory.DRIZZLE, WeatherCategory.RAIN, WeatherCategory.HEAVY_RAIN -> {
                drawSoftCloud(topY = h * 0.20f, scale = 0.98f, dark = category == WeatherCategory.HEAVY_RAIN)
                drawRainStreaks(startY = h * 0.68f, count = if (category == WeatherCategory.HEAVY_RAIN) 4 else 3)
            }

            WeatherCategory.THUNDERSTORM -> {
                drawSoftCloud(topY = h * 0.18f, scale = 1.0f, dark = true)
                val bolt = Path().apply {
                    moveTo(w * 0.54f, h * 0.56f)
                    lineTo(w * 0.39f, h * 0.76f)
                    lineTo(w * 0.50f, h * 0.76f)
                    lineTo(w * 0.44f, h * 0.95f)
                    lineTo(w * 0.63f, h * 0.71f)
                    lineTo(w * 0.52f, h * 0.71f)
                    close()
                }
                drawPath(
                    path = bolt,
                    brush = Brush.verticalGradient(listOf(Color(0xFFF7F1E3), Color(0xFFDCC9A5)))
                )
            }

            WeatherCategory.SNOW -> {
                drawSoftCloud(topY = h * 0.20f, scale = 0.96f)
                listOf(Offset(w * 0.33f, h * 0.77f), Offset(w * 0.50f, h * 0.85f), Offset(w * 0.67f, h * 0.76f)).forEach { pt ->
                    drawCircle(color = Color(0xFFF2F7FC), radius = w * 0.055f, center = pt)
                }
            }
        }
    }
}
