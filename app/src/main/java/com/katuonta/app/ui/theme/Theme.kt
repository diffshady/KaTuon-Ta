package com.katuonta.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * StudyHub uses a single light, blue-to-purple brand look. The gradient backdrops and white cards
 * are designed for light surfaces, so the app does not switch to a dark scheme.
 */
private val LightColorScheme = lightColorScheme(
    primary = BlueMid,
    onPrimary = Color.White,
    primaryContainer = BrandTint,
    onPrimaryContainer = BlueMid,
    secondary = PurpleEnd,
    onSecondary = Color.White,
    secondaryContainer = BrandTint,
    onSecondaryContainer = PurpleEnd,
    tertiary = BlueStart,
    background = Canvas,
    onBackground = Ink,
    surface = CardWhite,
    onSurface = Ink,
    surfaceVariant = NeutralTint,
    onSurfaceVariant = MutedInk,
    surfaceContainerLowest = CardWhite,
    surfaceContainerLow = CardWhite,
    surfaceContainer = CardWhite,
    surfaceContainerHigh = Canvas,
    surfaceContainerHighest = NeutralTint,
    outline = Color(0xFFC9C8DC),
    outlineVariant = Hairline,
    error = DangerInk,
    inverseSurface = Ink,
    inverseOnSurface = Color.White,
    inversePrimary = BlueStart
)

@Composable
fun StudyHubTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColorScheme,
        typography = Typography,
        content = content
    )
}
