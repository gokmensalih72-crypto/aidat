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

@Immutable
data class SemanticColors(
    val headerBgStart: Color,
    val headerBgEnd: Color,
    val headerOnBg: Color,
    val headerSubtext: Color,
    val positive: Color,
    val positiveContainer: Color,
    val onPositiveContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val onDangerContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val onInfoContainer: Color,
    val extraIncome: Color,
    val extraIncomeContainer: Color,
    val onExtraIncomeContainer: Color,
    val cardBorder: Color
)

private val LightSemanticColors = SemanticColors(
    headerBgStart = Navy900,
    headerBgEnd = Navy800,
    headerOnBg = Color.White,
    headerSubtext = Slate300,
    positive = Emerald600,
    positiveContainer = Emerald50,
    onPositiveContainer = Emerald700,
    warning = Amber600,
    warningContainer = Amber50,
    onWarningContainer = Amber700,
    danger = Rose600,
    dangerContainer = Rose50,
    onDangerContainer = Rose700,
    info = Indigo600,
    infoContainer = Indigo50,
    onInfoContainer = Indigo700,
    extraIncome = Teal600,
    extraIncomeContainer = Teal50,
    onExtraIncomeContainer = Teal700,
    cardBorder = Slate200
)

private val DarkSemanticColors = SemanticColors(
    headerBgStart = Navy950,
    headerBgEnd = DarkSurfaceContainer,
    headerOnBg = Color.White,
    headerSubtext = Slate400,
    positive = Emerald400,
    positiveContainer = Color(0xFF0A2E23),
    onPositiveContainer = Emerald400,
    warning = Amber400,
    warningContainer = Color(0xFF2D210B),
    onWarningContainer = Amber400,
    danger = Rose400,
    dangerContainer = Color(0xFF33121E),
    onDangerContainer = Rose400,
    info = Color(0xFF818CF8),
    infoContainer = Color(0xFF1E2246),
    onInfoContainer = Color(0xFFA5B4FC),
    extraIncome = Color(0xFF2DD4BF),
    extraIncomeContainer = Color(0xFF0B2C2B),
    onExtraIncomeContainer = Color(0xFF5EEAD4),
    cardBorder = DarkOutline
)

val LocalSemanticColors = staticCompositionLocalOf { LightSemanticColors }

private val LightColorScheme = lightColorScheme(
    primary = Emerald600,
    onPrimary = Color.White,
    primaryContainer = Emerald100,
    onPrimaryContainer = Emerald700,
    secondary = Navy900,
    onSecondary = Color.White,
    secondaryContainer = Slate200,
    onSecondaryContainer = Navy900,
    tertiary = Indigo600,
    onTertiary = Color.White,
    tertiaryContainer = Indigo100,
    onTertiaryContainer = Indigo700,
    error = Rose600,
    onError = Color.White,
    errorContainer = Rose50,
    onErrorContainer = Rose700,
    background = Slate50,
    onBackground = Navy900,
    surface = Color.White,
    onSurface = Navy900,
    surfaceVariant = Slate100,
    onSurfaceVariant = Slate600,
    outline = Slate200,
    outlineVariant = Slate300,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAFBFD),
    surfaceContainer = Slate100,
    surfaceContainerHigh = Color(0xFFE9EEF4),
    surfaceContainerHighest = Slate200
)

private val DarkColorScheme = darkColorScheme(
    primary = Emerald500,
    onPrimary = Navy950,
    primaryContainer = Color(0xFF064E3B),
    onPrimaryContainer = Emerald100,
    secondary = Slate300,
    onSecondary = Navy950,
    secondaryContainer = DarkSurfaceContainerHigh,
    onSecondaryContainer = Color.White,
    tertiary = Color(0xFF818CF8),
    onTertiary = Navy950,
    tertiaryContainer = Color(0xFF312E81),
    onTertiaryContainer = Indigo100,
    error = Rose400,
    onError = Navy950,
    errorContainer = Color(0xFF4C0519),
    onErrorContainer = Rose100,
    background = DarkSurface,
    onBackground = Color(0xFFF1F5F9),
    surface = DarkSurfaceContainer,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = DarkSurfaceContainerHigh,
    onSurfaceVariant = Slate400,
    outline = DarkOutline,
    outlineVariant = Color(0xFF23304A),
    surfaceContainerLowest = Navy950,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = Color(0xFF253452)
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AidatTakipTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalSemanticColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content
        )
    }
}

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) = AidatTakipTheme(darkTheme = darkTheme, content = content)
