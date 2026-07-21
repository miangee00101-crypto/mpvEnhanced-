package app.marlboroadvance.mpvex.repository

import android.content.Context
import app.marlboroadvance.mpvex.database.MpvExDatabase
import app.marlboroadvance.mpvex.domain.thumbnail.FilmstripRepository
import app.marlboroadvance.mpvex.domain.thumbnail.ThumbnailRepository
import coil.imageLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Owns Settings > Advanced > Clear Cache: sizing and clearing everything
 * that's safe to wipe because it re-derives on the next scan, playback, or
 * subtitle fetch.
 *
 * Deliberately never touches:
 *  - SharedPreferences (TMDB/mdblist/OMDb/OpenSubtitles API keys, every other setting)
 *  - PlaybackStateDao / RecentlyPlayedDao (watch history / progress)
 *  - NetworkConnectionDao (saved SMB/FTP/WebDAV logins)
 *  - PlaylistDao (user-created playlists)
 *  - LibraryMatchStatusDao (manual rename overrides — real user work, not a cache)
 *  - Locally-picked/embedded subtitles — only the auto-downloaded OpenSubtitles cache is cleared
 */
class CacheRepository(
  private val context: Context,
  private val database: MpvExDatabase,
  private val thumbnailRepository: ThumbnailRepository,
  private val filmstripRepository: FilmstripRepository,
) {
  companion object {
    /** Must match OpenSubtitlesRepository.CACHE_SUBDIR. */
    private const val OPENSUBTITLES_CACHE_SUBDIR = "opensubtitles"

    // Rough per-row byte estimates used for the metadata size breakdown, since
    // SQLite doesn't expose a clean per-table disk-usage query. Good enough
    // for a "roughly how much" indicator, not meant to be exact.
    private const val ROW_OVERHEAD_BYTES = 48L
    private const val VIDEO_METADATA_ROW_BYTES = ROW_OVERHEAD_BYTES + 90L
    private const val SEASON_ROW_BYTES = ROW_OVERHEAD_BYTES + 60L
    private const val EPISODE_ROW_BYTES = ROW_OVERHEAD_BYTES + 220L
  }

  suspend fun getCacheBreakdown(): CacheBreakdown =
    withContext(Dispatchers.IO) {
      CacheBreakdown(
        metadataBytes = estimateMetadataBytes(),
        imageBytes = posterBackdropCacheSize() + thumbnailRepository.getCacheSizeBytes() +
          filmstripRepository.getDiskCacheSizeBytes(),
        subtitleBytes = directorySize(subtitlesCacheDir()),
      )
    }

  /** Clears everything described above and returns what was freed. */
  suspend fun clearCache(): CacheBreakdown =
    withContext(Dispatchers.IO) {
      val freed = getCacheBreakdown()

      // Metadata: technical video-file metadata (re-extracts on next
      // playback/browse) + TMDB/mdblist/OMDb library data (re-fetches on
      // next scan). Match status, including manual rename overrides, is
      // left alone on purpose.
      database.videoMetadataDao().clearAll()
      database.libraryShowDao().deleteAll()
      database.librarySeasonDao().deleteAll()
      database.libraryEpisodeDao().deleteAll()
      database.libraryMovieDao().deleteAll()

      // Images: TMDB posters/backdrops/stills (Coil disk cache) + generated video thumbnails
      // + generated seekbar filmstrip frames (chunk 15).
      runCatching { context.imageLoader.diskCache?.clear() }
      thumbnailRepository.clearThumbnailCache()
      filmstripRepository.clearDiskCache()

      // Subtitles: auto-downloaded OpenSubtitles cache only.
      runCatching {
        subtitlesCacheDir().listFiles()?.forEach { it.delete() }
      }

      freed
    }

  private fun posterBackdropCacheSize(): Long =
    runCatching { context.imageLoader.diskCache?.size ?: 0L }.getOrDefault(0L)

  private fun subtitlesCacheDir(): File = File(context.cacheDir, OPENSUBTITLES_CACHE_SUBDIR)

  private fun directorySize(dir: File): Long =
    runCatching {
      if (!dir.exists()) return 0L
      dir.listFiles()?.sumOf { it.length() } ?: 0L
    }.getOrDefault(0L)

  private suspend fun estimateMetadataBytes(): Long {
    val videoMetaBytes = database.videoMetadataDao().getCacheCount() * VIDEO_METADATA_ROW_BYTES

    val shows = database.libraryShowDao().getAll()
    val showBytes =
      shows.sumOf { show ->
        ROW_OVERHEAD_BYTES + show.name.length + show.overview.length + show.genres.length +
          show.directors.length + show.castEncoded.length +
          (show.posterPath?.length ?: 0) + (show.backdropPath?.length ?: 0)
      }

    val movies = database.libraryMovieDao().getAll()
    val movieBytes =
      movies.sumOf { movie ->
        ROW_OVERHEAD_BYTES + movie.title.length + movie.overview.length + movie.genres.length +
          movie.directors.length + movie.castEncoded.length +
          (movie.posterPath?.length ?: 0) + (movie.backdropPath?.length ?: 0)
      }

    val seasonBytes = database.librarySeasonDao().getCount() * SEASON_ROW_BYTES
    val episodeBytes = database.libraryEpisodeDao().getCount() * EPISODE_ROW_BYTES

    return videoMetaBytes + showBytes + movieBytes + seasonBytes + episodeBytes
  }

  data class CacheBreakdown(
    val metadataBytes: Long,
    val imageBytes: Long,
    val subtitleBytes: Long,
  ) {
    val totalBytes: Long get() = metadataBytes + imageBytes + subtitleBytes
  }
}
