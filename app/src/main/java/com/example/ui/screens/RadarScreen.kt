package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.RadarTileRepository
import com.example.data.repository.RadarTimeline
import com.example.ui.components.RainRadarMapCanvas
import kotlinx.coroutines.delay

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

    var zoom by remember { mutableIntStateOf(6) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var isPlaying by remember { mutableStateOf(true) }
    var frameIndex by remember(timeline) {
        mutableIntStateOf(timeline?.nowIndex ?: 0)
    }

    val frames = timeline?.frames.orEmpty()
    val safeIndex = if (frames.isEmpty()) 0 else frameIndex.coerceIn(0, frames.lastIndex)
    val activeFrame = frames.getOrNull(safeIndex)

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
        // Interactive full-screen radar map canvas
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
                .pointerInput(zoom) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        panOffset = Offset(
                            x = (panOffset.x + dragAmount.x).coerceIn(-900f, 900f),
                            y = (panOffset.y + dragAmount.y).coerceIn(-900f, 900f)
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
                    .background(Color(0xCC091628))
                    .border(0.6.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(16.dp))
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
                        text = cityName,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                }
            }

            IconButton(
                onClick = onRefreshRadar,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0xCC091628))
                    .border(0.6.dp, Color.White.copy(alpha = 0.22f), CircleShape)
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
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RadarFloatControlButton(
                onClick = { if (zoom < 9) zoom++ },
                description = "Aproximar mapa",
                testTag = "radar_zoom_in"
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White)
            }
            RadarFloatControlButton(
                onClick = { if (zoom > 4) zoom-- },
                description = "Afastar mapa",
                testTag = "radar_zoom_out"
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = null, tint = Color.White)
            }
            RadarFloatControlButton(
                onClick = {
                    panOffset = Offset.Zero
                    zoom = 6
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
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xD6081426))
                .border(0.7.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(20.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(
                    onClick = { isPlaying = !isPlaying },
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
                                safeIndex == timeline?.nowIndex -> "Agora · ${activeFrame.timeLabel}"
                                else -> "Passado · ${activeFrame.timeLabel}"
                            },
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = Color.White
                        )
                        if (frames.isNotEmpty()) {
                            Text(
                                text = "${safeIndex + 1}/${frames.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.62f)
                            )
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
                    text = "Fraca",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = Color.White.copy(alpha = 0.68f)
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
                    color = Color.White.copy(alpha = 0.68f)
                )
            }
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
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(Color(0xCC091628))
            .border(0.6.dp, Color.White.copy(alpha = 0.24f), CircleShape)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}
