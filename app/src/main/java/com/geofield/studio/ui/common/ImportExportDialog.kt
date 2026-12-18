package com.geofield.studio.ui.common

import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.geofield.studio.ui.tablet.TabletAnalysisViewModel
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun ImportExportDialog(
    tabletViewModel: TabletAnalysisViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val count = tabletViewModel.importLayerFromUri(uri)
                statusMessage = if (count > 0) {
                    "$count adet çizim katman olarak içe aktarıldı."
                } else {
                    "Dosyada içe aktarılacak poligon/çizgi bulunamadı."
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Veri İçe / Dışa Aktarma") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Dışa Aktar ve Paylaş", style = MaterialTheme.typography.titleSmall)

                Button(
                    onClick = {
                        scope.launch {
                            val file = tabletViewModel.exportKmz()
                            shareFile(context, file, "application/vnd.google-earth.kmz")
                            statusMessage = "KMZ hazırlandı: ${file.name}"
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("KMZ (Google Earth Pro • Sembollü)")
                }

                FilledTonalButton(
                    onClick = {
                        scope.launch {
                            val file = tabletViewModel.exportGeoJson()
                            shareFile(context, file, "application/geo+json")
                            statusMessage = "GeoJSON hazırlandı: ${file.name}"
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("GeoJSON (QGIS Uyumlu)")
                }

                FilledTonalButton(
                    onClick = {
                        scope.launch {
                            val file = tabletViewModel.exportCsv()
                            shareFile(context, file, "text/csv")
                            statusMessage = "CSV (Excel) hazırlandı: ${file.name}"
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("CSV (Excel Tablosu)")
                }

                HorizontalDivider()

                Text("Bilgisayardan Katman Yükle", style = MaterialTheme.typography.titleSmall)
                FilledTonalButton(
                    onClick = { importLauncher.launch(arrayOf("*/*")) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("KML / KMZ / GeoJSON İçe Aktar")
                }

                statusMessage?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Kapat") }
        }
    )
}

private fun shareFile(context: Context, file: File, mimeType: String) {
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file
    )
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Veriyi Paylaş / Kaydet"))
}
