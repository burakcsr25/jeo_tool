package com.geofield.studio.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "measurements",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = MapLayerEntity::class,
            parentColumns = ["id"],
            childColumns = ["layerId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("projectId"), Index("layerId")]
)
data class MeasurementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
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
    val structureType: String, // BEDDING | FAULT | FOLIATION | JOINT
    val formationName: String,
    val lithology: String,
    val notes: String = "",
    val photoUri: String? = null,
    val measuredAtEpochMs: Long
)
