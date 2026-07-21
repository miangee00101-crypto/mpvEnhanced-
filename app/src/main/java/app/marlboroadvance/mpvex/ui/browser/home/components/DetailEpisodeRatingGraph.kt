package app.marlboroadvance.mpvex.ui.browser.home.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.database.entities.LibraryEpisodeEntity
import app.marlboroadvance.mpvex.ui.theme.spacing
import java.util.Locale

private val GRAPH_HEIGHT = 120.dp

/**
 * Per-episode rating graph (chunk 14) — a simple line-and-dot chart across
 * the currently selected season, x-axis is episode number, y-axis is
 * rating (real IMDb where OMDb has synced it, TMDB's vote average as
 * fallback — same source priority the episode list badges already use).
 * Drawn with a plain Canvas rather than pulling in a charting library,
 * since it's one lightweight line for a handful of points.
 */
@Composable
fun DetailEpisodeRatingGraph(
  episodes: List<LibraryEpisodeEntity>,
  modifier: Modifier = Modifier,
) {
  val points = episodes
    .sortedBy { it.episodeNumber }
    .mapNotNull { episode ->
      val rating = episode.imdbRating?.takeIf { it > 0.0 } ?: episode.tmdbVoteAverage.takeIf { it > 0.0 }
      rating?.let { episode.episodeNumber to it }
    }

  // Need at least two rated episodes for a graph to mean anything.
  if (points.size < 2) return

  val minRating = points.minOf { it.second }
  val maxRating = points.maxOf { it.second }
  val ratingRange = (maxRating - minRating).takeIf { it > 0.01 } ?: 1.0

  Column(modifier = modifier.fillMaxWidth()) {
    Text(
      text = "Episode Ratings",
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.Bold,
      modifier = Modifier.padding(bottom = MaterialTheme.spacing.smaller),
    )
    Box(modifier = Modifier.fillMaxWidth().height(GRAPH_HEIGHT)) {
      RatingCanvas(points = points, minRating = minRating, maxRating = maxRating, ratingRange = ratingRange)
    }
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = "Low ${String.format(Locale.US, "%.1f", minRating)}",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = "High ${String.format(Locale.US, "%.1f", maxRating)}",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun RatingCanvas(
  points: List<Pair<Int, Double>>,
  minRating: Double,
  maxRating: Double,
  ratingRange: Double,
) {
  val lineColor = MaterialTheme.colorScheme.primary
  val gridColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.15f)

  Canvas(modifier = Modifier.fillMaxWidth().height(GRAPH_HEIGHT)) {
    val paddingPx = 4.dp.toPx()
    val chartWidth = size.width - paddingPx * 2
    val chartHeight = size.height - paddingPx * 2

    // Baseline grid — just top/bottom guide lines, nothing fancier is needed at this size.
    drawLine(gridColor, Offset(paddingPx, paddingPx), Offset(size.width - paddingPx, paddingPx), strokeWidth = 1.dp.toPx())
    drawLine(
      gridColor,
      Offset(paddingPx, size.height - paddingPx),
      Offset(size.width - paddingPx, size.height - paddingPx),
      strokeWidth = 1.dp.toPx(),
    )

    val xStep = if (points.size > 1) chartWidth / (points.size - 1) else 0f
    val offsets = points.mapIndexed { index, (_, rating) ->
      val x = paddingPx + xStep * index
      val normalized = ((rating - minRating) / ratingRange).toFloat()
      val y = paddingPx + chartHeight * (1f - normalized)
      Offset(x, y)
    }

    for (i in 0 until offsets.size - 1) {
      drawLine(lineColor, offsets[i], offsets[i + 1], strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    }
    offsets.forEach { offset ->
      drawCircle(lineColor, radius = 3.dp.toPx(), center = offset)
    }
  }
}
