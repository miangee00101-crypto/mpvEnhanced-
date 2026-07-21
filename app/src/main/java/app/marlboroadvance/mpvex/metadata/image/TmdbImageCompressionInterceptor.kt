package app.marlboroadvance.mpvex.metadata.image

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import java.io.ByteArrayOutputStream

/**
 * Network-level OkHttp interceptor used by the app's Coil [coil.ImageLoader].
 *
 * TMDB backdrops (w1280) and episode/movie stills (w300) are the two image
 * types most responsible for cache bloat — a show with a few seasons can
 * easily pull in 150-300KB per backdrop/still. This re-decodes those
 * responses, caps their resolution to what TMDB already targets for that
 * size class, and re-encodes as JPEG at a quality that's visually
 * indistinguishable at normal viewing sizes but meaningfully smaller on
 * disk. Whatever bytes this returns are what Coil's disk cache persists,
 * so the compression happens once per image, on first fetch.
 *
 * Posters, profile photos, and logos are left untouched: they're already
 * small (w500/w185) and posters in particular are shown at large sizes on
 * the detail hero, where extra recompression isn't worth the risk of
 * visible artifacting for the space it'd save.
 */
class TmdbImageCompressionInterceptor : Interceptor {

  companion object {
    private const val TAG = "ImageCompression"

    // Matches TmdbApiClient.BACKDROP_SIZE / STILL_SIZE path segments.
    private const val BACKDROP_SEGMENT = "/w1280/"
    private const val STILL_SEGMENT = "/w300/"

    private const val BACKDROP_MAX_WIDTH = 1280
    private const val STILL_MAX_WIDTH = 300
    private const val JPEG_QUALITY = 82
  }

  override fun intercept(chain: Interceptor.Chain): Response {
    val request = chain.request()
    val response = chain.proceed(request)

    val url = request.url.toString()
    val maxWidth = when {
      url.contains(BACKDROP_SEGMENT) -> BACKDROP_MAX_WIDTH
      url.contains(STILL_SEGMENT) -> STILL_MAX_WIDTH
      else -> null
    } ?: return response

    if (!response.isSuccessful) return response
    val body = response.body ?: return response

    val originalType = body.contentType()
    val originalBytes = try {
      body.bytes()
    } catch (e: Exception) {
      Log.w(TAG, "Failed reading image bytes for $url", e)
      return response
    }

    val recompressed = runCatching { recompress(originalBytes, maxWidth) }
      .onFailure { Log.w(TAG, "Recompression failed for $url, using original bytes", it) }
      .getOrNull()

    val finalBytes = recompressed ?: originalBytes
    val finalType = if (recompressed != null) "image/jpeg".toMediaType() else originalType

    return response.newBuilder()
      .body(finalBytes.toResponseBody(finalType))
      .build()
  }

  /** Returns null (caller falls back to the original bytes) if decoding fails. */
  private fun recompress(original: ByteArray, maxWidth: Int): ByteArray? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(original, 0, original.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    // Downsample during decode (cheap, avoids allocating a huge bitmap just
    // to immediately scale it down) before doing the precise scale below.
    var inSampleSize = 1
    while (bounds.outWidth / (inSampleSize * 2) >= maxWidth) {
      inSampleSize *= 2
    }

    val decoded = BitmapFactory.decodeByteArray(
      original,
      0,
      original.size,
      BitmapFactory.Options().apply { this.inSampleSize = inSampleSize },
    ) ?: return null

    val finalBitmap = if (decoded.width > maxWidth) {
      val scale = maxWidth.toFloat() / decoded.width
      val targetHeight = (decoded.height * scale).toInt().coerceAtLeast(1)
      Bitmap.createScaledBitmap(decoded, maxWidth, targetHeight, true).also {
        if (it !== decoded) decoded.recycle()
      }
    } else {
      decoded
    }

    return ByteArrayOutputStream().use { stream ->
      finalBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, stream)
      finalBitmap.recycle()
      stream.toByteArray()
    }
  }
}
