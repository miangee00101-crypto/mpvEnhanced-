package app.marlboroadvance.mpvex.ui.browser.home

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.marlboroadvance.mpvex.database.dao.LibraryEpisodeDao
import app.marlboroadvance.mpvex.database.dao.LibraryMatchStatusDao
import app.marlboroadvance.mpvex.database.dao.LibraryMovieDao
import app.marlboroadvance.mpvex.database.dao.LibraryShowDao
import app.marlboroadvance.mpvex.database.entities.LibraryMovieEntity
import app.marlboroadvance.mpvex.database.entities.LibraryShowEntity
import app.marlboroadvance.mpvex.database.entities.PlaybackStateEntity
import app.marlboroadvance.mpvex.database.entities.RecentlyPlayedEntity
import app.marlboroadvance.mpvex.domain.playbackstate.repository.PlaybackStateRepository
import app.marlboroadvance.mpvex.domain.recentlyplayed.repository.RecentlyPlayedRepository
import app.marlboroadvance.mpvex.metadata.network.TmdbApiClient
import app.marlboroadvance.mpvex.metadata.scan.ScanRepository
import app.marlboroadvance.mpvex.preferences.MetadataPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.java.KoinJavaComponent.inject
import java.io.File

class HomeLibraryViewModel(application: Application) : AndroidViewModel(application) {
  private val libraryShowDao by inject<LibraryShowDao>(LibraryShowDao::class.java)
  private val libraryMovieDao by inject<LibraryMovieDao>(LibraryMovieDao::class.java)
  private val libraryEpisodeDao by inject<LibraryEpisodeDao>(LibraryEpisodeDao::class.java)
  private val libraryMatchStatusDao by inject<LibraryMatchStatusDao>(LibraryMatchStatusDao::class.java)
  private val recentlyPlayedRepository by inject<RecentlyPlayedRepository>(RecentlyPlayedRepository::class.java)
  private val playbackStateRepository by inject<PlaybackStateRepository>(PlaybackStateRepository::class.java)
  private val metadataPreferences by inject<MetadataPreferences>(MetadataPreferences::class.java)
  private val scanRepository by inject<ScanRepository>(ScanRepository::class.java)

  private val _uiState = MutableStateFlow(HomeUiState())
  val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

  companion object {
    private const val TAG = "HomeLibraryViewModel"

    /** Below this, playback hasn't really started — don't clutter the row with it. */
    private const val MIN_RESUMABLE_PROGRESS = 0.02f

    /** Above this, treat the file as finished rather than "in progress". */
    private const val MAX_RESUMABLE_PROGRESS = 0.95f

    private const val CONTINUE_WATCHING_LIMIT = 20
    private const val RECENTLY_PLAYED_SCAN_LIMIT = 60

    fun factory(application: Application): ViewModelProvider.Factory = viewModelFactory {
      initializer {
        HomeLibraryViewModel(application)
      }
    }
  }

  init {
    viewModelScope.launch {
      combine(
        libraryShowDao.observeAll(),
        libraryMovieDao.observeAll(),
        recentlyPlayedRepository.observeRecentlyPlayed(limit = RECENTLY_PLAYED_SCAN_LIMIT),
        libraryMatchStatusDao.observeErrorCount(),
      ) { shows, movies, recentlyPlayed, errorCount ->
        buildUiState(shows, movies, recentlyPlayed, errorCount)
      }.collect { state ->
        _uiState.value = state
      }
    }
  }

  private suspend fun buildUiState(
    shows: List<LibraryShowEntity>,
    movies: List<LibraryMovieEntity>,
    recentlyPlayed: List<RecentlyPlayedEntity>,
    errorCount: Int,
  ): HomeUiState = withContext(Dispatchers.IO) {
    val showsByTmdbId = shows.associateBy { it.tmdbId }
    val moviesByPath = movies.associateBy { it.localFilePath }
    val playbackStates = runCatching { playbackStateRepository.getAllPlaybackStates() }
      .getOrElse {
        Log.e(TAG, "Failed to load playback states", it)
        emptyList()
      }
    val playbackByMediaTitle = playbackStates.associateBy { it.mediaTitle }

    val continueWatching = recentlyPlayed
      .distinctBy { it.filePath }
      .mapNotNull { recent -> buildContinueWatchingItem(recent, moviesByPath, showsByTmdbId, playbackByMediaTitle) }
      .take(CONTINUE_WATCHING_LIMIT)

    val showItems = shows
      .sortedByDescending { it.lastRefreshed }
      .map {
        ShowLibraryItem(
          tmdbId = it.tmdbId,
          name = it.name,
          posterUrl = TmdbApiClient.posterUrl(it.posterPath),
          rating = it.imdbRating ?: it.tmdbRating.takeIf { rating -> rating > 0.0 },
        )
      }

    val movieItems = movies
      .sortedByDescending { it.lastRefreshed }
      .map {
        MovieLibraryItem(
          filePath = it.localFilePath,
          tmdbId = it.tmdbId,
          title = it.title,
          posterUrl = TmdbApiClient.posterUrl(it.posterPath),
          rating = it.imdbRating ?: it.tmdbRating.takeIf { rating -> rating > 0.0 },
        )
      }

    val librayFolders = metadataPreferences.libraryFolders.get()
    val libraryConfigured = librayFolders.isNotEmpty() || shows.isNotEmpty() || movies.isNotEmpty()

    HomeUiState(
      isLoading = false,
      continueWatching = continueWatching,
      shows = showItems,
      movies = movieItems,
      libraryConfigured = libraryConfigured,
      isScanning = _uiState.value.isScanning,
      errorCount = errorCount,
    )
  }

  private suspend fun buildContinueWatchingItem(
    recent: RecentlyPlayedEntity,
    moviesByPath: Map<String, LibraryMovieEntity>,
    showsByTmdbId: Map<Int, LibraryShowEntity>,
    playbackByMediaTitle: Map<String, PlaybackStateEntity>,
  ): ContinueWatchingItem? {
    val fileName = File(recent.filePath).name
    val playbackState = playbackByMediaTitle[fileName] ?: return null
    val progress = resumeProgress(playbackState) ?: return null

    moviesByPath[recent.filePath]?.let { movie ->
      return ContinueWatchingItem.Movie(
        filePath = movie.localFilePath,
        title = movie.title,
        subtitle = movie.releaseDate?.take(4),
        imageUrl = TmdbApiClient.backdropUrl(movie.backdropPath) ?: TmdbApiClient.posterUrl(movie.posterPath),
        progress = progress,
        tmdbId = movie.tmdbId,
      )
    }

    val episode = libraryEpisodeDao.getByPath(recent.filePath) ?: return null
    val show = showsByTmdbId[episode.showTmdbId] ?: return null
    val episodeLabel = "S${episode.seasonNumber.toString().padStart(2, '0')}E${episode.episodeNumber.toString().padStart(2, '0')}"
    return ContinueWatchingItem.Episode(
      filePath = episode.localFilePath,
      title = show.name,
      subtitle = if (episode.name.isNotBlank()) "$episodeLabel · ${episode.name}" else episodeLabel,
      imageUrl = TmdbApiClient.stillUrl(episode.stillPath) ?: TmdbApiClient.backdropUrl(show.backdropPath),
      progress = progress,
      showTmdbId = show.tmdbId,
    )
  }

  private fun resumeProgress(state: PlaybackStateEntity): Float? {
    val duration = state.lastPosition + state.timeRemaining
    if (duration <= 0 || state.lastPosition <= 0) return null
    val progress = state.lastPosition.toFloat() / duration.toFloat()
    if (progress < MIN_RESUMABLE_PROGRESS || progress > MAX_RESUMABLE_PROGRESS) return null
    return progress.coerceIn(0f, 1f)
  }

  /** Pull-to-refresh — re-runs the library scan against the currently configured folders. */
  fun refreshLibrary() {
    if (_uiState.value.isScanning) return
    viewModelScope.launch {
      _uiState.value = _uiState.value.copy(isScanning = true)
      runCatching { scanRepository.scanLibrary() }
        .onFailure { Log.e(TAG, "Library scan failed", it) }
      _uiState.value = _uiState.value.copy(isScanning = false)
    }
  }
}
