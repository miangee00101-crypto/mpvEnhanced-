package app.marlboroadvance.mpvex.metadata.scan

import android.util.Log
import app.marlboroadvance.mpvex.database.dao.LibraryEpisodeDao
import app.marlboroadvance.mpvex.database.dao.LibraryMatchStatusDao
import app.marlboroadvance.mpvex.database.dao.LibraryMovieDao
import app.marlboroadvance.mpvex.database.dao.LibrarySeasonDao
import app.marlboroadvance.mpvex.database.dao.LibraryShowDao
import app.marlboroadvance.mpvex.database.entities.LibraryEpisodeEntity
import app.marlboroadvance.mpvex.database.entities.LibraryMatchStatus
import app.marlboroadvance.mpvex.database.entities.LibraryMatchStatusEntity
import app.marlboroadvance.mpvex.database.entities.LibraryMediaType
import app.marlboroadvance.mpvex.database.entities.LibraryMovieEntity
import app.marlboroadvance.mpvex.database.entities.LibrarySeasonEntity
import app.marlboroadvance.mpvex.database.entities.LibraryShowEntity
import app.marlboroadvance.mpvex.metadata.model.RatingsBundle
import app.marlboroadvance.mpvex.metadata.model.TmdbCredits
import app.marlboroadvance.mpvex.metadata.model.encodeCastMember
import app.marlboroadvance.mpvex.metadata.model.TmdbMovieDetails
import app.marlboroadvance.mpvex.metadata.model.TmdbMovieSearchResult
import app.marlboroadvance.mpvex.metadata.model.TmdbSeasonDetails
import app.marlboroadvance.mpvex.metadata.model.TmdbTvDetails
import app.marlboroadvance.mpvex.metadata.network.MdblistApiClient
import app.marlboroadvance.mpvex.metadata.network.OmdbApiClient
import app.marlboroadvance.mpvex.metadata.network.TmdbApiClient
import app.marlboroadvance.mpvex.metadata.parser.MediaTitleParser
import app.marlboroadvance.mpvex.metadata.parser.MediaTitleResult
import app.marlboroadvance.mpvex.preferences.MetadataPreferences
import app.marlboroadvance.mpvex.preferences.SubtitlesPreferences
import app.marlboroadvance.mpvex.subtitles.OpenSubtitlesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/**
 * Chunk 4 — the piece that actually populates the library. Walks the
 * configured folder(s), runs every video file through [MediaTitleParser],
 * resolves each result against TMDB (+ mdblist for real ratings, + OMDb for
 * real per-episode IMDb ratings), reads local resolution off disk, and
 * writes the outcome into Room. Every path it touches gets a
 * [LibraryMatchStatusEntity] row, matched or not, so the Sync Status screen
 * (chunk 7) always has something to show.
 *
 * Chunk 12 follow-up — also fires an OpenSubtitles auto-download (chunk 8's
 * [OpenSubtitlesRepository]) for files that are newly matched or changed
 * *this run*. Files that were already scanned and are unchanged on disk hit
 * the early-return skip check in processMovie/processTvEpisode before
 * subtitle logic is reached, so a routine re-scan of an already-synced
 * library never re-triggers downloads for it — only genuinely new/modified
 * files do. See [maybeDownloadSubtitle] for the local-sidecar-only
 * detection this uses instead of the embedded-track check the player does.
 */
class ScanRepository(
  private val metadataPreferences: MetadataPreferences,
  private val subtitlesPreferences: SubtitlesPreferences,
  private val openSubtitlesRepository: OpenSubtitlesRepository,
  private val tmdbApiClient: TmdbApiClient,
  private val mdblistApiClient: MdblistApiClient,
  private val omdbApiClient: OmdbApiClient,
  private val libraryShowDao: LibraryShowDao,
  private val librarySeasonDao: LibrarySeasonDao,
  private val libraryEpisodeDao: LibraryEpisodeDao,
  private val libraryMovieDao: LibraryMovieDao,
  private val libraryMatchStatusDao: LibraryMatchStatusDao,
) {
  companion object {
    private const val TAG = "ScanRepository"
    private val VIDEO_EXTENSIONS =
      setOf("mkv", "mp4", "avi", "mov", "webm", "m4v", "ts", "m2ts", "wmv", "flv", "3gp")

    /** How many top search hits get a full details fetch to check runtime against. */
    private const val RUNTIME_MATCH_CANDIDATE_LIMIT = 5

    /** How close (in minutes) a candidate's TMDB runtime must be to the local file's to count as a match. */
    private const val RUNTIME_TOLERANCE_MINUTES = 3
  }

  /** Per-run caches so one library scan never hits the same TMDB/OMDb/mdblist endpoint twice for the same thing. */
  private class ScanCaches {
    val tvSearchByTitle = mutableMapOf<String, Int?>()
    val movieSearchResultsByTitleYear = mutableMapOf<String, List<TmdbMovieSearchResult>>()
    val movieDetailsById = mutableMapOf<Int, TmdbMovieDetails?>()
    val tvDetailsById = mutableMapOf<Int, TmdbTvDetails?>()
    val seasonDetailsByShowSeason = mutableMapOf<Pair<Int, Int>, TmdbSeasonDetails?>()
    val ratingsByImdbId = mutableMapOf<String, RatingsBundle?>()
    val omdbRatingsByImdbSeason = mutableMapOf<Pair<String, Int>, Map<Int, Double>>()
  }

  /**
   * Full scan: walks every configured library folder, matches every video
   * file it finds, and removes DB rows for anything that used to be scanned
   * but is no longer on disk (deleted or moved out of the library folders).
   */
  suspend fun scanLibrary() =
    withContext(Dispatchers.IO) {
      val folders = metadataPreferences.libraryFolders.get()
      if (folders.isEmpty()) {
        Log.i(TAG, "No library folders configured, skipping scan")
        return@withContext
      }

      val videoFiles = folders.flatMap { walkVideoFiles(it) }
      val caches = ScanCaches()

      for (file in videoFiles) {
        runCatching { processFile(file, overrideTitle = null, caches = caches) }
          .onFailure { Log.e(TAG, "Failed to process ${file.absolutePath}", it) }
      }

      cleanupRemovedPaths(currentPaths = videoFiles.map { it.absolutePath }.toSet())
    }

  /**
   * Re-runs matching for a single path with a user-supplied corrected title
   * — what chunk 7's inline fix/rename button on the Sync Status screen
   * calls. Persists the override so future full scans keep using it.
   */
  suspend fun rematch(
    path: String,
    overrideTitle: String,
  ) = withContext(Dispatchers.IO) {
    val file = File(path)
    if (!file.exists()) {
      Log.w(TAG, "rematch() called on a path that no longer exists: $path")
      return@withContext
    }
    libraryMatchStatusDao.setManualOverride(path, overrideTitle)
    processFile(file, overrideTitle = overrideTitle, caches = ScanCaches())
  }

  // ==========================================================================
  // Per-file processing
  // ==========================================================================

  private suspend fun processFile(
    file: File,
    overrideTitle: String?,
    caches: ScanCaches,
  ) {
    val path = file.absolutePath
    val dateModified = file.lastModified()
    val parsed = MediaTitleParser.parse(path)

    when (parsed) {
      is MediaTitleResult.Movie -> processMovie(parsed, overrideTitle, dateModified, caches)
      is MediaTitleResult.TvEpisode -> processTvEpisode(parsed, overrideTitle, dateModified, caches)
    }
  }

  private suspend fun processMovie(
    movie: MediaTitleResult.Movie,
    overrideTitle: String?,
    dateModified: Long,
    caches: ScanCaches,
  ) {
    val path = movie.localFilePath
    val searchTitle = overrideTitle ?: movie.title

    // Skip re-fetching everything if this exact file was already matched and
    // hasn't changed on disk since — keeps repeat scans cheap on API calls.
    val existing = libraryMovieDao.getByPath(path)
    if (overrideTitle == null && existing != null && existing.dateModified == dateModified) {
      return
    }

    if (metadataPreferences.tmdbApiKey.get().isBlank()) {
      markError(path, LibraryMediaType.MOVIE, movie.title, movie.year, "TMDB API key not configured")
      return
    }

    // Read local file properties up front — the runtime is needed as a
    // disambiguation signal below, not just for display.
    val quality = VideoQualityProber.probe(path)

    val details = resolveMovieDetails(searchTitle, movie.year, quality.durationMinutes, caches)
    if (details == null) {
      val reason = if (movie.year == null) {
        "No confident TMDB match for \"$searchTitle\" — no year in filename" +
          (quality.durationMinutes?.let { " and none of the candidates matched the file's runtime (~$it min)" } ?: "")
      } else {
        "No TMDB match found for \"$searchTitle\" (${movie.year})"
      }
      markNeedsRename(path, LibraryMediaType.MOVIE, movie.title, movie.year, reason)
      return
    }

    val imdbId = details.externalIds?.imdbId
    val ratings = imdbId?.let { id -> caches.ratingsByImdbId.getOrPut(id) { mdblistApiClient.getRatingsByImdbId(id) } }

    libraryMovieDao.upsert(
      LibraryMovieEntity(
        localFilePath = path,
        tmdbId = details.id,
        imdbId = imdbId,
        title = details.title.ifBlank { movie.title },
        overview = details.overview,
        posterPath = details.posterPath,
        backdropPath = details.backdropPath,
        releaseDate = details.releaseDate,
        runtimeMinutes = details.runtime,
        tmdbRating = details.voteAverage,
        imdbRating = ratings?.imdbRating,
        imdbVotes = ratings?.imdbVotes,
        rottenTomatoesRating = ratings?.rottenTomatoesRating,
        metacriticRating = ratings?.metacriticRating,
        genres = details.genres.joinToString(", ") { it.name },
        directors = details.credits?.directors?.joinToString(", ") { it.name } ?: "",
        castEncoded = encodeCast(details.credits),
        contentRating = details.usCertification(),
        logoPath = details.bestLogoPath(),
        videoWidth = quality.width,
        videoHeight = quality.height,
        qualityLabel = quality.label,
        videoCodec = quality.videoCodec,
        audioCodec = quality.audioCodec,
        audioChannelLayout = quality.audioChannelLayout,
        dateModified = dateModified,
      ),
    )

    markMatched(path, LibraryMediaType.MOVIE, movie.title, movie.year, details.id)
    maybeDownloadSubtitle(path)
  }

  // ==========================================================================
  // Movie matching — runtime-assisted disambiguation
  // ==========================================================================

  /**
   * Resolves a movie title (+ optional year) to TMDB details.
   *
   * - Year present and search returns exactly one hit: use it (year already
   *   narrows enough — matches the original chunk 4 behavior).
   * - Year present but search comes back empty: the parsed year may just be
   *   wrong (bad filename tag), so retry once with no year filter and fall
   *   through to the year-less path below rather than giving up.
   * - Year present and search returns multiple hits, or year absent
   *   entirely: don't blindly take the first result. Fetch details for the
   *   top few candidates and compare each one's TMDB runtime against the
   *   local file's actual runtime (probed off the file itself). The
   *   closest candidate within [RUNTIME_TOLERANCE_MINUTES] wins; if none
   *   are close enough (or the local runtime couldn't be read), this
   *   returns null so the caller routes the file into the CHECK NAME queue
   *   instead of silently guessing.
   */
  private suspend fun resolveMovieDetails(
    searchTitle: String,
    year: Int?,
    localRuntimeMinutes: Int?,
    caches: ScanCaches,
  ): TmdbMovieDetails? {
    if (year != null) {
      val withYear = searchMovieCached(caches, searchTitle, year)
      when (withYear.size) {
        0 -> {
          // Fall through to a year-less search below instead of giving up.
        }
        1 -> return movieDetailsCached(caches, withYear.first().id)
        else -> {
          val disambiguated = pickBestMovieMatch(withYear, localRuntimeMinutes, caches)
          // Preserve the old "take the top hit" behavior as a last resort
          // when there's no local runtime to check against (e.g. the probe
          // failed) — a year plus multiple hits is already a decent signal.
          return disambiguated ?: if (localRuntimeMinutes == null) movieDetailsCached(caches, withYear.first().id) else null
        }
      }
    }

    val candidates = searchMovieCached(caches, searchTitle, null)
    return when (candidates.size) {
      0 -> null
      1 -> movieDetailsCached(caches, candidates.first().id)
      else -> pickBestMovieMatch(candidates, localRuntimeMinutes, caches)
    }
  }

  private suspend fun searchMovieCached(
    caches: ScanCaches,
    title: String,
    year: Int?,
  ): List<TmdbMovieSearchResult> {
    val key = "$title|${year ?: ""}"
    return caches.movieSearchResultsByTitleYear.getOrPut(key) { tmdbApiClient.searchMovie(title, year) }
  }

  private suspend fun movieDetailsCached(
    caches: ScanCaches,
    tmdbId: Int,
  ): TmdbMovieDetails? = caches.movieDetailsById.getOrPut(tmdbId) { tmdbApiClient.getMovieDetails(tmdbId) }

  /**
   * Fetches details for the top [RUNTIME_MATCH_CANDIDATE_LIMIT] candidates
   * and returns whichever one has the closest runtime to the local file,
   * as long as it's within [RUNTIME_TOLERANCE_MINUTES]. Returns null (no
   * confident pick) if the local runtime is unknown or nothing is close
   * enough — the caller treats that as "couldn't determine metadata".
   */
  private suspend fun pickBestMovieMatch(
    candidates: List<TmdbMovieSearchResult>,
    localRuntimeMinutes: Int?,
    caches: ScanCaches,
  ): TmdbMovieDetails? {
    if (localRuntimeMinutes == null) return null

    return candidates
      .take(RUNTIME_MATCH_CANDIDATE_LIMIT)
      .mapNotNull { candidate ->
        val details = movieDetailsCached(caches, candidate.id) ?: return@mapNotNull null
        val runtime = details.runtime ?: return@mapNotNull null
        val diffMinutes = kotlin.math.abs(runtime - localRuntimeMinutes)
        details to diffMinutes
      }
      .filter { (_, diff) -> diff <= RUNTIME_TOLERANCE_MINUTES }
      .minByOrNull { (_, diff) -> diff }
      ?.first
  }

  private suspend fun processTvEpisode(
    episode: MediaTitleResult.TvEpisode,
    overrideTitle: String?,
    dateModified: Long,
    caches: ScanCaches,
  ) {
    val path = episode.localFilePath
    val searchTitle = overrideTitle ?: episode.title

    // Per MediaTitleParser's contract: no episode number means the file
    // could not be confidently parsed as TV, even though it landed here —
    // treat it the same as an unmatched file rather than guessing.
    if (episode.episode == null) {
      markNeedsRename(path, LibraryMediaType.TV, episode.title, null, "Could not determine episode number for \"${episode.title}\"")
      return
    }
    val seasonNumber = episode.season ?: 1

    val existing = libraryEpisodeDao.getByPath(path)
    if (overrideTitle == null && existing != null && existing.dateModified == dateModified) {
      return
    }

    if (metadataPreferences.tmdbApiKey.get().isBlank()) {
      markError(path, LibraryMediaType.TV, episode.title, null, "TMDB API key not configured")
      return
    }

    val showTmdbId = caches.tvSearchByTitle.getOrPut(searchTitle) {
      tmdbApiClient.searchTv(searchTitle).firstOrNull()?.id
    }

    if (showTmdbId == null) {
      markNeedsRename(path, LibraryMediaType.TV, episode.title, null, "No TMDB match found for \"$searchTitle\"")
      return
    }

    val showDetails = caches.tvDetailsById.getOrPut(showTmdbId) { tmdbApiClient.getTvDetails(showTmdbId) }
    if (showDetails == null) {
      markError(path, LibraryMediaType.TV, episode.title, null, "Failed to fetch TMDB details for show id $showTmdbId")
      return
    }

    val seasonDetails = caches.seasonDetailsByShowSeason.getOrPut(showTmdbId to seasonNumber) {
      tmdbApiClient.getSeasonDetails(showTmdbId, seasonNumber)
    }
    val tmdbEpisode = seasonDetails?.episodes?.firstOrNull { it.episodeNumber == episode.episode }

    if (tmdbEpisode == null) {
      markNeedsRename(
        path,
        LibraryMediaType.TV,
        episode.title,
        null,
        "Matched show \"${showDetails.name}\" but couldn't find S${seasonNumber}E${episode.episode} on TMDB",
      )
      return
    }

    val imdbId = showDetails.externalIds?.imdbId
    val ratings = imdbId?.let { id -> caches.ratingsByImdbId.getOrPut(id) { mdblistApiClient.getRatingsByImdbId(id) } }
    val omdbSeasonRatings =
      imdbId?.let { id ->
        caches.omdbRatingsByImdbSeason.getOrPut(id to seasonNumber) {
          omdbApiClient.getEpisodeRatingsForSeason(id, seasonNumber)
        }
      } ?: emptyMap()
    val quality = VideoQualityProber.probe(path)

    // Upsert show (once per show per run is fine — it's cheap and keeps
    // ratings/season-count fresh even if the show row already existed).
    libraryShowDao.upsert(
      LibraryShowEntity(
        tmdbId = showDetails.id,
        imdbId = imdbId,
        name = showDetails.name.ifBlank { episode.title },
        overview = showDetails.overview,
        posterPath = showDetails.posterPath,
        backdropPath = showDetails.backdropPath,
        firstAirDate = showDetails.firstAirDate,
        tmdbRating = showDetails.voteAverage,
        imdbRating = ratings?.imdbRating,
        imdbVotes = ratings?.imdbVotes,
        rottenTomatoesRating = ratings?.rottenTomatoesRating,
        metacriticRating = ratings?.metacriticRating,
        numberOfSeasons = showDetails.numberOfSeasons,
        numberOfEpisodes = showDetails.numberOfEpisodes,
        genres = showDetails.genres.joinToString(", ") { it.name },
        directors = showDetails.credits?.directors?.joinToString(", ") { it.name } ?: "",
        castEncoded = encodeCast(showDetails.credits),
        contentRating = showDetails.usCertification(),
        logoPath = showDetails.bestLogoPath(),
        status = showDetails.status,
        localFolderPath = File(path).parentFile?.absolutePath ?: path,
      ),
    )

    seasonDetails?.let {
      librarySeasonDao.upsert(
        LibrarySeasonEntity(
          showTmdbId = showDetails.id,
          seasonNumber = it.seasonNumber,
          name = it.name,
          posterPath = it.posterPath,
          airDate = it.airDate,
          episodeCount = it.episodes.size,
        ),
      )
    }

    // A combined-range file (e.g. "s01e01-e02.mkv") only gets one row: the
    // entity's primary key is the file path, so it's stored under its
    // starting episode number. episodeEnd isn't persisted per-episode —
    // that'd need a schema change (one row per episode number, not per file).
    libraryEpisodeDao.upsert(
      LibraryEpisodeEntity(
        localFilePath = path,
        showTmdbId = showDetails.id,
        seasonNumber = seasonNumber,
        episodeNumber = tmdbEpisode.episodeNumber,
        name = tmdbEpisode.name,
        overview = tmdbEpisode.overview,
        stillPath = tmdbEpisode.stillPath,
        airDate = tmdbEpisode.airDate,
        tmdbVoteAverage = tmdbEpisode.voteAverage,
        imdbRating = omdbSeasonRatings[tmdbEpisode.episodeNumber],
        runtimeMinutes = tmdbEpisode.runtime,
        videoWidth = quality.width,
        videoHeight = quality.height,
        qualityLabel = quality.label,
        videoCodec = quality.videoCodec,
        audioCodec = quality.audioCodec,
        audioChannelLayout = quality.audioChannelLayout,
        dateModified = dateModified,
      ),
    )

    markMatched(path, LibraryMediaType.TV, episode.title, null, showDetails.id)
    maybeDownloadSubtitle(path)
  }

  // ==========================================================================
  // Match status bookkeeping
  // ==========================================================================

  private suspend fun markMatched(
    path: String,
    mediaType: LibraryMediaType,
    detectedTitle: String,
    detectedYear: Int?,
    matchedTmdbId: Int,
  ) {
    val existing = libraryMatchStatusDao.getByPath(path)
    libraryMatchStatusDao.upsert(
      LibraryMatchStatusEntity(
        localPath = path,
        mediaType = mediaType,
        status = LibraryMatchStatus.MATCHED,
        detectedTitle = detectedTitle,
        detectedYear = detectedYear,
        matchedTmdbId = matchedTmdbId,
        manualOverrideTitle = existing?.manualOverrideTitle,
        errorMessage = null,
      ),
    )
  }

  private suspend fun markNeedsRename(
    path: String,
    mediaType: LibraryMediaType,
    detectedTitle: String,
    detectedYear: Int?,
    reason: String,
  ) {
    val existing = libraryMatchStatusDao.getByPath(path)
    libraryMatchStatusDao.upsert(
      LibraryMatchStatusEntity(
        localPath = path,
        mediaType = mediaType,
        status = LibraryMatchStatus.NEEDS_RENAME,
        detectedTitle = detectedTitle,
        detectedYear = detectedYear,
        matchedTmdbId = null,
        manualOverrideTitle = existing?.manualOverrideTitle,
        errorMessage = reason,
      ),
    )
  }

  private suspend fun markError(
    path: String,
    mediaType: LibraryMediaType,
    detectedTitle: String,
    detectedYear: Int?,
    reason: String,
  ) {
    val existing = libraryMatchStatusDao.getByPath(path)
    libraryMatchStatusDao.upsert(
      LibraryMatchStatusEntity(
        localPath = path,
        mediaType = mediaType,
        status = LibraryMatchStatus.ERROR,
        detectedTitle = detectedTitle,
        detectedYear = detectedYear,
        matchedTmdbId = null,
        manualOverrideTitle = existing?.manualOverrideTitle,
        errorMessage = reason,
      ),
    )
  }

  // ==========================================================================
  // Cleanup — files deleted from disk since the last scan
  // ==========================================================================

  private suspend fun cleanupRemovedPaths(currentPaths: Set<String>) {
    val previouslyScanned = libraryMatchStatusDao.getAllScannedPaths()
    val removedPaths = previouslyScanned.filterNot { it in currentPaths }
    if (removedPaths.isEmpty()) return

    for (path in removedPaths) {
      val status = libraryMatchStatusDao.getByPath(path) ?: continue
      when (status.mediaType) {
        LibraryMediaType.MOVIE -> {
          libraryMovieDao.deleteByPath(path)
        }
        LibraryMediaType.TV -> {
          val episode = libraryEpisodeDao.getByPath(path)
          libraryEpisodeDao.deleteByPath(path)
          // Pure local-only library: once a show's last local episode file
          // is gone, the show itself disappears from Home too.
          val showTmdbId = episode?.showTmdbId ?: status.matchedTmdbId
          if (showTmdbId != null && libraryEpisodeDao.countForShow(showTmdbId) == 0) {
            librarySeasonDao.deleteForShow(showTmdbId)
            libraryShowDao.deleteByTmdbId(showTmdbId)
          }
        }
      }
      libraryMatchStatusDao.deleteByPath(path)
    }
  }

  // ==========================================================================
  // Chunk 12 follow-up — subtitle fetch for newly-matched files
  // ==========================================================================

  /**
   * Fires OpenSubtitles auto-download for a file that was just (re)matched
   * this scan run. Only called from the two markMatched() call sites above,
   * which — thanks to the "unchanged since last scan" early-return in
   * processMovie/processTvEpisode — only fire for files that are new to the
   * library or have changed on disk. A routine background re-scan of an
   * already-synced library therefore doesn't re-check every file's subs on
   * every run, only the delta.
   *
   * Doesn't use the player's "existingSubtitleLanguages" embedded-track
   * check (autoloadSubtitles / getLoadedSubtitleLanguages in PlayerActivity)
   * since that needs a live mpv instance to read the container's track
   * list — nothing's playing during a background scan. Instead this skips
   * the download entirely if *any* local sidecar subtitle file already
   * sits next to the video, regardless of its language. That's coarser
   * than the playback-time check (a file with only an embedded English
   * track and no sidecar file would still get a downloaded one), but it's
   * the only container-agnostic signal available without probing every
   * file with something like MediaExtractor, which isn't worth the cost
   * across a full library scan.
   */
  private suspend fun maybeDownloadSubtitle(path: String) {
    if (!subtitlesPreferences.openSubtitlesAutoDownloadEnabled.get()) return
    if (hasLocalSubtitleSidecar(path)) return

    runCatching {
      openSubtitlesRepository.autoDownloadForVideo(path, existingSubtitleLanguages = emptySet())
    }.onFailure {
      Log.e(TAG, "Background subtitle download failed for $path", it)
    }
  }

  private fun hasLocalSubtitleSidecar(path: String): Boolean {
    val videoFile = File(path)
    val directory = videoFile.parentFile ?: return false
    val baseName = videoFile.name.substringBeforeLast('.')

    return directory.listFiles()?.any { file ->
      file.isFile &&
        isSubtitleFile(file.name) &&
        file.nameWithoutExtension.startsWith(baseName, ignoreCase = true)
    } ?: false
  }

  private fun isSubtitleFile(fileName: String): Boolean {
    val lower = fileName.lowercase(Locale.ROOT)
    return lower.endsWith(".srt") ||
      lower.endsWith(".ass") ||
      lower.endsWith(".ssa") ||
      lower.endsWith(".vtt") ||
      lower.endsWith(".sub")
  }

  // ==========================================================================
  // Helpers
  // ==========================================================================

  private fun walkVideoFiles(folderPath: String): List<File> {
    val root = File(folderPath)
    if (!root.exists() || !root.isDirectory) {
      Log.w(TAG, "Configured library folder does not exist or isn't a directory: $folderPath")
      return emptyList()
    }
    return root.walkTopDown()
      .filter { it.isFile && it.extension.lowercase() in VIDEO_EXTENSIONS }
      .toList()
  }

  private fun encodeCast(credits: TmdbCredits?): String =
    credits
      ?.cast
      ?.sortedBy { it.order }
      ?.take(10)
      ?.joinToString(";;") { encodeCastMember(it.name, it.character, it.profilePath) }
      ?: ""
}
