package com.nuvio.tv.ui.screens.home.tvfreak

import com.nuvio.tv.domain.model.CatalogRow
import com.nuvio.tv.ui.screens.home.GridItem
import com.nuvio.tv.ui.screens.home.ContinueWatchingItem
import com.nuvio.tv.ui.screens.home.HomeRow
import com.nuvio.tv.ui.screens.home.HeroCarouselRow
import com.nuvio.tv.ui.screens.home.ModernCarouselItem
import com.nuvio.tv.ui.screens.home.ModernPayload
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
        .filter { it.addonId == TVFREAK_ADDON && it.catalogId in watchingCatalogs }
        .flatMap { it.items }.flatMap { item ->
            listOfNotNull(item.id, item.imdbId).map { homeItemStatusKey(it, item.apiType) }
        }.toSet()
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
            val pending = row.catalogId in savedCatalogs
            listOfNotNull(it.id, it.imdbId).any { id ->
                val key = homeItemStatusKey(id, it.apiType)
                key in playing || (pending && key in started)
            }
        }
        when {
            visible.size == row.items.size -> home
            visible.isEmpty() -> null
            else -> HomeRow.Catalog(row.copy(items = visible))
        }
    }
}

private val watchingCatalogs = setOf("tvf_watching", "tvf_movies_watching")
internal val savedCatalogs = setOf("tvf_series_pending", "tvf_movies_pending")

internal val typedCatalogs = savedCatalogs + discovery

// Alternate series and movies while preserving each source's ranking, actions
// and typed IDs. A TV and a film can share a numeric TMDB ID.
private fun mixedCards(rows: List<HeroCarouselRow>): List<ModernCarouselItem> {
    val result = mutableListOf<ModernCarouselItem>()
    val seen = mutableSetOf<Pair<String, String>>()
    for (index in 0 until (rows.maxOfOrNull { it.items.size } ?: 0)) {
        for (row in rows) {
            val card = row.items.getOrNull(index) ?: continue
            val payload = card.payload as? ModernPayload.Catalog
            val id = payload?.itemId ?: card.key
            val type = payload?.itemType ?: row.apiType.orEmpty()
            if (seen.add(type to id)) result.add(card)
        }
    }
    return result
}

// Keep the next pageable catalog on the row. When it runs out, hand off to
// the next one without changing the row's focus key.
private fun mergedRow(
    rows: List<HeroCarouselRow>, key: String, title: String, native: HeroCarouselRow? = null
): HeroCarouselRow? {
    val cards = native?.items.orEmpty() + mixedCards(rows)
    if (cards.isEmpty()) return null
    val source = rows.firstOrNull { it.supportsSkip && it.hasMore } ?: rows.firstOrNull() ?: native ?: return null
    return source.copy(key = key, title = title, items = cards.asStable())
}

internal fun tvfreakViewingRows(rows: List<HeroCarouselRow>, title: String): List<HeroCarouselRow> {
    val shows = rows.filter { it.addonId == TVFREAK_ADDON && it.catalogId in watchingCatalogs }
    if (shows.isEmpty()) return rows
    val native = rows.firstOrNull { it.key == MODERN_CONTINUE_WATCHING_ROW_KEY }
    val combined = mergedRow(shows, MODERN_CONTINUE_WATCHING_ROW_KEY, title, native)
    return listOfNotNull(combined) + rows.filterNot { it === native || it in shows }
}

internal fun tvfreakHomeGroups(
    rows: List<HeroCarouselRow>, watching: String, savedSeries: String, savedMovies: String,
    pickSeries: String, pickMovies: String
): Map<TvfreakSection, List<HeroCarouselRow>> {
    val sources = tvfreakViewingRows(rows, watching).groupBy { it.tvfreakSection() }
    val home = buildList {
        addAll(sources[TvfreakSection.NOW].orEmpty())
        val saved = sources[TvfreakSection.SAVED].orEmpty()
        for (id in savedCatalogs) {
            val title = if (id == "tvf_series_pending") savedSeries else savedMovies
            mergedRow(saved.filter { it.catalogId == id }, id, title)?.let { add(it) }
        }
        val (series, movies) = sources[TvfreakSection.PICKS].orEmpty().partition {
            it.catalogId == "tvf_recs_series" || it.catalogId == "tvf_similar_series"
        }
        mergedRow(series, "tvfreak_for_you_series", pickSeries)?.let { add(it) }
        mergedRow(movies, "tvfreak_for_you_movies", pickMovies)?.let { add(it) }
    }
    val groups = sources - setOf(TvfreakSection.NOW, TvfreakSection.SAVED, TvfreakSection.PICKS)
    return if (home.isEmpty()) groups else groups + (TvfreakSection.NOW to home)
}

// Classic and Grid render playback separately from their catalog rows.
internal data class TvfreakShelves(
    val rows: List<HomeRow>,
    val extras: List<CatalogRow>,
    val grid: List<GridItem>
)

internal fun tvfreakShelves(
    home: List<HomeRow>,
    catalogs: List<CatalogRow>,
    continuing: List<ContinueWatchingItem>,
    grid: List<GridItem> = emptyList(),
    savedSeries: String? = null,
    savedMovies: String? = null,
    pickSeries: String? = null,
    pickMovies: String? = null
): TvfreakShelves {
    val source = home.ifEmpty { catalogs.filter { it.items.isNotEmpty() }.map { HomeRow.Catalog(it) } }
    val filtered = tvfreakHomeRows(source, continuing)
    val seen = mutableSetOf<Pair<String, String>>()
    val extras = filtered.filterIsInstance<HomeRow.Catalog>().map { it.row }
        .filter { it.addonId == TVFREAK_ADDON && it.catalogId in watchingCatalogs }
        .map { row -> row.copy(items = row.items.filter {
            !it.id.startsWith("__placeholder_") && seen.add(it.apiType to it.id)
        }) }.filter { it.items.isNotEmpty() }

    val titles = linkedMapOf(
        "tvf_series_pending" to savedSeries, "tvf_movies_pending" to savedMovies,
        "tvf_recs_series" to pickSeries, "tvf_recs_movies" to pickMovies
    )
    fun priority(addon: String, catalog: String) =
        if (addon == TVFREAK_ADDON && catalog in titles) titles.keys.indexOf(catalog) else titles.size
    fun title(addon: String, catalog: String) = titles[catalog].takeIf { addon == TVFREAK_ADDON }
    val rows = filtered.mapNotNull { entry ->
        when (entry) {
            is HomeRow.Catalog -> with(entry.row) {
                if (addonId == TVFREAK_ADDON && catalogId in watchingCatalogs) null
                else title(addonId, catalogId)?.let { HomeRow.Catalog(copy(catalogName = it)) } ?: entry
            }
            is HomeRow.PlaceholderCatalog -> entry.takeUnless { it.addonId == TVFREAK_ADDON && it.catalogId in watchingCatalogs }
            else -> entry
        }
    }.sortedBy { if (it is HomeRow.Catalog) priority(it.row.addonId, it.row.catalogId) else titles.size }

    val pending = rows.filterIsInstance<HomeRow.Catalog>().map { it.row }
        .filter { it.addonId == TVFREAK_ADDON && it.catalogId in savedCatalogs }
        .associate { it.catalogId to it.items.mapTo(mutableSetOf()) { item -> item.id } }
    fun hidden(addon: String, catalog: String) = addon == TVFREAK_ADDON &&
        (catalog in watchingCatalogs || (catalog in savedCatalogs && pending[catalog].isNullOrEmpty()))
    val visible = grid.mapNotNull { item ->
        when (item) {
            is GridItem.SectionDivider -> if (hidden(item.addonId, item.catalogId)) null
                else item.copy(catalogName = title(item.addonId, item.catalogId) ?: item.catalogName)
            is GridItem.SeeAll -> item.takeUnless { hidden(it.addonId, it.catalogId) }
            is GridItem.Content -> item.takeUnless {
                hidden(it.addonId, it.catalogId) || (it.addonId == TVFREAK_ADDON &&
                    it.catalogId in savedCatalogs && it.item.id !in pending[it.catalogId].orEmpty())
            }
            else -> item
        }
    }.sortedBy {
        when (it) {
            is GridItem.Hero -> -1
            is GridItem.SectionDivider -> priority(it.addonId, it.catalogId)
            is GridItem.Content -> priority(it.addonId, it.catalogId)
            is GridItem.SeeAll -> priority(it.addonId, it.catalogId)
            else -> titles.size
        }
    }
    return TvfreakShelves(rows, extras, visible)
}
