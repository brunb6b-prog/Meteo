package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.RadarFrame
import com.example.data.repository.RadarTileRepository
import com.example.data.repository.RadarTimeline
import com.example.ui.theme.AtmosSafeMint
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Lightweight native Jetpack Compose tile compositor combining Esri World Dark Gray basemap
 * + reference label tiles and live RainViewer precipitation radar overlay tiles
 * (zero WebViews, zero API keys).
 */
@Composable
fun RainRadarMapCanvas(
    latitude: Double,
    longitude: Double,
    zoom: Int,
    timeline: RadarTimeline?,
    activeFrame: RadarFrame?,
    repository: RadarTileRepository,
    panOffsetPx: Offset = Offset.Zero,
    showCityBeacon: Boolean = true,
    radarAlpha: Float = 0.78f,
    modifier: Modifier = Modifier
) {
    val loadedTiles = remember { mutableStateMapOf<String, Bitmap>() }
    var tileTick by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current.density

    val centerTile = remember(latitude, longitude, zoom) {
        RadarTileRepository.latLonToTileFractional(latitude, longitude, zoom)
    }

    BoxWithConstraints(
        modifier = modifier.background(Color(0xFF131922))
    ) {
        val widthPx = with(LocalDensity.current) { maxWidth.toPx() }
        val heightPx = with(LocalDensity.current) { maxHeight.toPx() }
        val tileSize = RadarTileRepository.TILE_SIZE_PX.toFloat() * density.coerceIn(1f, 2f) * 0.72f
        val viewCx = widthPx / 2f + panOffsetPx.x
        val viewCy = heightPx / 2f + panOffsetPx.y
        val fracX = centerTile.first
        val fracY = centerTile.second

        val startTileX = RadarTileRepository.floorTile(fracX - viewCx / tileSize)
        val endTileX = RadarTileRepository.floorTile(fracX + (widthPx - viewCx) / tileSize)
        val startTileY = RadarTileRepository.floorTile(fracY - viewCy / tileSize)
        val endTileY = RadarTileRepository.floorTile(fracY + (heightPx - viewCy) / tileSize)

        // Cap fetch range per axis safely while always covering tall phone screens
        val safeStartX = maxOf(startTileX, (startTileX + endTileX) / 2 - 3)
        val safeEndX = minOf(endTileX, (startTileX + endTileX) / 2 + 3)
        val safeStartY = maxOf(startTileY, (startTileY + endTileY) / 2 - 4)
        val safeEndY = minOf(endTileY, (startTileY + endTileY) / 2 + 4)

        LaunchedEffect(safeStartX, safeEndX, safeStartY, safeEndY, zoom, timeline?.host, activeFrame?.path) {
            val urlsToFetch = ArrayList<String>(48)
            for (ty in safeStartY..safeEndY) {
                if (!RadarTileRepository.isValidTileY(ty, zoom)) continue
                for (txRaw in safeStartX..safeEndX) {
                    val tx = RadarTileRepository.wrapTileX(txRaw, zoom)
                    val baseUrl = RadarTileRepository.baseMapTileUrl(zoom, tx, ty)
                    val cachedBase = repository.getCachedTile(baseUrl)
                    if (cachedBase != null) {
                        loadedTiles[baseUrl] = cachedBase
                    } else {
                        urlsToFetch.add(baseUrl)
                    }

                    val labelUrl = RadarTileRepository.baseMapLabelsTileUrl(zoom, tx, ty)
                    val cachedLabel = repository.getCachedTile(labelUrl)
                    if (cachedLabel != null) {
                        loadedTiles[labelUrl] = cachedLabel
                    } else {
                        urlsToFetch.add(labelUrl)
                    }

                    if (timeline != null && activeFrame != null) {
                        val radUrl = RadarTileRepository.radarTileUrl(timeline.host, activeFrame.path, zoom, tx, ty)
                        val cachedRad = repository.getCachedTile(radUrl)
                        if (cachedRad != null) {
                            loadedTiles[radUrl] = cachedRad
                        } else {
                            urlsToFetch.add(radUrl)
                        }
                    }
                }
            }
            if (urlsToFetch.isNotEmpty()) {
                coroutineScope {
                    urlsToFetch.distinct().map { url ->
                        async {
                            val bmp = repository.fetchTile(url)
                            if (bmp != null) {
                                loadedTiles[url] = bmp
                            }
                        }
                    }.awaitAll()
                }
                tileTick++
            }
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            // Read tick cleanly in draw scope to repaint when tiles arrive
            val _tick = tileTick
            val drawSize = ceil(tileSize).toInt() + 1

            for (ty in safeStartY..safeEndY) {
                if (!RadarTileRepository.isValidTileY(ty, zoom)) continue
                val drawTop = (viewCy + (ty - fracY) * tileSize).roundToInt()
                for (txRaw in safeStartX..safeEndX) {
                    val tx = RadarTileRepository.wrapTileX(txRaw, zoom)
                    val drawLeft = (viewCx + (txRaw - fracX) * tileSize).roundToInt()

                    val baseUrl = RadarTileRepository.baseMapTileUrl(zoom, tx, ty)
                    loadedTiles[baseUrl]?.let { bmp ->
                        drawImage(
                            image = bmp.asImageBitmap(),
                            dstOffset = IntOffset(drawLeft, drawTop),
                            dstSize = IntSize(drawSize, drawSize)
                        )
                    }

                    if (timeline != null && activeFrame != null) {
                        val radUrl = RadarTileRepository.radarTileUrl(timeline.host, activeFrame.path, zoom, tx, ty)
                        loadedTiles[radUrl]?.let { bmp ->
                            drawImage(
                                image = bmp.asImageBitmap(),
                                dstOffset = IntOffset(drawLeft, drawTop),
                                dstSize = IntSize(drawSize, drawSize),
                                alpha = radarAlpha
                            )
                        }
                    }

                    val labelUrl = RadarTileRepository.baseMapLabelsTileUrl(zoom, tx, ty)
                    loadedTiles[labelUrl]?.let { bmp ->
                        drawImage(
                            image = bmp.asImageBitmap(),
                            dstOffset = IntOffset(drawLeft, drawTop),
                            dstSize = IntSize(drawSize, drawSize),
                            alpha = 0.85f
                        )
                    }
                }
            }

            if (showCityBeacon && _tick >= 0) {
                val beacon = Offset(viewCx, viewCy)
                drawCircle(
                    color = Color(0xFFBFD4E6).copy(alpha = 0.36f),
                    radius = 14.dp.toPx(),
                    center = beacon
                )
                drawCircle(
                    color = Color(0xFF131922),
                    radius = 6.5.dp.toPx(),
                    center = beacon
                )
                drawCircle(
                    color = Color(0xFFFAF7F2),
                    radius = 4.5.dp.toPx(),
                    center = beacon
                )
            }
        }
    }
}

@Composable
fun AppleRainRadarCard(
    latitude: Double,
    longitude: Double,
    cityName: String,
    timeline: RadarTimeline?,
    repository: RadarTileRepository,
    palette: AtmosphericPalette,
    reducedMotion: Boolean,
    onOpenFullRadar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeFrame = timeline?.frames?.getOrNull(timeline.nowIndex)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpenFullRadar)
            .testTag("rain_radar_preview_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "RADAR AO VIVO",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = com.example.ui.theme.InterFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        letterSpacing = 0.8.sp
                    ),
                    color = palette.textMuted
                )
                Text(
                    text = if (activeFrame != null) "Atualizado às ${activeFrame.timeLabel}" else "Toque para explorar a chuva na região",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = com.example.ui.theme.InterFont),
                    color = palette.textSecondary
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (activeFrame != null) AtmosSafeMint else palette.textMuted.copy(alpha = 0.5f))
                )
                Text(
                    text = if (activeFrame != null) "Abrir" else "Mapa",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = com.example.ui.theme.InterFont,
                        fontWeight = FontWeight.Medium
                    ),
                    color = palette.accent
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(162.dp)
                .clip(RoundedCornerShape(18.dp))
                .border(0.6.dp, palette.textPrimary.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
        ) {
            RainRadarMapCanvas(
                latitude = latitude,
                longitude = longitude,
                zoom = 6,
                timeline = timeline,
                activeFrame = activeFrame,
                repository = repository,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xC8131922))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "$cityName · Animar",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = palette.textPrimary
                )
            }
        }
    }
}
