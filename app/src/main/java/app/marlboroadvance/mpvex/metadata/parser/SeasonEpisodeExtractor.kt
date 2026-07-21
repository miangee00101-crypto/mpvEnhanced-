package app.marlboroadvance.mpvex.metadata.parser

/**
 * Result of pulling a season/episode marker out of a filename or folder
 * name. [episodeEnd] is set for multi-episode files that span a range
 * (e.g. "S01E05-E06" or "S01E05-06" -> episode=5, episodeEnd=6); it's
 * null for the (much more common) single-episode case.
 *
 * Either field alone can be non-null: a folder named "Season 2" yields
 * (season=2, episode=null), and a bare "Episode 5" yields
 * (season=null, episode=5).
 */
data class SeasonEpisodeMatch(
  val season: Int?,
  val episode: Int?,
  val episodeEnd: Int? = null,
)

/**
 * Pulls S01E05-style season/episode numbers out of a raw filename or
 * folder name. This is chunk 3b — it only extracts the numbers; cleaning
 * the rest of the name into a searchable title is [TitleExtractor] (3a).
 * Deliberately works on the RAW (un-cleaned) name, since separators like
 * "." and "-" carry meaning here (e.g. distinguishing "S01E05-E06" from
 * "S01E05" followed by an unrelated "-GROUP" tag).
 *
 * Supported forms, tried in order of reliability:
 *  - "S01E05", "S1E5", "S01.E05", multi-episode "S01E05E06" /
 *    "S01E05-E06" / "S01E05-06"
 *  - "1x05", "01x05", "1x05-06"
 *  - "Season 1" and "Episode 5" as separate words, found independently
 *    and combined (so "Season 01 Episode 05" and a bare "Season 2"
 *    folder both work)
 *  - a bare "S01" / "s1" folder name (season only)
 *
 * Not handled by design: bare anime-style numbering with no S/E marker
 * at all (e.g. "Show Name - 05.mkv") — too easy to confuse with a
 * resolution/year/random digit without a title database to check
 * against, so out of scope for this chunk.
 */
object SeasonEpisodeExtractor {
  private val STANDARD_REGEX =
    Regex("""(?i)\bS(\d{1,2})[\s._-]?E(\d{1,3})(?:[\s._-]?E(\d{1,3})|-(\d{1,3}))?\b""")

  // "1x05", "01x05-06". Requires a literal 'x' with no space, so it
  // won't fire on spaced-out numbers like "2 Fast 2 Furious".
  private val ALT_X_REGEX = Regex("""(?i)\b(\d{1,2})x(\d{1,3})(?:-(\d{1,3}))?\b""")

  private val SEASON_WORD_REGEX = Regex("""(?i)\bSeason[\s._-]?(\d{1,2})\b""")
  private val EPISODE_WORD_REGEX = Regex("""(?i)\bEp(?:isode)?[\s._-]?(\d{1,3})\b""")

  // Bare "S01" / "s1" with no "Season" word and no episode attached —
  // typically a season-only folder name. Only consulted as a last
  // resort, after the combined SxxExx form above has already had a
  // chance to match, so it never steals the season digits out of a
  // proper "S01E05".
  private val BARE_SEASON_REGEX = Regex("""(?i)\bS(\d{1,2})\b""")

  /** Returns the season/episode info found in [rawName], or null if none of the supported forms match. */
  fun extract(rawName: String): SeasonEpisodeMatch? {
    matchStandard(rawName)?.let { return it }
    matchAltX(rawName)?.let { return it }
    return matchSeasonAndEpisodeWords(rawName)
  }

  /**
   * True if [rawName] looks like a generic season-only folder ("Season 1",
   * "S01") with no episode number — i.e. something the folder-walk logic
   * (3c) should walk up past rather than treat as the show's title.
   */
  fun isSeasonOnlyFolderName(rawName: String): Boolean {
    val match = extract(rawName) ?: return false
    return match.season != null && match.episode == null
  }

  private fun matchStandard(rawName: String): SeasonEpisodeMatch? {
    val m = STANDARD_REGEX.find(rawName) ?: return null
    val season = m.groupValues[1].toIntOrNull() ?: return null
    val episode = m.groupValues[2].toIntOrNull() ?: return null
    val episodeEnd = m.groupValues[3].toIntOrNull() ?: m.groupValues[4].toIntOrNull()
    return SeasonEpisodeMatch(season, episode, episodeEnd)
  }

  private fun matchAltX(rawName: String): SeasonEpisodeMatch? {
    val m = ALT_X_REGEX.find(rawName) ?: return null
    val season = m.groupValues[1].toIntOrNull() ?: return null
    val episode = m.groupValues[2].toIntOrNull() ?: return null
    val episodeEnd = m.groupValues[3].toIntOrNull()
    return SeasonEpisodeMatch(season, episode, episodeEnd)
  }

  private fun matchSeasonAndEpisodeWords(rawName: String): SeasonEpisodeMatch? {
    val season =
      SEASON_WORD_REGEX.find(rawName)?.groupValues?.get(1)?.toIntOrNull()
        ?: BARE_SEASON_REGEX.find(rawName)?.groupValues?.get(1)?.toIntOrNull()
    val episode = EPISODE_WORD_REGEX.find(rawName)?.groupValues?.get(1)?.toIntOrNull()

    if (season == null && episode == null) return null
    return SeasonEpisodeMatch(season, episode)
  }
}
