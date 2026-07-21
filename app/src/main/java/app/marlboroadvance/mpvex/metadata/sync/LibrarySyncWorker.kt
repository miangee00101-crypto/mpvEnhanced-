package app.marlboroadvance.mpvex.metadata.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.marlboroadvance.mpvex.metadata.scan.ScanRepository
import app.marlboroadvance.mpvex.preferences.MetadataPreferences
import app.marlboroadvance.mpvex.preferences.SyncNetworkMode
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * Chunk 12 — the actual background job. WorkManager's own network
 * [androidx.work.Constraints] only understands CONNECTED / UNMETERED /
 * METERED / NOT_ROAMING, so it can express "Wi-Fi only" (UNMETERED, close
 * enough — a metered Wi-Fi hotspot is the rare edge case) and "either"
 * (CONNECTED), but not "mobile only" — there's no native "cellular-only"
 * constraint. So we deliberately keep the WorkManager-level constraint
 * loose (CONNECTED, set in [LibrarySyncScheduler]) and do the real
 * wifi-vs-mobile check for all three modes ourselves in [doWork], against
 * whatever network is actually active at run time. That also means a
 * mode change in Settings takes effect on the *next* run without needing
 * to re-enqueue the work item.
 *
 * Doesn't take [ScanRepository]/[MetadataPreferences] as constructor
 * params — WorkManager's default factory instantiates workers via
 * reflection on (Context, WorkerParameters) only, so pulling dependencies
 * out of Koin inside the class (rather than via constructor injection)
 * avoids needing a custom WorkerFactory + Configuration.Provider wiring
 * in App.kt just for this one worker.
 */
class LibrarySyncWorker(
  context: Context,
  workerParams: WorkerParameters,
) : CoroutineWorker(context, workerParams),
  KoinComponent {
  private val scanRepository: ScanRepository by inject()
  private val metadataPreferences: MetadataPreferences by inject()

  override suspend fun doWork(): Result {
    if (metadataPreferences.libraryFolders.get().isEmpty()) {
      Log.i(TAG, "No library folders configured, skipping background sync")
      return Result.success()
    }

    val mode = SyncNetworkMode.fromValue(metadataPreferences.backgroundSyncNetworkMode.get())
    if (!isAllowedOnCurrentNetwork(mode)) {
      Log.i(TAG, "Current network doesn't satisfy sync preference \"${mode.label}\", retrying later")
      // retry() re-runs doWork() on WorkManager's own backoff schedule
      // rather than waiting for the next full periodic interval — cheap
      // since we bail out above before touching the network if folders
      // are unconfigured, and scanLibrary() itself is a no-op cost-wise
      // until it finds files to hit the network for.
      return Result.retry()
    }

    return runCatching { scanRepository.scanLibrary() }
      .fold(
        onSuccess = { Result.success() },
        onFailure = {
          Log.e(TAG, "Background library sync failed", it)
          Result.retry()
        },
      )
  }

  private fun isAllowedOnCurrentNetwork(mode: SyncNetworkMode): Boolean {
    val connectivityManager =
      applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        ?: return false
    val network = connectivityManager.activeNetwork ?: return false
    val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false

    val isWifi = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
      capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    val isMobile = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)

    return when (mode) {
      SyncNetworkMode.WIFI_ONLY -> isWifi
      SyncNetworkMode.MOBILE_ONLY -> isMobile
      SyncNetworkMode.BOTH -> isWifi || isMobile
    }
  }

  companion object {
    private const val TAG = "LibrarySyncWorker"
  }
}
