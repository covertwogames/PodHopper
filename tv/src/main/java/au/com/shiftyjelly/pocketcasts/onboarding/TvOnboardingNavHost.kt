package au.com.shiftyjelly.pocketcasts.onboarding

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import au.com.shiftyjelly.pocketcasts.component.LocalTvModalBackdrop
import au.com.shiftyjelly.pocketcasts.component.LocalTvToastHostState
import au.com.shiftyjelly.pocketcasts.component.TvModalBackdrop
import au.com.shiftyjelly.pocketcasts.component.TvModalBackdropState
import au.com.shiftyjelly.pocketcasts.component.TvToastHost
import au.com.shiftyjelly.pocketcasts.component.TvToastHostState
import au.com.shiftyjelly.pocketcasts.home.TvScaffold
import au.com.shiftyjelly.pocketcasts.onboarding.signin.TvSignInScreen
import au.com.shiftyjelly.pocketcasts.onboarding.signin.TvSyncingScreen

@Composable
fun TvOnboardingNavHost(
    modifier: Modifier = Modifier,
    viewModel: TvOnboardingViewModel = hiltViewModel(),
) {
    val navController = rememberNavController()
    val navigateClearingBackStack: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.id) { inclusive = true }
        }
    }
    LaunchedEffect(Unit) {
        // However this TV ended up signed out, the only screen left to show is the sign-in code.
        viewModel.signedOut.collect {
            if (navController.currentDestination?.route != TvOnboardingRoutes.SIGN_IN) {
                navigateClearingBackStack(TvOnboardingRoutes.SIGN_IN)
            }
        }
    }
    val toastHostState = remember { TvToastHostState() }
    val modalBackdropState = remember { TvModalBackdropState() }
    CompositionLocalProvider(
        LocalTvToastHostState provides toastHostState,
        LocalTvModalBackdrop provides modalBackdropState,
    ) {
        Box(modifier = modifier.fillMaxSize()) {
            TvModalBackdrop(
                state = modalBackdropState,
                modifier = Modifier.fillMaxSize(),
            ) {
                NavHost(
                    navController = navController,
                    startDestination = viewModel.startDestination,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    composable(TvOnboardingRoutes.SIGN_IN) {
                        TvSignInScreen(
                            onSignInComplete = { navigateClearingBackStack(TvOnboardingRoutes.SYNCING) },
                        )
                    }
                    composable(TvOnboardingRoutes.SYNCING) {
                        TvSyncingScreen(
                            onSyncComplete = { navigateClearingBackStack(TvOnboardingRoutes.HOME) },
                        )
                    }
                    composable(TvOnboardingRoutes.HOME) {
                        TvScaffold()
                    }
                }
            }
            TvToastHost(
                state = toastHostState,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 44.dp, end = 42.dp),
            )
        }
    }
}
