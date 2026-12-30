package com.example.ui.components

import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import androidx.annotation.DrawableRes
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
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

    var lastTintTop: Color = Color.Unspecified
    var lastTintBot: Color = Color.Unspecified
    var lastTintHeight: Float = -1f
    var tintBrush: Brush? = null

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

    fun getPhotoTintBrush(top: Color, bot: Color, height: Float): Brush {
        val current = tintBrush
        if (current != null && top == lastTintTop && bot == lastTintBot && height == lastTintHeight) {
            return current
        }
        lastTintTop = top
        lastTintBot = bot
        lastTintHeight = height
        return Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to top.copy(alpha = 0.28f),
                0.38f to Color.Transparent,
                0.76f to bot.copy(alpha = 0.24f),
                1.0f to bot.copy(alpha = 0.44f)
            ),
            startY = 0f,
            endY = height
        ).also { tintBrush = it }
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
                Color(0xFFF2F7FF).copy(alpha = 0.42f),
                Color(0xFF9AC2F5).copy(alpha = 0.14f),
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
                Color(0xFFEAF4FF).copy(alpha = 0.56f),
                Color(0xFFA6CEFF).copy(alpha = 0.24f),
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
            colors = listOf(Color.White.copy(alpha = 0.26f), Color.Transparent),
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
                0.0f to Color(0x36000D1E),
                0.28f to Color(0x14000F22),
                0.68f to Color(0x1A001024),
                1.0f to Color(0x4A000D1E)
            ),
            startY = 0f,
            endY = height
        ).also { legibilityScrim = it }
    }
}

@DrawableRes
private fun resolveSkyPhotoRes(category: WeatherCategory, isDay: Boolean): Int {
    return when {
        category == WeatherCategory.THUNDERSTORM -> R.drawable.img_sky_storm
        !isDay -> R.drawable.img_sky_night_clouds
        category == WeatherCategory.HEAVY_RAIN ||
            category == WeatherCategory.RAIN ||
            category == WeatherCategory.DRIZZLE -> R.drawable.img_sky_rain
        category == WeatherCategory.CLOUDY ||
            category == WeatherCategory.FOG ||
            category == WeatherCategory.SNOW -> R.drawable.img_sky_cloudy_day
        else -> R.drawable.img_sky_clear_day
    }
}

/**
 * Photorealistic living sky background combining real high-resolution cloud photography
 * (decoded asynchronously by Coil with GPU breathing drift and tilt parallax) with
 * lightweight, realistic Canvas weather layers: incandescent sun + god-rays, multi-depth
 * slanted rain sheets + splashes + lens droplets, and branching thunderstorm lightning.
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
    val skyPhotoRes = remember(category, isDay) { resolveSkyPhotoRes(category, isDay) }
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(skyPhotoRes)
    } else {
        null
    }
    val photoRequest = remember(context, skyPhotoRes) {
        ImageRequest.Builder(context)
            .data(skyPhotoRes)
            .crossfade(700)
            .build()
    }

    val rainDrops = remember(lowEnd) {
        val r = Random(42)
        val total = if (lowEnd) 56 else 108
        List(total) { idx ->
            val depth = when {
                idx < total * 0.42 -> 0.52f
                idx < total * 0.78 -> 0.94f
                else -> 1.52f
            }
            SkyRainDrop(
                xSeed = r.nextFloat(),
                ySeed = r.nextFloat(),
                speed = (0.90f + r.nextFloat() * 0.50f) * depth * 13.5f,
                length = (26f + r.nextFloat() * 44f) * depth,
                alpha = (0.16f + r.nextFloat() * 0.28f) * depth.coerceAtMost(1.12f),
                strokeWidth = 0.95f * depth,
                depth = depth
            )
        }
    }

    val glassDroplets = remember(lowEnd) {
        val r = Random(303)
        List(if (lowEnd) 8 else 14) {
            GlassDroplet(
                xFrac = 0.04f + r.nextFloat() * 0.92f,
                yFrac = 0.05f + r.nextFloat() * 0.85f,
                radius = 2.6f + r.nextFloat() * 4.8f,
                driftSpeed = 0.002f + r.nextFloat() * 0.004f,
                phase = r.nextFloat() * 10f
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

    Box(modifier = modifier.fillMaxSize()) {
        // 0. Instant atmospheric gradient backdrop (prevents blank flash while photo decodes)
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

        // 1. Real photorealistic sky & cloud photography with gentle GPU drift + device-tilt parallax
        AsyncImage(
            model = photoRequest,
            contentDescription = null,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val t = clockState?.value ?: 0f
                    val tilt = tiltState?.value ?: Offset.Zero
                    val breathe = if (animate) 1.11f + 0.025f * sin(t * 0.14f) else 1.06f
                    scaleX = breathe
                    scaleY = breathe
                    val driftX = if (animate) sin(t * 0.11f) * 20f else 0f
                    val driftY = if (animate) cos(t * 0.08f) * 10f else 0f
                    translationX = driftX + tilt.x * size.width * 0.032f
                    translationY = driftY + tilt.y * size.height * 0.020f
                }
        )

        // 2. Dynamic real weather overlays (tint, sun rays, moon, rain, lightning, fog, snow, scrim)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val t = clockState?.value ?: 0f
            val tilt = tiltState?.value ?: Offset.Zero
            val scrollDim = scrollDimFraction?.value?.coerceIn(0f, 1f) ?: 0f
            val px = tilt.x * size.width * 0.055f
            val py = tilt.y * size.height * 0.032f

            // Subtle atmospheric palette glaze to tie photo & cards together seamlessly
            drawRect(brush = drawCache.getPhotoTintBrush(topColor.value, botColor.value, size.height))

            // 2A. Realistic daytime sun disc + glowing corona + crepuscular god-rays + lens bokeh
            if (isDay && isClearOrPartly) {
                val sunPos = Offset(size.width * 0.87f - px * 0.7f, size.height * 0.06f - py * 0.6f)
                val pulse = if (animate) 1f + 0.035f * sin(t * 0.42f) else 1f
                val rayStrength = if (category == WeatherCategory.CLEAR) 1f else 0.58f
                val coronaR = size.width * 0.85f * pulse
                val coronaBrush = drawCache.getSunCorona(size.width * 0.85f, rayStrength)

                translate(left = sunPos.x, top = sunPos.y) {
                    drawCircle(brush = coronaBrush, radius = coronaR, center = Offset.Zero)
                    val coreR = size.width * 0.16f * pulse
                    drawCircle(
                        brush = drawCache.getSunCore(size.width * 0.16f),
                        radius = coreR,
                        center = Offset.Zero,
                        alpha = rayStrength
                    )
                }

                // Soft drifting god-rays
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
                        color = rayColor.copy(alpha = ray.alpha * rayStrength * 0.88f)
                    )
                }

                // Subtle optical lens bokeh
                val axisX = size.width * 0.5f - sunPos.x
                val axisY = size.height * 0.45f - sunPos.y
                for (idx in bokehSpecs.indices) {
                    val (mult, rDp) = bokehSpecs[idx]
                    val cx = sunPos.x + axisX * mult + px * (idx + 1) * 0.45f
                    val cy = sunPos.y + axisY * mult + py * (idx + 1) * 0.35f
                    val r = rDp.dp.toPx()
                    drawCircle(
                        color = Color(0xFFAAD8FF).copy(alpha = 0.030f * rayStrength),
                        radius = r,
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = Color(0xFFFFF4CC).copy(alpha = 0.056f * rayStrength),
                        radius = r * 0.56f,
                        center = Offset(cx, cy)
                    )
                }
            }

            // 2B. Nighttime lunar halo, delicate twinkling stars & occasional shooting star
            if (!isDay && isClearOrPartly) {
                val moonCenter = Offset(size.width * 0.22f - px * 0.4f, size.height * 0.11f - py * 0.35f)
                val moonPulse = if (animate) 1f + 0.03f * sin(t * 0.35f) else 1f
                translate(left = moonCenter.x, top = moonCenter.y) {
                    drawCircle(
                        brush = drawCache.getMoonHalo(size.width * 0.40f),
                        radius = size.width * 0.40f * moonPulse,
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

            // 2D. Multi-depth wind-angled realistic rain sheets + splashes + lens droplets
            if (isRaining) {
                val count = when (category) {
                    WeatherCategory.DRIZZLE -> (rainDrops.size * 0.42f).toInt().coerceAtLeast(22)
                    WeatherCategory.RAIN -> (rainDrops.size * 0.78f).toInt().coerceAtLeast(36)
                    else -> rainDrops.size
                }
                val slantRatio = ((windSpeedKmh / 115.0).toFloat()).coerceIn(0.08f, 0.36f)
                val rainColor = Color(0xFFEAF6FF)
                val splashColor = Color(0xFFDFF2FF)
                for (idx in 0 until count) {
                    val drop = rainDrops[idx]
                    val travel = (drop.ySeed + (t * drop.speed * 0.086f)) % 1.14f
                    val y = (travel - 0.07f) * size.height
                    val x = ((drop.xSeed + travel * slantRatio) % 1.18f - 0.08f) * size.width + px * drop.depth * 0.5f
                    val dx = drop.length * slantRatio * 0.94f
                    val midX = x + dx * 0.46f
                    val midY = y + drop.length * 0.46f
                    // Tapered streak: soft tail -> crisp bright head
                    drawLine(
                        color = rainColor.copy(alpha = drop.alpha * 0.30f),
                        start = Offset(x, y),
                        end = Offset(midX, midY),
                        strokeWidth = drop.strokeWidth * 0.72f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = rainColor.copy(alpha = drop.alpha),
                        start = Offset(midX, midY),
                        end = Offset(x + dx, y + drop.length),
                        strokeWidth = drop.strokeWidth,
                        cap = StrokeCap.Round
                    )

                    if (animate && !lowEnd && drop.depth > 1.25f && travel in 0.91f..0.99f) {
                        val sp = (travel - 0.91f) / 0.08f
                        val sr = 4f + sp * 16f
                        drawOval(
                            color = splashColor.copy(alpha = (1f - sp) * 0.36f),
                            topLeft = Offset(x + dx - sr, size.height * 0.90f - sr * 0.25f),
                            size = Size(sr * 2f, sr * 0.5f),
                            style = Stroke(width = 1.3f)
                        )
                    }
                }

                // Subtle droplets clinging to lens glass
                for (drop in glassDroplets) {
                    val y = ((drop.yFrac + (if (animate) t * drop.driftSpeed else 0f)) % 1.0f) * size.height
                    val wobble = if (animate) sin(t * 0.9f + drop.phase) * 2.5f else 0f
                    val x = drop.xFrac * size.width + wobble + px * 0.18f
                    drawCircle(
                        color = Color.White.copy(alpha = 0.10f),
                        radius = drop.radius,
                        center = Offset(x, y)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.38f),
                        radius = drop.radius * 0.35f,
                        center = Offset(x - drop.radius * 0.26f, y - drop.radius * 0.26f)
                    )
                }
            }

            // 2E. Realistic multi-branched lightning bolts illuminating the real storm clouds
            if (animate && category == WeatherCategory.THUNDERSTORM) {
                val cycle = t % 8.4f
                val isStrikeA = cycle in 0.0f..0.28f
                val isStrikeB = cycle in 3.8f..4.05f
                if (isStrikeA || isStrikeB) {
                    val localT = if (isStrikeA) cycle / 0.28f else (cycle - 3.8f) / 0.25f
                    val intensity = when {
                        localT < 0.20f -> 1f - localT * 1.2f
                        localT < 0.38f -> 0.16f
                        localT < 0.68f -> 0.95f * (1f - (localT - 0.38f) / 0.30f)
                        else -> 0f
                    }.coerceIn(0f, 1f)

                    if (intensity > 0.02f) {
                        val flashOrigin = if (isStrikeA) Offset(size.width * 0.65f, size.height * 0.16f)
                        else Offset(size.width * 0.29f, size.height * 0.14f)
                        val flashR = size.width * 0.96f
                        val flashBrush = drawCache.getFlashBrush(flashR)
                        // Sheet illumination lighting up the entire storm sky subtly
                        drawRect(color = Color(0xFFCCE4FF).copy(alpha = intensity * 0.18f))
                        translate(left = flashOrigin.x, top = flashOrigin.y) {
                            drawCircle(
                                brush = flashBrush,
                                radius = flashR,
                                center = Offset.Zero,
                                alpha = intensity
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
                            // Outer electric blue-violet plasma halo
                            drawPath(
                                path = boltPath,
                                color = Color(0xFF8EC5FF).copy(alpha = intensity * if (isMain) 0.42f else 0.28f),
                                style = Stroke(
                                    width = if (isMain) 16f else 8f,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                            // Mid electric glow
                            drawPath(
                                path = boltPath,
                                color = Color(0xFFCDE7FF).copy(alpha = intensity * 0.72f),
                                style = Stroke(
                                    width = if (isMain) 6.5f else 3.2f,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                            // Blazing white hot core
                            drawPath(
                                path = boltPath,
                                color = Color.White.copy(alpha = intensity * 0.98f),
                                style = Stroke(
                                    width = if (isMain) 2.6f else 1.4f,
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

            // 3. Crisp legibility scrim + scroll-reactive depth darkening
            drawRect(brush = drawCache.getLegibilityScrim(size.height))
            if (scrollDim > 0.01f) {
                drawRect(color = Color(0xFF041122).copy(alpha = scrollDim * 0.26f))
            }
        }
    }
}
