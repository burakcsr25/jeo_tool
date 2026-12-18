package com.geofield.studio.ui.tablet

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.geofield.studio.data.local.entity.VectorFeatureEntity
import com.geofield.studio.domain.model.CrossSectionProfile
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun ElevationProfilePanel(
    profile: CrossSectionProfile?,
    verticalExaggeration: Float,
    isLoading: Boolean,
    isSaved: Boolean,
    savedCrossSections: List<VectorFeatureEntity>,
    onStartAddCrossSection: () -> Unit,
    onSaveCrossSection: () -> Unit,
    onOpenSavedCrossSection: (VectorFeatureEntity) -> Unit,
    onDeleteSavedCrossSection: (VectorFeatureEntity) -> Unit,
    onChangeVerticalExaggeration: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Kesit Ekle Butonu
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onStartAddCrossSection,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.AddLocationAlt, contentDescription = null)
                Text(" Kesit Ekle (A - B Seç)")
            }

            if (profile != null && !isLoading && !isSaved) {
                FilledTonalButton(onClick = onSaveCrossSection) {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Text(" Kaydet")
                }
            }
        }

        if (isLoading) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(modifier = Modifier.padding(end = 12.dp))
                Text("A-B hattı yükseklikleri alınıyor...", style = MaterialTheme.typography.bodyMedium)
            }
        } else if (profile == null) {
            Text(
                text = "Haritada iki nokta (A ve B) seçerek topoğrafik kesit profilini çıkarabilir, kaydedip daha sonra haritadan veya aşağıdaki listeden tekrar açabilirsiniz.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            // Dikey Abartı Seçimi
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Dikey Abartı:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(1f, 2f, 3f, 5f).forEach { ve ->
                        FilterChip(
                            selected = verticalExaggeration == ve,
                            onClick = { onChangeVerticalExaggeration(ve) },
                            label = { Text("${ve.toInt()}x") }
                        )
                    }
                }
            }

            // Kesit Özet Bilgileri
            val distStr = if (profile.totalLengthMeters >= 1000.0) {
                String.format(Locale.US, "%.2f km", profile.totalLengthMeters / 1000.0)
            } else {
                "${profile.totalLengthMeters.roundToInt()} m"
            }
            val startElev = profile.samples.firstOrNull()?.elevationMeters?.roundToInt() ?: 0
            val endElev = profile.samples.lastOrNull()?.elevationMeters?.roundToInt() ?: 0

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "Uzunluk: $distStr  •  Yön: ${profile.sectionTrendDeg.roundToInt()}°",
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "A Kotu: $startElev m  •  B Kotu: $endElev m  (Min ${profile.minElevationMeters.roundToInt()} / Maks ${profile.maxElevationMeters.roundToInt()} m)",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace
                    )
                    if (profile.elevationSourceLabel.isNotBlank()) {
                        Text(
                            text = "Kaynak: ${profile.elevationSourceLabel}${if (isSaved) " • Kayıtlı" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Yükseklik Profili Grafiği (Kot eksenli)
            val lineColor = MaterialTheme.colorScheme.primary
            val fillColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
            val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
            val textColorInt = android.graphics.Color.argb(
                220,
                (MaterialTheme.colorScheme.onSurface.red * 255).toInt(),
                (MaterialTheme.colorScheme.onSurface.green * 255).toInt(),
                (MaterialTheme.colorScheme.onSurface.blue * 255).toInt()
            )

            Surface(
                shape = MaterialTheme.shapes.medium,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .padding(8.dp)
                ) {
                    val leftMargin = 42.dp.toPx()
                    val bottomMargin = 20.dp.toPx()
                    val w = (size.width - leftMargin).coerceAtLeast(10f)
                    val h = (size.height - bottomMargin).coerceAtLeast(10f)
                    val samples = profile.samples
                    if (samples.size < 2) return@Canvas

                    val minE = profile.minElevationMeters
                    val rawSpan = (profile.maxElevationMeters - minE).coerceAtLeast(10.0)
                    val maxDisplayElev = minE + rawSpan

                    val textPaint = android.graphics.Paint().apply {
                        color = textColorInt
                        textSize = 10.dp.toPx()
                        isAntiAlias = true
                    }

                    // Yatay kot çizgileri ve metre etiketleri
                    for (i in 0..3) {
                        val frac = i / 3f
                        val y = h * (1f - frac)
                        val elevLabel = (minE + rawSpan * frac).roundToInt()
                        drawLine(gridColor, Offset(leftMargin, y), Offset(leftMargin + w, y), strokeWidth = 1.dp.toPx())
                        drawContext.canvas.nativeCanvas.drawText("${elevLabel}m", 0f, y + 4.dp.toPx(), textPaint)
                    }

                    val strokePath = Path()
                    val fillPath = Path()
                    val veScale = verticalExaggeration.coerceAtLeast(1f)

                    samples.forEachIndexed { idx, s ->
                        val x = leftMargin + ((s.distanceMeters / profile.totalLengthMeters.coerceAtLeast(1.0)) * w).toFloat()
                        val normY = (((s.elevationMeters - minE) / (maxDisplayElev - minE)) * (0.35 + 0.55 * (veScale / 5f).coerceIn(0.2f, 1f)))
                            .coerceIn(0.0, 0.95)
                        val y = (h * (1.0 - normY) - 2.dp.toPx()).toFloat().coerceIn(2f, h)
                        if (idx == 0) {
                            strokePath.moveTo(x, y)
                            fillPath.moveTo(x, h)
                            fillPath.lineTo(x, y)
                        } else {
                            strokePath.lineTo(x, y)
                            fillPath.lineTo(x, y)
                        }
                    }
                    fillPath.lineTo(leftMargin + w, h)
                    fillPath.close()

                    drawPath(fillPath, color = fillColor)
                    drawPath(strokePath, color = lineColor, style = Stroke(width = 2.5.dp.toPx()))

                    // A ve B eksen etiketleri
                    drawContext.canvas.nativeCanvas.drawText("A", leftMargin, size.height - 2.dp.toPx(), textPaint)
                    drawContext.canvas.nativeCanvas.drawText("B ($distStr)", leftMargin + w - 48.dp.toPx(), size.height - 2.dp.toPx(), textPaint)
                }
            }
        }

        // Kayıtlı Kesitler Listesi
        if (savedCrossSections.isNotEmpty()) {
            HorizontalDivider()
            Text(
                text = "Kayıtlı Kesitler (${savedCrossSections.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                savedCrossSections.forEach { feat ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenSavedCrossSection(feat) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = feat.name,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onDeleteSavedCrossSection(feat) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Kesiti Sil")
                            }
                        }
                    }
                }
            }
        }
    }
}
