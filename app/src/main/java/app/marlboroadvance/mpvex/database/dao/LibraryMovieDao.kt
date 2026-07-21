package app.marlboroadvance.mpvex.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import app.marlboroadvance.mpvex.database.entities.LibraryMovieEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LibraryMovieDao {
  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(movie: LibraryMovieEntity)

  @Query("SELECT * FROM library_movies WHERE localFilePath = :path LIMIT 1")
  suspend fun getByPath(path: String): LibraryMovieEntity?

  @Query("SELECT * FROM library_movies ORDER BY title COLLATE NOCASE ASC")
  fun observeAll(): Flow<List<LibraryMovieEntity>>

  @Query("SELECT * FROM library_movies ORDER BY title COLLATE NOCASE ASC")
  suspend fun getAll(): List<LibraryMovieEntity>

  @Query("DELETE FROM library_movies WHERE localFilePath = :path")
  suspend fun deleteByPath(path: String)

  /** Wipes the whole table — used by Settings > Clear Cache. Re-derives on next scan. */
  @Query("DELETE FROM library_movies")
  suspend fun deleteAll()
}
