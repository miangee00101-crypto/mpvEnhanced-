package app.marlboroadvance.mpvex.database.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

/** A local movie file matched to a TMDB movie. One row per file. */
@Entity(tableName = "library_movies")
data class LibraryMovieEntity(
  @PrimaryKey val localFilePath: String,
  val tmdbId: Int,
  val imdbId: String? = null,
  val title: String,
  val overview: String = "",
  val posterPath: String? = null,
  val backdropPath: String? = null,
  val releaseDate: String? = null,
  val runtimeMinutes: Int? = null,
  val tmdbRating: Double = 0.0,
  val imdbRating: Double? = null,
  val imdbVotes: Int? = null,
  val rottenTomatoesRating: Int? = null,
  val metacriticRating: Int? = null,
  val genres: String = "",
  val directors: String = "",
  val castEncoded: String = "",
  /** US content rating (e.g. "PG-13", "R") shown as the player's rating warning badge. */
  val contentRating: String? = null,
  /** TMDB clear-logo image path, used for the player's pause-screen overlay. */
  val logoPath: String? = null,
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
