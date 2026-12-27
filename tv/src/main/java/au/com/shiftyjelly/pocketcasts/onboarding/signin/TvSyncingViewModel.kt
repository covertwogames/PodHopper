package au.com.shiftyjelly.pocketcasts.onboarding.signin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import au.com.shiftyjelly.pocketcasts.repositories.podcast.PodcastManager
import au.com.shiftyjelly.pocketcasts.repositories.podhopper.PodHopperPositionSync
import au.com.shiftyjelly.pocketcasts.repositories.podhopper.PodHopperSubscriptionSync
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber

/**
 * PodHopper: the short wait right after signing in on a TV, while the account's podcasts, queue
 * and listening positions arrive.
 *
 * Followed podcasts are fetched one feed at a time, so a large library takes a while. The wait is
 * capped: when the cap is reached the app moves on to Home and the rest keeps arriving in the
 * background, appearing on screen as it lands.
 */
@HiltViewModel
class TvSyncingViewModel @Inject constructor(
    private val podcastManager: PodcastManager,
    private val subscriptionSync: PodHopperSubscriptionSync,
    private val positionSync: PodHopperPositionSync,
) : ViewModel() {

    private val _uiState = MutableStateFlow(TvSyncingUiState())
    val uiState: StateFlow<TvSyncingUiState> = _uiState.asStateFlow()

    init {
        observePodcasts()
        startSync()
    }

    private fun observePodcasts() {
        viewModelScope.launch {
            podcastManager.findSubscribedFlow()
                .collect { podcasts ->
                    _uiState.update { state ->
                        state.copy(podcastUuids = podcasts.map { it.uuid })
                    }
                }
        }
    }

    private fun startSync() {
        viewModelScope.launch {
            val minimumDisplayTime = launch { delay(MIN_DISPLAY_TIME_MS) }
            try {
                // Signing in already started this. Asking again is ignored while it is running,
                // and makes sure one is running by the time the wait below begins.
                subscriptionSync.pullSubscriptions()
                withTimeoutOrNull(MAX_SUBSCRIPTION_WAIT_MS) {
                    while (subscriptionSync.isSyncing()) {
                        delay(SYNC_POLL_INTERVAL_MS)
                    }
                }
                // Where each episode was left on other devices, what was finished, and the queue.
                // Off the main thread: this makes network calls and waits for their answers.
                withTimeoutOrNull(MAX_POSITION_WAIT_MS) {
                    withContext(Dispatchers.IO) { positionSync.fullSyncBlocking(force = true) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "PodHopper TV: first sync after sign-in failed")
            }
            minimumDisplayTime.join()
            _uiState.update { it.copy(syncComplete = true) }
        }
    }

    private companion object {
        const val MIN_DISPLAY_TIME_MS = 3_000L
        const val SYNC_POLL_INTERVAL_MS = 300L
        const val MAX_SUBSCRIPTION_WAIT_MS = 45_000L
        const val MAX_POSITION_WAIT_MS = 20_000L
    }
}

data class TvSyncingUiState(
    val podcastUuids: List<String> = emptyList(),
    val syncComplete: Boolean = false,
)
