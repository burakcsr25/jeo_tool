package com.geofield.studio.data.elevation

import android.content.Context
import com.geofield.studio.domain.model.CrossSectionProfile
import com.geofield.studio.domain.model.ElevationSample
import com.geofield.studio.domain.model.LatLonAlt
import dagger.hilt.android.qualifiers.ApplicationContext
import org.json.JSONObject
import java.io.File
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Sayısal yükseklik modeli (DEM) okuyucu:
 * 1) Önce cihazdaki çevrimdışı SRTM (.hgt) dosyalarını okur.
 * 2) Çevrimdışı .hgt yoksa internet üzerinden Open-Meteo Elevation API ile gerçek kotları çeker.
 */
@Singleton
class SrtmHgtReader @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val demDir: File
        get() = File(context.filesDir, "dem").apply { mkdirs() }

    fun getDemDirectoryPath(): String = demDir.absolutePath

    fun sampleElevationMeters(lat: Double, lon: Double): Pair<Double, Boolean> {
        val latFloor = floor(lat).toInt()
        val lonFloor = floor(lon).toInt()
        val ns = if (latFloor >= 0) "N" else "S"
        val ew = if (lonFloor >= 0) "E" else "W"
        val fileName = "%s%02d%s%03d.hgt".format(
            Locale.US,
            ns, kotlin.math.abs(latFloor),
            ew, kotlin.math.abs(lonFloor)
        )
        val file = File(demDir, fileName)
        if (!file.exists()) {
            return 0.0 to false
        }

        val gridSize = when (file.length()) {
            3601L * 3601L * 2L -> 3601
            1201L * 1201L * 2L -> 1201
            else -> return 0.0 to false
        }

        val latFrac = lat - latFloor
        val lonFrac = lon - lonFloor
        val rowFloat = (1.0 - latFrac) * (gridSize - 1)
        val colFloat = lonFrac * (gridSize - 1)

        val r0 = floor(rowFloat).toInt().coerceIn(0, gridSize - 2)
        val c0 = floor(colFloat).toInt().coerceIn(0, gridSize - 2)
        val dr = rowFloat - r0
        val dc = colFloat - c0

        return try {
            RandomAccessFile(file, "r").use { raf ->
                val h00 = readShortAt(raf, gridSize, r0, c0)
                val h01 = readShortAt(raf, gridSize, r0, c0 + 1)
                val h10 = readShortAt(raf, gridSize, r0 + 1, c0)
                val h11 = readShortAt(raf, gridSize, r0 + 1, c0 + 1)
                val h = h00 * (1 - dr) * (1 - dc) +
                    h01 * (1 - dr) * dc +
                    h10 * dr * (1 - dc) +
                    h11 * dr * dc
                h to true
            }
        } catch (_: Exception) {
            0.0 to false
        }
    }

    private fun readShortAt(raf: RandomAccessFile, gridSize: Int, row: Int, col: Int): Double {
        val index = (row.toLong() * gridSize + col) * 2L
        raf.seek(index)
        val b1 = raf.readUnsignedByte()
        val b2 = raf.readUnsignedByte()
        val value = ((b1 shl 8) or b2).toShort().toInt()
        return if (value == -32768) 0.0 else value.toDouble()
    }

    fun buildCrossSection(
        start: LatLonAlt,
        end: LatLonAlt,
        sampleCount: Int = 45
    ): CrossSectionProfile {
        val totalDistance = haversineMeters(start.lat, start.lon, end.lat, end.lon)
        val trendDeg = calculateBearingDeg(start.lat, start.lon, end.lat, end.lon)
        var anyOfflineDem = false

        var samples = (0..sampleCount).map { i ->
            val t = i.toDouble() / sampleCount
            val lat = start.lat + t * (end.lat - start.lat)
            val lon = start.lon + t * (end.lon - start.lon)
            val (elev, fromDem) = sampleElevationMeters(lat, lon)
            if (fromDem) anyOfflineDem = true
            ElevationSample(
                distanceMeters = totalDistance * t,
                elevationMeters = elev,
                lat = lat,
                lon = lon,
                isFromOfflineDem = fromDem
            )
        }

        var sourceLabel = "Çevrimdışı SRTM (.hgt)"

        if (!anyOfflineDem) {
            val onlineElevations = fetchOnlineElevations(samples.map { it.lat to it.lon })
            if (onlineElevations != null && onlineElevations.size == samples.size) {
                samples = samples.mapIndexed { idx, s ->
                    s.copy(elevationMeters = onlineElevations[idx])
                }
                sourceLabel = "Çevrimiçi DEM (Open-Meteo)"
            } else {
                sourceLabel = "Kot verisi alınamadı (İnternet veya .hgt gerekli)"
            }
        }

        val minElev = samples.minOfOrNull { it.elevationMeters } ?: 0.0
        val maxElev = samples.maxOfOrNull { it.elevationMeters } ?: 100.0

        return CrossSectionProfile(
            totalLengthMeters = totalDistance,
            sectionTrendDeg = trendDeg,
            minElevationMeters = minElev,
            maxElevationMeters = maxElev,
            samples = samples,
            hasOfflineDemData = anyOfflineDem || sourceLabel.startsWith("Çevrimiçi"),
            elevationSourceLabel = sourceLabel
        )
    }

    private fun fetchOnlineElevations(coords: List<Pair<Double, Double>>): List<Double>? {
        return try {
            val lats = coords.joinToString(",") { String.format(Locale.US, "%.5f", it.first) }
            val lons = coords.joinToString(",") { String.format(Locale.US, "%.5f", it.second) }
            val urlStr = "https://api.open-meteo.com/v1/elevation?latitude=$lats&longitude=$lons"
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("User-Agent", "GeoFieldStudio/1.0 (Android)")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val arr = JSONObject(body).optJSONArray("elevation") ?: return null
            (0 until arr.length()).map { arr.optDouble(it, 0.0) }
        } catch (_: Exception) {
            null
        }
    }

    private fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        return 2 * r * atan2(sqrt(a), sqrt(1 - a))
    }

    private fun calculateBearingDeg(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val dLon = Math.toRadians(lon2 - lon1)
        val y = sin(dLon) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLon)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }
}
