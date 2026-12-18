package com.geofield.studio.data.map

import java.io.File

/**
 * MapLibre GL için dinamik Raster / MBTiles Style JSON üreticisi.
 */
object MapLibreStyleBuilder {

    fun buildOnlineStyleJson(source: BasemapSource, enable3dTerrain: Boolean = false): String {
        val terrainSource = if (enable3dTerrain) {
            """,
            "terrain-dem": {
              "type": "raster-dem",
              "tiles": ["https://s3.amazonaws.com/elevation-tiles-prod/terrarium/{z}/{x}/{y}.png"],
              "tileSize": 256,
              "maxzoom": 15,
              "encoding": "terrarium"
            }"""
        } else ""

        val terrainBlock = if (enable3dTerrain) {
            """,
          "terrain": {
            "source": "terrain-dem",
            "exaggeration": 1.4
          }"""
        } else ""

        return """
        {
          "version": 8,
          "name": "${source.name}",
          "sources": {
            "raster-basemap": {
              "type": "raster",
              "tiles": ["${source.tileUrlTemplate}"],
              "tileSize": 256,
              "maxzoom": ${source.maxZoom},
              "attribution": "${source.attribution}"
            }$terrainSource
          },
          "layers": [
            {
              "id": "raster-basemap-layer",
              "type": "raster",
              "source": "raster-basemap",
              "minzoom": 0,
              "maxzoom": 22
            }
          ]$terrainBlock
        }
        """.trimIndent()
    }

    fun buildOfflineMbTilesStyleJson(mbTilesFile: File, minZoom: Int, maxZoom: Int): String {
        val uri = "mbtiles://${mbTilesFile.absolutePath}"
        return """
        {
          "version": 8,
          "name": "Offline_${mbTilesFile.nameWithoutExtension}",
          "sources": {
            "offline-mbtiles": {
              "type": "raster",
              "url": "$uri",
              "tileSize": 256,
              "minzoom": $minZoom,
              "maxzoom": $maxZoom
            }
          },
          "layers": [
            {
              "id": "offline-mbtiles-layer",
              "type": "raster",
              "source": "offline-mbtiles",
              "minzoom": 0,
              "maxzoom": 22
            }
          ]
        }
        """.trimIndent()
    }
}
