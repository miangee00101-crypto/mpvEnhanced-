package app.marlboroadvance.mpvex.metadata.scan

import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Local video/audio properties, already corrected for rotation. Everything
 * here is read straight off the file — never guessed from the filename —
 * so the detail screens can show real resolution/codec/channel info (chunk
 * 14) instead of just re-displaying whatever tags happened to be in the
 * torrent-style filename.
 */
data class VideoQuality(
  val width: Int?,
  val height: Int?,
  val label: String?,
  /** Full duration of the file, used both for display and as a fallback
   *  signal (chunk 14) to disambiguate a year-less movie match against
   *  TMDB when the title search alone returns more than one candidate. */
  val durationMinutes: Int?,
  /** Friendly video codec name, e.g. "H.264", "H.265", "AV1", "VP9". */
  val videoCodec: String?,
  /** Friendly audio codec name, e.g. "AAC", "AC3", "E-AC3", "DTS", "Opus". */
  val audioCodec: String?,
  /** Friendly channel layout, e.g. "Mono", "Stereo", "5.1", "7.1". */
  val audioChannelLayout: String?,
)

/**
 * Reads width/height/duration off the local file with [MediaMetadataRetriever]
 * and video/audio codec + channel count with [MediaExtractor] — no
 * dependency on the app's existing video_metadata_cache table, since
 * chunk 4 doesn't have visibility into that repository's query surface.
 * Deliberately standalone; swap in the cached repository later if wanted.
 */
object VideoQualityProber {
  private const val TAG = "VideoQualityProber"

  suspend fun probe(path: String): VideoQuality =
    withContext(Dispatchers.IO) {
      val retriever = MediaMetadataRetriever()
      var width: Int? = null
      var height: Int? = null
      var durationMinutes: Int? = null
      try {
        retriever.setDataSource(path)
        val rawWidth = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
        val rawHeight = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
        val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()

        // A 90/270 rotation means the stored dimensions are sideways relative
        // to how the video actually displays — swap so height reflects the
        // real vertical resolution (what "1080p" etc. is judged by).
        val (w, h) =
          if (rotation == 90 || rotation == 270) {
            rawHeight to rawWidth
          } else {
            rawWidth to rawHeight
          }
        width = w
        height = h
        durationMinutes = durationMs?.let { (it / 60_000L).toInt() }?.takeIf { it > 0 }
      } catch (e: Exception) {
        Log.w(TAG, "Failed to probe video metadata for $path", e)
      } finally {
        runCatching { retriever.release() }
      }

      val tracks = probeTracks(path)

      VideoQuality(
        width = width,
        height = height,
        label = labelFor(height),
        durationMinutes = durationMinutes,
        videoCodec = tracks?.videoMime?.let { videoCodecLabel(it) },
        audioCodec = tracks?.audioMime?.let { audioCodecLabel(it) },
        audioChannelLayout = tracks?.audioChannels?.let { channelLayoutLabel(it) },
      )
    }

  private data class TrackInfo(
    val videoMime: String?,
    val audioMime: String?,
    val audioChannels: Int?,
  )

  /**
   * Track-level probe for real codec/channel info — [MediaMetadataRetriever]
   * only exposes a container-level mimetype, not per-track codecs, so this
   * needs [MediaExtractor] instead. Picks the first video and first audio
   * track it finds, which is right for the vast majority of local rips
   * (multi-audio-track files just report the first/default track).
   */
  private fun probeTracks(path: String): TrackInfo? {
    val extractor = MediaExtractor()
    return try {
      extractor.setDataSource(path)
      var videoMime: String? = null
      var audioMime: String? = null
      var audioChannels: Int? = null
      for (i in 0 until extractor.trackCount) {
        val format = try {
          extractor.getTrackFormat(i)
        } catch (e: Exception) {
          continue
        }
        val mime = runCatching { format.getString(MediaFormat.KEY_MIME) }.getOrNull() ?: continue
        when {
          mime.startsWith("video/") && videoMime == null -> videoMime = mime
          mime.startsWith("audio/") && audioMime == null -> {
            audioMime = mime
            audioChannels = runCatching {
              if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else null
            }.getOrNull()
          }
        }
      }
      TrackInfo(videoMime, audioMime, audioChannels)
    } catch (e: Exception) {
      Log.w(TAG, "Failed to probe tracks for $path", e)
      null
    } finally {
      runCatching { extractor.release() }
    }
  }

  private fun labelFor(height: Int?): String? =
    when {
      height == null -> null
      height >= 2100 -> "2160p"
      height >= 1400 -> "1440p"
      height >= 1000 -> "1080p"
      height >= 700 -> "720p"
      height >= 500 -> "480p"
      else -> "SD"
    }

  private fun videoCodecLabel(mime: String): String =
    when (mime.lowercase(Locale.ROOT)) {
      "video/avc" -> "H.264"
      "video/hevc" -> "H.265"
      "video/x-vnd.on2.vp8" -> "VP8"
      "video/x-vnd.on2.vp9" -> "VP9"
      "video/av01" -> "AV1"
      "video/mp4v-es" -> "MPEG-4"
      "video/3gpp" -> "H.263"
      "video/mpeg2" -> "MPEG-2"
      else -> mime.substringAfter('/').uppercase(Locale.ROOT)
    }

  private fun audioCodecLabel(mime: String): String =
    when (mime.lowercase(Locale.ROOT)) {
      "audio/mp4a-latm" -> "AAC"
      "audio/ac3" -> "AC3"
      "audio/eac3" -> "E-AC3"
      "audio/ac4" -> "AC4"
      "audio/vnd.dts" -> "DTS"
      "audio/vnd.dts.hd" -> "DTS-HD"
      "audio/opus" -> "Opus"
      "audio/vorbis" -> "Vorbis"
      "audio/flac" -> "FLAC"
      "audio/mpeg" -> "MP3"
      "audio/raw" -> "PCM"
      else -> mime.substringAfter('/').uppercase(Locale.ROOT)
    }

  private fun channelLayoutLabel(channels: Int): String =
    when (channels) {
      1 -> "Mono"
      2 -> "Stereo"
      6 -> "5.1"
      7 -> "6.1"
      8 -> "7.1"
      else -> "${channels}ch"
    }
}
