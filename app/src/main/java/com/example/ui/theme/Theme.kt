package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val VoiceForgeDarkColorScheme = darkColorScheme(
    primary = ElectricViolet,
    onPrimary = TextPrimary,
    primaryContainer = VioletContainer,
    onPrimaryContainer = VioletSoft,
    secondary = ElectricBlue,
    onSecondary = ObsidianBg,
    secondaryContainer = BlueContainer,
    onSecondaryContainer = BlueSoft,
    tertiary = StudioEmerald,
    onTertiary = ObsidianBg,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = StudioEmerald,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = CharcoalSurface,
    onSurface = TextPrimary,
    surfaceVariant = StudioCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = CharcoalSurface,
    surfaceContainer = StudioCard,
    surfaceContainerHigh = StudioCardElevated,
    surfaceContainerHighest = StudioBorder,
    outline = StudioBorder,
    outlineVariant = StudioBorderBright,
    error = StudioRose,
    onError = ObsidianBg,
    errorContainer = RoseContainer,
    onErrorContainer = StudioRose
)

@Composable
fun VoiceForgeTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = VoiceForgeDarkColorScheme,
        typography = VoiceForgeTypography,
        shapes = VoiceForgeShapes,
        content = content
    )
}
