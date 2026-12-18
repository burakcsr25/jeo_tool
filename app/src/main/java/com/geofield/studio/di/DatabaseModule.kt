package com.geofield.studio.di

import android.content.Context
import androidx.room.Room
import com.geofield.studio.data.local.GeoFieldDatabase
import com.geofield.studio.data.local.dao.LayerDao
import com.geofield.studio.data.local.dao.MeasurementDao
import com.geofield.studio.data.local.dao.OfflineRegionDao
import com.geofield.studio.data.local.dao.VectorFeatureDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): GeoFieldDatabase {
        return Room.databaseBuilder(
            context,
            GeoFieldDatabase::class.java,
            "geofield_studio.db"
        ).build()
    }

    @Provides
    fun provideLayerDao(db: GeoFieldDatabase): LayerDao = db.layerDao()

    @Provides
    fun provideMeasurementDao(db: GeoFieldDatabase): MeasurementDao = db.measurementDao()

    @Provides
    fun provideVectorFeatureDao(db: GeoFieldDatabase): VectorFeatureDao = db.vectorFeatureDao()

    @Provides
    fun provideOfflineRegionDao(db: GeoFieldDatabase): OfflineRegionDao = db.offlineRegionDao()
}
