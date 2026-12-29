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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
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

/** Mutable draw-scope shader/path cache to guarantee zero per-frame allocations. */
private class SkyDrawCache {
    val reusablePath = Path()

    var lastTop: Color = Color.Unspecified
    var lastMid: Color = Color.Unspecified
    var lastBot: Color = Color.Unspecified
    var lastHor: Color = Color.Unspecified
    var lastHeight: Float = -1f
    var skyBrush: Brush? = null

    var lastCoronaRadius: Float = -1f
    var lastCoronaStrength: Float = -1f
    var sunCoronaBrush: Brush? = null

    var lastMoonRadius: Float = -1f
    var moonHaloBrush: Brush? = null

    var lastFlashRadius: Float = -1f
    var flashBrush: Brush? = null

    var lastMilkyRadius: Float = -1f
    var milkyBrush: Brush? = null

    var lastFogRadius: Float = -1f
    var fogBrush: Brush? = null

    var lastLegibilityHeight: Float = -1f
    var legibilityScrim: Brush? = null

    fun getSkyBrush(top: Color, mid: Color, bot: Color, hor: Color, height: Float): Brush {
        val current = skyBrush
        if (current != null &&
            top == lastTop &&
            mid == lastMid &&
            bot == lastBot &&
            hor == lastHor &&
            height == lastHeight
        ) {
            return current
        }
        lastTop = top
        lastMid = mid
        lastBot = bot
        lastHor = hor
        lastHeight = height
        return Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to top,
                0.46f to mid,
                0.82f to bot,
                1.0f to hor.copy(alpha = 0.92f)
            ),
            startY = 0f,
            endY = height
        ).also { skyBrush = it }
    }

    fun getSunCorona(radius: Float, rayStrength: Float): Brush {
        val current = sunCoronaBrush
        if (current != null &&
            kotlin.math.abs(radius - lastCoronaRadius) < 4f &&
            rayStrength == lastCoronaStrength
        ) {
            return current
        }
        lastCoronaRadius = radius
        lastCoronaStrength = rayStrength
        return Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFFCE6).copy(alpha = 0.44f * rayStrength),
                Color(0xFFFFE7A8).copy(alpha = 0.18f * rayStrength),
                Color(0xFFFFC978).copy(alpha = 0.05f * rayStrength),
                Color.Transparent
            ),
            center = Offset.Zero,
            radius = radius
        ).also { sunCoronaBrush = it }
    }

    fun getMoonHalo(radius: Float): Brush {
        val current = moonHaloBrush
        if (current != null && kotlin.math.abs(radius - lastMoonRadius) < 4f) return current
        lastMoonRadius = radius
        return Brush.radialGradient(
            colors = listOf(
                Color(0xFFEAF4FF).copy(alpha = 0.34f),
                Color(0xFF8BB8F0).copy(alpha = 0.12f),
                Color.Transparent
            ),
            center = Offset.Zero,
            radius = radius
        ).also { moonHaloBrush = it }
    }

    fun getFlashBrush(radius: Float): Brush {
        val current = flashBrush
        if (current != null && kotlin.math.abs(radius - lastFlashRadius) < 4f) return current
        lastFlashRadius = radius
        return Brush.radialGradient(
            colors = listOf(
                Color(0xFFD6EAFF).copy(alpha = 0.38f),
                Color(0xFF9AC5FF).copy(alpha = 0.14f),
                Color.Transparent
            ),
            center = Offset.Zero,
            radius = radius
        ).also { flashBrush = it }
    }

    fun getMilkyBrush(radius: Float): Brush {
        val current = milkyBrush
        if (current != null && kotlin.math.abs(radius - lastMilkyRadius) < 4f) return current
        lastMilkyRadius = radius
        return Brush.radialGradient(
            colors = listOf(
                Color(0xFF7AA7E8).copy(alpha = 0.14f),
                Color(0xFF476FA8).copy(alpha = 0.06f),
                Color.Transparent
            ),
            center = Offset.Zero,
            radius = radius
        ).also { milkyBrush = it }
    }

    fun getFogBrush(radius: Float): Brush {
        val current = fogBrush
        if (current != null && kotlin.math.abs(radius - lastFogRadius) < 4f) return current
        lastFogRadius = radius
        return Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.22f), Color.Transparent),
            center = Offset.Zero,
            radius = radius
        ).also { fogBrush = it }
    }

    fun getLegibilityScrim(height: Float): Brush {
        val current = legibilityScrim
        if (current != null && height == lastLegibilityHeight) return current
        lastLegibilityHeight = height
        return Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to Color(0x16001228),
                0.34f to Color.Transparent,
                1.0f to Color(0x2E000F22)
            ),
            startY = 0f,
            endY = height
        ).also { legibilityScrim = it }
    }
}

/**
 * High-performance living sky Canvas inspired by Apple Weather.
 * Uses cached Skia shaders, a reusable Path, and layered translucent circles
 * so every frame performs zero gradient/path allocations — keeping 60–120fps
 * silky smooth even on entry-level devices.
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
    sharedClock: State<Float>? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lowEnd = remember(context) { isConstrainedHardware(context) }
    val animate = remember(userReducedMotion, context) {
        !userReducedMotion && !isMotionConstrained(context)
    }

    val topColor = animateColorAsState(palette.skyTop, tween(1100), label = "skyTop")
    val midColor = animateColorAsState(palette.skyMiddle, tween(1100), label = "skyMid")
    val botColor = animateColorAsState(palette.skyBottom, tween(1100), label = "skyBot")
    val horizonColor = animateColorAsState(palette.horizonGlow, tween(1100), label = "skyHorizon")

    val ownClock = if (animate && sharedClock == null) {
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
    val clockState = sharedClock ?: ownClock

    val drawCache = remember { SkyDrawCache() }

    val rainDrops = remember(lowEnd) {
        val r = Random(42)
        val total = if (lowEnd) 46 else 84
        List(total) { idx ->
            val depth = when {
                idx < total * 0.4 -> 0.55f
                idx < total * 0.78 -> 0.92f
                else -> 1.45f
            }
            SkyRainDrop(
                xSeed = r.nextFloat(),
                ySeed = r.nextFloat(),
                speed = (0.85f + r.nextFloat() * 0.45f) * depth * 13f,
                length = (22f + r.nextFloat() * 38f) * depth,
                alpha = (0.14f + r.nextFloat() * 0.24f) * depth.coerceAtMost(1.1f),
                strokeWidth = 1.0f * depth,
                depth = depth
            )
        }
    }

    val glassDroplets = remember(lowEnd) {
        val r = Random(303)
        List(if (lowEnd) 8 else 12) {
            GlassDroplet(
                xFrac = 0.04f + r.nextFloat() * 0.92f,
                yFrac = 0.05f + r.nextFloat() * 0.85f,
                radius = 2.6f + r.nextFloat() * 4.2f,
                driftSpeed = 0.002f + r.nextFloat() * 0.004f,
                phase = r.nextFloat() * 10f
            )
        }
    }

    val clouds = remember(lowEnd) {
        val r = Random(77)
        val count = if (lowEnd) 5 else 7
        List(count) { idx ->
            val depth = if (idx < 2) 0.45f else if (idx < count - 2) 0.78f else 1.12f
            val puffCount = if (lowEnd) 4 else 5 + r.nextInt(2)
            val puffs = List(puffCount) { pIdx ->
                val spread = (pIdx.toFloat() / (puffCount - 1)) - 0.5f
                CloudPuff(
                    dxFrac = spread * 1.42f + (r.nextFloat() - 0.5f) * 0.14f,
                    dyFrac = (r.nextFloat() - 0.5f) * 0.24f - (if (pIdx in 1..puffCount - 2) 0.12f else 0f),
                    rFrac = 0.36f + r.nextFloat() * 0.24f + (if (pIdx in 1..puffCount - 2) 0.12f else 0f)
                )
            }
            VolumetricCloud(
                xSeed = r.nextFloat() * 1.4f,
                yFrac = 0.07f + idx * (0.48f / count) + (r.nextFloat() - 0.5f) * 0.04f,
                scale = (0.32f + r.nextFloat() * 0.22f) * (0.85f + depth * 0.30f),
                speed = (0.009f + r.nextFloat() * 0.011f) * depth,
                alpha = (0.09f + r.nextFloat() * 0.07f) * depth.coerceAtMost(1.05f),
                depth = depth,
                puffs = puffs
            )
        }
    }

    val stars = remember(lowEnd) {
        val r = Random(123)
        val starColors = listOf(
            Color(0xFFFFFFFF),
            Color(0xFFD6E9FF),
            Color(0xFFFFF0D4),
            Color(0xFFBFE0FF)
        )
        List(if (lowEnd) 56 else 88) { idx ->
            SkyStar(
                xFrac = r.nextFloat(),
                yFrac = r.nextFloat() * 0.62f,
                radius = 0.7f + r.nextFloat() * (if (idx % 14 == 0) 2.5f else 1.4f),
                phase = r.nextFloat() * (2f * PI.toFloat()),
                baseAlpha = 0.24f + r.nextFloat() * 0.68f,
                color = starColors[idx % starColors.size],
                depth = 0.4f + r.nextFloat() * 0.8f
            )
        }
    }

    val godRays = remember(lowEnd) {
        val count = if (lowEnd) 4 else 6
        List(count) { idx ->
            GodRay(
                baseAngleDeg = 108f + idx * (72f / count),
                widthDeg = 6.5f + (idx % 3) * 3.5f,
                lengthFrac = 0.90f + (idx % 2) * 0.30f,
                alpha = 0.045f + (idx % 3) * 0.016f,
                speed = 0.14f + idx * 0.03f
            )
        }
    }

    val flakes = remember(lowEnd) {
        val r = Random(99)
        List(if (lowEnd) 36 else 58) { idx ->
            val depth = if (idx % 3 == 0) 0.55f else if (idx % 3 == 1) 0.95f else 1.35f
            SkySnow(
                xSeed = r.nextFloat(),
                ySeed = r.nextFloat(),
                speed = (0.55f + r.nextFloat() * 0.55f) * depth,
                driftAmp = (0.018f + r.nextFloat() * 0.026f) * depth,
                radius = (1.6f + r.nextFloat() * 2.6f) * depth,
                alpha = (0.28f + r.nextFloat() * 0.44f) * depth.coerceAtMost(1f),
                depth = depth
            )
        }
    }

    val lightningBolts = remember {
        listOf(
            listOf(
                Offset(0.68f, 0.00f), Offset(0.64f, 0.09f), Offset(0.67f, 0.16f),
                Offset(0.59f, 0.27f), Offset(0.62f, 0.34f), Offset(0.54f, 0.47f)
            ),
            listOf(Offset(0.67f, 0.16f), Offset(0.73f, 0.23f), Offset(0.71f, 0.31f)),
            listOf(
                Offset(0.28f, 0.02f), Offset(0.32f, 0.12f), Offset(0.27f, 0.21f),
                Offset(0.34f, 0.33f), Offset(0.30f, 0.44f)
            ),
            listOf(Offset(0.27f, 0.21f), Offset(0.20f, 0.29f), Offset(0.18f, 0.37f))
        )
    }

    val windFactor = remember(windSpeedKmh) {
        (0.85 + (windSpeedKmh / 32.0)).toFloat().coerceIn(0.8f, 2.4f)
    }

    val bokehSpecs = remember {
        listOf(0.55f to 22f, 1.05f to 36f, 1.48f to 16f)
    }

    val isClearOrPartly = category == WeatherCategory.CLEAR || category == WeatherCategory.PARTLY_CLOUDY
    val isRaining = category == WeatherCategory.DRIZZLE ||
        category == WeatherCategory.RAIN ||
        category == WeatherCategory.HEAVY_RAIN ||
        category == WeatherCategory.THUNDERSTORM

    Canvas(modifier = modifier.fillMaxSize()) {
        val t = clockState?.value ?: 0f
        val tilt = tiltState?.value ?: Offset.Zero
        val scrollDim = scrollDimFraction?.value?.coerceIn(0f, 1f) ?: 0f
        val px = tilt.x * size.width * 0.055f
        val py = tilt.y * size.height * 0.032f

        // 1. Cached multi-stop atmospheric sky gradient
        drawRect(
            brush = drawCache.getSkyBrush(
                top = topColor.value,
                mid = midColor.value,
                bot = botColor.value,
                hor = horizonColor.value,
                height = size.height
            )
        )

        // 2. Daytime volumetric sun glow + soft crepuscular god-rays + tilt-reactive lens bokeh
        if (isDay && isClearOrPartly) {
            val sunPos = Offset(size.width * 0.86f - px * 0.7f, size.height * 0.03f - py * 0.6f)
            val pulse = if (animate) 1f + 0.03f * sin(t * 0.42f) else 1f
            val rayStrength = if (category == WeatherCategory.CLEAR) 1f else 0.55f
            val coronaR = size.width * 0.90f * pulse

            // Broad soft solar corona bloom (cached radial shader translated to sunPos)
            val coronaBrush = drawCache.getSunCorona(size.width * 0.90f, rayStrength)
            translate(left = sunPos.x, top = sunPos.y) {
                drawCircle(brush = coronaBrush, radius = coronaR, center = Offset.Zero)
            }

            // Rotating crepuscular god-rays (reuses a single Path, zero shader allocations)
            val rayPath = drawCache.reusablePath
            val rayColor = Color(0xFFFFF8DE)
            for (ray in godRays) {
                val sway = if (animate) sin(t * ray.speed + ray.baseAngleDeg) * 4.5f else 0f
                val angleRad = ((ray.baseAngleDeg + sway) * PI / 180.0).toFloat()
                val halfSpan = (ray.widthDeg * 0.5f * PI / 180.0).toFloat()
                val len = size.height * ray.lengthFrac
                val p1x = sunPos.x + cos(angleRad - halfSpan) * len
                val p1y = sunPos.y + sin(angleRad - halfSpan) * len
                val p2x = sunPos.x + cos(angleRad + halfSpan) * len
                val p2y = sunPos.y + sin(angleRad + halfSpan) * len
                rayPath.reset()
                rayPath.moveTo(sunPos.x, sunPos.y)
                rayPath.lineTo(p1x, p1y)
                rayPath.lineTo(p2x, p2y)
                rayPath.close()
                drawPath(
                    path = rayPath,
                    color = rayColor.copy(alpha = ray.alpha * rayStrength * 0.85f)
                )
            }

            // Soft lens flare bokeh orbs (zero shader allocations)
            val screenCenterX = size.width * 0.5f
            val screenCenterY = size.height * 0.45f
            val axisX = screenCenterX - sunPos.x
            val axisY = screenCenterY - sunPos.y
            for (idx in bokehSpecs.indices) {
                val (mult, rDp) = bokehSpecs[idx]
                val cx = sunPos.x + axisX * mult + px * (idx + 1) * 0.45f
                val cy = sunPos.y + axisY * mult + py * (idx + 1) * 0.35f
                val r = rDp.dp.toPx()
                drawCircle(
                    color = Color(0xFFAAD8FF).copy(alpha = 0.032f * rayStrength),
                    radius = r,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = Color(0xFFFFF4CC).copy(alpha = 0.052f * rayStrength),
                    radius = r * 0.56f,
                    center = Offset(cx, cy)
                )
            }
        }

        // 3. Nighttime Milky Way nebula, glowing moon halo, starfield & shooting star
        if (!isDay && isClearOrPartly) {
            val milkyR = size.width * 0.85f
            val milkyBrush = drawCache.getMilkyBrush(milkyR)
            val milkyCenter = Offset(size.width * 0.48f - px * 0.25f, size.height * 0.24f - py * 0.2f)
            rotate(degrees = -28f, pivot = Offset(size.width * 0.48f, size.height * 0.25f)) {
                translate(left = milkyCenter.x, top = milkyCenter.y) {
                    drawOval(
                        brush = milkyBrush,
                        topLeft = Offset(-size.width * 0.68f, -size.height * 0.20f),
                        size = Size(size.width * 1.36f, size.height * 0.40f)
                    )
                }
            }

            val moonCenter = Offset(size.width * 0.20f - px * 0.4f, size.height * 0.12f - py * 0.35f)
            val moonPulse = if (animate) 1f + 0.03f * sin(t * 0.35f) else 1f
            val moonBrush = drawCache.getMoonHalo(size.width * 0.44f)
            translate(left = moonCenter.x, top = moonCenter.y) {
                drawCircle(
                    brush = moonBrush,
                    radius = size.width * 0.44f * moonPulse,
                    center = Offset.Zero
                )
            }

            for (star in stars) {
                val twinkle = if (animate) 0.50f + 0.50f * sin(t * (1.1f + star.depth * 0.5f) + star.phase) else 0.85f
                val sx = (star.xFrac * size.width + px * star.depth * 0.6f + size.width) % size.width
                val sy = (star.yFrac * size.height + py * star.depth * 0.45f + size.height) % size.height
                if (star.radius > 1.9f) {
                    drawCircle(
                        color = star.color.copy(alpha = (star.baseAlpha * twinkle * 0.26f).coerceIn(0f, 0.32f)),
                        radius = star.radius * 3.0f,
                        center = Offset(sx, sy)
                    )
                }
                drawCircle(
                    color = star.color.copy(alpha = (star.baseAlpha * twinkle).coerceIn(0f, 0.95f)),
                    radius = star.radius,
                    center = Offset(sx, sy)
                )
            }

            if (animate) {
                val meteorCycle = t % 9.5f
                if (meteorCycle < 0.85f) {
                    val p = meteorCycle / 0.85f
                    val alpha = sin(p * PI.toFloat()).coerceIn(0f, 1f)
                    val headX = size.width * (0.14f + p * 0.72f)
                    val headY = size.height * (0.06f + p * 0.22f)
                    val tailX = headX - size.width * 0.20f
                    val tailY = headY - size.height * 0.06f
                    val midX = (headX + tailX) * 0.5f
                    val midY = (headY + tailY) * 0.5f
                    drawLine(
                        color = Color(0xFFD6EEFF).copy(alpha = alpha * 0.28f),
                        start = Offset(tailX, tailY),
                        end = Offset(midX, midY),
                        strokeWidth = 1.6f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color(0xFFD6EEFF).copy(alpha = alpha * 0.82f),
                        start = Offset(midX, midY),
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

        // 4. Sculpted volumetric multi-puff clouds (layered soft circles — 0 shader allocations)
        val cloudLitColor = when {
            category == WeatherCategory.THUNDERSTORM -> Color(0xFF394B63)
            category == WeatherCategory.FOG -> Color(0xFFF3F8FB)
            category == WeatherCategory.RAIN || category == WeatherCategory.HEAVY_RAIN -> Color(0xFF7D97B2)
            isDay -> Color(0xFFFFFFFF)
            else -> Color(0xFFA7C4E6)
        }
        val cloudMult = when (category) {
            WeatherCategory.CLEAR -> 0.42f
            WeatherCategory.PARTLY_CLOUDY -> 1.05f
            WeatherCategory.FOG -> 1.80f
            WeatherCategory.CLOUDY -> 1.50f
            WeatherCategory.THUNDERSTORM -> 1.60f
            WeatherCategory.HEAVY_RAIN -> 1.45f
            else -> 1.15f
        }
        for (cloud in clouds) {
            val progress = ((cloud.xSeed + t * cloud.speed * windFactor * 0.36f) % 1.82f) - 0.41f
            val baseCx = progress * size.width + px * cloud.depth * 1.15f
            val baseCy = cloud.yFrac * size.height + py * cloud.depth * 0.55f
            val cloudW = size.width * cloud.scale
            val alpha = (cloud.alpha * cloudMult).coerceAtMost(0.24f)
            drawVolumetricCloudFast(
                cx = baseCx,
                cy = baseCy,
                width = cloudW,
                puffs = cloud.puffs,
                color = cloudLitColor,
                alpha = alpha
            )
        }

        // 5. Layered fog ribbons (cached radial brush)
        if (category == WeatherCategory.FOG) {
            val fogR = size.width * 0.72f
            val fogBrush = drawCache.getFogBrush(fogR)
            for (i in 0..2) {
                val fogY = size.height * (0.22f + i * 0.22f)
                val drift = sin(t * (0.22f + i * 0.06f) + i) * size.width * 0.14f + px * (i + 1) * 0.3f
                translate(left = size.width * 0.5f + drift, top = fogY) {
                    drawOval(
                        brush = fogBrush,
                        topLeft = Offset(-size.width * 0.72f, -size.height * 0.09f),
                        size = Size(size.width * 1.44f, size.height * 0.18f)
                    )
                }
            }
        }

        // 6. Depth-layered wind-angled rain (zero shader allocations) + splashes + droplets
        if (isRaining) {
            val count = when (category) {
                WeatherCategory.DRIZZLE -> (rainDrops.size * 0.42f).toInt().coerceAtLeast(18)
                WeatherCategory.RAIN -> (rainDrops.size * 0.75f).toInt().coerceAtLeast(28)
                else -> rainDrops.size
            }
            val slantRatio = ((windSpeedKmh / 120.0).toFloat()).coerceIn(0.08f, 0.34f)
            val rainColor = Color(0xFFE6F4FF)
            val splashColor = Color(0xFFDDF0FF)
            for (idx in 0 until count) {
                val drop = rainDrops[idx]
                val travel = (drop.ySeed + (t * drop.speed * 0.082f)) % 1.12f
                val y = (travel - 0.06f) * size.height
                val x = ((drop.xSeed + travel * slantRatio) % 1.18f - 0.08f) * size.width + px * drop.depth * 0.5f
                val dx = drop.length * slantRatio * 0.92f
                val midX = x + dx * 0.48f
                val midY = y + drop.length * 0.48f
                drawLine(
                    color = rainColor.copy(alpha = drop.alpha * 0.35f),
                    start = Offset(x, y),
                    end = Offset(midX, midY),
                    strokeWidth = drop.strokeWidth * 0.85f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = rainColor.copy(alpha = drop.alpha),
                    start = Offset(midX, midY),
                    end = Offset(x + dx, y + drop.length),
                    strokeWidth = drop.strokeWidth,
                    cap = StrokeCap.Round
                )

                if (animate && !lowEnd && drop.depth > 1.2f && travel in 0.92f..0.99f) {
                    val sp = (travel - 0.92f) / 0.07f
                    val sr = 4f + sp * 14f
                    drawOval(
                        color = splashColor.copy(alpha = (1f - sp) * 0.30f),
                        topLeft = Offset(x + dx - sr, size.height * 0.90f - sr * 0.25f),
                        size = Size(sr * 2f, sr * 0.5f),
                        style = Stroke(width = 1.2f)
                    )
                }
            }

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

        // 7. Forked thunderstorm lightning (cached flash brush + single reusable Path)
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
                    val flashR = size.width * 0.85f
                    val flashBrush = drawCache.getFlashBrush(flashR)
                    translate(left = flashOrigin.x, top = flashOrigin.y) {
                        drawCircle(
                            brush = flashBrush,
                            radius = flashR,
                            center = Offset.Zero,
                            alpha = intensity
                        )
                    }

                    val boltSlices = if (isStrikeA) lightningBolts.subList(0, 2) else lightningBolts.subList(2, 4)
                    val boltPath = drawCache.reusablePath
                    boltSlices.forEachIndexed { sliceIdx, pts ->
                        boltPath.reset()
                        pts.forEachIndexed { i, pt ->
                            val ox = pt.x * size.width + px * 0.5f
                            val oy = pt.y * size.height
                            if (i == 0) boltPath.moveTo(ox, oy) else boltPath.lineTo(ox, oy)
                        }
                        drawPath(
                            path = boltPath,
                            color = Color(0xFFB3D7FF).copy(alpha = intensity * 0.45f),
                            style = Stroke(width = if (sliceIdx == 0) 9f else 5f, cap = StrokeCap.Round)
                        )
                        drawPath(
                            path = boltPath,
                            color = Color.White.copy(alpha = intensity * 0.92f),
                            style = Stroke(width = if (sliceIdx == 0) 2.6f else 1.4f, cap = StrokeCap.Round)
                        )
                    }
                }
            }
        }

        // 8. 3D Parallax Snowflakes (soft dual-circle bokeh — zero shader allocations)
        if (category == WeatherCategory.SNOW) {
            for (flake in flakes) {
                val y = ((flake.ySeed + t * flake.speed * 0.105f) % 1.05f) * size.height
                val drift = sin(t * (0.95f + flake.depth * 0.35f) + flake.xSeed * 12f) * flake.driftAmp * size.width
                val x = (flake.xSeed * size.width + drift + px * flake.depth * 0.85f + size.width) % size.width
                drawCircle(
                    color = Color.White.copy(alpha = flake.alpha * 0.28f),
                    radius = flake.radius * 2.0f,
                    center = Offset(x, y)
                )
                drawCircle(
                    color = Color.White.copy(alpha = flake.alpha * 0.90f),
                    radius = flake.radius * 0.95f,
                    center = Offset(x, y)
                )
            }
        }

        // 9. Legibility scrim + subtle scroll-reactive depth darkening
        drawRect(brush = drawCache.getLegibilityScrim(size.height))
        if (scrollDim > 0.01f) {
            drawRect(color = Color(0xFF041122).copy(alpha = scrollDim * 0.22f))
        }
    }
}

private fun DrawScope.drawVolumetricCloudFast(
    cx: Float,
    cy: Float,
    width: Float,
    puffs: List<CloudPuff>,
    color: Color,
    alpha: Float
) {
    val outer = color.copy(alpha = alpha * 0.36f)
    val core = color.copy(alpha = alpha * 0.44f)
    for (puff in puffs) {
        val px = cx + puff.dxFrac * width
        val py = cy + puff.dyFrac * width * 0.52f
        val pr = puff.rFrac * width
        drawCircle(color = outer, radius = pr, center = Offset(px, py))
        drawCircle(color = core, radius = pr * 0.62f, center = Offset(px, py - pr * 0.06f))
    }
}
