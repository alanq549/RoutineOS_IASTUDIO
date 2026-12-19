package com.alan.routineos.domain.usecase

import com.alan.routineos.domain.model.*
import com.alan.routineos.domain.repository.ActivityRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GetHierarchicalTimelineRuleFilterTest {

    // Nov 18, 2026 = Wednesday (3), Nov 19, 2026 = Thursday (4), Nov 20, 2026 = Friday (5)
    private val wednesday = LocalDate.of(2026, 11, 18)
    private val thursday = LocalDate.of(2026, 11, 19)
    private val friday = LocalDate.of(2026, 11, 20)

    @Test
    fun `routine with multi-day rule only loads subphases matching current day`() = runTest {
        val gymDef = ActivityDefinition("gym", "gym", "rutina de ejercicios")

        val pierna = ActivityNode("n_pierna", "gym", null, 0, "día de pierna")
        val pushDay = ActivityNode("n_push", "gym", null, 1, "push day")
        val pullDay = ActivityNode("n_pull", "gym", null, 2, "pull day")

        val pushExercises = listOf(
            ActivityNode("e1", "gym", "n_push", 0, "elevación de hombros laterales"),
            ActivityNode("e2", "gym", "n_push", 1, "pres banca inclinado"),
            ActivityNode("e3", "gym", "n_push", 2, "aperturas"),
            ActivityNode("e4", "gym", "n_push", 3, "triceps"),
            ActivityNode("e5", "gym", "n_push", 4, "fondos")
        )

        val rules = listOf(
            ScheduleRule(
                id = "r_gym",
                target = ScheduleTarget.Definition("gym"),
                type = ScheduleRuleType.FIXED_DAYS,
                daysOfWeek = setOf(3, 4, 5), // M, J, V
                startTime = 840 // 14:00
            ),
            ScheduleRule(
                id = "r_pierna",
                target = ScheduleTarget.Node("n_pierna"),
                type = ScheduleRuleType.FIXED_DAYS,
                daysOfWeek = setOf(3), // M only
                startTime = 840
            ),
            ScheduleRule(
                id = "r_push",
                target = ScheduleTarget.Node("n_push"),
                type = ScheduleRuleType.FIXED_DAYS,
                daysOfWeek = setOf(4), // J only
                startTime = 840
            ),
            ScheduleRule(
                id = "r_pull",
                target = ScheduleTarget.Node("n_pull"),
                type = ScheduleRuleType.FIXED_DAYS,
                daysOfWeek = setOf(5), // V only
                startTime = 840
            )
        )

        val repository = object : FakeRepo() {
            override fun getActivityDefinitions() = flowOf(listOf(gymDef))
            override fun getAllNodes() = flowOf(listOf(pierna, pushDay, pullDay) + pushExercises)
            override fun getAllRules() = flowOf(rules)
        }

        val conflictDetector = ConflictDetectorUseCase()
        val resolveTimeline = ResolveTimelineUseCase(
            repository,
            TimelineResolutionEngine(),
            conflictDetector,
            SuggestionEngine(conflictDetector)
        )
        val useCase = GetHierarchicalTimelineUseCase(repository, resolveTimeline)

        // Thursday: ONLY push day + 5 exercises under gym
        val thursdayTimeline = useCase(thursday).first()
        assertEquals(1, thursdayTimeline.size)
        val gymThursday = thursdayTimeline[0]
        assertEquals("gym", gymThursday.root.instance.titleSnapshot)
        assertEquals(1, gymThursday.children.size)
        assertEquals("push day", gymThursday.children[0].root.instance.titleSnapshot)
        assertEquals(5, gymThursday.children[0].children.size)
        assertEquals(5, gymThursday.totalCount)

        // Wednesday: ONLY día de pierna
        val wedTimeline = useCase(wednesday).first()
        assertEquals(1, wedTimeline.size)
        assertEquals(listOf("día de pierna"), wedTimeline[0].children.map { it.root.instance.titleSnapshot })
        assertEquals(1, wedTimeline[0].totalCount)

        // Friday: ONLY pull day
        val friTimeline = useCase(friday).first()
        assertEquals(1, friTimeline.size)
        assertEquals(listOf("pull day"), friTimeline[0].children.map { it.root.instance.titleSnapshot })
        assertEquals(1, friTimeline[0].totalCount)
    }

    @Test
    fun `unscheduled structural child without any rule remains visible inside scheduled parent`() = runTest {
        val def = ActivityDefinition("d1", "Morning", "Desc")
        val step1 = ActivityNode("s1", "d1", null, 0, "Siempre incluido")
        val stepFri = ActivityNode("s2", "d1", null, 1, "Solo viernes")

        val rules = listOf(
            ScheduleRule(
                id = "r_def",
                target = ScheduleTarget.Definition("d1"),
                type = ScheduleRuleType.FIXED_DAYS,
                daysOfWeek = (1..7).toSet(),
                startTime = 480
            ),
            ScheduleRule(
                id = "r_fri",
                target = ScheduleTarget.Node("s2"),
                type = ScheduleRuleType.FIXED_DAYS,
                daysOfWeek = setOf(5),
                startTime = 500
            )
        )

        val repository = object : FakeRepo() {
            override fun getActivityDefinitions() = flowOf(listOf(def))
            override fun getAllNodes() = flowOf(listOf(step1, stepFri))
            override fun getAllRules() = flowOf(rules)
        }

        val conflictDetector = ConflictDetectorUseCase()
        val resolveTimeline = ResolveTimelineUseCase(
            repository,
            TimelineResolutionEngine(),
            conflictDetector,
            SuggestionEngine(conflictDetector)
        )
        val useCase = GetHierarchicalTimelineUseCase(repository, resolveTimeline)

        val thursdayEntries = useCase(thursday).first()
        assertEquals(1, thursdayEntries.size)
        val childTitlesThu = thursdayEntries[0].children.map { it.root.instance.titleSnapshot }
        assertEquals(listOf("Siempre incluido"), childTitlesThu)

        val fridayEntries = useCase(friday).first()
        assertEquals(1, fridayEntries.size)
        val childTitlesFri = fridayEntries[0].children.map { it.root.instance.titleSnapshot }
        assertTrue(childTitlesFri.containsAll(listOf("Siempre incluido", "Solo viernes")))
    }

    private open class FakeRepo : ActivityRepository {
        override fun getActivityDefinitions(): Flow<List<ActivityDefinition>> = flowOf(emptyList())
        override fun getAllNodes(): Flow<List<ActivityNode>> = flowOf(emptyList())
        override suspend fun getActivityDefinitionById(id: String): ActivityDefinition? = null
        override suspend fun upsertActivityDefinition(activityDefinition: ActivityDefinition) {}
        override suspend fun deleteActivityDefinition(activityDefinition: ActivityDefinition) {}
        override fun getNodesForActivityDefinition(activityDefinitionId: String): Flow<List<ActivityNode>> = flowOf(emptyList())
        override suspend fun getNodesListForActivityDefinition(activityDefinitionId: String): List<ActivityNode> = emptyList()
        override suspend fun getNodeById(id: String): ActivityNode? = null
        override suspend fun upsertNode(node: ActivityNode) {}
        override suspend fun deleteNode(node: ActivityNode) {}
        override suspend fun reorderNodes(nodeIds: List<String>) {}
        override suspend fun moveNode(nodeId: String, newParentId: String?) {}
        override suspend fun registerInstanceExecution(instance: DailyInstance, metadataJson: String) {}
        override fun getAllExecutions(): Flow<List<ActivityExecution>> = flowOf(emptyList())
        override fun getExecutionsForNode(nodeId: String): Flow<List<ActivityExecution>> = flowOf(emptyList())
        override fun getExecutionsForNodeOnDate(nodeId: String, scheduledDate: Long): Flow<List<ActivityExecution>> = flowOf(emptyList())
        override suspend fun deleteExecutionsForNodeOnDate(nodeId: String, scheduledDate: Long) {}
        override fun getAllRules(): Flow<List<ScheduleRule>> = flowOf(emptyList())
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
        override fun getDailyInstancesForDate(date: Long): Flow<List<DailyInstance>> = flowOf(emptyList())
        override fun getDailyInstancesForDateRange(start: Long, end: Long): Flow<List<DailyInstance>> = flowOf(emptyList())
        override suspend fun upsertDailyInstance(instance: DailyInstance) {}
        override suspend fun deleteDailyInstance(id: String) {}
        override suspend fun getDailyInstanceByTarget(targetId: String, date: Long): DailyInstance? = null
        override fun getNotesByQuery(instanceId: String?, date: Long, title: String): Flow<List<Note>> = flowOf(emptyList())
        override fun getNotesForDate(date: Long): Flow<List<Note>> = flowOf(emptyList())
        override suspend fun upsertNote(note: Note) {}
        override suspend fun deleteNote(note: Note) {}
        override fun getMetadataSchema(targetId: String, targetType: String): Flow<MetadataSchema?> = flowOf(null)
        override suspend fun upsertMetadataSchema(schema: MetadataSchema) {}
        override suspend fun deleteMetadataSchema(targetId: String, targetType: String) {}
        override fun getAllSystems(): Flow<List<LifeSystem>> = flowOf(emptyList())
        override suspend fun getSystemsList(): List<LifeSystem> = emptyList()
        override suspend fun getSystemById(id: String): LifeSystem? = null
        override suspend fun upsertSystem(system: LifeSystem) {}
        override suspend fun deleteSystem(system: LifeSystem) {}
    }
}
