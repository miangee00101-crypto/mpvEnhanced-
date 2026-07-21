package app.marlboroadvance.mpvex.metadata.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Response shape for mdblist.com's "by external id" lookup.
 * Endpoint: https://mdblist.com/api/?apikey=KEY&i={imdb_id}
 *
 * NOTE: mdblist has both a legacy endpoint (mdblist.com/api/) and a newer
 * api.mdblist.com host with per-provider paths. This client targets the
 * legacy one since it's the most widely documented/stable, but the schema
 * below is deliberately tolerant (ignoreUnknownKeys, defaults on everything)
 * so it degrades gracefully rather than crashing if fields differ. Worth a
 * quick sanity-check call against your key before wiring into the UI.
 */
@Serializable
data class MdblistResponse(
  val title: String = "",
  val year: Int? = null,
  val ids: MdblistIds? = null,
  val ratings: List<MdblistRating> = emptyList(),
  val response: Boolean = true,
  val error: String? = null,
) {
  fun ratingFor(source: String): Double? =
    ratings.firstOrNull { it.source.equals(source, ignoreCase = true) }?.value

  val imdbRating: Double? get() = ratingFor("imdb")
  val rottenTomatoesRating: Double? get() = ratingFor("tomatoes")
  val metacriticRating: Double? get() = ratingFor("metacritic")
}

@Serializable
data class MdblistIds(
  val imdb: String? = null,
  val tmdb: Int? = null,
  val trakt: Int? = null,
  val tvdb: Int? = null,
)

@Serializable
data class MdblistRating(
  val source: String,
  val value: Double? = null,
  val score: Int? = null,
  val votes: Int? = null,
)

/** Simplified ratings bundle we actually store/display, after unpacking [MdblistResponse]. */
data class RatingsBundle(
  val imdbRating: Double? = null,
  val imdbVotes: Int? = null,
  val rottenTomatoesRating: Int? = null,
  val metacriticRating: Int? = null,
)
