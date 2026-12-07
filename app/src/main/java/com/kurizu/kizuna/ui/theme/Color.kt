package com.kurizu.kizuna.ui.theme

import androidx.compose.ui.graphics.Color

// straight from kurizu.exe
val Ink = Color(0xFF2F0A44)
val InkSoft = Color(0xFF4A1A67)
val Plum = Color(0xFF3B1157)
val Grape = Color(0xFF6A2FA0)
val Violet = Color(0xFF8B4FD0)
val Orchid = Color(0xFFB57AE8)
val Lilac = Color(0xFFDCC4F7)
val Mist = Color(0xFFF3E8FF)
val Paper = Color(0xFFFFF8FF)
val Pink = Color(0xFFFF8ECB)
val PinkHot = Color(0xFFFF4FA0)
val Lime = Color(0xFFC8FF64)
val Cyan = Color(0xFF7EE8FF)
val Yellow = Color(0xFFFFD84D)
val Night = Color(0xFF1B0529)

fun accentColor(name: String): Color = when (name) {
    "lime" -> Lime
    "cyan" -> Cyan
    "yellow" -> Yellow
    "orchid" -> Orchid
    else -> Pink
}
