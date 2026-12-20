package com.nuvio.tv.ui.screens.home.tvfreak

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.domain.model.MDBListRatings
import com.nuvio.tv.ui.screens.home.ContinueWatchingItem
import com.nuvio.tv.ui.screens.home.HeroCarouselRow
import com.nuvio.tv.ui.screens.home.HeroPreview
import com.nuvio.tv.ui.screens.home.ModernCarouselItem
import com.nuvio.tv.ui.screens.home.ModernPayload
import com.nuvio.tv.ui.theme.NuvioTheme
import kotlin.math.roundToInt

internal fun Modifier.tvfreakFrame(height: Dp) =
    fillMaxWidth().height(height).padding(start = 52.dp, top = 58.dp, end = 28.dp, bottom = 8.dp)
        .clip(RoundedCornerShape(18.dp))

// The focused card remains the sole action target, including long press.
// The hint and progress sit inside the artwork, away from its clipped edge.
@Composable
internal fun TvfreakSpotlight(
    row: HeroCarouselRow?,
    item: ModernCarouselItem?,
    enriched: HeroPreview?,
    showImdb: Boolean,
    showMdb: Boolean,
    height: Dp
) {
    val accent = NuvioTheme.colors.Secondary
    val gradient = Brush.horizontalGradient(listOf(accent, NuvioTheme.colors.SecondaryVariant))
    val base = NuvioTheme.colors.Background
    val text = NuvioTheme.colors.TextPrimary
    val continuing = (item?.payload as? ModernPayload.ContinueWatching)?.item
    val fraction = (continuing as? ContinueWatchingItem.InProgress)?.progress?.progressPercentage
    val preview = enriched?.takeIf { it.title == item?.heroPreview?.title } ?: item?.heroPreview
    val section = row?.tvfreakSection()
    val picking = section == TvfreakSection.PICKS
    val watching = section == TvfreakSection.NOW
    val label = if (watching) stringResource(R.string.continue_watching)
        else preview?.secondaryHighlightText ?: row?.title.orEmpty()
    val meta = listOfNotNull(
        if (continuing != null) item?.subtitle else preview?.contentTypeText,
        fraction?.let { (it * 100).roundToInt().toString() + "%" } ?: preview?.yearText,
        if (watching) preview?.secondaryHighlightText else preview?.runtimeText,
        preview?.genres?.firstOrNull()
    ).filter { it.isNotBlank() }.distinct().joinToString("  ·  ")
    val ratings = preview?.mdbListRatings?.takeIf { showMdb } ?: MDBListRatings()
    val imdb = ratings.imdb ?: preview?.imdbText?.replace(',', '.')?.toDoubleOrNull()
    val shape = RoundedCornerShape(18.dp)
    Box(
        Modifier.tvfreakFrame(height)
            .background(Brush.horizontalGradient(0f to base, .35f to base.copy(alpha = .92f),
                .68f to base.copy(alpha = .22f), 1f to Color.Transparent))
            .background(Brush.linearGradient(listOf(accent.copy(alpha = .09f), Color.Transparent, Color.Transparent)))
            .border(1.dp, text.copy(alpha = .12f), shape)
            .padding(horizontal = 24.dp, vertical = 13.dp)
    ) {
        if (watching && row != null && row.items.size > 1 && !row.isLoading) {
            val position = row.items.indexOfFirst { it.key == item?.key }
            if (position >= 0) {
                Row(Modifier.align(Alignment.BottomEnd)
                    .background(Color.Black.copy(alpha = .7f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(Icons.Default.ChevronLeft, null, Modifier.size(15.dp),
                        tint = if (position > 0) accent else Color.Gray)
                    Text("${position + 1} / ${row.items.size}", color = Color.White,
                        fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 14.sp)
                    Icon(Icons.Default.ChevronRight, null, Modifier.size(15.dp),
                        tint = if (position < row.items.lastIndex) accent else Color.Gray)
                }
            }
        }
        Column(Modifier.fillMaxHeight().fillMaxWidth(.56f), verticalArrangement = Arrangement.SpaceEvenly) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Icon(if (picking) Icons.Default.AutoAwesome else Icons.Default.Movie, null,
                    Modifier.size(15.dp), tint = accent)
                Text(label.uppercase(),
                    color = accent, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 1.4.sp,
                    fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(item?.title.orEmpty(), color = text, fontSize = 28.sp, lineHeight = 32.sp,
                fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TvfreakRatingBadges(ratings.copy(imdb = imdb.takeIf { showImdb }))
                Text(meta, color = text, fontSize = 13.sp, lineHeight = 16.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (height >= 244.dp && !preview?.description.isNullOrBlank()) {
                Text(preview?.description.orEmpty(), color = text.copy(alpha = .8f),
                    fontSize = 13.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (item != null && row?.isLoading != true) {
                Row(Modifier.background(gradient, RoundedCornerShape(9.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (continuing != null) Icon(Icons.Default.PlayArrow, null, Modifier.size(15.dp),
                        tint = NuvioTheme.colors.OnSecondary)
                    Text(stringResource(if (watching && continuing != null) R.string.tvfreak_continue else R.string.tvfreak_open),
                        color = NuvioTheme.colors.OnSecondary, fontWeight = FontWeight.Bold,
                        fontSize = 13.sp, lineHeight = 16.sp, maxLines = 1)
                }
            }
            if (fraction != null) {
                Box(Modifier.fillMaxWidth(.88f).height(5.dp).clip(CircleShape)
                    .background(text.copy(alpha = .24f))) {
                    Spacer(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0f, 1f))
                        .background(gradient, CircleShape))
                }
            }
        }
    }
}
