package app.marlboroadvance.mpvex.database.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class LibraryMatchStatus {
  MATCHED,
  NEEDS_RENAME,
  ERROR,
}

enum class LibraryMediaType {
  TV,
  MOVIE,
}

/**
 * Tracks the matching outcome for every scanned local path (a show folder,
 * or a movie file) so the Sync Status screen can list Synced vs Needs Rename
 * without re-scanning, and so a manual rename can be re-applied on refresh.
 */
@Entity(tableName = "library_match_status")
data class LibraryMatchStatusEntity(
  @PrimaryKey val localPath: String,
  val mediaType: LibraryMediaType,
  val status: LibraryMatchStatus,
  /** The title string the parser extracted from the filename/folder name. */
  val detectedTitle: String,
  val detectedYear: Int? = null,
  /** TMDB id this path is matched to, if [status] is MATCHED. */
  val matchedTmdbId: Int? = null,
  /** Set when the user manually corrects a mismatch via the rename dialog. */
  val manualOverrideTitle: String? = null,
  val errorMessage: String? = null,
  val lastScanned: Long = System.currentTimeMillis(),
)
