package com.nuvio.tv.ui.screens.home.tvfreak

import com.nuvio.tv.domain.model.CatalogRow
import com.nuvio.tv.domain.model.ContentType
import com.nuvio.tv.domain.model.MDBListRatings
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.domain.model.PosterShape
import com.nuvio.tv.domain.model.WatchProgress
import com.nuvio.tv.domain.model.Video
import com.nuvio.tv.ui.screens.home.ContinueWatchingItem
import com.nuvio.tv.ui.screens.home.HeroCarouselRow
import com.nuvio.tv.ui.screens.home.HomeRow
import com.nuvio.tv.ui.screens.home.GridItem
import com.nuvio.tv.updater.UpdateUiState
import com.nuvio.tv.ui.screens.home.ModernPayload
import com.nuvio.tv.ui.screens.home.buildCatalogItem
import com.nuvio.tv.ui.util.StableList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TvfreakHomeTest {
    private fun section(id: String, provider: String = TVFREAK_ADDON) =
        HeroCarouselRow(id, "Custom title", 0, StableList(), id, provider).tvfreakSection()

    @Test fun playbackAndWatchlistHaveSeparateDestinations() {
        for (id in listOf("continue_watching", "tvf_watching", "tvf_movies_watching")) {
            assertEquals(TvfreakSection.NOW, section(id))
        }
        for (id in listOf("tvf_series_pending", "tvf_movies_pending")) {
            assertEquals(TvfreakSection.SAVED, section(id))
        }
        assertEquals(TvfreakSection.NEXT, section("upcoming_section"))
        assertEquals(TvfreakSection.NEXT, section("tvf_uptodate"))
    }

    @Test fun recommendationsAreIndependentOfSavedListsAndOtherAddons() {
        for (id in listOf("tvf_recs_series", "tvf_recs_movies", "tvf_similar_movies", "tvf_similar_series")) {
            assertEquals(TvfreakSection.PICKS, section(id))
        }
        assertEquals(TvfreakSection.LISTS, section("tvf_list_42"))
        assertEquals(TvfreakSection.LISTS, section("tvf_completed"))
        assertEquals(TvfreakSection.EXPLORE, section("tvf_movies_pending", "other"))
    }

    private val paused = ContinueWatchingItem.InProgress(
        WatchProgress("tt123", "series", "Example", null, null, null, "tt123:1:4", 1, 4,
            null, 410L, 1000L, 1L)
    )

    private val title = MetaPreview(
        id = "tmdb:123", type = ContentType.SERIES, name = "Example",
        poster = null, posterShape = PosterShape.POSTER, background = null, logo = null,
        description = null, releaseInfo = null, imdbRating = null, genres = emptyList(), imdbId = "tt123"
    )

    private val queue = CatalogRow(TVFREAK_ADDON, "TVFREAK", "https://example.invalid", "tvf_series_pending",
        "Watchlist", ContentType.SERIES, items = listOf(title))

    @Test fun pausedEpisodeRemovesOnlyTheMatchingQueueCard() {
        val other = title.copy(id = "tmdb:12", imdbId = "tt12")
        val pending = HomeRow.Catalog(queue.copy(items = listOf(title, other)))
        val list = HomeRow.Catalog(queue.copy(catalogId = "tvf_list_42"))
        val result = tvfreakHomeRows(listOf(pending, list), listOf(paused))
        assertEquals(listOf(HomeRow.Catalog(queue.copy(items = listOf(other))), list), result)
        assertEquals(2, pending.row.items.size)
    }

    @Test fun emptyQueuesDisappearButDisablingContinueWatchingKeepsEveryTitle() {
        val rows = listOf(HomeRow.Catalog(queue))
        assertTrue(tvfreakHomeRows(rows, listOf(paused)).isEmpty())
        assertEquals(rows, tvfreakHomeRows(rows, emptyList()))
        assertEquals(.41f, paused.progress.progressPercentage, .001f)
    }

    private fun episode(season: Int, number: Int) = Video(
        id = "$season:$number", title = "Episode", season = season, episode = number,
        released = null, thumbnail = null, overview = null
    )

    @Test fun outOfOrderSeasonGapsAndPartialPlaybackStayInTheirOwnSlots() {
        val videos = listOf(episode(1, 4), episode(1, 1), episode(1, 3), episode(1, 2),
            episode(1, 2), episode(0, 1))
        val meters = seasonMeters(videos, setOf(1 to 1, 1 to 3), mapOf((1 to 4) to paused.progress))
        val regular = meters.getValue(1)
        assertEquals(2, regular.watched)
        assertEquals(listOf(1f, 0f, 1f, .41f), regular.segments)
        assertEquals(0, meters.getValue(0).watched)
        assertTrue(!regular.complete)
    }

    @Test fun longSeasonsPreserveGapsAndCompletion() {
        val values = List(60) { if (it in 6..8) 0f else 1f }
        assertEquals(0f, SeasonMeter(values).segments[2], .001f)
        assertEquals(20, SeasonMeter(values).segments.size)
        assertTrue(SeasonMeter(List(60) { 1f }).complete)
        assertTrue(!SeasonMeter(emptyList()).complete)
    }

    @Test fun focusedHeroKeepsArtworkAndRatingsWhenDetailsArePartial() {
        val base = title.copy(background = "wide", imdbRating = 8.3f, genres = listOf("Comedy"),
            mdbListRatings = MDBListRatings(tomatoes = 95.0))
        val preview = base.tvfreakHero(title.copy(poster = "portrait", description = "Synopsis"))
        assertEquals("Synopsis", preview.description)
        assertEquals("wide", preview.backdrop)
        assertEquals("8.3", preview.imdbText)
        assertEquals(95.0, preview.mdbListRatings?.tomatoes)
        assertEquals("Comedy", preview.genres.first())
    }

    @Test fun lateResponsesAndMoviesWithTheSameIdCannotReplaceTheSeries() {
        val movie = title.copy(type = ContentType.MOVIE, name = "Movie", background = "wrong")
        val previous = title.copy(id = "tmdb:999", name = "Previous", description = "wrong")
        val initial = title.tvfreakHero(null)
        assertEquals(initial, title.tvfreakHero(movie))
        assertEquals(initial, title.tvfreakHero(previous))
        assertEquals(null, initial.imdbText)
        assertEquals(null, initial.backdrop)
    }

    @Test fun heroKeepsEpisodeContextWhileUpdatingTheDescription() {
        val initial = title.tvfreakHero(null, label = "S2 E4").copy(secondaryHighlightText = "41%")
        val preview = title.tvfreakHero(title.copy(description = "Episode", runtime = "49"), initial)
        assertEquals("S2 E4", preview.contentTypeText)
        assertEquals("41%", preview.secondaryHighlightText)
        assertEquals("49m", preview.runtimeText)
        assertEquals("Episode", preview.description)
    }

    @Test fun revisionsRefreshOnlyChangedLibraryRows() {
        val old = TvfreakRevision("s1", "m1", "l1", "w1")
        val film = old.copy(films = "m2", queue = "w2")
        assertTrue(film.affects("tvf_movies_pending", old))
        assertTrue(!film.affects("tvf_series_pending", old))
        assertTrue(!film.affects("tvf_recs_movies", old))
        assertTrue(!film.affects("tvf_list_3", old))
        assertTrue(old.copy(series = "s2").affects("tvf_series_pending", old))
        assertTrue(old.copy(lists = "l2").affects("tvf_list_3", old))
        assertTrue(old.copy(queue = "w2").affects("tvf_watching", old))
        assertTrue(!old.affects("tvf_movies_pending", old))
        assertTrue(old.affects("tvf_series_pending", null))
    }

    @Test fun malformedResponsesNeverCountAsLibraryChanges() {
        val hash = "ab".repeat(12)
        val version = List(4) { hash }.joinToString(".")
        assertEquals(TvfreakRevision(hash, hash, hash, hash), TvfreakRevision.parse(version))
        assertEquals(null, TvfreakRevision.parse("<html>error</html>"))
        assertEquals(null, TvfreakRevision.parse(version.dropLast(1)))
    }

    @Test fun firstSaveAndLastRemovalAreBothAuthoritative() {
        val empty = queue.copy(items = emptyList())
        assertEquals(queue, tvfreakUpdatedRow(empty, queue))
        assertEquals(empty, tvfreakUpdatedRow(queue, empty))
        val pair = queue.copy(items = listOf(title, title.copy(id = "tt222")))
        assertEquals(queue, tvfreakUpdatedRow(pair, queue))
        assertEquals(pair, tvfreakUpdatedRow(queue, pair))
    }

    @Test fun newTitleKeepsLoadedPagesAndAdvancesSkipWithoutDuplicates() {
        val old = queue.copy(items = (1..150).map { title.copy(id = "tt" + it) }, nextSkip = 150)
        val added = title.copy(id = "tt0")
        val fresh = queue.copy(items = listOf(added) + old.items.take(99), nextSkip = 100)
        val updated = tvfreakUpdatedRow(old, fresh)
        assertEquals(listOf(added) + old.items, updated.items)
        assertEquals(151, updated.nextSkip)
        assertEquals(updated, tvfreakUpdatedRow(updated, fresh))
    }

    @Test fun onlyOneContinueWatchingRowKeepsBothPlayableAndCatalogOnlyShows() {
        val other = title.copy(id = "tt222", imdbId = "tt222", name = "30 Rock")
        val watching = queue.copy(catalogId = "tvf_watching", items = listOf(title, other))
        val filtered = tvfreakHomeRows(listOf(HomeRow.Catalog(watching)), listOf(paused))
        assertEquals(listOf(other), (filtered.single() as HomeRow.Catalog).row.items)
        val card = buildCatalogItem(other, watching, false, 0)
        val resume = buildCatalogItem(title, watching, false, 0).copy(payload = ModernPayload.ContinueWatching(paused))
        val native = HeroCarouselRow("continue_watching", "Continue", -1, StableList(listOf(resume)))
        val extra = HeroCarouselRow("shows", "Series en curso - Series", 2, StableList(listOf(card)),
            "tvf_watching", TVFREAK_ADDON, "series", supportsSkip = true, hasMore = true)
        val saved = HeroCarouselRow("saved", "Watchlist", 0, StableList(), "tvf_series_pending", TVFREAK_ADDON)
        val result = tvfreakViewingRows(listOf(native, saved, extra, extra.copy(key = "cached")), "Seguir viendo")
        assertEquals(listOf("Seguir viendo", "Watchlist"), result.map { it.title })
        assertEquals(listOf(resume, card), result.first().items.list)
        assertTrue(result.first().supportsSkip && result.first().hasMore)
        assertEquals("Seguir viendo", tvfreakViewingRows(listOf(extra), "Seguir viendo").single().title)
        val external = extra.copy(addonId = "other")
        assertEquals(listOf(native, external), tvfreakViewingRows(listOf(native, external), "Seguir viendo"))
    }

    @Test fun seriesMovingIntoWatchingCannotRemainInPendingDuringRefresh() {
        val saved = HomeRow.Catalog(queue)
        val started = HomeRow.Catalog(queue.copy(catalogId = "tvf_watching"))
        assertEquals(listOf(started), tvfreakHomeRows(listOf(saved, started), emptyList()))
    }

    @Test fun classicAndGridMoveOnlyUnrepresentedSeriesAndDropTheOldHeading() {
        val other = title.copy(id = "tt222", imdbId = "tt222", name = "30 Rock")
        val fresh = title.copy(id = "tt333", imdbId = "tt333")
        val watching = queue.copy(catalogId = "tvf_watching", catalogName = "Series en curso", items = listOf(title, other))
        val pending = queue.copy(items = listOf(other, fresh))
        val outside = watching.copy(addonId = "elsewhere")
        val header = GridItem.SectionDivider(watching.catalogName, watching.catalogId, "", TVFREAK_ADDON, "series")
        val grid = listOf(
            header, GridItem.Content(other, "", watching.catalogId, watching.catalogName, TVFREAK_ADDON),
            GridItem.SeeAll(watching.catalogId, TVFREAK_ADDON, "", "series"),
            GridItem.Content(other, "", pending.catalogId, "Saved", TVFREAK_ADDON),
            GridItem.Content(fresh, "", pending.catalogId, "Saved", TVFREAK_ADDON),
            header.copy(addonId = "elsewhere")
        )
        val catalogs = listOf(watching, pending, outside)
        val shelves = tvfreakShelves(catalogs.map { HomeRow.Catalog(it) }, catalogs, listOf(paused), grid)
        assertEquals(listOf(other), shelves.extras.single().items)
        assertEquals(listOf(HomeRow.Catalog(pending.copy(items = listOf(fresh))), HomeRow.Catalog(outside)), shelves.rows)
        assertEquals(grid.takeLast(2), shelves.grid)
        assertEquals(shelves, tvfreakShelves(emptyList(), catalogs, listOf(paused), grid))
        val only = tvfreakShelves(emptyList(), listOf(watching), emptyList())
        assertTrue(only.rows.isEmpty())
        assertEquals(watching.items, only.extras.single().items)
        val allNative = tvfreakShelves(emptyList(), listOf(watching.copy(items = listOf(title))), listOf(paused))
        assertTrue(allNative.rows.isEmpty() && allNative.extras.isEmpty())
    }

    @Test fun warmResumeChecksForAnApkWithoutInterruptingTheUser() {
        val state = UpdateUiState(autoInstallSupported = false)
        assertTrue(canCheckRelease(state, RESUME_COOLDOWN_MS))
        assertTrue(!canCheckRelease(state, RESUME_COOLDOWN_MS - 1))
        for (blocked in listOf(state.copy(isChecking = true), state.copy(isDownloading = true),
            state.copy(showBanner = true), state.copy(updateBannerEnabled = false),
            state.copy(showUnknownSourcesDialog = true), state.copy(feedbackMessage = "Busy"))) {
            assertTrue(!canCheckRelease(blocked, UPDATE_RECHECK_MS))
        }
    }

    @Test fun homeSplitsSeriesAndMoviePicksEvenWithMatchingIds() {
        val series = buildCatalogItem(title, queue, false, 0)
        val movie = title.copy(type = ContentType.MOVIE, rawType = "movie", name = "Film")
        val film = buildCatalogItem(movie, queue.copy(catalogId = "tvf_movies_pending"), false, 0)
        val saved = HeroCarouselRow("s", "Saved", 2, StableList(listOf(series)),
            "tvf_series_pending", TVFREAK_ADDON, "series", supportsSkip = true)
        val films = saved.copy(key = "f", items = StableList(listOf(film)), catalogId = "tvf_movies_pending",
            apiType = "movie", hasMore = true)
        val recommendations = saved.copy(key = "r", catalogId = "tvf_recs_series")
        val pausedFilms = films.copy(key = "p", catalogId = "tvf_movies_watching")
        val own = saved.copy(key = "personal", catalogId = "tvf_list_12")
        val moviePicks = films.copy(key = "moviePicks", catalogId = "tvf_recs_movies")
        val rows = listOf(moviePicks, recommendations, own, saved, pausedFilms, films)
        val groups = tvfreakHomeGroups(rows, "Seguir viendo", "Por empezar · Series", "Por empezar · Cine",
            "Para ti · Series", "Para ti · Cine")
        assertEquals(setOf(TvfreakSection.NOW, TvfreakSection.LISTS), groups.keys)
        val home = groups.getValue(TvfreakSection.NOW)
        assertEquals(listOf("Seguir viendo", "Por empezar · Series", "Por empezar · Cine",
            "Para ti · Series", "Para ti · Cine"), home.map { it.title })
        assertEquals(listOf("tvf_movies_watching", "tvf_series_pending", "tvf_movies_pending",
            "tvf_recs_series", "tvf_recs_movies"), home.map { it.catalogId })
        assertEquals(listOf(series, film, series, film), home.drop(1).map { it.items.single() })
        assertEquals(5, home.map { it.key }.distinct().size)
        assertTrue(!home[1].hasMore && home[2].hasMore)
        assertEquals(listOf(own), groups[TvfreakSection.LISTS])
        assertEquals(home.filterIndexed { i, _ -> i != 2 },
            listView(groups, TvfreakSection.NOW, ListFilter(type = ListType.SERIES)).rows)
        assertEquals(home.filterIndexed { i, _ -> i != 1 },
            listView(groups, TvfreakSection.NOW, ListFilter(type = ListType.MOVIES)).rows)
        assertEquals(listOf(home.first(), own) + home.takeLast(2),
            listView(groups, TvfreakSection.NOW, ListFilter(catalog = own.catalogId)).rows)
        assertEquals(home, listView(groups, TvfreakSection.NOW, ListFilter()).rows)
        val noProgress = tvfreakHomeGroups(listOf(recommendations, saved), "Now", "Saved", "Films", "Series", "Movies")
        assertEquals(listOf("Saved", "Series"), noProgress.getValue(TvfreakSection.NOW).map { it.title })
        val onlyPicks = tvfreakHomeGroups(listOf(recommendations), "Now", "Saved", "Films", "Series", "Movies")
        assertEquals("Series", onlyPicks.getValue(TvfreakSection.NOW).single().title)
        val onlyFilms = tvfreakHomeGroups(listOf(recommendations.copy(items = StableList()), moviePicks),
            "Now", "Saved", "Films", "Series", "Movies")
        assertEquals("Movies", onlyFilms.getValue(TvfreakSection.NOW).single().title)
    }

    @Test fun classicAndGridShowSavedBeforePicksEvenWhenTheCatalogOrderDiffers() {
        val recs = queue.copy(catalogId = "tvf_recs_series")
        val cards = listOf(queue.copy(catalogId = "tvf_recs_movies", rawType = "movie"), recs,
            queue.copy(catalogId = "tvf_movies_pending", rawType = "movie"), queue)
        val grid = cards.map { GridItem.SectionDivider(it.catalogName, it.catalogId, "", it.addonId, it.apiType) }
        val ordered = tvfreakShelves(emptyList(), cards, emptyList(), grid, "Saved", "Films", "Series", "Movies")
        assertEquals(listOf("Saved", "Films", "Series", "Movies"), ordered.rows.map { (it as HomeRow.Catalog).row.catalogName })
        assertEquals(listOf("Saved", "Films", "Series", "Movies"), ordered.grid.map { (it as GridItem.SectionDivider).catalogName })
    }

    private fun listRow(vararg years: String?): HeroCarouselRow {
        val catalog = queue.copy(catalogId = "tvf_list_8", rawType = "movie")
        val cards = years.mapIndexed { i, date ->
            buildCatalogItem(title.copy(id = "tt$i", rawType = "movie", name = "Title ${years.size - i}",
                releaseInfo = date), catalog, false, 0)
        }
        return HeroCarouselRow("personal", "Seasonal", 0, StableList(cards), catalog.catalogId,
            TVFREAK_ADDON, "movie", supportsSkip = true, hasMore = true)
    }

    @Test fun listSelectionUsesCatalogIdentityAndCanBeReset() {
        val row = listRow("2015", "2024")
        val other = row.copy(key = "other", catalogId = "tvf_list_9")
        val lists = listOf(other, row)
        val groups = mapOf(TvfreakSection.LISTS to lists)
        val selected = ListFilter(catalog = row.catalogId)
        assertEquals(listOf(row), listView(groups, TvfreakSection.LISTS, selected).rows)
        assertEquals(lists, listView(groups, TvfreakSection.LISTS, ListFilter()).rows)
        assertTrue(!selected.accepts(row.copy(addonId = "external")))
        assertTrue(listView(groups, TvfreakSection.LISTS, selected.copy(catalog = "tvf_list_99")).empty)
        assertTrue(listView(groups, TvfreakSection.LISTS, ListFilter(type = ListType.SERIES)).empty)
    }

    @Test fun filterKeepsPagingSourceEvenWhenOnlyLaterPagesMatch() {
        val first = listRow(*Array(100) { "2009" })
        val next = listRow(*Array(101) { if (it == 100) "2020" else "2009" })
        val filter = ListFilter(catalog = first.catalogId, era = ListEra.RECENT)
        fun page(row: HeroCarouselRow) = listView(mapOf(TvfreakSection.LISTS to listOf(row)), TvfreakSection.LISTS, filter)
        assertTrue(page(first).empty && filter.needsAllPages)
        assertEquals(first, page(first).targets.single())
        assertEquals(next.items.last(), page(next).rows.single().items.single())
        assertEquals(101, next.items.size)
    }

    @Test fun yearsAndOrderingKeepUnknownDatesLastAndPreserveActions() {
        val row = listRow("2010", null, "2020", "2009", "2019")
        fun sorted(order: ListOrder) = ListFilter(order = order).apply(row)!!.items.map { it.metaPreview?.releaseInfo }
        assertEquals(listOf("2020", "2019", "2010", "2009", null), sorted(ListOrder.NEWEST))
        assertEquals(listOf("2009", "2010", "2019", "2020", null), sorted(ListOrder.OLDEST))
        assertEquals(row.items.reversed(), ListFilter(order = ListOrder.TITLE).apply(row)!!.items.list)
        assertEquals(listOf(row.items[0], row.items[4]), ListFilter(era = ListEra.TENS).apply(row)!!.items.list)
        assertEquals(row.items[3], ListFilter(era = ListEra.EARLIER).apply(row)!!.items.single())
        assertEquals(row, ListFilter().apply(row))
    }
}
