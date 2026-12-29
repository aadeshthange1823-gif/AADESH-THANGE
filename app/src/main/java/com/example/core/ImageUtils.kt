package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Base64
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

object ImageUtils {

    private const val MAX_AI_EDGE = 1024
    private const val MAX_THUMB_EDGE = 380
    private const val MAX_BASE64_LEN = 115_000

    fun createCameraCaptureUri(context: Context): Pair<Uri, File> {
        val captureDir = File(context.cacheDir, "vehicle_captures").apply { mkdirs() }
        val file = File(captureDir, "capture_${UUID.randomUUID()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return uri to file
    }

    fun persistUriToAppStorage(context: Context, sourceUri: Uri): File? {
        return try {
            val bitmap = decodeScaledBitmap(context, sourceUri, MAX_AI_EDGE) ?: return null
            val targetDir = File(context.filesDir, "enquiry_photos").apply { mkdirs() }
            val outFile = File(targetDir, "photo_${UUID.randomUUID()}.jpg")
            FileOutputStream(outFile).use { stream ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 82, stream)
            }
            outFile
        } catch (_: Exception) {
            null
        }
    }

    fun decodeScaledBitmap(context: Context, uri: Uri, maxEdge: Int = MAX_AI_EDGE): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, bounds)
            }
            val origW = bounds.outWidth
            val origH = bounds.outHeight
            if (origW <= 0 || origH <= 0) return null

            var sampleSize = 1
            while (max(origW, origH) / sampleSize > maxEdge * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val raw = context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, decodeOpts)
            } ?: return null

            scaleDown(raw, maxEdge)
        } catch (_: Exception) {
            null
        }
    }

    fun decodeFileBitmap(path: String, maxEdge: Int = MAX_AI_EDGE): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sampleSize = 1
            while (max(bounds.outWidth, bounds.outHeight) / sampleSize > maxEdge * 2) {
                sampleSize *= 2
            }

            val raw = BitmapFactory.decodeFile(
                path,
                BitmapFactory.Options().apply { inSampleSize = sampleSize }
            ) ?: return null
            scaleDown(raw, maxEdge)
        } catch (_: Exception) {
            null
        }
    }

    fun encodeThumbnailBase64(bitmap: Bitmap): String? {
        return try {
            val thumb = scaleDown(bitmap, MAX_THUMB_EDGE)
            var quality = 62
            var encoded: String
            do {
                val out = ByteArrayOutputStream()
                thumb.compress(Bitmap.CompressFormat.JPEG, quality, out)
                encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                quality -= 10
            } while (encoded.length > MAX_BASE64_LEN && quality >= 22)

            if (encoded.length <= MAX_BASE64_LEN) encoded else null
        } catch (_: Exception) {
            null
        }
    }

    fun decodeBase64Bitmap(base64: String?): Bitmap? {
        if (base64.isNullOrBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    private fun scaleDown(source: Bitmap, maxEdge: Int): Bitmap {
        val largest = max(source.width, source.height)
        if (largest <= maxEdge) return source
        val ratio = maxEdge.toFloat() / largest.toFloat()
        val newW = (source.width * ratio).roundToInt().coerceAtLeast(1)
        val newH = (source.height * ratio).roundToInt().coerceAtLeast(1)
        val matrix = Matrix().apply { postScale(newW.toFloat() / source.width, newH.toFloat() / source.height) }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }
}
