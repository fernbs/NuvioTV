package com.nuvio.tv.ui.screens.home.tvfreak

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.nuvio.tv.BuildConfig
import com.nuvio.tv.core.network.NetworkResult
import com.nuvio.tv.core.profile.ProfileManager
import com.nuvio.tv.data.repository.TraktLibraryService
import com.nuvio.tv.domain.model.Addon
import com.nuvio.tv.domain.model.CatalogRow
import com.nuvio.tv.domain.model.skipStep
import com.nuvio.tv.domain.model.supportsExtra
import com.nuvio.tv.ui.screens.home.HomeViewModel
import com.nuvio.tv.ui.screens.home.catalogKey
import com.nuvio.tv.ui.screens.home.isCatalogDisabled
import com.nuvio.tv.ui.screens.home.onCatalogRowItemsChanged
import com.nuvio.tv.ui.screens.home.readCatalogRow
import com.nuvio.tv.ui.screens.home.replaceCatalogRow
import com.nuvio.tv.ui.screens.home.shouldShowOnHome
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import javax.inject.Provider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

private val revisionFormat = Regex("[0-9a-f]{24}(\\.[0-9a-f]{24}){3}")

internal data class TvfreakRevision(val series: String, val films: String, val lists: String, val queue: String) {
    companion object {
        fun parse(text: String): TvfreakRevision? {
            if (!revisionFormat.matches(text)) return null
            val (series, films, lists, queue) = text.split('.')
            return TvfreakRevision(series, films, lists, queue)
        }
    }

    fun affects(id: String, previous: TvfreakRevision?): Boolean {
        // A queue-only change can also come from a playback deletion.
        val queueOnly = previous != null && previous.queue != queue &&
            previous.series == series && previous.films == films
        return when {
            id.startsWith("tvf_list_") -> previous?.lists != lists
            id in setOf("tvf_series_pending", "tvf_watching", "tvf_uptodate", "tvf_completed", "tvf_dropped", "tvf_rewatch") ->
                previous?.series != series || queueOnly
            id in setOf("tvf_movies_pending", "tvf_movies_watching", "tvf_movies_completed", "tvf_movies_rewatch") ->
                previous?.films != films || queueOnly
            else -> false
        }
    }
}

// TVFREAK returns up to 100 items per page. Preserve later pages on a pure
// prepend. A shorter first page, including empty, is authoritative on removal.
internal fun tvfreakUpdatedRow(current: CatalogRow, fresh: CatalogRow): CatalogRow {
    val old = current.items
    val page = fresh.items
    if (page.isEmpty() || old.isEmpty()) return fresh
    val offset = page.indexOfFirst { it.id == old.first().id }
    if (offset < 0 || page.size < 100 && page.size != old.size + offset) return fresh
    val overlap = page.drop(offset)
    if (overlap.size > old.size || overlap.indices.any { overlap[it].id != old[it].id }) return fresh
    if (offset == 0) return current
    if (page.take(offset).any { added -> old.any { it.id == added.id } }) return fresh
    return current.copy(items = page.take(offset) + old, nextSkip = current.nextSkip + offset)
}

@HiltViewModel
internal class TvfreakLiveViewModel @Inject constructor(
    http: OkHttpClient,
    val profiles: ProfileManager,
    val library: Provider<TraktLibraryService>
) : ViewModel() {
    private val client = http.newBuilder().callTimeout(5, TimeUnit.SECONDS).build()
    var applied: TvfreakRevision? = null
    var scopeKey: Triple<Int, String, Long>? = null

    suspend fun revision(base: String): TvfreakRevision = withContext(Dispatchers.IO) {
        val request = Request.Builder().url("$base/library-version").header("Cache-Control", "no-cache").build()
        client.newCall(request).execute().use { response ->
            check(response.isSuccessful)
            checkNotNull(TvfreakRevision.parse(response.body?.string().orEmpty()))
        }
    }
}

// Scoped to the visible destination. No work during playback or when the TV sleeps.
@Composable
internal fun TvfreakLive(home: HomeViewModel? = null) {
    val owner = LocalLifecycleOwner.current
    val live: TvfreakLiveViewModel = hiltViewModel()
    LaunchedEffect(owner, home, live) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var retryMs = 3000L
            while (isActive) {
                val addon = home?.addonsCache?.firstOrNull { it.enabled && it.id == TVFREAK_ADDON }
                val base = if (home == null) {
                    val api = BuildConfig.TRAKT_API_URL.trimEnd('/')
                    if (!api.endsWith("/trakt")) return@repeatOnLifecycle
                    api.removeSuffix("/trakt")
                } else addon?.baseUrl?.trimEnd('/')?.removeSuffix("/manifest.json")
                if (base == null || !base.startsWith("https://") || home?.catalogsLoadInProgress == true) {
                    delay(1500)
                    continue
                }
                val key = Triple(live.profiles.activeProfileId.value, base, home?.catalogLoadGeneration ?: 0L)
                val previous = live.applied.takeIf { live.scopeKey == key }
                try {
                    val version = live.revision(base)
                    if (version != previous && key.first == live.profiles.activeProfileId.value) {
                        val applied = if (home == null) live.library.get().refreshFromTvfreak()
                            else addon != null && home.applyTvfreakChanges(addon, key.third, previous, version)
                        if (applied) {
                            live.applied = version
                            live.scopeKey = key
                        }
                        check(applied)
                    }
                    retryMs = 3000L
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // Retain the last good rows and retry the unacknowledged revision.
                    retryMs = (retryMs * 2).coerceAtMost(60_000L)
                }
                delay(retryMs)
            }
        }
    }
}

private suspend fun HomeViewModel.applyTvfreakChanges(
    addon: Addon, generation: Long, previous: TvfreakRevision?, version: TvfreakRevision
): Boolean = coroutineScope {
    if (catalogLoadGeneration != generation || addon !in addonsCache) return@coroutineScope false
    val targets = addon.catalogs.filter { catalog ->
        version.affects(catalog.id, previous) && catalog.shouldShowOnHome() &&
            !isCatalogDisabled(addon.baseUrl, addon.id, catalog.apiType, catalog.id, catalog.name)
    }
    val results = targets.map { catalog ->
        async {
            val key = catalogKey(addon.id, catalog.apiType, catalog.id)
            // Unopened lazy rows fetch current data when first shown. Empty loaded rows
            // still participate so the very first save can create a section.
            val current = readCatalogRow(key)
            if (current == null && synchronized(catalogStateLock) { key in pendingLazyCatalogs }) return@async true
            if (current?.isLoading == true || (current == null && pendingCatalogLoads > 0)) return@async false
            val response = catalogLoadSemaphore.withPermit {
                catalogRepository.getCatalog(
                    addonBaseUrl = addon.baseUrl, addonId = addon.id, addonName = addon.displayName,
                    catalogId = catalog.id, catalogName = catalog.name, type = catalog.apiType,
                    skipStep = catalog.skipStep(), supportsSkip = catalog.supportsExtra("skip")
                ).first { it !is NetworkResult.Loading }
            }
            val latest = readCatalogRow(key)
            if (response !is NetworkResult.Success || generation != catalogLoadGeneration ||
                addon !in addonsCache || latest?.isLoading == true || latest?.nextSkip != current?.nextSkip ||
                latest?.items?.map { it.id } != current?.items?.map { it.id }) return@async false
            val fresh = response.data
            val updated = if (latest == null) fresh else tvfreakUpdatedRow(latest, fresh)
            if (updated !== latest) {
                replaceCatalogRow(key, updated)
                onCatalogRowItemsChanged(key)
                scheduleUpdateCatalogRows()
            }
            true
        }
    }
    results.awaitAll().all { it }
}
