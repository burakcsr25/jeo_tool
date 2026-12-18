package com.geofield.studio.data.local.converter

import androidx.room.TypeConverter
import com.geofield.studio.domain.model.LatLonAlt
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class GeoJsonTypeConverters {
    private val json = Json { ignoreUnknownKeys = true }

    @TypeConverter
    fun fromLatLonAltList(coords: List<LatLonAlt>): String {
        return json.encodeToString(coords)
    }

    @TypeConverter
    fun toLatLonAltList(raw: String): List<LatLonAlt> {
        if (raw.isBlank()) return emptyList()
        return json.decodeFromString(raw)
    }
}
