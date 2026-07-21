package app.marlboroadvance.mpvex.database.converters

import androidx.room.TypeConverter
import app.marlboroadvance.mpvex.database.entities.LibraryMatchStatus
import app.marlboroadvance.mpvex.database.entities.LibraryMediaType

class LibraryMatchStatusConverter {
  @TypeConverter
  fun fromStatus(status: LibraryMatchStatus): String = status.name

  @TypeConverter
  fun toStatus(value: String): LibraryMatchStatus =
    runCatching { LibraryMatchStatus.valueOf(value) }.getOrDefault(LibraryMatchStatus.ERROR)
}

class LibraryMediaTypeConverter {
  @TypeConverter
  fun fromMediaType(type: LibraryMediaType): String = type.name

  @TypeConverter
  fun toMediaType(value: String): LibraryMediaType =
    runCatching { LibraryMediaType.valueOf(value) }.getOrDefault(LibraryMediaType.MOVIE)
}
