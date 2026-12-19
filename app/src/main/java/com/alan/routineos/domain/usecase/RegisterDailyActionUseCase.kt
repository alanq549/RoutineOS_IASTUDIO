package com.alan.routineos.domain.usecase

import com.alan.routineos.domain.model.*
import com.alan.routineos.domain.repository.ActivityRepository
import javax.inject.Inject

sealed class DailyAction {
    data class Complete(val metadataJson: String = "{}") : DailyAction()
    object Skip : DailyAction()
    data class Move(val newStartTime: Int) : DailyAction()
    object Reset : DailyAction()
}

/**
 * Handles atomic and recursive actions on timeline nodes.
 * Ensures structural integrity by propagating changes through the hierarchy.
 */
class RegisterDailyActionUseCase @Inject constructor(
    private val repository: ActivityRepository,
    private val materializeInstanceUseCase: MaterializeInstanceUseCase
) {
    suspend operator fun invoke(
        entry: HierarchicalTimelineEntry,
        action: DailyAction
    ) {
        when (action) {
            is DailyAction.Complete -> handleComplete(entry, action.metadataJson)
            is DailyAction.Skip -> handleSkipRecursive(entry)
            is DailyAction.Move -> handleMoveRecursive(entry, action.newStartTime)
            is DailyAction.Reset -> handleResetRecursive(entry)
        }
    }

    private suspend fun handleComplete(entry: HierarchicalTimelineEntry, metadataJson: String) {
        val instance = materializeIfVirtual(entry.root)

        // If routine container with sub-steps, complete remaining incomplete children recursively
        if (entry.children.isNotEmpty()) {
            entry.children.forEach { child ->
                val childInstance = child.root.instance
                val childTargetId = when (val t = childInstance.target) {
                    is ScheduleTarget.Node -> t.id
                    is ScheduleTarget.Definition -> t.id
                    null -> null
                }
                val latestChild = when {
                    childInstance.sourceRuleId != null ->
                        repository.getDailyInstanceBySourceRule(childInstance.sourceRuleId, childInstance.scheduledDate)
                    childTargetId != null ->
                        repository.getDailyInstanceByTarget(childTargetId, childInstance.scheduledDate)
                    else -> null
                }
                val childStatus = latestChild?.status ?: childInstance.status
                if (childStatus != DailyInstanceStatus.COMPLETED && childStatus != DailyInstanceStatus.OMITTED) {
                    handleComplete(child, metadataJson)
                }
            }
        }
        
        repository.upsertDailyInstance(instance.copy(status = DailyInstanceStatus.COMPLETED))
        
        // Register execution for the fact history (Blindaje de Historial CHECK/TIMER)
        repository.registerInstanceExecution(instance, metadataJson)

        // Backlog Sync: Complete instance resolves BacklogItem
        if (instance.backlogId != null) {
            updateBacklogStatusOnComplete(instance.backlogId)
        }
    }

    private suspend fun handleSkipRecursive(entry: HierarchicalTimelineEntry) {
        val instance = materializeIfVirtual(entry.root)
        
        // If leaf, mark as OMITTED. If container, status is derived but we mark the instance record.
        repository.upsertDailyInstance(instance.copy(status = DailyInstanceStatus.OMITTED))
        
        // Propagate to all descendants
        entry.children.forEach { child ->
            handleSkipRecursive(child)
        }
    }

    private suspend fun handleMoveRecursive(entry: HierarchicalTimelineEntry, newStartTime: Int) {
        val currentStart = entry.root.instance.plannedStartTime ?: entry.effectiveStartTimeMinutes ?: return
        val offset = newStartTime - currentStart
        
        applyMoveOffset(entry, offset)
    }

    private suspend fun applyMoveOffset(entry: HierarchicalTimelineEntry, offsetMinutes: Int) {
        val instance = materializeIfVirtual(entry.root)
        val originalStart = instance.plannedStartTime ?: entry.effectiveStartTimeMinutes
        
        if (originalStart != null) {
            repository.upsertDailyInstance(
                instance.copy(
                    status = DailyInstanceStatus.MODIFIED,
                    plannedStartTime = originalStart + offsetMinutes
                )
            )
        }

        entry.children.forEach { child ->
            applyMoveOffset(child, offsetMinutes)
        }
    }

    private suspend fun handleResetRecursive(entry: HierarchicalTimelineEntry) {
        val instance = materializeIfVirtual(entry.root)
        
        // Surgical deletion of executions associated with this specific dailyInstanceId
        repository.deleteExecutionsForDailyInstance(instance.id)

        if (instance.sourceRuleId != null) {
            // Rule Override: Delete the instance to revert to original rule projection
            repository.deleteDailyInstance(instance.id)
        } else {
            // Pure Ad-hoc / Backlog: Reset status to initial state
            val targetStatus = DailyInstanceStatus.MODIFIED
            repository.upsertDailyInstance(instance.copy(status = targetStatus))
        }

        // Backlog Sync: Reset instance reopens BacklogItem
        if (instance.backlogId != null) {
            updateBacklogStatusOnReset(instance.backlogId)
        }

        entry.children.forEach { child ->
            handleResetRecursive(child)
        }
    }

    private suspend fun updateBacklogStatusOnComplete(backlogId: String?) {
        if (backlogId == null) return
        val item = repository.getBacklogItemById(backlogId) ?: return
        repository.upsertBacklogItem(item.copy(status = BacklogItemStatus.RESOLVED))
    }

    private suspend fun updateBacklogStatusOnReset(backlogId: String?) {
        if (backlogId == null) return
        val item = repository.getBacklogItemById(backlogId) ?: return
        repository.upsertBacklogItem(item.copy(status = BacklogItemStatus.OPEN))
    }

    private suspend fun materializeIfVirtual(entry: TimelineEntry): DailyInstance {
        return if (entry.isMaterialized) {
            entry.instance
        } else {
            materializeInstanceUseCase(entry.instance)
        }
    }
}
