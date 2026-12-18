package com.geofield.studio.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val regionName: String,
    val defaultDatum: String = "ED50",
    val defaultUtmZone: Int = 36,
    val magneticDeclinationDeg: Double = 5.5,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)
