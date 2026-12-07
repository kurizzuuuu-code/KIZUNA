package com.kurizu.kizuna.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.kurizu.kizuna.R

val ChangoFamily = FontFamily(
    Font(R.font.chango, FontWeight.Normal)
)

val QuicksandFamily = FontFamily(
    Font(R.font.quicksand, FontWeight.Normal)
)

val SilkscreenFamily = FontFamily(
    Font(R.font.silkscreen_regular, FontWeight.Normal),
    Font(R.font.silkscreen_bold, FontWeight.Bold)
)

val GaeguFamily = FontFamily(
    Font(R.font.gaegu_regular, FontWeight.Normal)
)

val KizunaTypography = Typography(
    displayLarge = TextStyle(fontFamily = ChangoFamily, fontSize = 44.sp, lineHeight = 46.sp),
    displayMedium = TextStyle(fontFamily = ChangoFamily, fontSize = 36.sp, lineHeight = 38.sp),
    displaySmall = TextStyle(fontFamily = ChangoFamily, fontSize = 30.sp, lineHeight = 34.sp),
    headlineLarge = TextStyle(fontFamily = ChangoFamily, fontSize = 28.sp, lineHeight = 32.sp),
    headlineMedium = TextStyle(fontFamily = ChangoFamily, fontSize = 24.sp, lineHeight = 28.sp),
    headlineSmall = TextStyle(fontFamily = ChangoFamily, fontSize = 20.sp, lineHeight = 24.sp),
    titleLarge = TextStyle(fontFamily = QuicksandFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 25.sp),
    titleMedium = TextStyle(fontFamily = QuicksandFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 21.sp),
    titleSmall = TextStyle(fontFamily = QuicksandFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 19.sp),
    bodyLarge = TextStyle(fontFamily = QuicksandFamily, fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = QuicksandFamily, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = QuicksandFamily, fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontFamily = SilkscreenFamily, fontSize = 11.sp, letterSpacing = 0.6.sp),
    labelMedium = TextStyle(fontFamily = SilkscreenFamily, fontSize = 9.sp, letterSpacing = 0.5.sp),
    labelSmall = TextStyle(fontFamily = SilkscreenFamily, fontSize = 8.sp, letterSpacing = 0.4.sp)
)
