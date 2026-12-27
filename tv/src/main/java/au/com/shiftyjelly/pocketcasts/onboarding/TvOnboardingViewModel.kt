package au.com.shiftyjelly.pocketcasts.onboarding

import androidx.lifecycle.ViewModel
import au.com.shiftyjelly.pocketcasts.repositories.podhopper.SupabaseClient
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map

/**
 * PodHopper: decides which screen the TV app opens on. The TV app is only usable signed in, so it
 * opens on the sign-in code when this TV is not signed in and on Home when it is.
 */
@HiltViewModel
class TvOnboardingViewModel @Inject constructor(
    supabaseClient: SupabaseClient,
) : ViewModel() {
    val startDestination: String = if (supabaseClient.isLoggedIn()) {
        TvOnboardingRoutes.HOME
    } else {
        TvOnboardingRoutes.SIGN_IN
    }

    /**
     * Fires each time this TV goes from signed in to signed out while the app is open: Sign Out
     * was chosen here, the TV was removed from the list on another device, the account was
     * deleted, or the sign-in expired. The value at start is skipped.
     */
    val signedOut: Flow<Unit> = supabaseClient.loginState
        .distinctUntilChanged()
        .drop(1)
        .filter { signedIn -> !signedIn }
        .map { }
}
