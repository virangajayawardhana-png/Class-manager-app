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
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val successBorder: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val warningBorder: Color,
    val info: Color,
    val infoContainer: Color,
    val onInfoContainer: Color,
    val infoBorder: Color,
    val danger: Color,
    val dangerContainer: Color,
    val onDangerContainer: Color,
    val cardBorder: Color,
    val subtleSurface: Color
)

private val LightSemanticColors = SemanticColors(
    success = Emerald600,
    successContainer = Emerald50,
    onSuccessContainer = Emerald800,
    successBorder = Emerald200,
    warning = Amber600,
    warningContainer = Amber50,
    onWarningContainer = Amber800,
    warningBorder = Amber200,
    info = Cyan700,
    infoContainer = Cyan50,
    onInfoContainer = Cyan800,
    infoBorder = Cyan200,
    danger = Rose600,
    dangerContainer = Rose50,
    onDangerContainer = Rose700,
    cardBorder = Slate200,
    subtleSurface = Slate100
)

private val DarkSemanticColors = SemanticColors(
    success = Color(0xFF34D399),
    successContainer = Color(0xFF064E3B),
    onSuccessContainer = Color(0xFFA7F3D0),
    successBorder = Color(0xFF047857),
    warning = Color(0xFFFBBF24),
    warningContainer = Color(0xFF78350F),
    onWarningContainer = Color(0xFFFDE68A),
    warningBorder = Color(0xFFB45309),
    info = Color(0xFF22D3EE),
    infoContainer = Color(0xFF164E63),
    onInfoContainer = Color(0xFFCFFAFE),
    infoBorder = Color(0xFF0E7490),
    danger = Color(0xFFFB7185),
    dangerContainer = Color(0xFF881337),
    onDangerContainer = Color(0xFFFFE4E6),
    cardBorder = Color(0xFF334155),
    subtleSurface = Color(0xFF1E293B)
)

val LocalSemanticColors = staticCompositionLocalOf { LightSemanticColors }

private val LightColorScheme = lightColorScheme(
    primary = Teal600,
    onPrimary = Color.White,
    primaryContainer = Teal50,
    onPrimaryContainer = Teal800,
    secondary = Emerald600,
    onSecondary = Color.White,
    secondaryContainer = Emerald100,
    onSecondaryContainer = Emerald800,
    tertiary = Cyan700,
    onTertiary = Color.White,
    tertiaryContainer = Cyan50,
    onTertiaryContainer = Cyan800,
    error = Rose600,
    onError = Color.White,
    errorContainer = Rose100,
    onErrorContainer = Rose700,
    background = Slate50,
    onBackground = Slate900,
    surface = Color.White,
    onSurface = Slate900,
    surfaceVariant = Slate100,
    onSurfaceVariant = Slate500,
    outline = Slate200,
    outlineVariant = Slate100
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF2DD4BF),
    onPrimary = Color(0xFF042F2E),
    primaryContainer = Teal800,
    onPrimaryContainer = Teal100,
    secondary = Color(0xFF34D399),
    onSecondary = Color(0xFF022C22),
    secondaryContainer = Emerald800,
    onSecondaryContainer = Emerald100,
    tertiary = Color(0xFF22D3EE),
    onTertiary = Color(0xFF083344),
    tertiaryContainer = Cyan800,
    onTertiaryContainer = Cyan50,
    error = Color(0xFFFB7185),
    onError = Color(0xFF4C0519),
    errorContainer = Rose700,
    onErrorContainer = Rose100,
    background = Color(0xFF0B1120),
    onBackground = Slate100,
    surface = Slate900,
    onSurface = Slate100,
    surfaceVariant = Slate800,
    onSurfaceVariant = Slate400,
    outline = Slate700,
    outlineVariant = Slate800
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

object ClassManagerTheme {
    val semantic: SemanticColors
        @Composable
        get() = LocalSemanticColors.current
}

@Composable
fun MyApplicationTheme(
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
