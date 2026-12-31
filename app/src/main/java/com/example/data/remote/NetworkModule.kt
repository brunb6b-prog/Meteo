package com.example.data.remote

import com.example.core.security.WeatherSecurityValidator
import com.squareup.moshi.Moshi
import okhttp3.ConnectionSpec
import okhttp3.OkHttpClient
import okhttp3.TlsVersion
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Hardened networking factory enforcing modern TLS (1.2+), zero cleartext traffic,
 * strict timeouts, and no request/coordinate logging.
 */
object NetworkModule {

    private val modernTlsSpec: ConnectionSpec = ConnectionSpec.Builder(ConnectionSpec.MODERN_TLS)
        .tlsVersions(TlsVersion.TLS_1_3, TlsVersion.TLS_1_2)
        .build()

    val moshi: Moshi = Moshi.Builder().build()

    private val baseOkHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectionSpecs(listOf(modernTlsSpec))
        .followRedirects(false)
        .followSslRedirects(true)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .callTimeout(18, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val alertsOkHttpClient: OkHttpClient = baseOkHttpClient.newBuilder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(7, TimeUnit.SECONDS)
        .callTimeout(9, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    private fun buildRetrofit(baseUrl: String, client: OkHttpClient = baseOkHttpClient): Retrofit {
        require(baseUrl.startsWith("https://")) { "Only HTTPS endpoints are permitted." }
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
    }

    val forecastApi: OpenMeteoForecastApi by lazy {
        buildRetrofit("https://api.open-meteo.com/").create(OpenMeteoForecastApi::class.java)
    }

    val airQualityApi: OpenMeteoAirQualityApi by lazy {
        buildRetrofit("https://air-quality-api.open-meteo.com/").create(OpenMeteoAirQualityApi::class.java)
    }

    val archiveApi: OpenMeteoArchiveApi by lazy {
        buildRetrofit("https://archive-api.open-meteo.com/", alertsOkHttpClient).create(OpenMeteoArchiveApi::class.java)
    }

    val geocodingApi: OpenMeteoGeocodingApi by lazy {
        buildRetrofit("https://geocoding-api.open-meteo.com/").create(OpenMeteoGeocodingApi::class.java)
    }

    val photonGeocodingApi: PhotonGeocodingApi by lazy {
        buildRetrofit("https://photon.komoot.io/", alertsOkHttpClient).create(PhotonGeocodingApi::class.java)
    }

    val nwsAlertsApi: NwsAlertsApi by lazy {
        buildRetrofit("https://api.weather.gov/", alertsOkHttpClient).create(NwsAlertsApi::class.java)
    }

    val inmetAlertsApi: InmetAlertsApi by lazy {
        buildRetrofit("https://apiprevmet3.inmet.gov.br/", alertsOkHttpClient).create(InmetAlertsApi::class.java)
    }

    val appUpdateApi: AppUpdateApi by lazy {
        buildRetrofit("https://api.github.com/", alertsOkHttpClient).create(AppUpdateApi::class.java)
    }

    val rainViewerApi: RainViewerApi by lazy {
        buildRetrofit("https://api.rainviewer.com/", alertsOkHttpClient).create(RainViewerApi::class.java)
    }

    val nasaEonetApi: NasaEonetApi by lazy {
        buildRetrofit("https://eonet.gsfc.nasa.gov/", alertsOkHttpClient).create(NasaEonetApi::class.java)
    }

    val tileOkHttpClient: OkHttpClient by lazy {
        baseOkHttpClient.newBuilder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .callTimeout(8, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .followRedirects(false)
            .addInterceptor { chain ->
                var request = chain.request()
                var response = chain.proceed(request)
                var hops = 0
                while (response.isRedirect && hops < 3) {
                    val location = response.header("Location") ?: break
                    val resolved = request.url.resolve(location)?.toString() ?: break
                    if (WeatherSecurityValidator.validateExternalHttpsUrl(resolved, radarOnly = true) == null) {
                        break
                    }
                    response.close()
                    request = request.newBuilder().url(resolved).build()
                    response = chain.proceed(request)
                    hops++
                }
                response
            }
            .build()
    }
}
