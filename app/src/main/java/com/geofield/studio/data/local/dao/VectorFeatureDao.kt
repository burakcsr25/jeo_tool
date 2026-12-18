package com.geofield.studio.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.geofield.studio.data.local.entity.VectorFeatureEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface VectorFeatureDao {
    @Query("SELECT * FROM vector_features WHERE layerId = :layerId ORDER BY createdAtEpochMs DESC")
    fun observeByLayer(layerId: Long): Flow<List<VectorFeatureEntity>>

    @Query("SELECT * FROM vector_features ORDER BY createdAtEpochMs DESC")
    fun observeAll(): Flow<List<VectorFeatureEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(feature: VectorFeatureEntity): Long

    @Delete
    suspend fun delete(feature: VectorFeatureEntity)
}
