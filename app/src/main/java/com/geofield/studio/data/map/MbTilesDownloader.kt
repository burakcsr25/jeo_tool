package com.geofield.studio.data.map

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.geofield.studio.data.local.dao.OfflineRegionDao
import com.geofield.studio.data.local.entity.OfflineRegionEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.tan

data class OfflineDownloadProgress(
    val downloadedTiles: Int,
    val totalTiles: Int,
    val isComplete: Boolean = false,
    val savedRegion: OfflineRegionEntity? = null,
    val errorMessage: String? = null
)

/**
 * Seçilen coğrafi alan ve zoom aralığı için XYZ harita karolarını
 * standart MBTiles (SQLite) dosyasına indiren çevrimdışı önbellek yöneticisi.
 */
@Singleton
class MbTilesDownloader @Inject constructor(
    @ApplicationContext private val context: Context,
    private val offlineRegionDao: OfflineRegionDao
) {

    fun estimateTileCount(
        minLat: Double,
        maxLat: Double,
        minLon: Double,
        maxLon: Double,
        minZoom: Int,
        maxZoom: Int
    ): Int {
        var total = 0
        for (z in minZoom..maxZoom) {
            val (xMin, yMax) = latLonToTile(minLat, minLon, z)
            val (xMax, yMin) = latLonToTile(maxLat, maxLon, z)
            val width = (xMax - xMin + 1).coerceAtLeast(1)
            val height = (yMax - yMin + 1).coerceAtLeast(1)
            total += width * height
        }
        return total
    }

    fun downloadRegion(
        regionName: String,
        source: BasemapSource,
        minLat: Double,
        maxLat: Double,
        minLon: Double,
        maxLon: Double,
        minZoom: Int,
        maxZoom: Int
    ): Flow<OfflineDownloadProgress> = flow {
        val offlineDir = File(context.filesDir, "mbtiles").apply { mkdirs() }
        val safeName = regionName.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val mbTilesFile = File(offlineDir, "${safeName}_${System.currentTimeMillis()}.mbtiles")

        val totalTiles = estimateTileCount(minLat, maxLat, minLon, maxLon, minZoom, maxZoom)
        var downloaded = 0

        val db = SQLiteDatabase.openOrCreateDatabase(mbTilesFile, null)
        try {
            db.execSQL("CREATE TABLE IF NOT EXISTS metadata (name TEXT, value TEXT);")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS tiles (" +
                    "zoom_level INTEGER, tile_column INTEGER, tile_row INTEGER, tile_data BLOB, " +
                    "PRIMARY KEY (zoom_level, tile_column, tile_row));"
            )
            insertMetadata(db, "name", regionName)
            insertMetadata(db, "format", "png")
            insertMetadata(db, "bounds", "$minLon,$minLat,$maxLon,$maxLat")
            insertMetadata(db, "minzoom", minZoom.toString())
            insertMetadata(db, "maxzoom", maxZoom.toString())

            for (z in minZoom..maxZoom) {
                val (xMin, yMax) = latLonToTile(minLat, minLon, z)
                val (xMax, yMin) = latLonToTile(maxLat, maxLon, z)
                for (x in xMin..xMax) {
                    for (y in yMin..yMax) {
                        val tileBytes = fetchTileBytes(source.tileUrlTemplate, z, x, y)
                        if (tileBytes != null) {
                            // MBTiles standardı TMS Y-ekseni (alttan yukarı) kullanır
                            val tmsY = (1 shl z) - 1 - y
                            val values = ContentValues().apply {
                                put("zoom_level", z)
                                put("tile_column", x)
                                put("tile_row", tmsY)
                                put("tile_data", tileBytes)
                            }
                            db.insertWithOnConflict("tiles", null, values, SQLiteDatabase.CONFLICT_REPLACE)
                        }
                        downloaded++
                        if (downloaded % 5 == 0 || downloaded == totalTiles) {
                            emit(OfflineDownloadProgress(downloaded, totalTiles))
                        }
                    }
                }
            }
        } finally {
            db.close()
        }

        val entity = OfflineRegionEntity(
            name = regionName,
            basemapSource = source.name,
            minLat = minLat,
            maxLat = maxLat,
            minLon = minLon,
            maxLon = maxLon,
            minZoom = minZoom,
            maxZoom = maxZoom,
            mbTilesFilePath = mbTilesFile.absolutePath,
            sizeBytes = mbTilesFile.length(),
            downloadedAtEpochMs = System.currentTimeMillis()
        )
        val id = offlineRegionDao.insert(entity)
        emit(
            OfflineDownloadProgress(
                downloadedTiles = downloaded,
                totalTiles = totalTiles,
                isComplete = true,
                savedRegion = entity.copy(id = id)
            )
        )
    }.flowOn(Dispatchers.IO)

    private fun insertMetadata(db: SQLiteDatabase, name: String, value: String) {
        val values = ContentValues().apply {
            put("name", name)
            put("value", value)
        }
        db.insert("metadata", null, values)
    }

    private fun fetchTileBytes(template: String, z: Int, x: Int, y: Int): ByteArray? {
        return try {
            val urlStr = template
                .replace("{z}", z.toString())
                .replace("{x}", x.toString())
                .replace("{y}", y.toString())
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("User-Agent", "GeoFieldStudio/1.0 (Android)")
            }
            conn.inputStream.use { it.readBytes() }
        } catch (_: Exception) {
            null
        }
    }

    private fun latLonToTile(latDeg: Double, lonDeg: Double, zoom: Int): Pair<Int, Int> {
        val n = (1 shl zoom).toDouble()
        val x = floor((lonDeg + 180.0) / 360.0 * n).toInt().coerceIn(0, (1 shl zoom) - 1)
        val latRad = Math.toRadians(latDeg.coerceIn(-85.0511, 85.0511))
        val y = floor((1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n)
            .toInt()
            .coerceIn(0, (1 shl zoom) - 1)
        return x to y
    }
}
