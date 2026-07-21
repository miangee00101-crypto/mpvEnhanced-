package app.marlboroadvance.mpvex.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import app.marlboroadvance.mpvex.database.entities.LibraryEpisodeEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LibraryEpisodeDao {
  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(episode: LibraryEpisodeEntity)

  @Query("SELECT * FROM library_episodes WHERE localFilePath = :path LIMIT 1")
  suspend fun getByPath(path: String): LibraryEpisodeEntity?

  @Query(
    "SELECT * FROM library_episodes WHERE showTmdbId = :showTmdbId AND seasonNumber = :seasonNumber ORDER BY episodeNumber ASC",
  )
  fun observeForSeason(
    showTmdbId: Int,
    seasonNumber: Int,
  ): Flow<List<LibraryEpisodeEntity>>

  @Query(
    "SELECT * FROM library_episodes WHERE showTmdbId = :showTmdbId AND seasonNumber = :seasonNumber ORDER BY episodeNumber ASC",
  )
  suspend fun getForSeason(
    showTmdbId: Int,
    seasonNumber: Int,
  ): List<LibraryEpisodeEntity>

  @Query("SELECT * FROM library_episodes WHERE showTmdbId = :showTmdbId")
  suspend fun getForShow(showTmdbId: Int): List<LibraryEpisodeEntity>

  /** Real average IMDb rating for the season poster (falls back to TMDB avg if OMDb data is missing — see getAverageTmdbRatingForSeason). */
  @Query(
    "SELECT AVG(imdbRating) FROM library_episodes WHERE showTmdbId = :showTmdbId AND seasonNumber = :seasonNumber AND imdbRating IS NOT NULL",
  )
  suspend fun getAverageImdbRatingForSeason(
    showTmdbId: Int,
    seasonNumber: Int,
  ): Double?

  /** Used to compute the season poster's average TMDB episode rating (fallback when no IMDb data yet). */
  @Query(
    "SELECT AVG(tmdbVoteAverage) FROM library_episodes WHERE showTmdbId = :showTmdbId AND seasonNumber = :seasonNumber AND tmdbVoteAverage > 0",
  )
  suspend fun getAverageTmdbRatingForSeason(
    showTmdbId: Int,
    seasonNumber: Int,
  ): Double?

  @Query("DELETE FROM library_episodes WHERE localFilePath = :path")
  suspend fun deleteByPath(path: String)

  @Query("DELETE FROM library_episodes WHERE showTmdbId = :showTmdbId")
  suspend fun deleteForShow(showTmdbId: Int)

  @Query("SELECT COUNT(*) FROM library_episodes WHERE showTmdbId = :showTmdbId")
  suspend fun countForShow(showTmdbId: Int): Int

  /** Row count for the Clear Cache size breakdown (cheaper than loading every row). */
  @Query("SELECT COUNT(*) FROM library_episodes")
  suspend fun getCount(): Int

  /** Wipes the whole table — used by Settings > Clear Cache. Re-derives on next scan. */
  @Query("DELETE FROM library_episodes")
  suspend fun deleteAll()
}
