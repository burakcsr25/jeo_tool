package com.geofield.studio.data.export

import android.content.Context
import com.geofield.studio.data.local.entity.MeasurementEntity
import com.geofield.studio.geology_engine.TurkishAttitudeFormatter
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/**
 * Ölçüm noktalarını Microsoft Excel'de Türkçe karakter sorunu olmadan
 * açılacak şekilde UTF-8 BOM ile CSV formatına aktarır.
 */
@Singleton
class CsvExporter @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun exportMeasurementsToCsv(measurements: List<MeasurementEntity>): File {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val csvFile = File(exportDir, "GeoField_Olcumler_${System.currentTimeMillis()}.csv")

        val sb = StringBuilder()
        sb.append('\uFEFF') // Excel için UTF-8 BOM
        sb.appendLine("Istasyon;Tabaka_Konum_TR;Dogrultu_RHR;Egim;Egim_Yonu;UTM_Zone;ED50_Saga_m;ED50_Yukari_m;WGS84_Enlem;WGS84_Boylam;Kot_m;Yapi_Turu;Formasyon;Litoloji;Notlar")

        measurements.forEach { m ->
            val att = TurkishAttitudeFormatter.format(m.strikeDeg, m.dipDeg)
            sb.appendLine(
                listOf(
                    csvCell(m.stationCode),
                    csvCell(att.compactNotation),
                    m.strikeDeg.roundToInt().toString(),
                    m.dipDeg.roundToInt().toString(),
                    m.dipDirectionDeg.roundToInt().toString(),
                    "${m.utmZone}N",
                    m.ed50Easting.roundToInt().toString(),
                    m.ed50Northing.roundToInt().toString(),
                    String.format(Locale.US, "%.6f", m.latitudeWgs84),
                    String.format(Locale.US, "%.6f", m.longitudeWgs84),
                    m.elevationMeters.roundToInt().toString(),
                    csvCell(m.structureType),
                    csvCell(m.formationName),
                    csvCell(m.lithology),
                    csvCell(m.notes)
                ).joinToString(";")
            )
        }

        csvFile.writeText(sb.toString(), Charsets.UTF_8)
        return csvFile
    }

    private fun csvCell(value: String): String {
        val clean = value.replace("\"", "\"\"").replace("\n", " ")
        return "\"$clean\""
    }
}
