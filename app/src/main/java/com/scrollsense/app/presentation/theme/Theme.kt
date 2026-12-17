package com.scrollsense.app.presentation.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import com.scrollsense.app.domain.model.ThemeMode

private val LightColorScheme = lightColorScheme(
    primary = ScrollSenseColors.LightPrimary,
    onPrimary = ScrollSenseColors.LightOnPrimary,
    primaryContainer = ScrollSenseColors.LightPrimaryContainer,
    onPrimaryContainer = ScrollSenseColors.LightOnPrimaryContainer,
    background = ScrollSenseColors.LightBackground,
    onBackground = ScrollSenseColors.LightOnSurface,
    surface = ScrollSenseColors.LightSurface,
    onSurface = ScrollSenseColors.LightOnSurface,
    surfaceVariant = ScrollSenseColors.LightSurfaceVariant,
    onSurfaceVariant = ScrollSenseColors.LightOnSurfaceVariant,
    outline = ScrollSenseColors.LightOutline,
    error = ScrollSenseColors.StatusErrorLight,
)

private val DarkColorScheme = darkColorScheme(
    primary = ScrollSenseColors.DarkPrimary,
    onPrimary = ScrollSenseColors.DarkOnPrimary,
    primaryContainer = ScrollSenseColors.DarkPrimaryContainer,
    onPrimaryContainer = ScrollSenseColors.DarkOnPrimaryContainer,
    background = ScrollSenseColors.DarkBackground,
    onBackground = ScrollSenseColors.DarkOnSurface,
    surface = ScrollSenseColors.DarkSurface,
    onSurface = ScrollSenseColors.DarkOnSurface,
    surfaceVariant = ScrollSenseColors.DarkSurfaceVariant,
    onSurfaceVariant = ScrollSenseColors.DarkOnSurfaceVariant,
    outline = ScrollSenseColors.DarkOutline,
    error = ScrollSenseColors.StatusErrorDark,
)

private val MinimalShapes = Shapes(
    small = RoundedCornerShape(Spacing.cornerRadius),
    medium = RoundedCornerShape(Spacing.cornerRadius),
    large = RoundedCornerShape(Spacing.cornerRadius),
)

@Composable
fun ScrollSenseTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = ScrollSenseTypography,
        shapes = MinimalShapes,
        content = content,
    )
}
