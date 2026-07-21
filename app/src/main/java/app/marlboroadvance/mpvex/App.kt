package app.marlboroadvance.mpvex

import android.app.Application
import app.marlboroadvance.mpvex.database.repository.VideoMetadataCacheRepository
import app.marlboroadvance.mpvex.di.DatabaseModule
import app.marlboroadvance.mpvex.di.FileManagerModule
import app.marlboroadvance.mpvex.di.PreferencesModule
import app.marlboroadvance.mpvex.metadata.di.MetadataModule
import app.marlboroadvance.mpvex.metadata.image.TmdbImageCompressionInterceptor
import app.marlboroadvance.mpvex.metadata.sync.LibrarySyncScheduler
import app.marlboroadvance.mpvex.preferences.MetadataPreferences
import app.marlboroadvance.mpvex.subtitles.di.SubtitlesModule
import app.marlboroadvance.mpvex.presentation.crash.CrashActivity
import app.marlboroadvance.mpvex.presentation.crash.GlobalExceptionHandler
import coil.ImageLoader
import coil.ImageLoaderFactory
import `is`.xyz.mpv.FastThumbnails
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import org.koin.android.ext.android.inject
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.core.annotation.KoinExperimentalAPI

@OptIn(KoinExperimentalAPI::class)
class App : Application(), ImageLoaderFactory {
  private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private val metadataCache: VideoMetadataCacheRepository by inject()
  private val metadataPreferences: MetadataPreferences by inject()

  override fun onCreate() {
    super.onCreate()

    // Initialize Koin
    startKoin {
      androidContext(this@App)
      modules(
        PreferencesModule,
        DatabaseModule,
        FileManagerModule,
        MetadataModule,
        SubtitlesModule,
        app.marlboroadvance.mpvex.di.domainModule,
      )
    }

    Thread.setDefaultUncaughtExceptionHandler(GlobalExceptionHandler(applicationContext, CrashActivity::class.java))

    FastThumbnails.initialize(this)

    // Re-apply the background sync schedule on every process start (chunk
    // 12) — WorkManager persists the enqueued work across app restarts on
    // its own, but this covers the case where the setting was flipped
    // while the process was dead and picked up a stale request otherwise,
    // plus device reboots, which clear all scheduled WorkManager jobs.
    LibrarySyncScheduler.applyFromPreferences(
      context = this,
      enabled = metadataPreferences.backgroundSyncEnabled.get(),
      intervalHours = metadataPreferences.backgroundSyncIntervalHours.get(),
    )

    // Perform cache maintenance on app startup (non-blocking)
    applicationScope.launch {
      runCatching {
        metadataCache.performMaintenance()
      }
    }
  }

  /**
   * Custom Coil setup (chunk 15) so backdrop/still fetches get recompressed
   * before Coil's disk cache persists them — see
   * [TmdbImageCompressionInterceptor]. Everything else (memory cache, disk
   * cache size/location) stays on Coil's defaults; CacheRepository's
   * "Clear Cache" already goes through `context.imageLoader.diskCache`,
   * which resolves to this loader automatically once it's the registered
   * ImageLoaderFactory, so no changes were needed there.
   */
  override fun newImageLoader(): ImageLoader {
    val okHttpClient = OkHttpClient.Builder()
      .addInterceptor(TmdbImageCompressionInterceptor())
      .build()

    return ImageLoader.Builder(this)
      .okHttpClient(okHttpClient)
      .build()
  }
}
