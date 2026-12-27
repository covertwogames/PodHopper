package au.com.shiftyjelly.pocketcasts.discover

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import au.com.shiftyjelly.pocketcasts.component.TvEpisodeRow
import au.com.shiftyjelly.pocketcasts.component.TvEpisodeTile
import au.com.shiftyjelly.pocketcasts.component.TvPodcastTile
import au.com.shiftyjelly.pocketcasts.component.TvPodcastTileDefaults
import au.com.shiftyjelly.pocketcasts.component.TvResumeCard
import au.com.shiftyjelly.pocketcasts.component.TvRow
import au.com.shiftyjelly.pocketcasts.localization.helper.RelativeDateFormatter
import au.com.shiftyjelly.pocketcasts.theme.TvButtonDefaults
import au.com.shiftyjelly.pocketcasts.theme.tvColors
import au.com.shiftyjelly.pocketcasts.theme.tvTypography
import au.com.shiftyjelly.pocketcasts.localization.R as LR

fun LazyListScope.tvDiscoverRow(
    row: TvDiscoverRow,
    onPodcastClick: (TvDiscoverRow, TvDiscoverPodcast) -> Unit,
    onEpisodePlay: (TvDiscoverRow, TvDiscoverEpisode) -> Unit,
    onEpisodePodcastClick: (TvDiscoverRow, TvDiscoverEpisode) -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 42.dp),
    onRetryRow: (TvDiscoverRow) -> Unit = {},
) {
    when (row) {
        is TvDiscoverRow.Episodes -> item(key = row.id) {
            TvRow(
                title = row.title,
                items = row.episodes,
                itemSpacing = 12.dp,
                contentPadding = contentPadding,
                key = TvDiscoverEpisode::episodeUuid,
                focusRequester = focusRequester,
                modifier = modifier,
            ) { episode ->
                val localEpisode = episode.episode
                if (row.progressCardStyle != null && localEpisode != null) {
                    val onLongClick = { onEpisodePodcastClick(row, episode) }
                    val context = LocalContext.current
                    val dateFormatter = remember(context) { RelativeDateFormatter(context) }
                    when (row.progressCardStyle) {
                        TvProgressCardStyle.Resume -> TvResumeCard(
                            episode = localEpisode,
                            onClick = { onEpisodePlay(row, episode) },
                            onLongClick = onLongClick,
                            dateFormatter = dateFormatter,
                        )

                        TvProgressCardStyle.Queue -> TvEpisodeRow(
                            episode = localEpisode,
                            onClick = { onEpisodePlay(row, episode) },
                            onLongClick = onLongClick,
                            dateFormatter = dateFormatter,
                            modifier = Modifier.width(431.dp),
                        )
                    }
                } else {
                    TvEpisodeTile(
                        podcastArtworkUrl = episode.podcastArtworkUrl,
                        podcastTitle = episode.podcastTitle,
                        episodeTitle = episode.episodeTitle,
                        onPlayEpisode = { onEpisodePlay(row, episode) },
                        onGoToPodcast = { onEpisodePodcastClick(row, episode) },
                    )
                }
            }
        }

        is TvDiscoverRow.Podcasts -> item(key = row.id) {
            TvRow(
                title = row.title,
                items = row.podcasts,
                contentPadding = contentPadding,
                key = TvDiscoverPodcast::uuid,
                focusRequester = focusRequester,
                modifier = modifier,
            ) { podcast ->
                TvPodcastTile(
                    artworkUrl = podcast.artworkUrl,
                    podcastTitle = podcast.title,
                    onClick = { onPodcastClick(row, podcast) },
                    imageModifier = Modifier.width(TvPodcastTileDefaults.RowImageWidth),
                )
            }
        }

        is TvDiscoverRow.Failed -> item(key = row.id) {
            val failedModifier = if (focusRequester != null) modifier.focusRequester(focusRequester) else modifier
            TvDiscoverFailedRow(
                title = row.title,
                onRetry = { onRetryRow(row) },
                modifier = failedModifier.padding(contentPadding),
            )
        }
    }
}

@Composable
private fun TvDiscoverFailedRow(
    title: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(verticalArrangement = Arrangement.spacedBy(9.dp), modifier = modifier) {
        if (title.isNotBlank()) {
            Text(
                text = title,
                style = MaterialTheme.tvTypography.title3,
                color = MaterialTheme.tvColors.textPrimary,
            )
        }
        Button(
            onClick = onRetry,
            colors = TvButtonDefaults.filledButtonColors(),
        ) {
            Text(text = stringResource(LR.string.try_again))
        }
    }
}
