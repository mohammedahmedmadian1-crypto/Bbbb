package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

@Immutable
data class ScheduleColors(
    val shiftFill: Color,
    val shiftFillAlt: Color,
    val shiftFillHighlight: Color,
    val shiftText: Color,
    val emptyCell: Color,
    val headerBar: Color,
    val headerBarText: Color,
    val dayPanel: Color,
    val dayPanelText: Color,
    val gridBorder: Color,
    val gridBorderSubtle: Color,
    val conflictFill: Color,
    val conflictBorder: Color,
    val conflictText: Color,
    val overtimeFill: Color,
    val overtimeBorder: Color,
    val overtimeText: Color,
    val dependencyFill: Color,
    val dependencyText: Color,
    val missingSupFill: Color,
    val missingSupText: Color,
    val successFill: Color,
    val successText: Color
)

private val LightScheduleColors = ScheduleColors(
    shiftFill = ShiftSageGreen,
    shiftFillAlt = ShiftSageGreenLight,
    shiftFillHighlight = ShiftSageGreenHighlight,
    shiftText = Color(0xFF111810),
    emptyCell = CellWhiteLight,
    headerBar = SlateHeaderBar,
    headerBarText = SlateHeaderText,
    dayPanel = DayColumnGray,
    dayPanelText = DayColumnText,
    gridBorder = GridLineLight,
    gridBorderSubtle = GridLineSubtle,
    conflictFill = ConflictFill,
    conflictBorder = ConflictBorder,
    conflictText = ConflictText,
    overtimeFill = OvertimeFill,
    overtimeBorder = OvertimeBorder,
    overtimeText = OvertimeText,
    dependencyFill = DependencyFill,
    dependencyText = DependencyText,
    missingSupFill = MissingSupFill,
    missingSupText = MissingSupText,
    successFill = SuccessFill,
    successText = SuccessText
)

private val DarkScheduleColors = ScheduleColors(
    shiftFill = ShiftSageGreenDark,
    shiftFillAlt = Color(0xFF2B4622),
    shiftFillHighlight = Color(0xFF4C7E3B),
    shiftText = ShiftSageGreenDarkText,
    emptyCell = CellSurfaceDark,
    headerBar = SlateHeaderBarDark,
    headerBarText = Color(0xFFF0F2F1),
    dayPanel = DayColumnGrayDark,
    dayPanelText = Color(0xFFF0F2F1),
    gridBorder = GridLineDark,
    gridBorderSubtle = Color(0xFF394044),
    conflictFill = Color(0xFF5C2020),
    conflictBorder = Color(0xFFF97066),
    conflictText = Color(0xFFFEE4E2),
    overtimeFill = Color(0xFF523B0C),
    overtimeBorder = Color(0xFFFDB022),
    overtimeText = Color(0xFFFEF0C7),
    dependencyFill = Color(0xFF1D3A57),
    dependencyText = Color(0xFFD1E9FF),
    missingSupFill = Color(0xFF541C33),
    missingSupText = Color(0xFFFCE7F3),
    successFill = Color(0xFF1F3D1C),
    successText = Color(0xFFD7F2D0)
)

val LocalScheduleColors = staticCompositionLocalOf { LightScheduleColors }

private val LightColorScheme = lightColorScheme(
    primary = ForestPrimary,
    onPrimary = ForestOnPrimary,
    primaryContainer = ForestContainer,
    onPrimaryContainer = ForestOnContainer,
    secondary = SlateHeaderBar,
    onSecondary = Color.White,
    secondaryContainer = SurfaceVariantLight,
    onSecondaryContainer = TextPrimaryLight,
    tertiary = ShiftSageGreenHighlight,
    onTertiary = Color(0xFF111D0E),
    background = CanvasBackgroundLight,
    onBackground = TextPrimaryLight,
    surface = CellWhiteLight,
    onSurface = TextPrimaryLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = TextSecondaryLight,
    outline = GridLineSubtle,
    outlineVariant = Color(0xFFD5DAD7),
    error = ConflictBorder,
    onError = Color.White,
    errorContainer = ConflictFill,
    onErrorContainer = ConflictText
)

private val DarkColorScheme = darkColorScheme(
    primary = ShiftSageGreen,
    onPrimary = Color(0xFF132611),
    primaryContainer = ForestPrimaryDark,
    onPrimaryContainer = ShiftSageGreenLight,
    secondary = Color(0xFF9EA5A9),
    onSecondary = Color(0xFF1E2224),
    secondaryContainer = SurfaceVariantDark,
    onSecondaryContainer = TextPrimaryDark,
    background = CanvasBackgroundDark,
    onBackground = TextPrimaryDark,
    surface = CellSurfaceDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = TextSecondaryDark,
    outline = GridLineDark,
    outlineVariant = Color(0xFF2E3532),
    error = Color(0xFFF97066),
    onError = Color(0xFF3F0D0A),
    errorContainer = Color(0xFF5C2020),
    onErrorContainer = Color(0xFFFEE4E2)
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

object ScheduleTheme {
    val colors: ScheduleColors
        @Composable get() = LocalScheduleColors.current
}

@Composable
fun SmartScheduleTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    // Keep the flat spreadsheet style clean and authentic (disable dynamic purple/blue override)
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val scheduleColors = if (darkTheme) DarkScheduleColors else LightScheduleColors

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalScheduleColors provides scheduleColors
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
