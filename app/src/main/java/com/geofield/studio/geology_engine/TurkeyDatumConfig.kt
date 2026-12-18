package com.geofield.studio.geology_engine

/**
 * Türkiye 1/25.000 ölçekli topoğrafik paftaları için datum ve UTM dilimi yapılandırması.
 */
enum class DatumType {
    WGS84,
    ED50
}

enum class Ed50TurkeyProfile(
    val displayName: String,
    val towgs84Params: String
) {
    /** Standart Türkiye / Avrupa ED50 3-parametreli dönüşüm (EPSG:1134 uyumlu) */
    TURKEY_STANDARD(
        displayName = "Türkiye Standart ED50 (-87,-98,-121)",
        towgs84Params = "-87,-98,-121,0,0,0,0"
    ),

    /** Türkiye HGM ortalama ED50 -> WGS84 3-parametreli dönüşüm */
    TURKEY_HGM_MEAN(
        displayName = "Türkiye HGM Ortalama (-84.1,-101.8,-129.7)",
        towgs84Params = "-84.1,-101.8,-129.7,0,0,0,0"
    )
}

object TurkeyDatumConfig {
    val SUPPORTED_TURKEY_ZONES = 35..38
}
