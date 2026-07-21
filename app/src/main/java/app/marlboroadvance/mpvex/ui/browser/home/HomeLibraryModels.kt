package app.marlboroadvance.mpvex.ui.browser.home

/**
 * A single card in the "Continue Watching" row. Can back either a TV episode
 * file or a movie file — both resume the same way (play [filePath] directly).
 */
sealed class ContinueWatchingItem {
  abstract val filePath: String
  abstract val title: String
  abstract val subtitle: String?
  abstract val imageUrl: String?
  /** 0f..1f. Callers should only build items with progress in the "resumable" range. */
  abstract val progress: Float

  data class Episode(
    override val filePath: String,
    override val title: String,
    override val subtitle: String?,
    override val imageUrl: String?,
    override val progress: Float,
    val showTmdbId: Int,
  ) : ContinueWatchingItem()

  data class Movie(
    override val filePath: String,
    override val title: String,
    override val subtitle: String?,
    override val imageUrl: String?,
    override val progress: Float,
    val tmdbId: Int,
  ) : ContinueWatchingItem()
}

/** A poster card in the "TV Shows" row. */
data class ShowLibraryItem(
  val tmdbId: Int,
  val name: String,
  val posterUrl: String?,
  /** Real IMDb rating when available, falling back to TMDB's own average. */
  val rating: Double?,
)

/** A poster card in the "Movies" row. */
data class MovieLibraryItem(
  val filePath: String,
  val tmdbId: Int,
  val title: String,
  val posterUrl: String?,
  val rating: Double?,
)

data class HomeUiState(
  val isLoading: Boolean = true,
  val continueWatching: List<ContinueWatchingItem> = emptyList(),
  val shows: List<ShowLibraryItem> = emptyList(),
  val movies: List<MovieLibraryItem> = emptyList(),
  /** False when no library folders are configured yet — changes the empty-state copy. */
  val libraryConfigured: Boolean = true,
  val isScanning: Boolean = false,
  /** Count of library_match_status rows that aren't MATCHED — drives the pencil FAB badge. */
  val errorCount: Int = 0,
) {
  val isEmpty: Boolean
    get() = continueWatching.isEmpty() && shows.isEmpty() && movies.isEmpty()
}
