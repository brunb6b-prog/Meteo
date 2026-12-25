package com.example.data.repository

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.core.security.WeatherSecurityValidator
import com.example.domain.model.WeatherLocation
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume

/**
 * On-demand, privacy-minimal coarse location fetcher.
 * Never requests background location or fine GPS accuracy.
 */
class LocationProvider(private val context: Context) {

    fun hasLocationPermission(): Boolean {
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return coarse
    }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocationOrNull(): WeatherLocation? = withContext(Dispatchers.IO) {
        if (!hasLocationPermission()) return@withContext null
        val client = LocationServices.getFusedLocationProviderClient(context)
        val location = fetchLastOrCurrentLocation(client) ?: return@withContext null
        if (!WeatherSecurityValidator.isValidCoordinates(location.latitude, location.longitude)) {
            return@withContext null
        }
        val (cityName, region, country, countryCode) = reverseGeocodeSafe(location)
        WeatherLocation(
            id = "gps_${WeatherSecurityValidator.locationKey(location.latitude, location.longitude)}",
            name = cityName,
            region = region,
            country = country,
            countryCode = countryCode,
            latitude = location.latitude,
            longitude = location.longitude,
            timezone = "auto",
            isFromGps = true
        )
    }

    @SuppressLint("MissingPermission")
    private suspend fun fetchLastOrCurrentLocation(
        client: com.google.android.gms.location.FusedLocationProviderClient
    ): Location? = suspendCancellableCoroutine { cont ->
        val tokenSource = CancellationTokenSource()
        cont.invokeOnCancellation { tokenSource.cancel() }

        client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, tokenSource.token)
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
                client.lastLocation
                    .addOnSuccessListener { last -> if (cont.isActive) cont.resume(last) }
                    .addOnFailureListener { if (cont.isActive) cont.resume(null) }
            }
    }

    @Suppress("DEPRECATION")
    private fun reverseGeocodeSafe(location: Location): GeoNames {
        return runCatching {
            if (!Geocoder.isPresent()) return@runCatching GeoNames("Localização atual", "", "", "")
            val geocoder = Geocoder(context, Locale("pt", "BR"))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                var result: GeoNames? = null
                val latch = java.util.concurrent.CountDownLatch(1)
                geocoder.getFromLocation(location.latitude, location.longitude, 1) { list ->
                    val addr = list.firstOrNull()
                    if (addr != null) {
                        result = GeoNames(
                            city = WeatherSecurityValidator.sanitizeFeedText(
                                addr.locality ?: addr.subAdminArea ?: addr.adminArea,
                                60
                            ).ifBlank { "Localização atual" },
                            region = WeatherSecurityValidator.sanitizeFeedText(addr.adminArea, 40),
                            country = WeatherSecurityValidator.sanitizeFeedText(addr.countryName, 40),
                            countryCode = addr.countryCode.orEmpty().uppercase(Locale.ROOT).take(4)
                        )
                    }
                    latch.countDown()
                }
                latch.await(2, java.util.concurrent.TimeUnit.SECONDS)
                result ?: GeoNames("Localização atual", "", "", "")
            } else {
                val addr = geocoder.getFromLocation(location.latitude, location.longitude, 1)?.firstOrNull()
                if (addr != null) {
                    GeoNames(
                        city = WeatherSecurityValidator.sanitizeFeedText(
                            addr.locality ?: addr.subAdminArea ?: addr.adminArea,
                            60
                        ).ifBlank { "Localização atual" },
                        region = WeatherSecurityValidator.sanitizeFeedText(addr.adminArea, 40),
                        country = WeatherSecurityValidator.sanitizeFeedText(addr.countryName, 40),
                        countryCode = addr.countryCode.orEmpty().uppercase(Locale.ROOT).take(4)
                    )
                } else GeoNames("Localização atual", "", "", "")
            }
        }.getOrDefault(GeoNames("Localização atual", "", "", ""))
    }

    private data class GeoNames(
        val city: String,
        val region: String,
        val country: String,
        val countryCode: String
    )
}
