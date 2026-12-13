package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class DiagnosticColors(
    val optimal: Color,
    val optimalContainer: Color,
    val warning: Color,
    val warningContainer: Color
)

val LocalDiagnosticColors = staticCompositionLocalOf {
    DiagnosticColors(
        optimal = DiagnosticOptimalLight,
        optimalContainer = DiagnosticOptimalContainerLight,
        warning = DiagnosticWarningLight,
        warningContainer = DiagnosticWarningContainerLight
    )
}

private val LightColorScheme = lightColorScheme(
    primary = TealLightPrimary,
    onPrimary = TealLightOnPrimary,
    primaryContainer = TealLightPrimaryContainer,
    onPrimaryContainer = TealLightOnPrimaryContainer,
    secondary = StudioLightOnSurfaceVariant,
    onSecondary = Color.White,
    secondaryContainer = StudioLightSurfaceVariant,
    onSecondaryContainer = StudioLightOnSurface,
    tertiary = TealLightPrimary,
    onTertiary = TealLightOnPrimary,
    background = StudioLightBackground,
    onBackground = StudioLightOnSurface,
    surface = StudioLightSurface,
    onSurface = StudioLightOnSurface,
    surfaceVariant = StudioLightSurfaceVariant,
    onSurfaceVariant = StudioLightOnSurfaceVariant,
    surfaceContainer = StudioLightSurfaceContainer,
    surfaceContainerHigh = StudioLightSurfaceContainerHigh,
    surfaceContainerLow = StudioLightSurface,
    outline = StudioLightOutline,
    outlineVariant = StudioLightOutlineVariant,
    error = DiagnosticErrorLight,
    onError = Color.White,
    errorContainer = DiagnosticErrorContainerLight,
    onErrorContainer = DiagnosticErrorLight
)

private val DarkColorScheme = darkColorScheme(
    primary = TealDarkPrimary,
    onPrimary = TealDarkOnPrimary,
    primaryContainer = TealDarkPrimaryContainer,
    onPrimaryContainer = TealDarkOnPrimaryContainer,
    secondary = StudioDarkOnSurfaceVariant,
    onSecondary = StudioDarkBackground,
    secondaryContainer = StudioDarkSurfaceVariant,
    onSecondaryContainer = StudioDarkOnSurface,
    tertiary = TealDarkPrimary,
    onTertiary = TealDarkOnPrimary,
    background = StudioDarkBackground,
    onBackground = StudioDarkOnSurface,
    surface = StudioDarkSurface,
    onSurface = StudioDarkOnSurface,
    surfaceVariant = StudioDarkSurfaceVariant,
    onSurfaceVariant = StudioDarkOnSurfaceVariant,
    surfaceContainer = StudioDarkSurfaceContainer,
    surfaceContainerHigh = StudioDarkSurfaceContainerHigh,
    surfaceContainerLow = StudioDarkSurface,
    outline = StudioDarkOutline,
    outlineVariant = StudioDarkOutlineVariant,
    error = DiagnosticErrorDark,
    onError = StudioDarkBackground,
    errorContainer = DiagnosticErrorContainerDark,
    onErrorContainer = DiagnosticErrorDark
)

@Composable
fun ChromaSpoolTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    // Strictly avoid Material You wallpaper tinting here so surfaces stay optically neutral
    // while accurately matching Android system Light or Dark mode.
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val diagnosticColors = if (darkTheme) {
        DiagnosticColors(
            optimal = DiagnosticOptimalDark,
            optimalContainer = DiagnosticOptimalContainerDark,
            warning = DiagnosticWarningDark,
            warningContainer = DiagnosticWarningContainerDark
        )
    } else {
        DiagnosticColors(
            optimal = DiagnosticOptimalLight,
            optimalContainer = DiagnosticOptimalContainerLight,
            warning = DiagnosticWarningLight,
            warningContainer = DiagnosticWarningContainerLight
        )
    }

    CompositionLocalProvider(LocalDiagnosticColors provides diagnosticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ChromaSpoolTypography,
            content = content
        )
    }
}
