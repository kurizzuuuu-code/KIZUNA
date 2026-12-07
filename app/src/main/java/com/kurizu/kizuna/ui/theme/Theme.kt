package com.kurizu.kizuna.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

val LocalAccent = staticCompositionLocalOf { Pink }

private val KizunaColors = darkColorScheme(
    primary = Pink,
    onPrimary = Ink,
    primaryContainer = PinkHot,
    onPrimaryContainer = Paper,
    secondary = Cyan,
    onSecondary = Ink,
    secondaryContainer = Cyan,
    onSecondaryContainer = Ink,
    tertiary = Lime,
    onTertiary = Ink,
    tertiaryContainer = Yellow,
    onTertiaryContainer = Ink,
    background = Ink,
    onBackground = Paper,
    surface = Plum,
    onSurface = Paper,
    surfaceVariant = InkSoft,
    onSurfaceVariant = Lilac,
    outline = Orchid,
    outlineVariant = Violet,
    error = PinkHot,
    onError = Paper
)

private val KizunaShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun KizunaTheme(
    accentName: String = "pink",
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalAccent provides accentColor(accentName)) {
        MaterialTheme(
            colorScheme = KizunaColors,
            typography = KizunaTypography,
            shapes = KizunaShapes,
            content = content
        )
    }
}
