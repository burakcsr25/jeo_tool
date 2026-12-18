package com.geofield.studio.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.geofield.studio.data.local.converter.GeoJsonTypeConverters
import com.geofield.studio.data.local.dao.LayerDao
import com.geofield.studio.data.local.dao.MeasurementDao
import com.geofield.studio.data.local.dao.OfflineRegionDao
import com.geofield.studio.data.local.dao.VectorFeatureDao
import com.geofield.studio.data.local.entity.MapLayerEntity
import com.geofield.studio.data.local.entity.MeasurementEntity
import com.geofield.studio.data.local.entity.OfflineRegionEntity
import com.geofield.studio.data.local.entity.ProjectEntity
import com.geofield.studio.data.local.entity.VectorFeatureEntity

@Database(
    entities = [
        ProjectEntity::class,
        MapLayerEntity::class,
        MeasurementEntity::class,
        VectorFeatureEntity::class,
        OfflineRegionEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(GeoJsonTypeConverters::class)
abstract class GeoFieldDatabase : RoomDatabase() {
    abstract fun layerDao(): LayerDao
    abstract fun measurementDao(): MeasurementDao
    abstract fun vectorFeatureDao(): VectorFeatureDao
    abstract fun offlineRegionDao(): OfflineRegionDao
}
