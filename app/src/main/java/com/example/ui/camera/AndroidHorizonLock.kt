package com.example.ui.camera

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager

/**
 * Sensore dell'Horizon Lock.
 * Restituisce l'angolo (gradi) di cui il telefono e' ruotato NEL PIANO DELLO SCHERMO:
 * positivo = telefono ruotato in senso orario (visto da chi guarda lo schermo).
 * HorizonLockCameraEffect usa questo valore per contro-ruotare ogni fotogramma.
 *
 * Correzioni rispetto alla versione precedente:
 *  - formula dell'angolo: atan2(-R[6], R[7]) invece di atan2(-R[6], R[8]).
 *    R[8] vale ~0 quando il telefono e' in piedi (posizione normale di scatto) e
 *    l'angolo diventava instabile/sbagliato.
 *  - usa GAME_ROTATION_VECTOR (niente bussola, piu' stabile) con fallback.
 *  - sensore piu' veloce (GAME) e smoothing meno lento: prima c'era quasi 1 s di ritardo.
 */
class AndroidHorizonLock(
    private val context: Context,
    private val smoothingFactor: Float = 0.65f,
    val cropMargin: Float = 0.18f,
    private val onAngleUpdate: (smoothedAngle: Float, rawAngle: Float) -> Unit
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val rotationSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val gravitySensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private var smoothedAngle = 0f
    private var isRunning = false
    private var hasFirstSample = false
    private val rotationMatrix = FloatArray(9)

    fun start() {
        if (isRunning || sensorManager == null) return
        isRunning = true
        hasFirstSample = false
        smoothedAngle = 0f
        val sensorToUse = rotationSensor ?: gravitySensor
        if (sensorToUse != null) {
            sensorManager.registerListener(this, sensorToUse, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    fun stop() {
        if (!isRunning) return
        isRunning = false
        sensorManager?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null || !isRunning) return

        val rawAngle: Float = when (event.sensor.type) {
            Sensor.TYPE_GAME_ROTATION_VECTOR, Sensor.TYPE_ROTATION_VECTOR -> {
                try {
                    SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                    // Terza riga della matrice = dove punta "l'alto" del mondo nel sistema del telefono.
                    // Angolo nel piano dello schermo = atan2(-x, y).
                    val upX = rotationMatrix[6]
                    val upY = rotationMatrix[7]
                    Math.toDegrees(kotlin.math.atan2(-upX.toDouble(), upY.toDouble())).toFloat()
                } catch (e: Exception) {
                    0f
                }
            }
            else -> { // GRAVITY / ACCELEROMETER
                val ax = event.values[0]
                val ay = event.values[1]
                Math.toDegrees(kotlin.math.atan2(-ax.toDouble(), ay.toDouble())).toFloat()
            }
        }

        // Primo campione: parti direttamente dall'angolo reale, niente "scivolata" iniziale
        if (!hasFirstSample) {
            hasFirstSample = true
            smoothedAngle = rawAngle
            onAngleUpdate(smoothedAngle, rawAngle)
            return
        }

        // Differenza con gestione del salto +-180
        var diff = rawAngle - smoothedAngle
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f

        // Zona morta piccolissima solo contro il tremolio del sensore
        if (kotlin.math.abs(diff) < 0.05f) return

        val alpha = (1f - smoothingFactor).coerceIn(0.1f, 0.7f)
        smoothedAngle += diff * alpha
        if (smoothedAngle > 180f) smoothedAngle -= 360f
        if (smoothedAngle < -180f) smoothedAngle += 360f
        onAngleUpdate(smoothedAngle, rawAngle)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}
