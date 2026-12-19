package com.alan.routineos.core.designsystem.color

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class RoutineColorScheme(
    val background: Color,
    val surface1: Color,
    val surface2: Color,
    val surface3: Color,
    val border: Color,
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val error: Color,
    val onPrimary: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val surfaceContainerLowest: Color = Color(0xFF0A0D12),
    val surfaceContainerHighest: Color = Color(0xFF252A31),
    val outlineVariant: Color = Color(0xFF232A34),
    val outline: Color = Color(0xFF3C4A42),
    val roleEvent: Color = Color(0xFF5AF0B3),
    val roleTask: Color = Color(0xFFA4C8FF),
    val roleReminder: Color = Color(0xFFFBBF24),
    val warning: Color = Color(0xFFFBBF24)
)

val DarkRoutineColorScheme = RoutineColorScheme(
    background = Color(0xFF0A0D12),
    surface1 = Color(0xFF12161D),
    surface2 = Color(0xFF171C24),
    surface3 = Color(0xFF252A31),
    border = Color(0xFF232A34),
    primary = Color(0xFF5AF0B3),
    secondary = Color(0xFFA4C8FF),
    tertiary = Color(0xFFDBD1FF),
    error = Color(0xFFFFB4AB),
    onPrimary = Color(0xFF0A0D12),
    onSurface = Color(0xFFDEE3EB),
    onSurfaceVariant = Color(0xFF85948B),
    surfaceContainerLowest = Color(0xFF0A0D12),
    surfaceContainerHighest = Color(0xFF252A31),
    outlineVariant = Color(0xFF232A34),
    outline = Color(0xFF3C4A42),
    roleEvent = Color(0xFF5AF0B3),
    roleTask = Color(0xFFA4C8FF),
    roleReminder = Color(0xFFFBBF24),
    warning = Color(0xFFFBBF24)
)

val HighContrastDarkRoutineColorScheme = DarkRoutineColorScheme.copy(
    background = Color(0xFF05070A),
    surface1 = Color(0xFF0F131A),
    surface2 = Color(0xFF171D26),
    surface3 = Color(0xFF232A36),
    border = Color(0xFF3E4C5E),
    outlineVariant = Color(0xFF3E4C5E),
    onSurface = Color(0xFFFFFFFF),
    onSurfaceVariant = Color(0xFFB5C4BA)
)

val LocalRoutineColors = staticCompositionLocalOf {
    DarkRoutineColorScheme
}
