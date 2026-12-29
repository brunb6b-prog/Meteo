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
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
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

private data class SkyRainDrop(
    val xSeed: Float,
    val ySeed: Float,
    val speed: Float,
    val length: Float,
    val alpha: Float,
    val strokeWidth: Float,
    val depth: Float
)

private data class GlassDroplet(
    val xFrac: Float,
    val yFrac: Float,
    val radius: Float,
    val driftSpeed: Float,
    val phase: Float
)

private data class VolumetricCloud(
    val xSeed: Float,
    val yFrac: Float,
    val scale: Float,
    val speed: Float,
    val alpha: Float,
    val depth: Float,
    val puffs: List<CloudPuff>
)

private data class CloudPuff(
    val dxFrac: Float,
    val dyFrac: Float,
    val rFrac: Float
)

private data class SkyStar(
    val xFrac: Float,
    val yFrac: Float,
    val radius: Float,
    val phase: Float,
    val baseAlpha: Float,
    val color: Color,
    val depth: Float
)

private data class SkySnow(
    val xSeed: Float,
    val ySeed: Float,
    val speed: Float,
    val driftAmp: Float,
    val radius: Float,
    val alpha: Float,
    val depth: Float
)

private data class GodRay(
    val baseAngleDeg: Float,
    val widthDeg: Float,
    val lengthFrac: Float,
    val alpha: Float,
    val speed: Float
)

/**
 * Surreal, cinematic living sky Canvas inspired by Apple Weather.
 * Features device-tilt parallax, volumetric sculpted clouds, crepuscular god-rays,
 * lens bokeh, Milky Way & shooting stars, multi-depth rain with splashes & glass droplets,
 * forked thunderstorm lightning, heat haze, and scroll-reactive depth.
 * All animation and sensor values are read exclusively inside the draw scope.
 */
@Composable
fun AtmosphericBackground(
    category: WeatherCategory,
    isDay: Boolean,
    windSpeedKmh: Double,
    palette: AtmosphericPalette,
    userReducedMotion: Boolean,
    tiltState: State<Offset>? = null,
    scrollDimFraction: State<Float>? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val animate = remember(userReducedMotion, context) {
        !userReducedMotion && !isMotionConstrained(context)
    }

    val topColor = animateColorAsState(palette.skyTop, tween(1100), label = "skyTop")
    val midColor = animateColorAsState(palette.skyMiddle, tween(1100), label = "skyMid")
    val botColor = animateColorAsState(palette.skyBottom, tween(1100), label = "skyBot")
    val horizonColor = animateColorAsState(palette.horizonGlow, tween(1100), label = "skyHorizon")

    val clockState = if (animate) {
        val inf = rememberInfiniteTransition(label = "skyClock")
        inf.animateFloat(
            initialValue = 0f,
            targetValue = 120f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 120_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "skyTime"
        )
    } else null

    val rainDrops = remember {
        val r = Random(42)
        List(92) { idx ->
            val depth = when {
                idx < 36 -> 0.55f // Distant mist plane
                idx < 72 -> 0.92f // Mid sharp rain
                else -> 1.45f     // Foreground fast streaks
            }
            SkyRainDrop(
                xSeed = r.nextFloat(),
                ySeed = r.nextFloat(),
                speed = (0.85f + r.nextFloat() * 0.45f) * depth * 13f,
                length = (22f + r.nextFloat() * 38f) * depth,
                alpha = (0.12f + r.nextFloat() * 0.24f) * depth.coerceAtMost(1.1f),
                strokeWidth = 0.95f * depth,
                depth = depth
            )
        }
    }

    val glassDroplets = remember {
        val r = Random(303)
        List(14) {
            GlassDroplet(
                xFrac = 0.04f + r.nextFloat() * 0.92f,
                yFrac = 0.05f + r.nextFloat() * 0.85f,
                radius = 2.6f + r.nextFloat() * 4.4f,
                driftSpeed = 0.002f + r.nextFloat() * 0.004f,
                phase = r.nextFloat() * 10f
            )
        }
    }

    val clouds = remember {
        val r = Random(77)
        List(7) { idx ->
            val depth = if (idx < 3) 0.45f else if (idx < 5) 0.78f else 1.15f
            val puffCount = 5 + r.nextInt(3)
            val puffs = List(puffCount) { pIdx ->
                val spread = (pIdx.toFloat() / (puffCount - 1)) - 0.5f
                CloudPuff(
                    dxFrac = spread * 1.45f + (r.nextFloat() - 0.5f) * 0.14f,
                    dyFrac = (r.nextFloat() - 0.5f) * 0.26f - (if (pIdx in 1..puffCount - 2) 0.12f else 0f),
                    rFrac = 0.36f + r.nextFloat() * 0.26f + (if (pIdx in 1..puffCount - 2) 0.14f else 0f)
                )
            }
            VolumetricCloud(
                xSeed = r.nextFloat() * 1.4f,
                yFrac = 0.06f + idx * 0.078f + (r.nextFloat() - 0.5f) * 0.04f,
                scale = (0.32f + r.nextFloat() * 0.24f) * (0.85f + depth * 0.35f),
                speed = (0.009f + r.nextFloat() * 0.011f) * depth,
                alpha = (0.09f + r.nextFloat() * 0.08f) * depth.coerceAtMost(1.1f),
                depth = depth,
                puffs = puffs
            )
        }
    }

    val stars = remember {
        val r = Random(123)
        val starColors = listOf(
            Color(0xFFFFFFFF),
            Color(0xFFD6E9FF),
            Color(0xFFFFF0D4),
            Color(0xFFBFE0FF)
        )
        List(96) { idx ->
            SkyStar(
                xFrac = r.nextFloat(),
                yFrac = r.nextFloat() * 0.62f,
                radius = 0.7f + r.nextFloat() * (if (idx % 14 == 0) 2.6f else 1.5f),
                phase = r.nextFloat() * (2f * PI.toFloat()),
                baseAlpha = 0.24f + r.nextFloat() * 0.68f,
                color = starColors[idx % starColors.size],
                depth = 0.4f + r.nextFloat() * 0.8f
            )
        }
    }

    val godRays = remember {
        List(6) { idx ->
            GodRay(
                baseAngleDeg = 108f + idx * 14f,
                widthDeg = 6.5f + (idx % 3) * 3.5f,
                lengthFrac = 0.92f + (idx % 2) * 0.35f,
                alpha = 0.055f + (idx % 3) * 0.02f,
                speed = 0.14f + idx * 0.03f
            )
        }
    }

    val flakes = remember {
        val r = Random(99)
        List(64) { idx ->
            val depth = if (idx < 26) 0.55f else if (idx < 50) 0.95f else 1.38f
            SkySnow(
                xSeed = r.nextFloat(),
                ySeed = r.nextFloat(),
                speed = (0.55f + r.nextFloat() * 0.55f) * depth,
                driftAmp = (0.018f + r.nextFloat() * 0.028f) * depth,
                radius = (1.6f + r.nextFloat() * 2.8f) * depth,
                alpha = (0.28f + r.nextFloat() * 0.46f) * depth.coerceAtMost(1f),
                depth = depth
            )
        }
    }

    val lightningBolts = remember {
        listOf(
            // Forked bolt A
            listOf(
                Offset(0.68f, 0.00f), Offset(0.64f, 0.09f), Offset(0.67f, 0.16f),
                Offset(0.59f, 0.27f), Offset(0.62f, 0.34f), Offset(0.54f, 0.47f)
            ),
            // Forked branch A
            listOf(Offset(0.67f, 0.16f), Offset(0.73f, 0.23f), Offset(0.71f, 0.31f)),
            // Forked bolt B
            listOf(
                Offset(0.28f, 0.02f), Offset(0.32f, 0.12f), Offset(0.27f, 0.21f),
                Offset(0.34f, 0.33f), Offset(0.30f, 0.44f)
            ),
            // Forked branch B
            listOf(Offset(0.27f, 0.21f), Offset(0.20f, 0.29f), Offset(0.18f, 0.37f))
        )
    }

    val windFactor = (0.85 + (windSpeedKmh / 32.0)).toFloat().coerceIn(0.8f, 2.4f)
    val legibilityScrim = remember {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to Color(0x16001228),
                0.34f to Color.Transparent,
                1.0f to Color(0x2E000F22)
            )
        )
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val t = clockState?.value ?: 0f
        val tilt = tiltState?.value ?: Offset.Zero
        val scrollDim = scrollDimFraction?.value?.coerceIn(0f, 1f) ?: 0f
        val px = tilt.x * size.width * 0.055f
        val py = tilt.y * size.height * 0.032f

        // 1. Living multi-stop atmospheric sky gradient
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to topColor.value,
                    0.46f to midColor.value,
                    0.82f to botColor.value,
                    1.0f to horizonColor.value.copy(alpha = 0.92f)
                )
            )
        )

        // 2. Daytime volumetric sun + rotating crepuscular god-rays + tilt-reactive lens bokeh
        if (isDay && category in setOf(WeatherCategory.CLEAR, WeatherCategory.PARTLY_CLOUDY)) {
            val sunPos = Offset(size.width * 0.80f - px * 0.7f, size.height * 0.11f - py * 0.6f)
            val pulse = if (animate) 1f + 0.035f * sin(t * 0.42f) else 1f
            val rayStrength = if (category == WeatherCategory.CLEAR) 1f else 0.55f

            // Broad solar corona bloom
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFFCE6).copy(alpha = 0.58f * rayStrength),
                        Color(0xFFFFE7A8).copy(alpha = 0.22f * rayStrength),
                        Color(0xFFFFC978).copy(alpha = 0.06f * rayStrength),
                        Color.Transparent
                    ),
                    center = sunPos,
                    radius = size.width * 0.88f * pulse
                ),
                radius = size.width * 0.88f * pulse,
                center = sunPos
            )

            // Rotating crepuscular god-rays
            for (ray in godRays) {
                val sway = if (animate) sin(t * ray.speed + ray.baseAngleDeg) * 4.5f else 0f
                val angleRad = ((ray.baseAngleDeg + sway) * PI / 180.0).toFloat()
                val halfSpan = (ray.widthDeg * 0.5f * PI / 180.0).toFloat()
                val len = size.height * ray.lengthFrac
                val p1 = Offset(sunPos.x + cos(angleRad - halfSpan) * len, sunPos.y + sin(angleRad - halfSpan) * len)
                val p2 = Offset(sunPos.x + cos(angleRad + halfSpan) * len, sunPos.y + sin(angleRad + halfSpan) * len)
                val rayPath = Path().apply {
                    moveTo(sunPos.x, sunPos.y)
                    lineTo(p1.x, p1.y)
                    lineTo(p2.x, p2.y)
                    close()
                }
                drawPath(
                    path = rayPath,
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFFF8DE).copy(alpha = ray.alpha * rayStrength),
                            Color.Transparent
                        ),
                        center = sunPos,
                        radius = len
                    )
                )
            }

            // Crisp solar core
            drawCircle(
                color = Color(0xFFFFFEF4).copy(alpha = 0.72f * rayStrength),
                radius = 18.dp.toPx() * pulse,
                center = sunPos
            )

            // Subtle lens flare bokeh orbs opposite the sun reacting to phone tilt
            val screenCenter = Offset(size.width * 0.5f, size.height * 0.45f)
            val axis = screenCenter - sunPos
            val bokehSpecs = listOf(0.55f to 22f, 1.05f to 36f, 1.48f to 16f)
            bokehSpecs.forEachIndexed { idx, (mult, rDp) ->
                val orbCenter = sunPos + axis * mult + Offset(px * (idx + 1) * 0.45f, py * (idx + 1) * 0.35f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFFF4CC).copy(alpha = 0.08f * rayStrength),
                            Color(0xFFAAD8FF).copy(alpha = 0.05f * rayStrength),
                            Color.Transparent
                        ),
                        center = orbCenter,
                        radius = rDp.dp.toPx()
                    ),
                    radius = rDp.dp.toPx(),
                    center = orbCenter
                )
            }
        }

        // 3. Nighttime Milky Way nebula, glowing crescent moon halo, multi-color starfield & meteors
        if (!isDay && category in setOf(WeatherCategory.CLEAR, WeatherCategory.PARTLY_CLOUDY)) {
            // Subtle luminous Milky Way diagonal band
            rotate(degrees = -28f, pivot = Offset(size.width * 0.48f, size.height * 0.25f)) {
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF7AA7E8).copy(alpha = 0.14f),
                            Color(0xFF476FA8).copy(alpha = 0.06f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.48f - px * 0.25f, size.height * 0.24f - py * 0.2f),
                        radius = size.width * 0.85f
                    ),
                    topLeft = Offset(-size.width * 0.2f, size.height * 0.04f),
                    size = androidx.compose.ui.geometry.Size(size.width * 1.4f, size.height * 0.42f)
                )
            }

            // Moon ambient silver halo
            val moonCenter = Offset(size.width * 0.20f - px * 0.4f, size.height * 0.12f - py * 0.35f)
            val moonPulse = if (animate) 1f + 0.03f * sin(t * 0.35f) else 1f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFEAF4FF).copy(alpha = 0.34f),
                        Color(0xFF8BB8F0).copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = moonCenter,
                    radius = size.width * 0.44f * moonPulse
                ),
                radius = size.width * 0.44f * moonPulse,
                center = moonCenter
            )

            // Parallax twinkling starfield
            for (star in stars) {
                val twinkle = if (animate) 0.50f + 0.50f * sin(t * (1.1f + star.depth * 0.5f) + star.phase) else 0.85f
                val sx = (star.xFrac * size.width + px * star.depth * 0.6f + size.width) % size.width
                val sy = (star.yFrac * size.height + py * star.depth * 0.45f + size.height) % size.height
                if (star.radius > 1.9f) {
                    drawCircle(
                        color = star.color.copy(alpha = (star.baseAlpha * twinkle * 0.26f).coerceIn(0f, 0.32f)),
                        radius = star.radius * 3.1f,
                        center = Offset(sx, sy)
                    )
                }
                drawCircle(
                    color = star.color.copy(alpha = (star.baseAlpha * twinkle).coerceIn(0f, 0.95f)),
                    radius = star.radius,
                    center = Offset(sx, sy)
                )
            }

            // Occasional surreal shooting star streaking gracefully across the night sky
            if (animate) {
                val meteorCycle = t % 9.5f
                if (meteorCycle < 0.85f) {
                    val p = meteorCycle / 0.85f
                    val alpha = sin(p * PI.toFloat()).coerceIn(0f, 1f)
                    val headX = size.width * (0.14f + p * 0.72f)
                    val headY = size.height * (0.06f + p * 0.22f)
                    val tailX = headX - size.width * 0.20f
                    val tailY = headY - size.height * 0.06f
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(Color.Transparent, Color(0xFFD6EEFF).copy(alpha = alpha * 0.88f)),
                            start = Offset(tailX, tailY),
                            end = Offset(headX, headY)
                        ),
                        start = Offset(tailX, tailY),
                        end = Offset(headX, headY),
                        strokeWidth = 2.2f,
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = alpha),
                        radius = 2.8f,
                        center = Offset(headX, headY)
                    )
                }
            }
        }

        // 4. Sculpted volumetric multi-puff clouds with real wind drift & tilt parallax
        val cloudLitColor = when {
            category == WeatherCategory.THUNDERSTORM -> Color(0xFF394B63)
            category == WeatherCategory.FOG -> Color(0xFFF3F8FB)
            category in setOf(WeatherCategory.RAIN, WeatherCategory.HEAVY_RAIN) -> Color(0xFF7D97B2)
            isDay -> Color(0xFFFFFFFF)
            else -> Color(0xFFA7C4E6)
        }
        val cloudMult = when (category) {
            WeatherCategory.CLEAR -> 0.42f
            WeatherCategory.PARTLY_CLOUDY -> 1.05f
            WeatherCategory.FOG -> 1.85f
            WeatherCategory.CLOUDY -> 1.55f
            WeatherCategory.THUNDERSTORM -> 1.65f
            WeatherCategory.HEAVY_RAIN -> 1.5f
            else -> 1.15f
        }
        for (cloud in clouds) {
            val progress = ((cloud.xSeed + t * cloud.speed * windFactor * 0.36f) % 1.82f) - 0.41f
            val baseCx = progress * size.width + px * cloud.depth * 1.15f
            val baseCy = cloud.yFrac * size.height + py * cloud.depth * 0.55f
            val cloudW = size.width * cloud.scale
            val alpha = (cloud.alpha * cloudMult).coerceAtMost(0.28f)
            drawVolumetricCloud(
                cx = baseCx,
                cy = baseCy,
                width = cloudW,
                puffs = cloud.puffs,
                color = cloudLitColor,
                alpha = alpha
            )
        }

        // 5. Layered fog ribbons
        if (category == WeatherCategory.FOG) {
            for (i in 0..3) {
                val fogY = size.height * (0.20f + i * 0.19f)
                val drift = sin(t * (0.22f + i * 0.06f) + i) * size.width * 0.14f + px * (i + 1) * 0.3f
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.22f), Color.Transparent),
                        center = Offset(size.width * 0.5f + drift, fogY),
                        radius = size.width * 0.72f
                    ),
                    topLeft = Offset(-size.width * 0.22f + drift, fogY - size.height * 0.09f),
                    size = androidx.compose.ui.geometry.Size(size.width * 1.44f, size.height * 0.18f)
                )
            }
        }

        // 6. Depth-layered wind-angled rain + lower splashes + shimmering glass droplets
        val isRaining = category in setOf(
            WeatherCategory.DRIZZLE,
            WeatherCategory.RAIN,
            WeatherCategory.HEAVY_RAIN,
            WeatherCategory.THUNDERSTORM
        )
        if (isRaining) {
            val count = when (category) {
                WeatherCategory.DRIZZLE -> 34
                WeatherCategory.RAIN -> 64
                else -> rainDrops.size
            }
            val slantRatio = ((windSpeedKmh / 120.0).toFloat()).coerceIn(0.08f, 0.34f)
            for (idx in 0 until count) {
                val drop = rainDrops[idx]
                val travel = (drop.ySeed + (t * drop.speed * 0.082f)) % 1.12f
                val y = (travel - 0.06f) * size.height
                val x = ((drop.xSeed + travel * slantRatio) % 1.18f - 0.08f) * size.width + px * drop.depth * 0.5f
                val dx = drop.length * slantRatio * 0.92f
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0xFFE6F4FF).copy(alpha = drop.alpha)
                        ),
                        start = Offset(x, y),
                        end = Offset(x + dx, y + drop.length)
                    ),
                    start = Offset(x, y),
                    end = Offset(x + dx, y + drop.length),
                    strokeWidth = drop.strokeWidth,
                    cap = StrokeCap.Round
                )

                // Micro splash ripple on foreground drops hitting bottom sky plane
                if (animate && drop.depth > 1.2f && travel in 0.92f..0.99f) {
                    val sp = (travel - 0.92f) / 0.07f
                    val sr = (4f + sp * 14f)
                    drawOval(
                        color = Color(0xFFDDF0FF).copy(alpha = (1f - sp) * 0.32f),
                        topLeft = Offset(x + dx - sr, size.height * 0.90f - sr * 0.25f),
                        size = androidx.compose.ui.geometry.Size(sr * 2f, sr * 0.5f),
                        style = Stroke(width = 1.2f)
                    )
                }
            }

            // Delicate glass condensation droplets clinging softly along the viewport
            for (drop in glassDroplets) {
                val y = ((drop.yFrac + (if (animate) t * drop.driftSpeed else 0f)) % 1.0f) * size.height
                val wobble = if (animate) sin(t * 0.9f + drop.phase) * 2.5f else 0f
                val x = drop.xFrac * size.width + wobble + px * 0.18f
                drawCircle(
                    color = Color.White.copy(alpha = 0.09f),
                    radius = drop.radius,
                    center = Offset(x, y)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.32f),
                    radius = drop.radius * 0.36f,
                    center = Offset(x - drop.radius * 0.28f, y - drop.radius * 0.28f)
                )
            }
        }

        // 7. Authentic branching forked thunderstorm lightning + cloud belly bloom
        if (animate && category == WeatherCategory.THUNDERSTORM) {
            val cycle = t % 9.0f
            val isStrikeA = cycle in 0.0f..0.24f
            val isStrikeB = cycle in 4.2f..4.42f
            if (isStrikeA || isStrikeB) {
                val localT = if (isStrikeA) cycle / 0.24f else (cycle - 4.2f) / 0.22f
                val intensity = when {
                    localT < 0.25f -> 1f - localT * 1.4f
                    localT < 0.45f -> 0.15f
                    localT < 0.72f -> 0.9f * (1f - (localT - 0.45f) / 0.27f)
                    else -> 0f
                }.coerceIn(0f, 1f)

                if (intensity > 0.02f) {
                    val flashOrigin = if (isStrikeA) Offset(size.width * 0.65f, size.height * 0.16f)
                    else Offset(size.width * 0.30f, size.height * 0.14f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFD6EAFF).copy(alpha = intensity * 0.38f),
                                Color(0xFF9AC5FF).copy(alpha = intensity * 0.14f),
                                Color.Transparent
                            ),
                            center = flashOrigin,
                            radius = size.width * 0.85f
                        ),
                        radius = size.width * 0.85f,
                        center = flashOrigin
                    )

                    val boltSlices = if (isStrikeA) lightningBolts.subList(0, 2) else lightningBolts.subList(2, 4)
                    boltSlices.forEachIndexed { sliceIdx, pts ->
                        val boltPath = Path().apply {
                            pts.forEachIndexed { i, pt ->
                                val o = Offset(pt.x * size.width + px * 0.5f, pt.y * size.height)
                                if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y)
                            }
                        }
                        // Soft electric outer glow
                        drawPath(
                            path = boltPath,
                            color = Color(0xFFB3D7FF).copy(alpha = intensity * 0.45f),
                            style = Stroke(width = if (sliceIdx == 0) 9f else 5f, cap = StrokeCap.Round)
                        )
                        // Blinding white core
                        drawPath(
                            path = boltPath,
                            color = Color.White.copy(alpha = intensity * 0.92f),
                            style = Stroke(width = if (sliceIdx == 0) 2.6f else 1.4f, cap = StrokeCap.Round)
                        )
                    }
                }
            }
        }

        // 8. 3D Parallax Snowflakes with luminous bokeh halos
        if (category == WeatherCategory.SNOW) {
            for (flake in flakes) {
                val y = ((flake.ySeed + t * flake.speed * 0.105f) % 1.05f) * size.height
                val drift = sin(t * (0.95f + flake.depth * 0.35f) + flake.xSeed * 12f) * flake.driftAmp * size.width
                val x = (flake.xSeed * size.width + drift + px * flake.depth * 0.85f + size.width) % size.width
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = flake.alpha), Color.Transparent),
                        center = Offset(x, y),
                        radius = flake.radius * 2.1f
                    ),
                    radius = flake.radius * 2.1f,
                    center = Offset(x, y)
                )
            }
        }

        // 9. Legibility scrim + subtle scroll-reactive depth darkening behind frosted modules
        drawRect(brush = legibilityScrim)
        if (scrollDim > 0.01f) {
            drawRect(color = Color(0xFF041122).copy(alpha = scrollDim * 0.22f))
        }
    }
}

private fun DrawScope.drawVolumetricCloud(
    cx: Float,
    cy: Float,
    width: Float,
    puffs: List<CloudPuff>,
    color: Color,
    alpha: Float
) {
    for (puff in puffs) {
        val px = cx + puff.dxFrac * width
        val py = cy + puff.dyFrac * width * 0.52f
        val pr = puff.rFrac * width
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    color.copy(alpha = alpha),
                    color.copy(alpha = alpha * 0.34f),
                    Color.Transparent
                ),
                center = Offset(px, py),
                radius = pr
            ),
            radius = pr,
            center = Offset(px, py)
        )
    }
}
