package app.marlboroadvance.mpvex.metadata.network

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Client for api.opensubtitles.com (REST API v1). Uses anonymous,
 * Api-Key-only auth — no login/JWT flow, since the Settings screen only
 * asks for a single key. This caps daily downloads lower than an
 * authenticated account would get, but keeps the integration to "paste a
 * key, done" like the TMDB/mdblist/OMDb ones.
 */
class OpenSubtitlesApiClient(
  private val okHttpClient: OkHttpClient,
  private val json: Json,
  private val apiKeyProvider: () -> String,
) {
  companion object {
    private const val TAG = "OpenSubtitlesApiClient"
    private const val BASE_URL = "https://api.opensubtitles.com/api/v1"

    // OpenSubtitles requires a descriptive, roughly-unique User-Agent per
    // integration — reusing another app's string risks that app's quota.
    private const val USER_AGENT = "mpvEnhanced v1.0"
  }

  private val apiKey: String get() = apiKeyProvider()

  @Serializable
  data class SearchResponse(
    @SerialName("data") val data: List<SearchResultItem> = emptyList(),
  )

  @Serializable
  data class SearchResultItem(
    @SerialName("id") val id: String,
    @SerialName("attributes") val attributes: SearchResultAttributes,
  )

  @Serializable
  data class SearchResultAttributes(
    @SerialName("language") val language: String? = null,
    @SerialName("download_count") val downloadCount: Long = 0,
    @SerialName("ratings") val ratings: Double = 0.0,
    @SerialName("from_trusted") val fromTrusted: Boolean? = null,
    @SerialName("release") val release: String? = null,
    @SerialName("files") val files: List<SearchResultFile> = emptyList(),
  )

  @Serializable
  data class SearchResultFile(
    @SerialName("file_id") val fileId: Long,
    @SerialName("file_name") val fileName: String? = null,
  )

  @Serializable
  private data class DownloadRequest(
    @SerialName("file_id") val fileId: Long,
  )

  @Serializable
  data class DownloadResponse(
    @SerialName("link") val link: String? = null,
    @SerialName("file_name") val fileName: String? = null,
    @SerialName("remaining") val remaining: Int = 0,
  )

  private fun baseHeaders(request: Request.Builder): Request.Builder =
    request
      .header("Api-Key", apiKey)
      .header("User-Agent", USER_AGENT)
      .header("Accept", "application/json")

  /**
   * Searches for subtitles by free-text title (+ optional season/episode
   * for TV) in a single language. Results come back best-match-first per
   * OpenSubtitles' own ranking, so callers can just take the first entry.
   */
  suspend fun search(
    query: String,
    languageCode: String,
    season: Int? = null,
    episode: Int? = null,
  ): List<SearchResultItem> =
    withContext(Dispatchers.IO) {
      if (apiKey.isBlank() || query.isBlank()) return@withContext emptyList()
      try {
        val urlBuilder = "$BASE_URL/subtitles".toHttpUrl().newBuilder()
          .addQueryParameter("query", query)
          .addQueryParameter("languages", languageCode)
        season?.let { urlBuilder.addQueryParameter("season_number", it.toString()) }
        episode?.let { urlBuilder.addQueryParameter("episode_number", it.toString()) }

        val request = baseHeaders(Request.Builder().url(urlBuilder.build())).get().build()

        okHttpClient.newCall(request).execute().use { response ->
          if (!response.isSuccessful) {
            Log.w(TAG, "Search failed for '$query' -> ${response.code}")
            return@withContext emptyList()
          }
          val body = response.body?.string() ?: return@withContext emptyList()
          json.decodeFromString<SearchResponse>(body).data
        }
      } catch (e: Exception) {
        Log.e(TAG, "Search error for '$query'", e)
        emptyList()
      }
    }

  /**
   * Exchanges a file_id (from a search result) for a short-lived direct
   * download URL. Each call consumes one unit of the key's daily quota,
   * so callers should only invoke this once they've picked a specific
   * file — never speculatively per search result.
   */
  suspend fun requestDownload(fileId: Long): DownloadResponse? =
    withContext(Dispatchers.IO) {
      if (apiKey.isBlank()) return@withContext null
      try {
        val body = json.encodeToString(DownloadRequest.serializer(), DownloadRequest(fileId))
          .toRequestBody("application/json".toMediaType())
        val request = baseHeaders(
          Request.Builder()
            .url("$BASE_URL/download")
            .header("Content-Type", "application/json"),
        ).post(body).build()

        okHttpClient.newCall(request).execute().use { response ->
          if (!response.isSuccessful) {
            Log.w(TAG, "Download request failed for file $fileId -> ${response.code}")
            return@withContext null
          }
          val responseBody = response.body?.string() ?: return@withContext null
          json.decodeFromString<DownloadResponse>(responseBody)
        }
      } catch (e: Exception) {
        Log.e(TAG, "Download request error for file $fileId", e)
        null
      }
    }

  /** Downloads the raw subtitle bytes from a [DownloadResponse.link]. */
  suspend fun downloadFileBytes(url: String): ByteArray? =
    withContext(Dispatchers.IO) {
      try {
        val request = Request.Builder().url(url).header("User-Agent", USER_AGENT).get().build()
        okHttpClient.newCall(request).execute().use { response ->
          if (!response.isSuccessful) {
            Log.w(TAG, "File download failed -> ${response.code}")
            return@withContext null
          }
          response.body?.bytes()
        }
      } catch (e: Exception) {
        Log.e(TAG, "File download error", e)
        null
      }
    }

  /** Quick check so Settings can validate a key without spending a download unit. */
  suspend fun validateApiKey(key: String): Boolean =
    withContext(Dispatchers.IO) {
      if (key.isBlank()) return@withContext false
      try {
        val url = "$BASE_URL/subtitles".toHttpUrl().newBuilder()
          .addQueryParameter("query", "test")
          .addQueryParameter("languages", "en")
          .build()
        val request = Request.Builder()
          .url(url)
          .header("Api-Key", key)
          .header("User-Agent", USER_AGENT)
          .header("Accept", "application/json")
          .get()
          .build()
        okHttpClient.newCall(request).execute().use { it.isSuccessful }
      } catch (e: Exception) {
        Log.e(TAG, "API key validation failed", e)
        false
      }
    }
}
