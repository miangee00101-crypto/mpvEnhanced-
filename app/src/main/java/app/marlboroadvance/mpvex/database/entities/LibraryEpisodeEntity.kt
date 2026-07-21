package app.marlboroadvance.mpvex.database.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One row per matched local episode FILE (not per TMDB episode) — this is
 * the join between a physical video on disk and its TMDB metadata, and is
 * what lets a lone new episode drop auto-merge into the right show/season.
 */
@Entity(
  tableName = "library_episodes",
  indices = [Index(value = ["showTmdbId", "seasonNumber", "episodeNumber"])],
)
data class LibraryEpisodeEntity(
  @PrimaryKey val localFilePath: String,
  val showTmdbId: Int,
  val seasonNumber: Int,
  val episodeNumber: Int,
  val name: String = "",
  val overview: String = "",
  val stillPath: String? = null,
  val airDate: String? = null,
  /** TMDB's own community rating for this episode — kept as a fallback/comparison value. */
  val tmdbVoteAverage: Double = 0.0,
  /** Real per-episode IMDb rating pulled from OMDb (not available via TMDB or mdblist). */
  val imdbRating: Double? = null,
  val runtimeMinutes: Int? = null,
  /** Local video resolution, e.g. width=1920 height=1080 -> "1080p" for display. */
  val videoWidth: Int? = null,
  val videoHeight: Int? = null,
  val qualityLabel: String? = null,
  /** Friendly video codec name pulled off the file's track format, e.g. "H.264", "H.265". */
  val videoCodec: String? = null,
  /** Friendly audio codec name, e.g. "AAC", "AC3", "DTS", "E-AC3". */
  val audioCodec: String? = null,
  /** Friendly channel layout, e.g. "Stereo", "5.1", "7.1". */
  val audioChannelLayout: String? = null,
  val dateModified: Long = 0L,
  val lastRefreshed: Long = System.currentTimeMillis(),
)
