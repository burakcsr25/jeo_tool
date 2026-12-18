package com.geofield.studio.ui.tablet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.geofield.studio.domain.model.LatLonAlt
import com.geofield.studio.domain.model.StructureType
import com.geofield.studio.geology_engine.TurkishAttitudeFormatter
import com.geofield.studio.ui.common.BeddingSymbolCanvas

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ManualBeddingDialog(
    tappedPoint: LatLonAlt,
    onDismiss: () -> Unit,
    onSave: (
        stationCode: String,
        strikeRhrDeg: Double,
        dipDeg: Double,
        structureType: StructureType,
        formationName: String,
        lithology: String,
        notes: String
    ) -> Unit
) {
    var stationCode by remember { mutableStateOf("") }
    var strikeText by remember { mutableStateOf("340") }
    var dipText by remember { mutableStateOf("40") }
    var structureType by remember { mutableStateOf(StructureType.BEDDING) }
    var formationName by remember { mutableStateOf("") }
    var lithology by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    val strikeVal = (strikeText.replace(',', '.').toDoubleOrNull() ?: 0.0).coerceIn(0.0, 360.0)
    val dipVal = (dipText.replace(',', '.').toDoubleOrNull() ?: 0.0).coerceIn(0.0, 90.0)
    val preview = TurkishAttitudeFormatter.format(strikeVal, dipVal)

    val labels = mapOf(
        StructureType.BEDDING to "Tabaka",
        StructureType.FAULT to "Fay",
        StructureType.FOLIATION to "Foliasyon",
        StructureType.JOINT to "Eklem"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tabaka Konumu Ekle") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Canlı Şekil + K20B/40KD Önizleme
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BeddingSymbolCanvas(
                        strikeRhrDeg = preview.strikeRhrDeg,
                        dipDeg = preview.dipDeg,
                        dipDirectionDeg = preview.dipDirectionDeg,
                        modifier = Modifier.size(96.dp)
                    )
                    Column {
                        Text(
                            text = preview.compactNotation,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Nokta: ${String.format(java.util.Locale.US, "%.4f, %.4f", tappedPoint.lat, tappedPoint.lon)}",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = strikeText,
                        onValueChange = { strikeText = it },
                        label = { Text("Doğrultu (RHR 0-360°)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = dipText,
                        onValueChange = { dipText = it },
                        label = { Text("Eğim (0-90°)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StructureType.entries.forEach { type ->
                        FilterChip(
                            selected = structureType == type,
                            onClick = { structureType = type },
                            label = { Text(labels[type] ?: type.name) }
                        )
                    }
                }

                OutlinedTextField(
                    value = stationCode,
                    onValueChange = { stationCode = it },
                    label = { Text("İstasyon Kodu (örn: TBK-01)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = formationName,
                    onValueChange = { formationName = it },
                    label = { Text("Formasyon Adı") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = lithology,
                    onValueChange = { lithology = it },
                    label = { Text("Kayaç Türü / Litoloji") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notlar") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(stationCode, strikeVal, dipVal, structureType, formationName, lithology, notes)
            }) {
                Text("Haritaya Ekle")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("İptal") }
        }
    )
}
