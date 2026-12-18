package com.geofield.studio.geology_engine

import kotlin.math.roundToInt

/**
 * Sağ El Kuralı (RHR) doğrultu ve eğim açılarını Türkiye Yapısal Jeoloji
 * standardına (örn: "K20B/40KD") ve detaylı bileşenlere dönüştürür.
 */
data class TurkishAttitudeDisplay(
    val compactNotation: String,      // Örn: "K20B/40KD"
    val strikeQuadrant: String,       // Örn: "K20B"
    val dipWithOctant: String,        // Örn: "40KD"
    val strikeRhrDeg: Double,         // Örn: 340.0
    val dipDeg: Double,               // Örn: 40.0
    val dipDirectionDeg: Double       // Örn: 70.0
)

object TurkishAttitudeFormatter {

    fun format(strikeRhrDeg: Double, dipDeg: Double): TurkishAttitudeDisplay {
        val normStrike = ((strikeRhrDeg % 360.0) + 360.0) % 360.0
        val clampedDip = dipDeg.coerceIn(0.0, 90.0)
        val dipDirDeg = (normStrike + 90.0) % 360.0

        val strikeQuad = formatStrikeQuadrant(normStrike)
        val dipInt = clampedDip.roundToInt()

        val (dipWithOctant, compact) = when {
            dipInt <= 1 -> "YATAY" to "Yatay (0°)"
            dipInt >= 89 -> "90° (Düşey)" to "$strikeQuad/90°"
            else -> {
                val octant = toTurkishOctant(dipDirDeg)
                "$dipInt$octant" to "$strikeQuad/$dipInt$octant"
            }
        }

        return TurkishAttitudeDisplay(
            compactNotation = compact,
            strikeQuadrant = strikeQuad,
            dipWithOctant = dipWithOctant,
            strikeRhrDeg = normStrike,
            dipDeg = clampedDip,
            dipDirectionDeg = dipDirDeg
        )
    }

    private fun formatStrikeQuadrant(strikeDeg: Double): String {
        // Doğrultu çift yönlüdür; Kuzey (K) referanslı 0..90 dar açıya indirgenir
        val angleFromNorth = when {
            strikeDeg < 90.0 -> strikeDeg to "D"
            strikeDeg < 180.0 -> (180.0 - strikeDeg) to "B"
            strikeDeg < 270.0 -> (strikeDeg - 180.0) to "D"
            else -> (360.0 - strikeDeg) to "B"
        }
        val rounded = angleFromNorth.first.roundToInt()
        return when (rounded) {
            0 -> "K-G"
            90 -> "D-B"
            else -> "K${rounded}${angleFromNorth.second}"
        }
    }

    fun toTurkishOctant(azimuthDeg: Double): String {
        val a = ((azimuthDeg % 360.0) + 360.0) % 360.0
        return when {
            a < 22.5 || a >= 337.5 -> "K"
            a < 67.5 -> "KD"
            a < 112.5 -> "D"
            a < 157.5 -> "GD"
            a < 202.5 -> "G"
            a < 247.5 -> "GB"
            a < 292.5 -> "B"
            else -> "KB"
        }
    }
}
