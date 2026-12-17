package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Brand navy & vivid blue accent (flat only — zero gradients, zero neon)
val BrandNavy = Color(0xFF0A1633)
val StageBackground = Color(0xFF0B1220)
val AccentBlue = Color(0xFF0B5CFF)
val AccentBluePressed = Color(0xFF0848CC)
val AccentTintLight = Color(0xFFE6EEFF)
val AccentOnTintLight = Color(0xFF083CA8)
val AccentTintDark = Color(0xFF16284F)
val AccentOnTintDark = Color(0xFF9EC0FF)

// Light theme palette
val LightBackground = Color(0xFFF4F6FA)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceSubtle = Color(0xFFECF0F6)
val LightBorder = Color(0xFFE1E5EC)
val LightTextPrimary = Color(0xFF111827)
val LightTextSecondary = Color(0xFF5B6472)

// Dark theme palette
val DarkBackground = Color(0xFF0E1424)
val DarkSurface = Color(0xFF161D31)
val DarkSurfaceSubtle = Color(0xFF1F2842)
val DarkBorder = Color(0xFF26304A)
val DarkTextPrimary = Color(0xFFF2F5FA)
val DarkTextSecondary = Color(0xFF9AA6BC)

// Status & semantic colors
val StatusOnline = Color(0xFF22A559)
val StatusBusy = Color(0xFFE5484D)
val StatusAway = Color(0xFFF0A020)

val DangerRed = StatusBusy
val DangerContainerLight = Color(0xFFFCEAEA)
val DangerContainerDark = Color(0xFF3A1B22)
val SuccessGreen = StatusOnline
val SuccessContainerLight = Color(0xFFE7F6EE)
val SuccessContainerDark = Color(0xFF133325)
val WarningAmber = StatusAway
val WarningContainerLight = Color(0xFFFEF4E3)
val WarningContainerDark = Color(0xFF362812)

// In-meeting always-dark stage tokens
val StageHeaderSurface = BrandNavy
val StageTileSurface = Color(0xFF131C2E)
val StageControlSurface = Color(0xFF1A253B)
val StageControlActive = Color(0xFF263554)
val StageBorder = Color(0xFF22304A)
val StageTextPrimary = Color(0xFFF2F5FA)
val StageTextSecondary = Color(0xFF9AA6BC)

// Whiteboard drawing & sticky palette (flat)
val WhiteboardInkColors = listOf(
    Color(0xFF0A1633),
    Color(0xFF0B5CFF),
    Color(0xFF22A559),
    Color(0xFFF0A020),
    Color(0xFFE5484D),
    Color(0xFF6D4AFF),
    Color(0xFF5B6472),
    Color(0xFFFFFFFF),
)

val WhiteboardStickyColors = listOf(
    Color(0xFFFFF3C4),
    Color(0xFFDCEBFF),
    Color(0xFFDDF5E7),
    Color(0xFFFFE2E4),
)
