package app.marlboroadvance.mpvex.metadata.parser

/**
 * Structured result of parsing one local media file path — what chunk
 * 4's scan repository will get back per file, ready to feed into a TMDB
 * search (and from there into [LibraryMovieEntity]/[LibraryEpisodeEntity]).
 *
 * [MediaTitleResult.Movie.year] and [MediaTitleResult.TvEpisode.season]/
 * [episode] are best-effort hints, not guarantees — `episode == null` on
 * a [TvEpisode] means the file was recognized as TV (usually because it
 * sits in a "Season N" folder) but no episode number could be pulled out
 * of the filename itself; the scan repository should treat that the same
 * as an unmatched file (surfaced via the CHECK NAME status) rather than
 * guess.
 */
sealed class MediaTitleResult {
  data class Movie(
    val title: String,
    val year: Int?,
    val localFilePath: String,
  ) : MediaTitleResult()

  data class TvEpisode(
    val title: String,
    val season: Int?,
    val episode: Int?,
    val episodeEnd: Int?,
    val localFilePath: String,
  ) : MediaTitleResult()
}

/**
 * Single entry point for chunk 4: give it one file path, get back a
 * classified, cleaned [MediaTitleResult]. This is chunk 3d — it does no
 * parsing of its own beyond movie/TV classification and year-sniffing;
 * everything else is 3a ([TitleExtractor]), 3b
 * ([SeasonEpisodeExtractor]), and 3c ([FolderWalker]) doing their jobs.
 */
object MediaTitleParser {
  // Same shape as TitleExtractor's year regex — kept separate because 3a
  // deliberately discards the year once it's decided the title doesn't
  // need it, but a movie's year is genuinely useful structured output
  // (it sharpens the eventual TMDB search), so we look for it here too.
  private val YEAR_REGEX = Regex("""(?<!\d)(19\d{2}|20\d{2})(?!\d)""")

  fun parse(filePath: String): MediaTitleResult {
    val filename = filePath.substringAfterLast('/')
    val ancestorFolders = FolderWalker.ancestorFoldersOf(filePath)
    val nearestFolder = ancestorFolders.firstOrNull()

    val seFromFilename = SeasonEpisodeExtractor.extract(filename)
    val seFromNearestFolder = nearestFolder?.let { SeasonEpisodeExtractor.extract(it) }

    val titleFolder = FolderWalker.findTitleFolder(ancestorFolders)
    val titleSource = titleFolder ?: filename
    val title = TitleExtractor.extractSearchableTitle(titleSource)

    return if (isTvEpisode(seFromFilename, seFromNearestFolder)) {
      MediaTitleResult.TvEpisode(
        title = title,
        season = seFromFilename?.season ?: seFromNearestFolder?.season,
        episode = seFromFilename?.episode,
        episodeEnd = seFromFilename?.episodeEnd,
        localFilePath = filePath,
      )
    } else {
      MediaTitleResult.Movie(
        title = title,
        year = extractYear(titleSource) ?: extractYear(filename),
        localFilePath = filePath,
      )
    }
  }

  /**
   * A file is TV if either the filename itself carries a season and/or
   * episode marker, or — for the bare-numbering files 3b intentionally
   * doesn't parse (e.g. "06.mkv" inside a "Season 2" folder) — its
   * nearest parent folder is a recognized season folder. A movie is
   * anything that clears neither bar.
   */
  private fun isTvEpisode(
    fromFilename: SeasonEpisodeMatch?,
    fromNearestFolder: SeasonEpisodeMatch?,
  ): Boolean =
    fromFilename?.episode != null ||
      fromFilename?.season != null ||
      fromNearestFolder?.season != null

  // Takes the LAST year-shaped token, not the first: release-year
  // convention places the year after the title ("Title.Year.Tags"), and
  // taking the first match breaks on a title that is itself a year
  // (folder "1917 (2019)" would otherwise report year=1917, the movie's
  // own title, instead of 2019, its actual release year).
  private fun extractYear(name: String): Int? =
    YEAR_REGEX.findAll(name).lastOrNull()?.value?.toIntOrNull()
}
