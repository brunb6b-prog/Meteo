package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalCarWash
import androidx.compose.material.icons.rounded.LocalLaundryService
import androidx.compose.material.icons.rounded.PestControl
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.LifestyleIcon
import com.example.domain.model.LifestyleTip
import com.example.ui.theme.InterFont
import kotlin.math.cos
import kotlin.math.sin

/** Soft translucent frosted sky card with delicate top specular edge. */
@Composable
fun SkyGlassCard(
    theme: SkyGlassTheme,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(theme.cardFill)
            .border(0.7.dp, theme.cardBorder, RoundedCornerShape(26.dp))
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun SkyGlassSectionHeader(
    title: String,
    icon: ImageVector,
    theme: SkyGlassTheme,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = theme.accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = InterFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp
                ),
                color = theme.inkPrimary
            )
        }
        trailing?.invoke()
    }
}

/** 240-degree semi-circular arc gauge card (classic Pixel / One UI Weather style). */
@Composable
fun SkyGlassArcGaugeCard(
    title: String,
    icon: ImageVector,
    valueText: String,
    noteText: String,
    fraction: Float,
    arcColor: Color,
    theme: SkyGlassTheme,
    modifier: Modifier = Modifier
) {
    val safeFrac = fraction.coerceIn(0f, 1f)
    SkyGlassCard(
        theme = theme,
        contentPadding = PaddingValues(16.dp),
        modifier = modifier
    ) {
        SkyGlassSectionHeader(title = title, icon = icon, theme = theme)
        Spacer(modifier = Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(86.dp)) {
                val stroke = 7.dp.toPx()
                val pad = stroke / 2f + 2.dp.toPx()
                val arcSize = Size(size.width - pad * 2, size.height - pad * 2)
                val topLeft = Offset(pad, pad)
                drawArc(
                    color = theme.inkPrimary.copy(alpha = 0.16f),
                    startAngle = 150f,
                    sweepAngle = 240f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                drawArc(
                    color = arcColor,
                    startAngle = 150f,
                    sweepAngle = 240f * safeFrac,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = InterFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = theme.inkPrimary,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
        Text(
            text = noteText,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = InterFont),
            color = theme.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
    }
}

/** Circular compass ring wind card floating gently on frosted glass. */
@Composable
fun SkyGlassCompassCard(
    title: String,
    icon: ImageVector,
    windValue: String,
    cardinal: String,
    directionDeg: Double,
    theme: SkyGlassTheme,
    modifier: Modifier = Modifier
) {
    SkyGlassCard(
        theme = theme,
        contentPadding = PaddingValues(16.dp),
        modifier = modifier
    ) {
        SkyGlassSectionHeader(title = title, icon = icon, theme = theme)
        Spacer(modifier = Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(80.dp)) {
                val r = size.minDimension / 2f - 4.dp.toPx()
                val c = Offset(size.width / 2f, size.height / 2f)
                drawCircle(
                    color = theme.inkPrimary.copy(alpha = 0.14f),
                    radius = r,
                    center = c,
                    style = Stroke(width = 1.6.dp.toPx())
                )
                for (i in 0 until 12) {
                    val a = Math.toRadians(i * 30.0)
                    val inner = if (i % 3 == 0) r - 7.dp.toPx() else r - 4.dp.toPx()
                    drawLine(
                        color = theme.inkPrimary.copy(alpha = if (i % 3 == 0) 0.55f else 0.22f),
                        start = Offset(c.x + (cos(a) * inner).toFloat(), c.y + (sin(a) * inner).toFloat()),
                        end = Offset(c.x + (cos(a) * r).toFloat(), c.y + (sin(a) * r).toFloat()),
                        strokeWidth = if (i % 3 == 0) 1.8.dp.toPx() else 1.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                val rad = Math.toRadians(directionDeg - 90.0)
                val tip = Offset(c.x + (cos(rad) * (r - 12.dp.toPx())).toFloat(), c.y + (sin(rad) * (r - 12.dp.toPx())).toFloat())
                val tail = Offset(c.x - (cos(rad) * (r * 0.42f)).toFloat(), c.y - (sin(rad) * (r * 0.42f)).toFloat())
                drawLine(color = theme.accent, start = tail, end = tip, strokeWidth = 2.6.dp.toPx(), cap = StrokeCap.Round)
                drawCircle(color = theme.inkPrimary, radius = 3.5.dp.toPx(), center = tip)
            }
        }
        Text(
            text = "$windValue · $cardinal",
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = InterFont,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum"
            ),
            color = theme.inkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
    }
}

/** Clean frosted metric card with trend sparkline or subtle clarity meter. */
@Composable
fun SkyGlassSparkCard(
    title: String,
    icon: ImageVector,
    valueText: String,
    noteText: String,
    samples: List<Double>,
    theme: SkyGlassTheme,
    modifier: Modifier = Modifier
) {
    SkyGlassCard(
        theme = theme,
        contentPadding = PaddingValues(16.dp),
        modifier = modifier
    ) {
        SkyGlassSectionHeader(title = title, icon = icon, theme = theme)
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = valueText,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontFamily = InterFont,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                fontFeatureSettings = "tnum"
            ),
            color = theme.inkPrimary,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = noteText,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = InterFont),
            color = theme.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(14.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
        ) {
            val pts = if (samples.size >= 2) samples else listOf(1012.0, 1013.0, 1012.5)
            val minV = pts.minOrNull() ?: 0.0
            val maxV = pts.maxOrNull() ?: 1.0
            val span = (maxV - minV).coerceAtLeast(0.8)
            val step = size.width / (pts.size - 1).coerceAtLeast(1)
            val line = Path()
            pts.forEachIndexed { i, v ->
                val x = i * step
                val n = ((v - minV) / span).toFloat()
                val y = size.height - 4.dp.toPx() - n * (size.height - 8.dp.toPx())
                if (i == 0) line.moveTo(x, y) else line.lineTo(x, y)
            }
            val fill = Path().apply {
                addPath(line)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(
                path = fill,
                brush = Brush.verticalGradient(listOf(theme.accent.copy(alpha = 0.28f), Color.Transparent))
            )
            drawPath(path = line, color = theme.accent, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}

/** Simple luminous daily recommendation row inside SkyGlassCard. */
@Composable
fun SkyGlassTipRow(
    tip: LifestyleTip,
    theme: SkyGlassTheme
) {
    val iconVec = when (tip.icon) {
        LifestyleIcon.CAR_WASH -> Icons.Rounded.LocalCarWash
        LifestyleIcon.WORKOUT -> Icons.Rounded.FitnessCenter
        LifestyleIcon.TRAFFIC -> Icons.Rounded.DirectionsCar
        LifestyleIcon.TRAVEL -> Icons.Rounded.DirectionsCar
        LifestyleIcon.SUN_CARE -> Icons.Rounded.WbSunny
        LifestyleIcon.MOSQUITOES -> Icons.Rounded.PestControl
        LifestyleIcon.CLOTHING -> Icons.Rounded.Checkroom
        LifestyleIcon.LAUNDRY -> Icons.Rounded.LocalLaundryService
        LifestyleIcon.INDOOR_HUMIDITY -> Icons.Rounded.Home
    }
    val tint = theme.accent
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(theme.inkPrimary.copy(alpha = 0.08f))
            .padding(horizontal = 13.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(theme.inkPrimary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = iconVec,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tip.title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = InterFont,
                    fontWeight = FontWeight.SemiBold
                ),
                color = theme.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = tip.subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = InterFont),
                color = theme.inkSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
