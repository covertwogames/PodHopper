package au.com.shiftyjelly.pocketcasts.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import au.com.shiftyjelly.pocketcasts.analytics.SourceView
import au.com.shiftyjelly.pocketcasts.discover.TvDiscoverEpisode
import au.com.shiftyjelly.pocketcasts.discover.TvDiscoverPodcast
import au.com.shiftyjelly.pocketcasts.discover.TvDiscoverRow
import au.com.shiftyjelly.pocketcasts.discover.TvProgressCardStyle
import au.com.shiftyjelly.pocketcasts.models.db.dao.PodcastDao
import au.com.shiftyjelly.pocketcasts.models.db.dao.UpNextDao
import au.com.shiftyjelly.pocketcasts.models.entity.BaseEpisode
import au.com.shiftyjelly.pocketcasts.models.entity.PodcastEpisode
import au.com.shiftyjelly.pocketcasts.models.type.SmartRules
import au.com.shiftyjelly.pocketcasts.repositories.playback.PlaybackManager
import au.com.shiftyjelly.pocketcasts.repositories.playlist.PlaylistManager
import au.com.shiftyjelly.pocketcasts.repositories.playlist.SmartPlaylistDraft
import au.com.shiftyjelly.pocketcasts.repositories.podcast.EpisodeManager
import au.com.shiftyjelly.pocketcasts.repositories.podcast.PodcastManager
import au.com.shiftyjelly.pocketcasts.repositories.search.ItunesTopListLoader
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.rx2.asFlow
import timber.log.Timber
import au.com.shiftyjelly.pocketcasts.localization.R as LR

/**
 * PodHopper: the TV Home screen.
 *
 * The rows, top to bottom: the episode to keep listening to, the rest of Up Next, new releases
 * from followed podcasts, the followed podcasts themselves, and Apple's top podcasts chart for
 * this country. The first four come from what is stored on this TV and stay current as sync
 * brings things in. The chart is fetched from Apple, the same one the phone and car show.
 */
@HiltViewModel
class TvHomeViewModel @Inject constructor(
    private val topListLoader: ItunesTopListLoader,
    private val playlistManager: PlaylistManager,
    private val podcastDao: PodcastDao,
    private val upNextDao: UpNextDao,
    private val episodeManager: EpisodeManager,
    private val podcastManager: PodcastManager,
    private val playbackManager: PlaybackManager,
    @ApplicationContext private val context: Context,
) : ViewModel() {
    private val _uiState = MutableStateFlow<TvHomeUiState>(TvHomeUiState.Loading)
    val uiState: StateFlow<TvHomeUiState> = _uiState.asStateFlow()

    private val _playStarted = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val playStarted: SharedFlow<Unit> = _playStarted.asSharedFlow()

    private val _playFailures = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val playFailures: SharedFlow<Unit> = _playFailures.asSharedFlow()

    /** The id of a podcast that is ready to be opened, after a chart tile was pressed. */
    private val _openPodcast = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val openPodcast: SharedFlow<String> = _openPodcast.asSharedFlow()

    /** A chart tile was pressed and its podcast could not be found. */
    private val _openPodcastFailures = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val openPodcastFailures: SharedFlow<Unit> = _openPodcastFailures.asSharedFlow()

    private var loadJob: Job? = null

    @Volatile
    private var playbackStartedThisSession = false

    init {
        load()
        observeLocalRowSignals()
    }

    @OptIn(FlowPreview::class)
    private fun observeLocalRowSignals() {
        viewModelScope.launch {
            merge(
                playbackManager.upNextQueue.changesObservable.asFlow().map {},
                playbackManager.playbackStateFlow
                    .onEach { if (it.isPlaying) playbackStartedThisSession = true }
                    .map { it.isPlaying to it.episodeUuid }
                    .distinctUntilChanged()
                    .map {},
                playlistManager.smartEpisodesFlow(NEW_RELEASES_RULES).distinctUntilChanged().map {},
                podcastManager.findSubscribedFlow().map { podcasts -> podcasts.map { it.uuid } }.distinctUntilChanged().map {},
            )
                .debounce(LOCAL_ROWS_DEBOUNCE_MS)
                .collect { refreshLocalRows() }
        }
    }

    private suspend fun refreshLocalRows() {
        if (_uiState.value !is TvHomeUiState.Ready) return
        val localRows = loadLocalRows()
        _uiState.update { current ->
            if (current is TvHomeUiState.Ready) {
                val otherRows = current.rows.filterNot { it.id in LOCAL_ROW_IDS }
                TvHomeUiState.Ready((localRows + otherRows).distinctBy(TvDiscoverRow::id))
            } else {
                current
            }
        }
    }

    fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.value = TvHomeUiState.Loading
            _uiState.value = try {
                TvHomeUiState.Ready(loadRows())
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                Timber.e(exception, "Failed to load the TV Home rows")
                TvHomeUiState.Error
            }
        }
    }

    private suspend fun loadRows(): List<TvDiscoverRow> = coroutineScope {
        val localRowsDeferred = async { loadLocalRows() }
        val chartRowDeferred = async { loadTopChartRow() }
        (localRowsDeferred.await() + chartRowDeferred.await()).distinctBy(TvDiscoverRow::id)
    }

    private suspend fun loadLocalRows(): List<TvDiscoverRow> = coroutineScope {
        val upNextEpisodesDeferred = async {
            upNextDao.getUpNextBaseEpisodes(limit = UP_NEXT_LIMIT + 1)
        }
        val newReleasesDeferred = async {
            playlistManager.smartEpisodesFlow(NEW_RELEASES_RULES)
                .first()
                .take(NEW_RELEASES_LIMIT)
                .map { it.episode }
        }
        val followedDeferred = async {
            podcastManager.findSubscribedSorted().take(YOUR_PODCASTS_LIMIT)
        }
        val upNextEpisodes = upNextEpisodesDeferred.await()
        val newReleases = newReleasesDeferred.await()
        val followed = followedDeferred.await()
        val podcastTitles = findPodcastTitles(upNextEpisodes.filterIsInstance<PodcastEpisode>() + newReleases)

        buildList {
            if (!playbackStartedThisSession) {
                upNextEpisodes.firstOrNull()?.let { current ->
                    add(
                        TvDiscoverRow.Episodes(
                            id = KEEP_LISTENING_ROW_ID,
                            title = context.getString(LR.string.podhopper_tv_home_keep_listening),
                            episodes = listOf(current.toTvDiscoverEpisode(podcastTitles)),
                            progressCardStyle = TvProgressCardStyle.Resume,
                        ),
                    )
                }
            }
            val queue = upNextEpisodes.drop(1)
            if (queue.size >= UP_NEXT_ROW_MIN) {
                add(
                    TvDiscoverRow.Episodes(
                        id = UP_NEXT_ROW_ID,
                        title = context.getString(LR.string.up_next),
                        episodes = queue.map { it.toTvDiscoverEpisode(podcastTitles) },
                        progressCardStyle = TvProgressCardStyle.Queue,
                    ),
                )
            }
            if (newReleases.isNotEmpty()) {
                add(
                    TvDiscoverRow.Episodes(
                        id = NEW_RELEASES_ROW_ID,
                        title = context.getString(LR.string.filters_title_new_releases),
                        episodes = newReleases.map { it.toTvDiscoverEpisode(podcastTitles) },
                    ),
                )
            }
            if (followed.isNotEmpty()) {
                add(
                    TvDiscoverRow.Podcasts(
                        id = YOUR_PODCASTS_ROW_ID,
                        title = context.getString(LR.string.podhopper_tv_home_your_podcasts),
                        podcasts = followed.map { podcast ->
                            TvDiscoverPodcast(uuid = podcast.uuid, title = podcast.title, author = podcast.author)
                        },
                    ),
                )
            }
        }
    }

    /** Apple's chart for this TV's country. A chart that cannot be fetched becomes a retry row. */
    private suspend fun loadTopChartRow(): TvDiscoverRow {
        val title = context.getString(LR.string.podhopper_tv_home_top_podcasts)
        val chart = topListLoader.loadTopList(deviceCountry(), TOP_CHART_LIMIT)
        return if (chart.isEmpty()) {
            TvDiscoverRow.Failed(id = TOP_CHART_ROW_ID, title = title)
        } else {
            TvDiscoverRow.Podcasts(
                id = TOP_CHART_ROW_ID,
                title = title,
                podcasts = chart.map { entry ->
                    TvDiscoverPodcast(
                        uuid = CHART_KEY_PREFIX + entry.itunesId,
                        title = entry.title,
                        author = entry.author,
                        imageUrl = entry.imageUrl,
                        lookupUrl = entry.lookupUrl,
                    )
                },
            )
        }
    }

    fun retryRow(row: TvDiscoverRow) {
        if (row.id != TOP_CHART_ROW_ID) return
        viewModelScope.launch {
            val reloaded = loadTopChartRow()
            _uiState.update { current ->
                if (current is TvHomeUiState.Ready) {
                    TvHomeUiState.Ready(current.rows.map { if (it.id == row.id) reloaded else it })
                } else {
                    current
                }
            }
        }
    }

    /**
     * A podcast tile was pressed. A followed podcast is already stored, so it opens straight
     * away. A chart entry is first looked up to find its feed, then stored as not followed from
     * the tile's own title and picture so its page can open at once, and its episodes are loaded
     * in the background. This is what the phone does when a chart tile is tapped.
     */
    fun openPodcast(podcast: TvDiscoverPodcast) {
        val lookupUrl = podcast.lookupUrl
        if (lookupUrl == null) {
            _openPodcast.tryEmit(podcast.uuid)
            return
        }
        viewModelScope.launch {
            try {
                val feedUrl = topListLoader.resolveFeedUrl(lookupUrl)
                if (feedUrl.isNullOrBlank()) {
                    _openPodcastFailures.tryEmit(Unit)
                    return@launch
                }
                val uuid = podcastManager.addFeedUrlStub(feedUrl, podcast.title, podcast.author, podcast.imageUrl)
                _openPodcast.tryEmit(uuid)
                podcastManager.fillFeedUrlEpisodes(feedUrl)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                Timber.e(exception, "Failed to open a chart podcast from the TV Home screen")
                _openPodcastFailures.tryEmit(Unit)
            }
        }
    }

    fun playEpisode(episode: TvDiscoverEpisode) {
        viewModelScope.launch {
            try {
                val found = episodeManager.findEpisodeByUuid(episode.episodeUuid)
                if (found != null) {
                    playbackManager.playNowSuspend(episode = found, sourceView = SourceView.DISCOVER)
                    _playStarted.tryEmit(Unit)
                } else {
                    Timber.e("Episode %s not found to play from the TV Home screen", episode.episodeUuid)
                    _playFailures.tryEmit(Unit)
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                Timber.e(exception, "Failed to play an episode from the TV Home screen")
                _playFailures.tryEmit(Unit)
            }
        }
    }

    private suspend fun findPodcastTitles(episodes: List<PodcastEpisode>): Map<String, String> {
        val uuids = episodes.map(PodcastEpisode::podcastUuid).distinct()
        if (uuids.isEmpty()) return emptyMap()
        return podcastDao.findAllIn(uuids).associate { it.uuid to it.title }
    }

    private fun BaseEpisode.toTvDiscoverEpisode(podcastTitles: Map<String, String>) = TvDiscoverEpisode(
        episodeUuid = uuid,
        episodeTitle = title,
        podcastUuid = podcastOrSubstituteUuid,
        podcastTitle = (this as? PodcastEpisode)?.let { podcastTitles[it.podcastUuid] }.orEmpty(),
        episode = this,
    )

    private fun deviceCountry(): String {
        val country = Locale.getDefault().country
        return country.ifBlank { "US" }
    }

    companion object {
        const val KEEP_LISTENING_ROW_ID = "keep_listening"
        const val UP_NEXT_ROW_ID = "up_next"
        const val NEW_RELEASES_ROW_ID = "new_releases"
        const val YOUR_PODCASTS_ROW_ID = "your_podcasts"
        const val TOP_CHART_ROW_ID = "top_podcasts"
        private val LOCAL_ROW_IDS = setOf(KEEP_LISTENING_ROW_ID, UP_NEXT_ROW_ID, NEW_RELEASES_ROW_ID, YOUR_PODCASTS_ROW_ID)
        private const val CHART_KEY_PREFIX = "chart-"
        private const val UP_NEXT_LIMIT = 12
        private const val UP_NEXT_ROW_MIN = 2
        private const val NEW_RELEASES_LIMIT = 12
        private const val YOUR_PODCASTS_LIMIT = 30
        private const val TOP_CHART_LIMIT = 20
        private const val LOCAL_ROWS_DEBOUNCE_MS = 1000L
        private val NEW_RELEASES_RULES = SmartPlaylistDraft.NewReleases.rules.copy(
            episodeStatus = SmartRules.EpisodeStatusRule(unplayed = true, inProgress = false, completed = false),
        )
    }
}

sealed interface TvHomeUiState {
    data object Loading : TvHomeUiState

    data object Error : TvHomeUiState

    data class Ready(val rows: List<TvDiscoverRow>) : TvHomeUiState
}
