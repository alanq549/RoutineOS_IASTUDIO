package com.alan.routineos.feature.today.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alan.routineos.core.designsystem.theme.RoutineTheme
import com.alan.routineos.feature.today.model.TodayProgress

@Composable
fun TodayProgressCircle(
    progress: TodayProgress,
    modifier: Modifier = Modifier,
    size: Dp = 76.dp
) {
    val targetFraction = if (progress.total > 0) {
        (progress.completed.toFloat() / progress.total.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val strokeWidth = if (size >= 100.dp) 7.dp else 5.dp
    val primaryColor = RoutineTheme.colors.primary
    val trackColor = RoutineTheme.colors.surface3

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size - 6.dp)) {
            drawCircle(
                color = trackColor,
                radius = this.size.minDimension / 2,
                style = Stroke(width = strokeWidth.toPx())
            )
            if (targetFraction > 0f) {
                drawArc(
                    color = primaryColor,
                    startAngle = -90f,
                    sweepAngle = targetFraction * 360f,
                    useCenter = false,
                    style = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "${progress.completed}/${progress.total}",
                style = RoutineTheme.typography.dataLarge.copy(
                    fontSize = if (size >= 100.dp) 20.sp else 14.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = RoutineTheme.colors.onSurface
            )
            Text(
                text = "${(targetFraction * 100).toInt()}%",
                style = RoutineTheme.typography.codeSm.copy(fontSize = 9.sp),
                color = RoutineTheme.colors.primary
            )
        }
    }
}
