package com.geofield.studio.data.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.geofield.studio.data.local.entity.MeasurementEntity
import com.geofield.studio.data.local.entity.VectorFeatureEntity
import com.geofield.studio.domain.model.LatLonAlt
import com.geofield.studio.geology_engine.TurkishAttitudeFormatter
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/**
 * Ölçüm noktalarını ve vektör çizimlerini Google Earth Pro uyumlu,
 * doğrultu açısına göre dönen özel sembollü KMZ dosyasına aktarır.
 */
@Singleton
class KmlKmzExporter @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val json = Json { ignoreUnknownKeys = true }

    fun exportToKmz(
        projectName: String,
        measurements: List<MeasurementEntity>,
        features: List<VectorFeatureEntity>
    ): File {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val kmzFile = File(exportDir, "GeoField_${System.currentTimeMillis()}.kmz")
        val kmlContent = buildKmlString(projectName, measurements, features)
        val iconBytes = createStrikeDipIconPng()

        ZipOutputStream(FileOutputStream(kmzFile)).use { zos ->
            zos.putNextEntry(ZipEntry("doc.kml"))
            zos.write(kmlContent.toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("icons/strike_dip.png"))
            zos.write(iconBytes)
            zos.closeEntry()
        }
        return kmzFile
    }

    private fun buildKmlString(
        projectName: String,
        measurements: List<MeasurementEntity>,
        features: List<VectorFeatureEntity>
    ): String {
        val sb = StringBuilder()
        sb.appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        sb.appendLine("""<kml xmlns="http://www.opengis.net/kml/2.2">""")
        sb.appendLine("<Document>")
        sb.appendLine("  <name>${escapeXml(projectName)}</name>")

        // Ölçüm noktaları
        sb.appendLine("  <Folder><name>Yapısal Ölçümler (Doğrultu/Eğim)</name>")
        measurements.forEach { m ->
            val att = TurkishAttitudeFormatter.format(m.strikeDeg, m.dipDeg)
            sb.appendLine("    <Placemark>")
            sb.appendLine("      <name>${escapeXml(m.stationCode)} (${escapeXml(att.compactNotation)})</name>")
            sb.appendLine("      <description><![CDATA[")
            sb.appendLine("        <b>Konum:</b> ${escapeXml(att.compactNotation)}<br/>")
            sb.appendLine("        <b>Doğrultu (RHR):</b> ${m.strikeDeg.roundToInt()}° | <b>Eğim:</b> ${m.dipDeg.roundToInt()}°<br/>")
            sb.appendLine("        <b>ED50 UTM (Zone ${m.utmZone}N):</b> S: ${m.ed50Easting.roundToInt()} m, Y: ${m.ed50Northing.roundToInt()} m<br/>")
            sb.appendLine("        <b>Formasyon:</b> ${escapeXml(m.formationName)} | <b>Litoloji:</b> ${escapeXml(m.lithology)}<br/>")
            sb.appendLine("        <b>Not:</b> ${escapeXml(m.notes)}")
            sb.appendLine("      ]]></description>")
            sb.appendLine("      <Style>")
            sb.appendLine("        <IconStyle>")
            sb.appendLine("          <scale>1.1</scale>")
            sb.appendLine("          <heading>${m.strikeDeg.roundToInt()}</heading>")
            sb.appendLine("          <Icon><href>icons/strike_dip.png</href></Icon>")
            sb.appendLine("        </IconStyle>")
            sb.appendLine("      </Style>")
            sb.appendLine("      <Point><coordinates>${m.longitudeWgs84},${m.latitudeWgs84},${m.elevationMeters}</coordinates></Point>")
            sb.appendLine("    </Placemark>")
        }
        sb.appendLine("  </Folder>")

        // Vektör çizimler
        sb.appendLine("  <Folder><name>Formasyonlar &amp; Fay Hatları</name>")
        features.forEach { vf ->
            val coords = runCatching {
                json.decodeFromString<List<LatLonAlt>>(vf.coordinatesJson)
            }.getOrDefault(emptyList())
            if (coords.size >= 2) {
                val coordStr = coords.joinToString(" ") { "${it.lon},${it.lat},${it.alt}" }
                sb.appendLine("    <Placemark>")
                sb.appendLine("      <name>${escapeXml(vf.name)}</name>")
                if (vf.geometryType == "POLYGON" && coords.size >= 4) {
                    sb.appendLine("      <Style><LineStyle><color>ff0051e6</color><width>2</width></LineStyle><PolyStyle><color>400098ff</color></PolyStyle></Style>")
                    sb.appendLine("      <Polygon><outerBoundaryIs><LinearRing><coordinates>$coordStr</coordinates></LinearRing></outerBoundaryIs></Polygon>")
                } else {
                    sb.appendLine("      <Style><LineStyle><color>ff0000d5</color><width>3</width></LineStyle></Style>")
                    sb.appendLine("      <LineString><coordinates>$coordStr</coordinates></LineString>")
                }
                sb.appendLine("    </Placemark>")
            }
        }
        sb.appendLine("  </Folder>")
        sb.appendLine("</Document>")
        sb.appendLine("</kml>")
        return sb.toString()
    }

    private fun createStrikeDipIconPng(): ByteArray {
        val size = 64
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = size / 2f
        val cy = size / 2f

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D32F2F")
            strokeWidth = 6f
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        // 0° (Kuzey-Güney) doğrultu çizgisi + Doğu'ya (sağa) eğim çentiği
        canvas.drawLine(cx, 8f, cx, size - 8f, paint)
        canvas.drawLine(cx, cy, cx + 16f, cy, paint)

        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        return out.toByteArray()
    }

    private fun escapeXml(s: String): String {
        return s.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
    }
}
