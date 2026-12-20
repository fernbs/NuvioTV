package com.nuvio.tv.ui.screens.home.tvfreak

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import com.nuvio.tv.domain.model.AppTheme
import com.nuvio.tv.ui.theme.NuvioTheme

// Same 10 x 11 grid and rounded tile as TVFreakIcon on the phone.
private val skull = listOf(
    "..######..",
    ".########.",
    "##########",
    "##########",
    "##.####.##",
    "#...##...#",
    "##.####.##",
    "##########",
    "####..####",
    "##########",
    ".##.##.##."
)

@Composable
internal fun TvfreakWordmark(
    modifier: Modifier = Modifier,
    label: String = "TVFREAK",
    alpha: Float = 1f
) {
    val palette = if (NuvioTheme.currentTheme == AppTheme.WHITE) tvfreakSlime else NuvioTheme.palette
    val accent = palette.secondary
    val ink = if (accent.luminance() < .18f) lerp(accent, Color.White, .42f) else accent
    val end = palette.secondaryVariant
    BoxWithConstraints(
        modifier.alpha(alpha).clearAndSetSemantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        // Scale the symbol and letters together, independent of the system text size.
        val tile = minOf(maxHeight, maxWidth / 3.65f)
        val type = with(LocalDensity.current) {
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Black,
                fontSize = (tile * .52f).toSp(),
                letterSpacing = (tile * -.028f).toSp()
            )
        }
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.size(tile).background(Color(0xFF0D0D0D), RoundedCornerShape(22))
                    .drawWithCache {
                        val unit = size.width / 100f
                        val path = Path()
                        skull.forEachIndexed { y, row ->
                            row.forEachIndexed { x, pixel ->
                                if (pixel == '#') {
                                    val left = (10 + x * 8) * unit
                                    val top = (6 + y * 8) * unit
                                    path.addRect(Rect(left, top, left + 8 * unit, top + 8 * unit))
                                }
                            }
                        }
                        val fill = Brush.linearGradient(listOf(ink, end),
                            Offset(30 * unit, 8 * unit), Offset(53 * unit, size.height))
                        onDrawBehind { drawPath(path, fill) }
                    })
                Spacer(Modifier.width(tile * .16f))
                BasicText("TV", style = type.copy(color = Color.White), maxLines = 1)
                val letters = Brush.horizontalGradient(listOf(ink, lerp(ink, Color.White, .48f)))
                BasicText("FREAK", style = type.copy(brush = letters), maxLines = 1)
            }
        }
    }
}
