package com.nuvio.tv.ui.screens.home.tvfreak

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import coil3.compose.AsyncImage
import com.nuvio.tv.core.network.NetworkResult
import com.nuvio.tv.data.local.LayoutPreferenceDataStore
import com.nuvio.tv.data.local.MDBListSettingsDataStore
import com.nuvio.tv.data.repository.MDBListRepository
import com.nuvio.tv.domain.model.HomeImdbRatingsVisibility
import com.nuvio.tv.domain.model.MDBListSettings
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.domain.repository.MetaRepository
import com.nuvio.tv.ui.screens.home.HeroTitleBlock
import com.nuvio.tv.ui.screens.home.MODERN_HERO_MEDIA_WIDTH_FRACTION
import com.nuvio.tv.ui.screens.home.MODERN_HERO_TEXT_WIDTH_FRACTION
import com.nuvio.tv.ui.screens.home.ModernHeroGradientLayer
import com.nuvio.tv.ui.screens.home.toMdbMeta
import com.nuvio.tv.ui.theme.NuvioTheme
import com.nuvio.tv.ui.util.localizedContentType
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

private class Selection(val item: MetaPreview)
private val LocalSelection = staticCompositionLocalOf<MutableState<Selection?>?> { null }

@Composable
internal fun TvfreakCardPreview(item: MetaPreview, focused: Boolean) {
    val selection = LocalSelection.current ?: return
    if (focused) DisposableEffect(item) {
        val current = Selection(item)
        selection.value = current
        onDispose {
            // Recycling the previous card must not clear its successor, even for duplicate titles.
            if (selection.value === current) selection.value = null
        }
    }
}

@Composable
internal fun TvfreakBrowse(content: @Composable () -> Unit) {
    val selection = remember { mutableStateOf<Selection?>(null) }
    Column(Modifier.fillMaxSize()) {
        // Keep the grid mounted when focus moves between cards, search and filters.
        BrowseHeader(selection)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            CompositionLocalProvider(LocalSelection provides selection) { content() }
        }
    }
}

@Composable
private fun BrowseHeader(selection: State<Selection?>) {
    val item = selection.value?.item ?: return
    val model: TvfreakBrowseViewModel = hiltViewModel()
    val visibility by model.visibility.collectAsState(HomeImdbRatingsVisibility.HIDE_ALL)
    val autoScroll by model.autoScroll.collectAsState(false)
    val settings by model.ratings.collectAsState(MDBListSettings())
    val showRatings = visibility.showRatings
    val showProviders = showRatings && settings.enabled && settings.showOnHero
    val label = localizedContentType(item.apiType)
    key(item.apiType, item.id, item.sourceAddonBaseUrl) {
        var details by remember(item) { mutableStateOf<MetaPreview?>(null) }
        LaunchedEffect(item, showRatings, showProviders) {
            delay(250)
            model.load(item, showRatings, showProviders) { details = it }
        }
        val preview = remember(item, details, label) { item.tvfreakHero(details, label = label) }
        val background = NuvioTheme.colors.Background
        Box(Modifier.fillMaxWidth().fillMaxHeight(.37f).background(background).clipToBounds()) {
            val art = Modifier.align(Alignment.CenterEnd).fillMaxWidth(MODERN_HERO_MEDIA_WIDTH_FRACTION).fillMaxHeight()
            if (preview.backdrop != null) {
                AsyncImage(model = preview.backdrop, contentDescription = null, modifier = art, contentScale = ContentScale.Crop)
                ModernHeroGradientLayer(bgColor = background, isFullScreen = { false }, modifier = art)
            }
            HeroTitleBlock(
                previewProvider = { preview },
                portraitMode = true,
                compact = true,
                showImdbRatings = showRatings,
                mdbListShowOnHero = showProviders,
                mdbListRatingOrder = settings.enabledRatingOrder(),
                descriptionAutoScrollEnabled = autoScroll,
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 52.dp, end = 24.dp)
                    .fillMaxWidth(MODERN_HERO_TEXT_WIDTH_FRACTION)
            )
        }
    }
}

@HiltViewModel
internal class TvfreakBrowseViewModel @Inject constructor(
    private val repository: MetaRepository,
    private val providers: MDBListRepository,
    layout: LayoutPreferenceDataStore,
    mdb: MDBListSettingsDataStore
) : ViewModel() {
    val visibility = layout.homeImdbRatingsVisibility
    val autoScroll = layout.heroDescriptionAutoScrollEnabled
    val ratings = mdb.settings

    suspend fun load(item: MetaPreview, showRatings: Boolean, showProviders: Boolean, display: (MetaPreview) -> Unit) {
        try {
            val needsMeta = item.description.isNullOrBlank() || item.background.isNullOrBlank() ||
                (showRatings && item.imdbRating == null)
            val meta = repository.getCachedMeta(item.apiType, item.id) ?: if (needsMeta) {
                val result = repository.getMetaFromAllAddons(item.apiType, item.id, item.sourceAddonBaseUrl)
                    .first { it !is NetworkResult.Loading }
                if (result is NetworkResult.Success) result.data else null
            } else null
            val enriched = if (meta != null && item.apiType == meta.apiType) item.copy(
                description = meta.description, background = meta.background, logo = meta.logo,
                releaseInfo = meta.releaseInfo, runtime = meta.runtime, genres = meta.genres,
                ageRating = meta.ageRating, status = meta.status, imdbRating = meta.imdbRating
            ) else item
            display(enriched)
            if (showProviders && item.mdbListRatings == null) {
                val result = providers.getRatingsForMeta(meta ?: item.toMdbMeta(), item.id, item.apiType)
                if (result != null) display(enriched.copy(mdbListRatings = result.ratings))
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Offline or missing metadata: leave the card's original preview visible.
        }
    }
}
