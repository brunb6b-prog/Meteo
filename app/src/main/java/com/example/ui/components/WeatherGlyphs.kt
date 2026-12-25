package com.example.ui.components

import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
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
 * Minimalist vector compass dial showing real wind direction.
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
    val context = androidx.compose.ui.platform.LocalContext.current
    val animate = androidx.compose.runtime.remember(context) { !isMotionConstrained(context) }
    val sway = if (animate) {
        val inf = androidx.compose.animation.core.rememberInfiniteTransition(label = "windSway")
        val amp = (2.5f + gustiness * 0.18f).coerceIn(2.5f, 9f)
        val delta by inf.animateFloat(
            initialValue = -amp,
            targetValue = amp,
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                animation = androidx.compose.animation.core.tween(
                    durationMillis = 2400,
                    easing = androidx.compose.animation.core.FastOutSlowInEasing
                ),
                repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
            ),
            label = "swayDeg"
        )
        delta
    } else 0f

    val animatedDeg by androidx.compose.animation.core.animateFloatAsState(
        targetValue = degrees.toFloat() + sway,
        animationSpec = androidx.compose.animation.core.spring(
            dampingRatio = 0.72f,
            stiffness = 120f
        ),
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
 * Editorial solar trajectory arc indicating current progress between sunrise and sunset.
 */
@Composable
fun SunTrajectoryArc(
    progress: Float,
    accentColor: Color,
    trackColor: Color,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val animate = androidx.compose.runtime.remember(context) { !isMotionConstrained(context) }
    val haloScale = if (animate) {
        val inf = androidx.compose.animation.core.rememberInfiniteTransition(label = "sunPulse")
        val s by inf.animateFloat(
            initialValue = 0.88f,
            targetValue = 1.18f,
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                animation = androidx.compose.animation.core.tween(2800),
                repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
            ),
            label = "sunHalo"
        )
        s
    } else 1f
    val animatedProgress by androidx.compose.animation.core.animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = androidx.compose.animation.core.tween(900),
        label = "sunProgress"
    )

    Canvas(modifier = modifier) {
        val paddingH = 8.dp.toPx()
        val arcWidth = size.width - paddingH * 2f
        val arcHeight = size.height * 1.55f
        val topLeft = Offset(paddingH, size.height * 0.2f)

        val horizonY = topLeft.y + arcHeight / 2f
        drawLine(
            color = trackColor.copy(alpha = 0.25f),
            start = Offset(0f, horizonY),
            end = Offset(size.width, horizonY),
            strokeWidth = 1.dp.toPx()
        )

        drawArc(
            color = trackColor.copy(alpha = 0.28f),
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = topLeft,
            size = Size(arcWidth, arcHeight),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )

        if (animatedProgress > 0f) {
            drawArc(
                color = accentColor,
                startAngle = 180f,
                sweepAngle = 180f * animatedProgress,
                useCenter = false,
                topLeft = topLeft,
                size = Size(arcWidth, arcHeight),
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        val angleRad = (180.0 + 180.0 * animatedProgress) * PI / 180.0
        val rx = arcWidth / 2f
        val ry = arcHeight / 2f
        val cx = topLeft.x + rx
        val cy = topLeft.y + ry
        val sunX = cx + rx * cos(angleRad).toFloat()
        val sunY = cy + ry * sin(angleRad).toFloat()

        drawCircle(
            color = accentColor.copy(alpha = 0.26f),
            radius = 9.5.dp.toPx() * haloScale,
            center = Offset(sunX, sunY)
        )
        drawCircle(
            color = Color(0xFFFFF8E8),
            radius = 4.5.dp.toPx(),
            center = Offset(sunX, sunY)
        )
    }
}
