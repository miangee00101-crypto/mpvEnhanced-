package app.marlboroadvance.mpvex.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import app.marlboroadvance.mpvex.R
import kotlinx.coroutines.delay

/**
 * Splash overlay shown briefly on cold app launch, sitting above the main content
 * while it composes/loads underneath, then fading away.
 *
 * Controlled by AppearancePreferences.showSplashScreen; the caller is responsible
 * for not composing this at all when the preference is disabled.
 */
private const val SPLASH_MIN_DURATION_MS = 1400L
private const val SPLASH_FADE_MS = 350

private val SplashBackgroundColor = Color(0xFF050B12)

@Composable
fun SplashScreenOverlay(onFinished: () -> Unit) {
  var visible by remember { mutableStateOf(true) }

  LaunchedEffect(Unit) {
    delay(SPLASH_MIN_DURATION_MS)
    visible = false
    delay(SPLASH_FADE_MS.toLong())
    onFinished()
  }

  AnimatedVisibility(
    visible = visible,
    exit = fadeOut(animationSpec = tween(durationMillis = SPLASH_FADE_MS)),
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(SplashBackgroundColor),
      contentAlignment = Alignment.Center,
    ) {
      Image(
        painter = painterResource(id = R.drawable.splash_screen),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxSize(0.55f),
      )
    }
  }
}
