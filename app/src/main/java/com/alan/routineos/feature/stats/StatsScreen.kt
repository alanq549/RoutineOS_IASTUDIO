package com.alan.routineos.feature.stats

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alan.routineos.core.designsystem.component.RoutineEmptyState
import com.alan.routineos.core.designsystem.component.RoutineScaffold
import com.alan.routineos.core.designsystem.theme.RoutineTheme
import com.alan.routineos.feature.stats.components.*
import com.alan.routineos.feature.stats.model.StatsPeriod

@Composable
fun StatsScreen(
    uiState: StatsUiState,
    onPeriodSelected: (StatsPeriod) -> Unit,
    modifier: Modifier = Modifier,
    onNavigateToAccount: (() -> Unit)? = null,
    bottomBar: @Composable () -> Unit = {}
) {
    RoutineScaffold(
        modifier = modifier,
        topBar = {
            StatsHeader(
                selectedPeriod = uiState.selectedPeriod,
                onPeriodSelected = onPeriodSelected,
                onNavigateToAccount = onNavigateToAccount
            )
        },
        bottomBar = bottomBar
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (uiState.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = RoutineTheme.colors.primary)
                }
            } else if (uiState.historySnapshot == null || uiState.historySnapshot.totalOccurrences == 0) {
                EmptyStatsView()
            } else {
                StatsScrollableContent(uiState)
            }
        }
    }
}

@Composable
private fun StatsHeader(
    selectedPeriod: StatsPeriod,
    onPeriodSelected: (StatsPeriod) -> Unit,
    modifier: Modifier = Modifier,
    onNavigateToAccount: (() -> Unit)? = null
) {
    val borderColor = RoutineTheme.colors.border.copy(alpha = 0.35f)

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
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(RoutineTheme.colors.primary, CircleShape)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "MÉTRICAS Y RENDIMIENTO",
                            style = RoutineTheme.typography.codeSm.copy(letterSpacing = 1.2.sp, fontSize = 10.sp),
                            color = RoutineTheme.colors.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Estadísticas",
                        style = RoutineTheme.typography.displayLarge.copy(fontSize = 28.sp),
                        color = RoutineTheme.colors.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (onNavigateToAccount != null) {
                    Surface(
                        onClick = onNavigateToAccount,
                        shape = CircleShape,
                        color = RoutineTheme.colors.surface2,
                        border = androidx.compose.foundation.BorderStroke(1.dp, RoutineTheme.colors.border.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("stats_account_button")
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

            Spacer(modifier = Modifier.height(14.dp))

            StatsPeriodSelector(
                selectedPeriod = selectedPeriod,
                onPeriodSelected = onPeriodSelected,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun StatsScrollableContent(uiState: StatsUiState) {
    val snapshot = uiState.historySnapshot!!
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = RoutineTheme.spacing.marginMobile)
            .padding(top = RoutineTheme.spacing.md, bottom = RoutineTheme.spacing.xl),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // OBSIDIAN HUD METRICS MATRIX (2x2 Grid)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HudMetricCard(
                label = "CUMPLIMIENTO",
                value = snapshot.completionRate?.let { "${(it * 100).toInt()}%" } ?: "0%",
                accent = RoutineTheme.colors.primary,
                codeHint = "ACC_RATE",
                modifier = Modifier.weight(1f)
            )
            val activeDaysCount = snapshot.dailyStats.count { it.completedCount > 0 }
            val totalDaysCount = snapshot.dailyStats.size.coerceAtLeast(1)
            HudMetricCard(
                label = "DÍAS ACTIVOS",
                value = "$activeDaysCount de $totalDaysCount",
                accent = RoutineTheme.colors.primary,
                codeHint = "DAYS_ACT",
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HudMetricCard(
                label = "CARGA PLANIFICADA",
                value = snapshot.plannedHours?.let { "${it.toInt()} h" } ?: "0 h",
                accent = RoutineTheme.colors.onSurface,
                codeHint = "PLAN_HRS",
                modifier = Modifier.weight(1f)
            )
            HudMetricCard(
                label = "TIEMPO EJECUTADO",
                value = snapshot.executedHours?.let { "${it.toInt()} h" } ?: "0 h",
                accent = RoutineTheme.colors.primary,
                codeHint = "EXEC_HRS",
                modifier = Modifier.weight(1f)
            )
        }

        if (snapshot.deadlinesTotal > 0) {
            Surface(
                color = RoutineTheme.colors.surface1,
                shape = RoutineTheme.shapes.medium,
                border = androidx.compose.foundation.BorderStroke(1.dp, RoutineTheme.colors.border.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(RoutineTheme.colors.primary, CircleShape)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "COMPROMISOS A TIEMPO",
                            style = RoutineTheme.typography.codeSm.copy(fontSize = 11.sp, letterSpacing = 0.8.sp, fontWeight = FontWeight.Bold),
                            color = RoutineTheme.colors.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "${snapshot.deadlinesMet} / ${snapshot.deadlinesTotal}",
                        style = RoutineTheme.typography.dataMedium.copy(fontWeight = FontWeight.Bold, fontSize = 14.sp),
                        color = if (snapshot.deadlinesMet == snapshot.deadlinesTotal) RoutineTheme.colors.primary else RoutineTheme.colors.warning
                    )
                }
            }
        }

        // PERIOD-SPECIFIC CONTENT (Focused & High-Density UX)
        AnimatedContent(
            targetState = uiState.selectedPeriod,
            transitionSpec = {
                fadeIn(animationSpec = tween(250)) togetherWith fadeOut(animationSpec = tween(250))
            },
            label = "StatsViewAnimation"
        ) { period ->
            when (period) {
                StatsPeriod.MONTH -> {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        val currentYm = java.time.YearMonth.now()
                        val monthStats = snapshot.monthlyStats.find { it.yearMonth == currentYm } ?: snapshot.monthlyStats.firstOrNull()
                        monthStats?.let { 
                            MonthlyCycleView(monthStats = it)
                        }
                        if (snapshot.systemAdherence.isNotEmpty()) {
                            AdherenceList(
                                title = "Adherencia por Área",
                                systems = snapshot.systemAdherence
                            )
                        }
                    }
                }
                StatsPeriod.YEAR -> {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        YearlyCycleView(year = java.time.LocalDate.now().year.toString(), months = snapshot.monthlyStats)
                        if (snapshot.systemAdherence.isNotEmpty()) {
                            AdherenceList(
                                title = "Adherencia por Área",
                                systems = snapshot.systemAdherence
                            )
                        }
                    }
                }
                else -> {
                    WeeklyRhythmView(days = snapshot.dailyStats)
                }
            }
        }
    }
}

@Composable
private fun HudMetricCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: Color = RoutineTheme.colors.primary,
    codeHint: String = ""
) {
    Surface(
        color = RoutineTheme.colors.surface1,
        shape = RoutineTheme.shapes.medium,
        border = androidx.compose.foundation.BorderStroke(1.dp, RoutineTheme.colors.border.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(accent, CircleShape)
                    )
                    Text(
                        text = label,
                        style = RoutineTheme.typography.codeSm.copy(
                            fontSize = 10.sp,
                            letterSpacing = 0.8.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = RoutineTheme.colors.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = value,
                style = RoutineTheme.typography.dataHero.copy(
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.02).sp
                ),
                color = accent
            )
        }
    }
}

@Composable
private fun EmptyStatsView() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = RoutineTheme.spacing.marginMobile),
        contentAlignment = Alignment.Center
    ) {
        RoutineEmptyState(
            title = "Sin actividad registrada",
            description = "Completa actividades o rutinas en la pestaña Hoy para ver tu progreso y tendencias.",
            icon = Icons.Default.Insights
        )
    }
}
