package app.marlboroadvance.mpvex.metadata.parser

/**
 * Walks up a file's ancestor folders to find the one that actually names
 * the show or movie, skipping past generic organizational folders like
 * "Season 1" along the way. This is chunk 3c, and it leans on 3a
 * ([TitleExtractor]) and 3b ([SeasonEpisodeExtractor]); it doesn't clean
 * or search anything itself.
 *
 * Example: for ".../X-Men 97/Season 1/S01E05.mkv", the ancestor list
 * (nearest folder first) is ["Season 1", "X-Men 97", ...]. "Season 1" is
 * recognized as generic and skipped; "X-Men 97" is returned as the
 * title-source folder.
 *
 * If no usable folder is found — e.g. a movie sitting directly inside a
 * flat "Movies" folder with no per-movie subfolder — this returns null,
 * and the caller (3d's MediaTitleParser) is expected to fall back to
 * extracting the title from the filename itself instead.
 *
 * Known limitation, same shape as the year-vs-title ambiguity in 3a: a
 * folder that is *itself* just digits (e.g. a show genuinely named "24")
 * is indistinguishable from a padded season/disc folder ("01", "02") by
 * text alone, so it gets skipped like any other numeric folder. Fixing
 * that needs a title lookup, not more regex — the app's planned manual
 * rename flow is the intended escape hatch for that case.
 */
object FolderWalker {
  // Common top-level library folder names. Hitting one of these means
  // we've run out of real folders to check — walking further up would
  // only reach device/storage-level folders, so we stop and report "no
  // folder title found" rather than skip past it and keep climbing.
  private val LIBRARY_ROOT_NAMES =
    setOf(
      "movies", "movie", "tv shows", "tv", "tvshows", "series", "shows",
      "anime", "videos", "video", "downloads", "download", "media", "library",
    )

  // Folders that organize bonus/extra content rather than naming a show or movie.
  private val UTILITY_FOLDER_NAMES =
    setOf(
      "extras", "specials", "special features", "bonus", "bonus features",
      "featurettes", "behind the scenes", "deleted scenes", "interviews",
      "scenes", "shorts", "trailers", "other", "misc",
    )

  // A bare 1-2 digit folder — the common shape for a padded season/disc
  // folder ("01", "02"). Capped at 2 digits so it doesn't also eat a
  // 3-4 digit year folder like "2019".
  private val NUMERIC_FOLDER_REGEX = Regex("""^\d{1,2}$""")

  // "Disc 1", "CD1", "Part 2", "Vol. 3"
  private val DISC_OR_VOLUME_REGEX = Regex("""(?i)^(disc|disk|cd|part|vol(?:ume)?)[\s._-]?\d{1,2}$""")

  private const val MAX_WALK_DEPTH = 6

  /**
   * Returns the raw (uncleaned) name of the ancestor folder that names
   * the show/movie, or null if none of [ancestorFolders] look like one.
   * Run the result through [TitleExtractor.extractSearchableTitle]
   * before using it as a search query.
   *
   * @param ancestorFolders folder names ordered nearest-parent-first,
   *   e.g. ["Season 1", "X-Men 97", "TV Shows", "Movies & TV"].
   */
  fun findTitleFolder(ancestorFolders: List<String>): String? {
    for ((index, folder) in ancestorFolders.withIndex()) {
      if (index >= MAX_WALK_DEPTH) return null

      val normalized = folder.trim().lowercase()
      if (normalized in LIBRARY_ROOT_NAMES) return null
      if (isGenericFolder(folder, normalized)) continue

      return folder
    }
    return null
  }

  /**
   * Convenience: splits a filesystem path into an ancestor-folder list
   * suitable for [findTitleFolder], nearest-parent-first, excluding the
   * file itself. E.g. "/storage/emulated/0/TV/X-Men 97/Season 1/s01e05.mkv"
   * -> ["Season 1", "X-Men 97", "TV", "0", "emulated", "storage"].
   * The full climb up to the storage root is harmless here since
   * [findTitleFolder]'s own depth cap and root-name check stop it well
   * before that.
   */
  fun ancestorFoldersOf(filePath: String): List<String> =
    filePath
      .split('/')
      .filter { it.isNotBlank() }
      .dropLast(1) // drop the filename itself
      .asReversed()

  private fun isGenericFolder(
    folder: String,
    normalized: String,
  ): Boolean =
    SeasonEpisodeExtractor.isSeasonOnlyFolderName(folder) ||
      normalized in UTILITY_FOLDER_NAMES ||
      NUMERIC_FOLDER_REGEX.matches(normalized) ||
      DISC_OR_VOLUME_REGEX.matches(normalized) ||
      TitleExtractor.extractSearchableTitle(folder).isBlank()
}
