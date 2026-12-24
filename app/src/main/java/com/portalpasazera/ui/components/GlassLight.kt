package com.portalpasazera.ui.components

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.sqrt

/** One gravity listener per activity, shared by all glass surfaces. */
object GlassLight : SensorEventListener {
    var direction by mutableStateOf(-0.45f to -0.89f)
        private set
    private var manager: SensorManager? = null
    fun start(service: SensorManager) {
        manager = service
        service.getDefaultSensor(Sensor.TYPE_GRAVITY)?.let {
            service.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
    }
    fun stop() {
        manager?.unregisterListener(this)
        manager = null
    }
    override fun onSensorChanged(event: SensorEvent) {
        val x = -0.45f + event.values[0] * 0.045f
        val y = -0.89f - event.values[1] * 0.035f
        val length = sqrt(x*x + y*y).coerceAtLeast(0.01f)
        direction = x / length to y / length
    }
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
