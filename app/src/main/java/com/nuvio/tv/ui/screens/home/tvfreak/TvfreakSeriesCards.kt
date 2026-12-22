package com.nuvio.tv.ui.screens.home.tvfreak

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.tv.material3.Button
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.domain.model.CatalogRow
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.ui.components.ContentCard
import com.nuvio.tv.ui.components.PosterCardStyle

// These titles have no native playback target. Open their details without
// inventing an episode or a progress value.
class TvfreakSeriesCards(
    private val rows: List<CatalogRow>,
    private val style: PosterCardStyle,
    private val ratings: Boolean,
    private val open: (String, String, String) -> Unit,
    private val options: (MetaPreview, String) -> Unit,
    private val seeAll: (String, String, String) -> Unit
) {
    private val cards = rows.flatMap { row -> row.items.map { row to it } }
    private val more = rows.filter { it.hasMore }
    val count = cards.size + more.size
    fun itemAt(index: Int) = cards.getOrNull(index)?.second

    @OptIn(ExperimentalTvMaterial3Api::class)
    fun append(
        scope: LazyListScope,
        offset: Int,
        focus: MutableMap<Int, FocusRequester>,
        focused: (Int) -> Unit
    ) {
        scope.itemsIndexed(cards, key = { _, card -> "tvfreak_resume_${card.second.apiType}_${card.second.id}" }) { index, (row, show) ->
            val position = offset + index
            ContentCard(
                item = show,
                focusRequester = focus.getOrPut(position) { FocusRequester() },
                posterCardStyle = style,
                showImdbRatings = ratings,
                onFocus = { focused(position) },
                onClick = { open(show.id, show.apiType, row.addonBaseUrl) },
                onLongPress = { options(show, row.addonBaseUrl) }
            )
        }
        scope.itemsIndexed(more, key = { _, row -> "tvfreak_all_${row.catalogId}" }) { index, row ->
            val position = offset + cards.size + index
            Button(
                onClick = { seeAll(row.catalogId, row.addonId, row.apiType) },
                modifier = Modifier.onFocusChanged { if (it.isFocused) focused(position) }
                    .focusRequester(focus.getOrPut(position) { FocusRequester() })
            ) { Text(stringResource(R.string.action_see_all) + " · " + stringResource(if (row.apiType == "movie") R.string.type_movies else R.string.type_series)) }
        }
    }
}
