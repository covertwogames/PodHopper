package au.com.shiftyjelly.pocketcasts.component

import androidx.lifecycle.ViewModel
import au.com.shiftyjelly.pocketcasts.analytics.SourceView
import au.com.shiftyjelly.pocketcasts.coroutines.di.ApplicationScope
import au.com.shiftyjelly.pocketcasts.models.entity.BaseEpisode
import au.com.shiftyjelly.pocketcasts.models.entity.PodcastEpisode
import au.com.shiftyjelly.pocketcasts.repositories.di.IoDispatcher
import au.com.shiftyjelly.pocketcasts.repositories.playback.PlaybackManager
import au.com.shiftyjelly.pocketcasts.repositories.podcast.EpisodeManager
import au.com.shiftyjelly.pocketcasts.repositories.podcast.PodcastManager
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import timber.log.Timber

/** The screen an episode's actions were opened from. It decides which actions are offered. */
enum class TvEpisodeActionContext(val source: SourceView) {
    PodcastDetails(SourceView.PODCAST_SCREEN),
    Playlist(SourceView.FILTERS),
    UpNext(SourceView.UP_NEXT),
    NowPlaying(SourceView.PLAYER),
    ListeningHistory(SourceView.LISTENING_HISTORY),
}

interface TvEpisodeActions {
    fun play(episode: BaseEpisode, source: SourceView)
    fun playNext(episode: BaseEpisode, source: SourceView)
    fun playLast(episode: BaseEpisode, source: SourceView)
    fun markAsPlayed(episode: BaseEpisode, source: SourceView)
    fun markAsUnplayed(episode: BaseEpisode, source: SourceView)
    fun archive(episode: BaseEpisode, source: SourceView)
    fun unarchive(episode: BaseEpisode, source: SourceView)
    fun removeFromUpNext(episode: BaseEpisode, source: SourceView)
}

@HiltViewModel
class TvEpisodeActionsViewModel @Inject constructor(
    private val episodeManager: EpisodeManager,
    private val playbackManager: PlaybackManager,
    private val podcastManager: PodcastManager,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : ViewModel(),
    TvEpisodeActions {

    override fun play(episode: BaseEpisode, source: SourceView) = launchWrite {
        playbackManager.playNowSuspend(episode = episode, sourceView = source)
    }

    override fun playNext(episode: BaseEpisode, source: SourceView) = launchWrite {
        playbackManager.playNext(episode = episode, source = source)
    }

    override fun playLast(episode: BaseEpisode, source: SourceView) = launchWrite {
        playbackManager.playLast(episode = episode, source = source)
    }

    override fun markAsPlayed(episode: BaseEpisode, source: SourceView) = launchWrite {
        episodeManager.markAsPlayedBlocking(episode, playbackManager, podcastManager)
    }

    override fun markAsUnplayed(episode: BaseEpisode, source: SourceView) = launchWrite {
        episodeManager.markAsNotPlayedBlocking(episode)
    }

    override fun archive(episode: BaseEpisode, source: SourceView) = launchWrite {
        // Only podcast episodes can be archived; uploaded files have no archive state to change.
        if (episode !is PodcastEpisode) return@launchWrite
        episodeManager.archiveBlocking(episode, playbackManager)
    }

    override fun unarchive(episode: BaseEpisode, source: SourceView) = launchWrite {
        episodeManager.unarchiveBlocking(episode)
    }

    override fun removeFromUpNext(episode: BaseEpisode, source: SourceView) {
        playbackManager.removeEpisode(episodeToRemove = episode, source = source)
    }

    private fun launchWrite(block: suspend () -> Unit) {
        applicationScope.launch(ioDispatcher) {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "TV episode action failed")
            }
        }
    }
}
