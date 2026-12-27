package au.com.shiftyjelly.pocketcasts

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import au.com.shiftyjelly.pocketcasts.preferences.Settings
import au.com.shiftyjelly.pocketcasts.repositories.podcast.PodcastManager
import au.com.shiftyjelly.pocketcasts.repositories.podhopper.PodHopperPositionSync
import au.com.shiftyjelly.pocketcasts.repositories.podhopper.PodHopperSubscriptionSync
import au.com.shiftyjelly.pocketcasts.repositories.podhopper.SupabaseClient
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.minutes

/**
 * PodHopper: what the TV app does each time it comes to the front and each time it leaves.
 *
 * Coming to the front it catches up with the account: where each episode was left on other
 * devices, the Up Next queue, and podcasts followed or unfollowed elsewhere. While it stays in
 * front it keeps checking for follows from other devices. The phone and car do the same.
 */
@Singleton
class TvAppLifecycleObserver @Inject constructor(
    private val settings: Settings,
    private val supabaseClient: SupabaseClient,
    private val podcastManager: PodcastManager,
    private val positionSync: PodHopperPositionSync,
    private val subscriptionSync: PodHopperSubscriptionSync,
) : DefaultLifecycleObserver {

    private var wasInBackground = false

    fun setup() {
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
    }

    override fun onStart(owner: LifecycleOwner) {
        super.onStart(owner)
        if (!supabaseClient.isLoggedIn()) {
            return
        }
        positionSync.reconcileNowPlaying()
        subscriptionSync.startPeriodicSync()
        if (wasInBackground) {
            wasInBackground = false
            refreshPodcastsIfRequired()
        }
    }

    override fun onStop(owner: LifecycleOwner) {
        super.onStop(owner)
        wasInBackground = true
        subscriptionSync.stopPeriodicSync()
    }

    // The app refreshes when it starts. This covers a TV app left in memory for days.
    private fun refreshPodcastsIfRequired() {
        val sinceLastRefresh = System.currentTimeMillis() - settings.getLastRefreshTime()
        if (sinceLastRefresh > MIN_TIME_BETWEEN_REFRESHES.inWholeMilliseconds) {
            podcastManager.refreshPodcasts("tv - return to app")
        }
    }

    private companion object {
        val MIN_TIME_BETWEEN_REFRESHES = 1.minutes
    }
}
