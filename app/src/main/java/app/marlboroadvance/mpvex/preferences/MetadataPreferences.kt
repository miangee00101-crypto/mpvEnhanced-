package app.marlboroadvance.mpvex.preferences

import app.marlboroadvance.mpvex.preferences.preference.PreferenceStore

/**
 * Preferences for the TMDB/mdblist metadata feature: API keys (Settings ->
 * Integrations) and which folder(s) get scanned for library matching.
 *
 * Kept separate from [FoldersPreferences], which is a blacklist for the raw
 * file browser — this is an opt-in whitelist of folders the metadata scanner
 * should walk.
 */
class MetadataPreferences(
  preferenceStore: PreferenceStore,
) {
  val tmdbApiKey = preferenceStore.getString("tmdb_api_key", "")
  val mdblistApiKey = preferenceStore.getString("mdblist_api_key", "")
  /** Free key from omdbapi.com — used only to pull real per-episode IMDb ratings. */
  val omdbApiKey = preferenceStore.getString("omdb_api_key", "")
  /** Key from opensubtitles.com — used to auto-fetch subtitles for played files (chunk 8). */
  val openSubtitlesApiKey = preferenceStore.getString("opensubtitles_api_key", "")

  /** Folder paths (absolute) the library scanner should walk for metadata matching. */
  val libraryFolders = preferenceStore.getStringSet("metadata_library_folders", emptySet())

  /** Manual filename -> matched title overrides, keyed by file path. Format: "path::::tmdbId::::mediaType". */
  val manualMatchOverrides = preferenceStore.getStringSet("metadata_manual_overrides", emptySet())

  // ==========================================================================
  // Chunk 12 — background sync worker
  // ==========================================================================

  /** Whether WorkManager should periodically re-scan the library in the background. */
  val backgroundSyncEnabled = preferenceStore.getBoolean("background_sync_enabled", false)

  /** How often the periodic scan runs, in hours. WorkManager's own floor is 15 minutes; ours is coarser since a full TMDB rescan isn't cheap. */
  val backgroundSyncIntervalHours = preferenceStore.getInt("background_sync_interval_hours", 6)

  /** One of [SyncNetworkMode]'s value strings — which network(s) the background scan is allowed to run on. */
  val backgroundSyncNetworkMode = preferenceStore.getString("background_sync_network_mode", SyncNetworkMode.WIFI_ONLY.value)
}

/** Values for [MetadataPreferences.backgroundSyncNetworkMode]. */
enum class SyncNetworkMode(val value: String, val label: String) {
  WIFI_ONLY("wifi_only", "Wi-Fi only"),
  MOBILE_ONLY("mobile_only", "Mobile data only"),
  BOTH("both", "Wi-Fi or mobile data"),
  ;

  companion object {
    fun fromValue(value: String): SyncNetworkMode = entries.firstOrNull { it.value == value } ?: WIFI_ONLY
  }
}
