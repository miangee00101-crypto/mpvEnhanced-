package app.marlboroadvance.mpvex.ui.browser.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import app.marlboroadvance.mpvex.database.entities.LibrarySeasonEntity
import app.marlboroadvance.mpvex.metadata.network.TmdbApiClient
import app.marlboroadvance.mpvex.ui.theme.spacing
import coil.compose.AsyncImage
import java.util.Locale

private val POSTER_WIDTH = 110.dp

/**
 * Season posters row — each card shows the season poster, name, episode count,
 * and an avg-rating badge (real IMDb avg from OMDb episode data, falling back to
 * TMDB's own avg when OMDb data isn't in yet). Tapping a card selects it so the
 * episode list below (6d) can scroll/filter to that season.
 *
 * No per-season RT score: no API exposes it without fragile scraping, so the
 * badge is IMDb (or TMDB fallback) only, per decision when this chunk was scoped.
 */
@Composable
fun DetailSeasonsSection(
  seasons: List<LibrarySeasonEntity>,
  seasonRatings: Map<Int, Double?>,
  selectedSeasonNumber: Int?,
  onSeasonClick: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (seasons.isEmpty()) return

  Column(modifier = modifier) {
    Text(
      text = "Seasons",
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.Bold,
      modifier = Modifier.padding(bottom = MaterialTheme.spacing.smaller),
    )
    LazyRow(
      contentPadding = PaddingValues(horizontal = 0.dp),
      horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
    ) {
      items(seasons, key = { it.seasonNumber }) { season ->
        SeasonPosterCard(
          season = season,
          avgRating = seasonRatings[season.seasonNumber],
          isSelected = season.seasonNumber == selectedSeasonNumber,
          onClick = { onSeasonClick(season.seasonNumber) },
        )
      }
    }
  }
}

@Composable
private fun SeasonPosterCard(
  season: LibrarySeasonEntity,
  avgRating: Double?,
  isSelected: Boolean,
  onClick: () -> Unit,
) {
  Column(
    modifier = Modifier
      .width(POSTER_WIDTH)
      .clickable(onClick = onClick),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .aspectRatio(2f / 3f)
        .clip(RoundedCornerShape(MaterialTheme.spacing.small))
        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        .then(
          if (isSelected) {
            Modifier.border(
              width = 2.dp,
              color = MaterialTheme.colorScheme.primary,
              shape = RoundedCornerShape(MaterialTheme.spacing.small),
            )
          } else {
            Modifier
          },
        ),
    ) {
      val posterUrl = TmdbApiClient.posterUrl(season.posterPath)
      if (posterUrl != null) {
        AsyncImage(
          model = posterUrl,
          contentDescription = season.name,
          modifier = Modifier.fillMaxSize(),
          contentScale = ContentScale.Crop,
        )
      }
      if (avgRating != null && avgRating > 0.0) {
        Row(
          modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(MaterialTheme.spacing.extraSmall)
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.65f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.Star,
            contentDescription = null,
            tint = Color(0xFFFFC107),
            modifier = Modifier.width(11.dp),
          )
          Text(
            text = String.format(Locale.US, "%.1f", avgRating),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = Color.White,
          )
        }
      }
    }
    Text(
      text = season.name.ifBlank { "Season ${season.seasonNumber}" },
      style = MaterialTheme.typography.labelMedium,
      fontWeight = FontWeight.Medium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.padding(top = MaterialTheme.spacing.extraSmall),
    )
    Text(
      text = "${season.episodeCount} episodes",
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
