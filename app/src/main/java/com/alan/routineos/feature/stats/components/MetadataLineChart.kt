package com.alan.routineos.feature.stats.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alan.routineos.core.designsystem.component.RoutineCard
import com.alan.routineos.core.designsystem.theme.RoutineTheme
import com.alan.routineos.domain.model.TrendSeries

@Composable
fun MetadataLineChart(
    series: TrendSeries,
    modifier: Modifier = Modifier
) {
    val primaryColor = RoutineTheme.colors.primary
    val borderColor = RoutineTheme.colors.border.copy(alpha = 0.35f)
    val values = series.values

    RoutineCard(
        containerColor = RoutineTheme.colors.surface1,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(RoutineTheme.spacing.lg)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "EVOLUCIÓN: ${series.fieldName.uppercase()}",
                    style = RoutineTheme.typography.codeSm.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    ),
                    color = primaryColor
                )

                if (values.isNotEmpty()) {
                    val lastVal = values.last().second
                    val maxVal = values.maxOf { it.second }
                    Text(
                        text = "ÚLT: $lastVal  ·  MÁX: $maxVal",
                        style = RoutineTheme.typography.codeSm.copy(fontSize = 10.sp),
                        color = RoutineTheme.colors.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (values.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Sin datos numéricos capturados",
                        style = RoutineTheme.typography.bodySmall,
                        color = RoutineTheme.colors.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                }
            } else {
                val minVal = values.minOf { it.second }
                val maxVal = values.maxOf { it.second }
                val range = (maxVal - minVal).takeIf { it > 0.0 } ?: 1.0

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(156.dp)
                ) {
                    val padH = 12.dp.toPx()
                    val padV = 12.dp.toPx()
                    val chartW = (size.width - padH * 2).coerceAtLeast(1f)
                    val chartH = (size.height - padV * 2).coerceAtLeast(1f)

                    // Horizontal dashed gridlines
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    for (i in 0..3) {
                        val y = padV + chartH * (i / 3f)
                        drawLine(
                            color = borderColor,
                            start = Offset(padH, y),
                            end = Offset(size.width - padH, y),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = dashEffect
                        )
                    }

                    val points = values.mapIndexed { index, pair ->
                        val x = if (values.size == 1) {
                            padH + chartW / 2f
                        } else {
                            padH + (index.toFloat() / (values.size - 1)) * chartW
                        }
                        val normY = ((pair.second - minVal) / range).toFloat()
                        val y = padV + chartH * (1f - normY)
                        Offset(x, y)
                    }

                    if (points.size > 1) {
                        val linePath = Path().apply {
                            moveTo(points.first().x, points.first().y)
                            points.drop(1).forEach { lineTo(it.x, it.y) }
                        }
                        val fillPath = Path().apply {
                            addPath(linePath)
                            lineTo(points.last().x, padV + chartH)
                            lineTo(points.first().x, padV + chartH)
                            close()
                        }
                        drawPath(path = fillPath, color = primaryColor.copy(alpha = 0.12f))
                        drawPath(
                            path = linePath,
                            color = primaryColor,
                            style = Stroke(
                                width = 2.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }

                    points.forEach { pt ->
                        drawCircle(color = primaryColor, radius = 3.5.dp.toPx(), center = pt)
                    }
                }
            }
        }
    }
}
