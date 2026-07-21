package app.marlboroadvance.mpvex.domain.thumbnail

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import `is`.xyz.mpv.FastThumbnails
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import kotlin.math.min

/**
 * Generates and caches a YouTube-style filmstrip — a fixed set of evenly
 * spaced low-res frames spanning the current file's duration — for the
 * seekbar scrub preview (chunk 15).
 *
 * One instance lives for the app's lifetime (registered as a Koin single,
 * same as [ThumbnailRepository]), but its in-memory state is scoped to
 * whatever file is currently loaded in the player: [load] cancels any
 * in-flight generation for the previous file and starts fresh. Frames are
 * also written to a small disk cache so re-watching (or re-scrubbing) the
 * same file doesn't regenerate them from scratch.
 *
 * Deliberately separate from [ThumbnailRepository]: that one generates a
 * single library-grid thumbnail per video and is keyed/cached completely
 * differently (one bitmap vs many, addressed by frame index, at a larger
 * dimension meant for a sharp grid tile rather than a fast scrub strip).
 */
class FilmstripRepository(
  private val context: Context,
) {
  companion object {
    /** Upper bound on how many frames we'll ever generate for one file. */
    private const val MAX_FRAME_COUNT = 100

    /** Never generate frames closer together than this, for short clips. */
    private const val MIN_FRAME_SPACING_SEC = 2.0

    /** Passed as FastThumbnails' target dimension — kept small since this is a scrub preview, not a detail image. */
    private const val FRAME_DIMENSION_PX = 160

    private const val JPEG_QUALITY = 80
  }

  data class FilmstripState(
    val cacheKey: String? = null,
    val frameCount: Int = 0,
    val durationSec: Double = 0.0,
    val frames: Map<Int, Bitmap> = emptyMap(),
  )

  private val _state = MutableStateFlow(FilmstripState())
  val state: StateFlow<FilmstripState> = _state.asStateFlow()

  private val diskDir: File = File(context.cacheDir, "filmstrips").apply { mkdirs() }
  private var generationJob: Job? = null

  /**
   * Starts filmstrip generation for a newly loaded file. Safe to call on
   * every file-loaded event — a no-op if this exact file/duration is
   * already loaded or loading.
   */
  fun load(path: String, durationSec: Double, scope: CoroutineScope) {
    if (path.isBlank() || durationSec <= 0.0) {
      clear()
      return
    }

    val frameCount = frameCountFor(durationSec)
    val cacheKey = cacheKey(path, durationSec, frameCount)
    if (cacheKey == _state.value.cacheKey) return

    generationJob?.cancel()
    _state.value = FilmstripState(cacheKey = cacheKey, frameCount = frameCount, durationSec = durationSec)

    generationJob = scope.launch(Dispatchers.IO) {
      for (index in 0 until frameCount) {
        if (!isActive) return@launch

        val positionSec = if (frameCount > 1) {
          (index.toDouble() / (frameCount - 1)) * durationSec
        } else {
          0.0
        }

        val bitmap = loadFrameFromDisk(cacheKey, index)
          ?: generateFrame(path, positionSec)?.also { writeFrameToDisk(cacheKey, index, it) }

        if (bitmap != null && isActive && _state.value.cacheKey == cacheKey) {
          _state.value = _state.value.copy(frames = _state.value.frames + (index to bitmap))
        }
      }
    }
  }

  /**
   * The best available frame for a scrub position. Falls back to the
   * nearest earlier generated frame so the preview never blanks out again
   * once scrubbing has passed a point that was already ready; returns null
   * only if nothing has generated yet at or before this position.
   */
  fun frameForPosition(positionSec: Double): Bitmap? {
    val snapshot = _state.value
    if (snapshot.frameCount == 0 || snapshot.durationSec <= 0.0) return null

    val index = frameIndexForPosition(positionSec, snapshot.durationSec, snapshot.frameCount)
    for (i in index downTo 0) {
      snapshot.frames[i]?.let { return it }
    }
    return null
  }

  /** Called when the player screen is torn down — releases in-memory frames for the last file. */
  fun clear() {
    generationJob?.cancel()
    generationJob = null
    _state.value.frames.values.forEach { if (!it.isRecycled) it.recycle() }
    _state.value = FilmstripState()
  }

  /** Used by Settings > Clear Cache. */
  fun clearDiskCache() {
    runCatching { diskDir.listFiles()?.forEach { it.delete() } }
  }

  fun getDiskCacheSizeBytes(): Long =
    runCatching { diskDir.listFiles()?.sumOf { it.length() } ?: 0L }.getOrDefault(0L)

  private fun frameCountFor(durationSec: Double): Int {
    val maxBySpacing = (durationSec / MIN_FRAME_SPACING_SEC).toInt()
    return min(MAX_FRAME_COUNT, maxBySpacing).coerceAtLeast(2)
  }

  private fun frameIndexForPosition(positionSec: Double, durationSec: Double, frameCount: Int): Int {
    val fraction = (positionSec / durationSec).coerceIn(0.0, 1.0)
    return (fraction * (frameCount - 1)).toInt().coerceIn(0, frameCount - 1)
  }

  private fun generateFrame(path: String, positionSec: Double): Bitmap? =
    runCatching {
      FastThumbnails.generateAsync(path, positionSec, FRAME_DIMENSION_PX, useHwDec = false)
    }.getOrNull()

  private fun cacheKey(path: String, durationSec: Double, frameCount: Int): String {
    val md = MessageDigest.getInstance("MD5")
    md.update("$path|$durationSec|$frameCount".toByteArray())
    return md.digest().joinToString("") { b -> "%02x".format(b) }
  }

  private fun frameFile(cacheKey: String, index: Int): File = File(diskDir, "$cacheKey-$index.jpg")

  private fun loadFrameFromDisk(cacheKey: String, index: Int): Bitmap? {
    val file = frameFile(cacheKey, index)
    if (!file.exists()) return null
    return runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
  }

  private fun writeFrameToDisk(cacheKey: String, index: Int, bitmap: Bitmap) {
    runCatching {
      FileOutputStream(frameFile(cacheKey, index)).use { out ->
        bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
      }
    }
  }
}
