package com.autosync.autocarehub.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Base64
import androidx.core.graphics.scale
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.IOException

/**
 * Shrinks a picked photo before it is saved, so we never send multi-megabyte camera images.
 * Also turns the picture upright (phone cameras often store the rotation as EXIF data only).
 * All functions must be called off the main thread (StorageRepository uses Dispatchers.IO).
 */
object ImageCompressor {

    private const val MAX_SIDE = 1280
    private const val JPEG_QUALITY = 85
    private const val MIN_QUALITY = 40
    private const val MIN_SIDE = 160

    const val DATA_URI_PREFIX = "data:image/jpeg;base64,"

    /** JPEG for Firebase Storage: at most 1280 px on the longest side. */
    fun compress(context: Context, uri: Uri): ByteArray = toJpeg(decode(context, uri, MAX_SIDE), JPEG_QUALITY)

    /**
     * Small JPEG written into the Firestore document itself as a data URI
     * ("data:image/jpeg;base64,..."). Used when Firebase Storage is not available
     * (e.g. the free Spark plan). Quality, then size, is lowered until the encoded
     * text fits in [maxChars], which keeps the document far below Firestore's 1 MiB limit.
     */
    fun inlineDataUri(context: Context, uri: Uri, maxSide: Int, maxChars: Int): String {
        var bitmap = decode(context, uri, maxSide)
        while (true) {
            var quality = 80
            while (quality >= MIN_QUALITY) {
                val encoded = Base64.encodeToString(toJpeg(bitmap, quality), Base64.NO_WRAP)
                if (DATA_URI_PREFIX.length + encoded.length <= maxChars) return DATA_URI_PREFIX + encoded
                quality -= 10
            }
            val side = (maxOf(bitmap.width, bitmap.height) * 0.75f).toInt()
            if (side < MIN_SIDE) throw IOException("Image cannot be made small enough")
            bitmap = scaleDown(bitmap, side)
        }
    }

    /** Bytes of an inline data URI, or null if [value] is not one. */
    fun bytesOfDataUri(value: String?): ByteArray? {
        if (value == null || !value.startsWith(DATA_URI_PREFIX)) return null
        return try {
            Base64.decode(value.substring(DATA_URI_PREFIX.length), Base64.DEFAULT)
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    fun isDataUri(value: String?): Boolean = value?.startsWith("data:") == true

    private fun decode(context: Context, uri: Uri, maxSide: Int): Bitmap {
        val resolver = context.contentResolver
        // First pass reads only the size. With inJustDecodeBounds, decodeStream ALWAYS returns
        // null by design, so success is checked through outWidth/outHeight, not the return value.
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val stream = resolver.openInputStream(uri) ?: throw IOException("Cannot open image")
        stream.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("Not a supported image")

        var sampleSize = 1
        while (bounds.outWidth / sampleSize > maxSide * 2 || bounds.outHeight / sampleSize > maxSide * 2) {
            sampleSize *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: throw IOException("Cannot decode image")

        return rotateUpright(scaleDown(decoded, maxSide), exifRotation(context, uri))
    }

    private fun scaleDown(bitmap: Bitmap, maxSide: Int): Bitmap {
        val scale = minOf(1f, maxSide.toFloat() / maxOf(bitmap.width, bitmap.height))
        if (scale >= 1f) return bitmap
        val width = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val height = (bitmap.height * scale).toInt().coerceAtLeast(1)
        return bitmap.scale(width, height)
    }

    private fun exifRotation(context: Context, uri: Uri): Int = try {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            when (ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        } ?: 0
    } catch (_: Exception) {
        0 // no EXIF data (e.g. PNG or screenshots): keep as is
    }

    private fun rotateUpright(bitmap: Bitmap, degrees: Int): Bitmap {
        if (degrees == 0) return bitmap
        val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun toJpeg(bitmap: Bitmap, quality: Int): ByteArray = ByteArrayOutputStream().use { out ->
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        out.toByteArray()
    }
}
