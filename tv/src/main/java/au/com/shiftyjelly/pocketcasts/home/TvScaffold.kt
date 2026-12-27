package au.com.shiftyjelly.pocketcasts.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import au.com.shiftyjelly.pocketcasts.component.LocalFocusTvTopBar
import au.com.shiftyjelly.pocketcasts.component.LocalOpenNowPlaying
import au.com.shiftyjelly.pocketcasts.component.LocalScrollToTop
import au.com.shiftyjelly.pocketcasts.component.LocalTopBarScrollState
import au.com.shiftyjelly.pocketcasts.component.LocalTvFirstScreenReady
import au.com.shiftyjelly.pocketcasts.component.LocalTvTopBarVisibility
import au.com.shiftyjelly.pocketcasts.component.LocalUseEpisodeArtwork
import au.com.shiftyjelly.pocketcasts.component.TvDetailOverlay
import au.com.shiftyjelly.pocketcasts.component.TvScrollToTop
import au.com.shiftyjelly.pocketcasts.component.TvTopBarScrollState
import au.com.shiftyjelly.pocketcasts.component.TvTopBarVisibility
import au.com.shiftyjelly.pocketcasts.component.tvFocusInactiveWhen
import au.com.shiftyjelly.pocketcasts.history.TvListeningHistoryScreen
import au.com.shiftyjelly.pocketcasts.nowplaying.TvNowPlayingScreen
import au.com.shiftyjelly.pocketcasts.playlists.TvPlaylistsScreen
import au.com.shiftyjelly.pocketcasts.podcasts.TvYourPodcastsScreen
import au.com.shiftyjelly.pocketcasts.search.TvSearchScreen
import au.com.shiftyjelly.pocketcasts.settings.TvSettingsModal
import au.com.shiftyjelly.pocketcasts.theme.TvScreenBackgroundBrush
import au.com.shiftyjelly.pocketcasts.theme.TvTheme
import au.com.shiftyjelly.pocketcasts.theme.TvTopBarHeight
import au.com.shiftyjelly.pocketcasts.upnext.TvUpNextScreen

@Composable
fun TvScaffold(
    modifier: Modifier = Modifier,
    viewModel: TvScaffoldViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Opened straight onto a tab other than Home (the TV's Now Playing card does that): that tab
    // is the first screen, so the PodHopper splash can lift. Home lifts it itself once loaded.
    val markFirstScreenReady = LocalTvFirstScreenReady.current
    LaunchedEffect(uiState.selectedTab) {
        if (uiState.selectedTab != TvTab.Home) {
            markFirstScreenReady()
        }
    }
    var isProfileModalVisible by rememberSaveable { mutableStateOf(false) }
    var isListeningHistoryVisible by rememberSaveable { mutableStateOf(false) }
    var isSettingsModalVisible by rememberSaveable { mutableStateOf(false) }
    val topBarVisibility = remember { TvTopBarVisibility() }
    val scrollToTop = remember { TvScrollToTop() }
    val topBarScroll = remember { TvTopBarScrollState() }
    var didFocusTopBar by rememberSaveable { mutableStateOf(false) }
    var isNowPlayingOpenRequested by remember { mutableStateOf(false) }
    var isTopBarFocusRequested by remember { mutableStateOf(false) }
    var isTopBarFocused by remember { mutableStateOf(false) }
    val focusTopBar: () -> Unit = remember {
        { isTopBarFocusRequested = true }
    }
    val openNowPlaying: () -> Unit = remember(viewModel) {
        {
            viewModel.openNowPlaying()
            isNowPlayingOpenRequested = true
            isListeningHistoryVisible = false
        }
    }
    LaunchedEffect(viewModel) {
        viewModel.openNowPlayingRequests.collect {
            openNowPlaying()
        }
    }

    BackHandler(enabled = topBarVisibility.isVisible && !isTopBarFocused) {
        focusTopBar()
        scrollToTop.request()
    }

    CompositionLocalProvider(
        LocalTvTopBarVisibility provides topBarVisibility,
        LocalOpenNowPlaying provides openNowPlaying,
        LocalFocusTvTopBar provides focusTopBar,
        LocalScrollToTop provides scrollToTop,
        LocalTopBarScrollState provides topBarScroll,
        LocalUseEpisodeArtwork provides uiState.useEpisodeArtwork,
    ) {
        Box(modifier = modifier.fillMaxSize()) {
            TvScaffoldContent(
                tabs = uiState.tabs,
                selectedTabIndex = uiState.selectedTabIndex,
                isTopBarVisible = topBarVisibility.isVisible,
                autoFocusSelectedTab = !didFocusTopBar,
                onSelectedTabFocus = { didFocusTopBar = true },
                focusSelectedTab = isTopBarFocusRequested,
                onConsumeFocusRequest = { isTopBarFocusRequested = false },
                onTopBarFocusChange = { isTopBarFocused = it },
                onTabSelect = viewModel::selectTab,
                onTabClick = { tab ->
                    if (tab == TvTab.NowPlaying) {
                        isNowPlayingOpenRequested = true
                    }
                },
                onProfileClick = { isProfileModalVisible = true },
                modifier = Modifier.tvFocusInactiveWhen(isListeningHistoryVisible),
            ) { tab ->
                val navigateToHome = { viewModel.selectTab(TvTab.Home) }
                when (tab) {
                    is TvTab.Home -> TvHomeScreen()

                    is TvTab.YourPodcasts -> TvYourPodcastsScreen(
                        onNavigateToHome = navigateToHome,
                    )

                    is TvTab.Playlists -> TvPlaylistsScreen()

                    is TvTab.UpNext -> TvUpNextScreen(onNavigateToHome = navigateToHome)

                    is TvTab.NowPlaying -> TvNowPlayingScreen(
                        isOpenRequested = isNowPlayingOpenRequested,
                        onConsumeOpenRequest = { isNowPlayingOpenRequested = false },
                    )

                    is TvTab.Search -> TvSearchScreen()
                }
            }


            TvDetailOverlay(
                target = if (isListeningHistoryVisible) Unit else null,
                onBack = {
                    isListeningHistoryVisible = false
                    focusTopBar()
                },
            ) {
                TvListeningHistoryScreen()
            }

        }

        if (isProfileModalVisible) {
            var pendingProfileAction by remember { mutableStateOf<(() -> Unit)?>(null) }
            TvProfileModal(
                profile = uiState.profile,
                onDismissRequest = {
                    isProfileModalVisible = false
                    pendingProfileAction?.invoke()
                    pendingProfileAction = null
                },
                onListeningHistory = { isListeningHistoryVisible = true },
                onSettings = { isSettingsModalVisible = true },
                // Signing out is all that happens here. The app notices this TV is signed out
                // and shows the sign-in code again.
                onLogOut = { pendingProfileAction = { viewModel.signOut() } },
            )
        }

        if (isSettingsModalVisible) {
            TvSettingsModal(
                onDismissRequest = { isSettingsModalVisible = false },
            )
        }
    }
}

@Composable
private fun TvScaffoldContent(
    tabs: List<TvTab>,
    selectedTabIndex: Int,
    isTopBarVisible: Boolean,
    onTabSelect: (TvTab) -> Unit,
    onProfileClick: () -> Unit,
    modifier: Modifier = Modifier,
    onTabClick: (TvTab) -> Unit = {},
    autoFocusSelectedTab: Boolean = true,
    onSelectedTabFocus: () -> Unit = {},
    focusSelectedTab: Boolean = false,
    onConsumeFocusRequest: () -> Unit = {},
    onTopBarFocusChange: (Boolean) -> Unit = {},
    tabContent: @Composable (TvTab) -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(TvScreenBackgroundBrush),
    ) {
        val currentTab = tabs.getOrElse(selectedTabIndex) { tabs.first() }
        val topBarScroll = LocalTopBarScrollState.current
        val topBarHeightPx = with(LocalDensity.current) { TvTopBarHeight.toPx() }
        LaunchedEffect(currentTab) {
            topBarScroll.set(0f)
        }
        Crossfade(
            targetState = currentTab,
            animationSpec = tween(durationMillis = TAB_CONTENT_ANIMATION_MILLIS, easing = FastOutSlowInEasing),
            label = "TvTabContent",
            modifier = Modifier.fillMaxSize(),
        ) { tab ->
            tabContent(tab)
        }

        AnimatedVisibility(
            visible = isTopBarVisible,
            enter = fadeIn(tween(durationMillis = TOP_BAR_ANIMATION_MILLIS, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(durationMillis = TOP_BAR_ANIMATION_MILLIS, easing = FastOutSlowInEasing)),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            TvTopBar(
                tabs = tabs,
                selectedTabIndex = selectedTabIndex,
                // Resolve against the same list this frame rendered, so a click during a tab-list
                // change cannot land on the wrong tab.
                onTabSelect = { index -> tabs.getOrNull(index)?.let(onTabSelect) },
                onTabClick = { index -> tabs.getOrNull(index)?.let(onTabClick) },
                onProfileClick = onProfileClick,
                autoFocusSelectedTab = autoFocusSelectedTab,
                onSelectedTabFocus = onSelectedTabFocus,
                focusSelectedTab = focusSelectedTab,
                onConsumeFocusRequest = onConsumeFocusRequest,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { onTopBarFocusChange(it.hasFocus) }
                    .graphicsLayer {
                        translationY = -topBarScroll.offsetPx.coerceAtMost(topBarHeightPx)
                    },
            )
        }
    }
}

private const val TOP_BAR_ANIMATION_MILLIS = 300
private const val TAB_CONTENT_ANIMATION_MILLIS = 300

@Preview(device = Devices.TV_1080p)
@Composable
private fun TvScaffoldPreview() {
    TvTheme {
        var selectedIndex by remember { mutableIntStateOf(0) }
        TvScaffoldContent(
            tabs = TvTab.entries,
            selectedTabIndex = selectedIndex,
            isTopBarVisible = true,
            onTabSelect = { selectedIndex = TvTab.entries.indexOf(it) },
            onProfileClick = {},
        ) {
            Box(modifier = Modifier.fillMaxSize().padding(top = TvTopBarHeight))
        }
    }
}
