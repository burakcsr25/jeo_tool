package com.geofield.studio.sensors

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.sqrt

enum class SensorAccuracyLevel {
    UNRELIABLE,
    LOW,
    MEDIUM,
    HIGH
}

data class CompassClinometerReading(
    val strikeRhrDeg: Double = 0.0,
    val dipDeg: Double = 0.0,
    val dipDirectionDeg: Double = 90.0,
    val declinationDeg: Double = 5.5,
    val accuracy: SensorAccuracyLevel = SensorAccuracyLevel.MEDIUM,
    val isStable: Boolean = false
)

/**
 * Telefonun arka yüzünü kaya tabakasına yaslayarak düzlem normalinden
 * Gerçek Eğim (Dip), Eğim Yönü (Dip Direction) ve RHR Doğrultu hesaplar.
 */
@Singleton
class CompassClinometerManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    fun calculateMagneticDeclination(latDeg: Double, lonDeg: Double, altMeters: Float = 0f): Double {
        return try {
            val field = GeomagneticField(
                latDeg.toFloat(),
                lonDeg.toFloat(),
                altMeters,
                System.currentTimeMillis()
            )
            field.declination.toDouble()
        } catch (_: Exception) {
            5.5 // Türkiye ortalama sapma değeri
        }
    }

    fun observeReadings(declinationProvider: () -> Double): Flow<CompassClinometerReading> = callbackFlow {
        val rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magSensor = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        val rotationMatrix = FloatArray(9)
        val accelData = FloatArray(3)
        val magData = FloatArray(3)
        var hasAccel = false
        var hasMag = false
        var currentAccuracy = SensorAccuracyLevel.MEDIUM

        // Alçak geçiren filtre (Low-pass smoothing) için durum değişkenleri
        var smoothNx = 0.0
        var smoothNy = 0.0
        var smoothNz = 1.0
        var lastDip = 0.0
        var lastDir = 0.0
        val alpha = 0.18

        fun emitFromRotationMatrix(r: FloatArray) {
            // Telefon arka yüzünün (ekran +Z, arka yüz -Z) dünya koordinatlarındaki normali:
            // r[2], r[5], r[8] -> Doğu (X), Kuzey (Y), Yukarı (Z) bileşenleri
            var nx = r[2].toDouble()
            var ny = r[5].toDouble()
            var nz = r[8].toDouble()

            // Normali daima yukarı (+Z) bakacak şekilde hizala (tabaka üst yüzey normali)
            if (nz < 0.0) {
                nx = -nx
                ny = -ny
                nz = -nz
            }

            smoothNx += alpha * (nx - smoothNx)
            smoothNy += alpha * (ny - smoothNy)
            smoothNz += alpha * (nz - smoothNz)

            val mag = sqrt(smoothNx * smoothNx + smoothNy * smoothNy + smoothNz * smoothNz)
                .coerceAtLeast(1e-6)

            val dipRad = acos((smoothNz / mag).coerceIn(-1.0, 1.0))
            val dipDeg = Math.toDegrees(dipRad)

            val declination = declinationProvider()
            val rawMagAzimuth = Math.toDegrees(atan2(smoothNx, smoothNy))
            val trueDipDir = if (dipDeg < 1.0) {
                0.0
            } else {
                (rawMagAzimuth + declination + 360.0) % 360.0
            }
            val strikeRhr = (trueDipDir - 90.0 + 360.0) % 360.0

            val dipDelta = kotlin.math.abs(dipDeg - lastDip)
            val dirDelta = kotlin.math.abs(trueDipDir - lastDir)
            val isStable = dipDelta < 0.6 && (dipDeg < 2.0 || dirDelta < 1.5)
            lastDip = dipDeg
            lastDir = trueDipDir

            trySend(
                CompassClinometerReading(
                    strikeRhrDeg = strikeRhr,
                    dipDeg = dipDeg,
                    dipDirectionDeg = trueDipDir,
                    declinationDeg = declination,
                    accuracy = currentAccuracy,
                    isStable = isStable
                )
            )
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                        emitFromRotationMatrix(rotationMatrix)
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        System.arraycopy(event.values, 0, accelData, 0, 3)
                        hasAccel = true
                        if (rotationSensor == null && hasMag &&
                            SensorManager.getRotationMatrix(rotationMatrix, null, accelData, magData)
                        ) {
                            emitFromRotationMatrix(rotationMatrix)
                        }
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        System.arraycopy(event.values, 0, magData, 0, 3)
                        hasMag = true
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {
                if (sensor.type == Sensor.TYPE_MAGNETIC_FIELD || sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
                    currentAccuracy = when (accuracy) {
                        SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> SensorAccuracyLevel.HIGH
                        SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> SensorAccuracyLevel.MEDIUM
                        SensorManager.SENSOR_STATUS_ACCURACY_LOW -> SensorAccuracyLevel.LOW
                        else -> SensorAccuracyLevel.UNRELIABLE
                    }
                }
            }
        }

        if (rotationSensor != null) {
            sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
        } else {
            accelSensor?.let { sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
            magSensor?.let { sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        }

        awaitClose {
            sensorManager.unregisterListener(listener)
        }
    }

    /**
     * Harita üzerindeki kullanıcı konum okunu döndürmek için telefonun
     * baktığı yatay pusula yönünü (0°=Kuzey, 90°=Doğu) akıtır.
     */
    fun observeAzimuthDegrees(declinationProvider: () -> Double): Flow<Float> = callbackFlow {
        val rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val rotationMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        var smoothSin = 0.0
        var smoothCos = 1.0
        val alpha = 0.2

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.sensor.type != Sensor.TYPE_ROTATION_VECTOR) return
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                SensorManager.getOrientation(rotationMatrix, orientation)
                val azimuthRad = orientation[0].toDouble() + Math.toRadians(declinationProvider())
                smoothSin += alpha * (kotlin.math.sin(azimuthRad) - smoothSin)
                smoothCos += alpha * (kotlin.math.cos(azimuthRad) - smoothCos)
                val deg = ((Math.toDegrees(atan2(smoothSin, smoothCos)) + 360.0) % 360.0).toFloat()
                trySend(deg)
            }

            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
        }

        if (rotationSensor != null) {
            sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
        }
        awaitClose {
            sensorManager.unregisterListener(listener)
        }
    }
}
