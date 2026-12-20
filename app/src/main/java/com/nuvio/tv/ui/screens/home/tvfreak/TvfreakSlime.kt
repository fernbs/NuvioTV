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
    backgroundCard = Color(0xFF191F1B)
)
