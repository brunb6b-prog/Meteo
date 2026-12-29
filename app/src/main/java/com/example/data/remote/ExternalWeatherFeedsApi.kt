package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import okhttp3.ResponseBody
import retrofit2.http.GET
import retrofit2.http.Query

@JsonClass(generateAdapter = true)
data class RainViewerMapsResponse(
    @Json(name = "version") val version: String? = null,
    @Json(name = "generated") val generated: Long? = null,
    @Json(name = "host") val host: String? = null,
    @Json(name = "radar") val radar: RainViewerRadarBlock? = null
)

@JsonClass(generateAdapter = true)
data class RainViewerRadarBlock(
    @Json(name = "past") val past: List<RainViewerFrameDto>? = null,
    @Json(name = "nowcast") val nowcast: List<RainViewerFrameDto>? = null
)

@JsonClass(generateAdapter = true)
data class RainViewerFrameDto(
    @Json(name = "time") val time: Long? = null,
    @Json(name = "path") val path: String? = null
)

interface RainViewerApi {
    @GET("public/weather-maps.json")
    suspend fun getWeatherMaps(): RainViewerMapsResponse
}

interface NasaEonetApi {
    @GET("api/v3/events")
    suspend fun getOpenEventsRaw(
        @Query("status") status: String = "open",
        @Query("limit") limit: Int = 60
    ): ResponseBody
}
