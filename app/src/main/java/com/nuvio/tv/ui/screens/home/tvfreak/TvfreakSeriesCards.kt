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
    private val row: CatalogRow,
    private val style: PosterCardStyle,
    private val ratings: Boolean,
    private val open: (String, String, String) -> Unit,
    private val options: (MetaPreview, String) -> Unit,
    private val seeAll: (String, String, String) -> Unit
) {
    val count = row.items.size + if (row.hasMore) 1 else 0

    @OptIn(ExperimentalTvMaterial3Api::class)
    fun append(
        scope: LazyListScope,
        offset: Int,
        focus: MutableMap<Int, FocusRequester>,
        focused: (Int) -> Unit
    ) {
        scope.itemsIndexed(row.items, key = { _, show -> "tvfreak_resume_${show.id}" }) { index, show ->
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
        if (row.hasMore) scope.item(key = "tvfreak_resume_all") {
            val position = offset + row.items.size
            Button(
                onClick = { seeAll(row.catalogId, row.addonId, row.apiType) },
                modifier = Modifier.onFocusChanged { if (it.isFocused) focused(position) }
                    .focusRequester(focus.getOrPut(position) { FocusRequester() })
            ) { Text(stringResource(R.string.action_see_all)) }
        }
    }
}
