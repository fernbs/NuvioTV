package com.nuvio.tv.ui.screens.home.tvfreak

import com.nuvio.tv.ui.screens.home.ContinueWatchingItem
import com.nuvio.tv.ui.screens.home.HomeRow
import com.nuvio.tv.ui.screens.home.homeItemStatusKey

private val queueCatalogs = setOf(
    "tvf_watching", "tvf_movies_watching", "tvf_series_pending", "tvf_movies_pending", "tvf_uptodate"
)

// The native rail already offers direct playback. Keep additional titles, all
// personal lists, and the original rows when Continue Watching is disabled.
internal fun tvfreakHomeRows(
    rows: List<HomeRow>,
    continuing: List<ContinueWatchingItem>
): List<HomeRow> {
    if (continuing.isEmpty()) return rows
    val playing = continuing.mapTo(mutableSetOf()) { item ->
        when (item) {
            is ContinueWatchingItem.InProgress ->
                homeItemStatusKey(item.progress.contentId, item.progress.contentType)
            is ContinueWatchingItem.NextUp ->
                homeItemStatusKey(item.info.contentId, item.info.contentType)
        }
    }
    return rows.mapNotNull { home ->
        val row = (home as? HomeRow.Catalog)?.row ?: return@mapNotNull home
        if (row.catalogId !in queueCatalogs || row.addonId != "com.fernbs.tvfreak") return@mapNotNull home
        val visible = row.items.filterNot {
            homeItemStatusKey(it.id, it.apiType) in playing ||
                (it.imdbId != null && homeItemStatusKey(it.imdbId, it.apiType) in playing)
        }
        when {
            visible.size == row.items.size -> home
            visible.isEmpty() -> null
            else -> HomeRow.Catalog(row.copy(items = visible))
        }
    }
}
