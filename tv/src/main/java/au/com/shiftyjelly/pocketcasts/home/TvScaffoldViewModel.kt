package au.com.shiftyjelly.pocketcasts.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import au.com.shiftyjelly.pocketcasts.TvLaunchRequests
import au.com.shiftyjelly.pocketcasts.auth.TvSignOutManager
import au.com.shiftyjelly.pocketcasts.preferences.Settings
import au.com.shiftyjelly.pocketcasts.repositories.playback.UpNextQueue
import au.com.shiftyjelly.pocketcasts.repositories.podhopper.PodHopperSubscriptionSync
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.rx2.asFlow

@HiltViewModel
class TvScaffoldViewModel @Inject constructor(
    private val signOutManager: TvSignOutManager,
    private val subscriptionSync: PodHopperSubscriptionSync,
    private val settings: Settings,
    launchRequests: TvLaunchRequests,
    upNextQueue: UpNextQueue,
) : ViewModel() {
    val openNowPlayingRequests = launchRequests.openNowPlaying

    private val selectedTab = MutableStateFlow<TvTab>(TvTab.Home)

    private val hasCurrentEpisode = upNextQueue.changesObservable.asFlow()
        .map { state -> state is UpNextQueue.State.Loaded }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val uiState: StateFlow<TvScaffoldUiState> = combine(
        selectedTab,
        hasCurrentEpisode,
        settings.podhopperEmail.flow,
        settings.artworkConfiguration.flow,
    ) { tab, hasEpisode, email, artworkConfiguration ->
        TvScaffoldUiState(
            tabs = TvTab.tabs(showNowPlaying = hasEpisode || tab == TvTab.NowPlaying),
            selectedTab = tab,
            profile = TvProfileState(email = email.takeIf(String::isNotBlank)),
            useEpisodeArtwork = artworkConfiguration.useEpisodeArtwork,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TvScaffoldUiState(
            profile = TvProfileState(email = settings.podhopperEmail.value.takeIf(String::isNotBlank)),
            useEpisodeArtwork = settings.artworkConfiguration.value.useEpisodeArtwork,
        ),
    )

    init {
        viewModelScope.launch { leaveNowPlayingWhenEpisodeCleared() }
        // Keep checking for podcasts followed or unfollowed on other devices while the app is in
        // front. Coming back to the app starts this too; this covers the first time, right after
        // signing in. Asking again while it is already running is ignored.
        subscriptionSync.startPeriodicSync()
    }

    fun selectTab(tab: TvTab) {
        selectedTab.value = tab
    }

    fun openNowPlaying() {
        selectedTab.value = TvTab.NowPlaying
    }

    /**
     * Signs this TV out. The app then shows the sign-in code again, and the library stored on
     * this TV is cleared in the background.
     */
    fun signOut() {
        signOutManager.signOut()
    }

    @OptIn(FlowPreview::class)
    private suspend fun leaveNowPlayingWhenEpisodeCleared() {
        hasCurrentEpisode
            .drop(1)
            .debounce(NOW_PLAYING_EMPTY_DEBOUNCE_MS)
            .collect { hasEpisode ->
                if (!hasEpisode && selectedTab.value == TvTab.NowPlaying) {
                    selectedTab.value = TvTab.Home
                }
            }
    }

}

private const val NOW_PLAYING_EMPTY_DEBOUNCE_MS = 500L

data class TvScaffoldUiState(
    val tabs: List<TvTab> = TvTab.entries,
    val selectedTab: TvTab = TvTab.Home,
    val profile: TvProfileState = TvProfileState(email = null),
    val useEpisodeArtwork: Boolean = false,
) {
    val selectedTabIndex: Int get() = tabs.indexOf(selectedTab).coerceAtLeast(0)
}

/** The account this TV is signed in to. The TV app is only open while signed in. */
data class TvProfileState(val email: String?)
