package app.marlboroadvance.mpvex.subtitles.di

import app.marlboroadvance.mpvex.metadata.network.OpenSubtitlesApiClient
import app.marlboroadvance.mpvex.preferences.MetadataPreferences
import app.marlboroadvance.mpvex.preferences.SubtitlesPreferences
import app.marlboroadvance.mpvex.subtitles.OpenSubtitlesRepository
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

/**
 * Chunk 8. Separate from [app.marlboroadvance.mpvex.metadata.di.MetadataModule]
 * since this is subtitle-fetching, not library metadata matching — but it
 * reuses that module's shared "metadataHttpClient" OkHttpClient qualifier
 * rather than spinning up a second client. Requires MetadataModule to also
 * be loaded (App.kt loads both unconditionally, so load order is not an issue).
 */
val SubtitlesModule =
  module {
    single {
      val metadataPrefs = get<MetadataPreferences>()
      OpenSubtitlesApiClient(
        okHttpClient = get(qualifier = org.koin.core.qualifier.named("metadataHttpClient")),
        json = get<Json>(),
        apiKeyProvider = { metadataPrefs.openSubtitlesApiKey.get() },
      )
    }

    single {
      OpenSubtitlesRepository(
        apiClient = get(),
        subtitlesPreferences = get<SubtitlesPreferences>(),
        context = androidContext(),
      )
    }
  }
