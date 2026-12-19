package com.alan.routineos.feature.today.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alan.routineos.core.designsystem.component.RoutineDropdownMenu
import com.alan.routineos.core.designsystem.component.RoutineDropdownMenuItem
import com.alan.routineos.core.designsystem.theme.RoutineTheme
import com.alan.routineos.domain.model.*
import com.alan.routineos.feature.today.model.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubNodeRow(subNode: TodaySubNodeUiModel, onAction: (String, String) -> Unit) {
    val isContainer = subNode.children.isNotEmpty()
    val isCompleted = subNode.completion == HierarchyCompletion.COMPLETED
    val isOmitted = subNode.status == DailyInstanceStatus.OMITTED
    var showMenu by remember { mutableStateOf(false) }

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = if (isCompleted) RoutineTheme.colors.primary.copy(alpha = 0.14f) else RoutineTheme.colors.surface2,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isCompleted) RoutineTheme.colors.primary.copy(alpha = 0.35f)
                            else RoutineTheme.colors.border.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Text(
                            text = "PASO",
                            style = RoutineTheme.typography.codeSm.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                            color = if (isCompleted) RoutineTheme.colors.primary else RoutineTheme.colors.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = subNode.title,
                        style = RoutineTheme.typography.bodyBase.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            textDecoration = if (isOmitted || isCompleted) TextDecoration.LineThrough else null
                        ),
                        color = if (isOmitted || isCompleted) RoutineTheme.colors.onSurfaceVariant.copy(alpha = 0.7f) else RoutineTheme.colors.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (subNode.timeText.isNotBlank() || isContainer) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (subNode.timeText.isNotBlank()) {
                            Text(
                                text = subNode.timeText,
                                style = RoutineTheme.typography.codeSm.copy(fontSize = 11.sp),
                                color = RoutineTheme.colors.onSurfaceVariant
                            )
                        }
                        if (isContainer) {
                            if (subNode.timeText.isNotBlank()) Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${subNode.completedCount}/${subNode.totalCount} completados",
                                style = RoutineTheme.typography.codeSm.copy(fontSize = 10.sp),
                                color = if (isCompleted) RoutineTheme.colors.primary else RoutineTheme.colors.onSurfaceVariant
                            )
                        }
                    }
                }

                if (subNode.contextMetadata.isNotEmpty() || subNode.operationalMetadata.isNotEmpty()) {
                    FlowRow(
                        modifier = Modifier.padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        subNode.contextMetadata.forEach { (name, value) ->
                            MetadataLabel(name, value, isContext = true)
                        }
                        subNode.operationalMetadata.forEach { (name, value) ->
                            MetadataLabel(name, value, isContext = false)
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!isCompleted && !isOmitted && !isContainer) {
                    IconButton(
                        onClick = { onAction(subNode.id, "COMPLETE") },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.RadioButtonUnchecked,
                            contentDescription = "Completar paso",
                            tint = RoutineTheme.colors.primary.copy(alpha = 0.85f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else {
                    StatusIcon(status = subNode.status, size = 18.dp, isHierarchyCompleted = isCompleted)
                }

                Box {
                    IconButton(onClick = { showMenu = true }, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Opciones",
                            tint = RoutineTheme.colors.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    RoutineDropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        if (!isCompleted && !isOmitted) {
                            RoutineDropdownMenuItem(
                                text = "Editar horario",
                                onClick = { showMenu = false; onAction(subNode.id, "MOVE_REQUEST") },
                                icon = Icons.Default.Edit
                            )
                            RoutineDropdownMenuItem(
                                text = "Omitir",
                                onClick = { showMenu = false; onAction(subNode.id, "SKIP") },
                                icon = Icons.Default.Block,
                                iconColor = RoutineTheme.colors.onSurfaceVariant
                            )
                        } else {
                            RoutineDropdownMenuItem(
                                text = "Desmarcar",
                                onClick = { showMenu = false; onAction(subNode.id, "RESET") },
                                icon = Icons.AutoMirrored.Filled.Undo,
                                iconColor = RoutineTheme.colors.secondary
                            )
                        }
                    }
                }
            }
        }

        if (subNode.children.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .padding(start = 12.dp)
                    .drawThreadLine(RoutineTheme.colors.border.copy(alpha = 0.3f))
                    .padding(start = 12.dp)
            ) {
                subNode.children.forEach { child ->
                    SubNodeRow(child, onAction)
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
        }
    }
}
