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
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.domain.model.LightPhase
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

    var lastCloudColor: Color = Color.Unspecified
    var lastCloudRadius: Float = -1f
    var cloudVeilBrush: Brush? = null

    var lastCoronaRadius: Float = -1f
    var lastCoronaStrength: Float = -1f
    var sunCoronaBrush: Brush? = null

    var lastSunCoreRadius: Float = -1f
    var sunCoreBrush: Brush? = null

    var lastMoonRadius: Float = -1f
    var moonHaloBrush: Brush? = null

    var lastFlashRadius: Float = -1f
    var flashBrush: Brush? = null

    var lastFogRadius: Float = -1f
    var fogBrush: Brush? = null

    var lastLegibilityHeight: Float = -1f
    var legibilityScrim: Brush? = null

    var lastHorizonColor: Color = Color.Unspecified
    var lastHorizonWidth: Float = -1f
    var lastHorizonHeight: Float = -1f
    var horizonBloomBrush: Brush? = null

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

    fun getCloudVeil(color: Color, radius: Float): Brush {
        val current = cloudVeilBrush
        if (current != null && color == lastCloudColor && kotlin.math.abs(radius - lastCloudRadius) < 6f) {
            return current
        }
        lastCloudColor = color
        lastCloudRadius = radius
        return Brush.radialGradient(
            colors = listOf(
                color.copy(alpha = 0.20f),
                color.copy(alpha = 0.08f),
                Color.Transparent
            ),
            center = Offset.Zero,
            radius = radius
        ).also { cloudVeilBrush = it }
    }

    fun getHorizonBloom(color: Color, width: Float, height: Float): Brush {
        val current = horizonBloomBrush
        if (current != null && color == lastHorizonColor && width == lastHorizonWidth && height == lastHorizonHeight) {
            return current
        }
        lastHorizonColor = color
        lastHorizonWidth = width
        lastHorizonHeight = height
        return Brush.radialGradient(
            colors = listOf(
                color.copy(alpha = 0.40f),
                color.copy(alpha = 0.16f),
                Color.Transparent
            ),
            center = Offset(width * 0.5f, height * 0.44f),
            radius = width * 0.92f
        ).also { horizonBloomBrush = it }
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
                Color(0xFFFFFBE2).copy(alpha = 0.62f * rayStrength),
                Color(0xFFFFE5A0).copy(alpha = 0.26f * rayStrength),
                Color(0xFFFFC770).copy(alpha = 0.08f * rayStrength),
                Color.Transparent
            ),
            center = Offset.Zero,
            radius = radius
        ).also { sunCoronaBrush = it }
    }

    fun getSunCore(radius: Float): Brush {
        val current = sunCoreBrush
        if (current != null && kotlin.math.abs(radius - lastSunCoreRadius) < 2f) return current
        lastSunCoreRadius = radius
        return Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFFFFF),
                Color(0xFFFFF6D1).copy(alpha = 0.90f),
                Color(0xFFFFDF8E).copy(alpha = 0.28f),
                Color.Transparent
            ),
            center = Offset.Zero,
            radius = radius
        ).also { sunCoreBrush = it }
    }

    fun getMoonHalo(radius: Float): Brush {
        val current = moonHaloBrush
        if (current != null && kotlin.math.abs(radius - lastMoonRadius) < 4f) return current
        lastMoonRadius = radius
        return Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFFAF0).copy(alpha = 0.28f),
                Color(0xFFC9D8EE).copy(alpha = 0.11f),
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
                Color(0xFFFFF4DC).copy(alpha = 0.42f),
                Color(0xFFFFD8A3).copy(alpha = 0.18f),
                Color.Transparent
            ),
            center = Offset.Zero,
            radius = radius
        ).also { flashBrush = it }
    }

    fun getFogBrush(radius: Float): Brush {
        val current = fogBrush
        if (current != null && kotlin.math.abs(radius - lastFogRadius) < 4f) return current
        lastFogRadius = radius
        return Brush.radialGradient(
            colors = listOf(Color(0xFFF6F2EA).copy(alpha = 0.24f), Color.Transparent),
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
                0.0f to Color(0x26000D1E),
                0.28f to Color(0x0C000F22),
                0.68f to Color(0x16001024),
                1.0f to Color(0x3A000D1E)
            ),
            startY = 0f,
            endY = height
        ).also { legibilityScrim = it }
    }
}

/**
 * Pure procedural atmospheric sky background rendered with smooth multi-stop gradients
 * and delicate drifting Canvas weather layers: soft cloud veil washes, warm sun aura +
 * drifting rays, moonlight glow + stars, slanted rain streaks + soft ripples, mist, snow,
 * and calm pearl-amber storm cloud flashes — zero photographic/raster sky wallpapers.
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
    lightPhase: LightPhase = if (isDay) LightPhase.DAY else LightPhase.NIGHT,
    sunProgress: Float? = null,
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
        val total = if (lowEnd) 50 else 92
        List(total) { idx ->
            val depth = when {
                idx < total * 0.42 -> 0.52f
                idx < total * 0.78 -> 0.92f
                else -> 1.44f
            }
            SkyRainDrop(
                xSeed = r.nextFloat(),
                ySeed = r.nextFloat(),
                speed = (0.88f + r.nextFloat() * 0.46f) * depth * 13.0f,
                length = (24f + r.nextFloat() * 40f) * depth,
                alpha = (0.12f + r.nextFloat() * 0.22f) * depth.coerceAtMost(1.08f),
                strokeWidth = 0.88f * depth,
                depth = depth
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
        List(if (lowEnd) 36 else 64) { idx ->
            SkyStar(
                xFrac = r.nextFloat(),
                yFrac = r.nextFloat() * 0.58f,
                radius = 0.7f + r.nextFloat() * (if (idx % 12 == 0) 2.2f else 1.3f),
                phase = r.nextFloat() * (2f * PI.toFloat()),
                baseAlpha = 0.22f + r.nextFloat() * 0.65f,
                color = starColors[idx % starColors.size],
                depth = 0.4f + r.nextFloat() * 0.8f
            )
        }
    }

    val godRays = remember(lowEnd) {
        val count = if (lowEnd) 5 else 7
        List(count) { idx ->
            GodRay(
                baseAngleDeg = 104f + idx * (78f / count),
                widthDeg = 6.0f + (idx % 3) * 3.8f,
                lengthFrac = 0.92f + (idx % 2) * 0.28f,
                alpha = 0.050f + (idx % 3) * 0.018f,
                speed = 0.14f + idx * 0.03f
            )
        }
    }

    val flakes = remember(lowEnd) {
        val r = Random(99)
        List(if (lowEnd) 38 else 64) { idx ->
            val depth = if (idx % 3 == 0) 0.55f else if (idx % 3 == 1) 0.95f else 1.35f
            SkySnow(
                xSeed = r.nextFloat(),
                ySeed = r.nextFloat(),
                speed = (0.55f + r.nextFloat() * 0.55f) * depth,
                driftAmp = (0.018f + r.nextFloat() * 0.026f) * depth,
                radius = (1.6f + r.nextFloat() * 2.8f) * depth,
                alpha = (0.30f + r.nextFloat() * 0.46f) * depth.coerceAtMost(1f),
                depth = depth
            )
        }
    }

    // Natural multi-fork lightning paths (trunk + realistic sub-branches)
    val lightningStrikeA = remember {
        listOf(
            listOf(
                Offset(0.68f, 0.00f), Offset(0.65f, 0.07f), Offset(0.69f, 0.12f),
                Offset(0.61f, 0.20f), Offset(0.64f, 0.26f), Offset(0.57f, 0.35f),
                Offset(0.60f, 0.42f), Offset(0.52f, 0.54f)
            ),
            listOf(Offset(0.69f, 0.12f), Offset(0.75f, 0.19f), Offset(0.73f, 0.26f), Offset(0.79f, 0.33f)),
            listOf(Offset(0.61f, 0.20f), Offset(0.54f, 0.25f), Offset(0.51f, 0.33f)),
            listOf(Offset(0.64f, 0.26f), Offset(0.70f, 0.34f), Offset(0.68f, 0.41f))
        )
    }
    val lightningStrikeB = remember {
        listOf(
            listOf(
                Offset(0.28f, 0.00f), Offset(0.31f, 0.09f), Offset(0.26f, 0.17f),
                Offset(0.33f, 0.26f), Offset(0.29f, 0.35f), Offset(0.35f, 0.46f)
            ),
            listOf(Offset(0.26f, 0.17f), Offset(0.19f, 0.24f), Offset(0.16f, 0.33f)),
            listOf(Offset(0.33f, 0.26f), Offset(0.40f, 0.32f), Offset(0.42f, 0.39f))
        )
    }

    val bokehSpecs = remember {
        listOf(0.52f to 22f, 0.98f to 36f, 1.46f to 18f)
    }

    val isClearOrPartly = category == WeatherCategory.CLEAR || category == WeatherCategory.PARTLY_CLOUDY
    val isRaining = category == WeatherCategory.DRIZZLE ||
        category == WeatherCategory.RAIN ||
        category == WeatherCategory.HEAVY_RAIN ||
        category == WeatherCategory.THUNDERSTORM

    val hasCloudVeil = category != WeatherCategory.CLEAR

    Box(modifier = modifier.fillMaxSize()) {
        // 0. Smooth multi-stop atmospheric gradient backdrop
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = drawCache.getSkyBrush(
                    top = topColor.value,
                    mid = midColor.value,
                    bot = botColor.value,
                    hor = horizonColor.value,
                    height = size.height
                )
            )
        }

        // 1. Dynamic atmospheric overlays (soft cloud veils, sun glow, moon aura, rain, storm flash, fog, snow, scrim)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // Keep layer isolated so continuous sky animation stays lightweight on the GPU
                    alpha = 1f
                }
        ) {
            val t = clockState?.value ?: 0f
            val tilt = tiltState?.value ?: Offset.Zero
            val scrollDim = scrollDimFraction?.value?.coerceIn(0f, 1f) ?: 0f
            val px = tilt.x * size.width * 0.055f
            val py = tilt.y * size.height * 0.032f

            // Subtle breathing ambient depth wash matching the active sky palette
            val ambientBloomAlpha = when (lightPhase) {
                LightPhase.DAWN, LightPhase.GOLDEN_HOUR, LightPhase.DUSK -> 0.22f
                LightPhase.NIGHT -> 0.08f
                LightPhase.DAY -> 0.14f
            }
            if (ambientBloomAlpha > 0f) {
                drawRect(
                    brush = drawCache.getHorizonBloom(horizonColor.value, size.width, size.height),
                    alpha = ambientBloomAlpha * 2.2f
                )
            }

            // Ultra-soft procedural cloud veil washes (no photo/raster edges)
            if (hasCloudVeil) {
                val veilTone = when {
                    category == WeatherCategory.THUNDERSTORM -> Color(0xFFB5BFC9)
                    !isDay -> Color(0xFF9EB4CC)
                    category == WeatherCategory.RAIN ||
                        category == WeatherCategory.HEAVY_RAIN ||
                        category == WeatherCategory.DRIZZLE -> Color(0xFFC2D0D9)
                    else -> Color(0xFFF2F0EC)
                }
                val veilStrength = when (category) {
                    WeatherCategory.PARTLY_CLOUDY -> 0.55f
                    WeatherCategory.THUNDERSTORM -> 0.62f
                    WeatherCategory.CLOUDY, WeatherCategory.FOG -> 0.90f
                    else -> 0.78f
                }
                val veilRadius = size.width * 0.68f
                val veilBrush = drawCache.getCloudVeil(veilTone, veilRadius)
                val veilCount = if (category == WeatherCategory.PARTLY_CLOUDY) 2 else 3
                for (i in 0 until veilCount) {
                    val baseY = size.height * (0.14f + i * 0.19f)
                    val sway = if (animate) {
                        sin(t * (0.14f + i * 0.04f) + i * 1.9f) * size.width * 0.18f
                    } else {
                        (i - 1) * size.width * 0.10f
                    }
                    val cx = size.width * (0.28f + (i % 2) * 0.44f) + sway + px * (0.35f + i * 0.12f)
                    translate(left = cx, top = baseY + py * 0.25f) {
                        drawOval(
                            brush = veilBrush,
                            topLeft = Offset(-veilRadius, -size.height * 0.11f),
                            size = Size(veilRadius * 2f, size.height * 0.22f),
                            alpha = veilStrength * (if (i == 0) 0.92f else 0.68f)
                        )
                    }
                }
            }

            // 2A. Soft daytime sun glow + corona + crepuscular rays + subtle motes
            if (isDay && isClearOrPartly) {
                val p = (sunProgress ?: 0.65f).coerceIn(0f, 1f)
                val sunXFrac = if (sunProgress != null) 0.14f + p * 0.72f else 0.87f
                val sunArcLift = sin(p * PI.toFloat()).coerceIn(0f, 1f)
                val sunYFrac = if (sunProgress != null) 0.30f - sunArcLift * 0.23f else 0.06f
                val sunPos = Offset(size.width * sunXFrac - px * 0.7f, size.height * sunYFrac - py * 0.6f)
                val pulse = if (animate) 1f + 0.035f * sin(t * 0.42f) else 1f
                val rayStrength = when {
                    lightPhase == LightPhase.GOLDEN_HOUR || lightPhase == LightPhase.DAWN -> 0.56f
                    category == WeatherCategory.CLEAR -> 0.64f
                    else -> 0.38f
                }
                val coronaR = size.width * 0.80f * pulse
                val coronaBrush = drawCache.getSunCorona(size.width * 0.80f, rayStrength)

                translate(left = sunPos.x, top = sunPos.y) {
                    drawCircle(brush = coronaBrush, radius = coronaR, center = Offset.Zero)
                    val coreR = size.width * 0.13f * pulse
                    drawCircle(
                        brush = drawCache.getSunCore(size.width * 0.13f),
                        radius = coreR,
                        center = Offset.Zero,
                        alpha = rayStrength * 0.85f
                    )
                }

                // Soft drifting sun rays
                val rayPath = drawCache.reusablePath
                val rayColor = Color(0xFFFFF8E2)
                for (ray in godRays) {
                    val sway = if (animate) sin(t * ray.speed + ray.baseAngleDeg) * 4.5f else 0f
                    val angleRad = ((ray.baseAngleDeg + sway) * PI / 180.0).toFloat()
                    val halfSpan = (ray.widthDeg * 0.5f * PI / 180.0).toFloat()
                    val len = size.height * ray.lengthFrac
                    rayPath.reset()
                    rayPath.moveTo(sunPos.x, sunPos.y)
                    rayPath.lineTo(
                        sunPos.x + cos(angleRad - halfSpan) * len,
                        sunPos.y + sin(angleRad - halfSpan) * len
                    )
                    rayPath.lineTo(
                        sunPos.x + cos(angleRad + halfSpan) * len,
                        sunPos.y + sin(angleRad + halfSpan) * len
                    )
                    rayPath.close()
                    drawPath(
                        path = rayPath,
                        color = rayColor.copy(alpha = ray.alpha * rayStrength * 0.68f)
                    )
                }

                // Ultra-soft painterly light motes (avoiding harsh camera lens flare)
                val axisX = size.width * 0.5f - sunPos.x
                val axisY = size.height * 0.45f - sunPos.y
                for (idx in bokehSpecs.indices) {
                    val (mult, rDp) = bokehSpecs[idx]
                    val cx = sunPos.x + axisX * mult + px * (idx + 1) * 0.45f
                    val cy = sunPos.y + axisY * mult + py * (idx + 1) * 0.35f
                    val r = rDp.dp.toPx()
                    drawCircle(
                        color = Color(0xFFFFF6DC).copy(alpha = 0.022f * rayStrength),
                        radius = r,
                        center = Offset(cx, cy)
                    )
                }
            }

            // 2B. Nighttime lunar pulse (aligned with the painted upper-right moonlight aura), stars & meteor
            if (!isDay && isClearOrPartly) {
                val moonCenter = Offset(size.width * 0.72f - px * 0.4f, size.height * 0.22f - py * 0.35f)
                val moonPulse = if (animate) 1f + 0.03f * sin(t * 0.35f) else 1f
                translate(left = moonCenter.x, top = moonCenter.y) {
                    drawCircle(
                        brush = drawCache.getMoonHalo(size.width * 0.36f),
                        radius = size.width * 0.36f * moonPulse,
                        center = Offset.Zero
                    )
                    drawCircle(
                        color = Color(0xFFF3F6FA).copy(alpha = 0.22f),
                        radius = size.width * 0.088f,
                        center = Offset.Zero
                    )
                    drawCircle(
                        color = Color(0xFFFFFAF0).copy(alpha = 0.62f),
                        radius = size.width * 0.062f,
                        center = Offset.Zero
                    )
                }

                for (star in stars) {
                    val twinkle = if (animate) {
                        0.45f + 0.55f * sin(t * (1.2f + star.depth * 0.6f) + star.phase)
                    } else 0.85f
                    val sx = (star.xFrac * size.width + px * star.depth * 0.55f + size.width) % size.width
                    val sy = (star.yFrac * size.height + py * star.depth * 0.40f + size.height) % size.height
                    if (star.radius > 1.8f) {
                        drawCircle(
                            color = star.color.copy(alpha = (star.baseAlpha * twinkle * 0.28f).coerceIn(0f, 0.34f)),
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
                    val meteorCycle = t % 10.5f
                    if (meteorCycle < 0.85f) {
                        val p = meteorCycle / 0.85f
                        val alpha = sin(p * PI.toFloat()).coerceIn(0f, 1f)
                        val headX = size.width * (0.14f + p * 0.72f)
                        val headY = size.height * (0.06f + p * 0.22f)
                        val tailX = headX - size.width * 0.22f
                        val tailY = headY - size.height * 0.065f
                        val midX = (headX + tailX) * 0.5f
                        val midY = (headY + tailY) * 0.5f
                        drawLine(
                            color = Color(0xFFD6EEFF).copy(alpha = alpha * 0.26f),
                            start = Offset(tailX, tailY),
                            end = Offset(midX, midY),
                            strokeWidth = 1.6f,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = Color(0xFFEAF5FF).copy(alpha = alpha * 0.86f),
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

            // 2C. Drifting realistic mist/fog curtains
            if (category == WeatherCategory.FOG) {
                val fogR = size.width * 0.76f
                val fogBrush = drawCache.getFogBrush(fogR)
                for (i in 0..2) {
                    val fogY = size.height * (0.20f + i * 0.23f)
                    val drift = sin(t * (0.22f + i * 0.06f) + i) * size.width * 0.16f + px * (i + 1) * 0.3f
                    translate(left = size.width * 0.5f + drift, top = fogY) {
                        drawOval(
                            brush = fogBrush,
                            topLeft = Offset(-size.width * 0.76f, -size.height * 0.10f),
                            size = Size(size.width * 1.52f, size.height * 0.20f)
                        )
                    }
                }
            }

            // 2D. Delicate multi-depth wind-angled rain streaks + subtle ripples
            if (isRaining) {
                val count = when (category) {
                    WeatherCategory.DRIZZLE -> (rainDrops.size * 0.42f).toInt().coerceAtLeast(20)
                    WeatherCategory.RAIN -> (rainDrops.size * 0.78f).toInt().coerceAtLeast(34)
                    else -> rainDrops.size
                }
                val slantRatio = ((windSpeedKmh / 115.0).toFloat()).coerceIn(0.08f, 0.36f)
                val rainColor = Color(0xFFF0F4F7)
                val splashColor = Color(0xFFE6EDF2)
                for (idx in 0 until count) {
                    val drop = rainDrops[idx]
                    val travel = (drop.ySeed + (t * drop.speed * 0.086f)) % 1.14f
                    val y = (travel - 0.07f) * size.height
                    val x = ((drop.xSeed + travel * slantRatio) % 1.18f - 0.08f) * size.width + px * drop.depth * 0.5f
                    val dx = drop.length * slantRatio * 0.94f
                    val midX = x + dx * 0.46f
                    val midY = y + drop.length * 0.46f
                    // Tapered streak: soft tail -> delicate bright head
                    drawLine(
                        color = rainColor.copy(alpha = drop.alpha * 0.28f),
                        start = Offset(x, y),
                        end = Offset(midX, midY),
                        strokeWidth = drop.strokeWidth * 0.70f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = rainColor.copy(alpha = drop.alpha * 0.92f),
                        start = Offset(midX, midY),
                        end = Offset(x + dx, y + drop.length),
                        strokeWidth = drop.strokeWidth,
                        cap = StrokeCap.Round
                    )

                    if (animate && !lowEnd && drop.depth > 1.25f && travel in 0.91f..0.99f) {
                        val sp = (travel - 0.91f) / 0.08f
                        val sr = 4f + sp * 16f
                        drawOval(
                            color = splashColor.copy(alpha = (1f - sp) * 0.28f),
                            topLeft = Offset(x + dx - sr, size.height * 0.90f - sr * 0.25f),
                            size = Size(sr * 2f, sr * 0.5f),
                            style = Stroke(width = 1.2f)
                        )
                    }
                }
            }

            // 2E. Soft warm pearl-amber cloud flashes harmonizing with the painted storm rims
            if (animate && category == WeatherCategory.THUNDERSTORM) {
                val cycle = t % 8.4f
                val isStrikeA = cycle in 0.0f..0.28f
                val isStrikeB = cycle in 3.8f..4.05f
                if (isStrikeA || isStrikeB) {
                    val localT = if (isStrikeA) cycle / 0.28f else (cycle - 3.8f) / 0.25f
                    val intensity = when {
                        localT < 0.20f -> 1f - localT * 1.2f
                        localT < 0.38f -> 0.16f
                        localT < 0.68f -> 0.90f * (1f - (localT - 0.38f) / 0.30f)
                        else -> 0f
                    }.coerceIn(0f, 1f)

                    if (intensity > 0.02f) {
                        val flashOrigin = if (isStrikeA) Offset(size.width * 0.65f, size.height * 0.16f)
                        else Offset(size.width * 0.29f, size.height * 0.14f)
                        val flashR = size.width * 0.96f
                        val flashBrush = drawCache.getFlashBrush(flashR)
                        // Subtle warm pearl-amber cloud sheet illumination
                        drawRect(color = Color(0xFFFFE5B8).copy(alpha = intensity * 0.12f))
                        translate(left = flashOrigin.x, top = flashOrigin.y) {
                            drawCircle(
                                brush = flashBrush,
                                radius = flashR,
                                center = Offset.Zero,
                                alpha = intensity * 0.85f
                            )
                        }

                        val boltBranches = if (isStrikeA) lightningStrikeA else lightningStrikeB
                        val boltPath = drawCache.reusablePath
                        boltBranches.forEachIndexed { branchIdx, pts ->
                            boltPath.reset()
                            pts.forEachIndexed { i, pt ->
                                val ox = pt.x * size.width + px * 0.5f
                                val oy = pt.y * size.height
                                if (i == 0) boltPath.moveTo(ox, oy) else boltPath.lineTo(ox, oy)
                            }
                            val isMain = branchIdx == 0
                            // Soft pearl-amber outer glow
                            drawPath(
                                path = boltPath,
                                color = Color(0xFFFFDFB0).copy(alpha = intensity * if (isMain) 0.30f else 0.18f),
                                style = Stroke(
                                    width = if (isMain) 14f else 7f,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                            // Warm ivory mid glow
                            drawPath(
                                path = boltPath,
                                color = Color(0xFFFFF0D4).copy(alpha = intensity * 0.58f),
                                style = Stroke(
                                    width = if (isMain) 5.5f else 2.8f,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                            // Calm warm-white core
                            drawPath(
                                path = boltPath,
                                color = Color(0xFFFFFAF0).copy(alpha = intensity * 0.88f),
                                style = Stroke(
                                    width = if (isMain) 2.2f else 1.2f,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }
                    }
                }
            }

            // 2F. 3D Parallax Snowflakes (soft dual-circle bokeh)
            if (category == WeatherCategory.SNOW) {
                for (flake in flakes) {
                    val y = ((flake.ySeed + t * flake.speed * 0.105f) % 1.05f) * size.height
                    val drift = sin(t * (0.95f + flake.depth * 0.35f) + flake.xSeed * 12f) * flake.driftAmp * size.width
                    val x = (flake.xSeed * size.width + drift + px * flake.depth * 0.85f + size.width) % size.width
                    drawCircle(
                        color = Color.White.copy(alpha = flake.alpha * 0.28f),
                        radius = flake.radius * 2.1f,
                        center = Offset(x, y)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = flake.alpha * 0.94f),
                        radius = flake.radius * 0.95f,
                        center = Offset(x, y)
                    )
                }
            }

            // 3. Soft legibility scrim + scroll depth darkening (no film grain so painted skies stay silky)
            drawRect(brush = drawCache.getLegibilityScrim(size.height))
            if (scrollDim > 0.01f) {
                drawRect(color = Color(0xFF12161B).copy(alpha = scrollDim * 0.26f))
            }
        }
    }
}
