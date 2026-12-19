package com.alan.routineos.core.designsystem.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.alan.routineos.core.designsystem.color.DarkRoutineColorScheme
import com.alan.routineos.core.designsystem.color.HighContrastDarkRoutineColorScheme
import com.alan.routineos.core.designsystem.color.LocalRoutineColors
import com.alan.routineos.core.designsystem.color.RoutineColorScheme
import com.alan.routineos.core.designsystem.dimension.LocalRoutineDimensions
import com.alan.routineos.core.designsystem.dimension.RoutineDimensions
import com.alan.routineos.core.designsystem.shape.LocalRoutineShapes
import com.alan.routineos.core.designsystem.shape.RoutineShapes
import com.alan.routineos.core.designsystem.spacing.LocalRoutineSpacing
import com.alan.routineos.core.designsystem.spacing.RoutineSpacing
import com.alan.routineos.core.designsystem.typography.LocalRoutineTypography
import com.alan.routineos.core.designsystem.typography.RoutineTypography

object RoutineTheme {
    val colors: RoutineColorScheme
        @Composable
        @ReadOnlyComposable
        get() = LocalRoutineColors.current

    val typography: RoutineTypography
        @Composable
        @ReadOnlyComposable
        get() = LocalRoutineTypography.current

    val spacing: RoutineSpacing
        @Composable
        @ReadOnlyComposable
        get() = LocalRoutineSpacing.current

    val shapes: RoutineShapes
        @Composable
        @ReadOnlyComposable
        get() = LocalRoutineShapes.current

    val dimensions: RoutineDimensions
        @Composable
        @ReadOnlyComposable
        get() = LocalRoutineDimensions.current
}

@Composable
fun RoutineTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accentColor: Color = Color(0xFF5AF0B3),
    highContrast: Boolean = false,
    content: @Composable () -> Unit
) {
    val baseColors = if (highContrast) HighContrastDarkRoutineColorScheme else DarkRoutineColorScheme
    val colors = baseColors.copy(
        primary = accentColor,
        roleEvent = accentColor
    )
    val routineTypography = RoutineTypography()
    val routineShapes = RoutineShapes()

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = false
                    isAppearanceLightNavigationBars = false
                }
            }
        }
    }

    val materialColorScheme = darkColorScheme(
        primary = colors.primary,
        secondary = colors.secondary,
        tertiary = colors.tertiary,
        background = colors.background,
        surface = colors.surface1,
        surfaceVariant = colors.surface2,
        surfaceContainerLow = colors.surface1,
        surfaceContainer = colors.surface2,
        surfaceContainerHigh = colors.surface3,
        surfaceContainerHighest = colors.surfaceContainerHighest,
        error = colors.error,
        onPrimary = colors.onPrimary,
        onSurface = colors.onSurface,
        onSurfaceVariant = colors.onSurfaceVariant,
        outline = colors.border,
        outlineVariant = colors.outlineVariant
    )

    val materialShapes = Shapes(
        small = routineShapes.small,
        medium = routineShapes.medium,
        large = routineShapes.large
    )

    CompositionLocalProvider(
        LocalRoutineColors provides colors,
        LocalRoutineSpacing provides RoutineSpacing(),
        LocalRoutineTypography provides routineTypography,
        LocalRoutineShapes provides routineShapes,
        LocalRoutineDimensions provides RoutineDimensions()
    ) {
        MaterialTheme(
            colorScheme = materialColorScheme,
            typography = routineTypography.toMaterialTypography(),
            shapes = materialShapes,
            content = content
        )
    }
}
