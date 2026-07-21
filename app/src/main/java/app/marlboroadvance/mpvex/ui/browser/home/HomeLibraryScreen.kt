package app.marlboroadvance.mpvex.ui.browser.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.presentation.components.pullrefresh.PullRefreshBox
import app.marlboroadvance.mpvex.ui.browser.LocalNavigationBarHeight
import app.marlboroadvance.mpvex.ui.browser.folderlist.FolderListScreen
import app.marlboroadvance.mpvex.ui.browser.home.components.ContinueWatchingRow
import app.marlboroadvance.mpvex.ui.browser.home.components.LibraryPosterRow
import app.marlboroadvance.mpvex.ui.browser.home.components.PosterCard
import app.marlboroadvance.mpvex.ui.browser.states.EmptyState
import app.marlboroadvance.mpvex.ui.preferences.PreferencesScreen
import app.marlboroadvance.mpvex.ui.theme.spacing
import app.marlboroadvance.mpvex.ui.utils.LocalBackStack
import app.marlboroadvance.mpvex.utils.media.MediaUtils
import kotlinx.serialization.Serializable

@Serializable
object HomeLibraryScreen : Screen {
  @OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
  @Composable
  override fun Content() {
    val context = LocalContext.current
    val backStack = LocalBackStack.current
    val navigationBarHeight = LocalNavigationBarHeight.current

    val viewModel: HomeLibraryViewModel =
      viewModel(factory = HomeLibraryViewModel.factory(context.applicationContext as android.app.Application))
    val uiState by viewModel.uiState.collectAsState()

    val isRefreshing = remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    Scaffold(
      modifier = Modifier.fillMaxSize(),
      topBar = {
        TopAppBar(
          title = { Text("Home") },
          colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
          actions = {
            IconButton(onClick = { viewModel.refreshLibrary() }) {
              Icon(Icons.Filled.Refresh, contentDescription = "Rescan library")
            }
            IconButton(onClick = { backStack.add(FolderListScreen) }) {
              Icon(Icons.Filled.Folder, contentDescription = "Browse files")
            }
            IconButton(onClick = { backStack.add(PreferencesScreen) }) {
              Icon(Icons.Filled.Settings, contentDescription = "Settings")
            }
          },
        )
      },
      floatingActionButton = {
        FloatingActionButton(
          onClick = { backStack.add(SyncStatusScreen) },
          modifier = Modifier.padding(bottom = navigationBarHeight),
        ) {
          if (uiState.errorCount > 0) {
            BadgedBox(badge = { Badge { Text(uiState.errorCount.toString()) } }) {
              Icon(Icons.Filled.Edit, contentDescription = "Sync status — ${uiState.errorCount} need attention")
            }
          } else {
            Icon(Icons.Filled.Edit, contentDescription = "Sync status")
          }
        }
      },
    ) { paddingValues ->
      PullRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = { viewModel.refreshLibrary() },
        listState = listState,
        modifier = Modifier
          .fillMaxSize()
          .padding(paddingValues),
      ) {
        when {
          uiState.isLoading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
              CircularProgressIndicator()
            }
          }

          uiState.isEmpty -> {
            EmptyState(
              icon = Icons.Filled.Tv,
              title = if (uiState.libraryConfigured) "Nothing matched yet" else "No library folders configured",
              message = if (uiState.libraryConfigured) {
                "Pull down to rescan, or add more files to your library folders."
              } else {
                "Add a folder to scan from Settings, then pull down to scan your library."
              },
              modifier = Modifier.fillMaxSize(),
            )
          }

          else -> {
            LazyColumn(
              state = listState,
              contentPadding = PaddingValues(
                top = MaterialTheme.spacing.smaller,
                bottom = navigationBarHeight + MaterialTheme.spacing.smaller,
              ),
            ) {
              if (uiState.continueWatching.isNotEmpty()) {
                item(key = "continue_watching") {
                  ContinueWatchingRow(
                    entries = uiState.continueWatching,
                    onItemClick = { item -> MediaUtils.playFile(item.filePath, context, "continue_watching") },
                  )
                }
              }

              if (uiState.shows.isNotEmpty()) {
                item(key = "tv_shows") {
                  LibraryPosterRow(title = "TV Shows", itemCount = uiState.shows.size) {
                    items(uiState.shows, key = { "show_${it.tmdbId}" }) { show ->
                      PosterCard(
                        title = show.name,
                        posterUrl = show.posterUrl,
                        rating = show.rating,
                        onClick = { backStack.add(ShowDetailScreen(show.tmdbId)) },
                      )
                    }
                  }
                }
              }

              if (uiState.movies.isNotEmpty()) {
                item(key = "movies") {
                  LibraryPosterRow(title = "Movies", itemCount = uiState.movies.size) {
                    items(uiState.movies, key = { "movie_${it.filePath}" }) { movie ->
                      PosterCard(
                        title = movie.title,
                        posterUrl = movie.posterUrl,
                        rating = movie.rating,
                        onClick = { backStack.add(MovieDetailScreen(movie.tmdbId, movie.filePath)) },
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

