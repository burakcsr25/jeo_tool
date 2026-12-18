package com.geofield.studio.geology_engine

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GeologyMathEngineTest {

    @Test
    fun `calculateUtmZone returns correct Turkey zones 35 to 38`() {
        assertEquals(35, GeologyMathEngine.calculateUtmZone(27.14)) // İzmir
        assertEquals(36, GeologyMathEngine.calculateUtmZone(32.85)) // Ankara
        assertEquals(37, GeologyMathEngine.calculateUtmZone(38.35)) // Malatya
        assertEquals(38, GeologyMathEngine.calculateUtmZone(43.38)) // Van
    }

    @Test
    fun `wgs84ToUtm and utmToWgs84 round-trip accurately for ED50 and WGS84`() {
        val lat = 39.92077
        val lon = 32.85411

        val utmEd50 = GeologyMathEngine.wgs84ToUtm(lat, lon, DatumType.ED50, elevation = 890.0)
        assertEquals(36, utmEd50.zone)
        val (roundLat, roundLon) = GeologyMathEngine.utmToWgs84(utmEd50)
        assertEquals(lat, roundLat, 1e-4)
        assertEquals(lon, roundLon, 1e-4)

        val utmWgs84 = GeologyMathEngine.wgs84ToUtm(lat, lon, DatumType.WGS84)
        // ED50 ve WGS84 arasında Türkiye'de ~100-200m sistematik kayma beklenir
        assertTrue(kotlin.math.abs(utmEd50.northing - utmWgs84.northing) > 50.0)
    }

    @Test
    fun `formatShortGrid produces 3-digit 1_25000 topographic sheet coordinates`() {
        val (shortE, shortN) = CoordinateFormatters.formatShortGrid(453500.0, 4302700.0)
        assertEquals("53 500", shortE)
        assertEquals("02 700", shortN)
    }

    @Test
    fun `solveThreePointProblem computes 45 deg east-dipping north-striking plane`() {
        // Kuzeye doğru (000°) doğrultulu, Doğu'ya (090°) 45° eğimli düzlem:
        // P1(0, 0, 100), P2(0, 100, 100), P3(100, 0, 0)
        val p1 = UtmPoint(easting = 500000.0, northing = 4400000.0, elevation = 100.0, zone = 36, datum = DatumType.ED50)
        val p2 = UtmPoint(easting = 500000.0, northing = 4400100.0, elevation = 100.0, zone = 36, datum = DatumType.ED50)
        val p3 = UtmPoint(easting = 500100.0, northing = 4400000.0, elevation = 0.0, zone = 36, datum = DatumType.ED50)

        val result = GeologyMathEngine.solveThreePointProblem(p1, p2, p3)
        assertEquals(45.0, result.dipDeg, 0.01)
        assertEquals(90.0, result.dipDirectionDeg, 0.01)
        assertEquals(0.0, result.strikeRhrDeg, 0.01)
    }

    @Test
    fun `solveThreePointProblem throws on collinear points`() {
        val p1 = UtmPoint(500000.0, 4400000.0, 100.0, 36, DatumType.ED50)
        val p2 = UtmPoint(500100.0, 4400000.0, 100.0, 36, DatumType.ED50)
        val p3 = UtmPoint(500200.0, 4400000.0, 100.0, 36, DatumType.ED50)

        assertThrows(IllegalArgumentException::class.java) {
            GeologyMathEngine.solveThreePointProblem(p1, p2, p3)
        }
    }

    @Test
    fun `calculateApparentDip handles perpendicular, parallel, and oblique sections`() {
        // Gerçek eğim 45°, RHR Doğrultu 000° -> Eğim yönü 090° (Doğu)
        // Kesit 090° yönündeyse görünür eğim = gerçek eğim (45°)
        val full = GeologyMathEngine.calculateApparentDip(45.0, 0.0, 90.0)
        assertEquals(45.0, full.apparentDipDeg, 0.01)
        assertTrue(full.dipsTowardEndB)

        // Kesit doğrultuya paralelse (000°) görünür eğim = 0°
        val zero = GeologyMathEngine.calculateApparentDip(45.0, 0.0, 0.0)
        assertEquals(0.0, zero.apparentDipDeg, 0.01)

        // Kesit Batı'ya (270°) gidiyorsa eğim A ucuna doğrudur (dipsTowardEndB = false)
        val opposite = GeologyMathEngine.calculateApparentDip(45.0, 0.0, 270.0)
        assertEquals(45.0, opposite.apparentDipDeg, 0.01)
        assertFalse(opposite.dipsTowardEndB)
    }
}
