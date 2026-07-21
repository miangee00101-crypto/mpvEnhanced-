package app.marlboroadvance.mpvex.ui.player.overlay

import app.marlboroadvance.mpvex.database.dao.LibraryEpisodeDao
import app.marlboroadvance.mpvex.database.dao.LibraryMovieDao
import app.marlboroadvance.mpvex.database.dao.LibraryShowDao
import app.marlboroadvance.mpvex.metadata.network.TmdbApiClient

/**
 * Everything the player's overlays (chunk 13) need to render for the file
 * currently playing: the content-rating badge, the top-center title/episode
 * overlay, and the pause-screen logo/synopsis card.
 *
 * Built once per file-load from the local library tables — never null for
 * a file that failed to match TMDB (those files just show no overlays).
 */
data class PlayerOverlayMetadata(
  val displayTitle: String,
  val logoUrl: String?,
  val contentRating: String?,
  val overview: String,
  val backdropUrl: String?,
  val stillUrl: String?,
  /** Null for movies. */
  val seasonNumber: Int? = null,
  /** Null for movies. */
  val episodeNumber: Int? = null,
  /** Null for movies. */
  val episodeTitle: String? = null,
) {
  /** Prefers the episode still (TV) over the show/movie backdrop for the pause-screen card. */
  val artworkUrl: String? get() = stillUrl ?: backdropUrl
}

/**
 * Looks up the matched library entry (episode or movie) for a local file
 * path, joining across to the parent show for TV episodes. Only local files
 * scanned into the library will resolve — network streams and unmatched
 * files simply return null, and callers should hide overlays accordingly.
 */
object PlayerOverlayMetadataLookup {
  suspend fun lookup(
    localFilePath: String,
    episodeDao: LibraryEpisodeDao,
    movieDao: LibraryMovieDao,
    showDao: LibraryShowDao,
  ): PlayerOverlayMetadata? {
    episodeDao.getByPath(localFilePath)?.let { episode ->
      val show = showDao.getByTmdbId(episode.showTmdbId) ?: return null
      return PlayerOverlayMetadata(
        displayTitle = show.name,
        logoUrl = TmdbApiClient.logoUrl(show.logoPath),
        contentRating = show.contentRating,
        overview = episode.overview.ifBlank { show.overview },
        backdropUrl = TmdbApiClient.backdropUrl(show.backdropPath),
        stillUrl = TmdbApiClient.stillUrl(episode.stillPath),
        seasonNumber = episode.seasonNumber,
        episodeNumber = episode.episodeNumber,
        episodeTitle = episode.name.ifBlank { null },
      )
    }

    movieDao.getByPath(localFilePath)?.let { movie ->
      return PlayerOverlayMetadata(
        displayTitle = movie.title,
        logoUrl = TmdbApiClient.logoUrl(movie.logoPath),
        contentRating = movie.contentRating,
        overview = movie.overview,
        backdropUrl = TmdbApiClient.backdropUrl(movie.backdropPath),
        stillUrl = null,
      )
    }

    return null
  }
}
