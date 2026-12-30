package com.example.data.repository

import com.example.core.security.WeatherSecurityValidator
import com.example.data.remote.NasaEonetApi
import com.example.data.remote.NetworkModule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class NaturalEventItem(
    val id: String,
    val title: String,
    val categoryLabel: String,
    val categoryId: String,
    val distanceKm: Int,
    val dateLabel: String,
    val latitude: Double,
    val longitude: Double
)

/**
 * Fetches global open extreme natural events (wildfires, severe storms, floods,
 * cyclones, volcanoes) from NASA EONET and filters events near the active city.
 * Free, HTTPS-only, zero API key required.
 */
class NaturalEventsRepository(
    private val eonetApi: NasaEonetApi = NetworkModule.nasaEonetApi
) {
    @Volatile
    private var cachedRawEvents: List<RawEonetEvent>? = null

    @Volatile
    private var cacheFetchedAtMs: Long = 0L

    suspend fun getNearbyEvents(
        latitude: Double,
        longitude: Double,
        maxDistanceKm: Int = 950
    ): List<NaturalEventItem> = withContext(Dispatchers.IO) {
        if (!WeatherSecurityValidator.isValidCoordinates(latitude, longitude)) {
            return@withContext emptyList()
        }
        val rawList = loadOpenEvents()
        rawList.mapNotNull { ev ->
            val dist = haversineKm(latitude, longitude, ev.lat, ev.lon)
            if (dist <= maxDistanceKm) {
                NaturalEventItem(
                    id = ev.id,
                    title = ev.title,
                    categoryLabel = translateCategory(ev.categoryId, ev.categoryTitle),
                    categoryId = ev.categoryId,
                    distanceKm = dist.roundToInt(),
                    dateLabel = formatDateShort(ev.isoDate),
                    latitude = ev.lat,
                    longitude = ev.lon
                )
            } else null
        }
            .sortedBy { it.distanceKm }
            .take(5)
    }

    private suspend fun loadOpenEvents(): List<RawEonetEvent> {
        val now = System.currentTimeMillis()
        val cached = cachedRawEvents
        if (cached != null && (now - cacheFetchedAtMs) < CACHE_TTL_MS) {
            return cached
        }
        val fetched = runCatching {
            val rawJson = eonetApi.getOpenEventsRaw().use { it.string() }
            if (rawJson.length > 2_000_000) return@runCatching emptyList()
            val root = JSONObject(rawJson)
            val events = root.optJSONArray("events") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until events.length()) {
                    val obj = events.optJSONObject(i) ?: continue
                    val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val title = WeatherSecurityValidator.sanitizeFeedText(obj.optString("title"), 110)
                    if (title.isBlank()) continue
                    val catObj = obj.optJSONArray("categories")?.optJSONObject(0)
                    val catId = catObj?.optString("id").orEmpty()
                    val catTitle = catObj?.optString("title").orEmpty()
                    val geomArr = obj.optJSONArray("geometry") ?: continue
                    if (geomArr.length() == 0) continue
                    val latestGeom = geomArr.optJSONObject(geomArr.length() - 1) ?: continue
                    val coords = extractFirstLonLat(latestGeom.optJSONArray("coordinates")) ?: continue
                    val lon = coords.first
                    val lat = coords.second
                    if (!WeatherSecurityValidator.isValidCoordinates(lat, lon)) continue
                    add(
                        RawEonetEvent(
                            id = id,
                            title = title,
                            categoryId = catId,
                            categoryTitle = catTitle,
                            isoDate = latestGeom.optString("date"),
                            lat = lat,
                            lon = lon
                        )
                    )
                }
            }
        }.getOrNull()

        return if (fetched != null) {
            cachedRawEvents = fetched
            cacheFetchedAtMs = now
            fetched
        } else {
            cached ?: emptyList()
        }
    }

    private fun extractFirstLonLat(arr: JSONArray?): Pair<Double, Double>? {
        if (arr == null || arr.length() < 2) return null
        val first = arr.opt(0)
        val second = arr.opt(1)
        if (first is Number && second is Number) {
            return first.toDouble() to second.toDouble()
        }
        return extractFirstLonLat(arr.optJSONArray(0))
    }

    private fun translateCategory(id: String, fallback: String): String = when (id.lowercase()) {
        "wildfires" -> "Queimada / Incêndio"
        "severestorms" -> "Tempestade severa"
        "floods" -> "Enchente"
        "volcanoes" -> "Atividade vulcânica"
        "drought" -> "Seca severa"
        "dusthaze" -> "Poeira / Fumaça"
        "landslides" -> "Deslizamento"
        "tempextremes" -> "Temperatura extrema"
        "snow" -> "Neve intensa"
        "seaLakeIce", "sealakeice" -> "Gelo extremo"
        "earthquakes" -> "Tremor"
        else -> fallback.ifBlank { "Evento natural" }
    }

    private fun formatDateShort(iso: String): String {
        if (iso.length < 10) return "Ativo"
        val parts = iso.substring(0, 10).split("-")
        return if (parts.size == 3) "${parts[2]}/${parts[1]}" else "Ativo"
    }

    private fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = (sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)).coerceIn(0.0, 1.0)
        return 2 * r * atan2(sqrt(a), sqrt((1.0 - a).coerceAtLeast(0.0)))
    }

    private data class RawEonetEvent(
        val id: String,
        val title: String,
        val categoryId: String,
        val categoryTitle: String,
        val isoDate: String,
        val lat: Double,
        val lon: Double
    )

    companion object {
        private const val CACHE_TTL_MS = 15 * 60 * 1000L
    }
}
