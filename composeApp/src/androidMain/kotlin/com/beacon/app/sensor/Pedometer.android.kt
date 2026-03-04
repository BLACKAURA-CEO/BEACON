package com.beacon.app.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.startup.Initializer

// Context provider hack for KMP without DI
object AppContext {
    lateinit var context: Context
    
    fun init(ctx: Context) {
        context = ctx.applicationContext
    }
}

class PedometerContextInitializer : Initializer<Context> {
    override fun create(context: Context): Context {
        AppContext.init(context)
        return context
    }
    override fun dependencies(): List<Class<out Initializer<*>>> = emptyList()
}

actual class Pedometer actual constructor() : SensorEventListener {
    private val sensorManager = AppContext.context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val stepSensor = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
    private var onStepCallback: ((Int) -> Unit)? = null

    actual fun start(onStep: (Int) -> Unit) {
        onStepCallback = onStep
        if (stepSensor != null) {
            sensorManager.registerListener(this, stepSensor, SensorManager.SENSOR_DELAY_UI)
        } else {
            println("No STEP_COUNTER sensor found!")
            // Mocking for Emulator if no physical sensor
            // In a real app we might handle this differently
        }
    }

    actual fun stop() {
        sensorManager.unregisterListener(this)
        onStepCallback = null
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type == Sensor.TYPE_STEP_COUNTER) {
            val steps = event.values[0].toInt()
            onStepCallback?.invoke(steps)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // No-op
    }
}
