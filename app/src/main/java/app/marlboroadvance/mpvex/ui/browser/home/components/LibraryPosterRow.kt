package app.marlboroadvance.mpvex.ui.browser.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.ui.theme.spacing
import coil.compose.AsyncImage
import java.util.Locale

private val POSTER_WIDTH = 128.dp

@Composable
fun LibraryPosterRow(
  title: String,
  itemCount: Int,
  modifier: Modifier = Modifier,
  content: LazyListScope.() -> Unit,
) {
  Column(modifier = modifier) {
    Row(
      modifier = Modifier
        .padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.smaller),
      horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )
      Text(
        text = itemCount.toString(),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    LazyRow(
      contentPadding = PaddingValues(horizontal = MaterialTheme.spacing.medium),
      horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
    ) {
      content()
    }
  }
}

@Composable
fun PosterCard(
  title: String,
  posterUrl: String?,
  rating: Double?,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  fallbackIcon: ImageVector? = null,
) {
  Column(
    modifier = modifier
      .width(POSTER_WIDTH)
      .clickable(onClick = onClick),
  ) {
    Box(
      modifier = Modifier
        .aspectRatio(2f / 3f)
        .clip(RoundedCornerShape(MaterialTheme.spacing.small))
        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
      if (posterUrl != null) {
        AsyncImage(
          model = posterUrl,
          contentDescription = title,
          modifier = Modifier.fillMaxSize(),
          contentScale = androidx.compose.ui.layout.ContentScale.Crop,
        )
      } else if (fallbackIcon != null) {
        Icon(
          imageVector = fallbackIcon,
          contentDescription = title,
          modifier = Modifier
            .align(Alignment.Center)
            .padding(MaterialTheme.spacing.large),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      if (rating != null && rating > 0.0) {
        RatingBadge(
          rating = rating,
          modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(MaterialTheme.spacing.extraSmall),
        )
      }
    }
    Text(
      text = title,
      style = MaterialTheme.typography.bodyMedium,
      fontWeight = FontWeight.Medium,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.padding(top = MaterialTheme.spacing.extraSmall),
    )
  }
}

@Composable
private fun RatingBadge(
  rating: Double,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier
      .clip(RoundedCornerShape(50))
      .background(Color.Black.copy(alpha = 0.65f))
      .padding(horizontal = 6.dp, vertical = 3.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Icon(
      imageVector = Icons.Filled.Star,
      contentDescription = null,
      tint = Color(0xFFFFC107),
      modifier = Modifier.width(12.dp),
    )
    Text(
      text = String.format(Locale.US, "%.1f", rating),
      color = Color.White,
      style = MaterialTheme.typography.labelSmall,
      fontWeight = FontWeight.Bold,
    )
  }
}

