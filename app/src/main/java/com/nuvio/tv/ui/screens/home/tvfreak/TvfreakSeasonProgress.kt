package com.nuvio.tv.ui.screens.home.tvfreak

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.nuvio.tv.R
import com.nuvio.tv.domain.model.Video
import com.nuvio.tv.domain.model.WatchProgress
import com.nuvio.tv.ui.theme.NuvioTheme

internal data class SeasonMeter(val episodes: List<Float>) {
    val total = episodes.size
    val watched = episodes.count { it >= 1f }
    val complete = total > 0 && watched == total
    val started = episodes.any { it > 0f }
    val fraction = if (total == 0) 0f else episodes.sum() / total
    // Each chunk represents its actual episodes, including unwatched gaps.
    val segments = if (total <= 24) episodes else List(20) { index ->
        episodes.subList(index * total / 20, (index + 1) * total / 20).average().toFloat()
    }
}

internal fun seasonMeters(
    videos: List<Video>,
    watched: Set<Pair<Int, Int>>,
    progress: Map<Pair<Int, Int>, WatchProgress>
): Map<Int, SeasonMeter> = videos.mapNotNull { video ->
    val season = video.season ?: return@mapNotNull null
    val episode = video.episode ?: return@mapNotNull null
    season to episode
}.distinct().groupBy({ it.first }, { it.second }).mapValues { (season, numbers) ->
    SeasonMeter(numbers.sorted().map { episode ->
        val key = season to episode
        val playback = progress[key]
        when {
            key in watched || playback?.isCompleted() == true -> 1f
            else -> playback?.progressPercentage?.takeIf { it.isFinite() } ?: 0f
        }
    })
}

// The enclosing native Card owns focus, OK, long press and the season menu.
@Composable
internal fun TvfreakSeasonCard(
    title: String, meter: SeasonMeter?, poster: String?, selected: Boolean, focused: Boolean
) {
    val colors = NuvioTheme.colors
    val accent = colors.Secondary
    val shape = RoundedCornerShape(14.dp)
    val weight = if (focused) .24f else if (selected) .15f else .035f
    val tint = lerp(colors.BackgroundCard, accent, weight)
    val outline = if (selected || focused) accent.copy(alpha = .64f) else colors.TextPrimary.copy(alpha = .1f)
    val emphasis = if (focused || selected || meter?.complete == true) accent else colors.TextSecondary
    Row(
        Modifier.width(203.dp).height(78.dp)
            .background(Brush.linearGradient(listOf(tint, colors.BackgroundCard)), shape)
            .border(1.dp, outline, shape).padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(38.dp).fillMaxHeight().clip(RoundedCornerShape(7.dp))
            .background(colors.Background.copy(alpha = .7f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Layers, null, Modifier.size(19.dp), tint = emphasis)
            // Only the active card uses series artwork. No episode stills or spoilers.
            if (selected && !poster.isNullOrBlank()) {
                AsyncImage(model = poster, contentDescription = null, modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, modifier = Modifier.weight(1f), fontSize = 15.sp, lineHeight = 18.sp,
                    fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = colors.TextPrimary)
                if (meter?.started == true) {
                    Icon(if (meter.complete) Icons.Default.Check else Icons.Default.PlayArrow,
                        if (meter.complete) stringResource(R.string.episodes_cd_watched) else null,
                        Modifier.size(17.dp).background(accent, CircleShape).padding(2.dp),
                        tint = colors.OnSecondary)
                }
            }
            if (meter != null && meter.total > 0) {
                Text(stringResource(R.string.tvfreak_season_watched_count, meter.watched, meter.total),
                    color = emphasis, fontSize = 12.sp, lineHeight = 14.sp, maxLines = 1,
                    fontWeight = FontWeight.Medium, overflow = TextOverflow.Ellipsis)
                val track = colors.TextSecondary.copy(alpha = .25f)
                val highlight = colors.SecondaryVariant
                val fill = remember(accent, highlight) { Brush.horizontalGradient(listOf(accent, highlight)) }
                Canvas(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape)
                    .semantics { progressBarRangeInfo = ProgressBarRangeInfo(meter.fraction.coerceIn(0f, 1f), 0f..1f) }) {
                    val gap = 2.dp.toPx()
                    val stride = (size.width + gap) / meter.segments.size
                    val width = (stride - gap).coerceAtLeast(0f)
                    meter.segments.forEachIndexed { index, amount ->
                        val origin = Offset(index * stride, 0f)
                        drawRect(track, origin, Size(width, size.height))
                        if (amount > 0) drawRect(fill, origin, Size(width * amount, size.height))
                    }
                }
            }
        }
    }
}
