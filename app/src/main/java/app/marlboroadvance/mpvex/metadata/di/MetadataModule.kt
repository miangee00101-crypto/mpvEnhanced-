package app.marlboroadvance.mpvex.metadata.di

import app.marlboroadvance.mpvex.database.MpvExDatabase
import app.marlboroadvance.mpvex.metadata.network.MdblistApiClient
import app.marlboroadvance.mpvex.metadata.network.OmdbApiClient
import app.marlboroadvance.mpvex.metadata.network.TmdbApiClient
import app.marlboroadvance.mpvex.metadata.scan.ScanRepository
import app.marlboroadvance.mpvex.preferences.MetadataPreferences
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module
import java.util.concurrent.TimeUnit

val MetadataModule =
  module {
    singleOf(::MetadataPreferences)

    single<OkHttpClient>(qualifier = org.koin.core.qualifier.named("metadataHttpClient")) {
      OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
    }

    single {
      val prefs = get<MetadataPreferences>()
      TmdbApiClient(
        okHttpClient = get(qualifier = org.koin.core.qualifier.named("metadataHttpClient")),
        json = get<Json>(),
        apiKeyProvider = { prefs.tmdbApiKey.get() },
      )
    }

    single {
      val prefs = get<MetadataPreferences>()
      MdblistApiClient(
        okHttpClient = get(qualifier = org.koin.core.qualifier.named("metadataHttpClient")),
        json = get<Json>(),
        apiKeyProvider = { prefs.mdblistApiKey.get() },
      )
    }

    single {
      val prefs = get<MetadataPreferences>()
      OmdbApiClient(
        okHttpClient = get(qualifier = org.koin.core.qualifier.named("metadataHttpClient")),
        json = get<Json>(),
        apiKeyProvider = { prefs.omdbApiKey.get() },
      )
    }

    // Chunk 4 — scan repository. Pulls the library DAOs straight off
    // MpvExDatabase rather than via DatabaseModule's individual DAO
    // singletons, since module load order between DatabaseModule and
    // MetadataModule isn't guaranteed by App.kt's modules(...) call.
    // Chunk 12 follow-up — also pulls OpenSubtitlesRepository from
    // SubtitlesModule for the "download subs for newly-matched files"
    // hook; that's resolved lazily on first use, so it's fine that
    // SubtitlesModule loads after this module in App.kt.
    single {
      val db = get<MpvExDatabase>()
      ScanRepository(
        metadataPreferences = get(),
        subtitlesPreferences = get(),
        openSubtitlesRepository = get(),
        tmdbApiClient = get(),
        mdblistApiClient = get(),
        omdbApiClient = get(),
        libraryShowDao = db.libraryShowDao(),
        librarySeasonDao = db.librarySeasonDao(),
        libraryEpisodeDao = db.libraryEpisodeDao(),
        libraryMovieDao = db.libraryMovieDao(),
        libraryMatchStatusDao = db.libraryMatchStatusDao(),
      )
    }
  }
