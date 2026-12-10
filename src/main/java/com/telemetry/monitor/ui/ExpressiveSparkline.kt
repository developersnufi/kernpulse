package com.telemetry.monitor.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

@Composable
fun ExpressiveSparkline(
    dataPoints: List<Float>,
    modifier: Modifier = Modifier,
    lineColor: Color,
    gradientBrush: Brush,
    showZeroLine: Boolean = false,
    zeroLineColor: Color = Color.Gray,
    showEndpointDot: Boolean = true
) {
    if (dataPoints.isEmpty()) return

    val minVal = dataPoints.minOrNull() ?: 0f
    val maxVal = dataPoints.maxOrNull() ?: 1f
    val minValue = if (showZeroLine) minVal.coerceAtMost(0f) else minVal
    val maxValue = if (showZeroLine) maxVal.coerceAtLeast(0f) else maxVal

    val isFlat = maxValue == minValue
    val range = if (isFlat) 1f else (maxValue - minValue)
    val surfaceColor = MaterialTheme.colorScheme.surface

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(110.dp)
    ) {
        val width = size.width
        val height = size.height
        val stepX = if (dataPoints.size > 1) width / (dataPoints.size - 1) else width

        if (showZeroLine && minValue < 0f && maxValue > 0f) {
            val zeroNormalizedY = 1f - ((0f - minValue) / range)
            val zeroY = zeroNormalizedY * height
            drawLine(
                color = zeroLineColor.copy(alpha = 0.5f),
                start = Offset(0f, zeroY),
                end = Offset(width, zeroY),
                strokeWidth = 1.5.dp.toPx()
            )
        }

        val path = Path()
        val fillPath = Path()
        var lastX = 0f
        var lastY = 0f

        dataPoints.forEachIndexed { index, value ->
            val x = index * stepX
            val normalizedY = if (isFlat) {
                0.5f
            } else {
                1f - ((value - minValue) / range)
            }
            val y = normalizedY * height

            if (index == 0) {
                path.moveTo(x, y)
                fillPath.moveTo(x, height)
                fillPath.lineTo(x, y)
            } else {
                path.lineTo(x, y)
                fillPath.lineTo(x, y)
            }

            if (index == dataPoints.size - 1) {
                fillPath.lineTo(x, height)
                lastX = x
                lastY = y
            }
        }

        fillPath.close()

        drawPath(
            path = fillPath,
            brush = gradientBrush
        )

        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 3.dp.toPx())
        )

        if (showEndpointDot && dataPoints.isNotEmpty()) {
            drawCircle(
                color = lineColor,
                radius = 6.dp.toPx(),
                center = Offset(lastX, lastY)
            )
            drawCircle(
                color = surfaceColor,
                radius = 2.5.dp.toPx(),
                center = Offset(lastX, lastY)
            )
        }
    }
}
