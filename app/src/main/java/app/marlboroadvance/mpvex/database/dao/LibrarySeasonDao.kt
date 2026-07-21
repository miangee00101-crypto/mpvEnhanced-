package app.marlboroadvance.mpvex.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import app.marlboroadvance.mpvex.database.entities.LibrarySeasonEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LibrarySeasonDao {
  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(season: LibrarySeasonEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAll(seasons: List<LibrarySeasonEntity>)

  @Query("SELECT * FROM library_seasons WHERE showTmdbId = :showTmdbId ORDER BY seasonNumber ASC")
  fun observeForShow(showTmdbId: Int): Flow<List<LibrarySeasonEntity>>

  @Query("SELECT * FROM library_seasons WHERE showTmdbId = :showTmdbId ORDER BY seasonNumber ASC")
  suspend fun getForShow(showTmdbId: Int): List<LibrarySeasonEntity>

  @Query("DELETE FROM library_seasons WHERE showTmdbId = :showTmdbId")
  suspend fun deleteForShow(showTmdbId: Int)

  /** Row count for the Clear Cache size breakdown (cheaper than loading every row). */
  @Query("SELECT COUNT(*) FROM library_seasons")
  suspend fun getCount(): Int

  /** Wipes the whole table — used by Settings > Clear Cache. Re-derives on next scan. */
  @Query("DELETE FROM library_seasons")
  suspend fun deleteAll()
}
