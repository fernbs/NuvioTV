package com.nuvio.tv.ui.screens.home.tvfreak

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.*
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import com.nuvio.tv.ui.screens.home.HeroCarouselRow
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.ui.components.NuvioDialog
import com.nuvio.tv.ui.screens.home.HomeViewModel
import com.nuvio.tv.ui.theme.NuvioTheme

private enum class Picker(val param: String, val values: List<String>, val labels: Int) {
    GENRE("mix", listOf("", "scifi", "comedy", "adventure", "thriller", "warm"), R.array.tvfreak_genres),
    ERA("era", listOf("", "recent", "2010s", "classic"), R.array.tvfreak_eras),
    FORMAT("animation", listOf("", "hide", "only"), R.array.tvfreak_formats),
    HORROR("horror", listOf("", "allow"), R.array.tvfreak_horror)
}

internal fun HomeViewModel.pickPreferences(profileId: Int) =
    appContext.getSharedPreferences("tvfreak_discovery_$profileId", Context.MODE_PRIVATE)

internal fun HomeViewModel.readTvfreakFilters(profileId: Int): Map<String, String> {
    val preferences = pickPreferences(profileId)
    return buildMap {
        for (picker in Picker.entries) {
            val value = preferences.getString(picker.param, "").orEmpty()
            if (value.isNotEmpty() && value in picker.values) put(picker.param, value)
        }
    }
}

internal fun HomeViewModel.tvfreakParams(provider: String, catalog: String): Map<String, String> =
    if (provider == TVFREAK_ADDON && catalog in discovery) readTvfreakFilters(profileManager.activeProfileId.value)
    else emptyMap()

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun TvfreakFilterDialog(
    filters: Map<String, String>, dismiss: () -> Unit, applyFilters: (Map<String, String>) -> Unit
) {
    var draft by remember { mutableStateOf(filters) }
    val first = remember { FocusRequester() }
    NuvioDialog(
        title = stringResource(R.string.tvfreak_filters), onDismiss = dismiss,
        contentSpacing = 10.dp, width = 460.dp
    ) {
        for (picker in Picker.entries) key(picker) {
            val labels = stringArrayResource(picker.labels)
            val index = picker.values.indexOf(draft[picker.param].orEmpty()).coerceAtLeast(0)
            fun step(direction: Int) {
                val value = picker.values[(index + picker.values.size + direction) % picker.values.size]
                draft = if (value.isEmpty()) draft - picker.param else draft + (picker.param to value)
            }
            FilterChoice(labels.first(), labels[index + 1], if (picker == Picker.GENRE) first else null, ::step)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { applyFilters(draft) }) { Text(stringResource(R.string.tvfreak_apply)) }
            Button(onClick = { draft = emptyMap() }) { Text(stringResource(R.string.tvfreak_reset)) }
        }
        LaunchedEffect(Unit) { first.requestFocus() }
    }
}

@Composable
internal fun rememberListFilter(profile: Int) = rememberSaveable(
    profile, stateSaver = listSaver<ListFilter, String>(
        save = { listOf(it.catalog.orEmpty(), it.type.name, it.era.name, it.order.name) },
        restore = {
            ListFilter(it[0].ifEmpty { null }, ListType.valueOf(it[1]), ListEra.valueOf(it[2]), ListOrder.valueOf(it[3]))
        }
    )
) { mutableStateOf(ListFilter()) }

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun FilterChoice(label: String, value: String, first: FocusRequester? = null, step: (Int) -> Unit) {
    Button(
        onClick = { step(1) },
        colors = ButtonDefaults.colors(
            containerColor = NuvioTheme.colors.BackgroundCard,
            contentColor = NuvioTheme.colors.TextPrimary,
            focusedContainerColor = NuvioTheme.colors.Secondary,
            focusedContentColor = NuvioTheme.colors.OnSecondary
        ),
        modifier = Modifier.fillMaxWidth()
            .then(if (first != null) Modifier.focusRequester(first) else Modifier)
            .onPreviewKeyEvent {
                if (it.type != KeyEventType.KeyDown) false
                else when (it.key) {
                    Key.DirectionLeft -> { step(-1); true }
                    Key.DirectionRight -> { step(1); true }
                    else -> false
                }
            }
    ) {
        Text(label, maxLines = 1)
        Spacer(Modifier.weight(1f))
        Text("‹   ", maxLines = 1)
        Text(value, Modifier.widthIn(max = 242.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("   ›", maxLines = 1)
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun TvfreakListDialog(
    initial: ListFilter, home: Boolean, lists: List<HeroCarouselRow>,
    dismiss: () -> Unit, apply: (ListFilter) -> Unit
) {
    var draft by remember { mutableStateOf(initial) }
    val first = remember { FocusRequester() }
    val names = listOf(stringResource(if (home) R.string.library_watchlist else R.string.tvfreak_all_lists)) +
        lists.map { it.title }
    val index = lists.indexOfFirst { it.catalogId == draft.catalog } + 1
    val types = stringArrayResource(R.array.tvfreak_list_types)
    val eras = stringArrayResource(R.array.tvfreak_eras)
    val orders = stringArrayResource(R.array.tvfreak_list_order)
    NuvioDialog(
        title = stringResource(R.string.tvfreak_list_filters), onDismiss = dismiss,
        contentSpacing = 10.dp, width = 460.dp
    ) {
        if (lists.isNotEmpty()) {
            FilterChoice(stringResource(R.string.tvfreak_list), names[index], first) { step ->
                val next = (index + step + names.size) % names.size
                draft = draft.copy(catalog = lists.getOrNull(next - 1)?.catalogId, type = ListType.ALL)
            }
        }
        if (index == 0) {
            FilterChoice(types.first(), types[draft.type.ordinal + 1], if (lists.isEmpty()) first else null) { step ->
                val values = ListType.entries
                draft = draft.copy(type = values[(draft.type.ordinal + step + values.size) % values.size])
            }
        }
        // Avoid downloading every archive in the account to sort "All lists".
        if (home || index > 0) {
            FilterChoice(eras.first(), eras[draft.era.ordinal + 1]) { step ->
                val values = ListEra.entries
                draft = draft.copy(era = values[(draft.era.ordinal + step + values.size) % values.size])
            }
            FilterChoice(orders.first(), orders[draft.order.ordinal + 1]) { step ->
                val values = ListOrder.entries
                draft = draft.copy(order = values[(draft.order.ordinal + step + values.size) % values.size])
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = {
                apply(when {
                    index > 0 -> draft
                    home -> draft.copy(catalog = null)
                    else -> ListFilter(type = draft.type)
                })
            }) { Text(stringResource(R.string.tvfreak_apply)) }
            Button(onClick = { draft = ListFilter() }) { Text(stringResource(R.string.tvfreak_reset)) }
        }
        LaunchedEffect(Unit) { first.requestFocus() }
    }
}
