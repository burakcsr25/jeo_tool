package com.geofield.studio.domain.model

import com.geofield.studio.geology_engine.DatumType

data class GeoCoordinate(
    val latitudeWgs84: Double,
    val longitudeWgs84: Double,
    val elevationMeters: Double = 0.0,
    val utmZone: Int,
    val easting: Double,
    val northing: Double,
    val datum: DatumType,
    val shortGridEasting: String,
    val shortGridNorthing: String
)
