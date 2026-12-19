package com.alan.routineos

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.alan.routineos.core.designsystem.component.RoutineBottomBar
import com.alan.routineos.core.designsystem.theme.RoutineTheme
import com.alan.routineos.core.designsystem.theme.ThemePreferencesManager
import com.alan.routineos.core.navigation.AppNavHost
import com.alan.routineos.core.navigation.AppRoutes
import com.alan.routineos.data.auth.AuthRepository
import com.alan.routineos.data.calendar.GoogleCalendarSyncManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var calendarSyncManager: GoogleCalendarSyncManager

    @Inject
    lateinit var themePreferencesManager: ThemePreferencesManager

    @Inject
    lateinit var authRepository: AuthRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val accentColor by themePreferencesManager.accentColor.collectAsState()
            val highContrast by themePreferencesManager.highContrast.collectAsState()

            RoutineTheme(
                accentColor = accentColor,
                highContrast = highContrast
            ) {
                val scope = rememberCoroutineScope()
                val permissionsLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) { results ->
                    if (results[Manifest.permission.READ_CALENDAR] == true) {
                        scope.launch {
                            calendarSyncManager.syncNow()
                        }
                    }
                }

                LaunchedEffect(Unit) {
                    val toRequest = mutableListOf<String>()
                    if (ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.READ_CALENDAR
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        toRequest.add(Manifest.permission.READ_CALENDAR)
                    } else {
                        calendarSyncManager.syncNow()
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        toRequest.add(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    if (toRequest.isNotEmpty()) {
                        permissionsLauncher.launch(toRequest.toTypedArray())
                    }
                }

                val navController = rememberNavController()
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route

                val navigateTab: (String) -> Unit = { route ->
                    if (currentRoute == AppRoutes.Account.route) {
                        navController.popBackStack(AppRoutes.Account.route, inclusive = true)
                    }
                    navController.navigate(route) {
                        popUpTo(navController.graph.startDestinationId) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }

                val bottomBar: @Composable () -> Unit = {
                    RoutineBottomBar {
                        BottomNavItem(
                            label = "Hoy",
                            selectedIcon = Icons.Filled.Today,
                            unselectedIcon = Icons.Outlined.Today,
                            isSelected = currentRoute == AppRoutes.Today.route,
                            testTag = "nav_today",
                            onClick = { navigateTab(AppRoutes.Today.route) }
                        )
                        BottomNavItem(
                            label = "Agenda",
                            selectedIcon = Icons.Filled.CalendarMonth,
                            unselectedIcon = Icons.Outlined.CalendarMonth,
                            isSelected = currentRoute == AppRoutes.Planning.route,
                            testTag = "nav_planning",
                            onClick = { navigateTab(AppRoutes.Planning.route) }
                        )
                        BottomNavItem(
                            label = "Métricas",
                            selectedIcon = Icons.Filled.Insights,
                            unselectedIcon = Icons.Outlined.Insights,
                            isSelected = currentRoute == AppRoutes.Stats.route,
                            testTag = "nav_stats",
                            onClick = { navigateTab(AppRoutes.Stats.route) }
                        )
                    }
                }

                AppNavHost(
                    navController = navController,
                    bottomBar = bottomBar
                )
            }
        }
    }
}

@Composable
private fun RowScope.BottomNavItem(
    label: String,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    isSelected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) RoutineTheme.colors.primary else RoutineTheme.colors.onSurfaceVariant,
        label = "navColor"
    )
    val indicatorColor by animateColorAsState(
        targetValue = if (isSelected) RoutineTheme.colors.primary.copy(alpha = 0.14f) else Color.Transparent,
        label = "navIndicatorColor"
    )

    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .padding(vertical = 6.dp, horizontal = 4.dp)
            .clip(RoutineTheme.shapes.small)
            .background(indicatorColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = RoutineTheme.colors.primary),
                onClick = onClick
            )
            .defaultMinSize(minHeight = 48.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (isSelected) selectedIcon else unselectedIcon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.padding(top = 2.dp))
        Text(
            text = label.uppercase(),
            style = RoutineTheme.typography.codeSm.copy(
                fontSize = 10.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                letterSpacing = 0.8.sp
            ),
            color = contentColor,
            maxLines = 1
        )
    }
}
