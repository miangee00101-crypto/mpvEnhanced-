package app.marlboroadvance.mpvex.ui.browser.home.components

/**
 * Combines a probed audio codec + channel layout into one display string,
 * e.g. "AAC 5.1" or just "AAC" when the channel layout couldn't be read.
 * Shared by the episode list (chunk 14) and the movie detail screen so
 * both show the same real, file-probed audio label instead of anything
 * pulled from the filename.
 */
fun audioLabel(
  audioCodec: String?,
  audioChannelLayout: String?,
): String? {
  if (audioCodec.isNullOrBlank()) return null
  return listOfNotNull(audioCodec, audioChannelLayout).joinToString(" ")
}
