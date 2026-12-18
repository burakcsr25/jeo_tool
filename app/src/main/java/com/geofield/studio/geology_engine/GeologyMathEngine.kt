package com.geofield.studio.geology_engine

import org.locationtech.proj4j.CRSFactory
import org.locationtech.proj4j.CoordinateTransformFactory
import org.locationtech.proj4j.ProjCoordinate
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sqrt
import kotlin.math.tan

data class UtmPoint(
    val easting: Double,
    val northing: Double,
    val elevation: Double = 0.0,
    val zone: Int,
    val datum: DatumType
)

data class ThreePointPlaneResult(
    val strikeRhrDeg: Double,
    val dipDeg: Double,
    val dipDirectionDeg: Double
)

data class ApparentDipResult(
    val apparentDipDeg: Double,
    val dipsTowardEndB: Boolean
)

/**
 * Çekirdek Jeoloji ve Jeodezi Matematik Motoru.
 * Saf Kotlin + Proj4j ile Android bağımlılığı olmadan JVM üzerinde çalışır.
 */
object GeologyMathEngine {

    private val crsFactory = CRSFactory()
    private val ctFactory = CoordinateTransformFactory()

    private val wgs84Crs = crsFactory.createFromParameters(
        "WGS84",
        "+proj=longlat +datum=WGS84 +no_defs"
    )

    private fun createUtmCrs(
        zone: Int,
        datum: DatumType,
        ed50Profile: Ed50TurkeyProfile = Ed50TurkeyProfile.TURKEY_STANDARD
    ) = when (datum) {
        DatumType.WGS84 -> crsFactory.createFromParameters(
            "WGS84_UTM_${zone}N",
            "+proj=utm +zone=$zone +datum=WGS84 +units=m +no_defs"
        )
        DatumType.ED50 -> crsFactory.createFromParameters(
            "ED50_UTM_${zone}N_${ed50Profile.name}",
            "+proj=utm +zone=$zone +ellps=intl +towgs84=${ed50Profile.towgs84Params} +units=m +no_defs"
        )
    }

    /** Boylamdan otomatik UTM Zone numarasını hesaplar (Türkiye: 35N - 38N). */
    fun calculateUtmZone(longitudeDeg: Double): Int {
        return floor((longitudeDeg + 180.0) / 6.0).toInt() + 1
    }

    /** WGS84 (Lat, Lon) -> İstenen Datum (WGS84 veya ED50) UTM dönüşümü. */
    fun wgs84ToUtm(
        latDeg: Double,
        lonDeg: Double,
        targetDatum: DatumType,
        forcedZone: Int? = null,
        elevation: Double = 0.0,
        ed50Profile: Ed50TurkeyProfile = Ed50TurkeyProfile.TURKEY_STANDARD
    ): UtmPoint {
        val zone = forcedZone ?: calculateUtmZone(lonDeg)
        val targetCrs = createUtmCrs(zone, targetDatum, ed50Profile)
        val transform = ctFactory.createTransform(wgs84Crs, targetCrs)

        val src = ProjCoordinate(lonDeg, latDeg)
        val dst = ProjCoordinate()
        transform.transform(src, dst)

        return UtmPoint(
            easting = dst.x,
            northing = dst.y,
            elevation = elevation,
            zone = zone,
            datum = targetDatum
        )
    }

    /** UTM (WGS84 veya ED50) -> WGS84 (Lat, Lon) dönüşümü (Go-To Koordinat için). */
    fun utmToWgs84(
        utm: UtmPoint,
        ed50Profile: Ed50TurkeyProfile = Ed50TurkeyProfile.TURKEY_STANDARD
    ): Pair<Double, Double> {
        val srcCrs = createUtmCrs(utm.zone, utm.datum, ed50Profile)
        val transform = ctFactory.createTransform(srcCrs, wgs84Crs)

        val src = ProjCoordinate(utm.easting, utm.northing)
        val dst = ProjCoordinate()
        transform.transform(src, dst)
        return Pair(dst.y, dst.x) // (Lat, Lon)
    }

    /**
     * Üç Nokta Problemi Çözücü (Three-Point Problem Solver)
     * Girdiler aynı UTM Zone ve Datum içinde (Easting=x, Northing=y, Elevation=z) olmalıdır.
     */
    fun solveThreePointProblem(
        p1: UtmPoint,
        p2: UtmPoint,
        p3: UtmPoint
    ): ThreePointPlaneResult {
        require(p1.zone == p2.zone && p2.zone == p3.zone && p1.datum == p2.datum && p2.datum == p3.datum) {
            "Tüm noktalar aynı UTM dilimi ve datum içinde olmalıdır."
        }

        val ux = p2.easting - p1.easting
        val uy = p2.northing - p1.northing
        val uz = p2.elevation - p1.elevation

        val vx = p3.easting - p1.easting
        val vy = p3.northing - p1.northing
        val vz = p3.elevation - p1.elevation

        // Çapraz çarpım: n = u x v
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx

        val magnitude = sqrt(nx * nx + ny * ny + nz * nz)
        require(magnitude > 1e-6) {
            "Seçilen 3 nokta doğrusal (collinear) veya çakışık; düzlem tanımlanamaz."
        }

        // Normal vektörünü yukarı (+Z) yönlendir
        if (nz < 0.0) {
            nx = -nx
            ny = -ny
            nz = -nz
        }

        val dipRad = acos((nz / magnitude).coerceIn(-1.0, 1.0))
        val dipDeg = Math.toDegrees(dipRad)

        val dipDirDeg = if (dipDeg < 0.01) {
            0.0
        } else {
            val rawAzimuth = Math.toDegrees(atan2(nx, ny))
            (rawAzimuth + 360.0) % 360.0
        }

        // Sağ El Kuralı (RHR) Doğrultu: Eğim yönünün 90° saat yönünün tersi
        val strikeRhrDeg = (dipDirDeg - 90.0 + 360.0) % 360.0

        return ThreePointPlaneResult(
            strikeRhrDeg = strikeRhrDeg,
            dipDeg = dipDeg,
            dipDirectionDeg = dipDirDeg
        )
    }

    /**
     * Görünür Eğim Hesaplayıcı (Apparent Dip Calculator)
     * Formül: tan(δ_app) = tan(δ_true) * |cos(γ)|
     */
    fun calculateApparentDip(
        trueDipDeg: Double,
        strikeRhrDeg: Double,
        sectionTrendAToBDeg: Double
    ): ApparentDipResult {
        val trueDipRad = Math.toRadians(trueDipDeg.coerceIn(0.0, 89.99))
        val dipDirectionDeg = (strikeRhrDeg + 90.0) % 360.0

        val gammaRad = Math.toRadians(sectionTrendAToBDeg - dipDirectionDeg)
        val cosGamma = cos(gammaRad)

        val tanApparent = tan(trueDipRad) * abs(cosGamma)
        val apparentDipDeg = Math.toDegrees(atan(tanApparent))

        return ApparentDipResult(
            apparentDipDeg = apparentDipDeg,
            dipsTowardEndB = cosGamma >= 0.0
        )
    }
}
