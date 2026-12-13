package com.kurizu.kizuna.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class KizunaPalette(
    val isDark: Boolean,
    val cardBg: Color,
    val cardBgDim: Color,
    val titleBarStart: Color,
    val titleBarEnd: Color,
    val cardText: Color,
    val cardTextSoft: Color,
    val border: Color,
    val shadow: Color,
    val chipBg: Color,
    val chipText: Color,
    val inputBg: Color,
    val inputText: Color,
    val bgStops: List<Color>,
    val taskbarStops: List<Color>
)

val LightKizunaPalette = KizunaPalette(
    isDark = false,
    cardBg = Paper,
    cardBgDim = Mist,
    titleBarStart = Mist,
    titleBarEnd = Lilac,
    cardText = Ink,
    cardTextSoft = InkSoft,
    border = Ink,
    shadow = Ink.copy(alpha = 0.92f),
    chipBg = Paper,
    chipText = Ink,
    inputBg = Paper,
    inputText = Ink,
    bgStops = listOf(InkSoft, Plum, Ink, Night),
    taskbarStops = listOf(Grape, Plum)
)

val DarkKizunaPalette = KizunaPalette(
    isDark = true,
    cardBg = Color(0xFF1F112E),
    cardBgDim = Color(0xFF160B22),
    titleBarStart = Color(0xFF31184B),
    titleBarEnd = Color(0xFF47236B),
    cardText = Color(0xFFF6ECFF),
    cardTextSoft = Color(0xFFC3A8DE),
    border = Color(0xFF0E0517),
    shadow = Color(0xFF08020E),
    chipBg = Color(0xFF28153C),
    chipText = Color(0xFFF6ECFF),
    inputBg = Color(0xFF241236),
    inputText = Color(0xFFF6ECFF),
    bgStops = listOf(Color(0xFF160A24), Color(0xFF10061B), Color(0xFF0A0312), Color(0xFF05020A)),
    taskbarStops = listOf(Color(0xFF241039), Color(0xFF130720))
)

val LocalAccent = staticCompositionLocalOf { Pink }
val LocalKizunaPalette = staticCompositionLocalOf { LightKizunaPalette }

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
    darkMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val palette = if (darkMode) DarkKizunaPalette else LightKizunaPalette
    CompositionLocalProvider(
        LocalAccent provides accentColor(accentName),
        LocalKizunaPalette provides palette
    ) {
        MaterialTheme(
            colorScheme = KizunaColors,
            typography = KizunaTypography,
            shapes = KizunaShapes,
            content = content
        )
    }
}
