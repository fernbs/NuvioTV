package com.nuvio.tv.ui.screens.home.tvfreak

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.nuvio.tv.ui.theme.NuvioTheme

// Keep black surfaces black on OLED and use the user's accent everywhere else.
@Composable
internal fun tvfreakSurface(panel: Boolean = false, blurred: Boolean = false): Brush {
    val colors = NuvioTheme.colors
    val base = if (panel) colors.BackgroundElevated else colors.Background
    val accent = colors.Secondary
    return remember(base, accent, panel, blurred) {
        val strength = when {
            base == Color.Black -> 0f
            panel -> .105f
            else -> .075f
        }
        val alpha = if (blurred) .76f else 1f
        Brush.linearGradient(
            0f to lerp(base, accent, strength).copy(alpha = alpha),
            .44f to base.copy(alpha = alpha),
            1f to lerp(base, accent, strength * .14f).copy(alpha = alpha)
        )
    }
}
