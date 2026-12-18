package com.geofield.studio.ui.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.geofield.studio.domain.model.StructureType
import com.geofield.studio.geology_engine.TurkishAttitudeDisplay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickMeasurementSheet(
    attitude: TurkishAttitudeDisplay,
    onDismiss: () -> Unit,
    onSave: (
        stationCode: String,
        structureType: StructureType,
        formationName: String,
        lithology: String,
        notes: String
    ) -> Unit
) {
    var stationCode by remember { mutableStateOf("") }
    var structureType by remember { mutableStateOf(StructureType.BEDDING) }
    var formationName by remember { mutableStateOf("") }
    var lithology by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    val labels = mapOf(
        StructureType.BEDDING to "Tabaka",
        StructureType.FAULT to "Fay",
        StructureType.FOLIATION to "Foliasyon",
        StructureType.JOINT to "Eklem"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ölçümü Kaydet • ${attitude.compactNotation}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    label = { Text("İstasyon Kodu (örn: IST-01)") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = formationName,
                    onValueChange = { formationName = it },
                    label = { Text("Formasyon Adı") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = lithology,
                    onValueChange = { lithology = it },
                    label = { Text("Kayaç Türü / Litoloji") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Saha Notları") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(stationCode, structureType, formationName, lithology, notes)
                onDismiss()
            }) {
                Text("GPS/UTM'e Kaydet")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("İptal") }
        }
    )
}
