package app.marlboroadvance.mpvex.metadata.network

import android.util.Log
import app.marlboroadvance.mpvex.metadata.model.TmdbMovieDetails
import app.marlboroadvance.mpvex.metadata.model.TmdbMovieSearchResult
import app.marlboroadvance.mpvex.metadata.model.TmdbSearchResponse
import app.marlboroadvance.mpvex.metadata.model.TmdbSeasonDetails
import app.marlboroadvance.mpvex.metadata.model.TmdbTvDetails
import app.marlboroadvance.mpvex.metadata.model.TmdbTvSearchResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Thin client over TMDB API v3. Needs a user-supplied API key (v3 auth,
 * passed as a query param — simplest option, works fine for a personal app).
 *
 * Image base URLs are fixed per TMDB's config endpoint; hardcoding the
 * common sizes here avoids an extra network round-trip on every launch.
 */
class TmdbApiClient(
  private val okHttpClient: OkHttpClient,
  private val json: Json,
  private val apiKeyProvider: () -> String,
) {
  companion object {
    private const val TAG = "TmdbApiClient"
    private const val BASE_URL = "https://api.themoviedb.org/3"

    // TMDB's static image CDN — these sizes are stable and documented.
    const val IMAGE_BASE = "https://image.tmdb.org/t/p"
    const val POSTER_SIZE = "w500"
    const val BACKDROP_SIZE = "w1280"
    const val STILL_SIZE = "w300"
    const val PROFILE_SIZE = "w185"
    const val LOGO_SIZE = "w500"

    fun posterUrl(path: String?): String? = path?.let { "$IMAGE_BASE/$POSTER_SIZE$it" }

    fun backdropUrl(path: String?): String? = path?.let { "$IMAGE_BASE/$BACKDROP_SIZE$it" }

    fun stillUrl(path: String?): String? = path?.let { "$IMAGE_BASE/$STILL_SIZE$it" }

    fun profileUrl(path: String?): String? = path?.let { "$IMAGE_BASE/$PROFILE_SIZE$it" }

    /** Clear-logo image (Netflix-style pause overlay logo), pulled via append_to_response=images. */
    fun logoUrl(path: String?): String? = path?.let { "$IMAGE_BASE/$LOGO_SIZE$it" }
  }

  private val apiKey: String get() = apiKeyProvider()

  private suspend fun get(
    path: String,
    query: Map<String, String> = emptyMap(),
  ): String? =
    withContext(Dispatchers.IO) {
      if (apiKey.isBlank()) {
        Log.w(TAG, "No TMDB API key configured, skipping request to $path")
        return@withContext null
      }
      try {
        val urlBuilder = "$BASE_URL$path".toHttpUrl().newBuilder()
        urlBuilder.addQueryParameter("api_key", apiKey)
        query.forEach { (k, v) -> urlBuilder.addQueryParameter(k, v) }
        val request = Request.Builder().url(urlBuilder.build()).get().build()

        okHttpClient.newCall(request).execute().use { response ->
          if (!response.isSuccessful) {
            Log.w(TAG, "TMDB request failed: $path -> ${response.code}")
            return@withContext null
          }
          response.body?.string()
        }
      } catch (e: Exception) {
        Log.e(TAG, "TMDB request error: $path", e)
        null
      }
    }

  /** Searches TV shows by title. Optional [year] narrows results (helps a lot with common titles). */
  suspend fun searchTv(
    query: String,
    year: Int? = null,
  ): List<TmdbTvSearchResult> {
    val params = buildMap {
      put("query", query)
      put("include_adult", "false")
      year?.let { put("first_air_date_year", it.toString()) }
    }
    val body = get("/search/tv", params) ?: return emptyList()
    return runCatching {
      json.decodeFromString<TmdbSearchResponse<TmdbTvSearchResult>>(body).results
    }.onFailure { Log.e(TAG, "Failed to parse TV search results", it) }.getOrDefault(emptyList())
  }

  /** Searches movies by title. Optional [year] narrows results. */
  suspend fun searchMovie(
    query: String,
    year: Int? = null,
  ): List<TmdbMovieSearchResult> {
    val params = buildMap {
      put("query", query)
      put("include_adult", "false")
      year?.let { put("year", it.toString()) }
    }
    val body = get("/search/movie", params) ?: return emptyList()
    return runCatching {
      json.decodeFromString<TmdbSearchResponse<TmdbMovieSearchResult>>(body).results
    }.onFailure { Log.e(TAG, "Failed to parse movie search results", it) }.getOrDefault(emptyList())
  }

  /** Full TV show details: overview, cast/crew, seasons list, imdb_id — one call. */
  suspend fun getTvDetails(tvId: Int): TmdbTvDetails? {
    val body =
      get(
        "/tv/$tvId",
        mapOf(
          "append_to_response" to "credits,external_ids,content_ratings,images",
          "include_image_language" to "en,null",
        ),
      ) ?: return null
    return runCatching { json.decodeFromString<TmdbTvDetails>(body) }
      .onFailure { Log.e(TAG, "Failed to parse TV details for $tvId", it) }
      .getOrNull()
  }

  /** Full season details including every episode (still, overview, rating). */
  suspend fun getSeasonDetails(
    tvId: Int,
    seasonNumber: Int,
  ): TmdbSeasonDetails? {
    val body = get("/tv/$tvId/season/$seasonNumber") ?: return null
    return runCatching { json.decodeFromString<TmdbSeasonDetails>(body) }
      .onFailure { Log.e(TAG, "Failed to parse season $seasonNumber details for tv $tvId", it) }
      .getOrNull()
  }

  /** Full movie details: overview, cast/crew, runtime, imdb_id — one call. */
  suspend fun getMovieDetails(movieId: Int): TmdbMovieDetails? {
    val body =
      get(
        "/movie/$movieId",
        mapOf(
          "append_to_response" to "credits,external_ids,release_dates,images",
          "include_image_language" to "en,null",
        ),
      ) ?: return null
    return runCatching { json.decodeFromString<TmdbMovieDetails>(body) }
      .onFailure { Log.e(TAG, "Failed to parse movie details for $movieId", it) }
      .getOrNull()
  }

  /** Quick check so Settings can validate a key without a full search round-trip. */
  suspend fun validateApiKey(key: String): Boolean =
    withContext(Dispatchers.IO) {
      if (key.isBlank()) return@withContext false
      try {
        val url = "$BASE_URL/configuration".toHttpUrl().newBuilder()
          .addQueryParameter("api_key", key)
          .build()
        val request = Request.Builder().url(url).get().build()
        okHttpClient.newCall(request).execute().use { it.isSuccessful }
      } catch (e: Exception) {
        Log.e(TAG, "API key validation failed", e)
        false
      }
    }
}
