package au.com.shiftyjelly.pocketcasts.discover

import au.com.shiftyjelly.pocketcasts.component.TvPodcastArtwork
import au.com.shiftyjelly.pocketcasts.models.entity.BaseEpisode

/** One horizontal row on the TV Home screen. */
sealed interface TvDiscoverRow {
    val id: String
    val title: String

    data class Podcasts(
        override val id: String,
        override val title: String,
        val podcasts: List<TvDiscoverPodcast>,
    ) : TvDiscoverRow

    data class Episodes(
        override val id: String,
        override val title: String,
        val episodes: List<TvDiscoverEpisode>,
        val progressCardStyle: TvProgressCardStyle? = null,
    ) : TvDiscoverRow

    /** A row that could not be loaded. Shown with a Try again button. */
    data class Failed(
        override val id: String,
        override val title: String,
    ) : TvDiscoverRow
}

enum class TvProgressCardStyle {
    Resume,
    Queue,
}

/**
 * A podcast tile. Either a podcast already stored on this TV, addressed by its [uuid], or an entry
 * from Apple's top chart that is not stored yet. A chart entry carries its own picture address
 * and the [lookupUrl] that finds its feed, and its [uuid] is only a key for the row.
 */
data class TvDiscoverPodcast(
    val uuid: String,
    val title: String,
    val author: String,
    val imageUrl: String? = null,
    val lookupUrl: String? = null,
) {
    val artworkUrl: String = imageUrl?.takeIf { it.isNotBlank() } ?: TvPodcastArtwork.url(uuid)
}

/** An episode tile. [episode] is the stored episode behind a Keep Listening or Up Next card. */
data class TvDiscoverEpisode(
    val episodeUuid: String,
    val episodeTitle: String,
    val podcastUuid: String,
    val podcastTitle: String,
    val episode: BaseEpisode? = null,
) {
    val podcastArtworkUrl: String = TvPodcastArtwork.url(podcastUuid)
}
