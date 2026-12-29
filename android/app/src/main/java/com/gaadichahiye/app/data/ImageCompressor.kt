package com.gaadichahiye.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pure Android BitmapFactory JPEG compressor & in-memory Bitmap cache.
 * Compresses each photo to <= 320 KB raw JPEG bytes and outputs raw Base64 (no `data:` prefix).
 */
object ImageCompressor {
    private const val MAX_DIMENSION_PX = 1280
    private val QUALITY_STEPS = intArrayOf(82, 72, 62, 52, 42, 32, 24)
    private val DIMENSION_STEPS = intArrayOf(1280, 1024, 800, 640)

    private val bitmapCache = object : LruCache<String, Bitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun compressFromUri(context: Context, uri: Uri, slot: Int): Result<CompressedPhoto> = runCatching {
        val resolver = context.contentResolver
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        } ?: error("Unable to open image stream.")

        val origW = boundsOpts.outWidth
        val origH = boundsOpts.outHeight
        require(origW > 0 && origH > 0) { "Selected file is not a valid image." }

        val sampleSize = calculateInSampleSize(origW, origH, MAX_DIMENSION_PX)
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: error("Failed to decode selected image.")

        val (jpegBytes, finalW, finalH) = try {
            compressBitmapToTarget(decoded, FirebaseConfig.MAX_IMAGE_RAW_BYTES)
        } finally {
            decoded.recycle()
        }

        if (jpegBytes.size > FirebaseConfig.HARD_IMAGE_RAW_BYTES) {
            error("Photo exceeds 550 KB limit even after compression. Choose a smaller image.")
        }
        val base64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
        if (base64.length > FirebaseConfig.HARD_IMAGE_BASE64_LEN) {
            error("Encoded photo exceeds Firestore limit. Choose a smaller image.")
        }
        CompressedPhoto(
            slot = slot,
            rawBytes = jpegBytes,
            base64 = base64,
            width = finalW,
            height = finalH
        )
    }

    fun decodeBase64ToBitmap(cacheKey: String, rawBase64: String): Bitmap? {
        bitmapCache.get(cacheKey)?.let { if (!it.isRecycled) return it }
        val cleanBase64 = stripDataUrlPrefix(rawBase64)
        return runCatching {
            val bytes = Base64.decode(cleanBase64, Base64.DEFAULT)
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            bitmapCache.put(cacheKey, bitmap)
            bitmap
        }.getOrNull()
    }

    fun evict(cacheKey: String) {
        bitmapCache.remove(cacheKey)
    }

    fun clearCache() {
        bitmapCache.evictAll()
    }

    fun stripDataUrlPrefix(base64: String): String {
        val trimmed = base64.trim()
        val commaIdx = trimmed.indexOf(',')
        return if (trimmed.startsWith("data:", ignoreCase = true) && commaIdx > 0) {
            trimmed.substring(commaIdx + 1).trim()
        } else {
            trimmed
        }
    }

    private fun compressBitmapToTarget(source: Bitmap, targetBytes: Int): Triple<ByteArray, Int, Int> {
        val out = ByteArrayOutputStream()
        var bestBytes = ByteArray(0)
        var bestW = source.width
        var bestH = source.height

        for (maxDim in DIMENSION_STEPS) {
            val scaled = scaleDownIfNeeded(source, maxDim)
            try {
                for (quality in QUALITY_STEPS) {
                    out.reset()
                    scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                    val bytes = out.toByteArray()
                    bestBytes = bytes
                    bestW = scaled.width
                    bestH = scaled.height
                    if (bytes.size <= targetBytes) {
                        return Triple(bytes, bestW, bestH)
                    }
                }
            } finally {
                if (scaled !== source) scaled.recycle()
            }
        }
        return Triple(bestBytes, bestW, bestH)
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / longest.toFloat()
        val newW = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val newH = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    private fun calculateInSampleSize(width: Int, height: Int, reqMaxDim: Int): Int {
        var inSampleSize = 1
        val longest = max(width, height)
        while ((longest / inSampleSize) > (reqMaxDim * 2)) {
            inSampleSize *= 2
        }
        return inSampleSize
    }
}
