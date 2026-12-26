package com.example.ui.components

import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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

/**
 * Ultra-smooth 60/120fps atmospheric Canvas.
 * Animation state is read strictly INSIDE the Canvas draw scope — zero Compose
 * recompositions occur per frame during idle or scrolling.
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

    val topColorState = animateColorAsState(palette.skyTop, tween(900), label = "skyTop")
    val midColorState = animateColorAsState(palette.skyMiddle, tween(900), label = "skyMid")
    val botColorState = animateColorAsState(palette.skyBottom, tween(900), label = "skyBot")

    // Single lightweight infinite clock State read ONLY inside draw scope
    val clockState = if (animate) {
        val inf = rememberInfiniteTransition(label = "atmosClock")
        inf.animateFloat(
            initialValue = 0f,
            targetValue = 60f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 60_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "atmosTime"
        )
    } else {
        null
    }

    val rainDrops = remember {
        val r = Random(42)
        List(56) { idx ->
            val depth = if (idx < 24) 0.6f else if (idx < 44) 0.9f else 1.2f
            RainDrop(
                xSeed = r.nextFloat(),
                ySeed = r.nextFloat(),
                speed = (0.75f + r.nextFloat() * 0.45f) * depth * 12f,
                length = (24f + r.nextFloat() * 34f) * depth,
                alpha = (0.14f + r.nextFloat() * 0.22f) * depth.coerceAtMost(1f),
                strokeWidth = 1.1f * depth
            )
        }
    }

    val clouds = remember {
        val r = Random(77)
        List(5) {
            CloudBlob(
                xSeed = r.nextFloat(),
                yFrac = 0.08f + r.nextFloat() * 0.48f,
                radiusXFrac = 0.34f + r.nextFloat() * 0.24f,
                radiusYFrac = 0.09f + r.nextFloat() * 0.09f,
                speed = 0.015f + r.nextFloat() * 0.018f,
                alpha = 0.06f + r.nextFloat() * 0.06f
            )
        }
    }

    val stars = remember {
        val r = Random(123)
        List(44) {
            StarDot(
                xFrac = r.nextFloat(),
                yFrac = r.nextFloat() * 0.54f,
                radius = 1.0f + r.nextFloat() * 1.8f,
                phase = r.nextFloat() * (2f * PI.toFloat()),
                baseAlpha = 0.22f + r.nextFloat() * 0.48f
            )
        }
    }

    val flakes = remember {
        val r = Random(99)
        List(42) {
            SnowFlake(
                xSeed = r.nextFloat(),
                ySeed = r.nextFloat(),
                speed = 0.65f + r.nextFloat() * 0.55f,
                driftAmp = 0.016f + r.nextFloat() * 0.025f,
                radius = 1.8f + r.nextFloat() * 2.6f,
                alpha = 0.30f + r.nextFloat() * 0.40f
            )
        }
    }

    val windFactor = (0.85 + (windSpeedKmh / 35.0)).toFloat().coerceIn(0.8f, 2.4f)
    val scrimBrush = remember {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to Color.Transparent,
                0.62f to Color(0x12070E19),
                1.0f to Color(0x46070E19)
            )
        )
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val t = clockState?.value ?: 0f

        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to topColorState.value,
                    0.50f to midColorState.value,
                    1.0f to botColorState.value
                )
            )
        )

        // Soft horizon halo anchored lower-center for atmospheric depth
        val horizonCenter = Offset(size.width * 0.50f, size.height * 0.44f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    palette.horizonGlow.copy(alpha = if (isDay) 0.28f else 0.18f),
                    Color.Transparent
                ),
                center = horizonCenter,
                radius = size.width * 0.95f
            ),
            radius = size.width * 0.95f,
            center = horizonCenter
        )

        // Single smooth drifting volumetric light sphere
        val driftX = 0.78f + 0.10f * sin(t * 0.21f)
        val driftY = 0.12f + 0.04f * cos(t * 0.17f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    palette.accent.copy(alpha = if (isDay) 0.18f else 0.10f),
                    Color.Transparent
                ),
                center = Offset(size.width * driftX, size.height * driftY),
                radius = size.width * 0.85f
            ),
            radius = size.width * 0.85f,
            center = Offset(size.width * driftX, size.height * driftY)
        )

        // Twinkling night stars
        if (!isDay && category in setOf(WeatherCategory.CLEAR, WeatherCategory.PARTLY_CLOUDY)) {
            for (star in stars) {
                val twinkle = if (animate) 0.62f + 0.38f * sin(t * 1.4f + star.phase) else 0.85f
                drawCircle(
                    color = Color.White.copy(alpha = (star.baseAlpha * twinkle).coerceIn(0f, 0.88f)),
                    radius = star.radius,
                    center = Offset(star.xFrac * size.width, star.yFrac * size.height)
                )
            }
        }

        // Clean volumetric sunlight
        if (isDay && category in setOf(WeatherCategory.CLEAR, WeatherCategory.PARTLY_CLOUDY)) {
            drawVolumetricSun(t, animate, category == WeatherCategory.CLEAR)
        }

        // Smooth lightweight drifting cloud/mist layers
        val cloudTint = when {
            category == WeatherCategory.THUNDERSTORM -> Color(0xFF070C14)
            category == WeatherCategory.FOG -> Color(0xFFDCE6EE)
            isDay -> Color(0xFFEAF2FA)
            else -> Color(0xFF9EB5CC)
        }
        val cloudMult = when (category) {
            WeatherCategory.CLEAR -> 0.35f
            WeatherCategory.PARTLY_CLOUDY -> 0.85f
            WeatherCategory.FOG -> 1.7f
            WeatherCategory.CLOUDY -> 1.35f
            WeatherCategory.THUNDERSTORM -> 1.5f
            else -> 1.05f
        }
        for (cloud in clouds) {
            val progress = ((cloud.xSeed + t * cloud.speed * windFactor * 0.35f) % 1.65f) - 0.32f
            val cx = progress * size.width
            val cy = cloud.yFrac * size.height
            val rx = cloud.radiusXFrac * size.width
            val ry = cloud.radiusYFrac * size.height
            drawOval(
                color = cloudTint.copy(alpha = (cloud.alpha * cloudMult).coerceAtMost(0.14f)),
                topLeft = Offset(cx - rx, cy - ry),
                size = Size(rx * 2f, ry * 2f)
            )
        }

        // Performant flat-color rain streaks angled by real wind speed
        if (category in setOf(
                WeatherCategory.DRIZZLE,
                WeatherCategory.RAIN,
                WeatherCategory.HEAVY_RAIN,
                WeatherCategory.THUNDERSTORM
            )
        ) {
            val count = when (category) {
                WeatherCategory.DRIZZLE -> 26
                WeatherCategory.RAIN -> 42
                else -> rainDrops.size
            }
            val slantRatio = ((windSpeedKmh / 130.0).toFloat()).coerceIn(0.08f, 0.32f)
            val rainColor = Color(0xFFD9EDFF)
            for (idx in 0 until count) {
                val drop = rainDrops[idx]
                val travel = (drop.ySeed + (t * drop.speed * 0.08f)) % 1.08f
                val y = (travel - 0.04f) * size.height
                val x = ((drop.xSeed + travel * slantRatio) % 1.15f - 0.05f) * size.width
                val dx = drop.length * slantRatio * 0.9f
                drawLine(
                    color = rainColor.copy(alpha = drop.alpha),
                    start = Offset(x, y),
                    end = Offset(x + dx, y + drop.length),
                    strokeWidth = drop.strokeWidth,
                    cap = StrokeCap.Round
                )
            }
        }

        // Subtle periodic sheet-lightning flash
        if (animate && category == WeatherCategory.THUNDERSTORM) {
            val cycle = t % 10f
            val flashAlpha = when {
                cycle in 0.0f..0.09f -> 0.16f * (1f - cycle / 0.09f)
                cycle in 0.17f..0.28f -> 0.10f * (1f - (cycle - 0.17f) / 0.11f)
                else -> 0f
            }
            if (flashAlpha > 0f) {
                drawRect(color = Color(0xFFDCEBFF).copy(alpha = flashAlpha))
            }
        }

        // Gentle wind-drifting snow
        if (category == WeatherCategory.SNOW) {
            for (flake in flakes) {
                val y = ((flake.ySeed + t * flake.speed * 0.1f) % 1.04f) * size.height
                val drift = sin(t * 1.1f + flake.xSeed * 10f) * flake.driftAmp * size.width
                val x = (flake.xSeed * size.width + drift + size.width) % size.width
                drawCircle(
                    color = Color.White.copy(alpha = flake.alpha),
                    radius = flake.radius,
                    center = Offset(x, y)
                )
            }
        }

        drawRect(brush = scrimBrush)
    }
}

private fun DrawScope.drawVolumetricSun(t: Float, animate: Boolean, isClear: Boolean) {
    val origin = Offset(size.width * 0.85f, size.height * 0.10f)
    val baseRadius = size.width * 0.56f
    val pulse = if (animate) 1f + 0.03f * sin(t * 0.4f) else 1f
    val coreAlpha = if (isClear) 0.24f else 0.14f

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFF3D9).copy(alpha = coreAlpha),
                Color(0xFFEED3A2).copy(alpha = coreAlpha * 0.35f),
                Color.Transparent
            ),
            center = origin,
            radius = baseRadius * pulse
        ),
        radius = baseRadius * pulse,
        center = origin
    )
}
