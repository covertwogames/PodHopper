package au.com.shiftyjelly.pocketcasts.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView

/** Keeps the TV from dimming or starting its screen saver while [keepOn] is true. */
@Composable
fun KeepScreenOnEffect(keepOn: Boolean) {
    val view = LocalView.current
    DisposableEffect(keepOn) {
        val previousKeepScreenOn = view.keepScreenOn
        view.keepScreenOn = keepOn
        onDispose {
            view.keepScreenOn = previousKeepScreenOn
        }
    }
}
