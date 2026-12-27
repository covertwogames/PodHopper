package au.com.shiftyjelly.pocketcasts.repositories.refresh

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.SystemClock
import android.text.TextUtils
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.text.HtmlCompat
import androidx.work.ListenableWorker
import au.com.shiftyjelly.pocketcasts.analytics.SourceView
import au.com.shiftyjelly.pocketcasts.deeplink.ShowEpisodeDeepLink
import au.com.shiftyjelly.pocketcasts.localization.BuildConfig
import au.com.shiftyjelly.pocketcasts.models.db.AppDatabase
import au.com.shiftyjelly.pocketcasts.models.entity.Podcast
import au.com.shiftyjelly.pocketcasts.models.entity.Podcast.AutoAddUpNext
import au.com.shiftyjelly.pocketcasts.models.entity.PodcastEpisode
import au.com.shiftyjelly.pocketcasts.models.to.RefreshState
import au.com.shiftyjelly.pocketcasts.models.type.EpisodeViewSource
import au.com.shiftyjelly.pocketcasts.preferences.Settings
import au.com.shiftyjelly.pocketcasts.preferences.model.NewEpisodeNotificationAction
import au.com.shiftyjelly.pocketcasts.repositories.R
import au.com.shiftyjelly.pocketcasts.repositories.download.AutoDownloadEpisodeProvider
import au.com.shiftyjelly.pocketcasts.repositories.download.DownloadQueue
import au.com.shiftyjelly.pocketcasts.repositories.download.DownloadType
import au.com.shiftyjelly.pocketcasts.repositories.file.FileStorage
import au.com.shiftyjelly.pocketcasts.repositories.images.PocketCastsImageRequestFactory
import au.com.shiftyjelly.pocketcasts.repositories.podhopper.PodHopperPositionSync
import au.com.shiftyjelly.pocketcasts.repositories.notification.NotificationHelper
import au.com.shiftyjelly.pocketcasts.repositories.notification.NotificationOpenReceiverActivity
import au.com.shiftyjelly.pocketcasts.repositories.playback.PlaybackManager
import au.com.shiftyjelly.pocketcasts.repositories.podcast.EpisodeManager
import au.com.shiftyjelly.pocketcasts.repositories.podcast.FolderManager
import au.com.shiftyjelly.pocketcasts.repositories.podcast.PodcastManager
import au.com.shiftyjelly.pocketcasts.repositories.podcast.UserEpisodeManager
import au.com.shiftyjelly.pocketcasts.repositories.ratings.RatingsManager
import au.com.shiftyjelly.pocketcasts.repositories.subscription.SubscriptionManager
import au.com.shiftyjelly.pocketcasts.repositories.sync.NotificationBroadcastReceiver
import au.com.shiftyjelly.pocketcasts.repositories.sync.SyncManager
import au.com.shiftyjelly.pocketcasts.repositories.user.StatsManager
import au.com.shiftyjelly.pocketcasts.repositories.user.UserManager
import au.com.shiftyjelly.pocketcasts.servers.RefreshResponse
import au.com.shiftyjelly.pocketcasts.servers.ServiceManager
import au.com.shiftyjelly.pocketcasts.servers.sync.exception.RefreshTokenExpiredException
import au.com.shiftyjelly.pocketcasts.utils.AppPlatform
import au.com.shiftyjelly.pocketcasts.utils.Network
import au.com.shiftyjelly.pocketcasts.utils.Util
import au.com.shiftyjelly.pocketcasts.utils.log.LogBuffer
import coil3.executeBlocking
import coil3.imageLoader
import coil3.toBitmap
import dagger.hilt.EntryPoint
import dagger.hilt.EntryPoints
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.util.Date
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTime
import kotlinx.coroutines.runBlocking
import timber.log.Timber
import au.com.shiftyjelly.pocketcasts.images.R as IR
import au.com.shiftyjelly.pocketcasts.localization.R as LR

class RefreshPodcastsThread(
    private val context: Context,
    private val runNow: Boolean,
) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface RefreshPodcastsThreadEntryPoint {
        fun serviceManager(): ServiceManager
        fun feedRefresher(): FeedRefreshManager
        fun podcastManager(): PodcastManager
        fun statsManager(): StatsManager
        fun fileStorage(): FileStorage
        fun userEpisodeManager(): UserEpisodeManager
        fun subscriptionManager(): SubscriptionManager
        fun folderManager(): FolderManager
        fun settings(): Settings
        fun playbackManager(): PlaybackManager
        fun episodeManager(): EpisodeManager
        fun autoDownloadProvider(): AutoDownloadEpisodeProvider
        fun downloadQueue(): DownloadQueue
        fun notificationHelper(): NotificationHelper
        fun userManager(): UserManager
        fun syncManager(): SyncManager
        fun ratingsManager(): RatingsManager
        fun appDatabase(): AppDatabase
        fun podHopperPositionSync(): PodHopperPositionSync
    }

    @Volatile
    private var taskHasBeenCancelled = false

    private fun isAllowedToRun(runNow: Boolean = false): Boolean {
        val now = System.currentTimeMillis()
        return now > lastRefreshAllowedTime + if (runNow) THROTTLE_RUN_NOW_MS else THROTTLE_PERIODIC_MS
    }

    fun getEntryPoint(): RefreshPodcastsThreadEntryPoint {
        return EntryPoints.get(context.applicationContext, RefreshPodcastsThreadEntryPoint::class.java)
    }

    fun run(): ListenableWorker.Result {
        val entryPoint = getEntryPoint()
        try {
            val settings = entryPoint.settings()

            settings.setRefreshState(RefreshState.Refreshing)

            if (taskHasBeenCancelled) {
                LogBuffer.i(LogBuffer.TAG_BACKGROUND_TASKS, "Not refreshing as task cancelled")
                refreshFailedOrCancelled("Not refreshing as task cancelled")
                return ListenableWorker.Result.success()
            }

            if (!Network.isConnected(context)) {
                LogBuffer.i(LogBuffer.TAG_BACKGROUND_TASKS, "Not refreshing as internet not connected")
                refreshFailedOrCancelled("Not refreshing as internet not connected")
                return ListenableWorker.Result.retry()
            }

            if (!isAllowedToRun(runNow)) {
                LogBuffer.i(LogBuffer.TAG_BACKGROUND_TASKS, "Not refreshing as too soon")
                try {
                    // sleep for half a second to give the user a feeling of "oh the app is refreshing"
                    Thread.sleep(500)
                } catch (_: InterruptedException) {
                }

                dispatchCurrentRefreshedState()
                return ListenableWorker.Result.success()
            }
            lastRefreshAllowedTime = System.currentTimeMillis()

            refresh()

            return ListenableWorker.Result.success()
        } catch (e: Exception) {
            Timber.e(e)
            LogBuffer.e(LogBuffer.TAG_BACKGROUND_TASKS, e, "Refresh failed")

            if (e is RefreshTokenExpiredException) {
                LogBuffer.e(LogBuffer.TAG_BACKGROUND_TASKS, "Signed out user because the refresh token has expired.")

                val userManager = entryPoint.userManager()
                val playbackManager = entryPoint.playbackManager()
                userManager.signOut(playbackManager, wasInitiatedByUser = false)
            } else {
                refreshFailedOrCancelled(e.message ?: "Unknown error")
            }

            return ListenableWorker.Result.failure()
        } catch (e: OutOfMemoryError) {
            // PodHopper: a refresh that runs out of memory used to take the whole app down, and
            // because the last refresh time is only saved on success, the next app open ran the same
            // refresh and crashed again. Fail this refresh instead; everything it held is released.
            LogBuffer.e(LogBuffer.TAG_BACKGROUND_TASKS, e, "Refresh failed: out of memory")
            refreshFailedOrCancelled("Out of memory")
            return ListenableWorker.Result.failure()
        }
    }

    fun cancelExecution() {
        taskHasBeenCancelled = true
    }

    /** REFRESH  */
    private fun refresh() {
        val entryPoint = getEntryPoint()
        val podcastManager = entryPoint.podcastManager()
        val feedRefresher = entryPoint.feedRefresher()
        val podcasts = podcastManager.findSubscribedBlocking()
        val startTime = SystemClock.elapsedRealtime()
        // PodHopper: refresh by re-parsing each subscribed feed on-device, no Pocket Casts server.
        // On the watch, feeds are read one at a time and a batch at a time, keeping only episodes
        // not already stored, because reading every feed whole at once does not fit in a watch's
        // memory. Phone and car read whole feeds a few at a time, and each feed keeps only its
        // episodes that are not already stored as soon as it finishes, so memory never holds every
        // episode of every changed feed at once (for example right after a big podcast import).
        val episodeDao = entryPoint.appDatabase().episodeDao()
        val response = if (Util.isWearOs(context)) {
            feedRefresher.refreshPodcastsStreaming(podcasts) { uuids ->
                runBlocking { episodeDao.findByUuids(uuids) }.mapTo(HashSet()) { it.uuid }
            }
        } else {
            feedRefresher.refreshPodcastsLocally(podcasts) { podcastUuid ->
                episodeDao.findByPodcastUuid(podcastUuid).toHashSet()
            }
        }
        val elapsedTime = String.format("%d ms", SystemClock.elapsedRealtime() - startTime)
        LogBuffer.i(LogBuffer.TAG_BACKGROUND_TASKS, "Refresh - podcasts parsed locally - $elapsedTime")
        processRefreshResponse(response)
    }

    private fun processRefreshResponse(result: RefreshResponse?) {
        if (taskHasBeenCancelled) {
            refreshFailedOrCancelled("Not refreshing as task cancelled (2)")
            LogBuffer.i(LogBuffer.TAG_BACKGROUND_TASKS, "Not refreshing as task cancelled (2)")
            return
        }

        val entryPoint = getEntryPoint()
        val podcastManager = entryPoint.podcastManager()
        val playbackManager = entryPoint.playbackManager()
        val episodeManager = entryPoint.episodeManager()
        val autoDownloadProvider = entryPoint.autoDownloadProvider()
        val downloadQueue = entryPoint.downloadQueue()
        val settings = entryPoint.settings()
        val notificationHelper = entryPoint.notificationHelper()

        val emptyResponse = result == null
        val notificationLastSeen = getNotificationLastSeen(entryPoint.settings())
        val addedEpisodes = updatePodcasts(result)

        // PodHopper: remember each downloaded feed's version markers only now that its new episodes
        // are stored, so a refresh cut short never makes the next one skip episodes it did not save.
        if (result != null) {
            entryPoint.feedRefresher().commitFeedValidators(result)
        }

        val syncRefreshState = sync()

        addNewEpisodesToUpNext(addedEpisodes.episodesToAddToUpNext)

        if (!emptyResponse) {
            val autoArchiveDuration = measureTime {
                episodeManager.checkForEpisodesToAutoArchiveBlocking(playbackManager, podcastManager)
            }
            LogBuffer.i(LogBuffer.TAG_BACKGROUND_TASKS, "Refresh - auto archive check - $autoArchiveDuration")

            val unusedPodcastsDuration = measureTime {
                podcastManager.checkForUnusedPodcastsBlocking(playbackManager)
            }
            LogBuffer.i(LogBuffer.TAG_BACKGROUND_TASKS, "Refresh - unsued podcasts check - $unusedPodcastsDuration")

            val notificationsDuration = measureTime {
                updateNotifications(notificationLastSeen, settings, podcastManager, episodeManager, notificationHelper, context)
            }
            LogBuffer.i(LogBuffer.TAG_BACKGROUND_TASKS, "Refresh - notifications check - $notificationsDuration")
        }

        val autoDownloadDuration = measureTime {
            for (uuid in addedEpisodes.episodeUuidsAdded) {
                LogBuffer.i(LogBuffer.TAG_BACKGROUND_TASKS, "New podcast episode received: $uuid")
            }
            // PodHopper: the car is streaming only. Android Automotive's Car Watchdog meters the
            // bytes an app writes to flash each day and disables apps that exceed their allowance,
            // removing them from the launcher, and speculative downloads are exactly the
            // discretionary writes that would spend that allowance on episodes nobody plays. The
            // block is here rather than only in the car's settings so that a per-podcast flag left
            // behind by an earlier build cannot start downloads on its own.
            // The TV app streams only as well: it has no downloads screen and no way to manage them.
            if (Util.isAutomotive(context) || Util.isTv(context)) {
                LogBuffer.i(LogBuffer.TAG_BACKGROUND_TASKS, "Auto download skipped: this device streams only")
            } else {
                val episodes = runBlocking {
                    // PodHopper: give recently failed automatic downloads another chance before
                    // choosing what to download. The enqueue path skips any episode whose download
                    // previously failed and never expires that, so one bad moment (a VPN, hotel
                    // wifi, a dropped connection) disqualified an episode from auto download for
                    // good. Clearing the flag is the whole fix: the selector below and the user's
                    // own limits and constraints still decide what actually downloads, so nothing
                    // is queued here that would not have been queued anyway.
                    val cleared = episodeManager.clearRetryableDownloadErrors()
                    if (cleared > 0) {
                        LogBuffer.i(LogBuffer.TAG_BACKGROUND_TASKS, "Auto download: cleared $cleared recently failed download(s) to retry")
                    }
                    autoDownloadProvider.getAll(addedEpisodes.episodeUuidsAdded)
                }
                downloadQueue.enqueueAll(episodes, DownloadType.Automatic(bypassAutoDownloadStatus = false), SourceView.AUTO_DOWNLOAD)
            }
        }
        LogBuffer.i(LogBuffer.TAG_BACKGROUND_TASKS, "Refresh - auto download check - $autoDownloadDuration")

        if (syncRefreshState is RefreshState.Failed) {
            settings.setRefreshState(syncRefreshState)
        } else {
            settings.setRefreshState(RefreshState.Success(Date(System.currentTimeMillis())))
            // PodHopper: piggyback the cross-device sync on every successful refresh. Playlists
            // and badge counts recompute against fresh played and position state at the same
            // moment new episodes arrive, and parked positions for episodes this refresh just
            // brought in get applied. Fire-and-forget with its own throttle, so it never slows
            // the refresh down or hammers the backend on refresh bursts.
            entryPoint.podHopperPositionSync().fullSync()
        }
    }

    private fun sync(): RefreshState {
        // PodHopper: there is no Pocket Casts account sync. New episodes are refreshed on-device by
        // re-parsing each subscribed feed (see refresh()), and subscriptions and playback positions
        // sync through Supabase, so there is nothing to sync against a server here.
        return RefreshState.Success(Date())
    }

    private fun refreshFailedOrCancelled(message: String) {
        getEntryPoint().settings().setRefreshState(RefreshState.Failed(message))
    }

    private fun dispatchCurrentRefreshedState() {
        val settings = getEntryPoint().settings()
        settings.setRefreshState(settings.getLastSuccessRefreshState() ?: RefreshState.Never)
    }

    private data class AddedEpisodes(val episodeUuidsAdded: List<String>, val episodesToAddToUpNext: List<Pair<AutoAddUpNext, PodcastEpisode>>)

    private fun updatePodcasts(result: RefreshResponse?): AddedEpisodes {
        if (result == null) {
            return AddedEpisodes(emptyList(), emptyList())
        }

        val entryPoint = getEntryPoint()
        val podcastManager = entryPoint.podcastManager()
        val episodeManager = entryPoint.episodeManager()

        var newEpisodeCount = 0

        val episodesToAddToUpNext = ArrayList<Pair<AutoAddUpNext, PodcastEpisode>>()
        val episodeUuidsAdded = ArrayList<String>()

        for (podcastUuid in result.getPodcastsWithUpdates()) {
            val podcast = podcastManager.findPodcastByUuidBlocking(podcastUuid) ?: continue
            var episodes = result.getUpdatesForPodcast(podcastUuid)
            // PodHopper: every refresh (phone, car and watch) passes only the episodes not already
            // stored, plus the feed's total episode count, so decisions that depend on the feed's size
            // see the whole feed, exactly as before. The list size is only a fallback.
            val feedEpisodeCount = result.getTotalEpisodeCount(podcastUuid) ?: episodes?.size ?: 0
            if (episodes == null || feedEpisodeCount == 0) {
                continue // no updates
            }

            // only download the meta data for this episode for the first 10 episodes, after that we'd overwhelm the users phone
            val downloadMetaData = !podcast.isAutoDownloadNewEpisodes && (feedEpisodeCount + newEpisodeCount < 10)
            val addedDate = Date()
            for (episode in episodes) {
                episode.addedDate = addedDate
            }
            episodes = episodeManager.addBlocking(episodes, podcast.uuid, downloadMetaData)

            if (episodes.isEmpty()) {
                // the server returned episodes, but none were added to the database. Update the podcast when it doesn't have the latest episode information.
                if (podcast.latestEpisodeUuid == null) {
                    podcastManager.updatePodcastLatestEpisodeBlocking(podcast)
                }
            } else {
                // we now have some new episodes, update the latest episode uuid on the podcast row
                podcastManager.updateLatestEpisodeBlocking(podcast, episodes[0])
                for ((uuid) in episodes) {
                    episodeUuidsAdded.add(uuid)
                }

                // prepare to add to up next
                when (podcast.autoAddToUpNext) {
                    AutoAddUpNext.OFF -> {}
                    AutoAddUpNext.PLAY_LAST -> episodesToAddToUpNext.addAll(episodes.map { Pair(AutoAddUpNext.PLAY_LAST, it) })
                    AutoAddUpNext.PLAY_NEXT -> episodesToAddToUpNext.addAll(episodes.map { Pair(AutoAddUpNext.PLAY_NEXT, it) })
                }
            }

            newEpisodeCount += episodes.size
        }

        return AddedEpisodes(episodeUuidsAdded, episodesToAddToUpNext)
    }

    private fun addNewEpisodesToUpNext(episodesToAddToUpNext: List<Pair<AutoAddUpNext, PodcastEpisode>>) {
        if (episodesToAddToUpNext.isEmpty()) {
            return
        }

        val entryPoint = getEntryPoint()
        val playbackManager = entryPoint.playbackManager()
        val episodeManager = entryPoint.episodeManager()

        // Because we may not have refreshed for a while, we collect all the auto add to up next episodes
        // and run through them one by one sorted by their publish date. They are added to up next as if the action
        // was run right as they were published magically
        runBlocking {
            val alreadyProcessedEpisodes = episodeManager.findEpisodesByUuids(episodesToAddToUpNext.map { it.second.uuid })
                .filter { it.isFinished || it.isArchived }
                .map { it.uuid }

            playbackManager.addEpisodes(
                episodesToAddToUpNext.filter { !alreadyProcessedEpisodes.contains(it.second.uuid) },
            )
        }
    }

    private fun getNotificationLastSeen(settings: Settings): Date {
        var lastSeen = settings.getNotificationLastSeen()
        if (lastSeen != null) {
            return lastSeen
        }
        // if no last seen date set to now so we don't get all the notifications
        lastSeen = Date()
        settings.setNotificationLastSeen(lastSeen)

        return lastSeen
    }

    companion object {

        private const val GROUP_NEW_EPISODES = "group_new_episodes"

        private val THROTTLE_RUN_NOW_MS: Long = if (BuildConfig.DEBUG) 0 else 15.seconds.inWholeMilliseconds
        private val THROTTLE_PERIODIC_MS: Long = if (BuildConfig.DEBUG) 0 else 5.minutes.inWholeMilliseconds
        private var lastRefreshAllowedTime: Long = -10000

        fun clearLastRefreshTime() {
            lastRefreshAllowedTime = -10000
        }

        fun updateNotifications(lastSeen: Date?, settings: Settings, podcastManager: PodcastManager, episodeManager: EpisodeManager, notificationHelper: NotificationHelper, context: Context) {
            if (lastSeen == null) {
                return
            }

            settings.setNotificationLastSeenToNow()

            val podcastsShowingNotifications = podcastManager.countNotificationsOnBlocking()
            if (podcastsShowingNotifications == 0) {
                return
            }

            val intentId = 675578

            try {
                val notificationsEpisodeAndPodcast = ArrayList<Pair<PodcastEpisode, Podcast>>()

                val episodes = episodeManager.findNotificationEpisodesBlocking(lastSeen)
                for (episode in episodes) {
                    val podcast = podcastManager.findPodcastByUuidBlocking(episode.podcastUuid) ?: continue
                    notificationsEpisodeAndPodcast.add(Pair(episode, podcast))
                }

                if (notificationsEpisodeAndPodcast.isEmpty()) {
                    return
                }

                // order by published date
                notificationsEpisodeAndPodcast.sortWith { episodePodcastOne, episodePodcastTwo ->
                    val (_, _, publishedDate) = episodePodcastOne.first
                    val (_, _, publishedDate1) = episodePodcastTwo.first
                    publishedDate1.compareTo(publishedDate)
                }

                val isGroup = notificationsEpisodeAndPodcast.size > 1

                if (isGroup) {
                    var firstPodcastUuid: String? = null
                    val notificationLines = ArrayList<CharSequence>()

                    for (episodePodcast in notificationsEpisodeAndPodcast) {
                        val (uuid, _, _, title) = episodePodcast.second
                        val (_, _, _, title1) = episodePodcast.first
                        // create the summary notification text lines
                        notificationLines.add(formatNotificationLine(title, title1, context))
                        // remember the first and last podcast for the artwork on phone and wearshowSummaryNotification
                        if (firstPodcastUuid == null) {
                            firstPodcastUuid = uuid
                        }
                    }

                    // phone summary notifications display the first podcast icon but wear summary shows the last podcast notification
                    showSummaryNotification(notificationLines, notificationsEpisodeAndPodcast.size, firstPodcastUuid, intentId, settings, podcastManager, notificationHelper, context)
                }

                for (i in notificationsEpisodeAndPodcast.indices) {
                    val episodePodcast = notificationsEpisodeAndPodcast[i]
                    showEpisodeNotification(episodePodcast.second, episodePodcast.first, i, intentId, isGroup, notificationHelper, settings, context)
                }
            } catch (e: Exception) {
                Timber.e(e)
            }
        }

        @Suppress("NAME_SHADOWING", "DEPRECATION")
        private fun showEpisodeNotification(
            podcast: Podcast,
            episode: PodcastEpisode,
            episodeIndex: Int,
            intentId: Int,
            isGroupNotification: Boolean,
            notificationHelper: NotificationHelper,
            settings: Settings,
            context: Context,
        ) {
            // order by published date on Google Wear devices
            val sortKey = String.format("%04d", episodeIndex)
            var intentId = intentId
            val manager = NotificationManagerCompat.from(context)
            val showEpisodeDeepLink = ShowEpisodeDeepLink(
                episodeUuid = episode.uuid,
                podcastUuid = podcast.uuid,
                sourceView = EpisodeViewSource.NOTIFICATION.key,
                autoPlay = false,
            )

            val intent = showEpisodeDeepLink.toIntent(context).apply {
                action += System.currentTimeMillis() + intentId
            }
            val pendingIntent = if (Util.getAppPlatform(context) == AppPlatform.Phone) {
                PendingIntent.getActivity(context, intentId, NotificationOpenReceiverActivity.toEpisodeIntentRelay(context, intent), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            } else {
                PendingIntent.getActivity(context, intentId, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            }
            intentId += 1

            val notificationTag = if (isGroupNotification) {
                NotificationBroadcastReceiver.NOTIFICATION_TAG_NEW_EPISODES_PREFIX + episode.uuid
            } else {
                NotificationBroadcastReceiver.NOTIFICATION_TAG_NEW_EPISODES_PRIMARY
            }

            val userActions = settings.newEpisodeNotificationActions.value

            val phoneActions = mutableListOf<NotificationCompat.Action>()
            val wearActions = mutableListOf<NotificationCompat.Action>()

            for (action in NewEpisodeNotificationAction.entries) {
                if (userActions.contains(action)) {
                    intentId++
                    val label = context.resources.getString(action.labelId)
                    val playIntent = buildNotificationIntent(intentId, action.notificationAction, episode, notificationTag, context)
                    phoneActions.add(NotificationCompat.Action(action.drawableId, label, playIntent))
                    wearActions.add(NotificationCompat.Action(action.largeDrawableId, label, playIntent))
                }
            }

            val color = ContextCompat.getColor(context, R.color.notification_color)

            var builder = notificationHelper.episodeNotificationChannelBuilder()
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setContentTitle(podcast.title)
                .setContentText(episode.title)
                .setSmallIcon(IR.drawable.notification)
                .setAutoCancel(true)
                .setColor(color)
                .setOnlyAlertOnce(true)
                .setSortKey(sortKey)
                .setContentIntent(pendingIntent)

            if (phoneActions.size > 0) {
                builder = builder.addAction(phoneActions[0])
            }
            if (phoneActions.size > 1) {
                builder = builder.addAction(phoneActions[1])
            }

            if (phoneActions.size > 2) {
                builder = builder.addAction(phoneActions[2])
            }

            if (isGroupNotification) {
                builder.setGroup(GROUP_NEW_EPISODES)
            } else {
                // don't set the delete intent if grouping the notifications as it won't fire the group intent
                val deletePendingIntent = getDeletePendingIntent(context)
                builder.setDeleteIntent(deletePendingIntent)
            }

            var wearableExtender = NotificationCompat.WearableExtender().clearActions()
            for (action in wearActions) {
                wearableExtender = wearableExtender.addAction(action)
            }
            builder.extend(wearableExtender)

            val bitmap = getEpisodeNotificationBitmap(episode, settings, context)
            if (bitmap != null) {
                builder.setLargeIcon(bitmap)
            }

            val notification = builder.build()

            // Add sound and vibrations
            if (!isGroupNotification) {
                val sound = settings.notificationSound.value.uri
                if (sound != null) {
                    notification.sound = sound
                }
                val isVibrateOn = settings.notificationVibrate.value.isNotificationVibrateOn(context)
                if (isVibrateOn) {
                    notification.defaults = notification.defaults or Notification.DEFAULT_VIBRATE
                }
            }

            if (ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
                manager.notify(notificationTag, NotificationBroadcastReceiver.NOTIFICATION_ID, notification)
            }
        }

        private fun buildNotificationIntent(intentId: Int, intentName: String, episode: PodcastEpisode, notificationTag: String, context: Context): PendingIntent {
            val intent = Intent(context, NotificationBroadcastReceiver::class.java)
            intent.action = (System.currentTimeMillis() + intentId).toString()
            intent.putExtra(NotificationBroadcastReceiver.INTENT_EXTRA_ACTION, intentName)
            intent.putExtra(NotificationBroadcastReceiver.INTENT_EXTRA_EPISODE_UUID, episode.uuid)
            intent.putExtra(NotificationBroadcastReceiver.INTENT_EXTRA_NOTIFICATION_TAG, notificationTag)
            return PendingIntent.getBroadcast(context, intentId, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }

        private fun getDeletePendingIntent(context: Context): PendingIntent {
            val deleteIntent = Intent(context, NotificationBroadcastReceiver::class.java)
            deleteIntent.action = NotificationBroadcastReceiver.INTENT_ACTION_NOTIFICATION_DELETED
            return PendingIntent.getBroadcast(context, 0, deleteIntent, PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }

        @Suppress("DEPRECATION")
        private fun showSummaryNotification(
            notificationLines: List<CharSequence>,
            episodeCounts: Int,
            firstPodcastUuid: String?,
            intentId: Int,
            settings: Settings,
            podcastManager: PodcastManager,
            notificationHelper: NotificationHelper,
            context: Context,
        ) {
            var intentIndex = intentId

            var artworkIcon: Bitmap? = null
            var wearBackground: Bitmap? = null

            if (firstPodcastUuid != null) {
                artworkIcon = getPodcastNotificationBitmap(firstPodcastUuid, podcastManager, context)
                wearBackground = getPodcastNotificationWearBitmap(firstPodcastUuid, podcastManager, context)
            }

            val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
                action = Settings.INTENT_OPEN_APP_NEW_EPISODES
            }
            val pendingIntent = if (Util.getAppPlatform(context) == AppPlatform.Phone && intent != null) {
                PendingIntent.getActivity(context, intentIndex, NotificationOpenReceiverActivity.toPodcastIntentRelay(context, intent), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            } else {
                PendingIntent.getActivity(context, intentIndex, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            }
            intentIndex += 1

            val inboxStyle = NotificationCompat.InboxStyle()
            for (line in notificationLines) {
                inboxStyle.addLine(line)
            }
            inboxStyle.setBigContentTitle("$episodeCounts new episode" + (if (episodeCounts == 1) "" else "s"))

            val deletePendingIntent = getDeletePendingIntent(context)

            val color = ContextCompat.getColor(context, R.color.notification_color)

            val summaryBuilder = notificationHelper.episodeNotificationChannelBuilder()
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setContentTitle("$episodeCounts new episode" + (if (episodeCounts == 1) "" else "s"))
                .setContentText(notificationLines[0])
                .setSmallIcon(IR.drawable.notification)
                .setStyle(inboxStyle)
                .setColor(color)
                .setDeleteIntent(deletePendingIntent)
                .setGroup(GROUP_NEW_EPISODES)
                .setGroupSummary(true)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(pendingIntent)

            if (artworkIcon != null) {
                summaryBuilder.setLargeIcon(artworkIcon)
            }
            if (wearBackground != null) {
                summaryBuilder.extend(NotificationCompat.WearableExtender().setBackground(wearBackground))
            }

            val summaryNotification = summaryBuilder.build()

            // Add sound and vibrations
            val sound = settings.notificationSound.value.uri
            if (sound != null) {
                summaryNotification.sound = sound
            }
            val isVibrateOn = settings.notificationVibrate.value.isNotificationVibrateOn(context)
            if (isVibrateOn) {
                summaryNotification.defaults = summaryNotification.defaults or Notification.DEFAULT_VIBRATE
            }

            val manager = NotificationManagerCompat.from(context)
            if (ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
                manager.notify(NotificationBroadcastReceiver.NOTIFICATION_TAG_NEW_EPISODES_PRIMARY, NotificationBroadcastReceiver.NOTIFICATION_ID, summaryNotification)
            }
        }

        private fun getPodcastNotificationWearBitmap(uuid: String?, podcastManager: PodcastManager, context: Context): Bitmap? {
            if (uuid == null) {
                return null
            }
            val podcast = podcastManager.findPodcastByUuidBlocking(uuid) ?: return null

            val imageRequest = PocketCastsImageRequestFactory(context, isDarkTheme = true, size = 400).create(podcast)
            return context.imageLoader.executeBlocking(imageRequest).image?.toBitmap()
        }

        private fun getPodcastNotificationBitmap(uuid: String?, podcastManager: PodcastManager, context: Context): Bitmap? {
            if (uuid == null) {
                return null
            }
            val podcast = podcastManager.findPodcastByUuidBlocking(uuid) ?: return null

            val resources = context.resources
            val width = resources.getDimension(android.R.dimen.notification_large_icon_width).toInt()

            val imageRequest = PocketCastsImageRequestFactory(context, isDarkTheme = true, size = width).create(podcast)
            return context.imageLoader.executeBlocking(imageRequest).image?.toBitmap()
        }

        private fun getEpisodeNotificationBitmap(episode: PodcastEpisode, settings: Settings, context: Context): Bitmap? {
            val resources = context.resources
            val width = resources.getDimension(android.R.dimen.notification_large_icon_width).toInt()

            val imageRequest = PocketCastsImageRequestFactory(context, isDarkTheme = true, size = width).create(episode, settings.artworkConfiguration.value.useEpisodeArtwork)
            return context.imageLoader.executeBlocking(imageRequest).image?.toBitmap()
        }

        private fun formatNotificationLine(podcastName: String?, episodeName: String?, context: Context): CharSequence {
            return HtmlCompat.fromHtml(
                context.resources.getString(
                    LR.string.podcast_notification_new_episode,
                    if (podcastName == null) "" else TextUtils.htmlEncode(podcastName),
                    if (episodeName == null) "" else TextUtils.htmlEncode(episodeName),
                ),
                HtmlCompat.FROM_HTML_MODE_COMPACT,
            )
        }
    }
}

private val NewEpisodeNotificationAction.notificationAction: String
    get() = when (this) {
        NewEpisodeNotificationAction.Play -> NotificationBroadcastReceiver.INTENT_ACTION_PLAY_EPISODE
        NewEpisodeNotificationAction.PlayNext -> NotificationBroadcastReceiver.INTENT_ACTION_PLAY_NEXT
        NewEpisodeNotificationAction.PlayLast -> NotificationBroadcastReceiver.INTENT_ACTION_PLAY_LAST
        NewEpisodeNotificationAction.Archive -> NotificationBroadcastReceiver.INTENT_ACTION_ARCHIVE
        NewEpisodeNotificationAction.Download -> NotificationBroadcastReceiver.INTENT_ACTION_DOWNLOAD_EPISODE
    }
