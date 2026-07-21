package app.marlboroadvance.mpvex.subtitles

import android.content.Context
import android.util.Log
import app.marlboroadvance.mpvex.metadata.network.OpenSubtitlesApiClient
import app.marlboroadvance.mpvex.metadata.parser.MediaTitleResult
import app.marlboroadvance.mpvex.metadata.parser.MediaTitleParser
import app.marlboroadvance.mpvex.preferences.SubtitlesPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/**
 * Chunk 8 — orchestrates the "auto-fetch a subtitle from OpenSubtitles
 * when a file starts playing" flow: parse the filename with the same
 * parser the library scanner uses (chunk 3), search OpenSubtitles in the
 * user's preferred language, skip entirely if that language is already
 * loaded (local or embedded), and if not, download the best match into
 * a dedicated cache subfolder.
 *
 * That dedicated subfolder is also how the player UI tells an
 * auto-downloaded subtitle apart from a local/manually-added one — see
 * [isAutoDownloadedPath].
 */
class OpenSubtitlesRepository(
  private val apiClient: OpenSubtitlesApiClient,
  private val subtitlesPreferences: SubtitlesPreferences,
  private val context: Context,
) {
  companion object {
    private const val TAG = "OpenSubtitlesRepository"

    /** Cache subfolder name. Kept as a constant so the sheet-side check below stays in sync. */
    const val CACHE_SUBDIR = "opensubtitles"

    /** True if [externalFilename] (a subtitle track's path) was written by this repository. */
    fun isAutoDownloadedPath(externalFilename: String?): Boolean =
      externalFilename != null && externalFilename.contains("/$CACHE_SUBDIR/")
  }

  private val cacheDir: File by lazy {
    File(context.cacheDir, CACHE_SUBDIR).apply { mkdirs() }
  }

  /**
   * Searches + downloads a subtitle for [videoFilePath] in the user's
   * preferred language, unless that language is already covered by
   * [existingSubtitleLanguages] (local files already autoloaded, or
   * subtitles embedded in the video container). Returns the downloaded
   * file, or null if disabled, no key, nothing found, or already covered.
   */
  suspend fun autoDownloadForVideo(
    videoFilePath: String,
    existingSubtitleLanguages: Set<String>,
  ): File? =
    withContext(Dispatchers.IO) {
      if (!subtitlesPreferences.openSubtitlesAutoDownloadEnabled.get()) return@withContext null

      val preferredLang = subtitlesPreferences.openSubtitlesLanguage.get().trim().lowercase(Locale.ROOT)
      if (preferredLang.isBlank()) return@withContext null

      if (existingSubtitleLanguages.any { it.equals(preferredLang, ignoreCase = true) }) {
        Log.d(TAG, "Skipping OpenSubtitles download — '$preferredLang' already present for $videoFilePath")
        return@withContext null
      }

      // Content:// / fd:// / network streams don't carry a stable local path to
      // key the cache filename on in a meaningful way — v1 sticks to local files,
      // same scope as SubtitleOps' local autoload.
      if (videoFilePath.startsWith("content://") || videoFilePath.startsWith("fd://")) {
        return@withContext null
      }
      val isNetworkStream = videoFilePath.matches(Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://.*"))
      if (isNetworkStream) return@withContext null

      val videoFileName = videoFilePath.substringAfterLast('/')
      val baseName = videoFileName.substringBeforeLast('.', videoFileName)

      // Already downloaded this file+language before (e.g. replayed) — reuse it
      // instead of spending another quota unit.
      val cachedFile = File(cacheDir, cacheFileName(baseName, preferredLang))
      if (cachedFile.exists() && cachedFile.length() > 0) {
        Log.d(TAG, "Reusing cached OpenSubtitles file for $videoFileName ($preferredLang)")
        return@withContext cachedFile
      }

      val parsed = MediaTitleParser.parse(videoFilePath)
      val (query, season, episode) = when (parsed) {
        is MediaTitleResult.Movie -> Triple(parsed.title, null, null)
        is MediaTitleResult.TvEpisode -> Triple(parsed.title, parsed.season, parsed.episode)
      }
      if (query.isBlank()) return@withContext null

      val results = apiClient.search(query, preferredLang, season, episode)
      val bestMatch = results.firstOrNull { it.attributes.files.isNotEmpty() } ?: run {
        Log.d(TAG, "No OpenSubtitles results for '$query' ($preferredLang)")
        return@withContext null
      }
      val fileId = bestMatch.attributes.files.first().fileId

      val download = apiClient.requestDownload(fileId) ?: return@withContext null
      val link = download.link ?: return@withContext null
      val bytes = apiClient.downloadFileBytes(link) ?: return@withContext null

      runCatching {
        cachedFile.writeBytes(bytes)
      }.onFailure {
        Log.e(TAG, "Failed to write downloaded subtitle to cache", it)
        return@withContext null
      }

      Log.d(TAG, "Downloaded OpenSubtitles subtitle for $videoFileName ($preferredLang)")
      cachedFile
    }

  // Deterministic per video+language, so a replay or a second file in the
  // same show reuses/refreshes independently rather than colliding.
  private fun cacheFileName(
    baseName: String,
    languageCode: String,
  ): String {
    val safeBase = baseName.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(120)
    return "$safeBase.$languageCode.opensubtitles.srt"
  }
}
