package com.nuvio.tv.ui.screens.home.tvfreak

import com.nuvio.tv.ui.screens.home.HeroCarouselRow
import com.nuvio.tv.ui.screens.home.ModernCarouselItem
import com.nuvio.tv.ui.screens.home.extractYear
import com.nuvio.tv.ui.util.asStable

internal fun String?.isPersonalList(addon: String?) =
    addon == TVFREAK_ADDON && this?.startsWith("tvf_list_") == true

internal enum class ListType(val api: String?) { ALL(null), SERIES("series"), MOVIES("movie") }
internal enum class ListEra { ALL, RECENT, TENS, EARLIER }
internal enum class ListOrder { ORIGINAL, TITLE, NEWEST, OLDEST }

internal data class ListFilter(
    val catalog: String? = null,
    val type: ListType = ListType.ALL,
    val era: ListEra = ListEra.ALL,
    val order: ListOrder = ListOrder.ORIGINAL
) {
    val needsAllPages get() = era != ListEra.ALL || order != ListOrder.ORIGINAL

    fun accepts(row: HeroCarouselRow): Boolean =
        if (catalog != null) row.catalogId == catalog && row.catalogId.isPersonalList(row.addonId)
        else type == ListType.ALL || type.api == row.apiType

    fun apply(row: HeroCarouselRow): HeroCarouselRow? {
        if (!accepts(row)) return null
        if (!needsAllPages || row.isLoading && row.items.firstOrNull()?.metaPreview == null) return row
        fun year(item: ModernCarouselItem) =
            extractYear(item.metaPreview?.releaseInfo ?: item.heroPreview.yearText)?.toIntOrNull()
        val cards = row.items.filter {
            when (era) {
                ListEra.ALL -> true
                ListEra.RECENT -> (year(it) ?: 0) >= 2020
                ListEra.TENS -> (year(it) ?: 0) in 2010..2019
                ListEra.EARLIER -> (year(it) ?: Int.MAX_VALUE) < 2010
            }
        }
        if (cards.isEmpty()) return null
        val sorted = when (order) {
            ListOrder.ORIGINAL -> cards
            ListOrder.TITLE -> cards.sortedBy { it.title.lowercase() }
            ListOrder.NEWEST -> cards.sortedByDescending { year(it) ?: Int.MIN_VALUE }
            ListOrder.OLDEST -> cards.sortedBy { year(it) ?: Int.MAX_VALUE }
        }
        return row.copy(items = sorted.asStable())
    }
}

internal data class ListView(
    val rows: List<HeroCarouselRow>,
    val targets: List<HeroCarouselRow>,
    val empty: Boolean
)

// A personal list may include films outside the watchlist. Keep its own name,
// actions and paging key, and never label those films as unstarted.
internal fun listView(
    groups: Map<TvfreakSection, List<HeroCarouselRow>>, section: TvfreakSection?, filter: ListFilter
): ListView {
    val rows = section?.let { groups[it] }.orEmpty()
    val home = section == TvfreakSection.NOW
    if ((!home && section != TvfreakSection.LISTS) || filter == ListFilter()) {
        return ListView(rows, emptyList(), false)
    }
    val lists = groups[TvfreakSection.LISTS].orEmpty()
    val candidates = when {
        filter.catalog != null -> lists
        home -> rows.filter { it.tvfreakSection() == TvfreakSection.SAVED }
        else -> rows
    }
    val targets = candidates.filter(filter::accepts)
    val filtered = targets.mapNotNull(filter::apply)
    val result = if (home) {
        rows.filter { it.tvfreakSection() == TvfreakSection.NOW } + filtered +
            rows.filter { it.tvfreakSection() == TvfreakSection.PICKS }
    } else filtered
    return ListView(result, targets, filtered.isEmpty())
}
