package com.alan.routineos.feature.today

import com.alan.routineos.core.util.TimeProvider
import com.alan.routineos.domain.model.*
import com.alan.routineos.domain.repository.ActivityRepository
import com.alan.routineos.domain.usecase.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class TodayMetadataBusinessRulesTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var repository: InMemoryTestRepository
    private lateinit var timeProvider: FakeTimeProvider
    private lateinit var viewModel: TodayViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        repository = InMemoryTestRepository()
        timeProvider = FakeTimeProvider()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): TodayViewModel {
        val conflictDetector = ConflictDetectorUseCase()
        val resolveTimelineUseCase = ResolveTimelineUseCase(
            repository,
            TimelineResolutionEngine(),
            conflictDetector,
            SuggestionEngine(conflictDetector)
        )
        val getHierarchicalTimelineUseCase = GetHierarchicalTimelineUseCase(repository, resolveTimelineUseCase)
        val registerDailyActionUseCase = RegisterDailyActionUseCase(repository, MaterializeInstanceUseCase(repository))
        return TodayViewModel(
            repository = repository,
            getHierarchicalTimelineUseCase = getHierarchicalTimelineUseCase,
            registerDailyActionUseCase = registerDailyActionUseCase,
            distributeChildrenInWindowUseCase = DistributeChildrenInWindowUseCase(),
            simulateMoveUseCase = SimulateMoveUseCase(conflictDetector),
            timeProvider = timeProvider
        )
    }

    @Test
    fun `completing leaf with operational schema opens CaptureMetadataSheet and reflects saved values`() = runTest {
        val today = LocalDate.now()
        val node = ActivityNode("n1", "gym", null, 0, "Press banca")
        val rule = ScheduleRule(
            id = "r1",
            target = ScheduleTarget.Node("n1"),
            type = ScheduleRuleType.FIXED_DAYS,
            daysOfWeek = setOf(today.dayOfWeek.value),
            startTime = 840
        )
        val schema = MetadataSchema(
            id = "s1",
            target = ScheduleTarget.Node("n1"),
            fields = listOf(
                MetadataField(id = "f_series", name = "series", type = MetadataFieldType.NUMBER, isReadOnly = false, defaultValue = "3"),
                MetadataField(id = "f_peso", name = "peso", type = MetadataFieldType.NUMBER, isReadOnly = false, defaultValue = "40")
            )
        )

        repository.setData(
            nodes = listOf(node),
            rules = listOf(rule),
            schemas = mapOf("n1" to schema)
        )

        viewModel = createViewModel()
        timeProvider.tick()
        advanceUntilIdle()

        val initialItem = viewModel.uiState.value.timelineItems.first()
        viewModel.onActionTriggered(initialItem.id, "COMPLETE")
        advanceUntilIdle()

        // Must request metadata capture rather than silently completing with "{}"
        val captureState = viewModel.uiState.value
        assertNotNull(captureState.captureSchema)
        assertEquals("Press banca", captureState.captureTargetTitle)
        assertEquals(0, repository.executions.value.size)

        // Capture values and confirm they reflect on the timeline UI model
        viewModel.onMetadataCaptured(
            captureState.captureTargetId!!,
            """{"values":{"f_series":"4","f_peso":"65"}}"""
        )
        advanceUntilIdle()

        val updatedState = viewModel.uiState.value
        assertNull(updatedState.captureSchema)
        val updatedItem = updatedState.timelineItems.first()
        assertEquals(DailyInstanceStatus.COMPLETED, updatedItem.status)
        assertEquals(
            listOf("series" to "4", "peso" to "65"),
            updatedItem.operationalMetadata
        )
    }

    @Test
    fun `completing routine container prompts metadata capture for incomplete leaves and preserves captured execution`() = runTest {
        val today = LocalDate.now()
        val pushDay = ActivityNode("n_push", "gym", null, 0, "push day")
        val pressBanca = ActivityNode("n_press", "gym", "n_push", 0, "pres banca inclinado")
        val aperturas = ActivityNode("n_open", "gym", "n_push", 1, "aperturas")

        val rule = ScheduleRule(
            id = "r_push",
            target = ScheduleTarget.Node("n_push"),
            type = ScheduleRuleType.FIXED_DAYS,
            daysOfWeek = setOf(today.dayOfWeek.value),
            startTime = 840
        )
        val pressSchema = MetadataSchema(
            id = "s_press",
            target = ScheduleTarget.Node("n_press"),
            fields = listOf(
                MetadataField(id = "f_series", name = "series", type = MetadataFieldType.NUMBER, isReadOnly = false)
            )
        )

        repository.setData(
            nodes = listOf(pushDay, pressBanca, aperturas),
            rules = listOf(rule),
            schemas = mapOf("n_press" to pressSchema)
        )

        viewModel = createViewModel()
        timeProvider.tick()
        advanceUntilIdle()

        val pushItem = viewModel.uiState.value.timelineItems.first()
        viewModel.onActionTriggered(pushItem.id, "COMPLETE")
        advanceUntilIdle()

        // Must prompt for leaf "pres banca inclinado" instead of bypassing its template
        val capturingState = viewModel.uiState.value
        assertNotNull(capturingState.captureSchema)
        assertEquals("pres banca inclinado", capturingState.captureTargetTitle)

        viewModel.onMetadataCaptured(
            capturingState.captureTargetId!!,
            """{"values":{"f_series":"5"}}"""
        )
        advanceUntilIdle()

        val finalState = viewModel.uiState.value
        assertNull(finalState.captureSchema)

        // Ensure "pres banca inclinado" kept its captured execution and wasn't overwritten by "{}"
        val pressExecutions = repository.executions.value.filter { it.nodeId == "n_press" }
        assertEquals(1, pressExecutions.size)
        assertEquals("""{"values":{"f_series":"5"}}""", pressExecutions.first().metadataJson)

        val pressSubNode = finalState.timelineItems.first().subNodes.first { it.title == "pres banca inclinado" }
        assertEquals(listOf("series" to "5"), pressSubNode.operationalMetadata)
    }

    private class FakeTimeProvider : TimeProvider {
        private val _ticker = MutableSharedFlow<Unit>(replay = 1)
        override val minuteTicker: Flow<Unit> = _ticker
        fun tick() { _ticker.tryEmit(Unit) }
        override fun now(): LocalTime = LocalTime.of(14, 0)
    }

    private class InMemoryTestRepository : ActivityRepository {
        private val nodesFlow = MutableStateFlow<List<ActivityNode>>(emptyList())
        private val rulesFlow = MutableStateFlow<List<ScheduleRule>>(emptyList())
        private val instancesFlow = MutableStateFlow<List<DailyInstance>>(emptyList())
        val executions = MutableStateFlow<List<ActivityExecution>>(emptyList())
        private var schemas = emptyMap<String, MetadataSchema>()

        fun setData(
            nodes: List<ActivityNode>,
            rules: List<ScheduleRule>,
            schemas: Map<String, MetadataSchema>
        ) {
            nodesFlow.value = nodes
            rulesFlow.value = rules
            this.schemas = schemas
        }

        override fun getActivityDefinitions(): Flow<List<ActivityDefinition>> = flowOf(emptyList())
        override fun getAllNodes(): Flow<List<ActivityNode>> = nodesFlow
        override suspend fun getActivityDefinitionById(id: String): ActivityDefinition? = null
        override suspend fun upsertActivityDefinition(activityDefinition: ActivityDefinition) {}
        override suspend fun deleteActivityDefinition(activityDefinition: ActivityDefinition) {}
        override fun getNodesForActivityDefinition(activityDefinitionId: String): Flow<List<ActivityNode>> = nodesFlow
        override suspend fun getNodesListForActivityDefinition(activityDefinitionId: String): List<ActivityNode> = nodesFlow.value
        override suspend fun getNodeById(id: String): ActivityNode? = nodesFlow.value.find { it.id == id }
        override suspend fun upsertNode(node: ActivityNode) {}
        override suspend fun deleteNode(node: ActivityNode) {}
        override suspend fun reorderNodes(nodeIds: List<String>) {}
        override suspend fun moveNode(nodeId: String, newParentId: String?) {}

        override suspend fun registerInstanceExecution(instance: DailyInstance, metadataJson: String) {
            val exec = ActivityExecution(
                id = UUID.randomUUID().toString(),
                nodeId = (instance.target as? ScheduleTarget.Node)?.id,
                dailyInstanceId = instance.id,
                scheduledDate = instance.scheduledDate,
                completedAt = System.currentTimeMillis() + executions.value.size,
                metadataJson = metadataJson,
                activityIdSnapshot = "gym",
                systemIdSnapshot = null,
                titleSnapshot = instance.titleSnapshot
            )
            executions.value = executions.value + exec
        }

        override fun getAllExecutions(): Flow<List<ActivityExecution>> = executions
        override fun getExecutionsForNode(nodeId: String): Flow<List<ActivityExecution>> = flowOf(emptyList())
        override fun getExecutionsForNodeOnDate(nodeId: String, scheduledDate: Long): Flow<List<ActivityExecution>> = flowOf(emptyList())
        override suspend fun deleteExecutionsForNodeOnDate(nodeId: String, scheduledDate: Long) {}
        override fun getAllRules(): Flow<List<ScheduleRule>> = rulesFlow
        override fun getAllExceptions(): Flow<List<ScheduleException>> = flowOf(emptyList())
        override fun getRulesForNode(nodeId: String): Flow<List<ScheduleRule>> = flowOf(emptyList())
        override suspend fun getRulesListForNode(nodeId: String): List<ScheduleRule> = emptyList()
        override fun getRulesForDefinition(definitionId: String): Flow<List<ScheduleRule>> = flowOf(emptyList())
        override suspend fun getRulesListForDefinition(definitionId: String): List<ScheduleRule> = emptyList()
        override fun getRulesForActivityTree(definitionId: String): Flow<List<ScheduleRule>> = flowOf(emptyList())
        override suspend fun upsertRule(rule: ScheduleRule) {}
        override suspend fun deleteRule(rule: ScheduleRule) {}
        override fun getExceptionsForRule(ruleId: String): Flow<List<ScheduleException>> = flowOf(emptyList())
        override suspend fun upsertException(exception: ScheduleException) {}
        override suspend fun deleteException(exception: ScheduleException) {}
        override fun getDailyInstancesForDate(date: Long): Flow<List<DailyInstance>> =
            MutableStateFlow(instancesFlow.value.filter { it.scheduledDate == date }).also { target ->
                // Delegate directly from instancesFlow via map in a real flow if needed
            }.let { flowOfInstancesForDate(date) }

        private fun flowOfInstancesForDate(date: Long): Flow<List<DailyInstance>> {
            val filtered = MutableStateFlow(instancesFlow.value.filter { it.scheduledDate == date })
            return instancesFlow.let { source ->
                kotlinx.coroutines.flow.flow {
                    source.collect { list -> emit(list.filter { it.scheduledDate == date }) }
                }
            }
        }

        override fun getDailyInstancesForDateRange(start: Long, end: Long): Flow<List<DailyInstance>> = flowOf(emptyList())
        override suspend fun upsertDailyInstance(instance: DailyInstance) {
            val rest = instancesFlow.value.filterNot { it.id == instance.id }
            instancesFlow.value = rest + instance
        }
        override suspend fun deleteDailyInstance(id: String) {
            instancesFlow.value = instancesFlow.value.filterNot { it.id == id }
        }
        override suspend fun getDailyInstanceByTarget(targetId: String, date: Long): DailyInstance? {
            return instancesFlow.value.find {
                it.scheduledDate == date && when (val t = it.target) {
                    is ScheduleTarget.Node -> t.id == targetId
                    is ScheduleTarget.Definition -> t.id == targetId
                    null -> false
                }
            }
        }
        override suspend fun getDailyInstanceBySourceRule(sourceRuleId: String, date: Long): DailyInstance? {
            return instancesFlow.value.find { it.scheduledDate == date && it.sourceRuleId == sourceRuleId }
        }
        override fun getNotesByQuery(instanceId: String?, date: Long, title: String): Flow<List<Note>> = flowOf(emptyList())
        override fun getNotesForDate(date: Long): Flow<List<Note>> = flowOf(emptyList())
        override suspend fun upsertNote(note: Note) {}
        override suspend fun deleteNote(note: Note) {}
        override fun getMetadataSchema(targetId: String, targetType: String): Flow<MetadataSchema?> = flowOf(schemas[targetId])
        override suspend fun upsertMetadataSchema(schema: MetadataSchema) {}
        override suspend fun deleteMetadataSchema(targetId: String, targetType: String) {}
        override fun getAllSystems(): Flow<List<LifeSystem>> = flowOf(emptyList())
        override suspend fun getSystemsList(): List<LifeSystem> = emptyList()
        override suspend fun getSystemById(id: String): LifeSystem? = null
        override suspend fun upsertSystem(system: LifeSystem) {}
        override suspend fun deleteSystem(system: LifeSystem) {}
    }
}
