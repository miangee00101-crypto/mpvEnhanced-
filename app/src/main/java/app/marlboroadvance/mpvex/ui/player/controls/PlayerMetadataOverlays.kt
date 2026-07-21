package app.marlboroadvance.mpvex.ui.player.controls

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.marlboroadvance.mpvex.ui.player.PlayerViewModel
import coil.compose.AsyncImage
import `is`.xyz.mpv.MPVLib

/**
 * Chunk 13 — player overlays layered on top of [PlayerControls]:
 * - top-left content-rating badge (Netflix-style, auto-dismisses)
 * - top-center title/episode overlay (fades in/out with the rest of the controls)
 * - bottom-left pause-screen card (logo, episode number, synopsis)
 *
 * All three simply don't render when the current file has no library match
 * ([PlayerViewModel.overlayMetadata] is null), so this is a no-op for files
 * played outside the scanned library folders.
 */
@Composable
fun PlayerMetadataOverlays(viewModel: PlayerViewModel) {
  val metadata by viewModel.overlayMetadata.collectAsState()
  val showRatingBadge by viewModel.showContentRatingBadge.collectAsState()
  val controlsShown by viewModel.controlsShown.collectAsState()
  val paused by MPVLib.propBoolean["pause"].collectAsState()

  Box(modifier = Modifier.fillMaxSize()) {
    AnimatedVisibility(
      visible = showRatingBadge && !metadata?.contentRating.isNullOrBlank(),
      enter = fadeIn(),
      exit = fadeOut(),
      modifier =
        Modifier
          .align(Alignment.TopStart)
          .windowInsetsPadding(WindowInsets.statusBars)
          .padding(start = 16.dp, top = 12.dp),
    ) {
      metadata?.contentRating?.let { rating ->
        Box(
          modifier =
            Modifier
              .clip(RoundedCornerShape(4.dp))
              .background(Color.Black.copy(alpha = 0.75f))
              .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
          Text(
            text = rating,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
          )
        }
      }
    }

    AnimatedVisibility(
      visible = controlsShown && metadata != null,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier =
        Modifier
          .align(Alignment.TopCenter)
          .windowInsetsPadding(WindowInsets.statusBars)
          .padding(top = 12.dp)
          .widthIn(max = 320.dp),
    ) {
      metadata?.let { meta ->
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Text(
            text = meta.displayTitle,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (meta.seasonNumber != null && meta.episodeNumber != null) {
            val episodeLine =
              "S${meta.seasonNumber} · E${meta.episodeNumber}" +
                (meta.episodeTitle?.let { " · $it" } ?: "")
            Text(
              text = episodeLine,
              color = Color.White.copy(alpha = 0.75f),
              fontSize = 12.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }

    AnimatedVisibility(
      visible = paused == true && metadata != null,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier =
        Modifier
          .align(Alignment.BottomStart)
          .padding(start = 16.dp, bottom = 24.dp)
          .widthIn(max = 340.dp),
    ) {
      metadata?.let { meta ->
        Column {
          if (meta.logoUrl != null) {
            AsyncImage(
              model = meta.logoUrl,
              contentDescription = meta.displayTitle,
              contentScale = ContentScale.Fit,
              modifier =
                Modifier
                  .heightIn(max = 48.dp)
                  .widthIn(max = 220.dp),
            )
          } else {
            Text(
              text = meta.displayTitle,
              color = Color.White,
              fontSize = 18.sp,
              fontWeight = FontWeight.Bold,
            )
          }

          if (meta.seasonNumber != null && meta.episodeNumber != null) {
            val episodeLine =
              "Episode ${meta.episodeNumber}" + (meta.episodeTitle?.let { ": $it" } ?: "")
            Text(
              text = episodeLine,
              color = Color.White.copy(alpha = 0.85f),
              fontSize = 14.sp,
              fontWeight = FontWeight.Medium,
              modifier = Modifier.padding(top = 6.dp),
            )
          }

          if (meta.overview.isNotBlank()) {
            Text(
              text = meta.overview,
              color = Color.White.copy(alpha = 0.7f),
              fontSize = 12.sp,
              maxLines = 3,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.padding(top = 4.dp),
            )
          }
        }
      }
    }
  }
}
