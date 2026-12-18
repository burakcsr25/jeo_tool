package com.geofield.studio.geology_engine

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToLong

/**
 * WGS84 (Ondalık / DMS) ve UTM (Tam / 3 Haneli Pafta Grid) biçimlendirme yardımcıları.
 */
object CoordinateFormatters {

    /**
     * Ondalık dereceyi Derece-Dakika-Saniye (DMS) formatına çevirir.
     * Örnek: 39.92077, isLatitude=true -> "39° 55' 14.77\" N"
     */
    fun toDms(decimalDeg: Double, isLatitude: Boolean): String {
        val hemisphere = when {
            isLatitude && decimalDeg >= 0 -> "N"
            isLatitude -> "S"
            decimalDeg >= 0 -> "E"
            else -> "W"
        }
        val absVal = abs(decimalDeg)
        val degrees = floor(absVal).toInt()
        val minutesFull = (absVal - degrees) * 60.0
        val minutes = floor(minutesFull).toInt()
        val seconds = (minutesFull - minutes) * 60.0
        return "%d° %02d' %05.2f\" %s".format(java.util.Locale.US, degrees, minutes, seconds, hemisphere)
    }

    /** Dar telefon ekranları için kompakt DMS formatı: "38°47'23\"N" */
    fun toCompactDms(decimalDeg: Double, isLatitude: Boolean): String {
        val hemisphere = when {
            isLatitude && decimalDeg >= 0 -> "N"
            isLatitude -> "S"
            decimalDeg >= 0 -> "E"
            else -> "W"
        }
        val absVal = abs(decimalDeg)
        val degrees = floor(absVal).toInt()
        val minutesFull = (absVal - degrees) * 60.0
        val minutes = floor(minutesFull).toInt()
        val seconds = ((minutesFull - minutes) * 60.0).roundToLong().coerceAtMost(59L)
        return "%d°%02d'%02d\"%s".format(java.util.Locale.US, degrees, minutes, seconds, hemisphere)
    }

    /**
     * Türkiye 1/25.000 topoğrafik pafta grid okuma formatı.
     * Örnek: Easting=453500.0 -> "53 500", Northing=4302700.0 -> "02 700"
     */
    fun formatShortGrid(easting: Double, northing: Double): Pair<String, String> {
        fun formatAxis(value: Double): String {
            val mod100Km = ((value.roundToLong() % 100_000L) + 100_000L) % 100_000L
            val kmPart = mod100Km / 1000L
            val meterPart = mod100Km % 1000L
            return "%02d %03d".format(java.util.Locale.US, kmPart, meterPart)
        }
        return formatAxis(easting) to formatAxis(northing)
    }
}
