package app.marlboroadvance.mpvex.metadata.parser

/**
 * Cleans a raw filename or folder name (e.g.
 * "The.Bear.S02E05.1080p.WEB-DL.DDP5.1.x265-GROUP.mkv") down to a
 * search-ready title ("The Bear") that can be thrown at the TMDB search
 * endpoint. This is chunk 3a — pure text cleanup, no filesystem or TMDB
 * knowledge. Season/episode number extraction is handled separately by
 * SeasonEpisodeExtractor (3b); this class only strips those markers out
 * of the title text, it doesn't parse the numbers out of them.
 *
 * Known limitation, by design: when called directly on an *episode*
 * filename (e.g. "the.office.us.s02e01.the.dundies.dvdrip.avi") the
 * result will include the episode title too ("the office us the
 * dundies"), since nothing here knows which words are the show name vs.
 * the episode name — that split relies on folder structure, which is
 * chunk 3c's job. 3c is expected to call this on the show-level folder
 * name, not on the raw episode filename, for TV.
 */
object TitleExtractor {
  // Common video container extensions we strip if present.
  private val VIDEO_EXTENSIONS =
    setOf("mkv", "mp4", "avi", "mov", "wmv", "flv", "webm", "m4v", "ts", "m2ts", "mpg", "mpeg")

  // S01E05, S01.E05, S1E5, S01E05E06 (multi-episode file)
  private val SEASON_EPISODE_REGEXES =
    listOf(
      Regex("""(?i)\bS\d{1,2}[\s._-]?E\d{1,3}(?:[\s._-]?E\d{1,3})*\b"""),
      // 1x05, 01x05, 1x05-06
      Regex("""(?i)\b\d{1,2}x\d{1,3}(?:-\d{1,3})?\b"""),
      // "Season 1", "Season 01"
      Regex("""(?i)\bSeason[\s._-]?\d{1,2}\b"""),
      // "Episode 5", "Ep 5", "Ep05"
      Regex("""(?i)\bEp(?:isode)?[\s._-]?\d{1,3}\b"""),
      // standalone "Part 1" marker some releases append — NOT matched when
      // followed by a word instead of a digit, so "Dune Part Two" survives.
      Regex("""(?i)\bPart[\s._-]?\d{1,2}\b"""),
    )

  // Resolution / source / codec / audio / misc release tags, matched as
  // whole tokens against the RAW (still dot/underscore-separated) name —
  // this must run *before* separator replacement, otherwise something
  // like "DDP5.1" splits into two tokens ("DDP5", "1") that no longer
  // match a single word-boundary pattern.
  private val TECH_TOKEN_REGEX =
    Regex(
      """(?i)\b(""" +
        listOf(
          // resolution
          "480p", "540p", "576p", "720p", "1080p", "1440p", "2160p", "4320p", "4k", "8k", "uhd",
          // source
          "web[\\s._-]?dl", "webrip", "web", "bluray", "blu[\\s._-]?ray", "bdrip", "brrip",
          "hdrip", "dvdrip", "dvdscr", "hdtv", "pdtv", "hdcam", "remux",
          // video codec
          "x264", "x265", "h264", "h265", "hevc", "avc", "xvid", "divx", "av1", "10bit", "8bit",
          // audio codec (decimal channel counts allow ._- as the "."  separator too)
          "aac(?:2[\\s._-]0|5[\\s._-]1)?", "ac3", "eac3", "dd5[\\s._-]1", "ddp5[\\s._-]1",
          "dts(?:-hd)?", "truehd", "atmos", "flac", "5[\\s._-]1", "7[\\s._-]1",
          // release quality tags
          "proper", "repack", "internal", "extended", "unrated", "uncut", "theatrical",
          "directors[\\s._-]?cut", "imax", "hdr(?:10)?", "multi", "dual[\\s._-]?audio",
        ).joinToString("|") +
        """)\b""",
    )

  // Trailing "-GROUPNAME" release-group tag: a single alphanumeric token
  // glued on with a hyphen at the very end, but ONLY when that hyphen is
  // preceded by whitespace — this is what distinguishes a release-group
  // suffix (which always follows a space or a just-removed tech tag) from
  // a genuinely hyphenated title word like "Spider-Man" or "X-Men", where
  // the hyphen sits directly between two letters with no space before it.
  private val TRAILING_RELEASE_GROUP_REGEX = Regex("""(?<=\s)-[A-Za-z0-9]{2,15}$""")

  // A 19xx/20xx year. Stripped last, and only if doing so wouldn't wipe
  // out the whole title — see extractSearchableTitle for why.
  private val YEAR_REGEX = Regex("""(?<!\d)(19\d{2}|20\d{2})(?!\d)""")

  // Cleans up dash fragments left dangling once the text between two
  // " - " style separators (e.g. an S/E marker) has been removed, e.g.
  // "The Boys - - Herogasm" -> "The Boys - Herogasm".
  private val DANGLING_DASH_REGEX = Regex("""(?:\s*-\s*){2,}""")

  /**
   * Returns a cleaned, search-ready title extracted from [rawName].
   * [rawName] can be a bare filename, a filename with extension, or a
   * folder name — all are handled the same way.
   */
  fun extractSearchableTitle(rawName: String): String {
    var name = rawName

    name = stripKnownExtension(name)
    name = stripBracketedContent(name)
    name = TECH_TOKEN_REGEX.replace(name, " ")
    for (regex in SEASON_EPISODE_REGEXES) {
      name = regex.replace(name, " ")
    }
    name = replaceSeparatorsWithSpaces(name)
    name = TRAILING_RELEASE_GROUP_REGEX.replace(name, "")

    val candidate = collapseAndTrim(name)
    return stripYearUnlessItWouldEmptyTheTitle(candidate)
  }

  private fun stripKnownExtension(name: String): String {
    val dotIndex = name.lastIndexOf('.')
    if (dotIndex <= 0 || dotIndex == name.length - 1) return name
    val ext = name.substring(dotIndex + 1).lowercase()
    return if (ext in VIDEO_EXTENSIONS) name.substring(0, dotIndex) else name
  }

  private fun stripBracketedContent(name: String): String =
    name
      .replace(Regex("""\[[^\]]*]"""), " ")
      .replace(Regex("""\([^)]*\)"""), " ")
      .replace(Regex("""\{[^}]*}"""), " ")

  private fun replaceSeparatorsWithSpaces(name: String): String =
    name.replace(Regex("""[._+]"""), " ")

  /**
   * Removing the release year is normally correct ("The Matrix 1999" ->
   * "The Matrix"), but a handful of real titles ARE a year ("1917",
   * "2012") and can appear right next to the actual release year
   * ("1917.2019.2160p...."). We can't tell those apart from text alone,
   * so: if stripping every year-looking token would leave nothing (or
   * next to nothing) behind, we back off and keep the year(s) rather
   * than return an empty search title.
   */
  private fun stripYearUnlessItWouldEmptyTheTitle(candidate: String): String {
    val yearStripped = collapseAndTrim(YEAR_REGEX.replace(candidate, " "))
    return yearStripped.ifBlank { candidate }
  }

  private fun collapseAndTrim(name: String): String =
    DANGLING_DASH_REGEX.replace(name, " - ")
      .replace(Regex("""\s+"""), " ")
      .trim()
      .trim('-', '_', '.', ' ')
}
