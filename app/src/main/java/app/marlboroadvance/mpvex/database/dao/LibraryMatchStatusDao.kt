package app.marlboroadvance.mpvex.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import app.marlboroadvance.mpvex.database.entities.LibraryMatchStatus
import app.marlboroadvance.mpvex.database.entities.LibraryMatchStatusEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LibraryMatchStatusDao {
  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(status: LibraryMatchStatusEntity)

  @Query("SELECT * FROM library_match_status WHERE localPath = :path LIMIT 1")
  suspend fun getByPath(path: String): LibraryMatchStatusEntity?

  /** Powers the Sync Status screen — flat list of everything scanned. */
  @Query("SELECT * FROM library_match_status ORDER BY lastScanned DESC")
  fun observeAll(): Flow<List<LibraryMatchStatusEntity>>

  @Query("SELECT * FROM library_match_status WHERE status = :status ORDER BY lastScanned DESC")
  fun observeByStatus(status: LibraryMatchStatus): Flow<List<LibraryMatchStatusEntity>>

  @Query("SELECT COUNT(*) FROM library_match_status WHERE status != 'MATCHED'")
  fun observeErrorCount(): Flow<Int>

  @Query("UPDATE library_match_status SET manualOverrideTitle = :title WHERE localPath = :path")
  suspend fun setManualOverride(
    path: String,
    title: String,
  )

  @Query("DELETE FROM library_match_status WHERE localPath = :path")
  suspend fun deleteByPath(path: String)

  @Query("SELECT localPath FROM library_match_status")
  suspend fun getAllScannedPaths(): List<String>
}
