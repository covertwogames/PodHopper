package au.com.shiftyjelly.pocketcasts.component

import au.com.shiftyjelly.pocketcasts.repositories.images.FeedArtworkInterceptor

/**
 * PodHopper: the address every TV screen uses to show a podcast's artwork from the podcast's id.
 *
 * It is not a web address. The app's image loader recognizes it and swaps in the artwork address
 * stored from the podcast's own feed, the same as on the phone, car and watch. A podcast that is
 * not stored on this TV yet (a chart or search result) has no stored artwork, so those are shown
 * from the picture address that came with the result instead.
 */
object TvPodcastArtwork {
    fun url(podcastUuid: String): String = FeedArtworkInterceptor.podcastArtworkUri(podcastUuid)
}
