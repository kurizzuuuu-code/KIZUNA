package com.kurizu.kizuna.ui.theme

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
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

val PinkKizunaPalette = KizunaPalette(
    isDark = false,
    cardBg = Color(0xFFFFF2F8),
    cardBgDim = Color(0xFFFFDFEE),
    titleBarStart = Color(0xFFFFD1E8),
    titleBarEnd = Color(0xFFFF9ECF),
    cardText = Color(0xFF4A0D32),
    cardTextSoft = Color(0xFF7D2E5C),
    border = Color(0xFF4A0D32),
    shadow = Color(0xFF4A0D32).copy(alpha = 0.88f),
    chipBg = Color(0xFFFFF2F8),
    chipText = Color(0xFF4A0D32),
    inputBg = Color(0xFFFFF6FA),
    inputText = Color(0xFF4A0D32),
    bgStops = listOf(Color(0xFFFF7EB6), Color(0xFFD94B94), Color(0xFF8E2464), Color(0xFF4A0D32)),
    taskbarStops = listOf(Color(0xFFD94B94), Color(0xFF8E2464))
)

val AmoledKizunaPalette = KizunaPalette(
    isDark = true,
    cardBg = Color(0xFF0E0E12),
    cardBgDim = Color(0xFF08080A),
    titleBarStart = Color(0xFF191922),
    titleBarEnd = Color(0xFF242430),
    cardText = Color(0xFFF5F5FA),
    cardTextSoft = Color(0xFFA6A6BC),
    border = Color(0xFF262632),
    shadow = Color(0xFF000000),
    chipBg = Color(0xFF14141A),
    chipText = Color(0xFFF5F5FA),
    inputBg = Color(0xFF121218),
    inputText = Color(0xFFF5F5FA),
    bgStops = listOf(Color(0xFF060608), Color(0xFF020204), Color(0xFF000000), Color(0xFF000000)),
    taskbarStops = listOf(Color(0xFF121218), Color(0xFF050507))
)

val MatchaKizunaPalette = KizunaPalette(
    isDark = false,
    cardBg = Color(0xFFF5FAF2),
    cardBgDim = Color(0xFFE4F0DF),
    titleBarStart = Color(0xFFD2E8C8),
    titleBarEnd = Color(0xFFB3D7A5),
    cardText = Color(0xFF1B3318),
    cardTextSoft = Color(0xFF42633D),
    border = Color(0xFF1B3318),
    shadow = Color(0xFF1B3318).copy(alpha = 0.88f),
    chipBg = Color(0xFFF5FAF2),
    chipText = Color(0xFF1B3318),
    inputBg = Color(0xFFFAFDFA),
    inputText = Color(0xFF1B3318),
    bgStops = listOf(Color(0xFF4A7856), Color(0xFF335C41), Color(0xFF203D2B), Color(0xFF112418)),
    taskbarStops = listOf(Color(0xFF3A6648), Color(0xFF22422E))
)

val OceanKizunaPalette = KizunaPalette(
    isDark = true,
    cardBg = Color(0xFF102238),
    cardBgDim = Color(0xFF0B1829),
    titleBarStart = Color(0xFF183659),
    titleBarEnd = Color(0xFF234B78),
    cardText = Color(0xFFEBF5FF),
    cardTextSoft = Color(0xFF9AC0E3),
    border = Color(0xFF06101C),
    shadow = Color(0xFF03080F),
    chipBg = Color(0xFF152C47),
    chipText = Color(0xFFEBF5FF),
    inputBg = Color(0xFF12263F),
    inputText = Color(0xFFEBF5FF),
    bgStops = listOf(Color(0xFF0F2947), Color(0xFF0B1F36), Color(0xFF071426), Color(0xFF030A14)),
    taskbarStops = listOf(Color(0xFF163557), Color(0xFF0B1E36))
)

private fun hsvColor(h: Float, s: Float, v: Float): Color {
    val hsv = floatArrayOf(h.coerceIn(0f, 360f), s.coerceIn(0f, 1f), v.coerceIn(0f, 1f))
    return Color(AndroidColor.HSVToColor(hsv))
}

fun buildCustomPalette(baseHex: String, darkCards: Boolean): KizunaPalette {
    val base = parseHexColor(baseHex) ?: Grape
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(base.toArgb(), hsv)
    val h = hsv[0]
    val s = hsv[1].coerceIn(0.18f, 0.92f)

    return if (darkCards) {
        KizunaPalette(
            isDark = true,
            cardBg = hsvColor(h, (s * 0.55f).coerceAtMost(0.62f), 0.17f),
            cardBgDim = hsvColor(h, (s * 0.58f).coerceAtMost(0.65f), 0.12f),
            titleBarStart = hsvColor(h, (s * 0.65f).coerceAtMost(0.72f), 0.27f),
            titleBarEnd = hsvColor(h, (s * 0.68f).coerceAtMost(0.76f), 0.36f),
            cardText = hsvColor(h, 0.08f, 0.98f),
            cardTextSoft = hsvColor(h, 0.24f, 0.84f),
            border = hsvColor(h, (s * 0.7f).coerceAtMost(0.75f), 0.08f),
            shadow = hsvColor(h, (s * 0.7f).coerceAtMost(0.75f), 0.04f),
            chipBg = hsvColor(h, (s * 0.55f).coerceAtMost(0.62f), 0.22f),
            chipText = hsvColor(h, 0.08f, 0.98f),
            inputBg = hsvColor(h, (s * 0.55f).coerceAtMost(0.62f), 0.19f),
            inputText = hsvColor(h, 0.08f, 0.98f),
            bgStops = listOf(
                hsvColor(h, (s * 0.72f).coerceAtMost(0.80f), 0.24f),
                hsvColor(h, (s * 0.76f).coerceAtMost(0.82f), 0.16f),
                hsvColor(h, (s * 0.80f).coerceAtMost(0.85f), 0.10f),
                hsvColor(h, (s * 0.82f).coerceAtMost(0.85f), 0.05f)
            ),
            taskbarStops = listOf(
                hsvColor(h, (s * 0.70f).coerceAtMost(0.78f), 0.25f),
                hsvColor(h, (s * 0.76f).coerceAtMost(0.82f), 0.14f)
            )
        )
    } else {
        val ink = hsvColor(h, (s * 0.85f).coerceAtMost(0.88f), 0.24f)
        KizunaPalette(
            isDark = false,
            cardBg = hsvColor(h, (s * 0.08f).coerceAtMost(0.10f), 0.99f),
            cardBgDim = hsvColor(h, (s * 0.14f).coerceAtMost(0.18f), 0.94f),
            titleBarStart = hsvColor(h, (s * 0.22f).coerceAtMost(0.28f), 0.94f),
            titleBarEnd = hsvColor(h, (s * 0.34f).coerceAtMost(0.42f), 0.89f),
            cardText = ink,
            cardTextSoft = hsvColor(h, (s * 0.60f).coerceAtMost(0.68f), 0.42f),
            border = ink,
            shadow = ink.copy(alpha = 0.88f),
            chipBg = hsvColor(h, (s * 0.08f).coerceAtMost(0.10f), 0.99f),
            chipText = ink,
            inputBg = hsvColor(h, (s * 0.05f).coerceAtMost(0.08f), 1.0f),
            inputText = ink,
            bgStops = listOf(
                hsvColor(h, (s * 0.68f).coerceAtMost(0.78f), 0.72f),
                hsvColor(h, (s * 0.74f).coerceAtMost(0.82f), 0.56f),
                hsvColor(h, (s * 0.80f).coerceAtMost(0.85f), 0.38f),
                hsvColor(h, (s * 0.84f).coerceAtMost(0.88f), 0.22f)
            ),
            taskbarStops = listOf(
                hsvColor(h, (s * 0.72f).coerceAtMost(0.80f), 0.54f),
                hsvColor(h, (s * 0.78f).coerceAtMost(0.84f), 0.36f)
            )
        )
    }
}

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
    themeMode: String = "light",
    customThemeColor: String = "#5B2C8E",
    customThemeDark: Boolean = true,
    content: @Composable () -> Unit
) {
    val palette = remember(themeMode, customThemeColor, customThemeDark) {
        when (themeMode) {
            "dark" -> DarkKizunaPalette
            "pink" -> PinkKizunaPalette
            "amoled" -> AmoledKizunaPalette
            "matcha" -> MatchaKizunaPalette
            "ocean" -> OceanKizunaPalette
            "custom" -> buildCustomPalette(customThemeColor, customThemeDark)
            else -> LightKizunaPalette
        }
    }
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
