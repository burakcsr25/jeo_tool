package com.geofield.studio.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import com.geofield.studio.data.local.entity.OfflineRegionEntity
import com.geofield.studio.data.map.OfflineDownloadProgress

@Composable
fun OfflineDownloadDialog(
    centerLat: Double,
    centerLon: Double,
    savedRegions: List<OfflineRegionEntity>,
    downloadProgress: OfflineDownloadProgress?,
    onStartDownload: (
        name: String,
        minLat: Double,
        maxLat: Double,
        minLon: Double,
        maxLon: Double,
        minZoom: Int,
        maxZoom: Int
    ) -> Unit,
    onSelectRegion: (OfflineRegionEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var regionName by remember { mutableStateOf("Saha_Bolgesi") }
    var radiusDegText by remember { mutableStateOf("0.04") } // ~4.4 km yarıçap
    var minZoomText by remember { mutableStateOf("11") }
    var maxZoomText by remember { mutableStateOf("15") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Çevrimdışı Harita Önbelleği (MBTiles)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = regionName,
                    onValueChange = { regionName = it },
                    label = { Text("Bölge Adı") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = minZoomText,
                        onValueChange = { minZoomText = it },
                        label = { Text("Min Zoom") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = maxZoomText,
                        onValueChange = { maxZoomText = it },
                        label = { Text("Max Zoom") },
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = radiusDegText,
                    onValueChange = { radiusDegText = it },
                    label = { Text("Alan Yarıçapı (Derece, 0.04 ≈ 4.4 km)") },
                    modifier = Modifier.fillMaxWidth()
                )

                if (downloadProgress != null) {
                    val ratio = if (downloadProgress.totalTiles > 0) {
                        downloadProgress.downloadedTiles.toFloat() / downloadProgress.totalTiles
                    } else 0f
                    LinearProgressIndicator(progress = { ratio }, modifier = Modifier.fillMaxWidth())
                    Text(
                        text = if (downloadProgress.isComplete) {
                            "İndirme tamamlandı (${downloadProgress.downloadedTiles} karo)."
                        } else {
                            "İndiriliyor: ${downloadProgress.downloadedTiles} / ${downloadProgress.totalTiles}"
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                if (savedRegions.isNotEmpty()) {
                    HorizontalDivider()
                    Text("Kayıtlı Çevrimdışı Bölgeler:", style = MaterialTheme.typography.labelMedium)
                    LazyColumn(modifier = Modifier.fillMaxWidth()) {
                        items(savedRegions.take(4)) { region ->
                            Text(
                                text = "• ${region.name} (Z${region.minZoom}-${region.maxZoom}, ${region.sizeBytes / 1024} KB)",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onSelectRegion(region)
                                        onDismiss()
                                    }
                                    .padding(vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val delta = radiusDegText.replace(',', '.').toDoubleOrNull() ?: 0.04
                val zMin = (minZoomText.toIntOrNull() ?: 11).coerceIn(5, 17)
                val zMax = (maxZoomText.toIntOrNull() ?: 15).coerceIn(zMin, 17)
                onStartDownload(
                    regionName.ifBlank { "Saha_Bolgesi" },
                    centerLat - delta,
                    centerLat + delta,
                    centerLon - delta,
                    centerLon + delta,
                    zMin,
                    zMax
                )
            }) {
                Text("Alanı İndir")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Kapat") }
        }
    )
}
