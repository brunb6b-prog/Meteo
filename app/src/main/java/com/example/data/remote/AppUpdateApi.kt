package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers

@JsonClass(generateAdapter = true)
data class GitHubReleaseAssetDto(
    val name: String? = null,
    val size: Long? = null,
    @Json(name = "browser_download_url") val browserDownloadUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class GitHubReleaseDto(
    @Json(name = "tag_name") val tagName: String? = null,
    val name: String? = null,
    val body: String? = null,
    @Json(name = "html_url") val htmlUrl: String? = null,
    val draft: Boolean? = null,
    val prerelease: Boolean? = null,
    val assets: List<GitHubReleaseAssetDto>? = null
)

interface AppUpdateApi {
    @Headers("Accept: application/vnd.github+json")
    @GET("repos/brunb6b-prog/Meteo/releases/latest")
    suspend fun getLatestRelease(
        @Header("User-Agent") userAgent: String = "ATMOS-Weather-Android"
    ): GitHubReleaseDto

    @Headers("Accept: application/vnd.github+json")
    @GET("repos/brunb6b-prog/Meteo/releases?per_page=5")
    suspend fun getRecentReleases(
        @Header("User-Agent") userAgent: String = "ATMOS-Weather-Android"
    ): List<GitHubReleaseDto>
}
