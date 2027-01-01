package com.example.data.repository

import com.example.BuildConfig
import com.example.core.security.WeatherSecurityValidator
import com.example.data.remote.AppUpdateApi
import com.example.data.remote.NetworkModule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.util.Locale

data class AppUpdateInfo(
    val currentVersion: String,
    val latestVersion: String,
    val title: String,
    val notes: String,
    val downloadUrl: String,
    val sizeLabel: String?
)

sealed class AppUpdateCheckResult {
    data class UpdateAvailable(val info: AppUpdateInfo) : AppUpdateCheckResult()
    data class UpToDate(val latestPublishedVersion: String) : AppUpdateCheckResult()
    data object NoPublicRelease : AppUpdateCheckResult()
    data object Unavailable : AppUpdateCheckResult()
}

/**
 * Checks public releases for a newer ATMOS version and validates download links
 * strictly over HTTPS without requesting install permissions or dynamic code loading.
 */
class AppUpdateChecker(
    private val updateApi: AppUpdateApi = NetworkModule.appUpdateApi
) {
    suspend fun checkForUpdate(
        installedVersion: String = BuildConfig.VERSION_NAME
    ): AppUpdateCheckResult = withContext(Dispatchers.IO) {
        try {
            val release = try {
                val latest = updateApi.getLatestRelease()
                if (latest.draft == true || latest.prerelease == true) null else latest
            } catch (http: HttpException) {
                if (http.code() == 404) {
                    updateApi.getRecentReleases()
                        .firstOrNull { it.draft != true && it.prerelease != true && !it.tagName.isNullOrBlank() }
                } else {
                    throw http
                }
            } ?: return@withContext AppUpdateCheckResult.NoPublicRelease

            val rawTag = release.tagName?.trim().orEmpty()
            if (rawTag.isBlank()) return@withContext AppUpdateCheckResult.NoPublicRelease

            val cleanVersion = normalizeVersionDisplay(rawTag)
            if (!isNewerVersion(installedVersion, rawTag)) {
                return@withContext AppUpdateCheckResult.UpToDate(cleanVersion)
            }

            val apkAsset = release.assets.orEmpty().firstOrNull { asset ->
                val url = asset.browserDownloadUrl
                asset.name.orEmpty().endsWith(".apk", ignoreCase = true) &&
                    !url.isNullOrBlank()
            }

            val rawUrl = apkAsset?.browserDownloadUrl ?: release.htmlUrl
            val safeUrl = WeatherSecurityValidator.validateExternalHttpsUrl(rawUrl)
                ?: return@withContext AppUpdateCheckResult.Unavailable

            val cleanTitle = WeatherSecurityValidator.sanitizeFeedText(
                release.name?.takeIf { it.isNotBlank() } ?: "Versão $cleanVersion",
                80
            )
            val cleanNotes = sanitizeReleaseNotes(release.body)
            val sizeLabel = apkAsset?.size?.let(::formatSizeLabel)

            AppUpdateCheckResult.UpdateAvailable(
                AppUpdateInfo(
                    currentVersion = normalizeVersionDisplay(installedVersion),
                    latestVersion = cleanVersion,
                    title = cleanTitle,
                    notes = cleanNotes,
                    downloadUrl = safeUrl,
                    sizeLabel = sizeLabel
                )
            )
        } catch (http: HttpException) {
            if (http.code() == 404) AppUpdateCheckResult.NoPublicRelease
            else AppUpdateCheckResult.Unavailable
        } catch (_: Throwable) {
            AppUpdateCheckResult.Unavailable
        }
    }

    companion object {
        fun normalizeVersionDisplay(raw: String): String {
            return raw.trim().removePrefix("v").removePrefix("V").ifBlank { raw.trim() }
        }

        fun parseVersionSegments(raw: String): List<Int> {
            val cleaned = normalizeVersionDisplay(raw)
                .substringBefore("-")
                .substringBefore("+")
            if (cleaned.isBlank()) return emptyList()
            return cleaned.split(".")
                .mapNotNull { part -> part.filter(Char::isDigit).toIntOrNull() }
        }

        fun isNewerVersion(current: String, candidate: String): Boolean {
            val currentParts = parseVersionSegments(current)
            val candidateParts = parseVersionSegments(candidate)
            if (currentParts.isEmpty() || candidateParts.isEmpty()) return false
            val maxLen = maxOf(currentParts.size, candidateParts.size)
            for (i in 0 until maxLen) {
                val c = currentParts.getOrElse(i) { 0 }
                val n = candidateParts.getOrElse(i) { 0 }
                if (n != c) return n > c
            }
            return false
        }

        private fun sanitizeReleaseNotes(raw: String?): String {
            if (raw.isNullOrBlank()) return "Melhorias gerais de desempenho e estabilidade."
            val cleaned = raw
                .replace(Regex("<[^>]*>"), " ")
                .replace(Regex("[\\p{Cntrl}&&[^\\n]]"), "")
                .replace(Regex("^#+\\s*", RegexOption.MULTILINE), "")
                .replace("**", "")
                .replace("`", "")
                .replace(Regex("\\r\\n"), "\n")
                .trim()
                .take(700)
            return cleaned.ifBlank { "Melhorias gerais de desempenho e estabilidade." }
        }

        private fun formatSizeLabel(bytes: Long): String? {
            if (bytes <= 0L) return null
            val mb = bytes / (1024.0 * 1024.0)
            return if (mb >= 1.0) {
                String.format(Locale.forLanguageTag("pt-BR"), "%.1f MB", mb)
            } else {
                val kb = (bytes / 1024.0).coerceAtLeast(1.0)
                String.format(Locale.forLanguageTag("pt-BR"), "%.0f KB", kb)
            }
        }

        /** Computes SHA-256 hex digest of a downloaded file for integrity validation. */
        fun computeSha256Hex(file: java.io.File): String? = runCatching {
            if (!file.exists() || !file.isFile) return@runCatching null
            val digest = java.security.MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(8192)
                var read = input.read(buffer)
                while (read != -1) {
                    digest.update(buffer, 0, read)
                    read = input.read(buffer)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        }.getOrNull()

        /** Verifies that a local APK archive matches expected packageName and advances versionCode. */
        @Suppress("DEPRECATION")
        fun verifyApkMetadata(
            context: android.content.Context,
            apkPath: String,
            expectedPackageName: String = context.packageName,
            installedVersionCode: Long = BuildConfig.VERSION_CODE.toLong()
        ): Boolean = runCatching {
            val info = context.packageManager.getPackageArchiveInfo(apkPath, 0) ?: return@runCatching false
            val archiveCode = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                info.longVersionCode
            } else {
                info.versionCode.toLong()
            }
            info.packageName == expectedPackageName && archiveCode > installedVersionCode
        }.getOrDefault(false)
    }
}
