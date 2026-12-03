package com.aaharnest.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AaharNestLightColorScheme = lightColorScheme(
    primary = DeepForest,
    onPrimary = PureWhite,
    primaryContainer = SoftSage,
    onPrimaryContainer = DeepForest,
    secondary = PrimaryGreen,
    onSecondary = PureWhite,
    secondaryContainer = SageSurface,
    onSecondaryContainer = DeepForest,
    tertiary = HarvestGold,
    onTertiary = DeepForest,
    background = WarmCream,
    onBackground = CharcoalText,
    surface = PureWhite,
    onSurface = CharcoalText,
    surfaceVariant = SageSurface,
    onSurfaceVariant = MutedSageText,
    outline = WarmBorder,
    outlineVariant = SoftSage,
    error = DangerRed,
    onError = Color.White
)

@Composable
fun AaharNestTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AaharNestLightColorScheme,
        typography = AaharNestTypography,
        content = content
    )
}
