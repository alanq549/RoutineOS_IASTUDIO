package com.alan.routineos.feature.today.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.StickyNote2
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alan.routineos.core.designsystem.component.RoutineCard
import com.alan.routineos.core.designsystem.component.RoutineDropdownMenu
import com.alan.routineos.core.designsystem.component.RoutineDropdownMenuItem
import com.alan.routineos.core.designsystem.theme.RoutineTheme
import com.alan.routineos.domain.model.*
import com.alan.routineos.feature.today.model.*

enum class TimelineCardStyle {
    FULL,
    MINIMAL
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NormalTimelineCard(
    item: TodayTimelineUiModel,
    onAction: (String, String) -> Unit,
    onExpandClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    style: TimelineCardStyle = TimelineCardStyle.FULL
) {
    if (style == TimelineCardStyle.MINIMAL) {
        MinimalSpontaneousRow(item, onAction, modifier)
        return
    }

    when (item.itemType) {
        PlanningItemType.ACTIVITY -> FullActivityCard(item, onAction, onExpandClick, modifier)
        PlanningItemType.TASK -> CompactTaskCard(item, onAction, modifier)
        PlanningItemType.REMINDER -> LightweightReminderCard(item, onAction, modifier)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FullActivityCard(
    item: TodayTimelineUiModel,
    onAction: (String, String) -> Unit,
    onExpandClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isContainer = item.subNodes.isNotEmpty()
    val isCompleted = item.status == DailyInstanceStatus.COMPLETED || 
                      item.completion == HierarchyCompletion.COMPLETED ||
                      (isContainer && item.completedSubNodesCount == item.totalSubNodesCount && item.totalSubNodesCount > 0)
    val isOmitted = item.status == DailyInstanceStatus.OMITTED
    val isOverdue = item.temporalState == TimelineTemporalState.OVERDUE
    val isStale = item.temporalState == TimelineTemporalState.STALE_PENDING
    val isCurrent = item.temporalState == TimelineTemporalState.CURRENT
    val isInterrupter = item.conflict.isInterrupter

    val semanticColor = when (item.itemType) {
        PlanningItemType.ACTIVITY -> RoutineTheme.colors.roleEvent
        PlanningItemType.TASK -> RoutineTheme.colors.roleTask
        PlanningItemType.REMINDER -> RoutineTheme.colors.roleReminder
    }

    val overdueColor = RoutineTheme.colors.error
    val cardAlpha = if (isOmitted || isOverdue || isStale) 0.65f else if (isCompleted && !isContainer) 0.75f else 1f

    val impactColor = when (item.conflict.impact) {
        TemporalImpact.WARNING -> RoutineTheme.colors.error
        TemporalImpact.INFO -> RoutineTheme.colors.secondary
        else -> null
    }

    val cardBackgroundBrush = SolidColor(RoutineTheme.colors.surface1)

    RoutineCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = if (isInterrupter) 12.dp else 0.dp)
            .alpha(cardAlpha),
        shape = RoutineTheme.shapes.medium,
        containerColor = if (isInterrupter) RoutineTheme.colors.background.copy(alpha = 0.65f) else RoutineTheme.colors.surface1,
        border = BorderStroke(
            width = if (isInterrupter) 1.5.dp else 1.dp,
            color = when {
                isCompleted && isContainer -> RoutineTheme.colors.primary.copy(alpha = 0.45f)
                isCompleted -> RoutineTheme.colors.border.copy(alpha = 0.45f)
                isInterrupter && impactColor != null -> impactColor.copy(alpha = 0.7f)
                else -> semanticColor.copy(alpha = 0.28f)
            }
        )
    ) {
        Box(modifier = Modifier.fillMaxWidth().background(cardBackgroundBrush)) {
            // Subtle left tonal bar
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(
                        when {
                            impactColor != null && !isCompleted && !isInterrupter && item.conflict.details.any { it.impact == TemporalImpact.WARNING } -> impactColor
                            isCompleted -> RoutineTheme.colors.primary.copy(alpha = 0.5f)
                            else -> semanticColor.copy(alpha = 0.65f)
                        }
                    )
            )

            Column(modifier = Modifier.padding(start = 18.dp, end = 16.dp, top = 16.dp, bottom = 16.dp)) {
                // HEADER
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        if (isContainer) {
                            IconButton(
                                onClick = { onAction(item.id, if (isCompleted) "RESET" else "COMPLETE") },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = if (isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                    contentDescription = if (isCompleted) "Rutina completada" else "Completar rutina",
                                    tint = if (isCompleted) RoutineTheme.colors.primary else RoutineTheme.colors.onSurfaceVariant.copy(alpha = 0.75f),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        } else {
                            Icon(
                                imageVector = when {
                                    isCompleted -> Icons.Default.CheckCircle
                                    isOverdue -> Icons.Default.History
                                    item.isAdHoc -> Icons.Default.FlashOn
                                    else -> Icons.Default.Schedule
                                },
                                contentDescription = null,
                                tint = if (isCompleted) RoutineTheme.colors.primary else if (isOverdue) overdueColor else semanticColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        if (isContainer) {
                            Surface(
                                color = if (isCompleted) RoutineTheme.colors.primary.copy(alpha = 0.16f) else RoutineTheme.colors.surface2,
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, if (isCompleted) RoutineTheme.colors.primary.copy(alpha = 0.45f) else RoutineTheme.colors.border.copy(alpha = 0.4f)),
                                modifier = Modifier.padding(end = 6.dp)
                            ) {
                                Text(
                                    "RUTINA",
                                    style = RoutineTheme.typography.codeSm.copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isCompleted) RoutineTheme.colors.primary else RoutineTheme.colors.onSurfaceVariant
                                    ),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = item.title,
                            style = RoutineTheme.typography.headlineSmall.copy(
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                textDecoration = if (isCompleted) TextDecoration.LineThrough else null
                            ),
                            color = if (isCompleted) RoutineTheme.colors.onSurfaceVariant else RoutineTheme.colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (item.isExpandable) {
                        val rotation by animateFloatAsState(if (item.isExpanded) 180f else 0f, label = "rotate")
                        IconButton(onClick = { onExpandClick(item.id) }, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Default.ExpandMore, "Expandir", Modifier.rotate(rotation), RoutineTheme.colors.onSurfaceVariant)
                        }
                    }

                    // Quick Delete for Spontaneous (Ad-Hoc)
                    if (item.isAdHoc && !isCompleted && !isOmitted) {
                        IconButton(onClick = { onAction(item.id, "DELETE_INSTANCE") }, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Default.DeleteOutline, "Borrar", tint = RoutineTheme.colors.error.copy(alpha = 0.75f), modifier = Modifier.size(18.dp))
                        }
                    }

                    ActionMenu(item, isCompleted, isOmitted) { id, action -> onAction(id, action) }
                }

                // PROGRESS
                if (isContainer) {
                    val fractionTarget = if (item.totalSubNodesCount > 0) {
                        (item.completedSubNodesCount.toFloat() / item.totalSubNodesCount).coerceIn(0f, 1f)
                    } else 0f
                    val animatedProgress by animateFloatAsState(targetValue = fractionTarget, label = "routineProgress")

                    Column(modifier = Modifier.padding(start = 30.dp, top = 6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isCompleted) {
                                Surface(
                                    color = RoutineTheme.colors.primary.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(1.dp, RoutineTheme.colors.primary.copy(alpha = 0.35f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.Check, null, Modifier.size(11.dp), RoutineTheme.colors.primary)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Completada (${item.completedSubNodesCount}/${item.totalSubNodesCount})",
                                            style = RoutineTheme.typography.codeSm.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                            color = RoutineTheme.colors.primary
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = "${item.completedSubNodesCount}/${item.totalSubNodesCount} pasos completados",
                                    style = RoutineTheme.typography.codeSm.copy(fontSize = 11.sp),
                                    color = RoutineTheme.colors.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .background(RoutineTheme.colors.surface2, RoundedCornerShape(999.dp))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(animatedProgress)
                                    .fillMaxHeight()
                                    .background(RoutineTheme.colors.primary, RoundedCornerShape(999.dp))
                            )
                        }
                    }
                }

                // TIME
                Row(
                    modifier = Modifier.padding(start = 30.dp, top = 10.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!isInterrupter) {
                        Text(
                            item.timeRangeText,
                            style = RoutineTheme.typography.dataMedium.copy(fontSize = 12.sp),
                            color = if (isOverdue) overdueColor.copy(alpha = 0.9f) else RoutineTheme.colors.onSurfaceVariant
                        )
                    } else {
                        Text(
                            item.timeRangeText,
                            style = RoutineTheme.typography.dataMedium.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                            color = impactColor ?: RoutineTheme.colors.primary
                        )
                    }

                    if (isOverdue) {
                        Surface(
                            color = overdueColor.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                "ATRASADA",
                                style = RoutineTheme.typography.codeSm.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                color = overdueColor,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }

                    if (item.deadline != null) {
                        DeadlineBadge(item.deadline)
                    }

                    if (item.isExternalCalendar) {
                        ExternalCalendarBadge()
                    }

                    if (item.conflict.hasConflict && !isCompleted && !isInterrupter && impactColor == RoutineTheme.colors.secondary) {
                        RelationshipBadge(
                            text = getRelationLabel(item.conflict.details.first()),
                            color = RoutineTheme.colors.secondary
                        )
                    }
                }

                // SUGGESTIONS
                if (item.isExpanded && item.conflict.hasConflict && !isCompleted) {
                    Column(modifier = Modifier.padding(start = 30.dp, top = 8.dp)) {
                        item.conflict.suggestions.forEach { suggestion ->
                            Surface(
                                onClick = {
                                    if (suggestion.type == SuggestionType.MOVE) {
                                        onAction(item.id, "MOVE_TO:${suggestion.newStartTimeMinutes}")
                                    }
                                },
                                color = RoutineTheme.colors.surface2,
                                shape = RoutineTheme.shapes.small,
                                border = BorderStroke(1.dp, RoutineTheme.colors.primary.copy(alpha = 0.3f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.AutoFixHigh, null, Modifier.size(14.dp), RoutineTheme.colors.primary)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = suggestion.message,
                                        style = RoutineTheme.typography.codeSm.copy(fontSize = 11.sp),
                                        color = RoutineTheme.colors.onSurface
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }
                }

                // SUB-NODES
                AnimatedVisibility(visible = item.isExpanded) {
                    if (item.subNodes.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Column(modifier = Modifier.padding(start = 8.dp).drawThreadLine(RoutineTheme.colors.border.copy(alpha = 0.35f)).padding(start = 16.dp)) {
                            item.subNodes.forEach { subNode ->
                                SubNodeRow(subNode, onAction)
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                        }
                    }
                }

                // METADATA
                if (item.contextMetadata.isNotEmpty() || item.operationalMetadata.isNotEmpty()) {
                    FlowRow(modifier = Modifier.padding(start = 30.dp, top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item.contextMetadata.forEach { (name, value) -> MetadataLabel(name = name, value = value, isContext = true) }
                        item.operationalMetadata.forEach { (name, value) -> MetadataLabel(name = name, value = value, isContext = false) }
                    }
                }

                // CONTEXT FOOTER (Associated Items - Synthesized Accordion)
                if (item.context != null) {
                    ContextFooter(item, isCompleted, isOmitted, onAction)
                }

                // FOOTER: Action "COMPLETE"
                if (!isCompleted && !isOmitted) {
                    Row(modifier = Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.End) {
                        Button(
                            onClick = { onAction(item.id, "COMPLETE") },
                            colors = ButtonDefaults.buttonColors(containerColor = semanticColor, contentColor = RoutineTheme.colors.onPrimary),
                            shape = RoutineTheme.shapes.small,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            modifier = Modifier.heightIn(min = 40.dp)
                        ) {
                            Text(
                                if (isContainer) "Completar rutina (${item.completedSubNodesCount}/${item.totalSubNodesCount})" else "Completar",
                                style = RoutineTheme.typography.codeSm.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                color = RoutineTheme.colors.onPrimary
                            )
                        }
                    }
                } else if (isCompleted && isContainer) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = RoutineTheme.colors.primary.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, RoutineTheme.colors.primary.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.CheckCircle, null, Modifier.size(13.dp), RoutineTheme.colors.primary)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    "Rutina completada",
                                    style = RoutineTheme.typography.codeSm.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                    color = RoutineTheme.colors.primary
                                )
                            }
                        }
                        TextButton(
                            onClick = { onAction(item.id, "RESET") },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.heightIn(min = 36.dp)
                        ) {
                            Text(
                                "Reabrir",
                                style = RoutineTheme.typography.codeSm.copy(fontSize = 11.sp, color = RoutineTheme.colors.onSurfaceVariant)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactTaskCard(
    item: TodayTimelineUiModel,
    onAction: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isCompleted = item.status == DailyInstanceStatus.COMPLETED
    val isOmitted = item.status == DailyInstanceStatus.OMITTED
    val indigoAccent = RoutineTheme.colors.roleTask

    RoutineCard(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (isOmitted || isCompleted) 0.65f else 1f),
        shape = RoutineTheme.shapes.medium,
        containerColor = RoutineTheme.colors.surface1,
        border = BorderStroke(1.dp, indigoAccent.copy(alpha = 0.28f))
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(if (isCompleted) RoutineTheme.colors.primary.copy(alpha = 0.6f) else indigoAccent.copy(alpha = 0.7f))
            )
            Row(
                modifier = Modifier.padding(start = 14.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { onAction(item.id, if (isCompleted) "RESET" else "COMPLETE") },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = if (isCompleted) Icons.Default.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                        contentDescription = if (isCompleted) "Completada" else "Marcar tarea",
                        tint = if (isCompleted) RoutineTheme.colors.primary else indigoAccent,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = indigoAccent.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                "TAREA",
                                style = RoutineTheme.typography.codeSm.copy(fontSize = 10.sp, color = indigoAccent, fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        if (item.timeRangeText.isNotBlank()) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = item.timeRangeText,
                                style = RoutineTheme.typography.codeSm.copy(fontSize = 11.sp),
                                color = RoutineTheme.colors.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = item.title,
                        style = RoutineTheme.typography.bodyBase.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            textDecoration = if (isCompleted) TextDecoration.LineThrough else null
                        ),
                        color = if (isCompleted) RoutineTheme.colors.onSurfaceVariant else RoutineTheme.colors.onSurface
                    )

                    if (item.deadline != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        DeadlineBadge(item.deadline)
                    }

                    if (item.isExternalCalendar) {
                        Spacer(modifier = Modifier.height(4.dp))
                        ExternalCalendarBadge()
                    }

                    item.context?.note?.let { note ->
                        Spacer(modifier = Modifier.height(6.dp))
                        var isExpanded by remember { mutableStateOf(false) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isExpanded = !isExpanded },
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.StickyNote2,
                                null,
                                modifier = Modifier.size(13.dp).padding(top = 2.dp),
                                tint = RoutineTheme.colors.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = note.content,
                                style = RoutineTheme.typography.bodySmall,
                                color = RoutineTheme.colors.onSurfaceVariant,
                                maxLines = if (isExpanded) Int.MAX_VALUE else 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                ActionMenu(item, isCompleted, isOmitted) { id, action -> onAction(id, action) }
            }
        }
    }
}

@Composable
private fun LightweightReminderCard(
    item: TodayTimelineUiModel,
    onAction: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isCompleted = item.status == DailyInstanceStatus.COMPLETED
    val isOmitted = item.status == DailyInstanceStatus.OMITTED
    val amberAccent = RoutineTheme.colors.roleReminder

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (isOmitted) 0.65f else 1f),
        color = RoutineTheme.colors.surface2,
        shape = RoutineTheme.shapes.medium,
        border = BorderStroke(1.dp, if (isOmitted) RoutineTheme.colors.border.copy(alpha = 0.4f) else amberAccent.copy(alpha = 0.25f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(amberAccent.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                        .border(1.dp, amberAccent.copy(alpha = 0.25f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Notifications, null, tint = amberAccent, modifier = Modifier.size(16.dp))
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = amberAccent.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                "RECORDATORIO",
                                style = RoutineTheme.typography.codeSm.copy(fontSize = 10.sp, color = amberAccent, fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        if (item.timeRangeText.isNotBlank()) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = item.timeRangeText,
                                style = RoutineTheme.typography.codeSm.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                color = amberAccent
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = item.title,
                        style = RoutineTheme.typography.bodyBase.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            textDecoration = if (isCompleted || isOmitted) TextDecoration.LineThrough else null
                        ),
                        color = if (isOmitted) RoutineTheme.colors.onSurfaceVariant else RoutineTheme.colors.onSurface
                    )
                }
                ActionMenu(item, isCompleted, isOmitted) { id, action -> onAction(id, action) }
            }

            if (!isCompleted && !isOmitted) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { onAction(item.id, "COMPLETE") },
                        colors = ButtonDefaults.buttonColors(containerColor = amberAccent, contentColor = Color(0xFF1E1500)),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.heightIn(min = 36.dp),
                        shape = RoutineTheme.shapes.small
                    ) {
                        Icon(Icons.Default.Check, null, modifier = Modifier.size(14.dp), tint = Color(0xFF1E1500))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Confirmar", style = RoutineTheme.typography.codeSm.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold), color = Color(0xFF1E1500))
                    }
                    OutlinedButton(
                        onClick = {
                            val currentMin = item.startTimeMinutes ?: (java.time.LocalTime.now().hour * 60 + java.time.LocalTime.now().minute)
                            onAction(item.id, "MOVE_TO:${currentMin + 15}")
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.heightIn(min = 36.dp),
                        shape = RoutineTheme.shapes.small,
                        border = BorderStroke(1.dp, RoutineTheme.colors.border.copy(alpha = 0.6f))
                    ) {
                        Text("+15 min", style = RoutineTheme.typography.codeSm.copy(fontSize = 11.sp), color = RoutineTheme.colors.onSurface)
                    }
                    OutlinedButton(
                        onClick = { onAction(item.id, "SKIP") },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.heightIn(min = 36.dp),
                        shape = RoutineTheme.shapes.small,
                        border = BorderStroke(1.dp, RoutineTheme.colors.border.copy(alpha = 0.4f))
                    ) {
                        Text("Omitir", style = RoutineTheme.typography.codeSm.copy(fontSize = 11.sp), color = RoutineTheme.colors.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionMenu(
    item: TodayTimelineUiModel,
    isCompleted: Boolean,
    isOmitted: Boolean,
    onAction: (String, String) -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { showMenu = true }, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.MoreVert, "Acciones", tint = RoutineTheme.colors.onSurfaceVariant)
        }
        RoutineDropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
            if (!isCompleted && !isOmitted) {
                RoutineDropdownMenuItem(
                    text = "Editar",
                    onClick = { 
                        showMenu = false
                        if (item.isAdHoc) onAction(item.id, "EDIT_SPONTANEOUS")
                        else onAction(item.id, "MOVE_REQUEST") 
                    },
                    icon = Icons.Default.Edit
                )
                if (item.isAdHoc) {
                    RoutineDropdownMenuItem(
                        text = "Borrar",
                        onClick = { showMenu = false; onAction(item.id, "DELETE_INSTANCE") },
                        icon = Icons.Default.Delete,
                        iconColor = RoutineTheme.colors.error
                    )
                }
                RoutineDropdownMenuItem(
                    text = "Omitir",
                    onClick = { showMenu = false; onAction(item.id, "SKIP") },
                    icon = Icons.Default.Block,
                    iconColor = RoutineTheme.colors.onSurfaceVariant
                )
            } else {
                RoutineDropdownMenuItem(
                    text = "Desmarcar",
                    onClick = { showMenu = false; onAction(item.id, "RESET") },
                    icon = Icons.AutoMirrored.Filled.Undo,
                    iconColor = RoutineTheme.colors.secondary
                )
            }
        }
    }
}

@Composable
private fun ContextFooter(
    item: TodayTimelineUiModel,
    isCompleted: Boolean,
    isOmitted: Boolean,
    onAction: (String, String) -> Unit
) {
    val tasks = item.context?.tasks ?: emptyList()
    val note = item.context?.note
    val reminder = item.context?.reminder

    if (tasks.isEmpty() && note == null && reminder == null) return

    var isContextExpanded by remember { mutableStateOf(false) }
    val completedTasksCount = tasks.count { it.isCompleted }

    Column(modifier = Modifier.padding(start = 26.dp, top = 8.dp)) {
        // Synthesized Summary Bar (Accordion Toggle)
        Surface(
            onClick = { isContextExpanded = !isContextExpanded },
            color = RoutineTheme.colors.surface2.copy(alpha = 0.6f),
            shape = RoutineTheme.shapes.small,
            border = BorderStroke(1.dp, RoutineTheme.colors.border.copy(alpha = 0.2f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = null,
                    modifier = Modifier.size(12.dp),
                    tint = RoutineTheme.colors.primary
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = buildString {
                        if (tasks.isNotEmpty()) append("$completedTasksCount/${tasks.size} tareas")
                        if (note != null) {
                            if (isNotEmpty()) append(" · ")
                            append("1 nota")
                        }
                        if (reminder != null) {
                            if (isNotEmpty()) append(" · ")
                            append("1 recordatorio")
                        }
                    },
                    style = RoutineTheme.typography.labelCaps.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                    color = RoutineTheme.colors.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = if (isContextExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = RoutineTheme.colors.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
        }

        // Expanded Context Detail
        AnimatedVisibility(visible = isContextExpanded) {
            Column(modifier = Modifier.padding(top = 8.dp)) {
                tasks.forEach { task ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (task.isCompleted) Icons.Default.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (task.isCompleted) RoutineTheme.colors.primary else RoutineTheme.colors.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier
                                .size(16.dp)
                                .clickable(!isCompleted && !isOmitted) { 
                                    onAction(task.id, if (task.isCompleted) "RESET" else "COMPLETE") 
                                }
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = task.title,
                            style = RoutineTheme.typography.bodyBase.copy(
                                fontSize = 13.sp,
                                textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null
                            ),
                            color = if (task.isCompleted) RoutineTheme.colors.onSurfaceVariant else RoutineTheme.colors.onSurface
                        )
                    }
                }

                if (note != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.StickyNote2,
                            contentDescription = null,
                            tint = RoutineTheme.colors.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(13.dp).padding(top = 2.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = note.content,
                            style = RoutineTheme.typography.bodyBase.copy(fontSize = 12.sp),
                            color = RoutineTheme.colors.onSurfaceVariant
                        )
                    }
                }

                if (reminder != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    AssistChip(
                        onClick = { },
                        label = { Text(reminder.formattedTime, fontSize = 10.sp) },
                        leadingIcon = { Icon(Icons.Default.Notifications, null, Modifier.size(10.dp)) },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = RoutineTheme.colors.secondary.copy(alpha = 0.1f),
                            labelColor = RoutineTheme.colors.secondary
                        ),
                        border = null,
                        modifier = Modifier.height(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MinimalSpontaneousRow(
    item: TodayTimelineUiModel,
    onAction: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isCompleted = item.status == DailyInstanceStatus.COMPLETED
    val isOmitted = item.status == DailyInstanceStatus.OMITTED
    val color = if (item.itemType == PlanningItemType.REMINDER) RoutineTheme.colors.roleReminder else RoutineTheme.colors.roleEvent
    var showMenu by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        color = color.copy(alpha = 0.08f),
        shape = RoutineTheme.shapes.small,
        border = BorderStroke(1.dp, color.copy(alpha = 0.2f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (item.itemType == PlanningItemType.REMINDER) Icons.Default.Notifications else Icons.Default.FlashOn,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = RoutineTheme.typography.bodyBase.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        textDecoration = if (isCompleted || isOmitted) TextDecoration.LineThrough else null
                    ),
                    color = if (isOmitted) RoutineTheme.colors.onSurfaceVariant else RoutineTheme.colors.onSurface
                )
                if (item.timeRangeText.isNotBlank()) {
                    Text(
                        text = item.timeRangeText,
                        style = RoutineTheme.typography.dataLarge.copy(fontSize = 10.sp),
                        color = if (isOmitted) color.copy(alpha = 0.5f) else color
                    )
                }
            }

            if (!isCompleted && !isOmitted) {
                IconButton(
                    onClick = { onAction(item.id, "COMPLETE") },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.RadioButtonUnchecked,
                        contentDescription = "Complete",
                        tint = color.copy(alpha = 0.6f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            } else {
                StatusIcon(status = item.status, size = 18.dp)
            }

            Box {
                IconButton(onClick = { showMenu = true }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.MoreVert, null, tint = RoutineTheme.colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
                RoutineDropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    if (!isCompleted && !isOmitted) {
                        RoutineDropdownMenuItem(
                            text = "Editar",
                            onClick = { 
                                showMenu = false
                                if (item.isAdHoc) onAction(item.id, "EDIT_SPONTANEOUS")
                                else onAction(item.id, "MOVE_REQUEST") 
                            },
                            icon = Icons.Default.Edit
                        )
                        RoutineDropdownMenuItem(
                            text = "Omitir",
                            onClick = { showMenu = false; onAction(item.id, "SKIP") },
                            icon = Icons.Default.Block,
                            iconColor = RoutineTheme.colors.onSurfaceVariant
                        )
                    } else {
                        RoutineDropdownMenuItem(
                            text = "Desmarcar",
                            onClick = { showMenu = false; onAction(item.id, "RESET") },
                            icon = Icons.AutoMirrored.Filled.Undo,
                            iconColor = RoutineTheme.colors.secondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DeadlineBadge(deadline: DeadlineUiModel, modifier: Modifier = Modifier) {
    val bgColor = if (deadline.isOverdue) RoutineTheme.colors.error.copy(alpha = 0.15f)
                  else if (deadline.isDueToday) RoutineTheme.colors.warning.copy(alpha = 0.15f)
                  else RoutineTheme.colors.surface2
    val contentColor = if (deadline.isOverdue) RoutineTheme.colors.error
                       else if (deadline.isDueToday) RoutineTheme.colors.warning
                       else RoutineTheme.colors.primary

    Surface(
        color = bgColor,
        shape = RoutineTheme.shapes.pill,
        border = BorderStroke(1.dp, contentColor.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.HourglassTop,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(11.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = deadline.displayText,
                style = RoutineTheme.typography.labelCaps.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = contentColor
            )
        }
    }
}

@Composable
fun ExternalCalendarBadge(modifier: Modifier = Modifier) {
    Surface(
        color = RoutineTheme.colors.secondary.copy(alpha = 0.12f),
        shape = RoutineTheme.shapes.pill,
        border = BorderStroke(1.dp, RoutineTheme.colors.secondary.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.CalendarMonth,
                contentDescription = null,
                tint = RoutineTheme.colors.secondary,
                modifier = Modifier.size(11.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Calendario Externo (Ocupado)",
                style = RoutineTheme.typography.labelCaps.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = RoutineTheme.colors.secondary
            )
        }
    }
}

