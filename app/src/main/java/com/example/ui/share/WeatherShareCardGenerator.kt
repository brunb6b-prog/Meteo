package com.example.ui.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import com.example.domain.model.HumanSummaryGenerator
import com.example.domain.model.TemperatureUnit
import com.example.domain.model.WeatherCodeMapper
import com.example.domain.model.WeatherSnapshot
import com.example.ui.components.AtmosphericPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Generates a high-resolution vertical weather card PNG using the active atmospheric
 * palette and launches the native Android Share Sheet via FileProvider (zero storage permissions).
 */
object WeatherShareCardGenerator {

    suspend fun shareWeatherCard(
        context: Context,
        snapshot: WeatherSnapshot,
        tempUnit: TemperatureUnit,
        palette: AtmosphericPalette
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = renderCardBitmap(snapshot, tempUnit, palette)
            val shareDir = File(context.cacheDir, "shared").apply { mkdirs() }
            val imageFile = File(shareDir, "atmos_clima.png")
            try {
                FileOutputStream(imageFile).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
                }
            } finally {
                bitmap.recycle()
            }

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                imageFile
            )

            val temp = HumanSummaryGenerator.formatTemperature(snapshot.current.temperatureC, tempUnit)
            val condition = WeatherCodeMapper.toLabel(snapshot.current.weatherCode, snapshot.current.isDay)
            val caption = "${snapshot.location.name}: $temp · $condition"

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, caption)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Compartilhar previsão").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    private fun renderCardBitmap(
        snapshot: WeatherSnapshot,
        tempUnit: TemperatureUnit,
        palette: AtmosphericPalette
    ): Bitmap {
        val width = 1080
        val height = 1350
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val topColor = palette.skyTop.toArgb()
        val midColor = palette.skyMiddle.toArgb()
        val bottomColor = palette.skyBottom.toArgb()
        val glowColor = palette.horizonGlow.toArgb()
        val accentColor = palette.accent.toArgb()

        // Base vertical atmospheric gradient
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, height.toFloat(),
                intArrayOf(topColor, midColor, bottomColor),
                floatArrayOf(0f, 0.56f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // Luminous horizon radial glow
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                width * 0.5f, height * 0.34f, width * 0.62f,
                intArrayOf(Color.argb(95, Color.red(glowColor), Color.green(glowColor), Color.blue(glowColor)), Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), glowPaint)

        // Soft inner editorial frame
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.argb(36, 255, 255, 255)
        }
        canvas.drawRoundRect(RectF(64f, 64f, width - 64f, height - 64f), 64f, 64f, framePaint)

        // Top date label
        val dateLabel = SimpleDateFormat("EEEE, d 'de' MMMM", Locale("pt", "BR"))
            .format(Date(snapshot.fetchedAtEpochMs))
            .replaceFirstChar { it.uppercaseChar() }

        val mutedText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(185, 232, 240, 250)
            textSize = 34f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        canvas.drawText(dateLabel, width / 2f, 190f, mutedText)

        // Location name
        val cityPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 68f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(snapshot.location.name.take(26), width / 2f, 290f, cityPaint)

        if (snapshot.location.region.isNotBlank()) {
            val regionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(165, 224, 234, 246)
                textSize = 32f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(snapshot.location.region, width / 2f, 346f, regionPaint)
        }

        // Condition pill
        val condition = WeatherCodeMapper.toLabel(snapshot.current.weatherCode, snapshot.current.isDay)
        val condPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 42f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        canvas.drawText(condition, width / 2f, 470f, condPaint)

        // Giant hero temperature
        val tempText = HumanSummaryGenerator.formatTemperature(snapshot.current.temperatureC, tempUnit)
        val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 270f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        canvas.drawText(tempText, width / 2f, 735f, heroPaint)

        // Feels like + min/max
        val today = snapshot.daily.firstOrNull()
        val feels = HumanSummaryGenerator.formatTemperature(snapshot.current.feelsLikeC, tempUnit)
        val max = today?.let { HumanSummaryGenerator.formatTemperature(it.tempMaxC, tempUnit) } ?: "--"
        val min = today?.let { HumanSummaryGenerator.formatTemperature(it.tempMinC, tempUnit) } ?: "--"
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 238, 244, 252)
            textSize = 36f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Sensação $feels  ·  Máx $max  ·  Mín $min", width / 2f, 825f, subPaint)

        // Bottom frosted summary glass strip
        val stripRect = RectF(108f, 920f, width - 108f, 1100f)
        val stripPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(40, 255, 255, 255)
        }
        canvas.drawRoundRect(stripRect, 40f, 40f, stripPaint)

        val rainChance = snapshot.hourly.take(6).maxOfOrNull { it.precipitationProbability } ?: 0
        val humidity = snapshot.current.humidityPercent
        val wind = "${snapshot.current.windSpeedKmh.toInt()} km/h"

        val metrics = listOf(
            "Chuva" to "$rainChance%",
            "Umidade" to "$humidity%",
            "Vento" to wind
        )
        val colWidth = stripRect.width() / 3f
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(170, 224, 234, 246)
            textSize = 28f
            textAlign = Paint.Align.CENTER
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 44f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        metrics.forEachIndexed { index, (label, value) ->
            val cx = stripRect.left + colWidth * (index + 0.5f)
            canvas.drawText(label, cx, 990f, labelPaint)
            canvas.drawText(value, cx, 1052f, valuePaint)
        }

        // Subtle footer wordmark
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(180, 255, 255, 255)
            textSize = 36f
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.28f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("ATMOS", width / 2f, 1215f, brandPaint)

        return bitmap
    }
}
