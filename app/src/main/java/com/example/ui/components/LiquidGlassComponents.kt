package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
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

/**
 * Lightweight Liquid Glass surface optimized for silky scrolling at 60/120fps:
 * frosted layered tint, subtle static top specular edge, and spring press feedback.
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
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && onClick != null && !reducedMotion) 0.975f else 1f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 460f),
        label = "glassPressScale"
    )

    val fillBrush = remember(palette, emphasis) {
        Brush.verticalGradient(
            colors = listOf(
                palette.glassTintTop.copy(alpha = (palette.glassTintTop.alpha * emphasis).coerceAtMost(0.30f)),
                palette.glassTintBottom.copy(alpha = (palette.glassTintBottom.alpha * emphasis).coerceAtMost(0.22f))
            )
        )
    }
    val borderBrush = remember(palette) {
        Brush.linearGradient(
            colors = listOf(
                palette.glassEdgeTop,
                Color.White.copy(alpha = 0.14f),
                Color.White.copy(alpha = 0.05f)
            ),
            start = Offset.Zero,
            end = Offset(600f, 600f)
        )
    }

    val baseModifier = modifier
        .graphicsLayer {
            if (onClick != null) {
                scaleX = pressScale
                scaleY = pressScale
            }
        }
        .clip(shape)
        .background(Color(0x32081220))
        .background(fillBrush)
        .then(
            if (glidingSheen) {
                Modifier.drawWithContent {
                    drawContent()
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.28f),
                                Color.Transparent
                            )
                        ),
                        start = Offset(size.width * 0.10f, 0.8f),
                        end = Offset(size.width * 0.90f, 0.8f),
                        strokeWidth = 1.4f
                    )
                }
            } else Modifier
        )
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
 * Lightweight wrapper kept API-compatible without spawning per-item Animatable loops in LazyColumn.
 */
@Composable
fun FluidReveal(
    delayMillis: Int = 0,
    reducedMotion: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(modifier = modifier) { content() }
}

/**
 * Vertical odometer-style animated text for precision temperature updates.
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
                animationSpec = spring(dampingRatio = 0.86f, stiffness = 360f)
            ) { it / 2 } + fadeIn(tween(200))) togetherWith
                (slideOutVertically(
                    animationSpec = tween(160, easing = FastOutSlowInEasing)
                ) { -it / 2 } + fadeOut(tween(140)))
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
