package app.marlboroadvance.mpvex.ui.browser.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.database.entities.LibraryEpisodeEntity
import app.marlboroadvance.mpvex.metadata.network.TmdbApiClient
import app.marlboroadvance.mpvex.ui.theme.spacing
import coil.compose.AsyncImage
import java.util.Locale

private val STILL_WIDTH = 140.dp

/**
 * Full episode list for the currently selected season — still thumbnail, episode
 * number + title, synopsis, real per-episode IMDb rating (OMDb-backed, falls back
 * to TMDB's own vote average when OMDb hasn't matched yet), and a quality tag
 * pulled from the local file probe. Tapping a row plays that episode's file.
 */
@Composable
fun DetailEpisodeSection(
  episodes: List<LibraryEpisodeEntity>,
  onEpisodeClick: (LibraryEpisodeEntity) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (episodes.isEmpty()) return

  Column(modifier = modifier) {
    Text(
      text = "Episodes",
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.Bold,
      modifier = Modifier.padding(bottom = MaterialTheme.spacing.smaller),
    )
    Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)) {
      episodes.forEach { episode ->
        EpisodeRow(episode = episode, onClick = { onEpisodeClick(episode) })
      }
    }
  }
}

@Composable
private fun EpisodeRow(
  episode: LibraryEpisodeEntity,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .clickable(onClick = onClick),
    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
  ) {
    Box(
      modifier = Modifier
        .width(STILL_WIDTH)
        .aspectRatio(16f / 9f)
        .clip(RoundedCornerShape(MaterialTheme.spacing.small))
        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
      val stillUrl = TmdbApiClient.backdropUrl(episode.stillPath)
      if (stillUrl != null) {
        AsyncImage(
          model = stillUrl,
          contentDescription = episode.name,
          modifier = Modifier.fillMaxSize(),
          contentScale = ContentScale.Crop,
        )
      }
      Icon(
        imageVector = Icons.Filled.PlayArrow,
        contentDescription = "Play",
        tint = Color.White,
        modifier = Modifier
          .align(Alignment.Center)
          .background(Color.Black.copy(alpha = 0.35f), shape = CircleShape)
          .padding(MaterialTheme.spacing.extraSmall),
      )
      if (!episode.qualityLabel.isNullOrBlank()) {
        Text(
          text = episode.qualityLabel,
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Medium,
          color = Color.White,
          modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(MaterialTheme.spacing.extraSmall)
            .clip(RoundedCornerShape(4.dp))
            .background(Color.Black.copy(alpha = 0.65f))
            .padding(horizontal = 5.dp, vertical = 1.dp),
        )
      }
    }

    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = "${episode.episodeNumber}. ${episode.name.ifBlank { "Episode ${episode.episodeNumber}" }}",
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Medium,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      val rating = episode.imdbRating?.takeIf { it > 0.0 } ?: episode.tmdbVoteAverage.takeIf { it > 0.0 }
      if (rating != null) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(3.dp),
          modifier = Modifier.padding(top = 2.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.Star,
            contentDescription = null,
            tint = Color(0xFFFFC107),
            modifier = Modifier.width(12.dp),
          )
          Text(
            text = String.format(Locale.US, "%.1f", rating),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          episode.runtimeMinutes?.let { runtime ->
            Text(
              text = "· $runtime min",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
      val techLabel = listOfNotNull(episode.videoCodec, audioLabel(episode.audioCodec, episode.audioChannelLayout))
        .joinToString(" · ")
        .takeIf { it.isNotBlank() }
      if (techLabel != null) {
        Text(
          text = techLabel,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(top = 1.dp),
        )
      }
      if (episode.overview.isNotBlank()) {
        Text(
          text = episode.overview,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.padding(top = 2.dp),
        )
      }
    }
  }
}
