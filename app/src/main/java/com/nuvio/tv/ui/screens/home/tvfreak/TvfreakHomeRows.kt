package com.nuvio.tv.ui.screens.home.tvfreak

import com.nuvio.tv.ui.screens.home.ContinueWatchingItem
import com.nuvio.tv.ui.screens.home.HomeRow
import com.nuvio.tv.ui.screens.home.HeroCarouselRow
import com.nuvio.tv.ui.screens.home.MODERN_CONTINUE_WATCHING_ROW_KEY
import com.nuvio.tv.ui.util.asStable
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
    // A series can move from watchlist to watching while the two rows load.
    val started = rows.filterIsInstance<HomeRow.Catalog>().map { it.row }
        .filter { it.addonId == TVFREAK_ADDON && it.catalogId == "tvf_watching" }
        .flatMap { it.items }.flatMap { listOfNotNull(it.id, it.imdbId) }.toSet()
    if (continuing.isEmpty() && started.isEmpty()) return rows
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
        if (row.catalogId !in queueCatalogs || row.addonId != TVFREAK_ADDON) return@mapNotNull home
        val visible = row.items.filterNot {
            (row.catalogId == "tvf_series_pending" && (it.id in started || it.imdbId?.let(started::contains) == true)) ||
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

// Native episode cards keep direct playback. The addon supplies only the
// remaining shows after tvfreakHomeRows, with their real catalog actions.
internal fun tvfreakViewingRows(rows: List<HeroCarouselRow>, title: String): List<HeroCarouselRow> {
    val shows = rows.firstOrNull { it.addonId == TVFREAK_ADDON && it.catalogId == "tvf_watching" }
        ?: return rows
    val native = rows.firstOrNull { it.key == MODERN_CONTINUE_WATCHING_ROW_KEY }
    val combined = shows.copy(
        key = MODERN_CONTINUE_WATCHING_ROW_KEY,
        title = title,
        items = if (native == null) shows.items else (native.items.list + shows.items.list).asStable()
    )
    return listOf(combined) + rows.filterNot { it === native || it === shows }
}
