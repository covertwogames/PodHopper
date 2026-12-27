package au.com.shiftyjelly.pocketcasts.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import au.com.shiftyjelly.pocketcasts.theme.TvTheme
import au.com.shiftyjelly.pocketcasts.theme.tvColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import au.com.shiftyjelly.pocketcasts.images.R as IR
import au.com.shiftyjelly.pocketcasts.localization.R as LR

/**
 * Called by the first screen once it has something to show, so the PodHopper splash can lift.
 * Calling it again, or after the splash is gone, does nothing.
 */
val LocalTvFirstScreenReady = staticCompositionLocalOf<() -> Unit> { {} }

/**
 * PodHopper: shows the PodHopper logo over the app while it opens.
 *
 * The app's window already shows the same logo in the same place before anything is drawn, so
 * from the moment the app is opened there is one steady PodHopper screen. It lifts once the first
 * screen says it is ready. It stays up at least a moment so it never flashes by, and never longer
 * than a few seconds, after which the first screen shows its own progress.
 */
@Composable
fun TvSplashHost(
    onSplashDone: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    var isSplashVisible by rememberSaveable { mutableStateOf(true) }
    var isFirstScreenReady by remember { mutableStateOf(false) }
    val markFirstScreenReady = remember { { isFirstScreenReady = true } }
    val currentOnSplashDone by rememberUpdatedState(onSplashDone)

    LaunchedEffect(Unit) {
        if (isSplashVisible) {
            delay(MIN_SPLASH_MS)
            withTimeoutOrNull(MAX_SPLASH_MS - MIN_SPLASH_MS) {
                snapshotFlow { isFirstScreenReady }.first { ready -> ready }
            }
            isSplashVisible = false
        }
        currentOnSplashDone()
    }

    CompositionLocalProvider(LocalTvFirstScreenReady provides markFirstScreenReady) {
        Box(
            modifier = modifier
                .fillMaxSize()
                // The screen underneath already has the focus. While the splash covers it, the
                // remote must not press things nobody can see. Back still leaves the app.
                .onPreviewKeyEvent { event -> isSplashVisible && event.key != Key.Back },
        ) {
            content()
            AnimatedVisibility(
                visible = isSplashVisible,
                enter = EnterTransition.None,
                exit = fadeOut(animationSpec = tween(durationMillis = SPLASH_FADE_MS)),
            ) {
                TvSplash()
            }
        }
    }
}

@Composable
private fun TvSplash(modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.tvColors.backgroundSunken),
    ) {
        // The same picture, at the same size, as the window's background.
        Image(
            painter = painterResource(IR.drawable.podhopper_lockup_stacked_ondark),
            contentDescription = stringResource(LR.string.app_name),
            modifier = Modifier.size(width = 360.dp, height = 236.dp),
        )
    }
}

private const val MIN_SPLASH_MS = 1_200L
private const val MAX_SPLASH_MS = 5_000L
private const val SPLASH_FADE_MS = 300

@Preview(device = Devices.TV_1080p)
@Composable
private fun TvSplashPreview() {
    TvTheme {
        TvSplash()
    }
}
