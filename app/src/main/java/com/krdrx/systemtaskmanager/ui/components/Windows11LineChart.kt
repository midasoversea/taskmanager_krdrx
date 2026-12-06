package com.krdrx.systemtaskmanager.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

@Composable
fun Windows11LineChart(
    points: List<Float>,
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    emptyMessage: String = "Menunggu mesin monitoring aktif (Phase 2)"
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(190.dp)
            .border(1.dp, gridColor, MaterialTheme.shapes.small)
            .padding(8.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val width = size.width
            val height = size.height
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)

            for (i in 0..10) {
                val y = height * (i / 10f)
                drawLine(
                    color = gridColor.copy(alpha = if (i == 0 || i == 10) 0.9f else 0.5f),
                    start = Offset(0f, y),
                    end = Offset(width, y),
                    strokeWidth = if (i == 10) 2f else 1f,
                    pathEffect = if (i == 10) null else dashEffect
                )
            }

            val verticalCols = 6
            for (c in 1 until verticalCols) {
                val x = width * (c / verticalCols.toFloat())
                drawLine(
                    color = gridColor.copy(alpha = 0.4f),
                    start = Offset(x, 0f),
                    end = Offset(x, height),
                    strokeWidth = 1f,
                    pathEffect = dashEffect
                )
            }

            if (points.size >= 2) {
                val strokePath = Path()
                val fillPath = Path()
                val stepX = width / (points.size - 1).coerceAtLeast(1)

                points.forEachIndexed { index, rawVal ->
                    val clamped = rawVal.coerceIn(0f, 100f)
                    val x = index * stepX
                    val y = height - (clamped / 100f) * height
                    if (index == 0) {
                        strokePath.moveTo(x, y)
                        fillPath.moveTo(x, height)
                        fillPath.lineTo(x, y)
                    } else {
                        strokePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                }
                fillPath.lineTo(width, height)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(accentColor.copy(alpha = 0.28f), accentColor.copy(alpha = 0.02f))
                    )
                )
                drawPath(
                    path = strokePath,
                    color = accentColor,
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }

        if (points.isEmpty()) {
            Text(
                text = emptyMessage,
                style = MaterialTheme.typography.labelMedium,
                color = labelColor,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}
