package com.alan.routineos.feature.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alan.routineos.core.util.TimeProvider
import com.alan.routineos.domain.model.*
import com.alan.routineos.domain.repository.ActivityRepository
import com.alan.routineos.domain.usecase.*
import com.alan.routineos.feature.dashboard.ActivityDetailUiEvent
import com.alan.routineos.feature.today.model.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.*
import kotlinx.serialization.json.*
import com.alan.routineos.core.notification.RoutineAlarmScheduler
import com.alan.routineos.core.notification.RoutineNotificationSyncCoordinator
import javax.inject.Inject

@HiltViewModel
class TodayViewModel @Inject constructor(
    private val repository: ActivityRepository,
    private val getHierarchicalTimelineUseCase: GetHierarchicalTimelineUseCase,
    private val registerDailyActionUseCase: RegisterDailyActionUseCase,
    private val distributeChildrenInWindowUseCase: DistributeChildrenInWindowUseCase,
    private val simulateMoveUseCase: SimulateMoveUseCase,
    private val timeProvider: TimeProvider,
    private val alarmScheduler: RoutineAlarmScheduler? = null,
    private val notificationSyncCoordinator: RoutineNotificationSyncCoordinator? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(TodayUiState(isLoading = true))
    val uiState: StateFlow<TodayUiState> = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<ActivityDetailUiEvent>()
    val uiEvent: SharedFlow<ActivityDetailUiEvent> = _uiEvent.asSharedFlow()

    private val expandedIds = MutableStateFlow<Set<String>>(emptySet())
    private var currentEntries = listOf<HierarchicalTimelineEntry>()

    private data class PendingMetadataCapture(
        val entry: HierarchicalTimelineEntry,
        val schema: MetadataSchema
    )
    private val pendingCaptureQueue = mutableListOf<PendingMetadataCapture>()
    private var pendingContainerInstanceId: String? = null

    init {
        loadData()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun loadData() {
        val today = LocalDate.now()
        val todayEpochDay = today.toEpochDay()
        val dateFormatter = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault())
        
        viewModelScope.launch {
            val nodesFlow = repository.getAllNodes()
            val timelineAndExecutionsFlow = combine(
                getHierarchicalTimelineUseCase(today),
                repository.getAllExecutions().map { execs ->
                    execs.filter { it.scheduledDate == todayEpochDay }.sortedBy { it.completedAt }
                }
            ) { entries, todayExecs -> entries to todayExecs }
            val deadlinesFlow = repository.getAllDeadlines()

            combine(nodesFlow, timelineAndExecutionsFlow, expandedIds, deadlinesFlow, timeProvider.minuteTicker) { _, (entries, todayExecs), expanded, deadlines, _ ->
                currentEntries = entries
                val allInstances = collectAllInstances(entries)
                alarmScheduler?.syncInstanceReminders(allInstances, today)
                resolveMetadataForEntries(entries, todayExecs).map { metaMap ->
                    val currentState = _uiState.value
                    mapToUiState(
                        entries = entries, 
                        metaMap = metaMap, 
                        expanded = expanded, 
                        deadlines = deadlines,
                        today = today, 
                        dateFormatter = dateFormatter,
                        currentState = currentState
                    )
                }
            }.flatMapLatest { it }.collect { newState ->
                _uiState.value = newState
            }
        }
    }

    private fun resolveMetadataForEntries(
        entries: List<HierarchicalTimelineEntry>,
        todayExecutions: List<ActivityExecution>
    ): Flow<Map<String, MetadataSnapshot>> {
        val valuesByNodeId = mutableMapOf<String, Map<String, String>>()
        val valuesByInstanceId = mutableMapOf<String, Map<String, String>>()

        todayExecutions.forEach { execution ->
            val parsed = parseExecutionValues(execution.metadataJson)
            if (parsed.isNotEmpty()) {
                execution.nodeId?.let { valuesByNodeId[it] = parsed }
                execution.dailyInstanceId?.let { valuesByInstanceId[it] = parsed }
            }
        }

        val collectedEntries = mutableListOf<HierarchicalTimelineEntry>()
        fun collectEntries(list: List<HierarchicalTimelineEntry>) {
            list.forEach { entry ->
                collectedEntries.add(entry)
                collectEntries(entry.children)
            }
        }
        collectEntries(entries)

        val targetsByKey = linkedMapOf<String, Pair<String, String>>()
        val instanceRecordedMap = mutableMapOf<String, Map<String, String>>()

        collectedEntries.forEach { entry ->
            val instance = entry.root.instance
            val recorded = valuesByInstanceId[instance.id]
                ?: (instance.target as? ScheduleTarget.Node)?.let { valuesByNodeId[it.id] }
                ?: emptyMap()
            instanceRecordedMap[instance.id] = recorded

            when (val target = instance.target) {
                is ScheduleTarget.Node -> targetsByKey[target.id] = target.id to "NODE"
                is ScheduleTarget.Definition -> targetsByKey[target.id] = target.id to "DEFINITION"
                null -> {}
            }
        }

        if (targetsByKey.isEmpty()) return flowOf(emptyMap())

        val flows = targetsByKey.values.map { (id, type) ->
            repository.getMetadataSchema(id, type).map { schema -> id to schema }
        }
        return combine(flows) { schemaPairs ->
            val schemaMap = schemaPairs.toMap()
            val snapshotByInstanceOrTarget = mutableMapOf<String, MetadataSnapshot>()
            collectedEntries.forEach { entry ->
                val targetId = when (val t = entry.root.instance.target) {
                    is ScheduleTarget.Node -> t.id
                    is ScheduleTarget.Definition -> t.id
                    null -> null
                } ?: return@forEach
                val schema = schemaMap[targetId]
                val recorded = instanceRecordedMap[entry.root.instance.id].orEmpty()
                val snapshot = schema?.toSnapshot(recorded) ?: MetadataSnapshot()
                snapshotByInstanceOrTarget[entry.root.instance.id] = snapshot
                snapshotByInstanceOrTarget[targetId] = snapshot
            }
            snapshotByInstanceOrTarget
        }
    }

    private fun parseExecutionValues(metadataJson: String): Map<String, String> {
        if (metadataJson.isBlank() || metadataJson == "{}") return emptyMap()
        return try {
            val rootObj = Json.parseToJsonElement(metadataJson).jsonObject
            val valuesObj = rootObj["values"]?.jsonObject ?: return emptyMap()
            valuesObj.mapValues { (_, v) ->
                try { v.jsonPrimitive.content } catch (_: Exception) { v.toString() }
            }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private data class MetadataSnapshot(
        val context: List<Pair<String, String>> = emptyList(),
        val operational: List<Pair<String, String>> = emptyList()
    )

    private fun MetadataSchema.toSnapshot(recordedValues: Map<String, String> = emptyMap()): MetadataSnapshot {
        val context = fields.filter { it.isReadOnly }.map { it.name to (it.defaultValue ?: "") }
        val operational = fields.filter { !it.isReadOnly }.map { field ->
            val displayVal = recordedValues[field.id] ?: field.defaultValue ?: "?"
            field.name to displayVal
        }
        return MetadataSnapshot(context, operational)
    }

    private fun mapToUiState(
        entries: List<HierarchicalTimelineEntry>,
        metaMap: Map<String, MetadataSnapshot>,
        expanded: Set<String>,
        deadlines: List<Deadline> = emptyList(),
        today: LocalDate,
        dateFormatter: DateTimeFormatter,
        currentState: TodayUiState = TodayUiState()
    ): TodayUiState {
        val now = timeProvider.now()
        val currentMinutes = now.hour * 60 + now.minute
        
        val allLeaves = collectAllLeafEntries(entries)
        val totalTasks = allLeaves.size
        val completedTasks = allLeaves.count { it.instance.status == DailyInstanceStatus.COMPLETED }

        val initialUiModels = entries.mapIndexed { index, entry ->
            val nextScheduled = entries.drop(index + 1).find { it.root.instance.plannedStartTime != null }
            val nextStartTime = nextScheduled?.root?.instance?.plannedStartTime
            
            // Sub-node mapping with time inference
            val subNodeModels = entry.children.mapIndexed { subIndex, child ->
                val childStartTime = child.root.instance.plannedStartTime ?: run {
                    val parentStart = entry.root.instance.plannedStartTime
                    val parentDuration = entry.totalDurationMinutes ?: (entry.children.size * 60)
                    if (parentStart != null && entry.children.isNotEmpty()) {
                        parentStart + (parentDuration / entry.children.size) * subIndex
                    } else parentStart
                }
                mapToSubNodeUiModel(child, metaMap, entries, childStartTime)
            }
            
            val rootTargetId = when (val target = entry.root.instance.target) {
                is ScheduleTarget.Node -> target.id
                is ScheduleTarget.Definition -> target.id
                null -> null
            }
            val rootMeta = metaMap[entry.root.instance.id] ?: rootTargetId?.let { metaMap[it] } ?: MetadataSnapshot()
            
            entry.toUiModel(subNodeModels, rootMeta, expanded.contains(entry.root.instance.id), currentMinutes, nextStartTime, entries, deadlines)
        }

        // Interception Grouping Logic (Elevated: check if root or ANY subnode is being interrupted)
        val finalUiModels = mutableListOf<TodayTimelineUiModel>()
        val consumedInterrupterIds = mutableSetOf<String>()

        initialUiModels.forEach { model ->
            if (consumedInterrupterIds.contains(model.id)) return@forEach

            // Check if this root model OR any of its descendants are interrupted
            val allConflicts = collectAllConflicts(model)
            val interruption = allConflicts.flatMap { it.details }.find { it.isInterruption }
            
            val interrupter = if (interruption != null) {
                initialUiModels.find { it.id == interruption.otherInstanceId && it.conflict.isInterrupter }
            } else null

            if (interrupter != null && !consumedInterrupterIds.contains(interrupter.id)) {
                finalUiModels.add(model.copy(
                    interception = InterceptionUiModel(
                        interrupter = interrupter
                    )
                ))
                consumedInterrupterIds.add(interrupter.id)
            } else {
                finalUiModels.add(model)
            }
        }

        return TodayUiState(
            isLoading = false,
            dateText = today.format(dateFormatter).uppercase(),
            progress = TodayProgress(completedTasks, totalTasks),
            timelineItems = finalUiModels,
            nextActivity = findNextActivity(finalUiModels),
            focusItemId = calculateFocusItemId(finalUiModels),
            captureSchema = currentState.captureSchema,
            captureTargetId = currentState.captureTargetId,
            captureTargetTitle = currentState.captureTargetTitle,
            editingSpontaneousEntry = currentState.editingSpontaneousEntry,
            temporalSuggestions = currentState.temporalSuggestions,
            pendingMove = currentState.pendingMove
        )
    }

    private fun collectAllConflicts(model: TodayTimelineUiModel): List<ConflictUiModel> {
        val list = mutableListOf(model.conflict)
        fun collect(subs: List<TodaySubNodeUiModel>) {
            subs.forEach { 
                list.add(it.conflict)
                collect(it.children)
            }
        }
        collect(model.subNodes)
        return list
    }

    private fun mapToSubNodeUiModel(
        entry: HierarchicalTimelineEntry, 
        metaMap: Map<String, MetadataSnapshot>,
        allEntries: List<HierarchicalTimelineEntry>,
        inferredStartTime: Int? = null
    ): TodaySubNodeUiModel {
        val targetId = when (val target = entry.root.instance.target) {
            is ScheduleTarget.Node -> target.id
            is ScheduleTarget.Definition -> target.id
            null -> null
        }
        val meta = metaMap[entry.root.instance.id] ?: targetId?.let { metaMap[it] } ?: MetadataSnapshot()
        
        val startTime = entry.root.instance.plannedStartTime ?: inferredStartTime
        val timeText = startTime?.let { formatMinutes(it) } ?: ""

        val childModels = entry.children.mapIndexed { index, child ->
            val childStartTime = child.root.instance.plannedStartTime ?: run {
                val parentDuration = entry.totalDurationMinutes ?: (entry.children.size * 60)
                if (startTime != null && entry.children.isNotEmpty()) {
                    startTime + (parentDuration / entry.children.size) * index
                } else startTime
            }
            mapToSubNodeUiModel(child, metaMap, allEntries, childStartTime)
        }
        
        return TodaySubNodeUiModel(
            id = entry.root.instance.id,
            title = entry.root.instance.titleSnapshot,
            timeText = timeText,
            startTimeMinutes = startTime,
            status = entry.root.instance.status,
            contextMetadata = meta.context,
            operationalMetadata = meta.operational,
            completedCount = entry.completedCount,
            totalCount = entry.totalCount,
            completion = entry.completion,
            children = childModels,
            conflict = entry.root.conflict?.toUiModel(allEntries, entry.root.instance) ?: ConflictUiModel(false)
        )
    }

    private fun ConflictResult.toUiModel(allEntries: List<HierarchicalTimelineEntry>, current: DailyInstance): ConflictUiModel {
        val detailUiList = details.map { detail ->
            val otherTitle = findInHierarchy(allEntries, detail.otherInstanceId)?.root?.instance?.titleSnapshot ?: "OTRA"
            ConflictDetailUiModel(
                otherInstanceId = detail.otherInstanceId,
                otherTitle = otherTitle,
                relationship = detail.relationship,
                impact = detail.impact,
                isInterruption = detail.isInterruption
            )
        }

        val interrupter = hasConflict && current.isAdHoc

        return ConflictUiModel(
            hasConflict = hasConflict,
            impact = impact,
            details = detailUiList,
            suggestions = suggestions,
            isInterrupter = interrupter
        )
    }

    private fun findInHierarchy(entries: List<HierarchicalTimelineEntry>, id: String): HierarchicalTimelineEntry? {
        entries.forEach { entry ->
            if (entry.root.instance.id == id) return entry
            findChildInHierarchy(entry.children, id)?.let { return it }
        }
        return null
    }

    private fun findChildInHierarchy(children: List<HierarchicalTimelineEntry>, id: String): HierarchicalTimelineEntry? {
        children.forEach { child ->
            if (child.root.instance.id == id) return child
            findChildInHierarchy(child.children, id)?.let { return it }
        }
        return null
    }

    private fun collectAllLeafEntries(entries: List<HierarchicalTimelineEntry>): List<TimelineEntry> {
        val leaves = mutableListOf<TimelineEntry>()
        fun collect(list: List<HierarchicalTimelineEntry>) {
            list.forEach { 
                if (it.children.isEmpty()) leaves.add(it.root)
                else collect(it.children)
            }
        }
        collect(entries)
        return leaves
    }

    private fun HierarchicalTimelineEntry.toUiModel(
        subNodeModels: List<TodaySubNodeUiModel>,
        meta: MetadataSnapshot,
        isExpanded: Boolean,
        currentMinutes: Int,
        inferredEndTime: Int?,
        allEntries: List<HierarchicalTimelineEntry>,
        deadlines: List<Deadline> = emptyList()
    ): TodayTimelineUiModel {
        val start = root.instance.plannedStartTime ?: effectiveStartTimeMinutes
        val duration = totalDurationMinutes
        val explicitEnd = root.instance.plannedEndTime ?: if (start != null && duration != null) start + duration else null
        val finalEnd = explicitEnd ?: inferredEndTime

        val timeRange = if (start != null) {
            val isExplicitPoint = root.instance.plannedStartTime != null && 
                                root.instance.plannedEndTime == null && 
                                root.instance.plannedDurationMinutes == null
            
            if (!isExplicitPoint && finalEnd != null && finalEnd > start) {
                "${formatMinutes(start)} - ${formatMinutes(finalEnd)}"
            } else {
                formatMinutes(start)
            }
        } else ""

        val temporalState = when {
            start != null && currentMinutes < start -> TimelineTemporalState.UPCOMING
            start != null && finalEnd != null && currentMinutes >= start && currentMinutes < finalEnd -> TimelineTemporalState.CURRENT
            finalEnd != null && currentMinutes >= finalEnd && root.instance.status == DailyInstanceStatus.PLANNED -> TimelineTemporalState.OVERDUE
            start != null && currentMinutes >= start && finalEnd == null -> TimelineTemporalState.STALE_PENDING
            else -> TimelineTemporalState.UPCOMING
        }

        val matchedDeadline = deadlines.find { 
            it.instanceId == root.instance.id || 
            (root.instance.backlogId != null && it.backlogId == root.instance.backlogId) ||
            ((root.instance.target as? ScheduleTarget.Definition)?.id != null && it.definitionId == (root.instance.target as? ScheduleTarget.Definition)?.id)
        }
        val deadlineUi = matchedDeadline?.let { formatDeadlineText(it.dueAt) }

        return TodayTimelineUiModel(
            id = root.instance.id,
            title = root.instance.titleSnapshot,
            description = root.instance.descriptionSnapshot,
            timeRangeText = timeRange,
            startTimeMinutes = start,
            endTimeMinutes = finalEnd,
            status = root.instance.status,
            isMaterialized = root.isMaterialized,
            conflict = root.conflict?.toUiModel(allEntries, root.instance) ?: ConflictUiModel(false),
            subNodes = subNodeModels,
            contextMetadata = meta.context,
            operationalMetadata = meta.operational,
            isExpandable = subNodeModels.isNotEmpty(),
            isExpanded = isExpanded,
            isAdHoc = root.instance.isAdHoc,
            completedSubNodesCount = completedCount,
            totalSubNodesCount = totalCount,
            temporalState = temporalState,
            completion = completion,
            actionProtocol = root.instance.actionProtocol,
            deadline = deadlineUi,
            isExternalCalendar = root.instance.descriptionSnapshot.contains("Calendario", ignoreCase = true) || root.instance.descriptionSnapshot.contains("Calendar", ignoreCase = true),
            itemType = when (root.instance.role) {
                DailyInstanceRole.ACTIVITY -> PlanningItemType.ACTIVITY
                DailyInstanceRole.REMINDER -> PlanningItemType.REMINDER
                DailyInstanceRole.TASK -> PlanningItemType.TASK
            },
            context = if (associatedItems.isNotEmpty() || note != null || root.instance.reminderAbs != null || root.instance.reminderRel != null) {
                ContextItemsUiModel(
                    tasks = associatedItems.map { 
                        AssociatedTaskUiModel(
                            id = it.root.instance.id,
                            title = it.root.instance.titleSnapshot,
                            status = it.root.instance.status,
                            isCompleted = it.root.instance.status == DailyInstanceStatus.COMPLETED
                        )
                    },
                    reminder = when {
                        root.instance.reminderAbs != null -> AssociatedReminderUiModel(formatMinutes(root.instance.reminderAbs), false)
                        root.instance.reminderRel != null -> AssociatedReminderUiModel("${root.instance.reminderRel} min", true, root.instance.reminderRel)
                        else -> null
                    },
                    note = note?.let { AssociatedNoteUiModel(it.id, it.content, "", it.titleSnapshot) }
                )
            } else null
        )
    }

    fun onActionTriggered(instanceId: String, actionType: String) {
        viewModelScope.launch {
            val entry = findEntry(instanceId) ?: if (instanceId.startsWith("structural_virtual_")) {
                createStructuralEntry(instanceId.removePrefix("structural_virtual_"))
            } else null
            
            if (entry == null) return@launch

            when {
                actionType == "SKIP" -> {
                    registerDailyActionUseCase(entry, DailyAction.Skip)
                    notificationSyncCoordinator?.triggerAsyncSync()
                }
                actionType == "RESET" -> {
                    registerDailyActionUseCase(entry, DailyAction.Reset)
                    notificationSyncCoordinator?.triggerAsyncSync()
                }
                actionType == "COMPLETE" -> handleCompleteRequest(entry)
                actionType.startsWith("MOVE_TO:") -> {
                    val minutes = actionType.removePrefix("MOVE_TO:").toInt()
                    registerDailyActionUseCase(entry, DailyAction.Move(minutes))
                    notificationSyncCoordinator?.triggerAsyncSync()
                }
                actionType.startsWith("MOVE_CONFIRM") -> {
                    val minutes = actionType.split(":")[1].toInt()
                    onAttemptMove(instanceId, minutes)
                }
                actionType == "EDIT_SPONTANEOUS" -> onEditSpontaneous(instanceId)
                actionType == "DELETE_INSTANCE" -> onDeleteInstance(instanceId)
            }
        }
    }

    private fun onAttemptMove(instanceId: String, newStartTime: Int, newEndTime: Int? = null) {
        val entry = findEntry(instanceId) ?: return
        
        // 1. Collect current instances for simulation
        val currentInstances = collectAllInstances(currentEntries)
        
        // 2. Simulate
        val conflict = simulateMoveUseCase(
            currentInstances = currentInstances,
            targetId = instanceId,
            newStartTime = newStartTime,
            newEndTime = newEndTime
        )

        // 3. Decision
        if (conflict.impact == TemporalImpact.WARNING) {
            _uiState.update { it.copy(pendingMove = PendingMove(entry, newStartTime, newEndTime, conflict)) }
        } else {
            performMove(entry, newStartTime)
        }
    }

    fun onConfirmPendingMove() {
        val pending = _uiState.value.pendingMove ?: return
        
        // If it was an ad-hoc edit through the sheet, it might have an explicit end.
        // If it was a timeline move, we use the recursive logic.
        if (pending.entry.root.instance.isAdHoc && pending.newEndTime != null) {
            performUpdateSchedule(pending.entry, pending.newStartTime, pending.newEndTime)
        } else {
            performMove(pending.entry, pending.newStartTime)
        }
        onCancelPendingMove()
    }

    fun onCancelPendingMove() {
        _uiState.update { it.copy(pendingMove = null) }
    }

    private fun performMove(entry: HierarchicalTimelineEntry, newStartTime: Int) {
        viewModelScope.launch {
            registerDailyActionUseCase(entry, DailyAction.Move(newStartTime))
            notificationSyncCoordinator?.triggerAsyncSync()
            _uiEvent.emit(ActivityDetailUiEvent.SchedulingUpsertSuccess("Actividad reprogramada"))
        }
    }

    private fun collectAllInstances(entries: List<HierarchicalTimelineEntry>): List<DailyInstance> {
        val list = mutableListOf<DailyInstance>()
        fun collect(items: List<HierarchicalTimelineEntry>) {
            items.forEach { 
                list.add(it.root.instance)
                collect(it.children)
            }
        }
        collect(entries)
        return list
    }

    private suspend fun createStructuralEntry(nodeId: String): HierarchicalTimelineEntry? {
        val node = repository.getNodeById(nodeId) ?: return null
        return HierarchicalTimelineEntry(
            root = TimelineEntry(
                instance = DailyInstance(
                    id = "structural_virtual_$nodeId",
                    target = ScheduleTarget.Node(nodeId),
                    scheduledDate = LocalDate.now().toEpochDay(),
                    titleSnapshot = node.title,
                    descriptionSnapshot = node.description,
                    status = DailyInstanceStatus.PLANNED,
                    role = DailyInstanceRole.ACTIVITY
                ),
                isMaterialized = false
            ),
            children = emptyList()
        )
    }

    private suspend fun resolveOperationalSchema(entry: HierarchicalTimelineEntry): MetadataSchema? {
        val (targetId, targetType) = when (val target = entry.root.instance.target) {
            is ScheduleTarget.Node -> target.id to "NODE"
            is ScheduleTarget.Definition -> target.id to "DEFINITION"
            null -> return null
        }
        val schema = repository.getMetadataSchema(targetId, targetType).firstOrNull() ?: return null
        return if (schema.fields.any { !it.isReadOnly }) schema else null
    }

    private fun collectIncompleteLeaves(entry: HierarchicalTimelineEntry): List<HierarchicalTimelineEntry> {
        if (entry.children.isEmpty()) {
            val status = entry.root.instance.status
            return if (status != DailyInstanceStatus.COMPLETED && status != DailyInstanceStatus.OMITTED) {
                listOf(entry)
            } else emptyList()
        }
        return entry.children.flatMap { collectIncompleteLeaves(it) }
    }

    private suspend fun handleCompleteRequest(entry: HierarchicalTimelineEntry) {
        val ownSchema = resolveOperationalSchema(entry)
        if (ownSchema != null) {
            pendingCaptureQueue.clear()
            pendingContainerInstanceId = null
            _uiState.update {
                it.copy(
                    captureSchema = ownSchema,
                    captureTargetId = entry.root.instance.id,
                    captureTargetTitle = entry.root.instance.titleSnapshot
                )
            }
            return
        }

        if (entry.children.isNotEmpty()) {
            val leavesNeedingCapture = collectIncompleteLeaves(entry).mapNotNull { leaf ->
                val schema = resolveOperationalSchema(leaf)
                if (schema != null) PendingMetadataCapture(leaf, schema) else null
            }
            if (leavesNeedingCapture.isNotEmpty()) {
                pendingCaptureQueue.clear()
                pendingCaptureQueue.addAll(leavesNeedingCapture.drop(1))
                pendingContainerInstanceId = entry.root.instance.id
                val first = leavesNeedingCapture.first()
                _uiState.update {
                    it.copy(
                        captureSchema = first.schema,
                        captureTargetId = first.entry.root.instance.id,
                        captureTargetTitle = first.entry.root.instance.titleSnapshot
                    )
                }
                return
            }
        }

        alarmScheduler?.cancelReminder(entry.root.instance.id)
        registerDailyActionUseCase(entry, DailyAction.Complete())
        _uiEvent.emit(ActivityDetailUiEvent.SchedulingUpsertSuccess("Actividad completada"))
    }

    fun onMetadataCaptured(instanceId: String, metadataJson: String) {
        val entry = findEntry(instanceId) ?: run {
            if (instanceId.startsWith("structural_virtual_")) null else return
        }
        viewModelScope.launch {
            val resolvedEntry = entry ?: createStructuralEntry(instanceId.removePrefix("structural_virtual_"))
            if (resolvedEntry != null) {
                alarmScheduler?.cancelReminder(resolvedEntry.root.instance.id)
                registerDailyActionUseCase(resolvedEntry, DailyAction.Complete(metadataJson))
            }

            val next = if (pendingCaptureQueue.isNotEmpty()) pendingCaptureQueue.removeAt(0) else null
            if (next != null) {
                _uiState.update {
                    it.copy(
                        captureSchema = next.schema,
                        captureTargetId = next.entry.root.instance.id,
                        captureTargetTitle = next.entry.root.instance.titleSnapshot
                    )
                }
            } else {
                val containerId = pendingContainerInstanceId
                pendingContainerInstanceId = null
                _uiState.update {
                    it.copy(captureSchema = null, captureTargetId = null, captureTargetTitle = null)
                }
                if (containerId != null) {
                    val containerEntry = findEntry(containerId)
                    if (containerEntry != null) {
                        alarmScheduler?.cancelReminder(containerId)
                        registerDailyActionUseCase(containerEntry, DailyAction.Complete())
                    }
                }
                _uiEvent.emit(ActivityDetailUiEvent.SchedulingUpsertSuccess("Actividad completada con datos"))
            }
        }
    }

    fun onCloseCapture() {
        pendingCaptureQueue.clear()
        pendingContainerInstanceId = null
        _uiState.update {
            it.copy(captureSchema = null, captureTargetId = null, captureTargetTitle = null)
        }
    }

    fun toggleExpand(instanceId: String) {
        expandedIds.update {
            if (it.contains(instanceId)) it - instanceId else it + instanceId
        }
    }

    private fun findEntry(instanceId: String): HierarchicalTimelineEntry? {
        currentEntries.forEach { hierarchical ->
            if (hierarchical.root.instance.id == instanceId) return hierarchical
            findChildEntry(hierarchical.children, instanceId)?.let { return it }
        }
        return null
    }

    private fun findChildEntry(children: List<HierarchicalTimelineEntry>, id: String): HierarchicalTimelineEntry? {
        children.forEach { child ->
            if (child.root.instance.id == id) return child
            findChildEntry(child.children, id)?.let { return it }
        }
        return null
    }

    private fun formatMinutes(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return "%02d:%02d".format(h, m)
    }

    private fun findNextActivity(items: List<TodayTimelineUiModel>): TodayTimelineUiModel? {
        val current = items.find { it.status == DailyInstanceStatus.PLANNED && it.temporalState == TimelineTemporalState.CURRENT }
        if (current != null) return current
        return items.find { it.status == DailyInstanceStatus.PLANNED && it.temporalState == TimelineTemporalState.UPCOMING }
    }

    private fun calculateFocusItemId(items: List<TodayTimelineUiModel>): String? {
        if (items.isEmpty()) return null
        val current = items.find { it.temporalState == TimelineTemporalState.CURRENT }
        if (current != null) return current.id
        val upcoming = items.find { it.temporalState == TimelineTemporalState.UPCOMING }
        if (upcoming != null) return upcoming.id
        return items.last().id
    }

    fun onAddAdHoc(
        title: String,
        role: DailyInstanceRole = DailyInstanceRole.TASK,
        startTime: Int? = null,
        endTime: Int? = null,
        deadlineEpochMilli: Long? = null,
        parentInstanceId: String? = null,
        isAlarm: Boolean = (role == DailyInstanceRole.REMINDER),
        reminderRel: Int? = null
    ) {
        val today = LocalDate.now()
        val nowMinutes = LocalTime.now().hour * 60 + LocalTime.now().minute
        
        val finalStart: Int?
        val finalEnd: Int?
        val finalDuration: Int?
        val finalProtocol: ActionProtocol

        when (role) {
            DailyInstanceRole.ACTIVITY -> {
                finalStart = startTime ?: nowMinutes
                finalEnd = endTime ?: (finalStart + 30)
                finalDuration = if (finalEnd > finalStart) finalEnd - finalStart else 30
                finalProtocol = ActionProtocol.TIMER
            }
            DailyInstanceRole.REMINDER -> {
                finalStart = startTime ?: nowMinutes
                finalEnd = null
                finalDuration = null
                finalProtocol = ActionProtocol.CHECK
            }
            DailyInstanceRole.TASK -> {
                finalStart = startTime
                finalEnd = endTime
                finalDuration = if (startTime != null && endTime != null && endTime > startTime) endTime - startTime else null
                finalProtocol = ActionProtocol.CHECK
            }
        }
        
        val newId = UUID.randomUUID().toString()
        val adHocInstance = DailyInstance(
            id = newId,
            target = null,
            scheduledDate = today.toEpochDay(),
            titleSnapshot = title,
            descriptionSnapshot = "",
            plannedStartTime = finalStart,
            plannedEndTime = finalEnd,
            plannedDurationMinutes = finalDuration,
            status = DailyInstanceStatus.MODIFIED,
            isAdHoc = true,
            parentInstanceId = parentInstanceId,
            actionProtocol = finalProtocol,
            role = role,
            reminderAbs = if (role == DailyInstanceRole.REMINDER) finalStart else null,
            reminderRel = reminderRel,
            isAlarm = isAlarm
        )
        viewModelScope.launch {
            repository.upsertDailyInstance(adHocInstance)
            if (deadlineEpochMilli != null) {
                repository.upsertDeadline(
                    Deadline(
                        id = UUID.randomUUID().toString(),
                        dueAt = deadlineEpochMilli,
                        instanceId = newId
                    )
                )
            }
            alarmScheduler?.let { scheduler ->
                scheduler.syncInstanceReminders(listOf(adHocInstance), today)
            }
            notificationSyncCoordinator?.triggerAsyncSync()
            val label = when (role) {
                DailyInstanceRole.TASK -> "Tarea añadida"
                DailyInstanceRole.REMINDER -> "Recordatorio programado"
                DailyInstanceRole.ACTIVITY -> "Actividad añadida"
            }
            _uiEvent.emit(ActivityDetailUiEvent.SchedulingUpsertSuccess(label))
        }
    }

    fun onDistributeChildren(parentInstanceId: String) {
        val parentEntry = findEntry(parentInstanceId) ?: return
        val childrenWithoutTime = parentEntry.children
            .filter { it.root.instance.plannedStartTime == null }
            .map { it.root.instance }

        if (childrenWithoutTime.isEmpty()) return

        val suggestions = distributeChildrenInWindowUseCase(parentEntry.root.instance, childrenWithoutTime)
        _uiState.update { it.copy(temporalSuggestions = suggestions) }
    }

    fun onConfirmDistribution(suggestions: List<SuggestedTimeWindow>) {
        viewModelScope.launch {
            suggestions.forEach { suggestion ->
                val entry = findEntry(suggestion.childId) ?: return@forEach
                val updatedInstance = entry.root.instance.copy(
                    plannedStartTime = suggestion.startTimeMinutes,
                    plannedEndTime = suggestion.endTimeMinutes,
                    plannedDurationMinutes = suggestion.endTimeMinutes - suggestion.startTimeMinutes,
                    status = DailyInstanceStatus.MODIFIED
                )
                repository.upsertDailyInstance(updatedInstance)
            }
            notificationSyncCoordinator?.triggerAsyncSync()
            _uiState.update { it.copy(temporalSuggestions = emptyList()) }
            _uiEvent.emit(ActivityDetailUiEvent.SchedulingUpsertSuccess("Horarios aplicados"))
        }
    }

    fun clearSuggestions() {
        _uiState.update { it.copy(temporalSuggestions = emptyList()) }
    }

    fun onEditSpontaneous(id: String) {
        val entry = findEntry(id) ?: return
        _uiState.update { it.copy(editingSpontaneousEntry = entry) }
    }

    fun onDismissSpontaneousEditor() {
        _uiState.update { it.copy(editingSpontaneousEntry = null) }
    }

    fun onDeleteInstance(id: String) {
        viewModelScope.launch {
            alarmScheduler?.cancelReminder(id)
            repository.deleteDailyInstance(id)
            notificationSyncCoordinator?.triggerAsyncSync()
            onDismissSpontaneousEditor()
            _uiEvent.emit(ActivityDetailUiEvent.SchedulingUpsertSuccess("Actividad eliminada"))
        }
    }

    fun onUpdateInstanceTitle(id: String, title: String) {
        val entry = findEntry(id) ?: return
        val updated = entry.root.instance.copy(titleSnapshot = title)
        viewModelScope.launch {
            repository.upsertDailyInstance(updated)
            // Sync editor state if editing existing item
            if (_uiState.value.editingSpontaneousEntry?.root?.instance?.id == id) {
                _uiState.update { it.copy(editingSpontaneousEntry = entry.copy(root = entry.root.copy(instance = updated))) }
            }
            _uiEvent.emit(ActivityDetailUiEvent.SchedulingUpsertSuccess("Título guardado"))
        }
    }

    fun onUpdateInstanceSchedule(id: String, startTime: Int?, endTime: Int?) {
        val entry = findEntry(id) ?: return
        
        if (startTime != null) {
            val currentInstances = collectAllInstances(currentEntries)
            val simulation = simulateMoveUseCase(currentInstances, id, startTime, endTime)
            
            if (simulation.impact == TemporalImpact.WARNING) {
                _uiState.update { it.copy(pendingMove = PendingMove(entry, startTime, endTime, simulation)) }
                return
            }
        }
        
        performUpdateSchedule(entry, startTime, endTime)
    }

    fun onUpdateInstanceRole(id: String, role: DailyInstanceRole) {
        val entry = findEntry(id) ?: return
        val protocol = when (role) {
            DailyInstanceRole.ACTIVITY -> ActionProtocol.TIMER
            DailyInstanceRole.TASK, DailyInstanceRole.REMINDER -> ActionProtocol.CHECK
        }
        val current = entry.root.instance
        val nowMinutes = LocalTime.now().hour * 60 + LocalTime.now().minute
        val updated = current.copy(
            role = role,
            actionProtocol = protocol,
            plannedStartTime = if (role == DailyInstanceRole.REMINDER && current.plannedStartTime == null) nowMinutes else current.plannedStartTime,
            reminderAbs = if (role == DailyInstanceRole.REMINDER) (current.plannedStartTime ?: nowMinutes) else null,
            status = DailyInstanceStatus.MODIFIED
        )
        viewModelScope.launch {
            repository.upsertDailyInstance(updated)
            alarmScheduler?.let { scheduler ->
                scheduler.syncInstanceReminders(listOf(updated), LocalDate.now())
            }
            if (_uiState.value.editingSpontaneousEntry?.root?.instance?.id == id) {
                _uiState.update { it.copy(editingSpontaneousEntry = entry.copy(root = entry.root.copy(instance = updated))) }
            }
            _uiEvent.emit(ActivityDetailUiEvent.SchedulingUpsertSuccess("Tipo de actividad actualizado"))
        }
    }

    fun onUpdateInstanceReminder(id: String, reminderAbs: Int?, reminderRel: Int?) {
        val entry = findEntry(id) ?: return
        val current = entry.root.instance
        val updated = current.copy(
            reminderAbs = reminderAbs,
            reminderRel = reminderRel,
            status = DailyInstanceStatus.MODIFIED
        )
        viewModelScope.launch {
            repository.upsertDailyInstance(updated)
            alarmScheduler?.let { scheduler ->
                if (reminderRel == -1 && reminderAbs == null) {
                    scheduler.cancelReminder(id)
                } else {
                    scheduler.syncInstanceReminders(listOf(updated), LocalDate.now())
                }
            }
            if (_uiState.value.editingSpontaneousEntry?.root?.instance?.id == id) {
                _uiState.update { it.copy(editingSpontaneousEntry = entry.copy(root = entry.root.copy(instance = updated))) }
            }
            _uiEvent.emit(ActivityDetailUiEvent.SchedulingUpsertSuccess("Recordatorio actualizado"))
        }
    }

    fun onUpdateInstanceAlarm(id: String, isAlarm: Boolean, reminderRel: Int?, reminderAbs: Int?) {
        val entry = findEntry(id) ?: return
        val current = entry.root.instance
        val updated = current.copy(
            isAlarm = isAlarm,
            reminderRel = reminderRel,
            reminderAbs = reminderAbs,
            status = DailyInstanceStatus.MODIFIED
        )
        viewModelScope.launch {
            repository.upsertDailyInstance(updated)
            alarmScheduler?.let { scheduler ->
                scheduler.syncInstanceReminders(listOf(updated), LocalDate.now())
            }
            if (_uiState.value.editingSpontaneousEntry?.root?.instance?.id == id) {
                _uiState.update { it.copy(editingSpontaneousEntry = entry.copy(root = entry.root.copy(instance = updated))) }
            }
            _uiEvent.emit(ActivityDetailUiEvent.SchedulingUpsertSuccess(if (isAlarm) "Alarma sonora activada" else "Alarma sonora desactivada"))
        }
    }

    private fun performUpdateSchedule(entry: HierarchicalTimelineEntry, startTime: Int?, endTime: Int?) {
        val duration = if (startTime != null && endTime != null) endTime - startTime else null
        val updated = entry.root.instance.copy(
            plannedStartTime = startTime,
            plannedEndTime = endTime,
            plannedDurationMinutes = duration,
            status = DailyInstanceStatus.MODIFIED
        )
        viewModelScope.launch {
            repository.upsertDailyInstance(updated)
            alarmScheduler?.let { scheduler ->
                scheduler.syncInstanceReminders(listOf(updated), LocalDate.now())
            }
            notificationSyncCoordinator?.triggerAsyncSync()
            // Refresh editor state to prevent UI desync or accidental dismissal
            if (_uiState.value.editingSpontaneousEntry?.root?.instance?.id == entry.root.instance.id) {
                _uiState.update { it.copy(editingSpontaneousEntry = entry.copy(root = entry.root.copy(instance = updated))) }
            }
            _uiEvent.emit(ActivityDetailUiEvent.SchedulingUpsertSuccess("Horario reprogramado con éxito"))
        }
    }
}
