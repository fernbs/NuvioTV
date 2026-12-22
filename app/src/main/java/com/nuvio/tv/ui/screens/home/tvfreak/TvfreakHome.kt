package com.nuvio.tv.ui.screens.home.tvfreak

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import com.nuvio.tv.ui.screens.home.HomeEvent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.nuvio.tv.LocalContentFocusRequester
import com.nuvio.tv.R
import com.nuvio.tv.ui.screens.home.HomeScreenFocusState
import com.nuvio.tv.ui.screens.home.HomeViewModel
import com.nuvio.tv.ui.screens.home.ModernHomePresentationState
import com.nuvio.tv.ui.screens.home.buildCarouselRowLookups
import com.nuvio.tv.ui.theme.NuvioTheme
import com.nuvio.tv.ui.util.asStable
import kotlinx.coroutines.delay

internal val tvfreakHeaderHeight = 58.dp

@Composable
internal fun TvfreakHome(
    viewModel: HomeViewModel,
    source: ModernHomePresentationState,
    saved: HomeScreenFocusState,
    content: @Composable (ModernHomePresentationState, HomeScreenFocusState, FocusRequester, @Composable () -> Unit) -> Unit
) {
    val watching = stringResource(R.string.continue_watching)
    val watchlist = stringResource(R.string.library_watchlist)
    val pickSeries = stringResource(R.string.tvfreak_picks_series)
    val pickMovies = stringResource(R.string.tvfreak_picks_movies)
    val groups = remember(source.rows, watching, watchlist, pickSeries, pickMovies) {
        tvfreakHomeGroups(source.rows, watching, watchlist, pickSeries, pickMovies)
    }
    val sections = remember(groups.keys) { TvfreakSection.entries.filter { it in groups } }
    var selected by rememberSaveable { mutableStateOf<TvfreakSection?>(null) }
    val section = selected?.takeIf { it in groups } ?: sections.firstOrNull()
    val shown = remember(groups, section) {
        val rows = section?.let { groups[it] }.orEmpty()
        ModernHomePresentationState(rows.asStable(), buildCarouselRowLookups(rows))
    }
    val owner = LocalLifecycleOwner.current
    val picks = remember(source.rows) {
        source.rows.filter { it.tvfreakSection() == TvfreakSection.PICKS }.mapNotNull { it.catalogId }.toSet()
    }
    LaunchedEffect(viewModel, owner, picks) {
        if (picks.isEmpty()) return@LaunchedEffect
        viewModel.refreshTvfreakPicks(picks, refresh = false)
        val interval = 5 * 60_000L
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val elapsed = android.os.SystemClock.elapsedRealtime() - viewModel.lastHomeCatalogRefreshAtMs
            delay((interval - elapsed).coerceIn(0L, interval))
            while (true) {
                viewModel.refreshTvfreakPicks(picks, refresh = true)
                delay(interval)
            }
        }
    }
    val profileId by viewModel.profileManager.activeProfileId.collectAsState()
    var filters by remember(profileId) { mutableStateOf(viewModel.readTvfreakFilters(profileId)) }
    var editing by remember(profileId) { mutableStateOf(false) }
    val tabsFocus = remember { FocusRequester() }
    val rowsFocus = LocalContentFocusRequester.current
    key(section) {
        val initialFocus = remember {
            if (saved.focusedRowKey?.let { it in shown.lookups.rowByKey.map } == true) saved else HomeScreenFocusState()
        }
        content(shown, initialFocus, tabsFocus) {
            TvfreakTabs(sections, section, tabsFocus, filters.isNotEmpty(),
                if (picks.isNotEmpty() || filters.isNotEmpty()) ({ editing = true }) else null
            ) { target ->
                if (section == target) rowsFocus.requestFocus() else selected = target
            }
        }
    }
    if (editing) TvfreakFilterDialog(filters, { editing = false }) { changed ->
        editing = false
        if (filters != changed) {
            val prefs = viewModel.pickPreferences(profileId).edit().clear()
            changed.forEach { (key, value) -> prefs.putString(key, value) }
            prefs.apply()
            filters = changed
            selected = TvfreakSection.NOW
            // Start a new native load generation so stale replies cannot undo the filters.
            viewModel.onEvent(HomeEvent.OnRetry)
        }
    }
}

private fun TvfreakSection.label() = when (this) {
    TvfreakSection.NOW -> R.string.nav_home
    TvfreakSection.SAVED -> R.string.library_watchlist
    TvfreakSection.PICKS -> R.string.tvfreak_picks
    TvfreakSection.NEXT -> R.string.tvfreak_next
    TvfreakSection.LISTS -> R.string.tvfreak_lists
    TvfreakSection.EXPLORE -> R.string.tvfreak_explore
}

private fun TvfreakSection.symbol() = when (this) {
    TvfreakSection.NOW -> Icons.Default.Home
    TvfreakSection.SAVED -> Icons.Default.BookmarkBorder
    TvfreakSection.PICKS -> Icons.Default.AutoAwesome
    TvfreakSection.NEXT -> Icons.Default.CalendarToday
    TvfreakSection.LISTS -> Icons.Default.CollectionsBookmark
    TvfreakSection.EXPLORE -> Icons.Default.Explore
}

@Composable
private fun TvfreakTabs(
    sections: List<TvfreakSection>,
    active: TvfreakSection?,
    requester: FocusRequester,
    filtered: Boolean,
    edit: (() -> Unit)?,
    choose: (TvfreakSection) -> Unit
) {
    val accent = NuvioTheme.colors.Secondary
    val gradient = Brush.horizontalGradient(listOf(accent, NuvioTheme.colors.SecondaryVariant))
    Row(
        Modifier.fillMaxWidth().height(tvfreakHeaderHeight)
            .padding(start = 52.dp, end = 26.dp).horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        TvfreakWordmark(Modifier.width(112.dp).height(31.dp))
        Spacer(Modifier.width(6.dp))
        for (tab in sections) key(tab) {
            var focused by remember { mutableStateOf(false) }
            val current = tab == active
            val ink = when {
                focused -> NuvioTheme.colors.OnSecondary
                current -> accent
                else -> NuvioTheme.colors.TextSecondary
            }
            Box(
                Modifier.then(if (current) Modifier.focusRequester(requester) else Modifier)
                    .onFocusChanged { focused = it.isFocused }
                    .onPreviewKeyEvent {
                        if (it.type == KeyEventType.KeyDown && it.key == Key.DirectionDown) {
                            choose(tab)
                            true
                        } else false
                    }
                    .background(if (focused) accent else Color.Transparent, RoundedCornerShape(10.dp))
                    .clickable { choose(tab) }.height(36.dp).padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(tab.symbol(), null, Modifier.size(15.dp), tint = ink)
                    Text(stringResource(tab.label()), color = ink, fontWeight = FontWeight.Bold,
                        fontSize = 13.sp, maxLines = 1)
                }
                if (current && !focused) {
                    Spacer(Modifier.align(Alignment.BottomCenter).width(38.dp).height(3.dp)
                        .background(gradient, RoundedCornerShape(2.dp)))
                }
            }
        }
        if (edit != null) {
            var focused by remember { mutableStateOf(false) }
            Icon(Icons.Default.Tune, stringResource(R.string.tvfreak_filters),
                Modifier.size(36.dp).onFocusChanged { focused = it.isFocused }
                    .background(if (focused) accent else accent.copy(alpha = if (filtered) .25f else .08f),
                        RoundedCornerShape(10.dp))
                    .clickable(onClick = edit).padding(8.dp),
                tint = if (focused) NuvioTheme.colors.OnSecondary else if (filtered) accent else NuvioTheme.colors.TextPrimary)
        }
    }
}
