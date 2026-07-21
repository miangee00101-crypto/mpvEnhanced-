package app.marlboroadvance.mpvex.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import app.marlboroadvance.mpvex.database.converters.LibraryMatchStatusConverter
import app.marlboroadvance.mpvex.database.converters.LibraryMediaTypeConverter
import app.marlboroadvance.mpvex.database.converters.NetworkProtocolConverter
import app.marlboroadvance.mpvex.database.dao.LibraryEpisodeDao
import app.marlboroadvance.mpvex.database.dao.LibraryMatchStatusDao
import app.marlboroadvance.mpvex.database.dao.LibraryMovieDao
import app.marlboroadvance.mpvex.database.dao.LibrarySeasonDao
import app.marlboroadvance.mpvex.database.dao.LibraryShowDao
import app.marlboroadvance.mpvex.database.dao.NetworkConnectionDao
import app.marlboroadvance.mpvex.database.dao.PlaybackStateDao
import app.marlboroadvance.mpvex.database.dao.PlaylistDao
import app.marlboroadvance.mpvex.database.dao.RecentlyPlayedDao
import app.marlboroadvance.mpvex.database.dao.VideoMetadataDao
import app.marlboroadvance.mpvex.database.entities.LibraryEpisodeEntity
import app.marlboroadvance.mpvex.database.entities.LibraryMatchStatusEntity
import app.marlboroadvance.mpvex.database.entities.LibraryMovieEntity
import app.marlboroadvance.mpvex.database.entities.LibrarySeasonEntity
import app.marlboroadvance.mpvex.database.entities.LibraryShowEntity
import app.marlboroadvance.mpvex.database.entities.PlaybackStateEntity
import app.marlboroadvance.mpvex.database.entities.PlaylistEntity
import app.marlboroadvance.mpvex.database.entities.PlaylistItemEntity
import app.marlboroadvance.mpvex.database.entities.RecentlyPlayedEntity
import app.marlboroadvance.mpvex.database.entities.VideoMetadataEntity
import app.marlboroadvance.mpvex.domain.network.NetworkConnection

@Database(
  entities = [
    PlaybackStateEntity::class,
    RecentlyPlayedEntity::class,
    VideoMetadataEntity::class,
    NetworkConnection::class,
    PlaylistEntity::class,
    PlaylistItemEntity::class,
    LibraryShowEntity::class,
    LibrarySeasonEntity::class,
    LibraryEpisodeEntity::class,
    LibraryMovieEntity::class,
    LibraryMatchStatusEntity::class,
  ],
  version = 11,
  exportSchema = true,
)
@TypeConverters(NetworkProtocolConverter::class, LibraryMatchStatusConverter::class, LibraryMediaTypeConverter::class)
abstract class MpvExDatabase : RoomDatabase() {
  abstract fun videoDataDao(): PlaybackStateDao

  abstract fun recentlyPlayedDao(): RecentlyPlayedDao

  abstract fun videoMetadataDao(): VideoMetadataDao

  abstract fun networkConnectionDao(): NetworkConnectionDao

  abstract fun playlistDao(): PlaylistDao

  abstract fun libraryShowDao(): LibraryShowDao

  abstract fun librarySeasonDao(): LibrarySeasonDao

  abstract fun libraryEpisodeDao(): LibraryEpisodeDao

  abstract fun libraryMovieDao(): LibraryMovieDao

  abstract fun libraryMatchStatusDao(): LibraryMatchStatusDao
}
