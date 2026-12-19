package com.alan.routineos.feature.today.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alan.routineos.core.designsystem.component.RoutineCard
import com.alan.routineos.core.designsystem.theme.RoutineTheme
import com.alan.routineos.feature.today.model.TimelineTemporalState
import com.alan.routineos.feature.today.model.TodayTimelineUiModel
import java.time.LocalTime

@Composable
fun TodayNextActivityCard(
    activity: TodayTimelineUiModel?,
    modifier: Modifier = Modifier,
    onQuickComplete: ((String) -> Unit)? = null
) {
    if (activity == null) return

    val isCurrent = activity.temporalState == TimelineTemporalState.CURRENT
    val accentColor = if (isCurrent) RoutineTheme.colors.primary else RoutineTheme.colors.secondary

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = if (isCurrent) "EN FOCO AHORA" else "PRÓXIMO BLOQUE",
            style = RoutineTheme.typography.labelCaps,
            color = RoutineTheme.colors.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        RoutineCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = RoutineTheme.colors.surface1,
            border = BorderStroke(1.dp, RoutineTheme.colors.border.copy(alpha = 0.5f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(accentColor)
                )

                Row(
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp)
                    ) {
                        val now = LocalTime.now()
                        val currentMinutes = now.hour * 60 + now.minute
                        val startMinutes = activity.startTimeMinutes ?: 0

                        val badgeText = when {
                            isCurrent -> "EN CURSO"
                            startMinutes > currentMinutes -> {
                                val diff = startMinutes - currentMinutes
                                if (diff < 60) "EN $diff MIN" else "EN ${diff / 60}H ${diff % 60}M"
                            }
                            else -> "AHORA"
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .background(accentColor.copy(alpha = 0.12f), RoutineTheme.shapes.pill)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = badgeText,
                                    style = RoutineTheme.typography.codeSm.copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = accentColor
                                )
                            }
                            if (activity.timeRangeText.isNotBlank()) {
                                Text(
                                    text = activity.timeRangeText,
                                    style = RoutineTheme.typography.dataMedium.copy(fontSize = 12.sp),
                                    color = RoutineTheme.colors.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = activity.title,
                            style = RoutineTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = RoutineTheme.colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (onQuickComplete != null) {
                        Surface(
                            onClick = { onQuickComplete(activity.id) },
                            shape = CircleShape,
                            color = accentColor,
                            contentColor = RoutineTheme.colors.onPrimary,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("next_activity_complete_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Completar ${activity.title}",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
