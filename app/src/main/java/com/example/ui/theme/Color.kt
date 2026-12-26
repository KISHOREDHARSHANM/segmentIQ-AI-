package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Exact SEGMENTIQ AI Design System Palette
val PrimaryNavy = Color(0xFF193B55)
val PrimaryNavyLight = Color(0xFF285272)
val PrimaryNavyContainer = Color(0xFFE6EDF3)

val PrimaryTeal = Color(0xFF168C87)
val PrimaryTealLight = Color(0xFF23ABA5)
val PrimaryTealContainer = Color(0xFFE0F3F2)

val SecondaryBlue = Color(0xFF4F75C2)
val SecondaryBlueContainer = Color(0xFFE8EEF9)

val AccentPurple = Color(0xFF8270C9)
val AccentPurpleContainer = Color(0xFFEEEBFA)

val BackgroundLight = Color(0xFFF7F9FC)
val CardWhite = Color(0xFFFFFFFF)
val SurfaceMuted = Color(0xFFF0F4F8)

val TextPrimary = Color(0xFF202B38)
val TextSecondary = Color(0xFF778391)
val BorderSubtle = Color(0xFFE5EAF0)

val StatusSuccess = Color(0xFF23966A)
val StatusSuccessContainer = Color(0xFFE4F4ED)

val StatusWarning = Color(0xFFDDA23A)
val StatusWarningContainer = Color(0xFFFBF3E2)

val StatusDanger = Color(0xFFD95C5C)
val StatusDangerContainer = Color(0xFFFAE8E8)

// Ordered palette for cluster series (consistent across all charts & badges)
val SegmentPalette = listOf(
    PrimaryTeal,     // #168C87
    SecondaryBlue,   // #4F75C2
    AccentPurple,    // #8270C9
    StatusWarning,   // #DDA23A
    StatusDanger,    // #D95C5C
    PrimaryNavy,     // #193B55
    StatusSuccess,   // #23966A
    Color(0xFF3E92CC)
)

// Semantic dark mode colors (used if user switches theme in Settings)
val BackgroundDark = Color(0xFF0F1722)
val CardDark = Color(0xFF172230)
val SurfaceMutedDark = Color(0xFF1F2D3F)
val TextPrimaryDark = Color(0xFFECF1F7)
val TextSecondaryDark = Color(0xFF9AA8B8)
val BorderDark = Color(0xFF2A3B4E)
