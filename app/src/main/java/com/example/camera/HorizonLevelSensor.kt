package com.example.camera

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

data class HorizonState(
    val rollDegrees: Float = 0f,
    val pitchDegrees: Float = 0f,
    val isLevel: Boolean = true,
    val hasSensor: Boolean = false
)

/**
 * Hardware accelerometer spirit level with DisplayManager rotation remapping
 * (compliant across API 24-37+).
 */
class HorizonLevelSensor(private val context: Context) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val displayManager = context.getSystemService(DisplayManager::class.java)
    private val accelerometer: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val _state = MutableStateFlow(HorizonState(hasSensor = accelerometer != null))
    val state: StateFlow<HorizonState> = _state.asStateFlow()

    private var smoothedRoll = 0f
    private var smoothedPitch = 0f
    private var lastEmitTimeMs = 0L
    private var lastEmittedRoll = 0f
    private var lastEmittedLevel = true

    fun start() {
        val sensor = accelerometer ?: return
        sensorManager?.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL)
    }

    fun stop() {
        sensorManager?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type != Sensor.TYPE_ACCELEROMETER) return
        val now = System.currentTimeMillis()
        if (now - lastEmitTimeMs < 110L) return

        val rawX = event.values[0]
        val rawY = event.values[1]
        val rawZ = event.values[2]

        val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
        val (ax, ay) = when (rotation) {
            Surface.ROTATION_90 -> Pair(-rawY, rawX)
            Surface.ROTATION_180 -> Pair(-rawX, -rawY)
            Surface.ROTATION_270 -> Pair(rawY, -rawX)
            else -> Pair(rawX, rawY)
        }

        val norm = sqrt(ax * ax + ay * ay + rawZ * rawZ).coerceAtLeast(0.01f)
        val roll = Math.toDegrees(atan2(ax.toDouble(), ay.toDouble())).toFloat()
        val pitch = Math.toDegrees(atan2(rawZ.toDouble(), norm.toDouble())).toFloat()

        // Smooth low-pass filter for jitter-free level line
        smoothedRoll += 0.25f * (roll - smoothedRoll)
        smoothedPitch += 0.25f * (pitch - smoothedPitch)

        val displayRoll = if (abs(smoothedRoll) > 90f) {
            if (smoothedRoll > 0) smoothedRoll - 180f else smoothedRoll + 180f
        } else {
            smoothedRoll
        }

        val isLevelNow = abs(displayRoll) <= 1.2f
        if (abs(displayRoll - lastEmittedRoll) < 0.6f && isLevelNow == lastEmittedLevel) {
            return
        }

        lastEmitTimeMs = now
        lastEmittedRoll = displayRoll
        lastEmittedLevel = isLevelNow
        _state.value = HorizonState(
            rollDegrees = displayRoll,
            pitchDegrees = smoothedPitch,
            isLevel = isLevelNow,
            hasSensor = true
        )
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
