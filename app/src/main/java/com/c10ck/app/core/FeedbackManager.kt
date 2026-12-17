package com.c10ck.app.core

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlin.math.abs
import kotlin.math.sqrt

class HapticHelper(context: Context) {
    private val vibrator: Vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.getSystemService(VibratorManager::class.java).defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    }

    fun tick() {
        if (!vibrator.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
        } else {
            vibrator.vibrate(VibrationEffect.createOneShot(14L, 75))
        }
    }

    fun click() {
        if (!vibrator.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
        } else {
            vibrator.vibrate(VibrationEffect.createOneShot(22L, 120))
        }
    }
}

class DeviceSensorController(
    context: Context,
    private val onShakeStateChanged: (Boolean) -> Unit,
    private val onTiltChanged: (yawNorm: Float, pitchNorm: Float) -> Unit
) : SensorEventListener {

    companion object {
        private const val START_SHAKE_THRESHOLD_G = 0.72f
        private const val KEEP_SHAKE_THRESHOLD_G = 0.32f
        private const val SHAKE_RELEASE_MS = 350L
        private const val TILT_FULL_SCALE_SIN = 0.40f
    }

    private val sensorManager = context.getSystemService(SensorManager::class.java)
    private val accelerometer: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val rotationSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

    private var isShaking = false
    private var lastShakeMotionAtMillis = 0L

    private val currRotMatrix = FloatArray(9)
    private val baseRotMatrix = FloatArray(9)
    private var hasBaseRotation = false
    private var smoothedYaw = 0f
    private var smoothedPitch = 0f

    fun start() {
        hasBaseRotation = false
        accelerometer?.let {
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
        rotationSensor?.let {
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    fun stop() {
        sensorManager?.unregisterListener(this)
        hasBaseRotation = false
        if (isShaking) {
            isShaking = false
            onShakeStateChanged(false)
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> handleAccelerometer(event.values)
            Sensor.TYPE_GAME_ROTATION_VECTOR,
            Sensor.TYPE_ROTATION_VECTOR -> handleRotationVector(event.values)
        }
    }

    private fun handleAccelerometer(values: FloatArray) {
        val ax = values[0]
        val ay = values[1]
        val az = values[2]

        val gForce = sqrt(ax * ax + ay * ay + az * az) / SensorManager.GRAVITY_EARTH
        val shakeIntensity = abs(gForce - 1f)
        val now = SystemClock.elapsedRealtime()

        if (!isShaking) {
            if (shakeIntensity > START_SHAKE_THRESHOLD_G) {
                isShaking = true
                lastShakeMotionAtMillis = now
                onShakeStateChanged(true)
            }
        } else {
            if (shakeIntensity > KEEP_SHAKE_THRESHOLD_G) {
                lastShakeMotionAtMillis = now
            } else if (now - lastShakeMotionAtMillis > SHAKE_RELEASE_MS) {
                isShaking = false
                onShakeStateChanged(false)
            }
        }
    }

    private fun handleRotationVector(values: FloatArray) {
        SensorManager.getRotationMatrixFromVector(currRotMatrix, values)
        if (!hasBaseRotation) {
            currRotMatrix.copyInto(baseRotMatrix)
            hasBaseRotation = true
            return
        }

        // Project device +Z axis (screen normal) onto baseline screen +X (right) and +Y (up)
        val dotX = baseRotMatrix[0] * currRotMatrix[2] +
            baseRotMatrix[3] * currRotMatrix[5] +
            baseRotMatrix[6] * currRotMatrix[8]
        val dotY = baseRotMatrix[1] * currRotMatrix[2] +
            baseRotMatrix[4] * currRotMatrix[5] +
            baseRotMatrix[7] * currRotMatrix[8]

        val targetYaw = (dotX / TILT_FULL_SCALE_SIN).coerceIn(-1f, 1f)
        val targetPitch = (dotY / TILT_FULL_SCALE_SIN).coerceIn(-1f, 1f)

        smoothedYaw += (targetYaw - smoothedYaw) * 0.18f
        smoothedPitch += (targetPitch - smoothedPitch) * 0.18f
        onTiltChanged(smoothedYaw, smoothedPitch)

        // Gently recenter baseline toward current comfortable holding angle
        for (i in 0 until 9) {
            baseRotMatrix[i] += (currRotMatrix[i] - baseRotMatrix[i]) * 0.008f
        }
        reorthonormalize3x3(baseRotMatrix)
    }

    private fun reorthonormalize3x3(m: FloatArray) {
        // Normalize column 0 (X)
        val xLen = sqrt(m[0] * m[0] + m[3] * m[3] + m[6] * m[6]).coerceAtLeast(1e-6f)
        m[0] /= xLen; m[3] /= xLen; m[6] /= xLen

        // Make column 1 (Y) orthogonal to X and normalize
        val dotXY = m[0] * m[1] + m[3] * m[4] + m[6] * m[7]
        m[1] -= m[0] * dotXY; m[4] -= m[3] * dotXY; m[7] -= m[6] * dotXY
        val yLen = sqrt(m[1] * m[1] + m[4] * m[4] + m[7] * m[7]).coerceAtLeast(1e-6f)
        m[1] /= yLen; m[4] /= yLen; m[7] /= yLen

        // Column 2 (Z) = X cross Y
        m[2] = m[3] * m[7] - m[6] * m[4]
        m[5] = m[6] * m[1] - m[0] * m[7]
        m[8] = m[0] * m[4] - m[3] * m[1]
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
