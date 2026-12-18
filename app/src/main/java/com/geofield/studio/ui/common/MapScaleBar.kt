package com.geofield.studio.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val NICE_DISTANCES_METERS = listOf(
    5, 10, 20, 25, 50, 100, 200, 250, 500,
    1_000, 2_000, 5_000, 10_000, 20_000, 50_000, 100_000, 200_000, 500_000
)

/**
 * Haritanın sağ alt köşesinde zoom ve enleme göre dinamik güncellenen metrik ölçek çubuğu.
 */
@Composable
fun MapScaleBar(
    metersPerDp: Double,
    modifier: Modifier = Modifier
) {
    if (metersPerDp <= 0.0) return

    val targetMaxDp = 110.0
    val maxMeters = targetMaxDp * metersPerDp
    val chosenMeters = NICE_DISTANCES_METERS.lastOrNull { it <= maxMeters } ?: NICE_DISTANCES_METERS.first()
    val barWidthDp = (chosenMeters / metersPerDp).coerceIn(36.0, 130.0).dp

    val label = if (chosenMeters >= 1000) {
        "${chosenMeters / 1000} km"
    } else {
        "$chosenMeters m"
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
        shadowElevation = 3.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurface
            )
            val lineColor = MaterialTheme.colorScheme.onSurface
            Row(verticalAlignment = Alignment.Bottom) {
                Box(modifier = Modifier.width(2.dp).height(6.dp).background(lineColor))
                Box(modifier = Modifier.width(barWidthDp).height(2.dp).background(lineColor))
                Box(modifier = Modifier.width(2.dp).height(6.dp).background(lineColor))
            }
        }
    }
}
