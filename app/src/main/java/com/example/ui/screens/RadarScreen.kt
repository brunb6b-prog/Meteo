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
import com.example.ui.theme.EditorialFont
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
            .background(Color(0xFF11161E))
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
                    .background(Color(0xD8141A23))
                    .border(0.6.dp, Color(0xFFFAF7F2).copy(alpha = 0.20f), RoundedCornerShape(16.dp))
                    .padding(end = 14.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("radar_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Voltar",
                        tint = Color(0xFFFAF7F2)
                    )
                }
                Column {
                    Text(
                        text = "Radar de Chuva",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = EditorialFont,
                            fontWeight = FontWeight.Normal,
                            fontSize = 18.sp
                        ),
                        color = Color(0xFFFAF7F2)
                    )
                    Text(
                        text = "$cityName · Zoom ${zoom}x",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = Color(0xFFFAF7F2).copy(alpha = 0.72f)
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
                    .background(Color(0xD8141A23))
                    .border(0.6.dp, Color(0xFFFAF7F2).copy(alpha = 0.20f), CircleShape)
                    .testTag("radar_refresh_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = Color(0xFFFAF7F2),
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Atualizar radar",
                        tint = Color(0xFFFAF7F2)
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
                Icon(Icons.Rounded.Add, contentDescription = null, tint = Color(0xFFFAF7F2))
            }
            RadarFloatControlButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    zoomFloat = (zoom - 1).coerceAtLeast(4).toFloat()
                },
                description = "Afastar mapa",
                testTag = "radar_zoom_out"
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = null, tint = Color(0xFFFAF7F2))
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
                Icon(Icons.Rounded.MyLocation, contentDescription = null, tint = Color(0xFFBFD4E6))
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
                .background(Color(0xE0141A23))
                .border(0.7.dp, Color(0xFFFAF7F2).copy(alpha = 0.22f), RoundedCornerShape(22.dp))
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
                        .background(Color(0xFFFAF7F2).copy(alpha = 0.14f))
                        .testTag("radar_play_pause_button")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pausar animação" else "Reproduzir animação",
                        tint = Color(0xFFFAF7F2)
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
                                activeFrame.isForecast -> "Extrapolação · ${activeFrame.timeLabel}"
                                safeIndex == nowIndex -> {
                                    val suffix = if (timeline?.state == com.example.data.repository.RadarAvailabilityState.STALE) " · antigo" else ""
                                    "Observado · ${activeFrame.timeLabel}$suffix"
                                }
                                else -> "Histórico · ${activeFrame.timeLabel}"
                            },
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = Color(0xFFFAF7F2)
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
                                            .background(Color(0x33BFD4E6))
                                            .border(0.6.dp, Color(0x88BFD4E6), CircleShape)
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Agora",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 10.sp
                                            ),
                                            color = Color(0xFFE6EEF5)
                                        )
                                    }
                                }
                            }
                            if (frames.isNotEmpty()) {
                                Text(
                                    text = "${safeIndex + 1}/${frames.size}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = Color(0xFFFAF7F2).copy(alpha = 0.62f)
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
                                thumbColor = Color(0xFFBFD4E6),
                                activeTrackColor = Color(0xFFBFD4E6),
                                inactiveTrackColor = Color(0xFFFAF7F2).copy(alpha = 0.22f)
                            ),
                            modifier = Modifier.height(28.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Mineral precipitation intensity legend
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Leve",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = Color(0xFFFAF7F2).copy(alpha = 0.72f)
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xFFBBD4E6),
                                    Color(0xFFA8C4C9),
                                    Color(0xFFD4CFC2),
                                    Color(0xFFCFAEA7),
                                    Color(0xFFC99D99)
                                )
                            )
                        )
                )
                Text(
                    text = "Intensa",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = Color(0xFFFAF7F2).copy(alpha = 0.72f)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Mapa: Esri · Radar: RainViewer",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = Color(0xFFFAF7F2).copy(alpha = 0.48f),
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
        color = Color(0xE0141A23),
        border = androidx.compose.foundation.BorderStroke(0.6.dp, Color(0xFFFAF7F2).copy(alpha = 0.22f)),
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
