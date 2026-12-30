package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.RadarTileRepository
import com.example.data.repository.RadarTimeline
import com.example.ui.components.RainRadarMapCanvas
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun RadarScreen(
    cityName: String,
    latitude: Double,
    longitude: Double,
    timeline: RadarTimeline?,
    isLoading: Boolean,
    repository: RadarTileRepository,
    onRefreshRadar: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val haptics = LocalHapticFeedback.current
    var zoomFloat by remember(latitude, longitude) { mutableFloatStateOf(6f) }
    val zoom = zoomFloat.roundToInt().coerceIn(4, 9)
    var panOffset by remember(latitude, longitude) { mutableStateOf(Offset.Zero) }
    var isPlaying by remember { mutableStateOf(true) }
    var frameIndex by remember(timeline) {
        mutableIntStateOf(timeline?.nowIndex ?: 0)
    }

    val frames = timeline?.frames.orEmpty()
    val safeIndex = if (frames.isEmpty()) 0 else frameIndex.coerceIn(0, frames.lastIndex)
    val activeFrame = frames.getOrNull(safeIndex)
    val nowIndex = timeline?.nowIndex ?: 0

    LaunchedEffect(isPlaying, frames.size) {
        if (!isPlaying || frames.size <= 1) return@LaunchedEffect
        while (true) {
            delay(850L)
            frameIndex = (frameIndex + 1) % frames.size
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A1320))
    ) {
        // Interactive full-screen radar map canvas with smooth pan + pinch-to-zoom
        RainRadarMapCanvas(
            latitude = latitude,
            longitude = longitude,
            zoom = zoom,
            timeline = timeline,
            activeFrame = activeFrame,
            repository = repository,
            panOffsetPx = panOffset,
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(latitude, longitude) {
                    detectTransformGestures { _, pan, gestureZoom, _ ->
                        val nextZoom = (zoomFloat * gestureZoom).coerceIn(4f, 9f)
                        zoomFloat = nextZoom
                        val maxPan = 900f + (nextZoom - 4f) * 140f
                        panOffset = Offset(
                            x = (panOffset.x + pan.x).coerceIn(-maxPan, maxPan),
                            y = (panOffset.y + pan.y).coerceIn(-maxPan, maxPan)
                        )
                    }
                }
        )

        // Top floating header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xD2091628))
                    .border(0.6.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(16.dp))
                    .padding(end = 14.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("radar_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Voltar",
                        tint = Color.White
                    )
                }
                Column {
                    Text(
                        text = "Radar de Chuva",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White
                    )
                    Text(
                        text = "$cityName · Zoom ${zoom}x",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = Color.White.copy(alpha = 0.74f)
                    )
                }
            }

            IconButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onRefreshRadar()
                },
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0xD2091628))
                    .border(0.6.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                    .testTag("radar_refresh_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Atualizar radar",
                        tint = Color.White
                    )
                }
            }
        }

        // Right-side floating map controls (Zoom + Recenter)
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            RadarFloatControlButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    zoomFloat = (zoom + 1).coerceAtMost(9).toFloat()
                },
                description = "Aproximar mapa",
                testTag = "radar_zoom_in"
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White)
            }
            RadarFloatControlButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    zoomFloat = (zoom - 1).coerceAtLeast(4).toFloat()
                },
                description = "Afastar mapa",
                testTag = "radar_zoom_out"
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = null, tint = Color.White)
            }
            RadarFloatControlButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    panOffset = Offset.Zero
                    zoomFloat = 6f
                },
                description = "Centralizar na cidade",
                testTag = "radar_recenter"
            ) {
                Icon(Icons.Rounded.MyLocation, contentDescription = null, tint = Color(0xFF7DD3FF))
            }
        }

        // Bottom timeline + legend panel
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 14.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xDC081426))
                .border(0.7.dp, Color.White.copy(alpha = 0.26f), RoundedCornerShape(22.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        isPlaying = !isPlaying
                    },
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                        .testTag("radar_play_pause_button")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pausar animação" else "Reproduzir animação",
                        tint = Color.White
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when {
                                activeFrame == null -> if (isLoading) "Carregando radar…" else "Radar indisponível agora"
                                activeFrame.isForecast -> "Previsão · ${activeFrame.timeLabel}"
                                safeIndex == nowIndex -> "Agora · ${activeFrame.timeLabel}"
                                else -> "Passado · ${activeFrame.timeLabel}"
                            },
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = Color.White
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AnimatedVisibility(visible = frames.isNotEmpty() && safeIndex != nowIndex) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            isPlaying = false
                                            frameIndex = nowIndex.coerceIn(0, frames.lastIndex)
                                        }
                                        .padding(horizontal = 4.dp, vertical = 10.dp)
                                        .testTag("radar_jump_now_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .heightIn(min = 26.dp)
                                            .clip(CircleShape)
                                            .background(Color(0x387DD3FF))
                                            .border(0.6.dp, Color(0x887DD3FF), CircleShape)
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Agora",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 10.sp
                                            ),
                                            color = Color(0xFFB5E8FF)
                                        )
                                    }
                                }
                            }
                            if (frames.isNotEmpty()) {
                                Text(
                                    text = "${safeIndex + 1}/${frames.size}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = Color.White.copy(alpha = 0.62f)
                                )
                            }
                        }
                    }

                    if (frames.size > 1) {
                        Slider(
                            value = safeIndex.toFloat(),
                            onValueChange = {
                                isPlaying = false
                                frameIndex = it.toInt().coerceIn(0, frames.lastIndex)
                            },
                            valueRange = 0f..frames.lastIndex.toFloat(),
                            steps = (frames.size - 2).coerceAtLeast(0),
                            colors = SliderDefaults.colors(
                                thumbColor = Color(0xFF7DD3FF),
                                activeTrackColor = Color(0xFF7DD3FF),
                                inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                            ),
                            modifier = Modifier.height(28.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Clean precipitation intensity legend
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Leve",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = Color.White.copy(alpha = 0.72f)
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xFF38BDF8),
                                    Color(0xFF22C55E),
                                    Color(0xFFFACC15),
                                    Color(0xFFF97316),
                                    Color(0xFFEF4444)
                                )
                            )
                        )
                )
                Text(
                    text = "Intensa",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = Color.White.copy(alpha = 0.72f)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Mapa: Esri · Radar: RainViewer",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = Color.White.copy(alpha = 0.45f),
                modifier = Modifier.align(Alignment.End)
            )
        }
    }
}

@Composable
private fun RadarFloatControlButton(
    onClick: () -> Unit,
    description: String,
    testTag: String,
    content: @Composable () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color(0xDC091628),
        border = androidx.compose.foundation.BorderStroke(0.6.dp, Color.White.copy(alpha = 0.26f)),
        modifier = Modifier
            .size(48.dp)
            .semantics { contentDescription = description }
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}
