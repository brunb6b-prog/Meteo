package com.example.data.repository

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import com.example.core.security.WeatherSecurityValidator
import com.example.data.remote.NetworkModule
import com.example.data.remote.RainViewerApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.tan

enum class RadarAvailabilityState(val labelPt: String) {
    UPDATED("Atualizado"),
    STALE("Desatualizado"),
    INSUFFICIENT_COVERAGE("Sem previsão futura (apenas observado)"),
    UNAVAILABLE("Indisponível")
}

interface RadarDataSource {
    suspend fun getRadarTimeline(forceRefresh: Boolean = false): RadarTimeline?
    suspend fun fetchTile(url: String): Bitmap?
}

data class RadarFrame(
    val epochSeconds: Long,
    val path: String,
    val isForecast: Boolean,
    val timeLabel: String
)

data class RadarTimeline(
    val host: String,
    val frames: List<RadarFrame>,
    val nowIndex: Int,
    val fetchedAtEpochMs: Long,
    val hasNowcast: Boolean = frames.any { it.isForecast },
    val state: RadarAvailabilityState = if (frames.any { it.isForecast }) {
        RadarAvailabilityState.UPDATED
    } else {
        RadarAvailabilityState.INSUFFICIENT_COVERAGE
    },
    val attribution: String = "RainViewer · Esri"
)

/**
 * Lightweight native tile repository combining Esri World Dark Gray basemap + reference labels
 * with live animated RainViewer precipitation radar frames — zero WebViews, zero API keys.
 * Gracefully keeps historical observed frames active whenever extrapolated nowcast is unavailable.
 */
class RadarTileRepository(
    private val rainViewerApi: RainViewerApi = NetworkModule.rainViewerApi,
    private val tileClient: OkHttpClient = NetworkModule.tileOkHttpClient
) : RadarDataSource {
    private val bitmapCache = object : LruCache<String, Bitmap>(24 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            (value.byteCount / 1024).coerceAtLeast(1)
    }

    @Volatile
    private var cachedTimeline: RadarTimeline? = null

    override suspend fun getRadarTimeline(forceRefresh: Boolean): RadarTimeline? =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val cached = cachedTimeline
            if (!forceRefresh && cached != null && (now - cached.fetchedAtEpochMs) < TIMELINE_CACHE_MS) {
                return@withContext cached
            }
            val fresh = runCatching {
                val resp = rainViewerApi.getWeatherMaps()
                val rawHost = resp.host?.trim()?.trimEnd('/')
                    ?.takeIf { WeatherSecurityValidator.validateExternalHttpsUrl(it, radarOnly = true) != null }
                    ?: "https://tilecache.rainviewer.com"

                val timeFormat = SimpleDateFormat("HH:mm", Locale.forLanguageTag("pt-BR"))
                val safePathRegex = Regex("^/[a-zA-Z0-9/_-]+$")
                val pastFrames = resp.radar?.past.orEmpty().mapNotNull { dto ->
                    val t = dto.time ?: return@mapNotNull null
                    val p = dto.path?.trim()
                        ?.takeIf { it.length <= 120 && safePathRegex.matches(it) && !it.contains("..") }
                        ?: return@mapNotNull null
                    RadarFrame(
                        epochSeconds = t,
                        path = p,
                        isForecast = false,
                        timeLabel = timeFormat.format(Date(t * 1000L))
                    )
                }.takeLast(8)

                // Nowcast frames are optional and clearly flagged as extrapolated — never treated as observed radar.
                val forecastFrames = resp.radar?.nowcast.orEmpty().mapNotNull { dto ->
                    val t = dto.time ?: return@mapNotNull null
                    val p = dto.path?.trim()
                        ?.takeIf { it.length <= 120 && safePathRegex.matches(it) && !it.contains("..") }
                        ?: return@mapNotNull null
                    RadarFrame(
                        epochSeconds = t,
                        path = p,
                        isForecast = true,
                        timeLabel = "${timeFormat.format(Date(t * 1000L))} · extrap."
                    )
                }.take(3)

                val all = pastFrames + forecastFrames
                if (all.isEmpty()) return@runCatching null

                val nowIdx = (pastFrames.size - 1).coerceIn(0, all.lastIndex)
                val state = when {
                    forecastFrames.isNotEmpty() -> RadarAvailabilityState.UPDATED
                    pastFrames.isNotEmpty() -> RadarAvailabilityState.INSUFFICIENT_COVERAGE
                    else -> RadarAvailabilityState.UNAVAILABLE
                }
                RadarTimeline(
                    host = rawHost,
                    frames = all,
                    nowIndex = nowIdx,
                    fetchedAtEpochMs = now,
                    hasNowcast = forecastFrames.isNotEmpty(),
                    state = state,
                    attribution = "RainViewer · Esri"
                ).also { cachedTimeline = it }
            }.getOrNull()

            if (fresh != null) {
                fresh
            } else if (cached != null) {
                val ageMs = (now - cached.fetchedAtEpochMs).coerceAtLeast(0L)
                if (ageMs > STALE_THRESHOLD_MS) cached.copy(state = RadarAvailabilityState.STALE) else cached
            } else {
                null
            }
        }

    fun getCachedTile(url: String): Bitmap? = bitmapCache.get(url)

    override suspend fun fetchTile(url: String): Bitmap? = withContext(Dispatchers.IO) {
        bitmapCache.get(url)?.let { return@withContext it }
        if (WeatherSecurityValidator.validateExternalHttpsUrl(url, radarOnly = true) == null) {
            return@withContext null
        }
        runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "ATMOSWeatherAndroid/3.0")
                .build()
            tileClient.newCall(req).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val body = response.body ?: return@use null
                if (body.contentLength() > 512 * 1024L) return@use null
                val bytes = body.bytes()
                if (bytes.isEmpty() || bytes.size > 512 * 1024) return@use null
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@use null
                bitmapCache.put(url, bmp)
                bmp
            }
        }.getOrNull()
    }

    companion object {
        private const val TIMELINE_CACHE_MS = 5 * 60 * 1000L
        private const val STALE_THRESHOLD_MS = 20 * 60 * 1000L
        const val TILE_SIZE_PX = 256

        fun baseMapTileUrl(z: Int, x: Int, y: Int): String {
            val n = 1 shl z
            val wrappedX = ((x % n) + n) % n
            // Esri ArcGIS REST tiles use {z}/{y}/{x} order
            return "https://server.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Dark_Gray_Base/MapServer/tile/$z/$y/$wrappedX"
        }

        fun baseMapLabelsTileUrl(z: Int, x: Int, y: Int): String {
            val n = 1 shl z
            val wrappedX = ((x % n) + n) % n
            return "https://server.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Dark_Gray_Reference/MapServer/tile/$z/$y/$wrappedX"
        }

        fun radarTileUrl(host: String, path: String, z: Int, x: Int, y: Int): String {
            val n = 1 shl z
            val wrappedX = ((x % n) + n) % n
            return "$host$path/256/$z/$wrappedX/$y/2/1_1.png"
        }

        /** Fractional Web Mercator tile coordinates for a given lat/lon and zoom. */
        fun latLonToTileFractional(lat: Double, lon: Double, zoom: Int): Pair<Double, Double> {
            val clampedLat = lat.coerceIn(-85.0511, 85.0511)
            val n = 2.0.pow(zoom.toDouble())
            val x = (lon + 180.0) / 360.0 * n
            val latRad = clampedLat * PI / 180.0
            val y = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n
            return x to y
        }

        fun wrapTileX(x: Int, zoom: Int): Int {
            val n = 1 shl zoom
            return ((x % n) + n) % n
        }

        fun isValidTileY(y: Int, zoom: Int): Boolean {
            val n = 1 shl zoom
            return y in 0 until n
        }

        fun floorTile(value: Double): Int = floor(value).toInt()
    }
}
