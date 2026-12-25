package com.example.ui.components

import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.domain.model.WeatherCategory
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Checks whether the Android system requests reduced motion or is in battery saver mode.
 */
fun isMotionConstrained(context: Context): Boolean {
    val animatorScale = runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
    }.getOrDefault(1f)
    val powerSave = runCatching {
        val pm = context.getSystemService(PowerManager::class.java)
        pm?.isPowerSaveMode == true
    }.getOrDefault(false)
    return animatorScale == 0f || powerSave
}

private data class RainDrop(
    val xSeed: Float,
    val ySeed: Float,
    val speed: Float,
    val length: Float,
    val alpha: Float,
    val strokeWidth: Float
)

private data class CloudBlob(
    val xSeed: Float,
    val yFrac: Float,
    val radiusXFrac: Float,
    val radiusYFrac: Float,
    val speed: Float,
    val alpha: Float
)

private data class StarDot(
    val xFrac: Float,
    val yFrac: Float,
    val radius: Float,
    val phase: Float,
    val baseAlpha: Float
)

private data class SnowFlake(
    val xSeed: Float,
    val ySeed: Float,
    val speed: Float,
    val driftAmp: Float,
    val radius: Float,
    val alpha: Float
)

private data class WindCurrentLine(
    val yFrac: Float,
    val xSeed: Float,
    val lengthFrac: Float,
    val speed: Float,
    val waveAmp: Float,
    val alpha: Float
)

/**
 * Cinematic 60fps atmospheric background rendered in Compose Canvas.
 * Features breathing fluid sky bands, real wind-coupled laminar streamlines,
 * drifting high-altitude mist, multi-depth rain sheets with horizon splashes,
 * subtle volumetric sun shafts, and restrained sheet lightning.
 */
@Composable
fun AtmosphericBackground(
    category: WeatherCategory,
    isDay: Boolean,
    windSpeedKmh: Double,
    palette: AtmosphericPalette,
    userReducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val animate = remember(userReducedMotion, context) {
        !userReducedMotion && !isMotionConstrained(context)
    }

    val topColor by animateColorAsState(palette.skyTop, tween(1100), label = "skyTop")
    val midColor by animateColorAsState(palette.skyMiddle, tween(1100), label = "skyMid")
    val botColor by animateColorAsState(palette.skyBottom, tween(1100), label = "skyBot")

    val rainDrops = remember {
        val r = Random(42)
        List(110) { idx ->
            val depth = if (idx < 40) 0.55f else if (idx < 80) 0.88f else 1.24f
            RainDrop(
                xSeed = r.nextFloat(),
                ySeed = r.nextFloat(),
                speed = (0.72f + r.nextFloat() * 0.58f) * depth,
                length = (24f + r.nextFloat() * 40f) * depth,
                alpha = (0.14f + r.nextFloat() * 0.25f) * depth.coerceAtMost(1.05f),
                strokeWidth = 1.05f * depth
            )
        }
    }

    val clouds = remember {
        val r = Random(77)
        List(9) {
            CloudBlob(
                xSeed = r.nextFloat(),
                yFrac = 0.06f + r.nextFloat() * 0.60f,
                radiusXFrac = 0.30f + r.nextFloat() * 0.28f,
                radiusYFrac = 0.09f + r.nextFloat() * 0.11f,
                speed = 0.014f + r.nextFloat() * 0.020f,
                alpha = 0.055f + r.nextFloat() * 0.07f
            )
        }
    }

    val windStreams = remember {
        val r = Random(205)
        List(10) { idx ->
            WindCurrentLine(
                yFrac = 0.12f + (idx / 10f) * 0.72f + r.nextFloat() * 0.04f,
                xSeed = r.nextFloat(),
                lengthFrac = 0.22f + r.nextFloat() * 0.24f,
                speed = 0.06f + r.nextFloat() * 0.07f,
                waveAmp = 8f + r.nextFloat() * 14f,
                alpha = 0.045f + r.nextFloat() * 0.055f
            )
        }
    }

    val stars = remember {
        val r = Random(123)
        List(64) {
            StarDot(
                xFrac = r.nextFloat(),
                yFrac = r.nextFloat() * 0.58f,
                radius = 0.9f + r.nextFloat() * 2.0f,
                phase = r.nextFloat() * (2f * PI.toFloat()),
                baseAlpha = 0.18f + r.nextFloat() * 0.54f
            )
        }
    }

    val flakes = remember {
        val r = Random(99)
        List(70) {
            SnowFlake(
                xSeed = r.nextFloat(),
                ySeed = r.nextFloat(),
                speed = 0.09f + r.nextFloat() * 0.10f,
                driftAmp = 0.018f + r.nextFloat() * 0.030f,
                radius = 1.6f + r.nextFloat() * 2.9f,
                alpha = 0.28f + r.nextFloat() * 0.44f
            )
        }
    }

    var elapsedNanos by remember { mutableLongStateOf(0L) }
    LaunchedEffect(animate) {
        if (!animate) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            elapsedNanos = now - start
        }
    }

    val timeSec = elapsedNanos / 1_000_000_000f
    val windFactor = (0.85 + (windSpeedKmh / 28.0)).toFloat().coerceIn(0.75f, 3.2f)

    Canvas(modifier = modifier.fillMaxSize()) {
        // Base smooth vertical atmospheric gradient
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to topColor,
                    0.50f to midColor,
                    1.0f to botColor
                )
            )
        )

        // Two slow-migrating volumetric atmospheric light fields for liquid depth
        val driftX1 = 0.78f + 0.18f * sin(timeSec * 0.22f)
        val driftY1 = 0.16f + 0.08f * cos(timeSec * 0.18f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    palette.accent.copy(alpha = if (isDay) 0.18f else 0.11f),
                    Color.Transparent
                ),
                center = Offset(size.width * driftX1, size.height * driftY1),
                radius = size.width * 0.96f
            ),
            radius = size.width * 0.96f,
            center = Offset(size.width * driftX1, size.height * driftY1)
        )

        val driftX2 = 0.22f + 0.20f * cos(timeSec * 0.16f + 1.4f)
        val driftY2 = 0.72f + 0.10f * sin(timeSec * 0.20f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    midColor.copy(alpha = 0.28f),
                    palette.accent.copy(alpha = 0.06f),
                    Color.Transparent
                ),
                center = Offset(size.width * driftX2, size.height * driftY2),
                radius = size.width * 0.90f
            ),
            radius = size.width * 0.90f,
            center = Offset(size.width * driftX2, size.height * driftY2)
        )

        // Clear/partly cloudy night starfield with gentle twinkle
        if (!isDay && category in setOf(WeatherCategory.CLEAR, WeatherCategory.PARTLY_CLOUDY)) {
            stars.forEach { star ->
                val twinkle = if (animate) {
                    0.55f + 0.45f * sin(timeSec * 1.25f + star.phase)
                } else 0.85f
                drawCircle(
                    color = Color.White.copy(alpha = (star.baseAlpha * twinkle).coerceIn(0f, 0.88f)),
                    radius = star.radius,
                    center = Offset(star.xFrac * size.width, star.yFrac * size.height)
                )
            }
        }

        // Subtle volumetric sunlight for clear/partly cloudy day
        if (isDay && category in setOf(WeatherCategory.CLEAR, WeatherCategory.PARTLY_CLOUDY)) {
            drawVolumetricSun(timeSec, animate, category == WeatherCategory.CLEAR)
        }

        // Continuous drifting atmospheric mist/cirrus in EVERY weather state (subtle when clear)
        val cloudTint = when {
            category == WeatherCategory.THUNDERSTORM -> Color(0xFF070C14)
            category == WeatherCategory.FOG -> Color(0xFFDCE6EE)
            isDay -> Color(0xFFEAF2FA)
            else -> Color(0xFF9EB5CC)
        }
        val cloudMult = when (category) {
            WeatherCategory.CLEAR -> 0.42f
            WeatherCategory.PARTLY_CLOUDY -> 0.9f
            WeatherCategory.FOG -> 1.85f
            WeatherCategory.CLOUDY -> 1.45f
            WeatherCategory.THUNDERSTORM -> 1.65f
            else -> 1.15f
        }
        clouds.forEach { cloud ->
            val progress = ((cloud.xSeed + timeSec * cloud.speed * windFactor) % 1.75f) - 0.37f
            val cx = progress * size.width
            val cy = cloud.yFrac * size.height + sin(timeSec * 0.35f + cloud.xSeed * 6f) * 14f
            val rx = cloud.radiusXFrac * size.width
            val ry = cloud.radiusYFrac * size.height
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        cloudTint.copy(alpha = (cloud.alpha * cloudMult).coerceAtMost(0.24f)),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = rx
                ),
                topLeft = Offset(cx - rx, cy - ry),
                size = Size(rx * 2f, ry * 2f)
            )
        }

        // Sleek laminar wind streamlines moving horizontally across the sky
        if (animate) {
            windStreams.forEach { stream ->
                val p = ((stream.xSeed + timeSec * stream.speed * windFactor) % 1.5f) - 0.25f
                val startX = p * size.width
                val segW = stream.lengthFrac * size.width
                val baseY = stream.yFrac * size.height
                val path = Path().apply {
                    moveTo(startX, baseY)
                    cubicTo(
                        startX + segW * 0.35f,
                        baseY - stream.waveAmp * sin(timeSec * 0.9f + stream.xSeed * 8f),
                        startX + segW * 0.70f,
                        baseY + stream.waveAmp * cos(timeSec * 0.7f + stream.yFrac * 10f),
                        startX + segW,
                        baseY
                    )
                }
                drawPath(
                    path = path,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            palette.accent.copy(alpha = stream.alpha * (if (windSpeedKmh > 25) 1.5f else 1f)),
                            Color.Transparent
                        ),
                        startX = startX,
                        endX = startX + segW
                    ),
                    style = Stroke(width = 1.3.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }

        // Multi-depth rain streaks & horizon splashes angled by real wind speed
        if (category in setOf(
                WeatherCategory.DRIZZLE,
                WeatherCategory.RAIN,
                WeatherCategory.HEAVY_RAIN,
                WeatherCategory.THUNDERSTORM
            )
        ) {
            val count = when (category) {
                WeatherCategory.DRIZZLE -> 42
                WeatherCategory.RAIN -> 76
                else -> rainDrops.size
            }
            val gustMod = if (animate) 1f + 0.14f * sin(timeSec * 0.85f) else 1f
            val slantRatio = ((windSpeedKmh / 120.0).toFloat() * gustMod).coerceIn(0.08f, 0.38f)
            rainDrops.take(count).forEachIndexed { idx, drop ->
                val travel = (drop.ySeed + timeSec * drop.speed) % 1.08f
                val y = (travel - 0.04f) * size.height
                val x = ((drop.xSeed + travel * slantRatio) % 1.18f - 0.06f) * size.width
                val dx = drop.length * slantRatio * 0.92f
                val dy = drop.length
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0xFFD9EDFF).copy(alpha = drop.alpha)
                        ),
                        start = Offset(x, y),
                        end = Offset(x + dx, y + dy)
                    ),
                    start = Offset(x, y),
                    end = Offset(x + dx, y + dy),
                    strokeWidth = drop.strokeWidth,
                    cap = StrokeCap.Round
                )
                if (animate && idx % 5 == 0 && travel > 0.90f) {
                    val rippleProgress = ((travel - 0.90f) / 0.18f).coerceIn(0f, 1f)
                    val splashRadius = 5f + rippleProgress * 22f
                    drawOval(
                        color = Color(0xFFDDF0FF).copy(alpha = (1f - rippleProgress) * 0.28f),
                        topLeft = Offset(x - splashRadius, size.height * 0.91f - splashRadius * 0.22f),
                        size = Size(splashRadius * 2f, splashRadius * 0.44f),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
            }
        }

        // Restrained realistic sheet-lightning flash
        if (animate && category == WeatherCategory.THUNDERSTORM) {
            val cycle = timeSec % 9.2f
            val flashAlpha = when {
                cycle in 0.0f..0.08f -> 0.18f * (1f - cycle / 0.08f)
                cycle in 0.16f..0.28f -> 0.12f * (1f - (cycle - 0.16f) / 0.12f)
                else -> 0f
            }
            if (flashAlpha > 0f) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFE7F2FF).copy(alpha = flashAlpha),
                            Color(0xFFBBD8FF).copy(alpha = flashAlpha * 0.35f),
                            Color.Transparent
                        )
                    )
                )
            }
        }

        // Gentle wind-drifting snow
        if (category == WeatherCategory.SNOW) {
            flakes.forEach { flake ->
                val y = ((flake.ySeed + timeSec * flake.speed) % 1.04f) * size.height
                val drift = sin(timeSec * 0.95f + flake.xSeed * 12f) * flake.driftAmp * size.width
                val x = (flake.xSeed * size.width + drift + size.width) % size.width
                drawCircle(
                    color = Color.White.copy(alpha = flake.alpha),
                    radius = flake.radius,
                    center = Offset(x, y)
                )
            }
        }

        // Lower contrast scrim ensuring crisp readability of smoked glass panes
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to Color.Transparent,
                    0.62f to Color(0x14070E19),
                    1.0f to Color(0x48070E19)
                )
            )
        )
    }
}

private fun DrawScope.drawVolumetricSun(timeSec: Float, animate: Boolean, isClear: Boolean) {
    val origin = Offset(size.width * 0.86f, size.height * 0.10f)
    val baseRadius = size.width * 0.62f
    val pulse = if (animate) 1f + 0.045f * sin(timeSec * 0.55f) else 1f
    val coreAlpha = if (isClear) 0.25f else 0.15f

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFF3D9).copy(alpha = coreAlpha),
                Color(0xFFEED3A2).copy(alpha = coreAlpha * 0.38f),
                Color.Transparent
            ),
            center = origin,
            radius = baseRadius * pulse
        ),
        radius = baseRadius * pulse,
        center = origin
    )

    val rayCount = 5
    val baseAngle = if (animate) timeSec * 0.05f else 0.2f
    for (i in 0 until rayCount) {
        val angle = baseAngle + (i * (PI.toFloat() / 3.8f)) + 1.8f
        val end = Offset(
            x = origin.x + cos(angle) * size.height * 0.58f,
            y = origin.y + sin(angle) * size.height * 0.58f
        )
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFFFFF4DC).copy(alpha = if (isClear) 0.095f else 0.05f),
                    Color.Transparent
                ),
                start = origin,
                end = end
            ),
            start = origin,
            end = end,
            strokeWidth = size.width * 0.15f,
            cap = StrokeCap.Round
        )
    }
}
