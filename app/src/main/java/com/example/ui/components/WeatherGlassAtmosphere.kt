package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import com.example.domain.model.WeatherCategory
import kotlin.math.sin
import kotlin.random.Random

data class WeatherAtmosphereState(
    val category: WeatherCategory = WeatherCategory.CLEAR,
    val isDay: Boolean = true,
    val reducedMotion: Boolean = false
)

val LocalWeatherAtmosphere = compositionLocalOf { WeatherAtmosphereState() }

private data class RimRainImpact(
    val xFrac: Float,
    val periodOffset: Float,
    val speed: Float,
    val maxWidth: Float
)

/**
 * Subtle draw-scope-only weather reaction on top of translucent glass card edges:
 * - Rain/Storm: delicate raindrops tapping & shimmering along the top glass rim
 * - Clear/Partly Cloudy Day: slow luminous sunlit sheen sweeping across the top bevel
 * - Storm: soft occasional electric rim glint
 */
@Composable
fun WeatherGlassRimOverlay(
    modifier: Modifier = Modifier,
    seed: Int = 17
) {
    val atmosphere = LocalWeatherAtmosphere.current
    val context = LocalContext.current
    val animate = remember(atmosphere.reducedMotion, context) {
        !atmosphere.reducedMotion && !isMotionConstrained(context)
    }
    if (!animate) return

    val isRaining = atmosphere.category in setOf(
        WeatherCategory.DRIZZLE,
        WeatherCategory.RAIN,
        WeatherCategory.HEAVY_RAIN,
        WeatherCategory.THUNDERSTORM
    )
    val isSunny = atmosphere.isDay && atmosphere.category in setOf(
        WeatherCategory.CLEAR,
        WeatherCategory.PARTLY_CLOUDY
    )
    val isStorm = atmosphere.category == WeatherCategory.THUNDERSTORM

    if (!isRaining && !isSunny) return

    val inf = rememberInfiniteTransition(label = "glassRimFx")
    val phase = inf.animateFloat(
        initialValue = 0f,
        targetValue = 20f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 20_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rimPhase"
    )

    val impacts = remember(seed) {
        val r = Random(seed)
        List(5) {
            RimRainImpact(
                xFrac = 0.08f + r.nextFloat() * 0.84f,
                periodOffset = r.nextFloat() * 4.5f,
                speed = 1.0f + r.nextFloat() * 0.55f,
                maxWidth = 10f + r.nextFloat() * 14f
            )
        }
    }

    Canvas(modifier = modifier) {
        val t = phase.value
        val w = size.width

        if (isSunny) {
            // Soft diagonal warm sunlit glint gliding across the top edge
            val sweep = ((t * 0.22f) % 2.4f) - 0.7f
            val gx = sweep * w
            val sheenHalf = w * 0.28f
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0xFFFFF7D6).copy(alpha = 0.42f),
                        Color.Transparent
                    ),
                    startX = gx - sheenHalf,
                    endX = gx + sheenHalf
                ),
                start = Offset((gx - sheenHalf).coerceAtLeast(0f), 1.2f),
                end = Offset((gx + sheenHalf).coerceAtMost(w), 1.2f),
                strokeWidth = 2.0f,
                cap = StrokeCap.Round
            )
        }

        if (isRaining) {
            // Delicate top-rim raindrop taps bursting gently sideways
            val dropColor = if (isStorm) Color(0xFFD6EEFF) else Color(0xFFE6F4FF)
            for (imp in impacts) {
                val local = ((t * imp.speed + imp.periodOffset) % 3.2f)
                if (local < 0.55f) {
                    val p = local / 0.55f
                    val alpha = sin(p * Math.PI).toFloat() * (if (atmosphere.category == WeatherCategory.DRIZZLE) 0.34f else 0.56f)
                    val cx = imp.xFrac * w
                    val spread = imp.maxWidth * p
                    drawLine(
                        color = dropColor.copy(alpha = alpha),
                        start = Offset((cx - spread).coerceAtLeast(4f), 1.2f),
                        end = Offset((cx + spread).coerceAtMost(w - 4f), 1.2f),
                        strokeWidth = 2.2f * (1f - p * 0.45f),
                        cap = StrokeCap.Round
                    )
                    // Tiny upward splash bead on early contact
                    if (p < 0.45f) {
                        val beadY = 1.6f + (1f - p / 0.45f) * 3.5f
                        drawCircle(
                            color = dropColor.copy(alpha = alpha * 0.9f),
                            radius = 1.6f,
                            center = Offset(cx, beadY)
                        )
                    }
                }
            }
        }

        if (isStorm) {
            // Subtle synchronized lightning glint on the top glass rim
            val cycle = t % 9.0f
            val glint = when {
                cycle in 0.0f..0.18f -> 0.50f * (1f - cycle / 0.18f)
                cycle in 4.2f..4.36f -> 0.40f * (1f - (cycle - 4.2f) / 0.16f)
                else -> 0f
            }
            if (glint > 0.02f) {
                drawLine(
                    color = Color(0xFFEAF5FF).copy(alpha = glint),
                    start = Offset(10f, 1.2f),
                    end = Offset(w - 10f, 1.2f),
                    strokeWidth = 2.0f,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}
