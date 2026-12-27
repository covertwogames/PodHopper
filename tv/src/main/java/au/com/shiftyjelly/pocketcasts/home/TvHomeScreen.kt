package au.com.shiftyjelly.pocketcasts.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.Text
import au.com.shiftyjelly.pocketcasts.component.LocalOpenNowPlaying
import au.com.shiftyjelly.pocketcasts.component.LocalTvFirstScreenReady
import au.com.shiftyjelly.pocketcasts.component.LocalTvToastHostState
import au.com.shiftyjelly.pocketcasts.component.ScrollToTopEffect
import au.com.shiftyjelly.pocketcasts.component.TopBarScrollReporter
import au.com.shiftyjelly.pocketcasts.component.TvDetailOverlay
import au.com.shiftyjelly.pocketcasts.component.scrollAwayTopBar
import au.com.shiftyjelly.pocketcasts.component.tvFocusInactiveWhen
import au.com.shiftyjelly.pocketcasts.compose.loading.LoadingView
import au.com.shiftyjelly.pocketcasts.discover.TvDiscoverEpisode
import au.com.shiftyjelly.pocketcasts.discover.TvDiscoverPodcast
import au.com.shiftyjelly.pocketcasts.discover.TvDiscoverRow
import au.com.shiftyjelly.pocketcasts.discover.tvDiscoverRow
import au.com.shiftyjelly.pocketcasts.podcasts.TvPodcastDetailsScreen
import au.com.shiftyjelly.pocketcasts.theme.TvTheme
import au.com.shiftyjelly.pocketcasts.theme.TvTopBarHeight
import au.com.shiftyjelly.pocketcasts.theme.tvColors
import au.com.shiftyjelly.pocketcasts.theme.tvTypography
import timber.log.Timber
import au.com.shiftyjelly.pocketcasts.localization.R as LR

@Composable
fun TvHomeScreen(
    modifier: Modifier = Modifier,
    viewModel: TvHomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var openedPodcastUuid by rememberSaveable { mutableStateOf<String?>(null) }
    var restoreFocusTrigger by remember { mutableIntStateOf(0) }

    val podcastUuid = openedPodcastUuid
    val openNowPlaying = LocalOpenNowPlaying.current
    val toastHostState = LocalTvToastHostState.current
    val failedMessage = stringResource(LR.string.error_generic_message)
    // Home has its rows, or has given up on them: either way the PodHopper splash can lift.
    val markFirstScreenReady = LocalTvFirstScreenReady.current
    val isLoading = uiState is TvHomeUiState.Loading
    LaunchedEffect(isLoading) {
        if (!isLoading) {
            markFirstScreenReady()
        }
    }
    LaunchedEffect(Unit) {
        viewModel.playStarted.collect {
            openNowPlaying()
        }
    }
    LaunchedEffect(Unit) {
        viewModel.playFailures.collect {
            toastHostState.show(failedMessage)
        }
    }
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
        TvHomeContent(
            uiState = uiState,
            onRetry = viewModel::load,
            onPodcastClick = { _, podcast -> viewModel.openPodcast(podcast) },
            onEpisodePlay = { _, episode -> viewModel.playEpisode(episode) },
            onEpisodePodcastClick = { _, episode -> openedPodcastUuid = episode.podcastUuid },
            onRetryRow = viewModel::retryRow,
            modifier = Modifier
                .fillMaxSize()
                .tvFocusInactiveWhen(podcastUuid != null),
            restoreFocusTrigger = restoreFocusTrigger,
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
private fun TvHomeContent(
    uiState: TvHomeUiState,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onPodcastClick: (TvDiscoverRow, TvDiscoverPodcast) -> Unit = { _, _ -> },
    onEpisodePlay: (TvDiscoverRow, TvDiscoverEpisode) -> Unit = { _, _ -> },
    onEpisodePodcastClick: (TvDiscoverRow, TvDiscoverEpisode) -> Unit = { _, _ -> },
    onRetryRow: (TvDiscoverRow) -> Unit = {},
    restoreFocusTrigger: Int = 0,
) {
    when (uiState) {
        is TvHomeUiState.Loading -> LoadingView(
            color = MaterialTheme.tvColors.textPrimary,
            modifier = modifier.padding(top = TvTopBarHeight),
        )

        is TvHomeUiState.Error -> TvHomeError(onRetry = onRetry, modifier = modifier.padding(top = TvTopBarHeight))

        is TvHomeUiState.Ready -> if (uiState.rows.isEmpty()) {
            TvHomeError(onRetry = onRetry, modifier = modifier.padding(top = TvTopBarHeight))
        } else {
            TvHomeRows(
                rows = uiState.rows,
                onPodcastClick = onPodcastClick,
                onEpisodePlay = onEpisodePlay,
                onEpisodePodcastClick = onEpisodePodcastClick,
                onRetryRow = onRetryRow,
                modifier = modifier,
                restoreFocusTrigger = restoreFocusTrigger,
            )
        }
    }
}

@Composable
private fun TvHomeError(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.fillMaxSize(),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = stringResource(LR.string.error_generic_message),
                color = MaterialTheme.tvColors.textPrimary,
                style = MaterialTheme.tvTypography.caption1,
            )
            Spacer(modifier = Modifier.height(18.dp))
            OutlinedButton(onClick = onRetry) {
                Text(stringResource(LR.string.retry))
            }
        }
    }
}

@Composable
private fun TvHomeRows(
    rows: List<TvDiscoverRow>,
    modifier: Modifier = Modifier,
    onPodcastClick: (TvDiscoverRow, TvDiscoverPodcast) -> Unit = { _, _ -> },
    onEpisodePlay: (TvDiscoverRow, TvDiscoverEpisode) -> Unit = { _, _ -> },
    onEpisodePodcastClick: (TvDiscoverRow, TvDiscoverEpisode) -> Unit = { _, _ -> },
    onRetryRow: (TvDiscoverRow) -> Unit = {},
    restoreFocusTrigger: Int = 0,
) {
    var lastFocusedRowIndex by rememberSaveable(rows.size) { mutableIntStateOf(0) }
    val rowFocusRequesters = remember(rows.size) { List(rows.size) { FocusRequester() } }
    val listState = rememberLazyListState()
    ScrollToTopEffect { listState.scrollToItem(0) }
    TopBarScrollReporter(listState)

    var isInitialComposition by remember { mutableStateOf(true) }
    LaunchedEffect(restoreFocusTrigger) {
        // Only restore on an actual trigger change, not on the initial composition.
        if (isInitialComposition) {
            isInitialComposition = false
        } else {
            runCatching { rowFocusRequesters.getOrNull(lastFocusedRowIndex)?.requestFocus() }.onFailure { Timber.e(it, "Failed to request focus") }
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize().scrollAwayTopBar(),
        verticalArrangement = Arrangement.spacedBy(40.dp),
    ) {
        item { Spacer(modifier = Modifier.height(6.dp)) }
        rows.forEachIndexed { rowIndex, row ->
            val rowModifier = Modifier.onFocusChanged { focusState ->
                if (focusState.hasFocus) {
                    lastFocusedRowIndex = rowIndex
                }
            }
            val rowFocusRequester = rowFocusRequesters[rowIndex]
            tvDiscoverRow(
                row = row,
                onPodcastClick = onPodcastClick,
                onEpisodePlay = onEpisodePlay,
                onEpisodePodcastClick = onEpisodePodcastClick,
                modifier = rowModifier,
                focusRequester = rowFocusRequester,
                onRetryRow = onRetryRow,
            )
        }
        item { Spacer(modifier = Modifier.height(6.dp)) }
    }
}

@Preview(device = Devices.TV_1080p)
@Composable
private fun TvHomeContentPreview() {
    TvTheme {
        Box(modifier = Modifier.background(MaterialTheme.tvColors.backgroundSunken)) {
            TvHomeContent(
                uiState = TvHomeUiState.Ready(
                    rows = listOf(
                        TvDiscoverRow.Episodes(
                            id = "new_releases",
                            title = "New Releases",
                            episodes = (1..6).map {
                                TvDiscoverEpisode(
                                    episodeUuid = "episode-$it",
                                    episodeTitle = "Episode $it",
                                    podcastUuid = "podcast-$it",
                                    podcastTitle = "Podcast $it",
                                )
                            },
                        ),
                        TvDiscoverRow.Podcasts(
                            id = "top_podcasts",
                            title = "Top podcasts",
                            podcasts = (1..8).map { previewPodcast(it) },
                        ),
                    ),
                ),
                onRetry = {},
            )
        }
    }
}

@Preview(device = Devices.TV_1080p)
@Composable
private fun TvHomeErrorPreview() {
    TvTheme {
        Box(modifier = Modifier.background(MaterialTheme.tvColors.backgroundSunken)) {
            TvHomeContent(
                uiState = TvHomeUiState.Error,
                onRetry = {},
            )
        }
    }
}

private fun previewPodcast(index: Int) = TvDiscoverPodcast(
    uuid = "podcast-$index",
    title = "Podcast $index",
    author = "Author $index",
)
