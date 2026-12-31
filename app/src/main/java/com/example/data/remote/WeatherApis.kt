package com.example.data.remote

import com.example.data.remote.dto.AirQualityResponse
import com.example.data.remote.dto.GeocodingResponse
import com.example.data.remote.dto.HistoricalArchiveResponse
import com.example.data.remote.dto.InmetAlertsResponse
import com.example.data.remote.dto.NwsAlertsResponse
import com.example.data.remote.dto.OpenMeteoForecastResponse
import com.example.data.remote.dto.OpenMeteoModelComparisonResponse
import com.example.data.remote.dto.PhotonGeocodingResponse
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Query

interface OpenMeteoForecastApi {
    @GET("v1/forecast")
    suspend fun getForecast(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String =
            "temperature_2m,relative_humidity_2m,apparent_temperature,is_day,precipitation,weather_code,cloud_cover,pressure_msl,wind_speed_10m,wind_direction_10m,wind_gusts_10m",
        @Query("minutely_15") minutely15: String =
            "precipitation,precipitation_probability,weather_code",
        @Query("hourly") hourly: String =
            "temperature_2m,apparent_temperature,precipitation_probability,precipitation,weather_code,wind_speed_10m,wind_gusts_10m,uv_index,dew_point_2m,visibility,pressure_msl,is_day",
        @Query("daily") daily: String =
            "weather_code,temperature_2m_max,temperature_2m_min,apparent_temperature_max,sunrise,sunset,uv_index_max,precipitation_sum,precipitation_probability_max,wind_speed_10m_max,wind_gusts_10m_max",
        @Query("models") models: String? = null,
        @Query("timezone") timezone: String = "auto",
        @Query("past_days") pastDays: Int = 1,
        @Query("forecast_days") forecastDays: Int = 7,
        @Query("forecast_hours") forecastHours: Int = 48,
        @Query("forecast_minutely_15") forecastMinutely15: Int = 12
    ): OpenMeteoForecastResponse

    @GET("v1/forecast")
    suspend fun getModelComparison(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("hourly") hourly: String =
            "temperature_2m,precipitation_probability,precipitation,wind_speed_10m",
        @Query("daily") daily: String =
            "temperature_2m_max,temperature_2m_min,precipitation_probability_max,precipitation_sum,wind_speed_10m_max,wind_gusts_10m_max",
        @Query("models") models: String = "ecmwf_ifs025,gfs_seamless,icon_seamless,gem_seamless",
        @Query("timezone") timezone: String = "auto",
        @Query("forecast_days") forecastDays: Int = 7,
        @Query("forecast_hours") forecastHours: Int = 36
    ): OpenMeteoModelComparisonResponse
}

interface OpenMeteoAirQualityApi {
    @GET("v1/air-quality")
    suspend fun getAirQuality(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String = "european_aqi,us_aqi,pm2_5,pm10,ozone,dust",
        @Query("hourly") hourly: String = "european_aqi,pm2_5,dust,grass_pollen,birch_pollen,ragweed_pollen",
        @Query("forecast_hours") forecastHours: Int = 24,
        @Query("timezone") timezone: String = "auto"
    ): AirQualityResponse
}

interface OpenMeteoArchiveApi {
    @GET("v1/archive")
    suspend fun getDailyHistorical(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("start_date") startDate: String,
        @Query("end_date") endDate: String,
        @Query("daily") daily: String = "temperature_2m_max",
        @Query("timezone") timezone: String = "auto"
    ): HistoricalArchiveResponse
}

interface OpenMeteoGeocodingApi {
    @GET("v1/search")
    suspend fun searchCities(
        @Query("name") query: String,
        @Query("count") count: Int = 20,
        @Query("language") language: String = "pt",
        @Query("format") format: String = "json"
    ): GeocodingResponse
}

interface PhotonGeocodingApi {
    @GET("api/")
    suspend fun searchPlaces(
        @Query("q") query: String,
        @Query("limit") limit: Int = 12
    ): PhotonGeocodingResponse
}

interface NwsAlertsApi {
    @GET("alerts/active")
    suspend fun getActiveAlerts(
        @Query("point") point: String,
        @Header("User-Agent") userAgent: String = "ATMOS-Weather-Android/1.0 (https://open-meteo.com)",
        @Header("Accept") accept: String = "application/geo+json"
    ): NwsAlertsResponse
}

interface InmetAlertsApi {
    @GET("avisos/ativos")
    suspend fun getActiveWarnings(): InmetAlertsResponse
}
