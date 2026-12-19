package com.alan.routineos.feature.stats.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alan.routineos.core.designsystem.theme.RoutineTheme
import com.alan.routineos.feature.stats.model.StatsPeriod

@Composable
fun StatsPeriodSelector(
    selectedPeriod: StatsPeriod,
    onPeriodSelected: (StatsPeriod) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(RoutineTheme.colors.surface1)
                .border(1.dp, RoutineTheme.colors.border.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ObsidianPeriodButton(
                title = "SEMANA",
                isSelected = selectedPeriod == StatsPeriod.WEEK || selectedPeriod == StatsPeriod.DAY,
                onClick = { onPeriodSelected(StatsPeriod.WEEK) },
                modifier = Modifier.weight(1f)
            )
            ObsidianPeriodButton(
                title = "MES",
                isSelected = selectedPeriod == StatsPeriod.MONTH,
                onClick = { onPeriodSelected(StatsPeriod.MONTH) },
                modifier = Modifier.weight(1f)
            )
            ObsidianPeriodButton(
                title = "AÑO",
                isSelected = selectedPeriod == StatsPeriod.YEAR,
                onClick = { onPeriodSelected(StatsPeriod.YEAR) },
                modifier = Modifier.weight(1f)
            )
        }

        val rangeLabel = when (selectedPeriod) {
            StatsPeriod.MONTH -> "Ciclo mensual consolidado"
            StatsPeriod.YEAR -> "Histórico anual"
            else -> "Ritmo operativo semanal"
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(RoutineTheme.colors.primary, CircleShape)
            )
            Text(
                text = rangeLabel,
                style = RoutineTheme.typography.codeSm.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = RoutineTheme.colors.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ObsidianPeriodButton(
    title: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) RoutineTheme.colors.surface3 else Color.Transparent,
        label = "periodBg"
    )
    val textColor by animateColorAsState(
        targetValue = if (isSelected) RoutineTheme.colors.primary else RoutineTheme.colors.onSurfaceVariant,
        label = "periodText"
    )

    Box(
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(bgColor)
            .border(
                1.dp,
                if (isSelected) RoutineTheme.colors.primary.copy(alpha = 0.35f) else Color.Transparent,
                RoundedCornerShape(6.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title,
            style = RoutineTheme.typography.codeSm.copy(
                fontSize = 11.sp,
                letterSpacing = 0.8.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
            ),
            color = textColor
        )
    }
}
