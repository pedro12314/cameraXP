package com.example.ui.camera

// =============================================================================
//  GESTIONE IMMAGINI BASE64 SU FIRESTORE:
//   - Compressione adattiva JPEG (max 800px, qualità 65-70%, payload < 350 KB)
//   - Cache volatile solo in RAM (LruCache) per foto normali e avatar
//   - Zero cache e pulizia byte immediata per foto "1 visual"
// =============================================================================

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import coil.annotation.ExperimentalCoilApi
import coil.imageLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max

object SecureImageLoader {
    const val CHAT_PHOTO_MAX_SIDE_PX = 800
    const val AVATAR_MAX_SIDE_PX = 320
    const val DEFAULT_JPEG_QUALITY = 68
    const val MAX_BASE64_CHARS = 340_000
    const val MAX_AVATAR_BASE64_CHARS = 120_000

    private const val MAX_BITMAP_CACHE_KB = 20 * 1024 // 20 MB in-RAM cache

    private val bitmapCache = object : LruCache<String, Bitmap>(MAX_BITMAP_CACHE_KB) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            (value.allocationByteCount / 1024).coerceAtLeast(1)
    }

    suspend fun loadCachedBitmap(cacheKey: String, imageBase64: String): ImageBitmap? {
        if (imageBase64.isBlank()) return null
        val key = "${cacheKey}_${imageBase64.hashCode()}"
        bitmapCache.get(key)?.let { cached ->
            if (!cached.isRecycled) return cached.asImageBitmap()
        }
        val decoded = withContext(Dispatchers.Default) {
            decodeBase64ToBitmap(imageBase64, maxSidePx = CHAT_PHOTO_MAX_SIDE_PX)
        } ?: return null
        bitmapCache.put(key, decoded)
        return decoded.asImageBitmap()
    }

    /** Decodifica una foto "1 visual" direttamente in RAM senza salvarla in alcuna cache. */
    fun decodeViewOnceBitmap(imageBase64: String): Bitmap? {
        if (imageBase64.isBlank()) return null
        return decodeBase64ToBitmap(imageBase64, maxSidePx = CHAT_PHOTO_MAX_SIDE_PX)
    }

    private fun decodeBase64ToBitmap(imageBase64: String, maxSidePx: Int): Bitmap? {
        val bytes = runCatching { Base64.decode(imageBase64, Base64.DEFAULT) }.getOrNull() ?: return null
        if (bytes.isEmpty()) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sample = 1
            while (bounds.outWidth / sample > maxSidePx || bounds.outHeight / sample > maxSidePx) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        } catch (_: Throwable) {
            null
        } finally {
            bytes.fill(0)
        }
    }

    fun compressUriToBase64(
        context: Context,
        uri: Uri,
        maxSidePx: Int = CHAT_PHOTO_MAX_SIDE_PX,
        maxBase64Chars: Int = MAX_BASE64_CHARS
    ): String? {
        return try {
            val resolver = context.applicationContext.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sample = 1
            while (bounds.outWidth / sample > maxSidePx * 2 || bounds.outHeight / sample > maxSidePx * 2) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val raw = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
                ?: return null

            val orientation = runCatching {
                resolver.openInputStream(uri)?.use { stream ->
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                }
            }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

            val oriented = applyExifOrientation(raw, orientation)
            if (oriented !== raw) raw.recycle()

            compressBitmapBounded(oriented, maxSidePx, maxBase64Chars, recycleSource = true)
        } catch (_: Throwable) {
            null
        }
    }

    fun compressFileToBase64(
        file: File?,
        maxSidePx: Int = AVATAR_MAX_SIDE_PX,
        maxBase64Chars: Int = MAX_AVATAR_BASE64_CHARS
    ): String? {
        if (file == null || !file.exists() || !file.isFile) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sample = 1
            while (bounds.outWidth / sample > maxSidePx * 2 || bounds.outHeight / sample > maxSidePx * 2) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val raw = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
            val orientation = runCatching {
                ExifInterface(file.absolutePath).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

            val oriented = applyExifOrientation(raw, orientation)
            if (oriented !== raw) raw.recycle()

            compressBitmapBounded(oriented, maxSidePx, maxBase64Chars, recycleSource = true)
        } catch (_: Throwable) {
            null
        }
    }

    private fun compressBitmapBounded(
        source: Bitmap,
        initialMaxSidePx: Int,
        maxBase64Chars: Int,
        recycleSource: Boolean
    ): String? {
        var current = scaleToMaxSide(source, initialMaxSidePx)
        if (recycleSource && current !== source) source.recycle()

        return try {
            val qualities = intArrayOf(DEFAULT_JPEG_QUALITY, 60, 52, 42)
            for (pass in 0 until 4) {
                for (q in qualities) {
                    val b64 = encodeJpegBase64(current, q)
                    if (b64.length <= maxBase64Chars) {
                        return b64
                    }
                }
                val nextSide = (max(current.width, current.height) * 0.72f).toInt().coerceAtLeast(160)
                if (nextSide >= max(current.width, current.height)) break
                val smaller = scaleToMaxSide(current, nextSide)
                if (smaller !== current) current.recycle()
                current = smaller
            }
            val fallback = encodeJpegBase64(current, 35)
            fallback.takeIf { it.length <= maxBase64Chars }
        } finally {
            if (!current.isRecycled) current.recycle()
        }
    }

    private fun scaleToMaxSide(src: Bitmap, maxSidePx: Int): Bitmap {
        val maxSide = max(src.width, src.height)
        if (maxSide <= maxSidePx) return src
        val ratio = maxSidePx.toFloat() / maxSide.toFloat()
        val w = (src.width * ratio).toInt().coerceAtLeast(1)
        val h = (src.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, w, h, true)
    }

    private fun encodeJpegBase64(bitmap: Bitmap, quality: Int): String {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        val bytes = out.toByteArray()
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    private fun applyExifOrientation(src: Bitmap, orientation: Int): Bitmap {
        val m = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                m.postRotate(90f)
                m.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                m.postRotate(270f)
                m.postScale(-1f, 1f)
            }
            else -> return src
        }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
    }

    @OptIn(ExperimentalCoilApi::class)
    suspend fun clearAll(context: Context) {
        bitmapCache.evictAll()
        withContext(Dispatchers.IO) {
            val appCtx = context.applicationContext
            runCatching { appCtx.imageLoader.memoryCache?.clear() }
            runCatching { appCtx.imageLoader.diskCache?.clear() }
        }
    }
}
