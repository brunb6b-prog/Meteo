package com.example.data.repository

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import com.example.core.security.WeatherSecurityValidator
import com.example.data.remote.NetworkModule
import com.example.domain.model.WeatherLocation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.ConnectionSpec
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

sealed class LocationFetchOutcome {
    data class Success(val location: WeatherLocation) : LocationFetchOutcome()
    data object PermissionMissing : LocationFetchOutcome()
    data object GpsDisabled : LocationFetchOutcome()
    data object Unavailable : LocationFetchOutcome()
}

/**
 * On-demand exact/approximate location resolver with layered fallbacks:
 * 1) Play Services FusedLocationProviderClient (High or Balanced priority)
 * 2) Native Android LocationManager (GPS / Network / Passive)
 * And exact neighborhood/district reverse geocoding via Android Geocoder + HTTPS BigDataCloud fallback.
 */
class LocationProvider(private val context: Context) {

    private val geoHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS))
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .callTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    fun hasAnyLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun hasLocationPermission(): Boolean = hasAnyLocationPermission()

    private fun hasFinePermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

    fun isDeviceLocationEnabled(): Boolean {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            manager.isLocationEnabled
        } else {
            runCatching {
                manager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                    manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
            }.getOrDefault(false)
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocationOutcome(): LocationFetchOutcome = withContext(Dispatchers.IO) {
        if (!hasAnyLocationPermission()) return@withContext LocationFetchOutcome.PermissionMissing
        if (!isDeviceLocationEnabled()) return@withContext LocationFetchOutcome.GpsDisabled

        val location = withTimeoutOrNull(9_000L) {
            fetchViaFusedOrFallback()
        } ?: getBestLastKnownFromManager()

        if (location == null || !WeatherSecurityValidator.isValidCoordinates(location.latitude, location.longitude)) {
            return@withContext LocationFetchOutcome.Unavailable
        }

        val names = reverseGeocodeExact(location)
        val weatherLocation = WeatherLocation(
            id = "gps_${WeatherSecurityValidator.locationKey(location.latitude, location.longitude)}",
            name = names.primaryName,
            region = names.region,
            country = names.country,
            countryCode = names.countryCode,
            latitude = location.latitude,
            longitude = location.longitude,
            timezone = "auto",
            isFromGps = true
        )
        LocationFetchOutcome.Success(weatherLocation)
    }

    suspend fun getCurrentLocationOrNull(): WeatherLocation? {
        return (getCurrentLocationOutcome() as? LocationFetchOutcome.Success)?.location
    }

    @SuppressLint("MissingPermission")
    private suspend fun fetchViaFusedOrFallback(): Location? {
        // Attempt 1: FusedLocationProviderClient (works best when Play Services is available)
        val fused = runCatching {
            val client = com.google.android.gms.location.LocationServices.getFusedLocationProviderClient(context)
            val priority = if (hasFinePermission()) {
                com.google.android.gms.location.Priority.PRIORITY_HIGH_ACCURACY
            } else {
                com.google.android.gms.location.Priority.PRIORITY_BALANCED_POWER_ACCURACY
            }
            withTimeoutOrNull(5_500L) {
                suspendCancellableCoroutine<Location?> { cont ->
                    val tokenSource = com.google.android.gms.tasks.CancellationTokenSource()
                    cont.invokeOnCancellation { tokenSource.cancel() }
                    client.getCurrentLocation(priority, tokenSource.token)
                        .addOnSuccessListener { current ->
                            if (current != null) {
                                if (cont.isActive) cont.resume(current)
                            } else {
                                client.lastLocation
                                    .addOnSuccessListener { last -> if (cont.isActive) cont.resume(last) }
                                    .addOnFailureListener { if (cont.isActive) cont.resume(null) }
                            }
                        }
                        .addOnFailureListener {
                            if (!cont.isActive) return@addOnFailureListener
                            client.lastLocation
                                .addOnSuccessListener { last -> if (cont.isActive) cont.resume(last) }
                                .addOnFailureListener { if (cont.isActive) cont.resume(null) }
                        }
                }
            }
        }.getOrNull()

        if (fused != null) return fused

        // Attempt 2: Native Android LocationManager single update (reliable on Oppo/ColorOS/Xiaomi/custom ROMs)
        val singleFix = withTimeoutOrNull(4_500L) {
            fetchSingleUpdateFromLocationManager()
        }
        return singleFix ?: getBestLastKnownFromManager()
    }

    @SuppressLint("MissingPermission")
    private suspend fun fetchSingleUpdateFromLocationManager(): Location? =
        suspendCancellableCoroutine { cont ->
            val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            if (manager == null) {
                cont.resume(null)
                return@suspendCancellableCoroutine
            }

            val providers = buildList {
                if (hasFinePermission() && runCatching { manager.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)) {
                    add(LocationManager.GPS_PROVIDER)
                }
                if (runCatching { manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)) {
                    add(LocationManager.NETWORK_PROVIDER)
                }
            }

            if (providers.isEmpty()) {
                cont.resume(getBestLastKnownFromManager())
                return@suspendCancellableCoroutine
            }

            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    runCatching { manager.removeUpdates(this) }
                    if (cont.isActive) cont.resume(location)
                }

                @Deprecated("Deprecated in Java")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                override fun onProviderEnabled(provider: String) {}
                override fun onProviderDisabled(provider: String) {}
            }

            cont.invokeOnCancellation {
                runCatching { manager.removeUpdates(listener) }
            }

            var anyRegistered = false
            providers.forEach { provider ->
                val ok = runCatching {
                    manager.requestLocationUpdates(
                        provider,
                        0L,
                        0f,
                        listener,
                        Looper.getMainLooper()
                    )
                    true
                }.getOrDefault(false)
                if (ok) anyRegistered = true
            }

            if (!anyRegistered && cont.isActive) {
                cont.resume(getBestLastKnownFromManager())
            }
        }

    @SuppressLint("MissingPermission")
    private fun getBestLastKnownFromManager(): Location? {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return null
        val candidates = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        ).mapNotNull { provider ->
            runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
        }
        return selectBestLocation(candidates)
    }

    internal fun selectBestLocation(
        candidates: List<Location>,
        nowMs: Long = System.currentTimeMillis()
    ): Location? {
        if (candidates.isEmpty()) return null
        if (candidates.size == 1) return candidates.first()

        var best = candidates.first()
        for (candidate in candidates.drop(1)) {
            if (isBetterLocation(candidate, best, nowMs)) {
                best = candidate
            }
        }
        return best
    }

    /**
     * Standard Android recency + accuracy comparison: prevents a coarse 3 km cell-tower fix
     * from overriding a slightly older 15 m GPS fix.
     */
    private fun isBetterLocation(candidate: Location, currentBest: Location, nowMs: Long): Boolean {
        val twoMinutesMs = 2 * 60 * 1000L
        val tenMinutesMs = 10 * 60 * 1000L
        val timeDelta = candidate.time - currentBest.time
        val isSignificantlyNewer = timeDelta > twoMinutesMs
        val isSignificantlyOlder = timeDelta < -twoMinutesMs
        val isNewer = timeDelta > 0

        val candidateAgeMs = nowMs - candidate.time
        val bestAgeMs = nowMs - currentBest.time
        if (isSignificantlyNewer && candidateAgeMs < tenMinutesMs && bestAgeMs > tenMinutesMs) {
            return true
        }
        if (isSignificantlyOlder && bestAgeMs < tenMinutesMs && candidateAgeMs > tenMinutesMs) {
            return false
        }

        val candAcc = if (candidate.hasAccuracy()) candidate.accuracy else 5_000f
        val bestAcc = if (currentBest.hasAccuracy()) currentBest.accuracy else 5_000f
        val accuracyDelta = candAcc - bestAcc
        val isMoreAccurate = accuracyDelta < 0f
        val isSignificantlyLessAccurate = accuracyDelta > 200f

        return when {
            isMoreAccurate && !isSignificantlyOlder -> true
            isNewer && accuracyDelta <= 0f -> true
            isSignificantlyNewer && !isSignificantlyLessAccurate -> true
            else -> false
        }
    }

    /**
     * Resolves exact neighborhood/district (e.g. "Cipó-Guaçu") with city/state context,
     * falling back to BigDataCloud reverse geocoding if Android Geocoder returns blank.
     */
    private fun reverseGeocodeExact(location: Location): GeoNames {
        val fromAndroid = reverseGeocodeAndroid(location)
        if (fromAndroid != null && fromAndroid.primaryName.isNotBlank() && fromAndroid.primaryName != "Localização atual") {
            return fromAndroid
        }
        return reverseGeocodeBigDataCloud(location) ?: fromAndroid ?: GeoNames(
            primaryName = "Localização atual",
            region = "",
            country = "",
            countryCode = ""
        )
    }

    @Suppress("DEPRECATION")
    private fun reverseGeocodeAndroid(location: Location): GeoNames? {
        return runCatching {
            if (!Geocoder.isPresent()) return@runCatching null
            val geocoder = Geocoder(context, Locale("pt", "BR"))
            val addr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                var resolved: android.location.Address? = null
                val latch = java.util.concurrent.CountDownLatch(1)
                geocoder.getFromLocation(location.latitude, location.longitude, 1) { list ->
                    resolved = list.firstOrNull()
                    latch.countDown()
                }
                latch.await(2500, TimeUnit.MILLISECONDS)
                resolved
            } else {
                geocoder.getFromLocation(location.latitude, location.longitude, 1)?.firstOrNull()
            } ?: return@runCatching null

            val district = WeatherSecurityValidator.sanitizeFeedText(addr.subLocality, 60)
            val city = WeatherSecurityValidator.sanitizeFeedText(addr.locality ?: addr.subAdminArea, 60)
            val state = WeatherSecurityValidator.sanitizeFeedText(addr.adminArea, 40)

            val primary = when {
                district.isNotBlank() -> district
                city.isNotBlank() -> city
                state.isNotBlank() -> state
                else -> "Localização atual"
            }
            val regionLabel = buildList {
                if (district.isNotBlank() && city.isNotBlank() && !city.equals(district, ignoreCase = true)) {
                    add(city)
                }
                if (state.isNotBlank() && !state.equals(primary, ignoreCase = true)) {
                    add(state)
                }
            }.joinToString(" · ")

            GeoNames(
                primaryName = primary,
                region = regionLabel,
                country = WeatherSecurityValidator.sanitizeFeedText(addr.countryName, 40),
                countryCode = addr.countryCode.orEmpty().uppercase(Locale.ROOT).take(4)
            )
        }.getOrNull()
    }

    private fun reverseGeocodeBigDataCloud(location: Location): GeoNames? {
        return runCatching {
            val url = String.format(
                Locale.ROOT,
                "https://api.bigdatacloud.net/data/reverse-geocode-client?latitude=%.5f&longitude=%.5f&localityLanguage=pt",
                location.latitude,
                location.longitude
            )
            val request = Request.Builder().url(url).get().build()
            geoHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val bodyObj = response.body ?: return@use null
                if (bodyObj.contentLength() > 64 * 1024L) return@use null
                val body = bodyObj.string()
                if (body.length > 64 * 1024) return@use null
                val json = JSONObject(body)
                val locality = WeatherSecurityValidator.sanitizeFeedText(json.optString("locality"), 60)
                val city = WeatherSecurityValidator.sanitizeFeedText(json.optString("city"), 60)
                val subdivision = WeatherSecurityValidator.sanitizeFeedText(json.optString("principalSubdivision"), 40)
                val country = WeatherSecurityValidator.sanitizeFeedText(json.optString("countryName"), 40)
                val countryCode = json.optString("countryCode").uppercase(Locale.ROOT).take(4)

                // Prefer exact district/locality (e.g. "Cipó-Guaçu") over broader municipality
                val primary = locality.ifBlank { city }.ifBlank { subdivision }.ifBlank { return@use null }
                val regionLabel = buildList {
                    if (city.isNotBlank() && !city.equals(primary, ignoreCase = true)) add(city)
                    if (subdivision.isNotBlank() && !subdivision.equals(primary, ignoreCase = true)) add(subdivision)
                }.joinToString(" · ")

                GeoNames(
                    primaryName = primary,
                    region = regionLabel,
                    country = country,
                    countryCode = countryCode
                )
            }
        }.getOrNull()
    }

    private data class GeoNames(
        val primaryName: String,
        val region: String,
        val country: String,
        val countryCode: String
    )
}
