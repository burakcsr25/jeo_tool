package com.geofield.studio.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "map_layers",
    foreignKeys = [ForeignKey(
        entity = ProjectEntity::class,
        parentColumns = ["id"],
        childColumns = ["projectId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("projectId")]
)
data class MapLayerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val name: String,
    val layerType: String, // MEASUREMENT | FORMATION_POLYGON | FAULT_LINE | CROSS_SECTION | IMPORTED
    val isVisible: Boolean = true,
    val strokeColorHex: String = "#D32F2F",
    val fillColorHex: String = "#40D32F2F",
    val zOrder: Int = 0
)
