package app.marlboroadvance.mpvex.ui.preferences

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.metadata.sync.LibrarySyncScheduler
import app.marlboroadvance.mpvex.preferences.MetadataPreferences
import app.marlboroadvance.mpvex.preferences.SyncNetworkMode
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.ui.utils.LocalBackStack
import kotlinx.serialization.Serializable
import me.zhanghai.compose.preference.ListPreference
import me.zhanghai.compose.preference.ProvidePreferenceLocals
import me.zhanghai.compose.preference.SwitchPreference
import org.koin.compose.koinInject
import androidx.compose.ui.platform.LocalContext

/** Interval options for the periodic scan, in hours. WorkManager's own floor is 15 minutes; ours is coarser on purpose — see MetadataPreferences. */
private val IntervalOptionsHours = listOf(1, 3, 6, 12, 24)

/**
 * Chunk 12 — Settings screen for the background library sync worker.
 * Reachable from Preferences -> Metadata & Library -> Background Sync.
 * Any change here re-applies the WorkManager schedule immediately via
 * [LibrarySyncScheduler] rather than waiting for the next app start.
 */
@Serializable
object SyncPreferencesScreen : Screen {
  @OptIn(ExperimentalMaterial3Api::class)
  @Composable
  override fun Content() {
    val context = LocalContext.current
    val backstack = LocalBackStack.current
    val preferences = koinInject<MetadataPreferences>()

    fun reschedule() {
      LibrarySyncScheduler.applyFromPreferences(
        context = context,
        enabled = preferences.backgroundSyncEnabled.get(),
        intervalHours = preferences.backgroundSyncIntervalHours.get(),
      )
    }

    Scaffold(
      topBar = {
        TopAppBar(
          title = { Text("Background Sync") },
          navigationIcon = {
            IconButton(onClick = backstack::removeLastOrNull) {
              Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null)
            }
          },
          colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
        )
      },
    ) { padding ->
      ProvidePreferenceLocals {
        LazyColumn(contentPadding = padding) {
          item {
            PreferenceSectionHeader(title = "Background Sync")
          }

          item {
            PreferenceCard {
              val enabled by preferences.backgroundSyncEnabled.collectAsState()
              SwitchPreference(
                value = enabled,
                onValueChange = {
                  preferences.backgroundSyncEnabled.set(it)
                  reschedule()
                },
                title = { Text("Sync in background") },
                summary = {
                  Text(
                    "Periodically scans your library folder(s) for added/removed files and " +
                      "re-syncs metadata, even when the app isn't open.",
                    color = MaterialTheme.colorScheme.outline,
                  )
                },
              )

              PreferenceDivider()

              val intervalHours by preferences.backgroundSyncIntervalHours.collectAsState()
              ListPreference(
                value = intervalHours,
                onValueChange = {
                  preferences.backgroundSyncIntervalHours.set(it)
                  reschedule()
                },
                values = IntervalOptionsHours,
                valueToText = { hours -> AnnotatedString(intervalLabel(hours)) },
                title = { Text("Sync frequency") },
                summary = {
                  Text(
                    intervalLabel(intervalHours),
                    color = MaterialTheme.colorScheme.outline,
                  )
                },
                enabled = enabled,
              )

              PreferenceDivider()

              val networkModeValue by preferences.backgroundSyncNetworkMode.collectAsState()
              val networkMode = SyncNetworkMode.fromValue(networkModeValue)
              ListPreference(
                value = networkMode,
                onValueChange = {
                  preferences.backgroundSyncNetworkMode.set(it.value)
                  // Network mode is read fresh inside doWork() each run —
                  // no need to re-enqueue, just persisting the pref is enough.
                },
                values = SyncNetworkMode.entries,
                valueToText = { mode -> AnnotatedString(mode.label) },
                title = { Text("Sync over") },
                summary = {
                  Text(
                    networkMode.label,
                    color = MaterialTheme.colorScheme.outline,
                  )
                },
                enabled = enabled,
              )
            }
          }

          item {
            Text(
              text = "Note: metadata syncing itself (TMDB/mdblist/OMDb calls) still needs a network " +
                "connection regardless of this screen — this only controls which network the " +
                "background job is allowed to run on.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.outline,
              modifier = Modifier.padding(horizontal = 32.dp, vertical = 8.dp),
            )
          }
        }
      }
    }
  }
}

private fun intervalLabel(hours: Int): String =
  if (hours == 1) "Every hour" else "Every $hours hours"
