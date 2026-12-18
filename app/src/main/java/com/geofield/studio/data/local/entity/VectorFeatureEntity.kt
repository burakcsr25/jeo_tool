package com.geofield.studio.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "vector_features",
    foreignKeys = [ForeignKey(
        entity = MapLayerEntity::class,
        parentColumns = ["id"],
        childColumns = ["layerId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("layerId")]
)
data class VectorFeatureEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val layerId: Long,
    val name: String,
    val geometryType: String, // POLYGON | POLYLINE | POINT
    val coordinatesJson: String,
    val faultType: String? = null,
    val formationAge: String? = null,
    val propertiesJson: String = "{}",
    val createdAtEpochMs: Long
)
