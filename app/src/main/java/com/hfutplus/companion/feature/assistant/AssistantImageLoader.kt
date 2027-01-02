package com.hfutplus.companion.feature.assistant

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import com.hfutplus.companion.core.model.AssistantImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/**
 * 只读取用户从系统 Photo Picker 明确选择的图片，不申请相册权限。
 * 在发送前按 EXIF 方向纠正、把最长边压到 1600px 并转为 JPEG，避免把原图和隐私元数据直接传给模型。
 */
internal object AssistantImageLoader {
    private const val MAX_DIMENSION = 1600
    private const val MAX_BYTES = 2 * 1024 * 1024
    private val JPEG_QUALITIES = intArrayOf(85, 75, 65)

    suspend fun loadJpeg(context: Context, uri: Uri): Result<AssistantImage> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { 
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                    throw IllegalArgumentException("图片无法解码")
                }
                val orientation = runCatching {
                    resolver.openInputStream(uri)?.use {
                        ExifInterface(it).getAttributeInt(
                            ExifInterface.TAG_ORIENTATION,
                            ExifInterface.ORIENTATION_NORMAL,
                        )
                    } ?: ExifInterface.ORIENTATION_NORMAL
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
                val decodeOptions = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, MAX_DIMENSION)
                }
                var bitmap = resolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, decodeOptions)
                } ?: throw IllegalArgumentException("图片无法解码")
                bitmap = applyOrientation(bitmap, orientation)
                val longest = maxOf(bitmap.width, bitmap.height)
                if (longest > MAX_DIMENSION) {
                    val scale = MAX_DIMENSION.toFloat() / longest
                    val scaled = Bitmap.createScaledBitmap(
                        bitmap,
                        (bitmap.width * scale).toInt().coerceAtLeast(1),
                        (bitmap.height * scale).toInt().coerceAtLeast(1),
                        true,
                    )
                    if (scaled != bitmap) bitmap.recycle()
                    bitmap = scaled
                }
                var compressed: ByteArray? = null
                for (quality in JPEG_QUALITIES) {
                    ByteArrayOutputStream().use { out ->
                        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
                        compressed = out.toByteArray()
                    }
                    if ((compressed?.size ?: Int.MAX_VALUE) <= MAX_BYTES) break
                }
                val result = compressed ?: throw IllegalArgumentException("图片压缩失败")
                if (result.size > MAX_BYTES) {
                    throw IllegalArgumentException("图片过大，压缩后仍无法上传")
                }
                bitmap.recycle()
                AssistantImage(bytes = result, mimeType = "image/jpeg")
            }
        }

    internal fun sampleSize(width: Int, height: Int, maxDimension: Int): Int {
        var sample = 1
        while (maxOf(width, height) / sample > maxDimension) sample *= 2
        return sample
    }

    private fun applyOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        val transformed = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (transformed != bitmap) bitmap.recycle()
        return transformed
    }
}
