package app.marlboroadvance.mpvex.database.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A local library folder matched to a TMDB TV show. One row per show,
 * regardless of how many episode files live under [localFolderPath].
 */
@Entity(tableName = "library_shows")
data class LibraryShowEntity(
  @PrimaryKey val tmdbId: Int,
  val imdbId: String? = null,
  val name: String,
  val overview: String = "",
  val posterPath: String? = null,
  val backdropPath: String? = null,
  val firstAirDate: String? = null,
  val tmdbRating: Double = 0.0,
  val imdbRating: Double? = null,
  val imdbVotes: Int? = null,
  val rottenTomatoesRating: Int? = null,
  val metacriticRating: Int? = null,
  val numberOfSeasons: Int = 0,
  val numberOfEpisodes: Int = 0,
  /** Comma-separated genre names, e.g. "Drama, Action". */
  val genres: String = "",
  /** Comma-separated director names. */
  val directors: String = "",
  /** Pipe-and-semicolon encoded cast: "Name1|Character1;;Name2|Character2". */
  val castEncoded: String = "",
  /** US content rating (e.g. "TV-MA", "TV-14") shown as the player's rating warning badge. */
  val contentRating: String? = null,
  /** TMDB clear-logo image path, used for the player's pause-screen overlay. */
  val logoPath: String? = null,
  /**
   * Raw TMDB show status ("Returning Series", "Ended", "Canceled", "In
   * Production", "Planned", "Pilot"). Kept as-is from the API; the season
   * page footer maps it to a Completed/Ongoing/Returning/Cancelled display
   * label via [app.marlboroadvance.mpvex.ui.browser.home.components.displayShowStatus].
   */
  val status: String? = null,
  /** Absolute path of the local folder this show maps to — the join key to disk. */
  val localFolderPath: String,
  val lastRefreshed: Long = System.currentTimeMillis(),
)
