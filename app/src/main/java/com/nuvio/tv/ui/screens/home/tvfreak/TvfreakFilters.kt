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
            Button(
                onClick = { step(1) },
                colors = ButtonDefaults.colors(
                    containerColor = NuvioTheme.colors.BackgroundCard,
                    contentColor = NuvioTheme.colors.TextPrimary,
                    focusedContainerColor = NuvioTheme.colors.Secondary,
                    focusedContentColor = NuvioTheme.colors.OnSecondary
                ),
                modifier = Modifier.fillMaxWidth()
                    .then(if (picker == Picker.GENRE) Modifier.focusRequester(first) else Modifier)
                    .onPreviewKeyEvent {
                        if (it.type != KeyEventType.KeyDown) false
                        else when (it.key) {
                            Key.DirectionLeft -> { step(-1); true }
                            Key.DirectionRight -> { step(1); true }
                            else -> false
                        }
                    }
            ) {
                Text(labels.first(), modifier = Modifier.weight(1f), maxLines = 1)
                Text("‹   ${labels[index + 1]}   ›", maxLines = 1)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { applyFilters(draft) }) { Text(stringResource(R.string.tvfreak_apply)) }
            Button(onClick = { draft = emptyMap() }) { Text(stringResource(R.string.tvfreak_reset)) }
        }
        LaunchedEffect(Unit) { first.requestFocus() }
    }
}
