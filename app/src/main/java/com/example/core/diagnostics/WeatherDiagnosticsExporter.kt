package com.example.core.diagnostics

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.data.repository.MemoryDiagnostics
import com.example.domain.model.WeatherSnapshot
import com.example.domain.verification.ModelSkillSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/**
 * Generates anonymized diagnostic and weather-memory exports (JSON / CSV) without
 * precise GPS coordinates, tokens, or sensitive device data, sharing safely via FileProvider.
 */
object WeatherDiagnosticsExporter {

    private fun jsonStr(value: String): String = buildString {
        append('"')
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (ch.code < 0x20) append(String.format(Locale.ROOT, "\\u%04x", ch.code)) else append(ch)
            }
        }
        append('"')
    }

    private fun jsonNum(value: Double): String =
        if (value.isFinite()) String.format(Locale.ROOT, "%.4f", value) else "null"

    fun buildJsonReport(
        diagnostics: MemoryDiagnostics,
        skillSummaries: List<ModelSkillSummary>,
        snapshot: WeatherSnapshot?
    ): String = buildString {
        appendLine("{")
        appendLine("  \"app\": \"ATMOS\",")
        appendLine("  \"versionName\": ${jsonStr(BuildConfig.VERSION_NAME)},")
        appendLine("  \"versionCode\": ${BuildConfig.VERSION_CODE},")
        appendLine("  \"exportedAtEpochMs\": ${System.currentTimeMillis()},")
        appendLine("  \"memory\": {")
        appendLine("    \"observations\": ${diagnostics.observationCount},")
        appendLine("    \"forecastArchive\": ${diagnostics.forecastArchiveCount},")
        appendLine("    \"verifications\": ${diagnostics.verificationCount}")
        appendLine("  },")
        if (snapshot != null) {
            appendLine("  \"activeForecastMeta\": {")
            appendLine("    \"cityName\": ${jsonStr(snapshot.location.name)},")
            appendLine("    \"timezone\": ${jsonStr(snapshot.location.timezone)},")
            appendLine("    \"source\": ${jsonStr(snapshot.sourceName)},")
            appendLine("    \"model\": ${jsonStr(snapshot.modelLabel ?: "AUTO")},")
            appendLine("    \"isFromCache\": ${snapshot.isFromCache},")
            appendLine("    \"fetchedAtEpochMs\": ${snapshot.fetchedAtEpochMs},")
            appendLine("    \"hourlyPoints\": ${snapshot.hourly.size},")
            appendLine("    \"dailyPoints\": ${snapshot.daily.size}")
            appendLine("  },")
        }
        append("  \"verifiedModelSkills\": [")
        if (skillSummaries.isNotEmpty()) {
            appendLine()
            skillSummaries.forEachIndexed { idx, s ->
                append("    {")
                append("\"model\": ${jsonStr(s.modelName)}, ")
                append("\"samples\": ${s.sampleCount}, ")
                append("\"tempMaeC\": ${jsonNum(s.tempMaeC)}, ")
                append("\"windMaeKmh\": ${jsonNum(s.windMaeKmh)}, ")
                append("\"rainBrierScore\": ${jsonNum(s.rainBrierScore)}, ")
                append("\"adaptiveEnabled\": ${s.hasEnoughSamplesForAdaptiveWeights}")
                append("}")
                if (idx < skillSummaries.lastIndex) append(",")
                appendLine()
            }
            append("  ")
        }
        appendLine("]")
        append("}")
    }

    fun buildCsvReport(
        diagnostics: MemoryDiagnostics,
        skillSummaries: List<ModelSkillSummary>
    ): String {
        val sb = StringBuilder()
        sb.appendLine("type,name,samples,temp_mae_c,wind_mae_kmh,rain_brier_score,adaptive_enabled")
        sb.appendLine("memory,observations,${diagnostics.observationCount},,,,")
        sb.appendLine("memory,forecast_archive,${diagnostics.forecastArchiveCount},,,,")
        sb.appendLine("memory,verifications,${diagnostics.verificationCount},,,,")
        skillSummaries.forEach { s ->
            val tMae = String.format(Locale.ROOT, "%.3f", s.tempMaeC)
            val wMae = String.format(Locale.ROOT, "%.3f", s.windMaeKmh)
            val brier = String.format(Locale.ROOT, "%.4f", s.rainBrierScore)
            sb.appendLine("model_skill,${s.modelName.replace(",", " ")},${s.sampleCount},$tMae,$wMae,$brier,${s.hasEnoughSamplesForAdaptiveWeights}")
        }
        return sb.toString()
    }

    suspend fun shareReport(
        context: Context,
        format: String,
        content: String
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val sharedDir = File(context.cacheDir, "shared").apply { mkdirs() }
            val ext = if (format.equals("csv", ignoreCase = true)) "csv" else "json"
            val mime = if (ext == "csv") "text/csv" else "application/json"
            val outFile = File(sharedDir, "atmos_diagnostico_v${BuildConfig.VERSION_NAME}.$ext")
            outFile.writeText(content, Charsets.UTF_8)

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Exportar relatório ATMOS ($ext)").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            withContext(Dispatchers.Main) {
                context.startActivity(chooser)
            }
            true
        }.getOrDefault(false)
    }
}
