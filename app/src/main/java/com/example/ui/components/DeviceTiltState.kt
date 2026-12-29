package com.example.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext

/**
 * Smooth, normalized device tilt vector (-1f..1f on X and Y axes) derived from
 * real device gravity/accelerometer sensors with DisplayManager rotation remapping.
 * Returns Offset.Zero when motion is reduced or hardware sensors are unavailable.
 */
@Composable
fun rememberDeviceTilt(enabled: Boolean): State<Offset> {
    val context = LocalContext.current
    val tiltState = remember { mutableStateOf(Offset.Zero) }

    DisposableEffect(enabled, context) {
        if (!enabled) {
            tiltState.value = Offset.Zero
            return@DisposableEffect onDispose {}
        }

        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        if (sensorManager == null || sensor == null) {
            tiltState.value = Offset.Zero
            return@DisposableEffect onDispose {}
        }

        val displayManager = context.getSystemService(DisplayManager::class.java)
        var smoothX = 0f
        var smoothY = 0f
        val alpha = 0.08f // Smooth cinematic damping

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation
                    ?: Surface.ROTATION_0
                val rawX: Float
                val rawY: Float
                when (rotation) {
                    Surface.ROTATION_90 -> {
                        rawX = -event.values[1]
                        rawY = event.values[0]
                    }
                    Surface.ROTATION_180 -> {
                        rawX = -event.values[0]
                        rawY = -event.values[1]
                    }
                    Surface.ROTATION_270 -> {
                        rawX = event.values[1]
                        rawY = -event.values[0]
                    }
                    else -> {
                        rawX = event.values[0]
                        rawY = event.values[1]
                    }
                }

                // Normalize gently around typical handheld portrait holding angle
                val targetX = (-rawX / 6.5f).coerceIn(-1f, 1f)
                val targetY = ((rawY - 5.5f) / 6.5f).coerceIn(-1f, 1f)

                smoothX += (targetX - smoothX) * alpha
                smoothY += (targetY - smoothY) * alpha
                tiltState.value = Offset(smoothX, smoothY)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        onDispose {
            sensorManager.unregisterListener(listener)
        }
    }

    return tiltState
}
