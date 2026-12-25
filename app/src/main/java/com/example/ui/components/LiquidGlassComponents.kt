package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Multi-layered Liquid Glass surface with translucent depth tint, subtle refractive
 * top-left specular border, optional gliding light caustic, and fluid spring press physics.
 */
@Composable
fun LiquidGlassCard(
    palette: AtmosphericPalette,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    contentPadding: PaddingValues = PaddingValues(18.dp),
    emphasis: Float = 1.0f,
    glidingSheen: Boolean = false,
    reducedMotion: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val context = LocalContext.current
    val motionAllowed = remember(reducedMotion, context) {
        !reducedMotion && !isMotionConstrained(context)
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && onClick != null && motionAllowed) 0.972f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f),
        label = "glassPressScale"
    )

    val sheenProgress = if (glidingSheen && motionAllowed) {
        val infinite = rememberInfiniteTransition(label = "glassSheen")
        val value by infinite.animateFloat(
            initialValue = -0.35f,
            targetValue = 1.35f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 8200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "sheenPos"
        )
        value
    } else -1f

    val fillBrush = Brush.verticalGradient(
        colors = listOf(
            palette.glassTintTop.copy(alpha = (palette.glassTintTop.alpha * emphasis).coerceAtMost(0.30f)),
            palette.glassTintBottom.copy(alpha = (palette.glassTintBottom.alpha * emphasis).coerceAtMost(0.22f))
        )
    )
    val borderBrush = Brush.linearGradient(
        colors = listOf(
            palette.glassEdgeTop,
            Color.White.copy(alpha = 0.14f),
            Color.White.copy(alpha = 0.05f)
        ),
        start = Offset.Zero,
        end = Offset(600f, 600f)
    )

    val baseModifier = modifier
        .graphicsLayer {
            scaleX = pressScale
            scaleY = pressScale
        }
        .clip(shape)
        .background(Color(0x2E091220))
        .background(fillBrush)
        .drawWithContent {
            drawContent()
            // Subtle smoked specular caustic drifting diagonally across the glass plane
            if (sheenProgress in -0.35f..1.35f) {
                val bandWidth = size.width * 0.42f
                val startX = sheenProgress * (size.width + bandWidth) - bandWidth
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.055f),
                            palette.accent.copy(alpha = 0.04f),
                            Color.Transparent
                        ),
                        start = Offset(startX, 0f),
                        end = Offset(startX + bandWidth, size.height * 0.9f)
                    )
                )
            }
            // Delicate upper specular refraction hairline
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = 0.24f),
                        Color.Transparent
                    )
                ),
                start = Offset(size.width * 0.12f, 0.7f),
                end = Offset(size.width * 0.88f, 0.7f),
                strokeWidth = 1.2f
            )
        }
        .border(width = 0.85.dp, brush = borderBrush, shape = shape)
        .let { m ->
            if (onClick != null) {
                m.clickable(
                    interactionSource = interactionSource,
                    indication = androidx.compose.material3.ripple(color = Color.White.copy(alpha = 0.22f)),
                    onClick = onClick
                )
            } else m
        }
        .padding(contentPadding)

    Box(modifier = baseModifier, content = content)
}

/**
 * Silky staggered entrance wrapper — calm vertical drift + fade, never bouncy or loud.
 */
@Composable
fun FluidReveal(
    delayMillis: Int = 0,
    reducedMotion: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val motionAllowed = remember(reducedMotion, context) {
        !reducedMotion && !isMotionConstrained(context)
    }
    val progress = remember { Animatable(if (motionAllowed) 0f else 1f) }

    LaunchedEffect(motionAllowed) {
        if (!motionAllowed) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        if (delayMillis > 0) delay(delayMillis.toLong())
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
        )
    }

    Box(
        modifier = modifier.graphicsLayer {
            alpha = progress.value
            translationY = (1f - progress.value) * 26.dp.toPx()
        }
    ) {
        content()
    }
}

/**
 * Vertical odometer-style animated text for precision temperature & metric updates.
 */
@Composable
fun RollingMetricText(
    text: String,
    style: TextStyle,
    color: Color,
    reducedMotion: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val motionAllowed = remember(reducedMotion, context) {
        !reducedMotion && !isMotionConstrained(context)
    }

    if (!motionAllowed) {
        Text(text = text, style = style, color = color, modifier = modifier)
        return
    }

    AnimatedContent(
        targetState = text,
        transitionSpec = {
            (slideInVertically(
                animationSpec = spring(dampingRatio = 0.84f, stiffness = 360f)
            ) { it / 2 } + fadeIn(tween(240))) togetherWith
                (slideOutVertically(
                    animationSpec = tween(190, easing = FastOutSlowInEasing)
                ) { -it / 2 } + fadeOut(tween(160)))
        },
        label = "rollingMetric",
        modifier = modifier
    ) { target ->
        Text(text = target, style = style, color = color)
    }
}

/**
 * Geometric editorial ATMOS logo mark (precision atmospheric arcs + solar sphere).
 */
@Composable
fun AtmosLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    primaryColor: Color = Color(0xFFF3F6FA),
    secondaryColor: Color = Color(0xFF8FC3EE)
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.105f
        val cx = w * 0.5f
        val cy = h * 0.5f

        drawArc(
            color = primaryColor,
            startAngle = 180f,
            sweepAngle = 115f,
            useCenter = false,
            topLeft = Offset(cx - w * 0.31f, cy - h * 0.31f),
            size = Size(w * 0.62f, h * 0.62f),
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        drawArc(
            color = primaryColor,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - w * 0.19f, cy - h * 0.19f),
            size = Size(w * 0.38f, h * 0.38f),
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )

        drawArc(
            color = secondaryColor,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - w * 0.42f, cy - h * 0.42f),
            size = Size(w * 0.84f, h * 0.84f),
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        drawArc(
            color = secondaryColor,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - w * 0.31f, cy - h * 0.31f),
            size = Size(w * 0.62f, h * 0.62f),
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )

        drawCircle(
            color = primaryColor,
            radius = w * 0.095f,
            center = Offset(cx + w * 0.25f, cy - h * 0.24f)
        )
    }
}
