package app.marlboroadvance.mpvex.ui.browser.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Hd
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.ui.theme.spacing
import coil.compose.AsyncImage
import java.util.Locale

/**
 * Backdrop + overlapping poster + title, shared by [app.marlboroadvance.mpvex.ui.browser.home.ShowDetailScreen]
 * and [app.marlboroadvance.mpvex.ui.browser.home.MovieDetailScreen]. Ratings/genres/overview render below it.
 */
@Composable
fun DetailHeroSection(
  title: String,
  backdropUrl: String?,
  posterUrl: String?,
  metaLine: String,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.fillMaxWidth()) {
    Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
      if (backdropUrl != null) {
        AsyncImage(
          model = backdropUrl,
          contentDescription = title,
          modifier = Modifier.fillMaxSize(),
          contentScale = ContentScale.Crop,
        )
      } else {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        )
      }
      // Scrim so the poster/title overlay stays legible over any backdrop.
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(
            Brush.verticalGradient(
              colors = listOf(Color.Transparent, MaterialTheme.colorScheme.surface),
              startY = 0.35f,
            ),
          ),
      )

      Row(
        modifier = Modifier
          .align(Alignment.BottomStart)
          .padding(MaterialTheme.spacing.medium),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
      ) {
        Box(
          modifier = Modifier
            .width(88.dp)
            .aspectRatio(2f / 3f)
            .clip(RoundedCornerShape(MaterialTheme.spacing.small))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
          if (posterUrl != null) {
            AsyncImage(
              model = posterUrl,
              contentDescription = title,
              modifier = Modifier.fillMaxSize(),
              contentScale = ContentScale.Crop,
            )
          }
        }
        Column(modifier = Modifier.padding(bottom = MaterialTheme.spacing.extraSmall)) {
          Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 3,
          )
          if (metaLine.isNotBlank()) {
            Text(
              text = metaLine,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(top = MaterialTheme.spacing.extraSmall),
            )
          }
        }
      }
    }
  }
}

/**
 * IMDb / RT / Metacritic chips, in that order, skipping any source with no data.
 * [qualityLabel] is movie-specific (e.g. "1080p") — a show has no single quality
 * since that's per-episode (see the episode list's own quality badges instead),
 * so [ShowDetailScreen][app.marlboroadvance.mpvex.ui.browser.home.ShowDetailScreen]
 * simply omits it and only [MovieDetailScreen][app.marlboroadvance.mpvex.ui.browser.home.MovieDetailScreen]
 * passes one in.
 */
@Composable
fun DetailRatingsRow(
  imdbRating: Double?,
  rottenTomatoesRating: Int?,
  metacriticRating: Int?,
  qualityLabel: String? = null,
  modifier: Modifier = Modifier,
) {
  val hasAny = (imdbRating != null && imdbRating > 0.0) ||
    (rottenTomatoesRating != null) ||
    (metacriticRating != null) ||
    !qualityLabel.isNullOrBlank()
  if (!hasAny) return

  Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (imdbRating != null && imdbRating > 0.0) {
      RatingChip(label = "IMDb", value = String.format(Locale.US, "%.1f", imdbRating))
    }
    if (rottenTomatoesRating != null) {
      RatingChip(label = "RT", value = "$rottenTomatoesRating%")
    }
    if (metacriticRating != null) {
      RatingChip(label = "Metacritic", value = metacriticRating.toString())
    }
    if (!qualityLabel.isNullOrBlank()) {
      QualityChip(label = qualityLabel)
    }
  }
}

@Composable
private fun QualityChip(label: String) {
  Row(
    modifier = Modifier
      .clip(RoundedCornerShape(50))
      .background(MaterialTheme.colorScheme.surfaceContainerHigh)
      .padding(horizontal = MaterialTheme.spacing.small, vertical = MaterialTheme.spacing.extraSmall),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Icon(
      imageVector = Icons.Filled.Hd,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.width(14.dp),
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      fontWeight = FontWeight.Medium,
    )
  }
}

@Composable
private fun RatingChip(label: String, value: String) {
  Row(
    modifier = Modifier
      .clip(RoundedCornerShape(50))
      .background(MaterialTheme.colorScheme.surfaceContainerHigh)
      .padding(horizontal = MaterialTheme.spacing.small, vertical = MaterialTheme.spacing.extraSmall),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Icon(
      imageVector = Icons.Filled.Star,
      contentDescription = null,
      tint = Color(0xFFFFC107),
      modifier = Modifier.width(14.dp),
    )
    Text(
      text = "$label $value",
      style = MaterialTheme.typography.labelMedium,
      fontWeight = FontWeight.Medium,
    )
  }
}

/** Comma-separated genre string rendered as wrapping chips. */
@Composable
fun DetailGenresRow(genres: String, modifier: Modifier = Modifier) {
  val genreList = genres.split(",").map { it.trim() }.filter { it.isNotEmpty() }
  if (genreList.isEmpty()) return

  FlowRow(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
  ) {
    genreList.forEach { genre ->
      Text(
        text = genre,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
          .clip(RoundedCornerShape(50))
          .background(MaterialTheme.colorScheme.surfaceContainerHigh)
          .padding(horizontal = MaterialTheme.spacing.small, vertical = MaterialTheme.spacing.extraSmall),
      )
    }
  }
}
