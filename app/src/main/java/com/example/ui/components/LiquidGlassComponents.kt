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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Apple Weather style translucent sky-tinted module card.
 * Soft subtle fill with a razor 0.5dp white top/outer rim so the living sky shines through cleanly.
 */
@Composable
fun LiquidGlassCard(
    palette: AtmosphericPalette,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    contentPadding: PaddingValues = PaddingValues(16.dp),
    emphasis: Float = 1.0f,
    glidingSheen: Boolean = false,
    reducedMotion: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && onClick != null && !reducedMotion) 0.985f else 1f,
        animationSpec = spring(dampingRatio = 0.86f, stiffness = 440f),
        label = "modulePressScale"
    )

    val haptic = LocalHapticFeedback.current
    val bgBrush = remember(palette, emphasis) {
        val bgTop = palette.cardBg.copy(alpha = (palette.cardBg.alpha * emphasis * 1.14f).coerceIn(0.20f, 0.65f))
        val bgBottom = palette.cardBg.copy(alpha = (palette.cardBg.alpha * emphasis).coerceIn(0.18f, 0.58f))
        Brush.verticalGradient(colors = listOf(bgTop, bgBottom))
    }
    val borderBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.34f),
                Color.White.copy(alpha = 0.12f),
                Color.White.copy(alpha = 0.08f)
            )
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
        .background(bgBrush)
        .border(
            width = 0.7.dp,
            brush = borderBrush,
            shape = shape
        )
        .let { m ->
            if (onClick != null) {
                m.clickable(
                    interactionSource = interactionSource,
                    indication = androidx.compose.material3.ripple(
                        color = Color.White.copy(alpha = 0.16f)
                    )
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            } else m
        }

    Box(modifier = baseModifier) {
        if (glidingSheen) {
            WeatherGlassRimOverlay(
                seed = (emphasis * 100).toInt() + 13,
                modifier = Modifier
                    .matchParentSize()
                    .align(Alignment.TopCenter)
            )
        }
        Box(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun FluidReveal(
    delayMillis: Int = 0,
    reducedMotion: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(modifier = modifier) { content() }
}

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
                animationSpec = spring(dampingRatio = 0.88f, stiffness = 340f)
            ) { it / 2 } + fadeIn(tween(200))) togetherWith
                (slideOutVertically(
                    animationSpec = tween(150, easing = FastOutSlowInEasing)
                ) { -it / 2 } + fadeOut(tween(130)))
        },
        label = "rollingMetric",
        modifier = modifier
    ) { target ->
        Text(text = target, style = style, color = color)
    }
}

/**
 * Clean Apple Weather inspired logo mark matching the sky-blue sun-and-cloud icon.
 */
@Composable
fun AtmosLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 26.dp,
    primaryColor: Color = Color(0xFFFFFFFF),
    secondaryColor: Color = Color(0xFFFFD15C)
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        drawCircle(
            color = secondaryColor,
            radius = w * 0.25f,
            center = Offset(w * 0.39f, h * 0.40f)
        )
        drawCircle(
            color = primaryColor,
            radius = w * 0.22f,
            center = Offset(w * 0.56f, h * 0.51f)
        )
        drawCircle(
            color = primaryColor,
            radius = w * 0.16f,
            center = Offset(w * 0.36f, h * 0.60f)
        )
        drawCircle(
            color = primaryColor,
            radius = w * 0.14f,
            center = Offset(w * 0.74f, h * 0.62f)
        )
        drawRoundRect(
            color = primaryColor,
            topLeft = Offset(w * 0.20f, h * 0.58f),
            size = Size(w * 0.68f, h * 0.20f),
            cornerRadius = CornerRadius(h * 0.10f, h * 0.10f)
        )
    }
}
