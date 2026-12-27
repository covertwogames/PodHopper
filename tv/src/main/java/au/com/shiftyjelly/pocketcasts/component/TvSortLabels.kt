package au.com.shiftyjelly.pocketcasts.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.stringResource
import au.com.shiftyjelly.pocketcasts.models.type.EpisodesSortType
import au.com.shiftyjelly.pocketcasts.models.type.PlaylistEpisodeSortType
import au.com.shiftyjelly.pocketcasts.repositories.playlist.Playlist
import au.com.shiftyjelly.pocketcasts.localization.R as LR

/** The label shown for each way of sorting a podcast's episodes. */
@Composable
@ReadOnlyComposable
fun EpisodesSortType.displayLabel(): String = when (this) {
    EpisodesSortType.EPISODES_SORT_BY_TITLE_ASC -> stringResource(LR.string.episode_sort_title_a_z)
    EpisodesSortType.EPISODES_SORT_BY_TITLE_DESC -> stringResource(LR.string.episode_sort_title_z_a)
    EpisodesSortType.EPISODES_SORT_BY_DATE_DESC -> stringResource(LR.string.episode_sort_newest_to_oldest)
    EpisodesSortType.EPISODES_SORT_BY_DATE_ASC -> stringResource(LR.string.episode_sort_oldest_to_newest)
    EpisodesSortType.EPISODES_SORT_BY_LENGTH_ASC -> stringResource(LR.string.episode_sort_short_to_long)
    EpisodesSortType.EPISODES_SORT_BY_LENGTH_DESC -> stringResource(LR.string.episode_sort_long_to_short)
}

/** The label shown for each way of sorting a playlist's episodes. */
@Composable
@ReadOnlyComposable
fun PlaylistEpisodeSortType.displayLabel(): String = when (this) {
    PlaylistEpisodeSortType.NewestToOldest -> stringResource(LR.string.sort_newest_to_oldest)
    PlaylistEpisodeSortType.OldestToNewest -> stringResource(LR.string.sort_oldest_to_newest)
    PlaylistEpisodeSortType.ShortestToLongest -> stringResource(LR.string.episode_sort_short_to_long)
    PlaylistEpisodeSortType.LongestToShortest -> stringResource(LR.string.episode_sort_long_to_short)
    PlaylistEpisodeSortType.DragAndDrop -> stringResource(LR.string.episode_sort_custom_order)
}

/** The sort choices a playlist offers. Only a playlist built by hand can be put in a custom order. */
val Playlist.availableSortTypes: List<PlaylistEpisodeSortType>
    get() = when (type) {
        Playlist.Type.Manual -> PlaylistEpisodeSortType.entries
        Playlist.Type.Smart -> PlaylistEpisodeSortType.entries - PlaylistEpisodeSortType.DragAndDrop
    }
