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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class ThemeMode { SYSTEM, LIGHT, DARK }

@Immutable
data class FmaSemanticColors(
    val income: Color,
    val incomeContainer: Color,
    val expense: Color,
    val expenseContainer: Color,
    val savings: Color,
    val savingsContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val cardBorder: Color,
    val isDark: Boolean
)

val LocalFmaColors = staticCompositionLocalOf {
    FmaSemanticColors(
        income = IncomeGreenLight,
        incomeContainer = IncomeGreenContainerLight,
        expense = ExpenseCoralLight,
        expenseContainer = ExpenseCoralContainerLight,
        savings = SavingsBlueLight,
        savingsContainer = SavingsBlueContainerLight,
        warning = WarningAmberLight,
        warningContainer = WarningAmberContainerLight,
        cardBorder = OutlineLight,
        isDark = false
    )
}

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimaryLight,
    onPrimary = OnEmeraldLight,
    primaryContainer = EmeraldContainerLight,
    onPrimaryContainer = OnEmeraldContainerLight,
    secondary = SlateSecondaryLight,
    onSecondary = OnSlateLight,
    secondaryContainer = SlateContainerLight,
    onSecondaryContainer = OnSlateContainerLight,
    tertiary = SavingsBlueLight,
    onTertiary = Color.White,
    tertiaryContainer = SavingsBlueContainerLight,
    onTertiaryContainer = Color(0xFF0A2558),
    background = BackgroundLight,
    onBackground = Color(0xFF0F1714),
    surface = SurfaceLight,
    onSurface = Color(0xFF0F1714),
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = Color(0xFF46554E),
    outline = OutlineLight,
    error = ExpenseCoralLight,
    onError = Color.White,
    errorContainer = ExpenseCoralContainerLight,
    onErrorContainer = Color(0xFF69120D)
)

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldPrimaryDark,
    onPrimary = OnEmeraldDark,
    primaryContainer = EmeraldContainerDark,
    onPrimaryContainer = OnEmeraldContainerDark,
    secondary = SlateSecondaryDark,
    onSecondary = OnSlateDark,
    secondaryContainer = SlateContainerDark,
    onSecondaryContainer = OnSlateContainerDark,
    tertiary = SavingsBlueDark,
    onTertiary = Color(0xFF072357),
    tertiaryContainer = SavingsBlueContainerDark,
    onTertiaryContainer = Color(0xFFDBEAFE),
    background = BackgroundDark,
    onBackground = Color(0xFFEAF2EE),
    surface = SurfaceDark,
    onSurface = Color(0xFFEAF2EE),
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = Color(0xFFA7B8B0),
    outline = OutlineDark,
    error = ExpenseCoralDark,
    onError = Color(0xFF470811),
    errorContainer = ExpenseCoralContainerDark,
    onErrorContainer = Color(0xFFFFD9DF)
)

private val FmaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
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
            income = IncomeGreenDark,
            incomeContainer = IncomeGreenContainerDark,
            expense = ExpenseCoralDark,
            expenseContainer = ExpenseCoralContainerDark,
            savings = SavingsBlueDark,
            savingsContainer = SavingsBlueContainerDark,
            warning = WarningAmberDark,
            warningContainer = WarningAmberContainerDark,
            cardBorder = OutlineDark,
            isDark = true
        )
    } else {
        FmaSemanticColors(
            income = IncomeGreenLight,
            incomeContainer = IncomeGreenContainerLight,
            expense = ExpenseCoralLight,
            expenseContainer = ExpenseCoralContainerLight,
            savings = SavingsBlueLight,
            savingsContainer = SavingsBlueContainerLight,
            warning = WarningAmberLight,
            warningContainer = WarningAmberContainerLight,
            cardBorder = OutlineLight,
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
