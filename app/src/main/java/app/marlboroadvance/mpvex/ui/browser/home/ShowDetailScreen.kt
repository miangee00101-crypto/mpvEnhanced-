package app.marlboroadvance.mpvex.ui.browser.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import app.marlboroadvance.mpvex.database.dao.LibraryEpisodeDao
import app.marlboroadvance.mpvex.database.dao.LibrarySeasonDao
import app.marlboroadvance.mpvex.database.dao.LibraryShowDao
import app.marlboroadvance.mpvex.database.entities.LibraryShowEntity
import app.marlboroadvance.mpvex.domain.playbackstate.repository.PlaybackStateRepository
import app.marlboroadvance.mpvex.metadata.network.TmdbApiClient
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.ui.browser.home.components.DetailCastSection
import app.marlboroadvance.mpvex.ui.browser.home.components.DetailEpisodeRatingGraph
import app.marlboroadvance.mpvex.ui.browser.home.components.DetailEpisodeSection
import app.marlboroadvance.mpvex.ui.browser.home.components.DetailGenresRow
import app.marlboroadvance.mpvex.ui.browser.home.components.DetailHeroSection
import app.marlboroadvance.mpvex.ui.browser.home.components.DetailRatingsRow
import app.marlboroadvance.mpvex.ui.browser.home.components.DetailSeasonsSection
import app.marlboroadvance.mpvex.ui.browser.home.components.SeasonFooterInfo
import app.marlboroadvance.mpvex.ui.theme.spacing
import app.marlboroadvance.mpvex.ui.utils.LocalBackStack
import app.marlboroadvance.mpvex.utils.media.MediaUtils
import kotlinx.serialization.Serializable
import org.koin.compose.koinInject
import java.io.File

/**
 * Show detail — 6a: hero (backdrop + overlapping poster), ratings row, genre
 * chips, overview. 6b: director + cast row. 6c: season posters row with avg
 * IMDb rating badge, tappable to select a season. 6d: full episode list for
 * the selected season — stills, synopsis, per-episode IMDb rating, quality
 * tag, tap to play. The movie variant (6e) still lands as a follow-up.
 */
@Serializable
data class ShowDetailScreen(val tmdbId: Int) : Screen {
  @OptIn(ExperimentalMaterial3Api::class)
  @Composable
  override fun Content() {
    val context = LocalContext.current
    val backStack = LocalBackStack.current
    val showDao = koinInject<LibraryShowDao>()
    val seasonDao = koinInject<LibrarySeasonDao>()
    val episodeDao = koinInject<LibraryEpisodeDao>()
    val playbackStateRepository = koinInject<PlaybackStateRepository>()

    var show by remember { mutableStateOf<LibraryShowEntity?>(null) }
    val seasons by seasonDao.observeForShow(tmdbId).collectAsState(initial = emptyList())
    var seasonRatings by remember { mutableStateOf<Map<Int, Double?>>(emptyMap()) }
    var selectedSeasonNumber by remember { mutableStateOf<Int?>(null) }
    val episodes by remember(selectedSeasonNumber) {
      episodeDao.observeForSeason(tmdbId, selectedSeasonNumber ?: -1)
    }.collectAsState(initial = emptyList())
    var watchedCount by remember(selectedSeasonNumber) { mutableStateOf(0) }

    LaunchedEffect(tmdbId) {
      show = showDao.getByTmdbId(tmdbId)
    }

    // "Watched" has no server-side flag yet (that lands with the Trakt
    // phase) — this reuses the same local playback-progress heuristic the
    // Continue Watching row already uses: a file counts as finished once
    // its saved position crosses 95% of its saved duration.
    LaunchedEffect(episodes) {
      if (episodes.isEmpty()) {
        watchedCount = 0
        return@LaunchedEffect
      }
      val playbackByFileName = runCatching { playbackStateRepository.getAllPlaybackStates() }
        .getOrDefault(emptyList())
        .associateBy { it.mediaTitle }
      watchedCount = episodes.count { episode ->
        val state = playbackByFileName[File(episode.localFilePath).name] ?: return@count false
        val duration = state.lastPosition + state.timeRemaining
        duration > 0 && state.lastPosition.toFloat() / duration.toFloat() >= 0.95f
      }
    }

    // Real IMDb avg per season (from OMDb-backed episode data), falling back to
    // TMDB's own avg when OMDb ratings haven't synced in yet for that season.
    LaunchedEffect(seasons) {
      if (seasons.isEmpty()) return@LaunchedEffect
      val ratings = seasons.associate { season ->
        val imdbAvg = episodeDao.getAverageImdbRatingForSeason(tmdbId, season.seasonNumber)
        val rating = imdbAvg ?: episodeDao.getAverageTmdbRatingForSeason(tmdbId, season.seasonNumber)
        season.seasonNumber to rating
      }
      seasonRatings = ratings
      if (selectedSeasonNumber == null) {
        selectedSeasonNumber = seasons.firstOrNull()?.seasonNumber
      }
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
    ) { paddingValues ->
      val currentShow = show
      if (currentShow == null) {
        Box(modifier = Modifier.fillMaxSize().padding(paddingValues), contentAlignment = Alignment.Center) {
          CircularProgressIndicator()
        }
        return@Scaffold
      }

      // Hero draws under the transparent top bar, so no top padding here.
      LazyColumn(modifier = Modifier.fillMaxSize()) {
        item {
          DetailHeroSection(
            title = currentShow.name,
            backdropUrl = TmdbApiClient.backdropUrl(currentShow.backdropPath),
            posterUrl = TmdbApiClient.posterUrl(currentShow.posterPath),
            metaLine = listOfNotNull(
              currentShow.firstAirDate?.take(4),
              "${currentShow.numberOfSeasons} seasons",
              "${currentShow.numberOfEpisodes} episodes",
            ).joinToString(" · "),
          )

          Column(modifier = Modifier.padding(horizontal = MaterialTheme.spacing.medium)) {
            DetailRatingsRow(
              imdbRating = currentShow.imdbRating,
              rottenTomatoesRating = currentShow.rottenTomatoesRating,
              metacriticRating = currentShow.metacriticRating,
              modifier = Modifier.padding(top = MaterialTheme.spacing.small),
            )
            DetailGenresRow(
              genres = currentShow.genres,
              modifier = Modifier.padding(top = MaterialTheme.spacing.small),
            )
            if (currentShow.overview.isNotBlank()) {
              Text(
                currentShow.overview,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = MaterialTheme.spacing.small),
              )
            }
            DetailCastSection(
              directors = currentShow.directors,
              castEncoded = currentShow.castEncoded,
              modifier = Modifier.padding(top = MaterialTheme.spacing.medium),
            )
            DetailSeasonsSection(
              seasons = seasons,
              seasonRatings = seasonRatings,
              selectedSeasonNumber = selectedSeasonNumber,
              onSeasonClick = { seasonNumber -> selectedSeasonNumber = seasonNumber },
              modifier = Modifier.padding(top = MaterialTheme.spacing.large),
            )
            seasons.firstOrNull { it.seasonNumber == selectedSeasonNumber }?.let { selectedSeason ->
              SeasonFooterInfo(
                showStatus = currentShow.status,
                season = selectedSeason,
                availableCount = episodes.size,
                watchedCount = watchedCount,
                modifier = Modifier.padding(top = MaterialTheme.spacing.small),
              )
            }
            DetailEpisodeRatingGraph(
              episodes = episodes,
              modifier = Modifier.padding(top = MaterialTheme.spacing.large),
            )
            DetailEpisodeSection(
              episodes = episodes,
              onEpisodeClick = { episode ->
                MediaUtils.playFile(episode.localFilePath, context, "show_detail")
              },
              modifier = Modifier.padding(top = MaterialTheme.spacing.large),
            )
          }
        }

        item { Box(modifier = Modifier.padding(bottom = MaterialTheme.spacing.large)) }
      }
    }
  }
}
