package au.com.shiftyjelly.pocketcasts.auth

import au.com.shiftyjelly.pocketcasts.preferences.TvPreferences
import au.com.shiftyjelly.pocketcasts.repositories.podhopper.SupabaseClient
import javax.inject.Inject

/**
 * PodHopper: signs this TV out of the account.
 *
 * Signing out is all that is needed here. The app-wide signed-in devices keeper sees the TV go
 * signed out and clears the podcasts, queue and listening history stored on it, the same as a car
 * or a watch. Nothing is removed from the account.
 */
class TvSignOutManager @Inject constructor(
    private val supabaseClient: SupabaseClient,
    private val tvPreferences: TvPreferences,
) {
    fun signOut() {
        supabaseClient.logout()
        tvPreferences.clearAll()
    }
}
