package au.com.shiftyjelly.pocketcasts.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import au.com.shiftyjelly.pocketcasts.component.LocalTvToastHostState
import au.com.shiftyjelly.pocketcasts.component.TvDetailOverlay
import au.com.shiftyjelly.pocketcasts.component.TvEmptyState
import au.com.shiftyjelly.pocketcasts.component.TvPodcastGridScaffold
import au.com.shiftyjelly.pocketcasts.component.TvPodcastTile
import au.com.shiftyjelly.pocketcasts.component.tvFocusInactiveWhen
import au.com.shiftyjelly.pocketcasts.compose.loading.LoadingView
import au.com.shiftyjelly.pocketcasts.podcasts.TvPodcastDetailsScreen
import au.com.shiftyjelly.pocketcasts.theme.TvTheme
import au.com.shiftyjelly.pocketcasts.theme.TvTopBarHeight
import au.com.shiftyjelly.pocketcasts.theme.tvColors
import au.com.shiftyjelly.pocketcasts.theme.tvTypography
import au.com.shiftyjelly.pocketcasts.localization.R as LR

/**
 * PodHopper: the TV Search tab. A search box, and under it the podcasts found, as a grid of
 * tiles. Pressing a tile opens the podcast, where it can be followed and its episodes played.
 */
@Composable
fun TvSearchScreen(
    modifier: Modifier = Modifier,
    viewModel: TvSearchViewModel = hiltViewModel(),
) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var openedPodcastUuid by rememberSaveable { mutableStateOf<String?>(null) }
    var restoreFocusTrigger by remember { mutableIntStateOf(0) }
    val podcastUuid = openedPodcastUuid

    val toastHostState = LocalTvToastHostState.current
    val failedMessage = stringResource(LR.string.error_generic_message)
    LaunchedEffect(Unit) {
        viewModel.openPodcast.collect { uuid ->
            openedPodcastUuid = uuid
        }
    }
    LaunchedEffect(Unit) {
        viewModel.openPodcastFailures.collect {
            toastHostState.show(failedMessage)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        TvSearchContent(
            query = query,
            uiState = uiState,
            onQueryChange = viewModel::onQueryChange,
            onSearch = viewModel::search,
            onRetry = viewModel::retry,
            onPodcastClick = viewModel::openPodcast,
            restoreFocusTrigger = restoreFocusTrigger,
            modifier = Modifier
                .fillMaxSize()
                .tvFocusInactiveWhen(podcastUuid != null),
        )
        TvDetailOverlay(
            target = podcastUuid,
            onBack = { openedPodcastUuid = null },
            onHide = { restoreFocusTrigger++ },
        ) { uuid ->
            TvPodcastDetailsScreen(
                podcastUuid = uuid,
                onClose = { openedPodcastUuid = null },
            )
        }
    }
}

@Composable
private fun TvSearchContent(
    query: String,
    uiState: TvSearchUiState,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onRetry: () -> Unit,
    onPodcastClick: (TvSearchPodcast) -> Unit,
    modifier: Modifier = Modifier,
    restoreFocusTrigger: Int = 0,
) {
    Column(modifier = modifier.padding(top = TvTopBarHeight)) {
        Column(modifier = Modifier.padding(horizontal = 42.dp)) {
            Spacer(modifier = Modifier.height(30.dp))
            TvSearchField(
                query = query,
                onQueryChange = onQueryChange,
                onEditingChange = { editing ->
                    if (!editing) {
                        onSearch()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(18.dp))
        }
        when (uiState) {
            is TvSearchUiState.Idle -> TvSearchMessage(
                text = stringResource(LR.string.podhopper_tv_search_hint),
                modifier = Modifier.fillMaxSize(),
            )

            is TvSearchUiState.Loading -> LoadingView(
                color = MaterialTheme.tvColors.textPrimary,
                modifier = Modifier.fillMaxSize(),
            )

            is TvSearchUiState.NoResults -> TvSearchMessage(
                text = stringResource(LR.string.podhopper_tv_search_no_results),
                modifier = Modifier.fillMaxSize(),
            )

            is TvSearchUiState.Error -> TvEmptyState(
                title = stringResource(LR.string.error_generic_message),
                subtitle = stringResource(LR.string.podhopper_tv_search_error),
                actionLabel = stringResource(LR.string.try_again),
                onAction = onRetry,
                modifier = Modifier.fillMaxSize(),
            )

            is TvSearchUiState.Results -> TvPodcastGridScaffold(
                itemKeys = uiState.podcasts.map(TvSearchPodcast::uuid),
                restoreFocusTrigger = restoreFocusTrigger,
                modifier = Modifier.fillMaxSize(),
            ) { index, itemModifier ->
                val podcast = uiState.podcasts[index]
                TvPodcastTile(
                    artworkUrl = podcast.artworkUrl,
                    podcastTitle = podcast.title,
                    onClick = { onPodcastClick(podcast) },
                    imageModifier = Modifier.fillMaxWidth(),
                    modifier = itemModifier,
                )
            }
        }
    }
}

@Composable
private fun TvSearchMessage(
    text: String,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.padding(horizontal = 42.dp),
    ) {
        Text(
            text = text,
            color = MaterialTheme.tvColors.textSecondary,
            style = MaterialTheme.tvTypography.headline.copy(textAlign = TextAlign.Center),
        )
    }
}

@Preview(device = Devices.TV_1080p)
@Composable
private fun TvSearchResultsPreview() {
    TvTheme {
        Box(modifier = Modifier.background(MaterialTheme.tvColors.backgroundSunken)) {
            TvSearchContent(
                query = "history",
                uiState = TvSearchUiState.Results(
                    podcasts = (1..9).map { index ->
                        TvSearchPodcast(
                            uuid = "podcast-$index",
                            title = "Podcast $index",
                            author = "Author $index",
                            feedUrl = null,
                            imageUrl = null,
                            isFollowed = false,
                        )
                    },
                ),
                onQueryChange = {},
                onSearch = {},
                onRetry = {},
                onPodcastClick = {},
            )
        }
    }
}

@Preview(device = Devices.TV_1080p)
@Composable
private fun TvSearchIdlePreview() {
    TvTheme {
        Box(modifier = Modifier.background(MaterialTheme.tvColors.backgroundSunken)) {
            TvSearchContent(
                query = "",
                uiState = TvSearchUiState.Idle,
                onQueryChange = {},
                onSearch = {},
                onRetry = {},
                onPodcastClick = {},
            )
        }
    }
}
