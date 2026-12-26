package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbCloudy
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.model.WeatherCategory
import com.example.domain.model.WeatherCodeMapper
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

fun weatherIconVector(weatherCode: Int, isDay: Boolean): ImageVector {
    return when (WeatherCodeMapper.toCategory(weatherCode)) {
        WeatherCategory.CLEAR -> if (isDay) Icons.Rounded.WbSunny else Icons.Rounded.DarkMode
        WeatherCategory.PARTLY_CLOUDY -> if (isDay) Icons.Rounded.WbCloudy else Icons.Rounded.NightsStay
        WeatherCategory.CLOUDY -> Icons.Rounded.Cloud
        WeatherCategory.FOG -> Icons.Rounded.Cloud
        WeatherCategory.DRIZZLE -> Icons.Rounded.Grain
        WeatherCategory.RAIN, WeatherCategory.HEAVY_RAIN -> Icons.Rounded.WaterDrop
        WeatherCategory.THUNDERSTORM -> Icons.Rounded.Thunderstorm
        WeatherCategory.SNOW -> Icons.Rounded.AcUnit
    }
}

@Composable
fun WeatherGlyph(
    weatherCode: Int,
    isDay: Boolean,
    tint: Color,
    size: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    val label = WeatherCodeMapper.toLabel(weatherCode, isDay)
    Icon(
        imageVector = weatherIconVector(weatherCode, isDay),
        contentDescription = label,
        tint = tint,
        modifier = modifier.size(size)
    )
}

/**
 * Lightweight vector compass dial with spring-smoothed bearing rotation.
 */
@Composable
fun WindCompassDial(
    degrees: Int,
    accentColor: Color,
    trackColor: Color,
    size: Dp = 44.dp,
    gustiness: Float = 0f,
    modifier: Modifier = Modifier
) {
    val animatedDeg by animateFloatAsState(
        targetValue = degrees.toFloat(),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 140f),
        label = "windDeg"
    )

    Canvas(modifier = modifier.size(size)) {
        val r = this.size.minDimension / 2f
        val center = Offset(this.size.width / 2f, this.size.height / 2f)

        drawCircle(
            color = trackColor.copy(alpha = 0.28f),
            radius = r - 2.dp.toPx(),
            center = center,
            style = Stroke(width = 1.4.dp.toPx())
        )

        for (i in 0 until 4) {
            val angle = (i * 90.0) * PI / 180.0
            val start = Offset(
                center.x + (r - 6.dp.toPx()) * cos(angle).toFloat(),
                center.y + (r - 6.dp.toPx()) * sin(angle).toFloat()
            )
            val end = Offset(
                center.x + (r - 2.5.dp.toPx()) * cos(angle).toFloat(),
                center.y + (r - 2.5.dp.toPx()) * sin(angle).toFloat()
            )
            drawLine(
                color = trackColor.copy(alpha = 0.55f),
                start = start,
                end = end,
                strokeWidth = 1.4.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        rotate(degrees = animatedDeg, pivot = center) {
            val arrow = Path().apply {
                moveTo(center.x, center.y - r + 7.dp.toPx())
                lineTo(center.x + 4.5.dp.toPx(), center.y + 5.dp.toPx())
                lineTo(center.x, center.y + 1.5.dp.toPx())
                lineTo(center.x - 4.5.dp.toPx(), center.y + 5.dp.toPx())
                close()
            }
            drawPath(path = arrow, color = accentColor)
        }
    }
}

/**
 * Circular Air Quality Index ring gauge inspired by clean reference video.
 */
@Composable
fun AqiRingGauge(
    aqiValue: Int,
    maxAqi: Int = 150,
    color: Color,
    textColor: Color,
    size: Dp = 66.dp,
    modifier: Modifier = Modifier
) {
    val fraction by animateFloatAsState(
        targetValue = (aqiValue.toFloat() / maxAqi.coerceAtLeast(1).toFloat()).coerceIn(0.06f, 1f),
        animationSpec = tween(700),
        label = "aqiRing"
    )
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val stroke = 6.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(
                color = Color.White.copy(alpha = 0.14f),
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = color,
                startAngle = 135f,
                sweepAngle = 270f * fraction,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        Text(
            text = "$aqiValue",
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = textColor
        )
    }
}

/**
 * Clean horizontal sunrise/sunset progress bar matching the sleek reference design.
 */
@Composable
fun SunHorizonProgressBar(
    progress: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(700),
        label = "sunBar"
    )
    Canvas(modifier = modifier) {
        val cy = size.height / 2f
        val pad = 7.dp.toPx()
        val usable = size.width - pad * 2f

        drawLine(
            color = Color.White.copy(alpha = 0.18f),
            start = Offset(pad, cy),
            end = Offset(size.width - pad, cy),
            strokeWidth = 3.dp.toPx(),
            cap = StrokeCap.Round
        )

        val dotX = pad + usable * animatedProgress
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(accentColor.copy(alpha = 0.45f), accentColor),
                startX = pad,
                endX = dotX.coerceAtLeast(pad + 1f)
            ),
            start = Offset(pad, cy),
            end = Offset(dotX, cy),
            strokeWidth = 3.5.dp.toPx(),
            cap = StrokeCap.Round
        )

        drawCircle(
            color = accentColor.copy(alpha = 0.28f),
            radius = 9.dp.toPx(),
            center = Offset(dotX, cy)
        )
        drawCircle(
            color = Color(0xFFFFF8E8),
            radius = 4.8.dp.toPx(),
            center = Offset(dotX, cy)
        )
    }
}

/**
 * Editorial astronomical Moon Phase rendering drawn natively on Canvas.
 */
@Composable
fun MoonPhaseGlyph(
    phaseFraction: Float,
    size: Dp = 64.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val r = this.size.minDimension * 0.44f
        val c = Offset(this.size.width / 2f, this.size.height / 2f)

        // Subtle outer glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x33DCE8FA), Color.Transparent),
                center = c,
                radius = r * 1.45f
            ),
            radius = r * 1.45f,
            center = c
        )

        // Dark lunar disc
        drawCircle(
            color = Color(0xFF1E293B),
            radius = r,
            center = c
        )

        // Illuminated lunar disc base
        val p = phaseFraction.coerceIn(0f, 1f)
        val litColor = Color(0xFFE7EDF6)
        val darkColor = Color(0xFF1E293B)

        if (p in 0.03f..0.97f) {
            drawCircle(color = litColor, radius = r, center = c)
            // Subtle crater texture dots
            drawCircle(Color(0x2299AABB), r * 0.14f, Offset(c.x - r * 0.24f, c.y - r * 0.2f))
            drawCircle(Color(0x1E99AABB), r * 0.22f, Offset(c.x + r * 0.18f, c.y + r * 0.16f))
            drawCircle(Color(0x1B99AABB), r * 0.11f, Offset(c.x + r * 0.08f, c.y - r * 0.34f))

            // Shadow terminator half + oval
            val waxing = p <= 0.5f
            drawArc(
                color = darkColor,
                startAngle = if (waxing) 90f else -90f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(c.x - r, c.y - r),
                size = Size(r * 2f, r * 2f)
            )
            val cosPhase = cos(p * 2.0 * PI).toFloat()
            val rx = (kotlin.math.abs(cosPhase) * r).coerceAtLeast(1f)
            val overlayColor = if ((waxing && p < 0.25f) || (!waxing && p > 0.75f)) darkColor else litColor
            drawOval(
                color = overlayColor,
                topLeft = Offset(c.x - rx, c.y - r),
                size = Size(rx * 2f, r * 2f)
            )
        }

        drawCircle(
            color = Color.White.copy(alpha = 0.20f),
            radius = r,
            center = c,
            style = Stroke(width = 1.dp.toPx())
        )
    }
}
