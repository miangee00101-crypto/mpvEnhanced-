package app.marlboroadvance.mpvex.ui.preferences

import android.app.Application
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOff
import androidx.compose.material.icons.filled.RemoveCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.domain.media.model.VideoFolder
import app.marlboroadvance.mpvex.preferences.AppearancePreferences
import app.marlboroadvance.mpvex.preferences.MetadataPreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.ui.browser.selection.SelectionState
import app.marlboroadvance.mpvex.ui.browser.states.EmptyState
import app.marlboroadvance.mpvex.ui.utils.LocalBackStack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import org.koin.compose.koinInject

/**
 * Opt-in whitelist of folders the metadata scanner ([ScanRepository]) walks.
 * Kept separate from [FoldersPreferencesScreen], which is a raw-browser
 * blacklist — a folder can be library-scanned without being hidden from
 * the file browser, and vice versa.
 */
@Serializable
object LibraryFoldersPreferencesScreen : Screen {
  @OptIn(ExperimentalMaterial3Api::class)
  @Composable
  override fun Content() {
    val preferences = koinInject<MetadataPreferences>()
    val backstack = LocalBackStack.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val libraryFolders by preferences.libraryFolders.collectAsState()
    var availableFolders by remember { mutableStateOf<List<VideoFolder>>(emptyList()) }
    var showAddDialog by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }

    Scaffold(
      topBar = {
        TopAppBar(
          title = { Text("Library Folders") },
          navigationIcon = {
            IconButton(onClick = backstack::removeLastOrNull) {
              Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null)
            }
          },
          colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
        )
      },
    ) { padding ->
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(padding)
          .padding(16.dp),
      ) {
        Text(
          text = "Only files inside these folders are scanned for TMDB metadata matching.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(16.dp))

        if (libraryFolders.isEmpty()) {
          Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            EmptyState(
              icon = Icons.Filled.FolderOff,
              title = "No library folders yet",
              message = "Add a folder below to start matching your downloads against TMDB.",
            )
          }
        } else {
          LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(libraryFolders.toList(), key = { it }) { folderPath ->
              LibraryFolderItem(
                folderPath = folderPath,
                onRemove = {
                  preferences.libraryFolders.set(libraryFolders.toMutableSet().apply { remove(folderPath) })
                },
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Card(
          modifier = Modifier
            .fillMaxWidth()
            .clickable {
              showAddDialog = true
              isLoading = true
              coroutineScope.launch(Dispatchers.IO) {
                try {
                  availableFolders = scanAllVideoFoldersForLibrary(context.applicationContext as Application)
                } finally {
                  isLoading = false
                }
              }
            },
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Default.Folder,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Spacer(modifier = Modifier.padding(8.dp))
            Text(
              text = "Add library folder",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        }
      }
    }

    if (showAddDialog) {
      AddLibraryFolderDialog(
        folders = availableFolders,
        alreadyAdded = libraryFolders,
        isLoading = isLoading,
        onDismiss = { showAddDialog = false },
        onAddFolders = { folderPaths ->
          preferences.libraryFolders.set(libraryFolders.toMutableSet().apply { addAll(folderPaths) })
        },
      )
    }
  }
}

@Composable
private fun LibraryFolderItem(
  folderPath: String,
  onRemove: () -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = folderPath.substringAfterLast('/'),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = folderPath,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      IconButton(onClick = onRemove) {
        Icon(
          imageVector = Icons.Default.RemoveCircle,
          contentDescription = "Remove",
          tint = MaterialTheme.colorScheme.error,
        )
      }
    }
  }
}

@Composable
private fun AddLibraryFolderDialog(
  folders: List<VideoFolder>,
  alreadyAdded: Set<String>,
  isLoading: Boolean,
  onDismiss: () -> Unit,
  onAddFolders: (Set<String>) -> Unit,
) {
  var selectionState by remember { mutableStateOf(SelectionState<String>()) }

  val availableFolders = remember(folders, alreadyAdded) {
    folders.filter { it.path !in alreadyAdded }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Select folders") },
    text = {
      when {
        isLoading -> {
          Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
            Text("Scanning your storage…")
          }
        }
        availableFolders.isEmpty() -> {
          Text("No more folders with video files found.")
        }
        else -> {
          LazyColumn(modifier = Modifier.fillMaxWidth()) {
            items(availableFolders) { folder ->
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable { selectionState = selectionState.toggle(folder.path) }
                  .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Checkbox(
                  checked = selectionState.isSelected(folder.path),
                  onCheckedChange = { selectionState = selectionState.toggle(folder.path) },
                )
                Column(modifier = Modifier.padding(start = 8.dp)) {
                  Text(text = folder.name, style = MaterialTheme.typography.bodyLarge)
                  Text(
                    text = folder.path,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = {
          onAddFolders(selectionState.selectedIds)
          onDismiss()
        },
        enabled = selectionState.isInSelectionMode && !isLoading,
      ) {
        Text("Add")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    },
  )
}

private suspend fun scanAllVideoFoldersForLibrary(context: Application): List<VideoFolder> {
  val appearancePreferences =
    org.koin.java.KoinJavaComponent.get<AppearancePreferences>(AppearancePreferences::class.java)
  val showHiddenFiles = appearancePreferences.showHiddenFiles.get()
  return app.marlboroadvance.mpvex.repository.MediaFileRepository
    .getAllVideoFoldersFast(context = context, showHiddenFiles = showHiddenFiles)
}
