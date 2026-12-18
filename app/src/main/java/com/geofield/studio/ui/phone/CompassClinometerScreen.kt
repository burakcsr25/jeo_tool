package com.geofield.studio.ui.phone

import android.Manifest
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.geofield.studio.sensors.SensorAccuracyLevel
import com.geofield.studio.ui.common.BeddingSymbolCanvas
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun CompassClinometerScreen(
    fallbackMapLat: Double,
    fallbackMapLon: Double,
    viewModel: CompassViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    var showSaveDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    val locationPermissions = rememberMultiplePermissionsState(
        listOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
    )

    LaunchedEffect(locationPermissions.allPermissionsGranted) {
        if (locationPermissions.allPermissionsGranted) {
            viewModel.startLocationTracking()
        } else {
            locationPermissions.launchMultiplePermissionRequest()
        }
    }

    LaunchedEffect(state.saveSuccessMessage) {
        val msg = state.saveSuccessMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSaveMessage()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SnackbarHost(hostState = snackbarHostState)

        // Ana Türkiye Tabaka Gösterimi: Örn. K20B/40KD
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = state.attitude.compactNotation,
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(Modifier.height(4.dp))
                val statusText = when {
                    state.isHeld -> "ÖLÇÜM DONDURULDU (KAYDA HAZIR)"
                    state.reading.isStable -> "ÖLÇÜM KARARLI"
                    else -> "TELEFONU TABAKA YÜZEYİNE YASLAYIN..."
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (state.reading.isStable || state.isHeld) {
                        Color(0xFF1B5E20)
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    }
                )
            }
        }

        // Dinamik Tabaka Konum Şekli (Ölçüme göre anlık döner)
        BeddingSymbolCanvas(
            strikeRhrDeg = state.attitude.strikeRhrDeg,
            dipDeg = state.attitude.dipDeg,
            dipDirectionDeg = state.attitude.dipDirectionDeg
        )

        // Detaylı Yapısal Veriler Kartı
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Detaylı Yapısal Veriler", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                DetailRow("Doğrultu (RHR / Dörtlük)", "${state.attitude.strikeRhrDeg.roundToInt()}° (${state.attitude.strikeQuadrant})")
                DetailRow("Eğim Açısı (Dip)", "${state.attitude.dipDeg.roundToInt()}°")
                DetailRow("Eğim Yönü (Dip Direction)", "${state.attitude.dipDirectionDeg.roundToInt()}°")
                DetailRow("Manyetik Sapma", String.format(Locale.US, "+%.1f° E", state.reading.declinationDeg))
                DetailRow(
                    "Pusula Kalibrasyonu",
                    when (state.reading.accuracy) {
                        SensorAccuracyLevel.HIGH -> "Yüksek"
                        SensorAccuracyLevel.MEDIUM -> "Orta"
                        SensorAccuracyLevel.LOW -> "Düşük (8 Çizin)"
                        SensorAccuracyLevel.UNRELIABLE -> "Güvenilmez (8 Çizin)"
                    }
                )
            }
        }

        // UTM Grid Koordinat Kartı
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("UTM Grid Koordinatı", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.clickable { viewModel.toggleDatum() }
                    ) {
                        Text(
                            text = "${state.activeDatum.name} • Zone ${state.gpsCoordinate?.utmZone ?: 36}N",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                val coord = state.gpsCoordinate
                if (coord != null) {
                    DetailRow("Pafta 3 Haneli Grid", "${coord.shortGridEasting} / ${coord.shortGridNorthing}")
                    DetailRow("Sağa (Easting)", "${coord.easting.roundToLong()} m")
                    DetailRow("Yukarı (Northing)", "${coord.northing.roundToLong()} m")
                    DetailRow("Kot (Yükseklik)", "${coord.elevationMeters.roundToInt()} m (GPS ±${state.gpsAccuracyMeters?.roundToInt() ?: "-"} m)")
                } else {
                    Text(
                        text = "GPS sinyali bekleniyor (Kayıtta harita merkezi kullanılacak).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Dondur & Kaydet Butonları
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FilledTonalButton(
                onClick = viewModel::toggleHold,
                modifier = Modifier.weight(1f)
            ) {
                Icon(if (state.isHeld) Icons.Default.LockOpen else Icons.Default.Lock, contentDescription = null)
                Text(if (state.isHeld) " Serbest Bırak" else " Dondur (Hold)")
            }

            Button(
                onClick = { showSaveDialog = true },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Text(" Ölçümü Kaydet")
            }
        }
    }

    if (showSaveDialog) {
        QuickMeasurementSheet(
            attitude = state.attitude,
            onDismiss = { showSaveDialog = false },
            onSave = { code, type, form, lith, notes ->
                viewModel.saveMeasurement(
                    stationCode = code,
                    structureType = type,
                    formationName = form,
                    lithology = lith,
                    notes = notes,
                    fallbackLat = fallbackMapLat,
                    fallbackLon = fallbackMapLon
                )
            }
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace)
    }
}
