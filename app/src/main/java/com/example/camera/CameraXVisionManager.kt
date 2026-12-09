package com.example.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.net.Uri
import androidx.camera.core.ImageProxy
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

data class CameraFrameTelemetry(
    val width: Int = 0,
    val height: Int = 0,
    val averageLuma: Int = 0,
    val frameCount: Long = 0L
) {
    val resolutionLabel: String
        get() = if (width > 0 && height > 0) "${width}x${height}" else "Initializing"
}

data class CapturedCameraFrame(
    val uri: Uri,
    val fileName: String,
    val width: Int,
    val height: Int
)

object CameraXVisionManager {
    private const val MAX_VISION_EDGE_PX = 1024
    private const val JPEG_QUALITY = 86

    /**
     * Converts a CameraX [ImageProxy] into a properly oriented, scaled [Bitmap]
     * suitable for Gemini Vision (< 20MB payload) and local Ollama Vision models,
     * persisting it as a JPEG inside the app's FileProvider cache directory.
     */
    fun processAndSaveCapturedFrame(
        context: Context,
        imageProxy: ImageProxy,
        isFrontCamera: Boolean
    ): Result<CapturedCameraFrame> {
        return try {
            val rawBitmap = imageProxy.toBitmap()
            val rotated = orientBitmap(
                source = rawBitmap,
                rotationDegrees = imageProxy.imageInfo.rotationDegrees,
                mirrorHorizontal = isFrontCamera
            )
            if (rotated !== rawBitmap) {
                rawBitmap.recycle()
            }

            val scaled = scaleBitmapIfNeeded(rotated, MAX_VISION_EDGE_PX)
            if (scaled !== rotated) {
                rotated.recycle()
            }

            val dir = File(context.cacheDir, "captures").apply {
                if (!exists()) mkdirs()
            }
            val fileName = "camerax_${System.currentTimeMillis()}.jpg"
            val outputFile = File(dir, fileName)
            FileOutputStream(outputFile).use { stream ->
                scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, stream)
                stream.flush()
            }

            val width = scaled.width
            val height = scaled.height
            scaled.recycle()

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outputFile
            )
            Result.success(
                CapturedCameraFrame(
                    uri = uri,
                    fileName = fileName,
                    width = width,
                    height = height
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            imageProxy.close()
        }
    }

    /**
     * Computes live luminance telemetry from a CameraX [ImageAnalysis] frame
     * and guarantees the [ImageProxy] is always closed.
     */
    fun extractTelemetry(
        imageProxy: ImageProxy,
        previousCount: Long
    ): CameraFrameTelemetry {
        return try {
            val plane = imageProxy.planes.firstOrNull()
            var avgLuma = 0
            if (plane != null) {
                val buffer = plane.buffer
                buffer.rewind()
                val total = buffer.remaining()
                if (total > 0) {
                    val step = (total / 256).coerceAtLeast(1)
                    var sum = 0L
                    var samples = 0
                    var index = 0
                    while (index < total) {
                        sum += (buffer.get(index).toInt() and 0xFF)
                        samples++
                        index += step
                    }
                    if (samples > 0) {
                        avgLuma = (sum / samples).toInt()
                    }
                }
            }
            CameraFrameTelemetry(
                width = imageProxy.width,
                height = imageProxy.height,
                averageLuma = avgLuma,
                frameCount = previousCount + 1L
            )
        } finally {
            imageProxy.close()
        }
    }

    internal fun computeScaledDimensions(
        width: Int,
        height: Int,
        maxEdge: Int = MAX_VISION_EDGE_PX
    ): Pair<Int, Int> {
        val safeW = width.coerceAtLeast(1)
        val safeH = height.coerceAtLeast(1)
        val ratio = minOf(
            maxEdge.toFloat() / safeW,
            maxEdge.toFloat() / safeH,
            1f
        )
        return if (ratio < 1f) {
            (safeW * ratio).roundToInt().coerceAtLeast(1) to
                (safeH * ratio).roundToInt().coerceAtLeast(1)
        } else {
            safeW to safeH
        }
    }

    private fun orientBitmap(
        source: Bitmap,
        rotationDegrees: Int,
        mirrorHorizontal: Boolean
    ): Bitmap {
        if (rotationDegrees == 0 && !mirrorHorizontal) return source
        val matrix = Matrix().apply {
            if (rotationDegrees != 0) {
                postRotate(rotationDegrees.toFloat())
            }
            if (mirrorHorizontal) {
                postScale(-1f, 1f)
            }
        }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    private fun scaleBitmapIfNeeded(source: Bitmap, maxEdge: Int): Bitmap {
        val (targetW, targetH) = computeScaledDimensions(source.width, source.height, maxEdge)
        if (targetW == source.width && targetH == source.height) return source
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }
}
