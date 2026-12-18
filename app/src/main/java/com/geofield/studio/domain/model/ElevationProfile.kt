package com.geofield.studio.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class ElevationSample(
    val distanceMeters: Double,
    val elevationMeters: Double,
    val lat: Double,
    val lon: Double,
    val isFromOfflineDem: Boolean
)

@Serializable
data class CrossSectionProfile(
    val totalLengthMeters: Double,
    val sectionTrendDeg: Double,
    val minElevationMeters: Double,
    val maxElevationMeters: Double,
    val samples: List<ElevationSample>,
    val hasOfflineDemData: Boolean,
    val elevationSourceLabel: String = ""
)
