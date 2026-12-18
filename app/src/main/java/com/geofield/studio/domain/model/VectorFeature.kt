package com.geofield.studio.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class LatLonAlt(
    val lat: Double,
    val lon: Double,
    val alt: Double = 0.0
)

enum class GeometryType {
    POLYGON,
    POLYLINE,
    POINT
}

data class VectorFeature(
    val id: Long = 0,
    val layerId: Long,
    val name: String,
    val geometryType: GeometryType,
    val coordinates: List<LatLonAlt>,
    val faultType: String? = null,
    val formationAge: String? = null,
    val propertiesJson: String = "{}",
    val createdAtEpochMs: Long
)
