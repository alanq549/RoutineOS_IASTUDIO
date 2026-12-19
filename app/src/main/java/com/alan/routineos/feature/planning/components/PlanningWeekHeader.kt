package com.alan.routineos.feature.planning.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alan.routineos.core.designsystem.theme.RoutineTheme
import com.alan.routineos.feature.planning.model.PlanningDay
import java.time.LocalDate

@Composable
fun PlanningWeekHeader(
    days: List<PlanningDay>,
    weekRangeText: String,
    onDaySelected: (String) -> Unit,
    onPrevWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onRangeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = RoutineTheme.colors.border.copy(alpha = 0.35f)
    val todayId = LocalDate.now().toString()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(RoutineTheme.colors.surface1)
            .drawBehind {
                drawLine(
                    color = borderColor,
                    start = Offset(0f, size.height),
                    end = Offset(size.width, size.height),
                    strokeWidth = 1.dp.toPx()
                )
            }
            .padding(bottom = 14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = RoutineTheme.spacing.md, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onPrevWeek,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ChevronLeft,
                    contentDescription = "Semana anterior",
                    tint = RoutineTheme.colors.onSurfaceVariant
                )
            }

            Surface(
                onClick = onRangeClick,
                color = RoutineTheme.colors.surface2,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, RoutineTheme.colors.border.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarToday,
                        contentDescription = null,
                        tint = RoutineTheme.colors.primary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = weekRangeText.uppercase(),
                        style = RoutineTheme.typography.codeSm.copy(
                            fontSize = 11.sp,
                            letterSpacing = 0.8.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = RoutineTheme.colors.onSurface
                    )
                }
            }

            IconButton(
                onClick = onNextWeek,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "Semana siguiente",
                    tint = RoutineTheme.colors.onSurfaceVariant
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = RoutineTheme.spacing.md),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            days.forEach { day ->
                DayItem(
                    day = day,
                    isToday = day.id == todayId,
                    onClick = { onDaySelected(day.id) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun DayItem(
    day: PlanningDay,
    isToday: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor = when {
        day.isSelected -> RoutineTheme.colors.primary
        isToday -> RoutineTheme.colors.primary.copy(alpha = 0.12f)
        else -> RoutineTheme.colors.surface2
    }
    val contentColor = if (day.isSelected) RoutineTheme.colors.onPrimary else RoutineTheme.colors.onSurface
    val isWeekend = day.name.equals("Sáb", ignoreCase = true) || day.name.equals("Dom", ignoreCase = true)

    Column(
        modifier = modifier
            .height(64.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(containerColor)
            .border(
                width = 1.dp,
                color = when {
                    day.isSelected -> RoutineTheme.colors.primary
                    isToday -> RoutineTheme.colors.primary.copy(alpha = 0.45f)
                    else -> RoutineTheme.colors.border.copy(alpha = 0.35f)
                },
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = day.name.uppercase(),
            style = RoutineTheme.typography.codeSm.copy(fontSize = 10.sp),
            color = when {
                day.isSelected -> contentColor
                isWeekend -> RoutineTheme.colors.tertiary
                else -> RoutineTheme.colors.onSurfaceVariant
            },
            fontWeight = FontWeight.Bold
        )
        Text(
            text = day.dayOfMonth,
            style = RoutineTheme.typography.displayLarge.copy(fontSize = 17.sp),
            color = contentColor,
            fontWeight = if (day.isSelected) FontWeight.ExtraBold else FontWeight.SemiBold
        )
        Box(
            modifier = Modifier
                .size(4.dp)
                .background(
                    when {
                        day.isSelected -> contentColor.copy(alpha = 0.85f)
                        isToday -> RoutineTheme.colors.primary
                        else -> Color.Transparent
                    },
                    CircleShape
                )
        )
    }
}
