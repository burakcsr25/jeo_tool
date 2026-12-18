package com.geofield.studio.ui.tablet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Pentagon
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.UnfoldLess
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun StylusDrawingToolbar(
    drawingMode: DrawingToolMode,
    palmRejectionEnabled: Boolean,
    showAnalysisPanel: Boolean,
    isCompactIconsOnly: Boolean,
    onToggleCompact: () -> Unit,
    onSelectMode: (DrawingToolMode) -> Unit,
    onTogglePalmRejection: () -> Unit,
    onToggleAnalysisPanel: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        tonalElevation = 4.dp,
        shadowElevation = 4.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ToolButton(
                selected = drawingMode == DrawingToolMode.PAN_NAVIGATE,
                icon = Icons.Default.PanTool,
                label = "Gezin",
                iconOnly = isCompactIconsOnly,
                onClick = { onSelectMode(DrawingToolMode.PAN_NAVIGATE) }
            )
            ToolButton(
                selected = drawingMode == DrawingToolMode.DRAW_FORMATION_POLYGON,
                icon = Icons.Default.Pentagon,
                label = "Formasyon",
                iconOnly = isCompactIconsOnly,
                onClick = { onSelectMode(DrawingToolMode.DRAW_FORMATION_POLYGON) }
            )
            ToolButton(
                selected = drawingMode == DrawingToolMode.DRAW_FAULT_LINE,
                icon = Icons.Default.Gesture,
                label = "Fay",
                iconOnly = isCompactIconsOnly,
                onClick = { onSelectMode(DrawingToolMode.DRAW_FAULT_LINE) }
            )
            ToolButton(
                selected = drawingMode == DrawingToolMode.DRAW_CROSS_SECTION,
                icon = Icons.Default.Timeline,
                label = "Kesit Ekle",
                iconOnly = isCompactIconsOnly,
                onClick = { onSelectMode(DrawingToolMode.DRAW_CROSS_SECTION) }
            )
            ToolButton(
                selected = drawingMode == DrawingToolMode.MEASURE_DISTANCE,
                icon = Icons.Default.Straighten,
                label = "Cetvel",
                iconOnly = isCompactIconsOnly,
                onClick = { onSelectMode(DrawingToolMode.MEASURE_DISTANCE) }
            )
            ToolButton(
                selected = drawingMode == DrawingToolMode.ADD_BEDDING_POINT,
                icon = Icons.Default.AddLocationAlt,
                label = "Tabaka",
                iconOnly = isCompactIconsOnly,
                onClick = { onSelectMode(DrawingToolMode.ADD_BEDDING_POINT) }
            )
            ToolButton(
                selected = palmRejectionEnabled,
                icon = Icons.Default.Create,
                label = if (palmRejectionEnabled) "Kalem" else "Parmak",
                iconOnly = isCompactIconsOnly,
                onClick = onTogglePalmRejection
            )
            ToolButton(
                selected = showAnalysisPanel,
                icon = Icons.Default.Analytics,
                label = "Analiz",
                iconOnly = isCompactIconsOnly,
                onClick = onToggleAnalysisPanel
            )

            // Küçült / Büyüt (Sadece İkonlar <-> İkon + Yazı)
            IconButton(
                onClick = onToggleCompact,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = if (isCompactIconsOnly) Icons.Default.UnfoldMore else Icons.Default.UnfoldLess,
                    contentDescription = if (isCompactIconsOnly) "Araç Çubuğunu Büyüt" else "Araç Çubuğunu Küçült",
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ToolButton(
    selected: Boolean,
    icon: ImageVector,
    label: String,
    iconOnly: Boolean,
    onClick: () -> Unit
) {
    if (iconOnly) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.size(34.dp),
            colors = if (selected) {
                IconButtonDefaults.iconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            } else {
                IconButtonDefaults.iconButtonColors()
            }
        ) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp))
        }
    } else {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(8.dp),
            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    icon,
                    contentDescription = label,
                    modifier = Modifier.size(15.dp),
                    tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = label,
                    fontSize = 11.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
