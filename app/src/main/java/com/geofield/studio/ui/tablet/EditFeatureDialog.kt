package com.geofield.studio.ui.tablet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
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
import com.geofield.studio.data.local.entity.MeasurementEntity
import com.geofield.studio.data.local.entity.VectorFeatureEntity

@Composable
fun EditVectorFeatureDialog(
    feature: VectorFeatureEntity,
    onDismiss: () -> Unit,
    onSave: (name: String, formationAge: String?) -> Unit,
    onMoveOnMap: () -> Unit,
    onDelete: () -> Unit
) {
    var name by remember { mutableStateOf(feature.name) }
    var age by remember { mutableStateOf(feature.formationAge ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Çizimi Düzenle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Ad / Formasyon") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = age,
                    onValueChange = { age = it },
                    label = { Text("Jeolojik Yaş (isteğe bağlı)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilledTonalButton(onClick = onMoveOnMap, modifier = Modifier.weight(1f)) {
                        Text("Haritada Taşı")
                    }
                    TextButton(onClick = onDelete) {
                        Text("Sil")
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name, age) }) {
                Text("Kaydet")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("İptal") }
        }
    )
}

@Composable
fun EditMeasurementDialog(
    measurement: MeasurementEntity,
    onDismiss: () -> Unit,
    onSave: (stationCode: String, formation: String, lithology: String) -> Unit,
    onMoveOnMap: () -> Unit,
    onDelete: () -> Unit
) {
    var code by remember { mutableStateOf(measurement.stationCode) }
    var formation by remember { mutableStateOf(measurement.formationName) }
    var lithology by remember { mutableStateOf(measurement.lithology) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ölçümü Düzenle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("İstasyon Kodu") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = formation,
                    onValueChange = { formation = it },
                    label = { Text("Formasyon") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = lithology,
                    onValueChange = { lithology = it },
                    label = { Text("Litoloji") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilledTonalButton(onClick = onMoveOnMap, modifier = Modifier.weight(1f)) {
                        Text("Haritada Taşı")
                    }
                    TextButton(onClick = onDelete) {
                        Text("Sil")
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(code, formation, lithology) }) {
                Text("Kaydet")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("İptal") }
        }
    )
}
