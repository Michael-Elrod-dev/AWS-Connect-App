package com.mselrod.awsconnect.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val ClaudeColorScheme = darkColorScheme(
    primary = ClaudeOrange,
    onPrimary = ClaudeOnBackground,
    primaryContainer = ClaudeOrangeDark,
    onPrimaryContainer = ClaudeOnBackground,
    secondary = ClaudeOrangeLight,
    onSecondary = ClaudeBackground,
    secondaryContainer = ClaudeSurfaceVariant,
    onSecondaryContainer = ClaudeOnSurface,
    tertiary = ClaudeOrangeLight,
    onTertiary = ClaudeBackground,
    background = ClaudeBackground,
    onBackground = ClaudeOnBackground,
    surface = ClaudeSurface,
    onSurface = ClaudeOnSurface,
    surfaceVariant = ClaudeSurfaceVariant,
    onSurfaceVariant = ClaudeOnSurfaceVariant,
    outline = ClaudeOnSurfaceVariant
)

@Composable
fun AWSConnectTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ClaudeColorScheme,
        typography = Typography,
        content = content
    )
}
