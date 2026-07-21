package app.marlboroadvance.mpvex.metadata.model

/** Decoded cast member as stored in [app.marlboroadvance.mpvex.database.entities.LibraryShowEntity.castEncoded]
 *  / [app.marlboroadvance.mpvex.database.entities.LibraryMovieEntity.castEncoded]. */
data class CastMember(
  val name: String,
  val character: String,
  val profilePath: String?,
)

private const val MEMBER_SEPARATOR = ";;"
private const val FIELD_SEPARATOR = "|"

/** "Name1|Character1|ProfilePath1;;Name2|Character2|ProfilePath2". ProfilePath is omitted (empty) when TMDB has none. */
fun encodeCastMember(name: String, character: String, profilePath: String?): String =
  listOf(
    name.replace(FIELD_SEPARATOR, " ").replace(MEMBER_SEPARATOR, " "),
    character.replace(FIELD_SEPARATOR, " ").replace(MEMBER_SEPARATOR, " "),
    profilePath.orEmpty(),
  ).joinToString(FIELD_SEPARATOR)

/**
 * Decodes a castEncoded string into [CastMember]s. Tolerates the pre-6b format
 * ("Name|Character", no profilePath segment) for rows scanned before this change —
 * those just render without a photo until the next rescan refreshes them.
 */
fun decodeCast(castEncoded: String): List<CastMember> {
  if (castEncoded.isBlank()) return emptyList()
  return castEncoded.split(MEMBER_SEPARATOR).mapNotNull { entry ->
    if (entry.isBlank()) return@mapNotNull null
    val parts = entry.split(FIELD_SEPARATOR)
    val name = parts.getOrNull(0)?.trim().orEmpty()
    if (name.isEmpty()) return@mapNotNull null
    val character = parts.getOrNull(1)?.trim().orEmpty()
    val profilePath = parts.getOrNull(2)?.trim()?.takeIf { it.isNotEmpty() }
    CastMember(name = name, character = character, profilePath = profilePath)
  }
}
