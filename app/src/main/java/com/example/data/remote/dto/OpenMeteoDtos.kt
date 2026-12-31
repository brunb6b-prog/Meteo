package com.example.data.remote.dto

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class OpenMeteoForecastResponse(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val timezone: String? = null,
    val current: CurrentDto? = null,
    @Json(name = "minutely_15") val minutely15: Minutely15Dto? = null,
    val hourly: HourlyDto? = null,
    val daily: DailyDto? = null
)

@JsonClass(generateAdapter = true)
data class Minutely15Dto(
    val time: List<String>? = null,
    val precipitation: List<Double?>? = null,
    @Json(name = "precipitation_probability") val precipitationProbability: List<Int?>? = null,
    @Json(name = "weather_code") val weatherCode: List<Int?>? = null
)

@JsonClass(generateAdapter = true)
data class OpenMeteoModelComparisonResponse(
    val hourly: ModelComparisonHourlyDto? = null,
    val daily: ModelComparisonDailyDto? = null
)

@JsonClass(generateAdapter = true)
data class ModelComparisonHourlyDto(
    val time: List<String>? = null,
    @Json(name = "temperature_2m_ecmwf_ifs025") val tempEcmwf: List<Double?>? = null,
    @Json(name = "temperature_2m_gfs_seamless") val tempGfs: List<Double?>? = null,
    @Json(name = "temperature_2m_icon_seamless") val tempIcon: List<Double?>? = null,
    @Json(name = "temperature_2m_gem_seamless") val tempGem: List<Double?>? = null,
    @Json(name = "precipitation_probability_ecmwf_ifs025") val rainProbEcmwf: List<Int?>? = null,
    @Json(name = "precipitation_probability_gfs_seamless") val rainProbGfs: List<Int?>? = null,
    @Json(name = "precipitation_probability_icon_seamless") val rainProbIcon: List<Int?>? = null,
    @Json(name = "precipitation_probability_gem_seamless") val rainProbGem: List<Int?>? = null,
    @Json(name = "precipitation_ecmwf_ifs025") val rainMmEcmwf: List<Double?>? = null,
    @Json(name = "precipitation_gfs_seamless") val rainMmGfs: List<Double?>? = null,
    @Json(name = "precipitation_icon_seamless") val rainMmIcon: List<Double?>? = null,
    @Json(name = "precipitation_gem_seamless") val rainMmGem: List<Double?>? = null,
    @Json(name = "wind_speed_10m_ecmwf_ifs025") val windEcmwf: List<Double?>? = null,
    @Json(name = "wind_speed_10m_gfs_seamless") val windGfs: List<Double?>? = null,
    @Json(name = "wind_speed_10m_icon_seamless") val windIcon: List<Double?>? = null,
    @Json(name = "wind_speed_10m_gem_seamless") val windGem: List<Double?>? = null
)

@JsonClass(generateAdapter = true)
data class ModelComparisonDailyDto(
    val time: List<String>? = null,
    @Json(name = "temperature_2m_max_ecmwf_ifs025") val tempMaxEcmwf: List<Double?>? = null,
    @Json(name = "temperature_2m_max_gfs_seamless") val tempMaxGfs: List<Double?>? = null,
    @Json(name = "temperature_2m_max_icon_seamless") val tempMaxIcon: List<Double?>? = null,
    @Json(name = "temperature_2m_max_gem_seamless") val tempMaxGem: List<Double?>? = null,
    @Json(name = "temperature_2m_min_ecmwf_ifs025") val tempMinEcmwf: List<Double?>? = null,
    @Json(name = "temperature_2m_min_gfs_seamless") val tempMinGfs: List<Double?>? = null,
    @Json(name = "temperature_2m_min_icon_seamless") val tempMinIcon: List<Double?>? = null,
    @Json(name = "temperature_2m_min_gem_seamless") val tempMinGem: List<Double?>? = null,
    @Json(name = "precipitation_probability_max_ecmwf_ifs025") val rainProbEcmwf: List<Int?>? = null,
    @Json(name = "precipitation_probability_max_gfs_seamless") val rainProbGfs: List<Int?>? = null,
    @Json(name = "precipitation_probability_max_icon_seamless") val rainProbIcon: List<Int?>? = null,
    @Json(name = "precipitation_probability_max_gem_seamless") val rainProbGem: List<Int?>? = null,
    @Json(name = "precipitation_sum_ecmwf_ifs025") val rainSumEcmwf: List<Double?>? = null,
    @Json(name = "precipitation_sum_gfs_seamless") val rainSumGfs: List<Double?>? = null,
    @Json(name = "precipitation_sum_icon_seamless") val rainSumIcon: List<Double?>? = null,
    @Json(name = "precipitation_sum_gem_seamless") val rainSumGem: List<Double?>? = null,
    @Json(name = "wind_speed_10m_max_ecmwf_ifs025") val windMaxEcmwf: List<Double?>? = null,
    @Json(name = "wind_speed_10m_max_gfs_seamless") val windMaxGfs: List<Double?>? = null,
    @Json(name = "wind_speed_10m_max_icon_seamless") val windMaxIcon: List<Double?>? = null,
    @Json(name = "wind_speed_10m_max_gem_seamless") val windMaxGem: List<Double?>? = null,
    @Json(name = "wind_gusts_10m_max_ecmwf_ifs025") val windGustMaxEcmwf: List<Double?>? = null,
    @Json(name = "wind_gusts_10m_max_gfs_seamless") val windGustMaxGfs: List<Double?>? = null,
    @Json(name = "wind_gusts_10m_max_icon_seamless") val windGustMaxIcon: List<Double?>? = null,
    @Json(name = "wind_gusts_10m_max_gem_seamless") val windGustMaxGem: List<Double?>? = null
)

@JsonClass(generateAdapter = true)
data class CurrentDto(
    val time: String? = null,
    @Json(name = "temperature_2m") val temperature2m: Double? = null,
    @Json(name = "relative_humidity_2m") val relativeHumidity2m: Int? = null,
    @Json(name = "apparent_temperature") val apparentTemperature: Double? = null,
    @Json(name = "is_day") val isDay: Int? = null,
    val precipitation: Double? = null,
    @Json(name = "weather_code") val weatherCode: Int? = null,
    @Json(name = "cloud_cover") val cloudCover: Int? = null,
    @Json(name = "pressure_msl") val pressureMsl: Double? = null,
    @Json(name = "wind_speed_10m") val windSpeed10m: Double? = null,
    @Json(name = "wind_direction_10m") val windDirection10m: Int? = null,
    @Json(name = "wind_gusts_10m") val windGusts10m: Double? = null
)

@JsonClass(generateAdapter = true)
data class HourlyDto(
    val time: List<String>? = null,
    @Json(name = "temperature_2m") val temperature2m: List<Double?>? = null,
    @Json(name = "apparent_temperature") val apparentTemperature: List<Double?>? = null,
    @Json(name = "precipitation_probability") val precipitationProbability: List<Int?>? = null,
    val precipitation: List<Double?>? = null,
    @Json(name = "weather_code") val weatherCode: List<Int?>? = null,
    @Json(name = "wind_speed_10m") val windSpeed10m: List<Double?>? = null,
    @Json(name = "wind_gusts_10m") val windGusts10m: List<Double?>? = null,
    @Json(name = "uv_index") val uvIndex: List<Double?>? = null,
    @Json(name = "dew_point_2m") val dewPoint2m: List<Double?>? = null,
    val visibility: List<Double?>? = null,
    @Json(name = "pressure_msl") val pressureMsl: List<Double?>? = null,
    @Json(name = "is_day") val isDay: List<Int?>? = null
)

@JsonClass(generateAdapter = true)
data class DailyDto(
    val time: List<String>? = null,
    @Json(name = "weather_code") val weatherCode: List<Int?>? = null,
    @Json(name = "temperature_2m_max") val temperature2mMax: List<Double?>? = null,
    @Json(name = "temperature_2m_min") val temperature2mMin: List<Double?>? = null,
    @Json(name = "apparent_temperature_max") val apparentTemperatureMax: List<Double?>? = null,
    val sunrise: List<String?>? = null,
    val sunset: List<String?>? = null,
    @Json(name = "uv_index_max") val uvIndexMax: List<Double?>? = null,
    @Json(name = "precipitation_sum") val precipitationSum: List<Double?>? = null,
    @Json(name = "precipitation_probability_max") val precipitationProbabilityMax: List<Int?>? = null,
    @Json(name = "wind_speed_10m_max") val windSpeed10mMax: List<Double?>? = null,
    @Json(name = "wind_gusts_10m_max") val windGusts10mMax: List<Double?>? = null
)

@JsonClass(generateAdapter = true)
data class AirQualityResponse(
    val current: AirQualityCurrentDto? = null,
    val hourly: AirQualityHourlyDto? = null
)

@JsonClass(generateAdapter = true)
data class AirQualityCurrentDto(
    @Json(name = "european_aqi") val europeanAqi: Int? = null,
    @Json(name = "us_aqi") val usAqi: Int? = null,
    @Json(name = "pm2_5") val pm25: Double? = null,
    val pm10: Double? = null,
    val ozone: Double? = null,
    val dust: Double? = null
)

@JsonClass(generateAdapter = true)
data class AirQualityHourlyDto(
    val time: List<String>? = null,
    @Json(name = "european_aqi") val europeanAqi: List<Int?>? = null,
    @Json(name = "pm2_5") val pm25: List<Double?>? = null,
    val dust: List<Double?>? = null,
    @Json(name = "grass_pollen") val grassPollen: List<Double?>? = null,
    @Json(name = "birch_pollen") val birchPollen: List<Double?>? = null,
    @Json(name = "ragweed_pollen") val ragweedPollen: List<Double?>? = null
)

@JsonClass(generateAdapter = true)
data class HistoricalArchiveResponse(
    val daily: HistoricalDailyDto? = null
)

@JsonClass(generateAdapter = true)
data class HistoricalDailyDto(
    val time: List<String>? = null,
    @Json(name = "temperature_2m_max") val temperature2mMax: List<Double?>? = null
)

@JsonClass(generateAdapter = true)
data class GeocodingResponse(
    val results: List<GeocodingResultDto>? = null
)

@JsonClass(generateAdapter = true)
data class GeocodingResultDto(
    val id: Long? = null,
    val name: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val country: String? = null,
    @Json(name = "country_code") val countryCode: String? = null,
    val admin1: String? = null,
    val timezone: String? = null
)

@JsonClass(generateAdapter = true)
data class PhotonGeocodingResponse(
    val features: List<PhotonFeatureDto>? = null
)

@JsonClass(generateAdapter = true)
data class PhotonFeatureDto(
    val geometry: PhotonGeometryDto? = null,
    val properties: PhotonPropertiesDto? = null
)

@JsonClass(generateAdapter = true)
data class PhotonGeometryDto(
    val coordinates: List<Double>? = null // [lon, lat]
)

@JsonClass(generateAdapter = true)
data class PhotonPropertiesDto(
    @Json(name = "osm_id") val osmId: Long? = null,
    val name: String? = null,
    val city: String? = null,
    val district: String? = null,
    val county: String? = null,
    val state: String? = null,
    val country: String? = null,
    @Json(name = "countrycode") val countryCode: String? = null,
    val type: String? = null
)
