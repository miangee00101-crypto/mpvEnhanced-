package app.marlboroadvance.mpvex.metadata.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkRequest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.concurrent.TimeUnit

/**
 * Chunk 12 — enqueues/cancels [LibrarySyncWorker] as a unique periodic work
 * item. Called from App.kt on every process start (so a setting saved while
 * the app was killed still takes effect) and from
 * SyncPreferencesScreen whenever the toggle/interval/network-mode changes.
 *
 * The Constraints network type here is intentionally just CONNECTED, not a
 * per-mode constraint — see the class doc on [LibrarySyncWorker] for why the
 * actual Wi-Fi/mobile/both check happens inside doWork() instead.
 */
object LibrarySyncScheduler {
  private const val UNIQUE_WORK_NAME = "library_background_sync"
  private const val MANUAL_WORK_NAME = "library_manual_sync"
  private const val MIN_INTERVAL_HOURS = 1L

  private val networkConstraints =
    Constraints.Builder()
      .setRequiredNetworkType(NetworkType.CONNECTED)
      .build()

  fun applyFromPreferences(
    context: Context,
    enabled: Boolean,
    intervalHours: Int,
  ) {
    if (!enabled) {
      cancel(context)
      return
    }
    schedule(context, intervalHours)
  }

  /**
   * Chunk 12 follow-up — "Sync Now" button on the Sync Status screen. Runs
   * the same worker as a one-off, through WorkManager rather than a direct
   * coroutine call from the ViewModel, so it survives the screen (and its
   * viewModelScope) being torn down mid-scan if the user backs out.
   * REPLACE, not KEEP — tapping the button again while one is already
   * running is meant to restart it, not queue a second one behind it.
   */
  fun triggerManualSync(context: Context) {
    val request =
      OneTimeWorkRequestBuilder<LibrarySyncWorker>()
        .setConstraints(networkConstraints)
        .build()

    WorkManager.getInstance(context).enqueueUniqueWork(
      MANUAL_WORK_NAME,
      ExistingWorkPolicy.REPLACE,
      request,
    )
  }

  /** True while a manually-triggered sync is enqueued or actively running. */
  fun isManualSyncRunning(context: Context): Flow<Boolean> =
    WorkManager.getInstance(context)
      .getWorkInfosForUniqueWorkFlow(MANUAL_WORK_NAME)
      .map { infos -> infos.any { it.state == WorkInfo.State.RUNNING || it.state == WorkInfo.State.ENQUEUED } }

  private fun schedule(
    context: Context,
    intervalHours: Int,
  ) {
    val safeInterval = intervalHours.toLong().coerceAtLeast(MIN_INTERVAL_HOURS)

    val request =
      PeriodicWorkRequestBuilder<LibrarySyncWorker>(safeInterval, TimeUnit.HOURS)
        .setConstraints(networkConstraints)
        .setBackoffCriteria(BackoffPolicy.LINEAR, WorkRequest.MIN_BACKOFF_MILLIS, TimeUnit.MILLISECONDS)
        .build()

    WorkManager.getInstance(context).enqueueUniquePeriodicWork(
      UNIQUE_WORK_NAME,
      // UPDATE keeps the existing schedule's queued/running instance alive
      // and just swaps constraints/interval for the *next* run, instead of
      // REPLACE which would cancel and restart the cadence from zero every
      // time the user opens the sync settings screen.
      ExistingPeriodicWorkPolicy.UPDATE,
      request,
    )
  }

  private fun cancel(context: Context) {
    WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME)
  }
}
