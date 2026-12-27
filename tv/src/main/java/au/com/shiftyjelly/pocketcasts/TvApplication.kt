package au.com.shiftyjelly.pocketcasts

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import au.com.shiftyjelly.pocketcasts.coroutines.di.ApplicationScope
import au.com.shiftyjelly.pocketcasts.preferences.Settings
import au.com.shiftyjelly.pocketcasts.repositories.jobs.VersionMigrationsWorker
import au.com.shiftyjelly.pocketcasts.repositories.notification.NotificationHelper
import au.com.shiftyjelly.pocketcasts.repositories.playback.PlaybackManager
import au.com.shiftyjelly.pocketcasts.repositories.playback.PlaybackServiceToggle
import au.com.shiftyjelly.pocketcasts.repositories.podhopper.PodHopperDevices
import au.com.shiftyjelly.pocketcasts.repositories.podhopper.PodHopperSyncWorker
import au.com.shiftyjelly.pocketcasts.repositories.refresh.RefreshPodcastsTask
import au.com.shiftyjelly.pocketcasts.utils.TimberDebugTree
import au.com.shiftyjelly.pocketcasts.utils.featureflag.FeatureFlag
import au.com.shiftyjelly.pocketcasts.utils.featureflag.FeatureProvider
import au.com.shiftyjelly.pocketcasts.utils.featureflag.providers.DefaultReleaseFeatureProvider
import au.com.shiftyjelly.pocketcasts.utils.featureflag.providers.PreferencesFeatureProvider
import au.com.shiftyjelly.pocketcasts.utils.log.LogBuffer
import au.com.shiftyjelly.pocketcasts.utils.log.RxJavaUncaughtExceptionHandling
import coil3.ImageLoader
import coil3.SingletonImageLoader
import com.squareup.moshi.Moshi
import dagger.hilt.android.HiltAndroidApp
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * PodHopper for Android TV. Starts the same shared pieces the phone, car and watch apps start:
 * playback, feed refresh, and the PodHopper sync and signed-in devices list. Nothing here reports
 * usage or crashes to anyone.
 */
@HiltAndroidApp
class TvApplication :
    Application(),
    Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory

    @Inject lateinit var moshi: Moshi

    @Inject lateinit var coilImageLoader: ImageLoader

    @Inject lateinit var playbackManager: PlaybackManager

    @Inject lateinit var notificationHelper: NotificationHelper

    @Inject lateinit var podHopperDevices: PodHopperDevices

    @Inject lateinit var settings: Settings

    @Inject lateinit var defaultReleaseFeatureProvider: DefaultReleaseFeatureProvider

    @Inject lateinit var preferencesFeatureProvider: PreferencesFeatureProvider

    @Inject lateinit var appLifecycleObserver: TvAppLifecycleObserver

    @Inject @ApplicationScope
    lateinit var applicationScope: CoroutineScope

    override fun onCreate() {
        super.onCreate()

        // The image loader that turns a podcast's id into the artwork stored from its feed. Every
        // screen resolves artwork through it, the same as on the phone, car and watch.
        SingletonImageLoader.setSafe { coilImageLoader }

        if (BuildConfig.DEBUG) {
            Timber.plant(TimberDebugTree())
        }
        RxJavaUncaughtExceptionHandling.setUp()
        setupLogging()
        setupFeatureFlags()

        // The playback service posts its notification on these channels. Creating them is
        // harmless to repeat.
        notificationHelper.setupNotificationChannels()
        PlaybackServiceToggle.ensureCorrectServiceEnabled(this)

        VersionMigrationsWorker.performMigrations(
            context = this,
            settings = settings,
            moshi = moshi,
        )

        applicationScope.launch(Dispatchers.Default) {
            // setup() also starts the Up Next queue, so nothing else may start it on TV.
            playbackManager.setup()
            RefreshPodcastsTask.runNow(this@TvApplication, applicationScope)
            RefreshPodcastsTask.scheduleOrCancel(this@TvApplication, settings)
        }

        // Positions, finished episodes and the queue from other devices, every few hours even
        // while the app is closed.
        PodHopperSyncWorker.schedulePeriodicWork(this)

        appLifecycleObserver.setup()

        // Keeps this TV on the account's list of signed-in devices, and clears the library stored
        // on it whenever it ends up signed out. Also runs that check once at every start.
        podHopperDevices.start()
    }

    private fun setupLogging() {
        LogBuffer.setup(File(filesDir, "logs").absolutePath)
        // Writes a crash into the app's own log file before the app closes. The log never leaves
        // the TV.
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                LogBuffer.e(LogBuffer.TAG_CRASH, throwable, "FATAL crash on thread ${thread.name}")
            } catch (ignored: Throwable) {
                // Never let logging get in the way of the crash itself.
            }
            previousHandler?.uncaughtException(thread, throwable)
        }
    }

    private fun setupFeatureFlags() {
        val providers: List<FeatureProvider> = if (BuildConfig.DEBUG || BuildConfig.IS_PROTOTYPE) {
            listOf(preferencesFeatureProvider)
        } else {
            listOf(defaultReleaseFeatureProvider)
        }
        FeatureFlag.initialize(providers)
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()
}
