package com.example.ui.util

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import android.view.WindowManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

/**
 * Device heading in degrees clockwise from TRUE north.
 *
 * Android's rotation-vector / accelerometer+magnetometer azimuth is magnetic
 * north. GeomagneticField supplies the local magnetic declination needed to
 * convert it to true north, matching the geodetic Qibla bearing.
 */
class CompassSensorManager(context: Context) : SensorEventListener {
    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val rotationVectorSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val accelerometerSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val magnetometerSensor = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

    @Suppress("DEPRECATION")
    private val displayRotation: Int
        get() = (appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager)
            .defaultDisplay.rotation

    private val _azimuthFlow = MutableStateFlow(0f)
    val azimuthFlow: StateFlow<Float> = _azimuthFlow.asStateFlow()
    private val _isSensorAvailable = MutableStateFlow(false)
    val isSensorAvailable: StateFlow<Boolean> = _isSensorAvailable.asStateFlow()
    private val _accuracyFlow = MutableStateFlow(SensorManager.SENSOR_STATUS_UNRELIABLE)
    val accuracyFlow: StateFlow<Int> = _accuracyFlow.asStateFlow()

    private var manualOffsetDegrees = 0f
    private var magneticDeclinationDegrees = 0f
    private val rawRotationMatrix = FloatArray(9)
    private val displayRotationMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)
    private val lastAccelerometer = FloatArray(3)
    private val lastMagnetometer = FloatArray(3)
    private var lastAccelerometerSet = false
    private var lastMagnetometerSet = false
    private var currentAzimuth = 0f
    private var hasFirstHeading = false

    fun setCalibrationOffset(offset: Float) {
        if (offset.isFinite()) manualOffsetDegrees = offset.coerceIn(-180f, 180f)
    }

    fun setLocation(latitude: Double, longitude: Double) {
        if (!latitude.isFinite() || !longitude.isFinite() ||
            latitude !in -90.0..90.0 || longitude !in -180.0..180.0
        ) return
        magneticDeclinationDegrees = GeomagneticField(
            latitude.toFloat(), longitude.toFloat(), 0f, System.currentTimeMillis()
        ).declination
        hasFirstHeading = false
    }

    fun getCalibrationOffset(): Float = manualOffsetDegrees

    fun startListening() {
        stopListening()
        hasFirstHeading = false
        val rotationRegistered = rotationVectorSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        } ?: false
        if (rotationRegistered) {
            _isSensorAvailable.value = true
            return
        }
        val accRegistered = accelerometerSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        } ?: false
        val magRegistered = magnetometerSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        } ?: false
        _isSensorAvailable.value = accRegistered && magRegistered
        if (!accRegistered || !magRegistered) {
            sensorManager.unregisterListener(this)
        }
    }

    fun stopListening() {
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_ROTATION_VECTOR -> {
                SensorManager.getRotationMatrixFromVector(rawRotationMatrix, event.values)
                publishHeadingFromMatrix()
            }
            Sensor.TYPE_ACCELEROMETER -> {
                if (event.values.size >= 3) {
                    System.arraycopy(event.values, 0, lastAccelerometer, 0, 3)
                    lastAccelerometerSet = true
                    computeFallbackHeading()
                }
            }
            Sensor.TYPE_MAGNETIC_FIELD -> {
                if (event.values.size >= 3) {
                    System.arraycopy(event.values, 0, lastMagnetometer, 0, 3)
                    lastMagnetometerSet = true
                    computeFallbackHeading()
                }
            }
        }
    }

    private fun computeFallbackHeading() {
        if (lastAccelerometerSet && lastMagnetometerSet &&
            SensorManager.getRotationMatrix(rawRotationMatrix, null, lastAccelerometer, lastMagnetometer)
        ) publishHeadingFromMatrix()
    }

    private fun publishHeadingFromMatrix() {
        // Remap sensor coordinates for portrait/landscape display orientation.
        val (axisX, axisY) = when (displayRotation) {
            Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
            Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
            Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
            else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
        }
        if (!SensorManager.remapCoordinateSystem(rawRotationMatrix, axisX, axisY, displayRotationMatrix)) return
        SensorManager.getOrientation(displayRotationMatrix, orientationAngles)
        val magneticHeading = Math.toDegrees(orientationAngles[0].toDouble()).toFloat()
        val trueHeading = normalize(magneticHeading + magneticDeclinationDegrees + manualOffsetDegrees)
        updateSmoothAzimuth(trueHeading)
    }

    private fun updateSmoothAzimuth(target: Float) {
        if (!hasFirstHeading) {
            currentAzimuth = target
            hasFirstHeading = true
        } else {
            var difference = target - currentAzimuth
            while (difference < -180f) difference += 360f
            while (difference > 180f) difference -= 360f
            currentAzimuth = normalize(currentAzimuth + difference * 0.22f)
        }
        _azimuthFlow.value = currentAzimuth
    }

    private fun normalize(degrees: Float): Float = ((degrees % 360f) + 360f) % 360f

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        if (sensor?.type == Sensor.TYPE_MAGNETIC_FIELD || sensor?.type == Sensor.TYPE_ROTATION_VECTOR) {
            _accuracyFlow.value = accuracy
        }
    }
}
