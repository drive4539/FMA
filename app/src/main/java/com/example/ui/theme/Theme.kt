package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

enum class ThemeMode { SYSTEM, LIGHT, DARK }

@Immutable
data class FmaSemanticColors(
    val background: Color,
    val surface: Color,
    val elevatedSurface: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val border: Color,
    val cardBorder: Color,
    val accent: Color,
    val onAccent: Color,
    val accentContainer: Color,
    val navySurface: Color,
    val navySurfaceElevated: Color,
    val onNavySurface: Color,
    val income: Color,
    val incomeContainer: Color,
    val expense: Color,
    val expenseContainer: Color,
    val savings: Color,
    val savingsContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val isDark: Boolean
)

val LocalFmaColors = staticCompositionLocalOf {
    FmaSemanticColors(
        background = BackgroundLight,
        surface = SurfaceLight,
        elevatedSurface = ElevatedSurfaceLight,
        primaryText = PrimaryTextLight,
        secondaryText = SecondaryTextLight,
        border = BorderLight,
        cardBorder = BorderLight,
        accent = AccentEmeraldLight,
        onAccent = OnAccentEmeraldLight,
        accentContainer = AccentEmeraldContainerLight,
        navySurface = NavyPrimaryLight,
        navySurfaceElevated = Color(0xFF1F3554),
        onNavySurface = OnNavyPrimaryLight,
        income = IncomeLight,
        incomeContainer = IncomeContainerLight,
        expense = ExpenseLight,
        expenseContainer = ExpenseContainerLight,
        savings = SavingsBlueLight,
        savingsContainer = SavingsContainerLight,
        warning = WarningLight,
        warningContainer = WarningContainerLight,
        isDark = false
    )
}

val MaterialTheme.fmaColors: FmaSemanticColors
    @Composable
    @ReadOnlyComposable
    get() = LocalFmaColors.current

private val LightColorScheme = lightColorScheme(
    primary = NavyPrimaryLight,
    onPrimary = OnNavyPrimaryLight,
    primaryContainer = NavyContainerLight,
    onPrimaryContainer = OnNavyContainerLight,
    secondary = AccentEmeraldLight,
    onSecondary = OnAccentEmeraldLight,
    secondaryContainer = AccentEmeraldContainerLight,
    onSecondaryContainer = OnAccentEmeraldContainerLight,
    tertiary = SavingsBlueLight,
    onTertiary = Color.White,
    tertiaryContainer = SavingsContainerLight,
    onTertiaryContainer = Color(0xFF0A2558),
    background = BackgroundLight,
    onBackground = PrimaryTextLight,
    surface = SurfaceLight,
    onSurface = PrimaryTextLight,
    surfaceVariant = ElevatedSurfaceLight,
    onSurfaceVariant = SecondaryTextLight,
    surfaceContainerLowest = SurfaceLight,
    surfaceContainerLow = SurfaceLight,
    surfaceContainer = ElevatedSurfaceLight,
    surfaceContainerHigh = Color(0xFFECEFF4),
    outline = BorderLight,
    outlineVariant = BorderLight,
    error = ExpenseLight,
    onError = Color.White,
    errorContainer = ExpenseContainerLight,
    onErrorContainer = Color(0xFF7B1B24)
)

private val DarkColorScheme = darkColorScheme(
    primary = AccentEmeraldDark,
    onPrimary = OnAccentEmeraldDark,
    primaryContainer = AccentEmeraldContainerDark,
    onPrimaryContainer = OnAccentEmeraldContainerDark,
    secondary = AccentEmeraldDark,
    onSecondary = OnAccentEmeraldDark,
    secondaryContainer = ElevatedSurfaceDark,
    onSecondaryContainer = PrimaryTextDark,
    tertiary = SavingsBlueDark,
    onTertiary = Color(0xFF081F4D),
    tertiaryContainer = SavingsContainerDark,
    onTertiaryContainer = Color(0xFFD6E5FF),
    background = BackgroundDark,
    onBackground = PrimaryTextDark,
    surface = SurfaceDark,
    onSurface = PrimaryTextDark,
    surfaceVariant = ElevatedSurfaceDark,
    onSurfaceVariant = SecondaryTextDark,
    surfaceContainerLowest = BackgroundDark,
    surfaceContainerLow = SurfaceDark,
    surfaceContainer = SurfaceDark,
    surfaceContainerHigh = ElevatedSurfaceDark,
    outline = BorderDark,
    outlineVariant = BorderDark,
    error = ExpenseDark,
    onError = Color(0xFF470811),
    errorContainer = ExpenseContainerDark,
    onErrorContainer = Color(0xFFFFD9DF)
)

private val FmaShapes = Shapes(
    extraSmall = RoundedCornerShape(FmaRadius.xs),
    small = RoundedCornerShape(FmaRadius.sm),
    medium = RoundedCornerShape(FmaRadius.md),
    large = RoundedCornerShape(FmaRadius.lg),
    extraLarge = RoundedCornerShape(FmaRadius.xl)
)

@Composable
fun FmaTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    isBengali: Boolean = false,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) {
        FmaSemanticColors(
            background = BackgroundDark,
            surface = SurfaceDark,
            elevatedSurface = ElevatedSurfaceDark,
            primaryText = PrimaryTextDark,
            secondaryText = SecondaryTextDark,
            border = BorderDark,
            cardBorder = BorderDark,
            accent = AccentEmeraldDark,
            onAccent = OnAccentEmeraldDark,
            accentContainer = AccentEmeraldContainerDark,
            navySurface = NavySurfaceDark,
            navySurfaceElevated = Color(0xFF223654),
            onNavySurface = OnNavySurfaceDark,
            income = IncomeDark,
            incomeContainer = IncomeContainerDark,
            expense = ExpenseDark,
            expenseContainer = ExpenseContainerDark,
            savings = SavingsBlueDark,
            savingsContainer = SavingsContainerDark,
            warning = WarningDark,
            warningContainer = WarningContainerDark,
            isDark = true
        )
    } else {
        FmaSemanticColors(
            background = BackgroundLight,
            surface = SurfaceLight,
            elevatedSurface = ElevatedSurfaceLight,
            primaryText = PrimaryTextLight,
            secondaryText = SecondaryTextLight,
            border = BorderLight,
            cardBorder = BorderLight,
            accent = AccentEmeraldLight,
            onAccent = OnAccentEmeraldLight,
            accentContainer = AccentEmeraldContainerLight,
            navySurface = NavyPrimaryLight,
            navySurfaceElevated = Color(0xFF1F3554),
            onNavySurface = OnNavyPrimaryLight,
            income = IncomeLight,
            incomeContainer = IncomeContainerLight,
            expense = ExpenseLight,
            expenseContainer = ExpenseContainerLight,
            savings = SavingsBlueLight,
            savingsContainer = SavingsContainerLight,
            warning = WarningLight,
            warningContainer = WarningContainerLight,
            isDark = false
        )
    }

    CompositionLocalProvider(LocalFmaColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildFmaTypography(isBengali),
            shapes = FmaShapes,
            content = content
        )
    }
}
