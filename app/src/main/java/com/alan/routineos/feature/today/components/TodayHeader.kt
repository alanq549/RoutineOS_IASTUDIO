package com.alan.routineos.feature.today.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alan.routineos.core.designsystem.theme.RoutineTheme
import com.alan.routineos.feature.today.model.TodayProgress

@Composable
fun TodayHeader(
    dateText: String,
    progress: TodayProgress,
    modifier: Modifier = Modifier,
    onNavigateToAccount: (() -> Unit)? = null
) {
    val borderColor = RoutineTheme.colors.border.copy(alpha = 0.35f)
    val pendingCount = (progress.total - progress.completed).coerceAtLeast(0)
    val statusSummary = when {
        progress.total == 0 -> "Día libre para planificar"
        pendingCount == 0 -> "Todas las actividades completadas"
        pendingCount == 1 -> "1 actividad pendiente hoy"
        else -> "$pendingCount actividades pendientes hoy"
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(RoutineTheme.colors.background)
            .drawBehind {
                drawLine(
                    color = borderColor,
                    start = Offset(0f, size.height),
                    end = Offset(size.width, size.height),
                    strokeWidth = 1.dp.toPx()
                )
            }
            .statusBarsPadding()
            .padding(horizontal = RoutineTheme.spacing.marginMobile)
            .padding(top = RoutineTheme.spacing.md, bottom = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp)
            ) {
                Text(
                    text = dateText.uppercase(),
                    style = RoutineTheme.typography.labelCaps.copy(
                        fontSize = 11.sp,
                        letterSpacing = 1.5.sp
                    ),
                    color = RoutineTheme.colors.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Hoy",
                    style = RoutineTheme.typography.displayLarge.copy(fontSize = 28.sp),
                    color = RoutineTheme.colors.onSurface
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = statusSummary,
                    style = RoutineTheme.typography.bodySmall,
                    color = RoutineTheme.colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TodayProgressCircle(progress = progress, size = 68.dp)

                if (onNavigateToAccount != null) {
                    Surface(
                        onClick = onNavigateToAccount,
                        shape = CircleShape,
                        color = RoutineTheme.colors.surface1,
                        border = BorderStroke(1.dp, RoutineTheme.colors.border.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("account_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = "Cuenta",
                                tint = RoutineTheme.colors.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
