package com.nuvio.tv.ui.screens.home.tvfreak

import com.nuvio.tv.ui.screens.home.HeroCarouselRow
import com.nuvio.tv.ui.screens.home.HomeViewModel
import com.nuvio.tv.ui.screens.home.MODERN_CONTINUE_WATCHING_ROW_KEY
import com.nuvio.tv.ui.screens.home.MODERN_UPCOMING_ROW_KEY
import com.nuvio.tv.ui.screens.home.catalogKey
import com.nuvio.tv.ui.screens.home.loadCatalogPipeline
import com.nuvio.tv.ui.screens.home.readCatalogRow

internal const val TVFREAK_ADDON = "com.fernbs.tvfreak"
internal val discovery = setOf("tvf_recs_series", "tvf_recs_movies")

internal enum class TvfreakSection { NOW, SAVED, PICKS, NEXT, LISTS, EXPLORE }

internal fun HeroCarouselRow.tvfreakSection(): TvfreakSection = when {
    key == MODERN_CONTINUE_WATCHING_ROW_KEY -> TvfreakSection.NOW
    key == MODERN_UPCOMING_ROW_KEY -> TvfreakSection.NEXT
    addonId != TVFREAK_ADDON -> TvfreakSection.EXPLORE
    else -> when (catalogId) {
        "tvf_watching", "tvf_movies_watching" -> TvfreakSection.NOW
        "tvf_series_pending", "tvf_movies_pending" -> TvfreakSection.SAVED
        "tvf_recs_series", "tvf_recs_movies", "tvf_similar_movies", "tvf_similar_series" -> TvfreakSection.PICKS
        "tvf_uptodate" -> TvfreakSection.NEXT
        else -> TvfreakSection.LISTS
    }
}

// Use only enabled, visible catalogs of the installed addon. Never load a
// profile's hidden rows or send its viewing history to another provider.
internal fun HomeViewModel.refreshTvfreakPicks(visible: Set<String>, refresh: Boolean) {
    val addon = addonsCache.firstOrNull { it.enabled && it.id == TVFREAK_ADDON } ?: return
    for (catalog in addon.catalogs) {
        if (catalog.id !in discovery || catalog.id !in visible) continue
        val key = catalogKey(addon.id, catalog.apiType, catalog.id)
        if (readCatalogRow(key) == null) {
            requestLazyCatalogLoad(key)
        } else if (refresh) {
            // The existing merge rechecks the live focus when the response arrives.
            pendingCatalogLoads++
            loadCatalogPipeline(addon, catalog, catalogLoadGeneration, isRefresh = true)
        }
    }
}
