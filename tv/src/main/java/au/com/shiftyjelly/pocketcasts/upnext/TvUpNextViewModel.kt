package au.com.shiftyjelly.pocketcasts.upnext

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import au.com.shiftyjelly.pocketcasts.analytics.SourceView
import au.com.shiftyjelly.pocketcasts.models.entity.BaseEpisode
import au.com.shiftyjelly.pocketcasts.repositories.playback.PlaybackManager
import au.com.shiftyjelly.pocketcasts.repositories.playback.UpNextQueue
import au.com.shiftyjelly.pocketcasts.repositories.podhopper.PodHopperPositionSync
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.rx2.asFlow
import timber.log.Timber

@HiltViewModel
class TvUpNextViewModel @Inject constructor(
    private val positionSync: PodHopperPositionSync,
    private val upNextQueue: UpNextQueue,
    private val playbackManager: PlaybackManager,
) : ViewModel() {

    val uiState: StateFlow<TvUpNextUiState> = upNextQueue.changesObservable.asFlow()
        .map { state ->
            val episodes = when (state) {
                is UpNextQueue.State.Empty -> emptyList()
                is UpNextQueue.State.Loaded -> state.queue
            }
            if (episodes.isEmpty()) {
                TvUpNextUiState.Empty
            } else {
                TvUpNextUiState.Loaded(episodes)
            }
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(stopTimeout = 300.milliseconds, replayExpiration = Duration.ZERO),
            TvUpNextUiState.Loading,
        )

    /** Catches up with the account's queue, and where each episode was left, when the tab opens. */
    fun onShown() {
        positionSync.pullLatestPositions()
    }

    fun play(episode: BaseEpisode) {
        viewModelScope.launch {
            try {
                playbackManager.playNowSuspend(episode = episode, sourceView = SourceView.UP_NEXT)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                Timber.e(exception, "Failed to play episode from TV up next")
            }
        }
    }
}

sealed interface TvUpNextUiState {
    data object Loading : TvUpNextUiState

    data object Empty : TvUpNextUiState

    data class Loaded(
        val episodes: List<BaseEpisode>,
    ) : TvUpNextUiState
}
