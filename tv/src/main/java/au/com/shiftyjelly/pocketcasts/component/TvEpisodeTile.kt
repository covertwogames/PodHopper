package au.com.shiftyjelly.pocketcasts.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import au.com.shiftyjelly.pocketcasts.theme.TvTheme
import au.com.shiftyjelly.pocketcasts.theme.tvColors
import au.com.shiftyjelly.pocketcasts.theme.tvTypography
import coil3.compose.AsyncImage

/**
 * A wide episode tile: the podcast's artwork across the tile, with the podcast and episode titles
 * over the bottom of it. Pressing it plays the episode. Holding it opens the podcast.
 */
@Composable
fun TvEpisodeTile(
    podcastArtworkUrl: String,
    podcastTitle: String,
    episodeTitle: String,
    onPlayEpisode: () -> Unit,
    onGoToPodcast: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TvTile(
        onClick = onPlayEpisode,
        onLongClick = onGoToPodcast,
        scale = CardDefaults.scale(focusedScale = TvFocusedCardScale),
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .width(358.dp)
                .aspectRatio(16f / 9f),
        ) {
            AsyncImage(
                model = podcastArtworkUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.75f)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.9f)),
                        ),
                    )
                    .padding(16.dp),
                contentAlignment = Alignment.BottomStart,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AsyncImage(
                        model = podcastArtworkUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(3.dp)),
                    )
                    Column {
                        Text(
                            text = podcastTitle,
                            style = MaterialTheme.tvTypography.caption1,
                            color = MaterialTheme.tvColors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = episodeTitle,
                            style = MaterialTheme.tvTypography.caption1,
                            color = MaterialTheme.tvColors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Preview(device = Devices.TV_1080p)
@Composable
private fun TvEpisodeTilePreview() {
    TvTheme {
        Box(modifier = Modifier.background(MaterialTheme.tvColors.backgroundSunken)) {
            TvEpisodeTile(
                podcastArtworkUrl = "",
                podcastTitle = "Podcast title",
                episodeTitle = "Episode title",
                onPlayEpisode = {},
                onGoToPodcast = {},
            )
        }
    }
}
