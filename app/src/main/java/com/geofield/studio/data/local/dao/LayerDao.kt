package com.geofield.studio.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.geofield.studio.data.local.entity.MapLayerEntity
import com.geofield.studio.data.local.entity.ProjectEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LayerDao {
    @Query("SELECT * FROM projects ORDER BY updatedAtEpochMs DESC")
    fun observeProjects(): Flow<List<ProjectEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(project: ProjectEntity): Long

    @Query("SELECT * FROM map_layers WHERE projectId = :projectId ORDER BY zOrder ASC")
    fun observeLayers(projectId: Long): Flow<List<MapLayerEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLayer(layer: MapLayerEntity): Long

    @Query("UPDATE map_layers SET isVisible = :visible WHERE id = :layerId")
    suspend fun setLayerVisibility(layerId: Long, visible: Boolean)

    @Delete
    suspend fun deleteLayer(layer: MapLayerEntity)
}
