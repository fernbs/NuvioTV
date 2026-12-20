package com.nuvio.tv.ui.screens.home.tvfreak

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.dp
import com.nuvio.tv.ui.theme.NuvioTheme

// Clip the existing track and fill together. The native player keeps its
// buffered range, chapter marks, animated brush and full-width seek target.
@Composable
internal fun tvfreakSegments(progress: (() -> Float)? = null): Modifier {
    val start = NuvioTheme.colors.Secondary
    val end = NuvioTheme.colors.SecondaryVariant
    return Modifier.drawWithCache {
        val count = (size.width / 16.dp.toPx()).toInt().coerceIn(1, 60)
        val gap = 2.dp.toPx()
        val stride = (size.width + gap) / count
        val mask = Path().apply {
            repeat(count) { i ->
                addRect(Rect(i * stride, 0f, (i + 1) * stride - gap, size.height))
            }
        }
        val brush = Brush.horizontalGradient(listOf(start, end))
        onDrawWithContent {
            clipPath(mask) {
                this@onDrawWithContent.drawContent()
                if (progress != null) {
                    drawRect(brush, size = Size(size.width * progress().coerceIn(0f, 1f), size.height))
                }
            }
        }
    }
}
