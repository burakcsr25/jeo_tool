package com.geofield.studio.ui.tablet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.geofield.studio.geology_engine.ApparentDipResult
import com.geofield.studio.geology_engine.DatumType
import com.geofield.studio.geology_engine.ThreePointPlaneResult
import com.geofield.studio.geology_engine.TurkishAttitudeFormatter
import com.geofield.studio.geology_engine.UtmPoint
import com.geofield.studio.ui.common.BeddingSymbolCanvas
import kotlin.math.roundToInt

@Composable
fun ThreePointSolverPanel(
    defaultZone: Int,
    defaultDatum: DatumType,
    threePointResult: ThreePointPlaneResult?,
    threePointError: String?,
    apparentDipResult: ApparentDipResult?,
    onSolveThreePoint: (UtmPoint, UtmPoint, UtmPoint) -> Unit,
    onCalculateApparentDip: (trueDipDeg: Double, strikeRhrDeg: Double, sectionTrendDeg: Double) -> Unit,
    modifier: Modifier = Modifier
) {
    // 3 Nokta Girdileri
    var e1 by remember { mutableStateOf("500000") }
    var n1 by remember { mutableStateOf("4400000") }
    var z1 by remember { mutableStateOf("1000") }

    var e2 by remember { mutableStateOf("500000") }
    var n2 by remember { mutableStateOf("4400200") }
    var z2 by remember { mutableStateOf("1000") }

    var e3 by remember { mutableStateOf("500200") }
    var n3 by remember { mutableStateOf("4400000") }
    var z3 by remember { mutableStateOf("880") }

    // Görünür Eğim Girdileri
    var trueDipText by remember { mutableStateOf("40") }
    var strikeText by remember { mutableStateOf("340") }
    var sectionTrendText by remember { mutableStateOf("045") }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("3 Nokta Problemi Çözücü (UTM ${defaultDatum.name} Zone ${defaultZone}N)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

        PointInputRow("P1", e1, n1, z1, { e1 = it }, { n1 = it }, { z1 = it })
        PointInputRow("P2", e2, n2, z2, { e2 = it }, { n2 = it }, { z2 = it })
        PointInputRow("P3", e3, n3, z3, { e3 = it }, { n3 = it }, { z3 = it })

        Button(
            onClick = {
                val p1 = UtmPoint(e1.toDoubleOrNull() ?: 0.0, n1.toDoubleOrNull() ?: 0.0, z1.toDoubleOrNull() ?: 0.0, defaultZone, defaultDatum)
                val p2 = UtmPoint(e2.toDoubleOrNull() ?: 0.0, n2.toDoubleOrNull() ?: 0.0, z2.toDoubleOrNull() ?: 0.0, defaultZone, defaultDatum)
                val p3 = UtmPoint(e3.toDoubleOrNull() ?: 0.0, n3.toDoubleOrNull() ?: 0.0, z3.toDoubleOrNull() ?: 0.0, defaultZone, defaultDatum)
                onSolveThreePoint(p1, p2, p3)
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Tabaka Düzlemini Çöz")
        }

        threePointError?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        threePointResult?.let { res ->
            val fmt = TurkishAttitudeFormatter.format(res.strikeRhrDeg, res.dipDeg)
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BeddingSymbolCanvas(
                        strikeRhrDeg = res.strikeRhrDeg,
                        dipDeg = res.dipDeg,
                        dipDirectionDeg = res.dipDirectionDeg,
                        modifier = Modifier.size(96.dp)
                    )
                    Column {
                        Text(fmt.compactNotation, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        Text("Doğrultu (RHR): ${res.strikeRhrDeg.roundToInt()}°", style = MaterialTheme.typography.bodySmall)
                        Text("Eğim: ${res.dipDeg.roundToInt()}° • Yön: ${res.dipDirectionDeg.roundToInt()}°", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        HorizontalDivider()

        Text("Görünür Eğim Hesaplayıcı", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                value = trueDipText,
                onValueChange = { trueDipText = it },
                label = { Text("Gerçek Eğim°") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = strikeText,
                onValueChange = { strikeText = it },
                label = { Text("Doğrultu°") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = sectionTrendText,
                onValueChange = { sectionTrendText = it },
                label = { Text("Kesit Yönü°") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        Button(
            onClick = {
                onCalculateApparentDip(
                    trueDipText.replace(',', '.').toDoubleOrNull() ?: 0.0,
                    strikeText.replace(',', '.').toDoubleOrNull() ?: 0.0,
                    sectionTrendText.replace(',', '.').toDoubleOrNull() ?: 0.0
                )
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Görünür Eğimi Hesapla")
        }

        apparentDipResult?.let { app ->
            Text(
                text = "Görünür Eğim: ${String.format(java.util.Locale.US, "%.1f", app.apparentDipDeg)}° (${if (app.dipsTowardEndB) "B Ucuna Doğru" else "A Ucuna Doğru"})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun PointInputRow(
    label: String,
    e: String,
    n: String,
    z: String,
    onE: (String) -> Unit,
    onN: (String) -> Unit,
    onZ: (String) -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
        OutlinedTextField(
            value = e,
            onValueChange = onE,
            label = { Text("Sağa") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1.2f)
        )
        OutlinedTextField(
            value = n,
            onValueChange = onN,
            label = { Text("Yukarı") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1.3f)
        )
        OutlinedTextField(
            value = z,
            onValueChange = onZ,
            label = { Text("Kot(m)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(0.9f)
        )
    }
}
