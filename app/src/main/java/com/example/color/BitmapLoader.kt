package com.example.color

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import androidx.core.graphics.scale
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

data class LoadedPhotoBuffers(
    val workingBitmap: Bitmap,
    val previewSourceBitmap: Bitmap
)

object BitmapLoader {

    private const val MAX_WORKING_EDGE_PX = 1800
    private const val MAX_PREVIEW_EDGE_PX = 760

    fun createCameraCaptureUri(context: Context): Uri {
        val capturesDir = File(context.cacheDir, "captures").apply { mkdirs() }
        // Clean stale temporary captures to keep cache lean
        capturesDir.listFiles()?.forEach { old ->
            if (System.currentTimeMillis() - old.lastModified() > 3600_000L) {
                old.delete()
            }
        }
        val imageFile = File(capturesDir, "filament_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            imageFile
        )
    }

    suspend fun loadPhotoBuffers(context: Context, uri: Uri): LoadedPhotoBuffers? =
        withContext(Dispatchers.IO) {
            val working = decodeScaledBitmap(context, uri, MAX_WORKING_EDGE_PX)
                ?: return@withContext null
            val preview = downscaleIfNeeded(working, MAX_PREVIEW_EDGE_PX)
            LoadedPhotoBuffers(
                workingBitmap = working,
                previewSourceBitmap = preview
            )
        }

    private fun decodeScaledBitmap(context: Context, uri: Uri, maxEdge: Int): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = false
                    val longest = max(info.size.width, info.size.height)
                    if (longest > maxEdge) {
                        val scale = maxEdge.toFloat() / longest.toFloat()
                        val targetW = max(1, (info.size.width * scale).roundToInt())
                        val targetH = max(1, (info.size.height * scale).roundToInt())
                        decoder.setTargetSize(targetW, targetH)
                    }
                }.ensureArgb8888()
            } else {
                decodeLegacyBitmap(context, uri, maxEdge)
            }
        } catch (_: Exception) {
            decodeLegacyBitmap(context, uri, maxEdge)
        }
    }

    private fun decodeLegacyBitmap(context: Context, uri: Uri, maxEdge: Int): Bitmap? {
        return try {
            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            }
            if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) return null

            var sampleSize = 1
            var longest = max(boundsOptions.outWidth, boundsOptions.outHeight)
            while (longest / 2 >= maxEdge) {
                sampleSize *= 2
                longest /= 2
            }

            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: return null

            val rotated = applyExifOrientation(context, uri, raw)
            downscaleIfNeeded(rotated, maxEdge).ensureArgb8888()
        } catch (_: Exception) {
            null
        }
    }

    private fun applyExifOrientation(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
        val orientation = try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }

        return try {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } catch (_: Exception) {
            bitmap
        }
    }

    private fun downscaleIfNeeded(source: Bitmap, maxEdge: Int): Bitmap {
        val longest = max(source.width, source.height)
        if (longest <= maxEdge) return source
        val scale = maxEdge.toFloat() / longest.toFloat()
        val targetW = max(1, (source.width * scale).roundToInt())
        val targetH = max(1, (source.height * scale).roundToInt())
        return source.scale(targetW, targetH)
    }

    private fun Bitmap.ensureArgb8888(): Bitmap {
        return if (config == Bitmap.Config.ARGB_8888) {
            this
        } else {
            copy(Bitmap.Config.ARGB_8888, false)
        }
    }
}
