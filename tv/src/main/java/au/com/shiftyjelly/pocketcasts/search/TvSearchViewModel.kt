package au.com.shiftyjelly.pocketcasts.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import au.com.shiftyjelly.pocketcasts.component.TvPodcastArtwork
import au.com.shiftyjelly.pocketcasts.models.to.ImprovedSearchResultItem
import au.com.shiftyjelly.pocketcasts.repositories.podcast.PodcastManager
import au.com.shiftyjelly.pocketcasts.repositories.search.ImprovedSearchManager
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * PodHopper: podcast search on TV. The words are looked up in Apple's podcast directory, the
 * same search the phone runs, and each result carries the address of the podcast's own feed.
 * The search runs when the on-screen keyboard is closed, not on every letter.
 */
@HiltViewModel
class TvSearchViewModel @Inject constructor(
    private val searchManager: ImprovedSearchManager,
    private val podcastManager: PodcastManager,
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _uiState = MutableStateFlow<TvSearchUiState>(TvSearchUiState.Idle)
    val uiState: StateFlow<TvSearchUiState> = _uiState.asStateFlow()

    /** The id of a podcast that is ready to be opened, after a result was pressed. */
    private val _openPodcast = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val openPodcast: SharedFlow<String> = _openPodcast.asSharedFlow()

    private val _openPodcastFailures = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val openPodcastFailures: SharedFlow<Unit> = _openPodcastFailures.asSharedFlow()

    private var searchJob: Job? = null
    private var lastSearchedTerm: String? = null

    fun onQueryChange(query: String) {
        _query.value = query
        if (query.isBlank()) {
            searchJob?.cancel()
            lastSearchedTerm = null
            _uiState.value = TvSearchUiState.Idle
        }
    }

    /** Runs the search for the words typed so far. Called when typing ends. */
    fun search() {
        val term = _query.value.trim()
        if (term.isEmpty() || term == lastSearchedTerm) {
            return
        }
        runSearch(term)
    }

    fun retry() {
        val term = _query.value.trim()
        if (term.isNotEmpty()) {
            runSearch(term)
        }
    }

    private fun runSearch(term: String) {
        lastSearchedTerm = term
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _uiState.value = TvSearchUiState.Loading
            _uiState.value = try {
                val followed = podcastManager.findSubscribedUuids().toSet()
                val results = searchManager.combinedSearch(term)
                    .filterIsInstance<ImprovedSearchResultItem.PodcastItem>()
                    .distinctBy { it.uuid }
                    .map { item ->
                        TvSearchPodcast(
                            uuid = item.uuid,
                            title = item.title,
                            author = item.author,
                            feedUrl = item.feedUrl,
                            imageUrl = item.imageUrl,
                            isFollowed = item.uuid in followed,
                        )
                    }
                if (results.isEmpty()) TvSearchUiState.NoResults else TvSearchUiState.Results(results)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                Timber.e(exception, "PodHopper TV search failed")
                lastSearchedTerm = null
                TvSearchUiState.Error
            }
        }
    }

    /**
     * A result was pressed. A followed podcast is already stored, so it opens straight away. Any
     * other result is stored as not followed from the result's own title and picture so its page
     * can open at once, and its episodes are loaded in the background. This is what the phone
     * does when a search result is tapped.
     */
    fun openPodcast(podcast: TvSearchPodcast) {
        val feedUrl = podcast.feedUrl?.takeIf { it.isNotBlank() }
        if (podcast.isFollowed || feedUrl == null) {
            _openPodcast.tryEmit(podcast.uuid)
            return
        }
        viewModelScope.launch {
            try {
                val uuid = podcastManager.addFeedUrlStub(feedUrl, podcast.title, podcast.author, podcast.imageUrl)
                _openPodcast.tryEmit(uuid)
                podcastManager.fillFeedUrlEpisodes(feedUrl)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                Timber.e(exception, "Failed to open a search result on TV")
                _openPodcastFailures.tryEmit(Unit)
            }
        }
    }
}

/** One podcast in the search results. */
data class TvSearchPodcast(
    val uuid: String,
    val title: String,
    val author: String,
    val feedUrl: String?,
    val imageUrl: String?,
    val isFollowed: Boolean,
) {
    /** A followed podcast shows the artwork stored from its feed. Any other shows the result's own picture. */
    val artworkUrl: String = imageUrl?.takeIf { !isFollowed && it.isNotBlank() } ?: TvPodcastArtwork.url(uuid)
}

sealed interface TvSearchUiState {
    /** Nothing has been searched for yet. */
    data object Idle : TvSearchUiState

    data object Loading : TvSearchUiState

    data object NoResults : TvSearchUiState

    data object Error : TvSearchUiState

    data class Results(val podcasts: List<TvSearchPodcast>) : TvSearchUiState
}
