package com.geofield.studio.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.geofield.studio.geology_engine.DatumType
import kotlin.math.floor

private enum class CoordInputMode {
    UTM_FULL,
    UTM_SHORT_GRID,
    WGS84_DECIMAL,
    WGS84_DMS
}

/**
 * Rakamları otomatik olarak kilometre ve metre (son 3 hane) arasına boşluk koyarak gösterir.
 * Örn: "645735" -> "645 735", "4294960" -> "4294 960", "45735" -> "45 735"
 */
private class KmMeterVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        if (raw.length <= 3) {
            return TransformedText(text, OffsetMapping.Identity)
        }
        val splitIndex = raw.length - 3
        val formatted = raw.substring(0, splitIndex) + " " + raw.substring(splitIndex)
        val offsetMapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                return if (offset <= splitIndex) offset else offset + 1
            }

            override fun transformedToOriginal(offset: Int): Int {
                return if (offset <= splitIndex) offset else (offset - 1).coerceAtLeast(0)
            }
        }
        return TransformedText(AnnotatedString(formatted), offsetMapping)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GoToCoordinateDialog(
    defaultZone: Int,
    currentEasting: Double,
    currentNorthing: Double,
    onDismiss: () -> Unit,
    onGoToWgs84: (lat: Double, lon: Double) -> Unit,
    onGoToUtm: (easting: Double, northing: Double, zone: Int, datum: DatumType) -> Unit
) {
    var mode by remember { mutableStateOf(CoordInputMode.UTM_FULL) }
    var selectedDatum by remember { mutableStateOf(DatumType.ED50) }
    var zoneText by remember { mutableStateOf(defaultZone.toString()) }

    // UTM Tam ve Kısa Grid alanları (sadece rakam saklar, görselde otomatik boşluklu)
    var eastingDigits by remember { mutableStateOf("") }
    var northingDigits by remember { mutableStateOf("") }

    // WGS84 Ondalık
    var latDecimal by remember { mutableStateOf("") }
    var lonDecimal by remember { mutableStateOf("") }

    // WGS84 DMS (Derece - Dakika - Saniye)
    var latDeg by remember { mutableStateOf("") }
    var latMin by remember { mutableStateOf("") }
    var latSec by remember { mutableStateOf("") }
    var lonDeg by remember { mutableStateOf("") }
    var lonMin by remember { mutableStateOf("") }
    var lonSec by remember { mutableStateOf("") }

    var errorText by remember { mutableStateOf<String?>(null) }
    val kmMeterTransformation = remember { KmMeterVisualTransformation() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Koordinata Git") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = mode == CoordInputMode.UTM_FULL,
                        onClick = { mode = CoordInputMode.UTM_FULL; errorText = null },
                        label = { Text("Tam UTM") }
                    )
                    FilterChip(
                        selected = mode == CoordInputMode.UTM_SHORT_GRID,
                        onClick = { mode = CoordInputMode.UTM_SHORT_GRID; errorText = null },
                        label = { Text("Pafta (5 Hane)") }
                    )
                    FilterChip(
                        selected = mode == CoordInputMode.WGS84_DECIMAL,
                        onClick = { mode = CoordInputMode.WGS84_DECIMAL; errorText = null },
                        label = { Text("Ondalık") }
                    )
                    FilterChip(
                        selected = mode == CoordInputMode.WGS84_DMS,
                        onClick = { mode = CoordInputMode.WGS84_DMS; errorText = null },
                        label = { Text("Derece (DMS)") }
                    )
                }

                if (mode == CoordInputMode.UTM_FULL || mode == CoordInputMode.UTM_SHORT_GRID) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = selectedDatum == DatumType.ED50,
                            onClick = { selectedDatum = DatumType.ED50 },
                            label = { Text("ED50") }
                        )
                        FilterChip(
                            selected = selectedDatum == DatumType.WGS84,
                            onClick = { selectedDatum = DatumType.WGS84 },
                            label = { Text("WGS84") }
                        )
                        OutlinedTextField(
                            value = zoneText,
                            onValueChange = { zoneText = it.filter(Char::isDigit).take(2) },
                            label = { Text("Zone") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    val maxDigits = if (mode == CoordInputMode.UTM_SHORT_GRID) 5 else 7
                    OutlinedTextField(
                        value = eastingDigits,
                        onValueChange = { eastingDigits = it.filter(Char::isDigit).take(maxDigits) },
                        label = {
                            Text(
                                if (mode == CoordInputMode.UTM_SHORT_GRID) {
                                    "Sağa Pafta (örn: 45 735)"
                                } else {
                                    "Sağa / Easting (örn: 645 735)"
                                }
                            )
                        },
                        visualTransformation = kmMeterTransformation,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = northingDigits,
                        onValueChange = { northingDigits = it.filter(Char::isDigit).take(maxDigits) },
                        label = {
                            Text(
                                if (mode == CoordInputMode.UTM_SHORT_GRID) {
                                    "Yukarı Pafta (örn: 94 960)"
                                } else {
                                    "Yukarı / Northing (örn: 4294 960)"
                                }
                            )
                        },
                        visualTransformation = kmMeterTransformation,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else if (mode == CoordInputMode.WGS84_DECIMAL) {
                    OutlinedTextField(
                        value = latDecimal,
                        onValueChange = { latDecimal = it },
                        label = { Text("Enlem (örn: 38.78977)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = lonDecimal,
                        onValueChange = { lonDecimal = it },
                        label = { Text("Boylam (örn: 34.67759)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Text("Enlem (Kuzey / N):", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = latDeg,
                            onValueChange = { latDeg = it.filter(Char::isDigit).take(2) },
                            label = { Text("Der°") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = latMin,
                            onValueChange = { latMin = it.filter(Char::isDigit).take(2) },
                            label = { Text("Dak'") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = latSec,
                            onValueChange = { latSec = it },
                            label = { Text("San\"") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1.2f)
                        )
                    }

                    Text("Boylam (Doğu / E):", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = lonDeg,
                            onValueChange = { lonDeg = it.filter(Char::isDigit).take(2) },
                            label = { Text("Der°") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = lonMin,
                            onValueChange = { lonMin = it.filter(Char::isDigit).take(2) },
                            label = { Text("Dak'") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = lonSec,
                            onValueChange = { lonSec = it },
                            label = { Text("San\"") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1.2f)
                        )
                    }
                }

                errorText?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when (mode) {
                    CoordInputMode.UTM_FULL -> {
                        val zone = zoneText.toIntOrNull()
                        val e = eastingDigits.toDoubleOrNull()
                        val n = northingDigits.toDoubleOrNull()
                        if (zone == null || zone !in 30..42 || e == null || n == null) {
                            errorText = "Geçerli Zone (35-38), Sağa ve Yukarı metre değeri giriniz."
                            return@TextButton
                        }
                        onGoToUtm(e, n, zone, selectedDatum)
                    }
                    CoordInputMode.UTM_SHORT_GRID -> {
                        val zone = zoneText.toIntOrNull()
                        val eShort = eastingDigits.toDoubleOrNull()
                        val nShort = northingDigits.toDoubleOrNull()
                        if (zone == null || zone !in 30..42 || eShort == null || nShort == null ||
                            eastingDigits.length != 5 || northingDigits.length != 5
                        ) {
                            errorText = "Pafta için 5 haneli Sağa ve Yukarı (örn: 45735) giriniz."
                            return@TextButton
                        }
                        val eBase = floor(currentEasting / 100_000.0) * 100_000.0
                        val nBase = floor(currentNorthing / 100_000.0) * 100_000.0
                        onGoToUtm(eBase + eShort, nBase + nShort, zone, selectedDatum)
                    }
                    CoordInputMode.WGS84_DECIMAL -> {
                        val lat = latDecimal.replace(',', '.').toDoubleOrNull()
                        val lon = lonDecimal.replace(',', '.').toDoubleOrNull()
                        if (lat == null || lon == null) {
                            errorText = "Geçerli enlem ve boylam giriniz."
                            return@TextButton
                        }
                        onGoToWgs84(lat, lon)
                    }
                    CoordInputMode.WGS84_DMS -> {
                        val d1 = latDeg.toDoubleOrNull()
                        val m1 = latMin.toDoubleOrNull() ?: 0.0
                        val s1 = latSec.replace(',', '.').toDoubleOrNull() ?: 0.0
                        val d2 = lonDeg.toDoubleOrNull()
                        val m2 = lonMin.toDoubleOrNull() ?: 0.0
                        val s2 = lonSec.replace(',', '.').toDoubleOrNull() ?: 0.0
                        if (d1 == null || d2 == null) {
                            errorText = "Enlem ve boylam derece değerlerini giriniz."
                            return@TextButton
                        }
                        onGoToWgs84(d1 + m1 / 60.0 + s1 / 3600.0, d2 + m2 / 60.0 + s2 / 3600.0)
                    }
                }
                onDismiss()
            }) {
                Text("Haritada Göster")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("İptal") }
        }
    )
}
