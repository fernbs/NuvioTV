package com.nuvio.tv.ui.screens.home.tvfreak

// TVFREAK: contador "3 de 10 vistos" debajo de las pestañas de temporada de la Ficha.
// Barra segmentada sin foco. Cuenta igual que Nuvio (isSeasonFullyWatched): un capítulo
// está visto si está en watchedEpisodes o si su progreso está completado.

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.Canvas
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.domain.model.Video
import com.nuvio.tv.domain.model.WatchProgress
import com.nuvio.tv.ui.theme.NuvioTheme

@Composable
fun TvfreakSeasonProgress(
    episodes: List<Video>,
    watchedEpisodes: Set<Pair<Int, Int>>,
    episodeProgressMap: Map<Pair<Int, Int>, WatchProgress>
) {
    val numbered = remember(episodes) {
        episodes.mapNotNull { video ->
            val season = video.season ?: return@mapNotNull null
            val episode = video.episode ?: return@mapNotNull null
            season to episode
        }.toSet()
    }
    if (numbered.isEmpty()) return
    val watched = numbered.count { key ->
        key in watchedEpisodes || episodeProgressMap[key]?.isCompleted() == true
    }
    val fraction = watched.toFloat() / numbered.size
    Row(
        modifier = Modifier.padding(horizontal = NuvioTheme.spacing.xxxl)
            .background(NuvioTheme.colors.Secondary.copy(alpha = 0.08f), CircleShape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val track = NuvioTheme.extendedColors.textSecondary.copy(alpha = 0.23f)
        val accent = NuvioTheme.colors.Secondary
        val highlight = NuvioTheme.colors.SecondaryVariant
        Canvas(
            Modifier.width(144.dp).height(5.dp).clip(CircleShape)
                .semantics { progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f) }
        ) {
            val brush = Brush.horizontalGradient(listOf(accent, highlight))
            val steps = if (numbered.size <= 24) numbered.size else 20
            val gap = 2.dp.toPx()
            val stride = (size.width + gap) / steps
            val width = (stride - gap).coerceAtLeast(0f)
            numbered.take(steps).forEachIndexed { index, key ->
                val origin = Offset(index * stride, 0f)
                val filled = when {
                    numbered.size > 24 -> (fraction * steps - index).coerceIn(0f, 1f)
                    key in watchedEpisodes || episodeProgressMap[key]?.isCompleted() == true -> 1f
                    else -> 0f
                }
                drawRect(track, origin, Size(width, size.height))
                drawRect(brush, origin, Size(width * filled, size.height))
            }
        }
        Text(
            text = stringResource(R.string.tvfreak_season_watched_count, watched, numbered.size),
            style = MaterialTheme.typography.bodyMedium,
            color = NuvioTheme.extendedColors.textSecondary,
            maxLines = 1
        )
    }
}
