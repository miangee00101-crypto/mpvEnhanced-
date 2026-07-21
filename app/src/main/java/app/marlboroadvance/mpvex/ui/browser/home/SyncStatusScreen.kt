package app.marlboroadvance.mpvex.ui.browser.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.marlboroadvance.mpvex.database.entities.LibraryMatchStatus
import app.marlboroadvance.mpvex.database.entities.LibraryMatchStatusEntity
import app.marlboroadvance.mpvex.database.entities.LibraryMediaType
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.ui.browser.states.EmptyState
import app.marlboroadvance.mpvex.ui.utils.LocalBackStack
import kotlinx.serialization.Serializable

@Serializable
object SyncStatusScreen : Screen {
  @OptIn(ExperimentalMaterial3Api::class)
  @Composable
  override fun Content() {
    val context = LocalContext.current
    val backStack = LocalBackStack.current

    val viewModel: SyncStatusViewModel =
      viewModel(factory = SyncStatusViewModel.factory(context.applicationContext as android.app.Application))
    val uiState by viewModel.uiState.collectAsState()

    var renameTarget by remember { mutableStateOf<LibraryMatchStatusEntity?>(null) }

    Scaffold(
      modifier = Modifier.fillMaxSize(),
      topBar = {
        TopAppBar(
          title = { Text("Sync Status") },
          navigationIcon = {
            IconButton(onClick = backStack::removeLastOrNull) {
              Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null)
            }
          },
          actions = {
            // Chunk 12 follow-up — manual "Sync Now" trigger. Disabled
            // while a sync (manual or the periodic background one, since
            // both run through the same WorkManager unique-work name check)
            // is already in flight, so tapping it twice doesn't queue a
            // second scan behind the first.
            IconButton(
              onClick = { viewModel.triggerManualSync() },
              enabled = !uiState.isSyncing,
            ) {
              if (uiState.isSyncing) {
                CircularProgressIndicator(
                  modifier = Modifier.size(20.dp),
                  strokeWidth = 2.dp,
                )
              } else {
                Icon(Icons.Filled.Sync, contentDescription = "Sync now")
              }
            }

            if (uiState.errorCount > 0) {
              BadgedBox(
                badge = { Badge { Text(uiState.errorCount.toString()) } },
                modifier = Modifier.padding(end = 16.dp),
              ) {
                Icon(Icons.Filled.Warning, contentDescription = "${uiState.errorCount} need attention")
              }
            }
          },
          colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
        )
      },
    ) { paddingValues ->
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(paddingValues),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FilterChip(
            selected = uiState.filter == SyncStatusFilter.ALL,
            onClick = { viewModel.setFilter(SyncStatusFilter.ALL) },
            label = { Text("All (${uiState.allEntries.size})") },
          )
          FilterChip(
            selected = uiState.filter == SyncStatusFilter.SYNCED,
            onClick = { viewModel.setFilter(SyncStatusFilter.SYNCED) },
            label = { Text("Synced (${uiState.allEntries.count { it.status == LibraryMatchStatus.MATCHED }})") },
            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primaryContainer),
          )
          FilterChip(
            selected = uiState.filter == SyncStatusFilter.NEEDS_RENAME,
            onClick = { viewModel.setFilter(SyncStatusFilter.NEEDS_RENAME) },
            label = { Text("Needs Rename (${uiState.errorCount})") },
            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.errorContainer),
          )
        }

        if (uiState.visibleEntries.isEmpty()) {
          EmptyState(
            icon = Icons.Filled.CheckCircle,
            title = if (uiState.allEntries.isEmpty()) "Nothing scanned yet" else "Nothing here",
            message = if (uiState.allEntries.isEmpty()) {
              "Configure a library folder in Settings and pull down on Home to scan."
            } else {
              "No entries match this filter."
            },
            modifier = Modifier.fillMaxSize(),
          )
        } else {
          LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(uiState.visibleEntries, key = { it.localPath }) { entry ->
              SyncStatusRow(
                entry = entry,
                isRematching = uiState.rematchingPath == entry.localPath,
                onFixClick = { renameTarget = entry },
              )
            }
          }
        }
      }
    }

    renameTarget?.let { target ->
      RenameDialog(
        entry = target,
        onDismiss = { renameTarget = null },
        onConfirm = { correctedTitle ->
          viewModel.rename(target.localPath, correctedTitle)
          renameTarget = null
        },
      )
    }
  }
}

@Composable
private fun SyncStatusRow(
  entry: LibraryMatchStatusEntity,
  isRematching: Boolean,
  onFixClick: () -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = if (entry.mediaType == LibraryMediaType.TV) Icons.Filled.Tv else Icons.Filled.Movie,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.size(12.dp))

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = entry.manualOverrideTitle ?: entry.detectedTitle,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = entry.localPath.substringAfterLast('/'),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        StatusLabel(entry)
      }

      Spacer(modifier = Modifier.size(8.dp))

      when {
        isRematching -> CircularProgressIndicator(modifier = Modifier.size(24.dp))
        entry.status != LibraryMatchStatus.MATCHED -> {
          IconButton(onClick = onFixClick) {
            Icon(Icons.Filled.Edit, contentDescription = "Fix / rename")
          }
        }
        else -> {
          Icon(
            Icons.Filled.CheckCircle,
            contentDescription = "Synced",
            tint = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }
  }
}

@Composable
private fun StatusLabel(entry: LibraryMatchStatusEntity) {
  val (label, color) = when (entry.status) {
    LibraryMatchStatus.MATCHED -> "Synced" to MaterialTheme.colorScheme.primary
    LibraryMatchStatus.NEEDS_RENAME -> (entry.errorMessage ?: "Needs rename") to MaterialTheme.colorScheme.error
    LibraryMatchStatus.ERROR -> (entry.errorMessage ?: "Error") to MaterialTheme.colorScheme.error
  }
  Text(
    text = label,
    style = MaterialTheme.typography.bodySmall,
    color = color,
    maxLines = 2,
    overflow = TextOverflow.Ellipsis,
  )
}

@Composable
private fun RenameDialog(
  entry: LibraryMatchStatusEntity,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var text by remember(entry.localPath) { mutableStateOf(entry.manualOverrideTitle ?: entry.detectedTitle) }

  AlertDialog(
    onDismissRequest = onDismiss,
    icon = { Icon(Icons.Filled.Error, contentDescription = null) },
    title = { Text("Fix match") },
    text = {
      Column {
        Text(
          text = "Correct the title mpvEnhanced should search TMDB with for this file, then try again.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
          text = entry.localPath.substringAfterLast('/'),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
          value = text,
          onValueChange = { text = it },
          label = { Text("Title") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      TextButton(onClick = { onConfirm(text) }, enabled = text.isNotBlank()) {
        Text("Re-sync")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    },
  )
}
