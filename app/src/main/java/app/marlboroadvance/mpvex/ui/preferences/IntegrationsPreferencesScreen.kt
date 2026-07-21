package app.marlboroadvance.mpvex.ui.preferences

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.metadata.network.MdblistApiClient
import app.marlboroadvance.mpvex.metadata.network.OmdbApiClient
import app.marlboroadvance.mpvex.metadata.network.OpenSubtitlesApiClient
import app.marlboroadvance.mpvex.metadata.network.TmdbApiClient
import app.marlboroadvance.mpvex.preferences.MetadataPreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.ui.utils.LocalBackStack
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import org.koin.compose.koinInject

private enum class ValidationState { IDLE, CHECKING, VALID, INVALID }

/**
 * Settings -> Integrations. API keys for the three metadata services the
 * scanner talks to. Each field validates against the real endpoint via the
 * client's own validateApiKey() (built in chunks 1/2b) rather than just
 * checking for a non-blank string.
 */
@Serializable
object IntegrationsPreferencesScreen : Screen {
  @OptIn(ExperimentalMaterial3Api::class)
  @Composable
  override fun Content() {
    val backstack = LocalBackStack.current
    val preferences = koinInject<MetadataPreferences>()
    val tmdbApiClient = koinInject<TmdbApiClient>()
    val mdblistApiClient = koinInject<MdblistApiClient>()
    val omdbApiClient = koinInject<OmdbApiClient>()
    val openSubtitlesApiClient = koinInject<OpenSubtitlesApiClient>()

    Scaffold(
      topBar = {
        TopAppBar(
          title = { Text("Integrations") },
          navigationIcon = {
            IconButton(onClick = backstack::removeLastOrNull) {
              Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null)
            }
          },
          colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
        )
      },
    ) { padding ->
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(padding)
          .verticalScroll(rememberScrollState())
          .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Text(
          text = "These power your library's metadata (posters, ratings, cast, episode info) and subtitle auto-download.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        ApiKeyCard(
          title = "TMDB",
          subtitle = "Required. Posters, synopses, cast, episode/season data.",
          preference = preferences.tmdbApiKey,
          linkUrl = "themoviedb.org/settings/api",
          validate = { tmdbApiClient.validateApiKey(it) },
        )

        ApiKeyCard(
          title = "mdblist",
          subtitle = "Optional. Real IMDb / Rotten Tomatoes / Metacritic scores.",
          preference = preferences.mdblistApiKey,
          linkUrl = "mdblist.com/api/",
          validate = { mdblistApiClient.validateApiKey(it) },
        )

        ApiKeyCard(
          title = "OMDb",
          subtitle = "Optional. Real per-episode IMDb ratings for TV shows.",
          preference = preferences.omdbApiKey,
          linkUrl = "omdbapi.com/apikey.aspx",
          validate = { omdbApiClient.validateApiKey(it) },
        )

        ApiKeyCard(
          title = "OpenSubtitles",
          subtitle = "Optional. Auto-downloads a subtitle in your preferred language when you play a file.",
          preference = preferences.openSubtitlesApiKey,
          linkUrl = "opensubtitles.com/en/consumers",
          validate = { openSubtitlesApiClient.validateApiKey(it) },
        )
      }
    }
  }
}

@Composable
private fun ApiKeyCard(
  title: String,
  subtitle: String,
  preference: app.marlboroadvance.mpvex.preferences.preference.Preference<String>,
  linkUrl: String,
  validate: suspend (String) -> Boolean,
) {
  val savedKey by preference.collectAsState()
  val coroutineScope = rememberCoroutineScope()

  var text by remember(savedKey) { mutableStateOf(savedKey) }
  var isVisible by remember { mutableStateOf(false) }
  var validationState by remember(savedKey) {
    mutableStateOf(if (savedKey.isNotBlank()) ValidationState.VALID else ValidationState.IDLE)
  }

  // Typing away from the last-saved (and presumably validated) key resets the status
  // so a stale checkmark can't imply the new, unchecked text is also good.
  LaunchedEffect(text) {
    if (text != savedKey && validationState != ValidationState.CHECKING) {
      validationState = ValidationState.IDLE
    }
  }

  Card(
    modifier = Modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = linkUrl,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.primary,
      )

      Spacer(modifier = Modifier.height(12.dp))

      OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        modifier = Modifier.fillMaxWidth(),
        label = { Text("API key") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        visualTransformation = if (isVisible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
          Row(verticalAlignment = Alignment.CenterVertically) {
            when (validationState) {
              ValidationState.CHECKING -> CircularProgressIndicator(modifier = Modifier.size(20.dp))
              ValidationState.VALID -> Icon(
                Icons.Filled.CheckCircle,
                contentDescription = "Valid",
                tint = MaterialTheme.colorScheme.primary,
              )
              ValidationState.INVALID -> Icon(
                Icons.Filled.Error,
                contentDescription = "Invalid",
                tint = MaterialTheme.colorScheme.error,
              )
              ValidationState.IDLE -> {}
            }
            IconButton(onClick = { isVisible = !isVisible }) {
              Icon(
                imageVector = if (isVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                contentDescription = if (isVisible) "Hide key" else "Show key",
              )
            }
          }
        },
      )

      if (validationState == ValidationState.INVALID) {
        Text(
          text = "Couldn't verify this key — check it and try again.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.error,
          modifier = Modifier.padding(top = 4.dp),
        )
      }

      Spacer(modifier = Modifier.height(8.dp))

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(
          onClick = {
            coroutineScope.launch {
              validationState = ValidationState.CHECKING
              val ok = validate(text)
              validationState = if (ok) ValidationState.VALID else ValidationState.INVALID
            }
          },
          enabled = text.isNotBlank() && validationState != ValidationState.CHECKING,
        ) {
          Text("Validate")
        }
        TextButton(
          onClick = { preference.set(text) },
          enabled = text != savedKey,
        ) {
          Text("Save")
        }
      }
    }
  }
}
