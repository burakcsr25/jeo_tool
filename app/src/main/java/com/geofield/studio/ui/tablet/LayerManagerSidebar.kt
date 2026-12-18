package com.geofield.studio.ui.tablet

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.geofield.studio.data.local.entity.MapLayerEntity
import com.geofield.studio.data.local.entity.MeasurementEntity
import com.geofield.studio.data.local.entity.VectorFeatureEntity
import com.geofield.studio.data.map.BasemapSource
import com.geofield.studio.domain.model.LatLonAlt
import com.geofield.studio.geology_engine.TurkishAttitudeFormatter
import kotlinx.serialization.json.Json

@Composable
fun LayerManagerSidebar(
    selectedBasemap: BasemapSource,
    isOfflineActive: Boolean,
    layers: List<MapLayerEntity>,
    vectorFeatures: List<VectorFeatureEntity>,
    measurements: List<MeasurementEntity>,
    onSelectBasemap: (BasemapSource) -> Unit,
    onToggleVisibility: (MapLayerEntity) -> Unit,
    onDeleteLayer: (MapLayerEntity) -> Unit,
    onEditFeature: (VectorFeatureEntity) -> Unit,
    onDeleteFeature: (VectorFeatureEntity) -> Unit,
    onEditMeasurement: (MeasurementEntity) -> Unit,
    onDeleteMeasurement: (MeasurementEntity) -> Unit,
    onFlyToCoordinate: (lat: Double, lon: Double) -> Unit,
    onAddLayer: (name: String, type: String, colorHex: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddDialog by remember { mutableStateOf(false) }
    val json = remember { Json { ignoreUnknownKeys = true } }

    Surface(
        modifier = modifier
            .width(280.dp)
            .fillMaxHeight(),
        tonalElevation = 3.dp,
        shadowElevation = 4.dp
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Katman Yöneticisi",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = { showAddDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = "Yeni Katman")
                }
            }

            Text(
                text = "${measurements.size} Ölçüm • ${vectorFeatures.size} Çizim (Tıkla -> Git)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                item(key = "basemap_section") {
                    Text(
                        text = "Harita Altlığı",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        BasemapSource.entries.forEach { source ->
                            val isSelected = !isOfflineActive && selectedBasemap == source
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectBasemap(source) }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { onSelectBasemap(source) },
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = source.displayName,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(start = 4.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                }

                items(layers, key = { "layer_${it.id}" }) { layer ->
                    val dotColor = runCatching {
                        Color(android.graphics.Color.parseColor(layer.strokeColorHex))
                    }.getOrDefault(MaterialTheme.colorScheme.primary)
                    val layerFeatures = vectorFeatures.filter { it.layerId == layer.id }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 8.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .background(dotColor, CircleShape)
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(start = 8.dp)
                                ) {
                                    Text(
                                        text = "${layer.name} (${layerFeatures.size})",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onToggleVisibility(layer) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = if (layer.isVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                        contentDescription = "Görünürlük",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteLayer(layer) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Katmanı Sil",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        layerFeatures.forEach { feature ->
                            val center = remember(feature.coordinatesJson) {
                                val pts = runCatching {
                                    json.decodeFromString<List<LatLonAlt>>(feature.coordinatesJson)
                                }.getOrDefault(emptyList())
                                if (pts.isNotEmpty()) {
                                    val avgLat = pts.map { it.lat }.average()
                                    val avgLon = pts.map { it.lon }.average()
                                    avgLat to avgLon
                                } else null
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp)
                                    .clickable(enabled = center != null) {
                                        center?.let { onFlyToCoordinate(it.first, it.second) }
                                    }
                                    .padding(vertical = 3.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.LocationOn,
                                    contentDescription = null,
                                    tint = dotColor,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = feature.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 6.dp)
                                )
                                IconButton(
                                    onClick = { onEditFeature(feature) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Edit,
                                        contentDescription = "Çizimi Düzenle",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteFeature(feature) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Çizimi Sil",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (measurements.isNotEmpty()) {
                    item(key = "measurements_header") {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Text(
                            text = "Ölçüm Noktaları (${measurements.size})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(measurements, key = { "meas_${it.id}" }) { m ->
                        val att = TurkishAttitudeFormatter.format(m.strikeDeg, m.dipDeg)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onFlyToCoordinate(m.latitudeWgs84, m.longitudeWgs84) }
                                .padding(vertical = 4.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${m.stationCode} • ${att.compactNotation}",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 6.dp)
                            )
                            IconButton(
                                onClick = { onEditMeasurement(m) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = "Ölçümü Düzenle",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            IconButton(
                                onClick = { onDeleteMeasurement(m) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Ölçümü Sil",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Yeni Jeoloji Katmanı") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Katman Adı (örn: Miyosen Kireçtaşı)") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) {
                        onAddLayer(name.trim(), "FORMATION_POLYGON", "#2E7D32")
                        showAddDialog = false
                    }
                }) { Text("Ekle") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("İptal") }
            }
        )
    }
}
