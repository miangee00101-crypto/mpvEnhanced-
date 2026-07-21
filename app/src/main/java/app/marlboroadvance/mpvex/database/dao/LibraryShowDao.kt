package app.marlboroadvance.mpvex.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import app.marlboroadvance.mpvex.database.entities.LibraryShowEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LibraryShowDao {
  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(show: LibraryShowEntity)

  @Query("SELECT * FROM library_shows WHERE tmdbId = :tmdbId LIMIT 1")
  suspend fun getByTmdbId(tmdbId: Int): LibraryShowEntity?

  @Query("SELECT * FROM library_shows WHERE localFolderPath = :folderPath LIMIT 1")
  suspend fun getByFolderPath(folderPath: String): LibraryShowEntity?

  @Query("SELECT * FROM library_shows ORDER BY name COLLATE NOCASE ASC")
  fun observeAll(): Flow<List<LibraryShowEntity>>

  @Query("SELECT * FROM library_shows ORDER BY name COLLATE NOCASE ASC")
  suspend fun getAll(): List<LibraryShowEntity>

  @Query("DELETE FROM library_shows WHERE localFolderPath = :folderPath")
  suspend fun deleteByFolderPath(folderPath: String)

  @Query("DELETE FROM library_shows WHERE tmdbId = :tmdbId")
  suspend fun deleteByTmdbId(tmdbId: Int)

  /** Wipes the whole table — used by Settings > Clear Cache. Re-derives on next scan. */
  @Query("DELETE FROM library_shows")
  suspend fun deleteAll()
}
