package com.nuvio.tv.ui.screens.home.tvfreak

import androidx.compose.ui.graphics.Color
import com.nuvio.tv.ui.theme.ThemeColorPalette

private val lime = Color(0xFFA6FF38)
private val mint = Color(0xFF52E889)
private val ink = Color(0xFF0C100E)

internal val tvfreakSlime = ThemeColorPalette(
    secondary = lime,
    secondaryVariant = mint,
    onSecondary = ink,
    onSecondaryVariant = ink,
    accentGradient = listOf(lime, mint),
    focusRing = lime,
    focusRingGradient = listOf(lime, mint),
    focusBackground = Color(0xFF22351A),
    background = ink,
    backgroundElevated = Color(0xFF141916),
    backgroundCard = Color(0xFF191F1B),
    surface = Color(0xFF141916),
    surfaceVariant = Color(0xFF242D26),
    panel = Color(0xFF161C18),
    field = Color(0xFF1E2621),
    menu = Color(0xFF191F1B),
    modal = Color(0xFF171D19),
    playerOverlay = Color(0xDD080D0A)
)
