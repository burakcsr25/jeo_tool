package com.geofield.studio.data.export

import android.content.Context
import android.net.Uri
import com.geofield.studio.data.local.entity.MeasurementEntity
import com.geofield.studio.data.local.entity.VectorFeatureEntity
import com.geofield.studio.domain.model.LatLonAlt
import com.geofield.studio.geology_engine.TurkishAttitudeFormatter
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.json.Json
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.io.StringReader
import java.util.zip.ZipInputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

data class ImportedFeatureDraft(
    val name: String,
    val geometryType: String, // "POLYGON" | "POLYLINE"
    val coordinates: List<LatLonAlt>
)

/**
 * QGIS / Google Earth uyumlu RFC 7946 GeoJSON dışa aktarıcı ve
 * KML / KMZ / GeoJSON dosya içe aktarıcı.
 */
@Singleton
class GeoJsonSerializer @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val json = Json { ignoreUnknownKeys = true }

    fun exportToGeoJson(
        measurements: List<MeasurementEntity>,
        features: List<VectorFeatureEntity>
    ): File {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(exportDir, "GeoField_${System.currentTimeMillis()}.geojson")

        val featureArray = JSONArray()

        measurements.forEach { m ->
            val att = TurkishAttitudeFormatter.format(m.strikeDeg, m.dipDeg)
            val props = JSONObject().apply {
                put("stationCode", m.stationCode)
                put("attitudeTR", att.compactNotation)
                put("strikeRHR", m.strikeDeg.roundToInt())
                put("dip", m.dipDeg.roundToInt())
                put("dipDirection", m.dipDirectionDeg.roundToInt())
                put("utmZone", m.utmZone)
                put("ed50Easting", m.ed50Easting.roundToInt())
                put("ed50Northing", m.ed50Northing.roundToInt())
                put("formation", m.formationName)
                put("lithology", m.lithology)
                put("notes", m.notes)
            }
            val geom = JSONObject().apply {
                put("type", "Point")
                put("coordinates", JSONArray(listOf(m.longitudeWgs84, m.latitudeWgs84, m.elevationMeters)))
            }
            featureArray.put(
                JSONObject().apply {
                    put("type", "Feature")
                    put("properties", props)
                    put("geometry", geom)
                }
            )
        }

        features.forEach { vf ->
            val coords = runCatching {
                json.decodeFromString<List<LatLonAlt>>(vf.coordinatesJson)
            }.getOrDefault(emptyList())
            if (coords.size >= 2) {
                val coordArray = JSONArray()
                coords.forEach { c -> coordArray.put(JSONArray(listOf(c.lon, c.lat, c.alt))) }
                val geom = if (vf.geometryType == "POLYGON" && coords.size >= 4) {
                    JSONObject().apply {
                        put("type", "Polygon")
                        put("coordinates", JSONArray().apply { put(coordArray) })
                    }
                } else {
                    JSONObject().apply {
                        put("type", "LineString")
                        put("coordinates", coordArray)
                    }
                }
                val props = JSONObject().apply {
                    put("name", vf.name)
                    put("faultType", vf.faultType ?: "")
                    put("formationAge", vf.formationAge ?: "")
                }
                featureArray.put(
                    JSONObject().apply {
                        put("type", "Feature")
                        put("properties", props)
                        put("geometry", geom)
                    }
                )
            }
        }

        val root = JSONObject().apply {
            put("type", "FeatureCollection")
            put("features", featureArray)
        }
        outFile.writeText(root.toString(2), Charsets.UTF_8)
        return outFile
    }

    fun importFromUri(uri: Uri): List<ImportedFeatureDraft> {
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return emptyList()
        val fileName = uri.lastPathSegment?.lowercase() ?: ""

        return when {
            fileName.endsWith(".kmz") || (rawBytes.size >= 2 && rawBytes[0] == 0x50.toByte() && rawBytes[1] == 0x4B.toByte()) -> {
                val kmlText = extractKmlFromKmz(rawBytes) ?: return emptyList()
                parseKml(kmlText)
            }
            fileName.endsWith(".kml") || rawBytes.decodeToString().trimStart().startsWith("<") -> {
                parseKml(rawBytes.decodeToString())
            }
            else -> parseGeoJson(rawBytes.decodeToString())
        }
    }

    private fun extractKmlFromKmz(bytes: ByteArray): String? {
        ZipInputStream(bytes.inputStream()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name.lowercase().endsWith(".kml")) {
                    return zis.readBytes().decodeToString()
                }
                entry = zis.nextEntry
            }
        }
        return null
    }

    private fun parseGeoJson(text: String): List<ImportedFeatureDraft> {
        val result = mutableListOf<ImportedFeatureDraft>()
        val root = JSONObject(text)
        val features = root.optJSONArray("features") ?: return result
        for (i in 0 until features.length()) {
            val f = features.getJSONObject(i)
            val props = f.optJSONObject("properties")
            val name = props?.optString("name")?.takeIf { it.isNotBlank() } ?: "Katman_${i + 1}"
            val geom = f.optJSONObject("geometry") ?: continue
            val type = geom.optString("type")
            val coordsJson = geom.optJSONArray("coordinates") ?: continue

            when (type) {
                "LineString" -> {
                    val pts = parseCoordArray(coordsJson)
                    if (pts.size >= 2) result.add(ImportedFeatureDraft(name, "POLYLINE", pts))
                }
                "Polygon" -> {
                    val ring = coordsJson.optJSONArray(0) ?: continue
                    val pts = parseCoordArray(ring)
                    if (pts.size >= 3) result.add(ImportedFeatureDraft(name, "POLYGON", pts))
                }
            }
        }
        return result
    }

    private fun parseCoordArray(arr: JSONArray): List<LatLonAlt> {
        val list = mutableListOf<LatLonAlt>()
        for (i in 0 until arr.length()) {
            val pt = arr.optJSONArray(i) ?: continue
            if (pt.length() >= 2) {
                list.add(LatLonAlt(lat = pt.getDouble(1), lon = pt.getDouble(0), alt = pt.optDouble(2, 0.0)))
            }
        }
        return list
    }

    private fun parseKml(kmlText: String): List<ImportedFeatureDraft> {
        val result = mutableListOf<ImportedFeatureDraft>()
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(StringReader(kmlText))

        var currentName = "KML Katman"
        var inPlacemark = false
        var currentGeomType = "POLYLINE"
        var eventType = parser.eventType

        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "Placemark" -> {
                        inPlacemark = true
                        currentName = "KML Öğesi"
                    }
                    "name" -> if (inPlacemark) currentName = parser.nextText().trim()
                    "Polygon" -> if (inPlacemark) currentGeomType = "POLYGON"
                    "LineString" -> if (inPlacemark) currentGeomType = "POLYLINE"
                    "coordinates" -> if (inPlacemark) {
                        val raw = parser.nextText().trim()
                        val pts = raw.split(Regex("\\s+")).mapNotNull { token ->
                            val parts = token.split(",")
                            if (parts.size >= 2) {
                                val lon = parts[0].toDoubleOrNull()
                                val lat = parts[1].toDoubleOrNull()
                                val alt = parts.getOrNull(2)?.toDoubleOrNull() ?: 0.0
                                if (lat != null && lon != null) LatLonAlt(lat, lon, alt) else null
                            } else null
                        }
                        if (pts.size >= 2) {
                            result.add(ImportedFeatureDraft(currentName, currentGeomType, pts))
                        }
                    }
                }
                XmlPullParser.END_TAG -> if (parser.name == "Placemark") inPlacemark = false
            }
            eventType = parser.next()
        }
        return result
    }
}
