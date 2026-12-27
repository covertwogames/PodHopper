package au.com.shiftyjelly.pocketcasts.podcasts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import au.com.shiftyjelly.pocketcasts.analytics.SourceView
import au.com.shiftyjelly.pocketcasts.models.entity.Podcast
import au.com.shiftyjelly.pocketcasts.models.entity.PodcastEpisode
import au.com.shiftyjelly.pocketcasts.models.type.EpisodesSortType
import au.com.shiftyjelly.pocketcasts.preferences.TvPreferences
import au.com.shiftyjelly.pocketcasts.repositories.di.DefaultDispatcher
import au.com.shiftyjelly.pocketcasts.repositories.di.IoDispatcher
import au.com.shiftyjelly.pocketcasts.repositories.podcast.EpisodeManager
import au.com.shiftyjelly.pocketcasts.repositories.podcast.PodcastManager
import au.com.shiftyjelly.pocketcasts.utils.log.LogBuffer
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel(assistedFactory = TvPodcastDetailsViewModel.Factory::class)
class TvPodcastDetailsViewModel @AssistedInject constructor(
    @Assisted private val podcastUuid: String,
    private val podcastManager: PodcastManager,
    private val episodeManager: EpisodeManager,
    private val preferences: TvPreferences,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : ViewModel() {

    private val isShowingArchivedFlow = MutableStateFlow(preferences.isPodcastShowingArchived(podcastUuid))

    // A podcast opened from the chart or from search is stored first and its episodes are fetched
    // from its feed right after, so the list is empty for a moment. This is true for that moment.
    private val isWaitingForEpisodesFlow = flow {
        emit(true)
        delay(EPISODES_WAIT)
        emit(false)
    }

    val uiState: StateFlow<TvPodcastDetailsUiState> = flow {
        // Every podcast that can be opened on TV is already stored on it: a followed podcast, or
        // one stored as not followed when its chart or search tile was pressed.
        val podcast = try {
            podcastManager.findPodcastByUuid(podcastUuid)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LogBuffer.e(LogBuffer.TAG_BACKGROUND_TASKS, e, "Could not load TV podcast details for $podcastUuid")
            null
        }
        if (podcast == null) {
            emit(TvPodcastDetailsUiState.NotFound)
        } else {
            val podcastFlow = podcastManager.podcastByUuidFlow(podcastUuid).filterNotNull()
            val episodesFlow = podcastFlow
                .distinctUntilChangedBy { it.episodesSortType }
                .flatMapLatest { episodeManager.findEpisodesByPodcastOrderedFlow(it) }
            emitAll(
                combine(podcastFlow, episodesFlow, isShowingArchivedFlow, isWaitingForEpisodesFlow) { loadedPodcast, episodes, isShowingArchived, isWaitingForEpisodes ->
                    TvPodcastDetailsUiState.Loaded(
                        podcast = loadedPodcast,
                        episodes = if (isShowingArchived) episodes else episodes.filterNot(PodcastEpisode::isArchived),
                        archivedEpisodeCount = episodes.count(PodcastEpisode::isArchived),
                        isShowingArchived = isShowingArchived,
                        isLoadingEpisodes = isWaitingForEpisodes && episodes.isEmpty(),
                    )
                },
            )
        }
    }.flowOn(defaultDispatcher)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(stopTimeout = 300.milliseconds, replayExpiration = Duration.ZERO),
            TvPodcastDetailsUiState.Loading,
        )

    fun toggleSubscribe() {
        val podcast = (uiState.value as? TvPodcastDetailsUiState.Loaded)?.podcast ?: return
        if (podcast.isSubscribed) {
            viewModelScope.launch(ioDispatcher) {
                podcastManager.unsubscribe(podcastUuid, SourceView.PODCAST_SCREEN)
            }
        } else {
            podcastManager.subscribeToPodcast(podcastUuid, sync = true)
        }
    }

    fun changeSortType(sortType: EpisodesSortType) {
        viewModelScope.launch(ioDispatcher) {
            podcastManager.updateEpisodesSortTypeBlocking(Podcast(uuid = podcastUuid), sortType)
        }
    }

    fun toggleArchiveFilter() {
        val isShowingArchived = !isShowingArchivedFlow.value
        preferences.setPodcastShowingArchived(podcastUuid, isShowingArchived)
        isShowingArchivedFlow.value = isShowingArchived
    }

    @AssistedFactory
    interface Factory {
        fun create(podcastUuid: String): TvPodcastDetailsViewModel
    }

    private companion object {
        val EPISODES_WAIT = 20.seconds
    }
}

sealed interface TvPodcastDetailsUiState {
    data object Loading : TvPodcastDetailsUiState

    data object NotFound : TvPodcastDetailsUiState

    data class Loaded(
        val podcast: Podcast,
        val episodes: List<PodcastEpisode>,
        val archivedEpisodeCount: Int,
        val isShowingArchived: Boolean,
        /** No episodes yet because they are still being fetched from the podcast's feed. */
        val isLoadingEpisodes: Boolean = false,
    ) : TvPodcastDetailsUiState
}
