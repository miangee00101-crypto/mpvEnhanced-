package app.marlboroadvance.mpvex.database.entities

import androidx.room.Entity

/** One row per season of a [LibraryShowEntity]. */
@Entity(tableName = "library_seasons", primaryKeys = ["showTmdbId", "seasonNumber"])
data class LibrarySeasonEntity(
  val showTmdbId: Int,
  val seasonNumber: Int,
  val name: String = "",
  val posterPath: String? = null,
  val airDate: String? = null,
  val episodeCount: Int = 0,
)
