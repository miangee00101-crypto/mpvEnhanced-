package app.marlboroadvance.mpvex.ui.browser.home

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.marlboroadvance.mpvex.database.dao.LibraryMatchStatusDao
import app.marlboroadvance.mpvex.database.entities.LibraryMatchStatus
import app.marlboroadvance.mpvex.database.entities.LibraryMatchStatusEntity
import app.marlboroadvance.mpvex.metadata.scan.ScanRepository
import app.marlboroadvance.mpvex.metadata.sync.LibrarySyncScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import org.koin.java.KoinJavaComponent.inject

/** Which bucket of the flat scanned list the Sync Status screen is showing. */
enum class SyncStatusFilter {
  ALL,
  SYNCED,
  NEEDS_RENAME,
}

data class SyncStatusUiState(
  val allEntries: List<LibraryMatchStatusEntity> = emptyList(),
  val filter: SyncStatusFilter = SyncStatusFilter.ALL,
  val errorCount: Int = 0,
  /** Path currently being re-matched after a manual rename submit — shows a spinner on that row. */
  val rematchingPath: String? = null,
  /** True while the "Sync Now" button's WorkManager job is enqueued or running. */
  val isSyncing: Boolean = false,
) {
  val visibleEntries: List<LibraryMatchStatusEntity>
    get() = when (filter) {
      SyncStatusFilter.ALL -> allEntries
      SyncStatusFilter.SYNCED -> allEntries.filter { it.status == LibraryMatchStatus.MATCHED }
      SyncStatusFilter.NEEDS_RENAME -> allEntries.filter { it.status != LibraryMatchStatus.MATCHED }
    }
}

class SyncStatusViewModel(application: Application) : AndroidViewModel(application) {
  private val libraryMatchStatusDao by inject<LibraryMatchStatusDao>(LibraryMatchStatusDao::class.java)
  private val scanRepository by inject<ScanRepository>(ScanRepository::class.java)

  private val filterFlow = MutableStateFlow(SyncStatusFilter.ALL)
  private val rematchingPathFlow = MutableStateFlow<String?>(null)

  private val _uiState = MutableStateFlow(SyncStatusUiState())
  val uiState: StateFlow<SyncStatusUiState> = _uiState.asStateFlow()

  companion object {
    private const val TAG = "SyncStatusViewModel"

    fun factory(application: Application): ViewModelProvider.Factory = viewModelFactory {
      initializer {
        SyncStatusViewModel(application)
      }
    }
  }

  init {
    viewModelScope.launch {
      combine(
        libraryMatchStatusDao.observeAll(),
        filterFlow,
        rematchingPathFlow,
        LibrarySyncScheduler.isManualSyncRunning(getApplication()),
      ) { entries, filter, rematchingPath, isSyncing ->
        SyncStatusUiState(
          allEntries = entries,
          filter = filter,
          errorCount = entries.count { it.status != LibraryMatchStatus.MATCHED },
          rematchingPath = rematchingPath,
          isSyncing = isSyncing,
        )
      }.collect { state ->
        _uiState.value = state
      }
    }
  }

  fun setFilter(filter: SyncStatusFilter) {
    filterFlow.value = filter
  }

  /**
   * "Sync Now" button — enqueues [LibrarySyncWorker][app.marlboroadvance.mpvex.metadata.sync.LibrarySyncWorker]
   * as a one-off via WorkManager instead of calling scanRepository.scanLibrary()
   * straight from viewModelScope, so the scan keeps running even if this
   * screen (and its ViewModel) gets torn down before it finishes.
   */
  fun triggerManualSync() {
    LibrarySyncScheduler.triggerManualSync(getApplication())
  }

  /** Called from the inline fix/rename button — re-runs matching with the corrected title. */
  fun rename(
    path: String,
    correctedTitle: String,
  ) {
    if (correctedTitle.isBlank()) return
    viewModelScope.launch {
      rematchingPathFlow.value = path
      runCatching { scanRepository.rematch(path, correctedTitle) }
        .onFailure { Log.e(TAG, "Rematch failed for $path", it) }
      rematchingPathFlow.value = null
    }
  }
}
