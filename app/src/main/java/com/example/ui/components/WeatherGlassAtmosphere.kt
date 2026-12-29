package com.example.ui.components

import android.app.ActivityManager
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import com.example.domain.model.WeatherCategory
import kotlin.math.sin
import kotlin.random.Random

data class WeatherAtmosphereState(
    val category: WeatherCategory = WeatherCategory.CLEAR,
    val isDay: Boolean = true,
    val reducedMotion: Boolean = false,
    val sharedClock: State<Float>? = null,
    val enableRimFx: Boolean = true
)

val LocalWeatherAtmosphere = compositionLocalOf { WeatherAtmosphereState() }

/**
 * Lightweight hardware capability check (zero permissions) to gently trim
 * particle counts and decorative shimmer on entry-level / low-RAM devices.
 */
fun isConstrainedHardware(context: Context): Boolean {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val lowRam = am?.isLowRamDevice == true
    val memClass = am?.memoryClass ?: 256
    val cores = Runtime.getRuntime().availableProcessors()
    return lowRam || memClass <= 192 || cores <= 4
}

private data class RimRainImpact(
    val xFrac: Float,
    val periodOffset: Float,
    val speed: Float,
    val maxWidth: Float
)

/**
 * Lightweight draw-scope-only weather rim effect driven by ONE shared clock
 * inside [WeatherAtmosphereState] — zero per-card infinite transitions and
 * zero per-frame Brush allocations.
 */
@Composable
fun WeatherGlassRimOverlay(
    modifier: Modifier = Modifier,
    seed: Int = 17
) {
    val atmosphere = LocalWeatherAtmosphere.current
    if (!atmosphere.enableRimFx || atmosphere.reducedMotion) return
    val clock = atmosphere.sharedClock ?: return

    val context = LocalContext.current
    val lowEnd = remember(context) { isConstrainedHardware(context) }
    if (lowEnd) return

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

    val impacts = remember(seed) {
        val r = Random(seed)
        List(3) {
            RimRainImpact(
                xFrac = 0.12f + r.nextFloat() * 0.76f,
                periodOffset = r.nextFloat() * 4.5f,
                speed = 1.0f + r.nextFloat() * 0.45f,
                maxWidth = 9f + r.nextFloat() * 11f
            )
        }
    }

    val sunGlintOuter = remember { Color(0xFFFFF7D6).copy(alpha = 0.14f) }
    val sunGlintCore = remember { Color(0xFFFFF7D6).copy(alpha = 0.34f) }

    Canvas(modifier = modifier) {
        val t = clock.value
        val w = size.width

        if (isSunny && w > 24f) {
            // Soft multi-segment warm sunlit glint gliding across the top bevel (0 Brush allocations)
            val sweep = ((t * 0.22f) % 2.8f) - 0.8f
            val gx = sweep * w
            val half = w * 0.24f
            val outerStart = (gx - half).coerceIn(0f, w)
            val outerEnd = (gx + half).coerceIn(0f, w)
            if (outerEnd > outerStart) {
                drawLine(
                    color = sunGlintOuter,
                    start = Offset(outerStart, 1.2f),
                    end = Offset(outerEnd, 1.2f),
                    strokeWidth = 2.0f,
                    cap = StrokeCap.Round
                )
            }
            val innerHalf = half * 0.42f
            val innerStart = (gx - innerHalf).coerceIn(0f, w)
            val innerEnd = (gx + innerHalf).coerceIn(0f, w)
            if (innerEnd > innerStart) {
                drawLine(
                    color = sunGlintCore,
                    start = Offset(innerStart, 1.2f),
                    end = Offset(innerEnd, 1.2f),
                    strokeWidth = 2.0f,
                    cap = StrokeCap.Round
                )
            }
        }

        if (isRaining && w > 24f) {
            val dropColor = if (isStorm) Color(0xFFD6EEFF) else Color(0xFFE6F4FF)
            val maxAlpha = if (atmosphere.category == WeatherCategory.DRIZZLE) 0.30f else 0.50f
            for (imp in impacts) {
                val local = ((t * imp.speed + imp.periodOffset) % 3.4f)
                if (local < 0.50f) {
                    val p = local / 0.50f
                    val alpha = sin(p * Math.PI).toFloat() * maxAlpha
                    val cx = imp.xFrac * w
                    val spread = imp.maxWidth * p
                    drawLine(
                        color = dropColor.copy(alpha = alpha),
                        start = Offset((cx - spread).coerceAtLeast(4f), 1.2f),
                        end = Offset((cx + spread).coerceAtMost(w - 4f), 1.2f),
                        strokeWidth = 2.0f * (1f - p * 0.4f),
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        if (isStorm && w > 24f) {
            val cycle = t % 9.0f
            val glint = when {
                cycle in 0.0f..0.18f -> 0.46f * (1f - cycle / 0.18f)
                cycle in 4.2f..4.36f -> 0.36f * (1f - (cycle - 4.2f) / 0.16f)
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
