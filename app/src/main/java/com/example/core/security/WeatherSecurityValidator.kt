package com.example.core.security

import java.net.URI
import java.util.Locale

/**
 * Security validation utilities for untrusted external URLs, API telemetry payloads,
 * user queries, and user-facing error sanitization.
 */
object WeatherSecurityValidator {

    private val ALLOWED_EXTERNAL_HOSTS = setOf(
        "open-meteo.com",
        "www.open-meteo.com",
        "api.open-meteo.com",
        "portal.inmet.gov.br",
        "alertas2.inmet.gov.br",
        "inmet.gov.br",
        "www.weather.gov",
        "api.weather.gov",
        "alerts.weather.gov",
        "www.gov.br",
        "gov.br",
        "cruzvermelha.org.br",
        "icrc.org",
        "www.icrc.org",
        "unicef.org",
        "www.unicef.org",
        "windy.com",
        "www.windy.com",
        "github.com",
        "api.github.com",
        "rainviewer.com",
        "api.rainviewer.com",
        "tilecache.rainviewer.com",
        "server.arcgisonline.com",
        "eonet.gsfc.nasa.gov",
        "nasa.gov"
    )

    private val ALLOWED_RADAR_HOSTS = setOf(
        "www.windy.com",
        "windy.com",
        "portal.inmet.gov.br",
        "www.weather.gov",
        "rainviewer.com",
        "api.rainviewer.com",
        "tilecache.rainviewer.com",
        "server.arcgisonline.com"
    )

    /**
     * Validates an external URL strictly: must use HTTPS scheme, have no userinfo/credentials,
     * and match an allowlisted official meteorological or radar host (or subdomain).
     */
    fun validateExternalHttpsUrl(rawUrl: String?, radarOnly: Boolean = false): String? {
        if (rawUrl.isNullOrBlank()) return null
        val trimmed = rawUrl.trim()
        if (trimmed.length > 2048) return null
        return try {
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return null
            if (scheme != "https") return null
            if (!uri.userInfo.isNullOrEmpty()) return null
            val host = uri.host?.lowercase(Locale.ROOT) ?: return null
            val allowlist = if (radarOnly) ALLOWED_RADAR_HOSTS else ALLOWED_EXTERNAL_HOSTS
            val isAllowed = allowlist.any { allowed ->
                host == allowed || host.endsWith(".$allowed")
            }
            if (isAllowed) trimmed else null
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Validates geographic coordinates before making outbound requests or persisting records.
     */
    fun isValidCoordinates(latitude: Double, longitude: Double): Boolean {
        return latitude.isFinite() &&
            longitude.isFinite() &&
            latitude in -90.0..90.0 &&
            longitude in -180.0..180.0
    }

    /**
     * Sanitizes user city search queries to remove control characters and cap length.
     */
    fun sanitizeSearchQuery(rawQuery: String): String {
        val cleaned = rawQuery
            .replace(Regex("[\\p{Cntrl}]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
        return cleaned.take(80)
    }

    /**
     * Strips control characters and unsafe markup characters from untrusted feed text
     * before displaying it via Compose Text.
     */
    fun sanitizeFeedText(rawText: String?, maxLength: Int = 600): String {
        if (rawText.isNullOrBlank()) return ""
        return rawText
            .replace(Regex("<[^>]*>"), " ")
            .replace(Regex("[\\p{Cntrl}&&[^\\n]]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(maxLength)
    }

    /**
     * Validates meteorological values from remote JSON payloads to reject corrupted
     * or implausible responses before caching or rendering.
     */
    fun isPlausibleTemperatureC(temp: Double): Boolean = temp.isFinite() && temp in -95.0..65.0

    fun isPlausibleHumidity(humidity: Double): Boolean = humidity.isFinite() && humidity in 0.0..100.0

    fun isPlausibleWindKmh(wind: Double): Boolean = wind.isFinite() && wind in 0.0..450.0

    fun isPlausiblePrecipitationMm(mm: Double): Boolean = mm.isFinite() && mm in 0.0..1000.0

    fun isPlausibleUvIndex(uv: Double): Boolean = uv.isFinite() && uv in 0.0..20.0

    fun isPlausiblePressureHpa(pressure: Double): Boolean = pressure.isFinite() && pressure in 800.0..1100.0

    /**
     * Produces a clear, non-technical error message in Portuguese without ever exposing
     * stack traces, class names, internal URLs, or exception messages.
     */
    fun toUserSafeErrorMessage(error: Throwable): String {
        return when (error) {
            is java.net.UnknownHostException -> "Sem conexão com a internet no momento."
            is java.net.SocketTimeoutException -> "O serviço de clima demorou para responder."
            is javax.net.ssl.SSLException -> "Não foi possível conectar ao serviço agora."
            is retrofit2.HttpException -> when (error.code()) {
                429 -> "Muitas buscas seguidas. Tente novamente em instantes."
                in 500..599 -> "O serviço de clima está temporariamente instável."
                else -> "Não foi possível atualizar os dados agora."
            }
            is IllegalArgumentException -> "Os dados recebidos parecem incompletos. Tente novamente."
            else -> "Não foi possível atualizar a previsão agora."
        }
    }

    /**
     * Generates a stable, sanitized location key for caching without raw user strings.
     */
    fun locationKey(latitude: Double, longitude: Double): String {
        val lat = String.format(Locale.ROOT, "%.3f", latitude)
        val lon = String.format(Locale.ROOT, "%.3f", longitude)
        return "${lat}_${lon}"
    }
}
