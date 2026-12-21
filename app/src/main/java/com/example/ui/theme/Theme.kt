package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

data class LedgerSemanticColors(
    val income: Color,
    val incomeContainer: Color,
    val expense: Color,
    val expenseContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val cardBorder: Color
)

private val LightLedgerColors = LedgerSemanticColors(
    income = IncomeGreen,
    incomeContainer = IncomeGreenSoft,
    expense = TerracottaExpense,
    expenseContainer = TerracottaContainer,
    warning = BrassGold,
    warningContainer = BrassGoldSoft,
    heroStart = HeroEmeraldStart,
    heroEnd = HeroEmeraldEnd,
    cardBorder = WarmOutline
)

private val DarkLedgerColors = LedgerSemanticColors(
    income = EmeraldPrimaryDark,
    incomeContainer = Color(0xFF133A2E),
    expense = TerracottaDark,
    expenseContainer = TerracottaContainerDark,
    warning = Color(0xFFF0BE59),
    warningContainer = Color(0xFF3E3012),
    heroStart = Color(0xFF0A4735),
    heroEnd = Color(0xFF146B51),
    cardBorder = PineOutlineDark
)

val LocalLedgerColors = staticCompositionLocalOf { LightLedgerColors }

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = EmeraldOnPrimary,
    primaryContainer = EmeraldPrimaryContainer,
    onPrimaryContainer = EmeraldOnPrimaryContainer,
    secondary = IncomeGreen,
    onSecondary = Color.White,
    secondaryContainer = IncomeGreenSoft,
    onSecondaryContainer = EmeraldOnPrimaryContainer,
    tertiary = TerracottaExpense,
    onTertiary = TerracottaOnExpense,
    tertiaryContainer = TerracottaContainer,
    onTertiaryContainer = TerracottaOnContainer,
    background = AlabasterBackground,
    onBackground = InkOnSurface,
    surface = IvorySurface,
    onSurface = InkOnSurface,
    surfaceVariant = PaperSurfaceVariant,
    onSurfaceVariant = MutedInk,
    outline = WarmOutline,
    outlineVariant = WarmOutlineStrong,
    error = TerracottaExpense,
    onError = Color.White,
    errorContainer = TerracottaContainer,
    onErrorContainer = TerracottaOnContainer
)

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldPrimaryDark,
    onPrimary = EmeraldOnPrimaryDark,
    primaryContainer = EmeraldContainerDark,
    onPrimaryContainer = EmeraldOnContainerDark,
    secondary = EmeraldPrimaryDark,
    onSecondary = EmeraldOnPrimaryDark,
    secondaryContainer = Color(0xFF133A2E),
    onSecondaryContainer = EmeraldOnContainerDark,
    tertiary = TerracottaDark,
    onTertiary = TerracottaOnDark,
    tertiaryContainer = TerracottaContainerDark,
    onTertiaryContainer = TerracottaOnContainerDark,
    background = PineBackgroundDark,
    onBackground = PineOnSurfaceDark,
    surface = PineSurfaceDark,
    onSurface = PineOnSurfaceDark,
    surfaceVariant = PineSurfaceVariantDark,
    onSurfaceVariant = PineMutedDark,
    outline = PineOutlineDark,
    outlineVariant = Color(0xFF455C54),
    error = TerracottaDark,
    onError = TerracottaOnDark,
    errorContainer = TerracottaContainerDark,
    onErrorContainer = TerracottaOnContainerDark
)

@Composable
fun HisabKhataTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkLedgerColors else LightLedgerColors

    CompositionLocalProvider(LocalLedgerColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = HisabTypography,
            shapes = HisabShapes,
            content = content
        )
    }
}

object LedgerTheme {
    val colors: LedgerSemanticColors
        @Composable get() = LocalLedgerColors.current
}
