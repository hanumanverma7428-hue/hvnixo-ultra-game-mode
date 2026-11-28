package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val HvnixoLightColorScheme = lightColorScheme(
    primary = HvnixoBluePrimary,
    onPrimary = PureWhite,
    primaryContainer = HvnixoBlueSoft,
    onPrimaryContainer = HvnixoBlueDark,
    secondary = HvnixoCyanAccent,
    onSecondary = PureWhite,
    secondaryContainer = HvnixoCyanSoft,
    onSecondaryContainer = Color(0xFF075985),
    tertiary = EmeraldActive,
    onTertiary = PureWhite,
    tertiaryContainer = EmeraldSoft,
    onTertiaryContainer = Color(0xFF065F46),
    background = SnowBackground,
    onBackground = InkBlack,
    surface = CardSurfaceLight,
    onSurface = InkBlack,
    surfaceVariant = ElevatedSurfaceLight,
    onSurfaceVariant = InkSecondary,
    outline = OutlineLight,
    outlineVariant = HvnixoBlueBorder,
    error = CrimsonAlert,
    onError = PureWhite,
    errorContainer = CrimsonSoft,
    onErrorContainer = Color(0xFF991B1B)
)

private val HvnixoDarkColorScheme = darkColorScheme(
    primary = DarkBluePrimary,
    onPrimary = Color(0xFF061634),
    primaryContainer = DarkBlueContainer,
    onPrimaryContainer = Color(0xFFD7E4FF),
    secondary = Color(0xFF38BDF8),
    onSecondary = Color(0xFF082F49),
    secondaryContainer = Color(0xFF0C4A6E),
    onSecondaryContainer = Color(0xFFE0F2FE),
    tertiary = Color(0xFF34D399),
    onTertiary = Color(0xFF064E3B),
    tertiaryContainer = Color(0xFF065F46),
    onTertiaryContainer = Color(0xFFD1FAE5),
    background = DarkBackground,
    onBackground = Color(0xFFF8FAFC),
    surface = DarkSurface,
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = DarkOutline,
    outlineVariant = Color(0xFF1E3A8A),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2)
)

val HvnixoShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

enum class AppThemeMode {
    LIGHT, DARK, SYSTEM
}

@Composable
fun HvnixoTheme(
    themeMode: AppThemeMode = AppThemeMode.LIGHT,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (useDark) HvnixoDarkColorScheme else HvnixoLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = HvnixoTypography,
        shapes = HvnixoShapes,
        content = content
    )
}
