package app.marlboroadvance.mpvex.ui.browser.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.metadata.model.CastMember
import app.marlboroadvance.mpvex.metadata.model.decodeCast
import app.marlboroadvance.mpvex.metadata.network.TmdbApiClient
import app.marlboroadvance.mpvex.ui.theme.spacing
import coil.compose.AsyncImage

private val PHOTO_WIDTH = 76.dp

/** Director credit + horizontally scrolling cast row. Renders nothing if there's no cast/director data. */
@Composable
fun DetailCastSection(
  directors: String,
  castEncoded: String,
  modifier: Modifier = Modifier,
) {
  val cast = remember(castEncoded) { decodeCast(castEncoded) }
  if (directors.isBlank() && cast.isEmpty()) return

  Column(modifier = modifier) {
    if (directors.isNotBlank()) {
      Text(
        text = if (directors.contains(",")) "Directors: $directors" else "Director: $directors",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    if (cast.isNotEmpty()) {
      Text(
        text = "Cast",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = MaterialTheme.spacing.medium, bottom = MaterialTheme.spacing.smaller),
      )
      LazyRow(
        contentPadding = PaddingValues(horizontal = 0.dp),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
      ) {
        items(cast, key = { it.name + it.character }) { member -> CastMemberCard(member) }
      }
    }
  }
}

@Composable
private fun CastMemberCard(member: CastMember) {
  Column(
    modifier = Modifier.width(PHOTO_WIDTH),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box(
      modifier = Modifier
        .width(PHOTO_WIDTH)
        .aspectRatio(1f)
        .clip(CircleShape)
        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
      val profileUrl = TmdbApiClient.profileUrl(member.profilePath)
      if (profileUrl != null) {
        AsyncImage(
          model = profileUrl,
          contentDescription = member.name,
          modifier = Modifier.fillMaxSize(),
          contentScale = ContentScale.Crop,
        )
      } else {
        Icon(
          imageVector = Icons.Filled.Person,
          contentDescription = member.name,
          modifier = Modifier.fillMaxSize().padding(MaterialTheme.spacing.medium),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    Text(
      text = member.name,
      style = MaterialTheme.typography.labelMedium,
      fontWeight = FontWeight.Medium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.padding(top = MaterialTheme.spacing.extraSmall),
    )
    if (member.character.isNotBlank()) {
      Text(
        text = member.character,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
