package app.marlboroadvance.mpvex.ui.browser.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import app.marlboroadvance.mpvex.database.dao.LibraryMovieDao
import app.marlboroadvance.mpvex.database.entities.LibraryMovieEntity
import app.marlboroadvance.mpvex.metadata.network.TmdbApiClient
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.ui.browser.home.components.DetailCastSection
import app.marlboroadvance.mpvex.ui.browser.home.components.DetailGenresRow
import app.marlboroadvance.mpvex.ui.browser.home.components.DetailHeroSection
import app.marlboroadvance.mpvex.ui.browser.home.components.DetailRatingsRow
import app.marlboroadvance.mpvex.ui.browser.home.components.audioLabel
import app.marlboroadvance.mpvex.ui.theme.spacing
import app.marlboroadvance.mpvex.ui.utils.LocalBackStack
import app.marlboroadvance.mpvex.utils.media.MediaUtils
import kotlinx.serialization.Serializable
import org.koin.compose.koinInject

/**
 * Movie detail — 6a: hero (backdrop + overlapping poster), overview, genre
 * chips. 6b: director + cast row. 6e: movie variant wiring — ratings row
 * carries a quality chip (e.g. "1080p") since a movie has one file and one
 * quality, unlike a show where quality is per-episode; no season/episode
 * sections since this screen is movies-only.
 */
@Serializable
data class MovieDetailScreen(
  val tmdbId: Int,
  val filePath: String,
) : Screen {
  @OptIn(ExperimentalMaterial3Api::class)
  @Composable
  override fun Content() {
    val context = LocalContext.current
    val backStack = LocalBackStack.current
    val movieDao = koinInject<LibraryMovieDao>()

    var movie by remember { mutableStateOf<LibraryMovieEntity?>(null) }

    LaunchedEffect(filePath) {
      movie = movieDao.getByPath(filePath)
    }

    Scaffold(
      topBar = {
        TopAppBar(
          title = {},
          navigationIcon = {
            IconButton(onClick = { backStack.removeLastOrNull() }) {
              Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = Color.White,
              )
            }
          },
          colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
        )
      },
      floatingActionButton = {
        ExtendedFloatingActionButton(
          text = { Text("Play") },
          icon = { Icon(Icons.Filled.PlayArrow, contentDescription = null) },
          onClick = { MediaUtils.playFile(filePath, context, "movie_detail") },
        )
      },
    ) { paddingValues ->
      val currentMovie = movie
      if (currentMovie == null) {
        Box(modifier = Modifier.fillMaxSize().padding(paddingValues), contentAlignment = Alignment.Center) {
          CircularProgressIndicator()
        }
        return@Scaffold
      }

      LazyColumn(modifier = Modifier.fillMaxSize()) {
        item {
          DetailHeroSection(
            title = currentMovie.title,
            backdropUrl = TmdbApiClient.backdropUrl(currentMovie.backdropPath),
            posterUrl = TmdbApiClient.posterUrl(currentMovie.posterPath),
            metaLine = listOfNotNull(
              currentMovie.releaseDate?.take(4),
              currentMovie.runtimeMinutes?.let { "$it min" },
            ).joinToString(" · "),
          )

          Column(modifier = Modifier.padding(horizontal = MaterialTheme.spacing.medium)) {
            val techLabel = listOfNotNull(
              currentMovie.qualityLabel,
              currentMovie.videoCodec,
              audioLabel(currentMovie.audioCodec, currentMovie.audioChannelLayout),
            ).joinToString(" · ").takeIf { it.isNotBlank() }
            DetailRatingsRow(
              imdbRating = currentMovie.imdbRating,
              rottenTomatoesRating = currentMovie.rottenTomatoesRating,
              metacriticRating = currentMovie.metacriticRating,
              qualityLabel = techLabel,
              modifier = Modifier.padding(top = MaterialTheme.spacing.small),
            )
            DetailGenresRow(
              genres = currentMovie.genres,
              modifier = Modifier.padding(top = MaterialTheme.spacing.small),
            )
            if (currentMovie.overview.isNotBlank()) {
              Text(
                currentMovie.overview,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = MaterialTheme.spacing.small),
              )
            }
            DetailCastSection(
              directors = currentMovie.directors,
              castEncoded = currentMovie.castEncoded,
              modifier = Modifier.padding(top = MaterialTheme.spacing.medium),
            )
          }
        }

        // Bottom breathing room so the Play FAB doesn't sit on top of the last line.
        item { Box(modifier = Modifier.padding(bottom = MaterialTheme.spacing.extraLarge)) }
      }
    }
  }
}
