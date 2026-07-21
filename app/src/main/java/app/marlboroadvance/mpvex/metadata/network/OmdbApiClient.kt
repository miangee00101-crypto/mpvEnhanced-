package app.marlboroadvance.mpvex.metadata.network

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Client for omdbapi.com — the only free-ish source of real per-episode
 * IMDb ratings (mdblist/TMDB only rate at the show/movie level). One call
 * per season returns every episode's real imdbRating in that season, so
 * this is cheap: N seasons = N calls, not N episodes = N calls.
 *
 * Needs its own free key from https://www.omdbapi.com/apikey.aspx
 * (1,000 requests/day on the free tier).
 */
class OmdbApiClient(
  private val okHttpClient: OkHttpClient,
  private val json: Json,
  private val apiKeyProvider: () -> String,
) {
  companion object {
    private const val TAG = "OmdbApiClient"
    private const val BASE_URL = "https://www.omdbapi.com/"
  }

  private val apiKey: String get() = apiKeyProvider()

  @Serializable
  private data class OmdbSeasonResponse(
    @SerialName("Response") val response: String = "True",
    @SerialName("Error") val error: String? = null,
    @SerialName("Episodes") val episodes: List<OmdbEpisode> = emptyList(),
  )

  @Serializable
  private data class OmdbEpisode(
    @SerialName("Episode") val episode: String = "",
    @SerialName("imdbRating") val imdbRating: String = "N/A",
    @SerialName("imdbID") val imdbId: String = "",
  )

  /**
   * Returns a map of episode number -> real IMDb rating for the given show
   * (by IMDb id) and season. Episodes OMDb doesn't have a rating for
   * ("N/A") are simply omitted from the map.
   */
  suspend fun getEpisodeRatingsForSeason(
    showImdbId: String,
    seasonNumber: Int,
  ): Map<Int, Double> =
    withContext(Dispatchers.IO) {
      if (apiKey.isBlank() || showImdbId.isBlank()) return@withContext emptyMap()
      try {
        val url = BASE_URL.toHttpUrl().newBuilder()
          .addQueryParameter("apikey", apiKey)
          .addQueryParameter("i", showImdbId)
          .addQueryParameter("Season", seasonNumber.toString())
          .build()
        val request = Request.Builder().url(url).get().build()

        okHttpClient.newCall(request).execute().use { response ->
          if (!response.isSuccessful) {
            Log.w(TAG, "OMDb request failed for $showImdbId season $seasonNumber -> ${response.code}")
            return@withContext emptyMap()
          }
          val body = response.body?.string() ?: return@withContext emptyMap()
          val parsed = json.decodeFromString<OmdbSeasonResponse>(body)
          if (parsed.response != "True") {
            Log.w(TAG, "OMDb error for $showImdbId season $seasonNumber: ${parsed.error}")
            return@withContext emptyMap()
          }
          parsed.episodes.mapNotNull { ep ->
            val epNum = ep.episode.toIntOrNull() ?: return@mapNotNull null
            val rating = ep.imdbRating.toDoubleOrNull() ?: return@mapNotNull null
            epNum to rating
          }.toMap()
        }
      } catch (e: Exception) {
        Log.e(TAG, "OMDb request error for $showImdbId season $seasonNumber", e)
        emptyMap()
      }
    }

  suspend fun validateApiKey(key: String): Boolean =
    withContext(Dispatchers.IO) {
      if (key.isBlank()) return@withContext false
      try {
        // A known-good, stable IMDb id (Breaking Bad) just to check the key works.
        val url = BASE_URL.toHttpUrl().newBuilder()
          .addQueryParameter("apikey", key)
          .addQueryParameter("i", "tt0903747")
          .build()
        val request = Request.Builder().url(url).get().build()
        okHttpClient.newCall(request).execute().use { it.isSuccessful }
      } catch (e: Exception) {
        Log.e(TAG, "OMDb key validation failed", e)
        false
      }
    }
}
