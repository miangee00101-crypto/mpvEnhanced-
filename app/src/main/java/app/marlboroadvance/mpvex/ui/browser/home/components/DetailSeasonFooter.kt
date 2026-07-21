package app.marlboroadvance.mpvex.ui.browser.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import app.marlboroadvance.mpvex.database.entities.LibrarySeasonEntity
import app.marlboroadvance.mpvex.ui.theme.spacing

/**
 * Maps TMDB's raw TV show status to the four labels Mian asked for
 * (Completed/Ongoing/Returning/Cancelled). TMDB's own vocabulary is
 * "Returning Series", "Ended", "Canceled", "In Production", "Planned",
 * "Pilot" — "In Production"/"Planned"/"Pilot" all mean the show is active
 * but between air dates, which reads best as "Ongoing" rather than
 * "Returning" (that label is reserved for a show TMDB has actually marked
 * as an ongoing returning series).
 */
fun displayShowStatus(rawStatus: String?): String =
  when (rawStatus) {
    "Ended" -> "Completed"
    "Canceled", "Cancelled" -> "Cancelled"
    "Returning Series" -> "Returning"
    "In Production", "Planned", "Pilot" -> "Ongoing"
    else -> "Ongoing"
  }

private fun statusColor(displayStatus: String): Color =
  when (displayStatus) {
    "Completed" -> Color(0xFF4CAF50)
    "Returning" -> Color(0xFF2196F3)
    "Cancelled" -> Color(0xFFF44336)
    else -> Color(0xFFFFA726) // Ongoing
  }

/**
 * Season page footer (chunk 14): show status pill + a line covering how
 * many of this season's aired episodes are actually on-device and how many
 * of those the user has already finished. "Aired" comes straight from
 * TMDB's season episode count; "available"/"watched" are both purely
 * local — no server-side watched flag exists yet (that's the Trakt phase).
 */
@Composable
fun SeasonFooterInfo(
  showStatus: String?,
  season: LibrarySeasonEntity,
  availableCount: Int,
  watchedCount: Int,
  modifier: Modifier = Modifier,
) {
  val status = displayShowStatus(showStatus)
  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
    ) {
      Row(
        modifier = Modifier
          .clip(RoundedCornerShape(50))
          .background(statusColor(status).copy(alpha = 0.16f))
          .padding(horizontal = MaterialTheme.spacing.small, vertical = MaterialTheme.spacing.extraSmall),
      ) {
        Text(
          text = status,
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Medium,
          color = statusColor(status),
        )
      }
      Text(
        text = season.name.ifBlank { "Season ${season.seasonNumber}" },
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Text(
      text = "${season.episodeCount} aired · $availableCount on device · $watchedCount watched",
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(top = MaterialTheme.spacing.extraSmall),
    )
  }
}
