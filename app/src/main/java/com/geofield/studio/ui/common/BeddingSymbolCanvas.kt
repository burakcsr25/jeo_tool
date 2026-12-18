package com.geofield.studio.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Ölçülen doğrultu (RHR) ve eğim açısına göre dinamik olarak dönen
 * standart jeolojik tabaka/fay konum sembolü ve pusula gülü.
 */
@Composable
fun BeddingSymbolCanvas(
    strikeRhrDeg: Double,
    dipDeg: Double,
    dipDirectionDeg: Double,
    modifier: Modifier = Modifier.size(210.dp),
    symbolColor: Color = MaterialTheme.colorScheme.primary,
    ringColor: Color = MaterialTheme.colorScheme.outline
) {
    val labelColorInt = android.graphics.Color.argb(
        (MaterialTheme.colorScheme.onSurface.alpha * 255).toInt(),
        (MaterialTheme.colorScheme.onSurface.red * 255).toInt(),
        (MaterialTheme.colorScheme.onSurface.green * 255).toInt(),
        (MaterialTheme.colorScheme.onSurface.blue * 255).toInt()
    )

    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val radius = size.minDimension * 0.40f

        // Dış pusula halkası
        drawCircle(
            color = ringColor.copy(alpha = 0.45f),
            radius = radius,
            center = Offset(cx, cy),
            style = Stroke(width = 2.dp.toPx())
        )

        // K, D, G, B yön harfleri
        val paint = android.graphics.Paint().apply {
            color = labelColorInt
            textSize = 13.dp.toPx()
            textAlign = android.graphics.Paint.Align.CENTER
            isFakeBoldText = true
            isAntiAlias = true
        }
        drawContext.canvas.nativeCanvas.apply {
            drawText("K", cx, cy - radius - 8.dp.toPx(), paint)
            drawText("G", cx, cy + radius + 16.dp.toPx(), paint)
            drawText("D", cx + radius + 13.dp.toPx(), cy + 5.dp.toPx(), paint)
            drawText("B", cx - radius - 13.dp.toPx(), cy + 5.dp.toPx(), paint)
        }

        val dipInt = dipDeg.roundToInt()
        val strikeLen = radius * 0.72f
        val tickLen = radius * 0.28f

        // Harita/Ekran koordinatında 0° Kuzey (-Y), 90° Doğu (+X)
        val strikeRad = Math.toRadians(strikeRhrDeg - 90.0)
        val sx = (cos(strikeRad) * strikeLen).toFloat()
        val sy = (sin(strikeRad) * strikeLen).toFloat()

        if (dipInt <= 1) {
            // Yatay tabaka sembolü (daire içinde artı)
            drawCircle(
                color = symbolColor,
                radius = radius * 0.30f,
                center = Offset(cx, cy),
                style = Stroke(width = 3.dp.toPx())
            )
            drawLine(symbolColor, Offset(cx - radius * 0.30f, cy), Offset(cx + radius * 0.30f, cy), strokeWidth = 3.dp.toPx())
            drawLine(symbolColor, Offset(cx, cy - radius * 0.30f), Offset(cx, cy + radius * 0.30f), strokeWidth = 3.dp.toPx())
        } else {
            // Doğrultu çizgisi
            drawLine(
                color = symbolColor,
                start = Offset(cx - sx, cy - sy),
                end = Offset(cx + sx, cy + sy),
                strokeWidth = 4.dp.toPx()
            )

            // Eğim yönü çentiği
            val dipRad = Math.toRadians(dipDirectionDeg - 90.0)
            val dx = (cos(dipRad) * tickLen).toFloat()
            val dy = (sin(dipRad) * tickLen).toFloat()

            drawLine(
                color = symbolColor,
                start = Offset(cx, cy),
                end = Offset(cx + dx, cy + dy),
                strokeWidth = 4.dp.toPx()
            )

            if (dipInt >= 89) {
                // Düşey tabaka: her iki tarafa çentik
                drawLine(
                    color = symbolColor,
                    start = Offset(cx, cy),
                    end = Offset(cx - dx, cy - dy),
                    strokeWidth = 4.dp.toPx()
                )
            }
        }
    }
}
