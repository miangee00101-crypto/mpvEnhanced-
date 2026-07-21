package app.marlboroadvance.mpvex.ui.browser.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.ui.browser.home.ContinueWatchingItem
import app.marlboroadvance.mpvex.ui.theme.spacing
import coil.compose.AsyncImage

private val CARD_WIDTH = 220.dp

@Composable
fun ContinueWatchingRow(
  entries: List<ContinueWatchingItem>,
  onItemClick: (ContinueWatchingItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier) {
    Text(
      text = "Continue Watching",
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.Bold,
      modifier = Modifier.padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.smaller),
    )
    LazyRow(
      contentPadding = PaddingValues(horizontal = MaterialTheme.spacing.medium),
      horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
    ) {
      items(entries, key = { it.filePath }) { item ->
        ContinueWatchingCard(item = item, onClick = { onItemClick(item) })
      }
    }
  }
}

@Composable
private fun ContinueWatchingCard(
  item: ContinueWatchingItem,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .width(CARD_WIDTH)
      .clickable(onClick = onClick),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .aspectRatio(16f / 9f)
        .clip(RoundedCornerShape(MaterialTheme.spacing.small))
        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
      if (item.imageUrl != null) {
        AsyncImage(
          model = item.imageUrl,
          contentDescription = item.title,
          modifier = Modifier.fillMaxSize(),
          contentScale = androidx.compose.ui.layout.ContentScale.Crop,
        )
      }

      // Bottom scrim so the progress bar + play icon stay legible over any backdrop.
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(40.dp)
          .align(Alignment.BottomCenter)
          .background(
            Brush.verticalGradient(
              colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)),
            ),
          ),
      )

      Icon(
        imageVector = Icons.Filled.PlayArrow,
        contentDescription = "Resume",
        tint = Color.White,
        modifier = Modifier
          .align(Alignment.Center)
          .background(Color.Black.copy(alpha = 0.35f), shape = androidx.compose.foundation.shape.CircleShape)
          .padding(MaterialTheme.spacing.extraSmall),
      )

      LinearProgressIndicator(
        progress = { item.progress },
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .fillMaxWidth()
          .height(3.dp),
        color = MaterialTheme.colorScheme.primary,
        trackColor = Color.White.copy(alpha = 0.3f),
      )
    }

    Text(
      text = item.title,
      style = MaterialTheme.typography.bodyMedium,
      fontWeight = FontWeight.Medium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.padding(top = MaterialTheme.spacing.extraSmall),
    )
    if (item.subtitle != null) {
      Text(
        text = item.subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
