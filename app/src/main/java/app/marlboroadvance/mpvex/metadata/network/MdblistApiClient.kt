package app.marlboroadvance.mpvex.metadata.network

import android.util.Log
import app.marlboroadvance.mpvex.metadata.model.MdblistResponse
import app.marlboroadvance.mpvex.metadata.model.RatingsBundle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Client for mdblist.com — pulls real IMDb / Rotten Tomatoes / Metacritic
 * scores by IMDb id (which we get from TMDB's external_ids).
 */
class MdblistApiClient(
  private val okHttpClient: OkHttpClient,
  private val json: Json,
  private val apiKeyProvider: () -> String,
) {
  companion object {
    private const val TAG = "MdblistApiClient"
    private const val BASE_URL = "https://mdblist.com/api/"
  }

  private val apiKey: String get() = apiKeyProvider()

  /** Looks up ratings for a title by its IMDb id (e.g. "tt1234567"). */
  suspend fun getRatingsByImdbId(imdbId: String): RatingsBundle? =
    withContext(Dispatchers.IO) {
      if (apiKey.isBlank() || imdbId.isBlank()) return@withContext null
      try {
        val url = BASE_URL.toHttpUrl().newBuilder()
          .addQueryParameter("apikey", apiKey)
          .addQueryParameter("i", imdbId)
          .build()
        val request = Request.Builder().url(url).get().build()

        okHttpClient.newCall(request).execute().use { response ->
          if (!response.isSuccessful) {
            Log.w(TAG, "mdblist request failed for $imdbId -> ${response.code}")
            return@withContext null
          }
          val body = response.body?.string() ?: return@withContext null
          val parsed = json.decodeFromString<MdblistResponse>(body)
          if (!parsed.response || parsed.error != null) {
            Log.w(TAG, "mdblist returned an error for $imdbId: ${parsed.error}")
            return@withContext null
          }
          RatingsBundle(
            imdbRating = parsed.imdbRating,
            imdbVotes = parsed.ratings.firstOrNull { it.source.equals("imdb", true) }?.votes,
            rottenTomatoesRating = parsed.rottenTomatoesRating?.toInt(),
            metacriticRating = parsed.metacriticRating?.toInt(),
          )
        }
      } catch (e: Exception) {
        Log.e(TAG, "mdblist request error for $imdbId", e)
        null
      }
    }

  suspend fun validateApiKey(key: String): Boolean =
    withContext(Dispatchers.IO) {
      if (key.isBlank()) return@withContext false
      try {
        // A known-good, stable IMDb id (The Matrix) just to check the key works.
        val url = BASE_URL.toHttpUrl().newBuilder()
          .addQueryParameter("apikey", key)
          .addQueryParameter("i", "tt0133093")
          .build()
        val request = Request.Builder().url(url).get().build()
        okHttpClient.newCall(request).execute().use { response ->
          if (!response.isSuccessful) return@withContext false
          val body = response.body?.string() ?: return@withContext false
          json.decodeFromString<MdblistResponse>(body).response
        }
      } catch (e: Exception) {
        Log.e(TAG, "mdblist key validation failed", e)
        false
      }
    }
}
