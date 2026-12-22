package com.nuvio.tv.ui.screens.home.tvfreak

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.nuvio.tv.BuildConfig
import com.nuvio.tv.updater.UpdateUiState
import com.nuvio.tv.updater.UpdateViewModel
import kotlinx.coroutines.delay

internal const val UPDATE_RECHECK_MS = 15 * 60_000L
internal const val RESUME_COOLDOWN_MS = 60_000L

internal fun canCheckRelease(state: UpdateUiState, elapsedMs: Long): Boolean =
    elapsedMs >= RESUME_COOLDOWN_MS && state.updateBannerEnabled &&
        !state.isChecking && !state.isDownloading && !state.showBanner &&
        !state.showUnknownSourcesDialog && state.feedbackMessage == null

// The ViewModel checks on cold start. A TV can keep the same Activity for days.
@Composable
internal fun TvfreakUpdateChecks(viewModel: UpdateViewModel, playing: Boolean) {
    if (BuildConfig.IS_DEBUG_BUILD) return
    val owner = LocalLifecycleOwner.current
    val checked = androidx.compose.runtime.remember(viewModel) {
        androidx.compose.runtime.mutableLongStateOf(SystemClock.elapsedRealtime())
    }
    LaunchedEffect(owner, viewModel, playing) {
        if (playing) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                val now = SystemClock.elapsedRealtime()
                if (canCheckRelease(viewModel.uiState.value, now - checked.longValue)) {
                    checked.longValue = now
                    viewModel.checkForUpdates(force = false, showNoUpdateFeedback = false)
                }
                delay(UPDATE_RECHECK_MS)
            }
        }
    }
}
