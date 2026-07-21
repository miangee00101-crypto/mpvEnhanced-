package app.marlboroadvance.mpvex.metadata.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// ============================================================================
// SEARCH
// ============================================================================

@Serializable
data class TmdbSearchResponse<T>(
  val page: Int = 1,
  val results: List<T> = emptyList(),
  @SerialName("total_results") val totalResults: Int = 0,
)

@Serializable
data class TmdbTvSearchResult(
  val id: Int,
  val name: String = "",
  @SerialName("original_name") val originalName: String = "",
  @SerialName("first_air_date") val firstAirDate: String? = null,
  @SerialName("poster_path") val posterPath: String? = null,
  @SerialName("backdrop_path") val backdropPath: String? = null,
  val overview: String = "",
  val popularity: Double = 0.0,
)

@Serializable
data class TmdbMovieSearchResult(
  val id: Int,
  val title: String = "",
  @SerialName("original_title") val originalTitle: String = "",
  @SerialName("release_date") val releaseDate: String? = null,
  @SerialName("poster_path") val posterPath: String? = null,
  @SerialName("backdrop_path") val backdropPath: String? = null,
  val overview: String = "",
  val popularity: Double = 0.0,
)

// ============================================================================
// TV SHOW DETAILS (with append_to_response=credits,external_ids)
// ============================================================================

@Serializable
data class TmdbTvDetails(
  val id: Int,
  val name: String = "",
  val overview: String = "",
  @SerialName("first_air_date") val firstAirDate: String? = null,
  @SerialName("poster_path") val posterPath: String? = null,
  @SerialName("backdrop_path") val backdropPath: String? = null,
  @SerialName("vote_average") val voteAverage: Double = 0.0,
  @SerialName("number_of_seasons") val numberOfSeasons: Int = 0,
  @SerialName("number_of_episodes") val numberOfEpisodes: Int = 0,
  /** Raw TMDB status: "Returning Series", "Ended", "Canceled", "In Production", "Planned", "Pilot". */
  val status: String? = null,
  val genres: List<TmdbGenre> = emptyList(),
  val seasons: List<TmdbSeasonSummary> = emptyList(),
  val credits: TmdbCredits? = null,
  @SerialName("external_ids") val externalIds: TmdbExternalIds? = null,
  @SerialName("content_ratings") val contentRatings: TmdbContentRatings? = null,
  val images: TmdbImages? = null,
) {
  /** US TV content rating (e.g. "TV-MA"), or null if not found/configured. */
  fun usCertification(): String? =
    contentRatings?.results
      ?.firstOrNull { it.iso31661 == "US" }
      ?.rating
      ?.takeIf { it.isNotBlank() }

  /** Best available clear logo (PNG), preferring English, falling back to any language. */
  fun bestLogoPath(): String? =
    images?.logos
      ?.sortedWith(compareByDescending<TmdbImageAsset> { it.iso6391 == "en" }.thenByDescending { it.voteAverage })
      ?.firstOrNull()
      ?.filePath
}

@Serializable
data class TmdbSeasonSummary(
  val id: Int,
  @SerialName("season_number") val seasonNumber: Int,
  val name: String = "",
  @SerialName("episode_count") val episodeCount: Int = 0,
  @SerialName("poster_path") val posterPath: String? = null,
  @SerialName("air_date") val airDate: String? = null,
)

// ============================================================================
// SEASON DETAILS (full episode list)
// ============================================================================

@Serializable
data class TmdbSeasonDetails(
  val id: Int,
  @SerialName("season_number") val seasonNumber: Int,
  val name: String = "",
  val overview: String = "",
  @SerialName("poster_path") val posterPath: String? = null,
  @SerialName("air_date") val airDate: String? = null,
  val episodes: List<TmdbEpisode> = emptyList(),
)

@Serializable
data class TmdbEpisode(
  val id: Int,
  @SerialName("episode_number") val episodeNumber: Int,
  @SerialName("season_number") val seasonNumber: Int,
  val name: String = "",
  val overview: String = "",
  @SerialName("still_path") val stillPath: String? = null,
  @SerialName("air_date") val airDate: String? = null,
  @SerialName("vote_average") val voteAverage: Double = 0.0,
  val runtime: Int? = null,
)

// ============================================================================
// MOVIE DETAILS (with append_to_response=credits,external_ids)
// ============================================================================

@Serializable
data class TmdbMovieDetails(
  val id: Int,
  val title: String = "",
  val overview: String = "",
  @SerialName("release_date") val releaseDate: String? = null,
  @SerialName("poster_path") val posterPath: String? = null,
  @SerialName("backdrop_path") val backdropPath: String? = null,
  @SerialName("vote_average") val voteAverage: Double = 0.0,
  val runtime: Int? = null,
  val genres: List<TmdbGenre> = emptyList(),
  val credits: TmdbCredits? = null,
  @SerialName("external_ids") val externalIds: TmdbExternalIds? = null,
  @SerialName("release_dates") val releaseDates: TmdbReleaseDatesResponse? = null,
  val images: TmdbImages? = null,
) {
  /** US movie certification (e.g. "PG-13", "R"), or null if not found/configured. */
  fun usCertification(): String? =
    releaseDates?.results
      ?.firstOrNull { it.iso31661 == "US" }
      ?.releaseDates
      ?.firstOrNull { it.certification.isNotBlank() }
      ?.certification
      ?.takeIf { it.isNotBlank() }

  /** Best available clear logo (PNG), preferring English, falling back to any language. */
  fun bestLogoPath(): String? =
    images?.logos
      ?.sortedWith(compareByDescending<TmdbImageAsset> { it.iso6391 == "en" }.thenByDescending { it.voteAverage })
      ?.firstOrNull()
      ?.filePath
}

// ============================================================================
// CONTENT RATINGS / RELEASE DATES / IMAGES (append_to_response)
// ============================================================================

@Serializable
data class TmdbContentRatings(
  val results: List<TmdbContentRatingEntry> = emptyList(),
)

@Serializable
data class TmdbContentRatingEntry(
  @SerialName("iso_3166_1") val iso31661: String = "",
  val rating: String = "",
)

@Serializable
data class TmdbReleaseDatesResponse(
  val results: List<TmdbReleaseDatesCountry> = emptyList(),
)

@Serializable
data class TmdbReleaseDatesCountry(
  @SerialName("iso_3166_1") val iso31661: String = "",
  @SerialName("release_dates") val releaseDates: List<TmdbReleaseDateEntry> = emptyList(),
)

@Serializable
data class TmdbReleaseDateEntry(
  val certification: String = "",
)

@Serializable
data class TmdbImages(
  val logos: List<TmdbImageAsset> = emptyList(),
)

@Serializable
data class TmdbImageAsset(
  @SerialName("file_path") val filePath: String? = null,
  @SerialName("iso_639_1") val iso6391: String? = null,
  @SerialName("vote_average") val voteAverage: Double = 0.0,
)

// ============================================================================
// SHARED
// ============================================================================

@Serializable
data class TmdbGenre(
  val id: Int,
  val name: String,
)

@Serializable
data class TmdbCredits(
  val cast: List<TmdbCastMember> = emptyList(),
  val crew: List<TmdbCrewMember> = emptyList(),
) {
  /** Convenience: directors pulled out of the crew list. */
  val directors: List<TmdbCrewMember>
    get() = crew.filter { it.job == "Director" }
}

@Serializable
data class TmdbCastMember(
  val id: Int,
  val name: String = "",
  val character: String = "",
  @SerialName("profile_path") val profilePath: String? = null,
  val order: Int = 0,
)

@Serializable
data class TmdbCrewMember(
  val id: Int,
  val name: String = "",
  val job: String = "",
  val department: String = "",
  @SerialName("profile_path") val profilePath: String? = null,
)

@Serializable
data class TmdbExternalIds(
  @SerialName("imdb_id") val imdbId: String? = null,
  @SerialName("tvdb_id") val tvdbId: Int? = null,
)

/** What kind of title we're matching a local folder/file against. */
enum class TmdbMediaType {
  TV,
  MOVIE,
}
