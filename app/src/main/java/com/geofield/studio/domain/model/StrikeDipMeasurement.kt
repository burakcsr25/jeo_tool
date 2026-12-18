package com.geofield.studio.domain.model

enum class StructureType {
    BEDDING,
    FAULT,
    FOLIATION,
    JOINT
}

data class StrikeDipMeasurement(
    val id: Long = 0,
    val projectId: Long,
    val layerId: Long?,
    val stationCode: String,
    val latitudeWgs84: Double,
    val longitudeWgs84: Double,
    val elevationMeters: Double,
    val utmZone: Int,
    val ed50Easting: Double,
    val ed50Northing: Double,
    val strikeDeg: Double,
    val dipDeg: Double,
    val dipDirectionDeg: Double,
    val structureType: StructureType,
    val formationName: String,
    val lithology: String,
    val notes: String = "",
    val photoUri: String? = null,
    val measuredAtEpochMs: Long
)
