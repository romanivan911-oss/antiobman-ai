package com.sovetchik.platform

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import java.util.Calendar
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import kotlin.math.sqrt

class SeniorGuardEngine(
    private val context: Context,
    private val onTriggerCountdown: (reason: String) -> Unit
) : SensorEventListener {

    private val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val accel = sm.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
        ?: sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val scheduler = Executors.newSingleThreadScheduledExecutor()
    private var inactivityTask: ScheduledFuture<*>? = null

    @Volatile private var freeFallAt = 0L
    @Volatile private var impactAt = 0L
    @Volatile private var lastMotionAt = System.currentTimeMillis()
    @Volatile private var running = false

    fun start() {
        if (running) return
        running = true
        lastMotionAt = System.currentTimeMillis()
        accel?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        inactivityTask = scheduler.scheduleWithFixedDelay({
            checkInactivity()
        }, 5, 5, TimeUnit.MINUTES)
    }

    fun stop() {
        running = false
        sm.unregisterListener(this)
        inactivityTask?.cancel(false)
        inactivityTask = null
    }

    fun recordUserActivity() {
        lastMotionAt = System.currentTimeMillis()
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (!running) return
        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]
        val rawMag = sqrt(x * x + y * y + z * z)
        val linMag = if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) kotlin.math.abs(rawMag - 9.81f) else rawMag
        val now = System.currentTimeMillis()

        // Фиксируем любую заметную активность в руке/кармане
        if (linMag > 1.8f) {
            lastMotionAt = now
        }

        // Фаза 1: Невесомость / падение (только для raw ACCELEROMETER < 2.2 м/с2)
        if (event.sensor.type == Sensor.TYPE_ACCELEROMETER && rawMag < 2.2f) {
            freeFallAt = now
        }

        // Фаза 2: Резкий удар > 32 м/с2 (~3.2g)
        if (linMag > 32.0f && (freeFallAt > 0L && now - freeFallAt < 1200L || linMag > 38.0f)) {
            impactAt = now
            freeFallAt = 0L
        }

        // Фаза 3: Неподвижность 5 секунд после удара
        if (impactAt > 0L) {
            if (linMag > 3.5f && now - impactAt > 1200L) {
                impactAt = 0L // Человек встал и двигается
            } else if (now - impactAt >= 5000L) {
                impactAt = 0L
                onTriggerCountdown("Обнаружено падение и неподвижность")
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun checkInactivity() {
        if (!running) return
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        if (hour !in 8..20) return // Проверяем только днём 08:00 - 21:00
        val idleMs = System.currentTimeMillis() - lastMotionAt
        if (idleMs >= 4L * 60L * 60L * 1000L) {
            lastMotionAt = System.currentTimeMillis()
            onTriggerCountdown("Датчик жизни: нет движения более 4 часов")
        }
    }
}
