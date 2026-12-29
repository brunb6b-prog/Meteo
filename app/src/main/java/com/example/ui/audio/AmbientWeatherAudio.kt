package com.example.ui.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.domain.model.WeatherCategory
import kotlin.math.sin
import kotlin.random.Random

/**
 * Zero-asset procedural ambient weather sound engine (0 KB added to APK).
 * Synthesizes gentle pink-noise rain or soft breathing wind breeze strictly
 * when the user enables audio and pauses automatically when leaving the app.
 */
class AmbientWeatherAudioPlayer {
    @Volatile
    private var running = false
    @Volatile
    private var currentMode: WeatherCategory = WeatherCategory.CLEAR
    private var workerThread: Thread? = null

    fun update(enabled: Boolean, category: WeatherCategory) {
        currentMode = category
        if (enabled && !running) {
            start()
        } else if (!enabled && running) {
            stop()
        }
    }

    private fun start() {
        running = true
        workerThread = Thread({
            val sampleRate = 22_050
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2048)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: run {
                running = false
                return@Thread
            }

            try {
                track.play()
                val buf = ShortArray(1024)
                val rng = Random(7)
                var b0 = 0.0
                var b1 = 0.0
                var b2 = 0.0
                var lp = 0.0
                var phase = 0.0

                while (running) {
                    val cat = currentMode
                    val isRain = cat in setOf(
                        WeatherCategory.DRIZZLE,
                        WeatherCategory.RAIN,
                        WeatherCategory.HEAVY_RAIN,
                        WeatherCategory.THUNDERSTORM
                    )
                    val rainIntensity = when (cat) {
                        WeatherCategory.DRIZZLE -> 0.14
                        WeatherCategory.RAIN -> 0.24
                        WeatherCategory.HEAVY_RAIN, WeatherCategory.THUNDERSTORM -> 0.34
                        else -> 0.0
                    }

                    for (i in buf.indices) {
                        val white = rng.nextDouble(-1.0, 1.0)
                        // Gentle pink noise filter
                        b0 = 0.997 * b0 + white * 0.029
                        b1 = 0.985 * b1 + white * 0.032
                        b2 = 0.950 * b2 + white * 0.048
                        val pink = (b0 + b1 + b2 + white * 0.06)

                        phase += 0.00018
                        val sample = if (isRain) {
                            val patter = 0.85 + 0.15 * sin(phase * 3.1)
                            lp += (pink - lp) * (if (cat == WeatherCategory.DRIZZLE) 0.22 else 0.36)
                            lp * rainIntensity * patter
                        } else {
                            // Soft wind swell breathing gently
                            val swell = 0.45 + 0.55 * (0.5 + 0.5 * sin(phase))
                            lp += (pink - lp) * 0.045
                            lp * 0.22 * swell
                        }
                        val pcm = (sample.coerceIn(-0.9, 0.9) * Short.MAX_VALUE).toInt()
                        buf[i] = pcm.toShort()
                    }
                    track.write(buf, 0, buf.size)
                }
            } catch (_: Throwable) {
                // Ignore transient audio focus or release races safely
            } finally {
                runCatching { track.stop() }
                runCatching { track.release() }
            }
        }, "AtmosAmbientAudio").apply {
            isDaemon = true
            start()
        }
    }

    fun stop() {
        running = false
        workerThread?.interrupt()
        workerThread = null
    }
}

@Composable
fun RememberAmbientWeatherAudio(
    enabled: Boolean,
    category: WeatherCategory
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val player = androidx.compose.runtime.remember { AmbientWeatherAudioPlayer() }

    DisposableEffect(enabled, category, lifecycleOwner) {
        if (enabled && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            player.update(true, category)
        } else {
            player.update(false, category)
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> player.update(enabled, category)
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> player.update(false, category)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            player.stop()
        }
    }
}
