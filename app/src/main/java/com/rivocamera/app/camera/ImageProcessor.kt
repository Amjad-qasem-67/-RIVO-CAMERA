package com.rivocamera.app.camera

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.rivocamera.app.data.FilterPreset
import com.rivocamera.app.data.ImageEditParams
import com.rivocamera.app.data.SaveLocationOption
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object ImageProcessor {

    /**
     * Applies digital zoom crop beyond hardware maxZoom, upscales with bicubic filtering,
     * applies unsharp-mask edge sharpening and mild luma noise reduction.
     */
    fun processDigitalZoom(
        source: Bitmap,
        extraDigitalFactor: Float
    ): Bitmap {
        if (extraDigitalFactor <= 1.02f) return source

        val cropScale = (1f / extraDigitalFactor).coerceIn(0.05f, 1f)
        val cropW = (source.width * cropScale).roundToInt().coerceAtLeast(64)
        val cropH = (source.height * cropScale).roundToInt().coerceAtLeast(64)
        val left = ((source.width - cropW) / 2).coerceAtLeast(0)
        val top = ((source.height - cropH) / 2).coerceAtLeast(0)

        val cropped = Bitmap.createBitmap(source, left, top, cropW, cropH)
        // Upscale to crisp target resolution (cap at source size or 2560px to keep fast & sharp)
        val targetW = min(source.width, 2560)
        val targetH = min(source.height, (targetW.toFloat() * cropH / cropW).roundToInt())
        val upscaled = Bitmap.createScaledBitmap(cropped, targetW, targetH, true)
        if (cropped !== source) cropped.recycle()

        // Apply unsharp mask & mild denoise for high zoom clarity
        val strength = ((extraDigitalFactor - 1f) / 10f).coerceIn(0.25f, 0.75f)
        val sharpened = applyUnsharpMask(upscaled, strength)
        if (sharpened !== upscaled) upscaled.recycle()
        return sharpened
    }

    /**
     * Software Night enhancement fallback when CameraX Night Extension is unavailable.
     */
    fun applyNightEnhancement(source: Bitmap): Bitmap {
        val result = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val cm = ColorMatrix().apply {
            // Boost shadows/brightness and subtle contrast
            val contrast = 1.12f
            val brightness = 24f
            set(
                floatArrayOf(
                    contrast, 0f, 0f, 0f, brightness,
                    0f, contrast, 0f, 0f, brightness,
                    0f, 0f, contrast, 0f, brightness,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(cm)
        }
        canvas.drawBitmap(source, 0f, 0f, paint)
        return applyUnsharpMask(result, 0.25f)
    }

    /**
     * Software Portrait depth-blur fallback when hardware Bokeh extension is unavailable.
     */
    fun applyPortraitBokehFallback(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        val smallW = (w / 10).coerceAtLeast(32)
        val smallH = (h / 10).coerceAtLeast(32)
        val down = Bitmap.createScaledBitmap(source, smallW, smallH, true)
        val blurred = Bitmap.createScaledBitmap(down, w, h, true)
        down.recycle()

        val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        canvas.drawBitmap(blurred, 0f, 0f, null)

        // Blend sharp center subject region with feathered elliptical mask
        val sharpCopy = source.copy(Bitmap.Config.ARGB_8888, false)
        val cx = w / 2f
        val cy = h * 0.45f
        val rx = w * 0.36f
        val ry = h * 0.42f

        val srcPixels = IntArray(w * h)
        val blurPixels = IntArray(w * h)
        sharpCopy.getPixels(srcPixels, 0, w, 0, 0, w, h)
        blurred.getPixels(blurPixels, 0, w, 0, 0, w, h)

        for (y in 0 until h) {
            val dy = (y - cy) / ry
            val dy2 = dy * dy
            val rowOffset = y * w
            for (x in 0 until w) {
                val dx = (x - cx) / rx
                val distSq = dx * dx + dy2
                if (distSq <= 0.65f) continue
                val t = ((distSq - 0.65f) / 0.85f).coerceIn(0f, 1f)
                val sp = srcPixels[rowOffset + x]
                val bp = blurPixels[rowOffset + x]
                val r = ((sp shr 16 and 0xFF) * (1f - t) + (bp shr 16 and 0xFF) * t).toInt()
                val g = ((sp shr 8 and 0xFF) * (1f - t) + (bp shr 8 and 0xFF) * t).toInt()
                val b = ((sp and 0xFF) * (1f - t) + (bp and 0xFF) * t).toInt()
                srcPixels[rowOffset + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        result.setPixels(srcPixels, 0, w, 0, 0, w, h)
        blurred.recycle()
        sharpCopy.recycle()
        return result
    }

    /**
     * Stitches multiple captured frames horizontally with smooth alpha feathering for Panorama mode.
     */
    fun stitchPanoramaFrames(frames: List<Bitmap>): Bitmap? {
        if (frames.isEmpty()) return null
        if (frames.size == 1) return frames.first()

        val targetHeight = min(frames.first().height, 1440)
        val scaledFrames = frames.map { bmp ->
            val ratio = targetHeight.toFloat() / bmp.height
            val tw = (bmp.width * ratio).roundToInt()
            Bitmap.createScaledBitmap(bmp, tw, targetHeight, true)
        }

        val overlapRatio = 0.30f
        val frameW = scaledFrames.first().width
        val stepX = (frameW * (1f - overlapRatio)).roundToInt()
        val totalWidth = frameW + stepX * (scaledFrames.size - 1)

        val result = Bitmap.createBitmap(totalWidth, targetHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val overlapW = (frameW * overlapRatio).roundToInt()

        scaledFrames.forEachIndexed { idx, frame ->
            val xOffset = idx * stepX
            if (idx == 0) {
                canvas.drawBitmap(frame, 0f, 0f, null)
            } else {
                // Feather blend left overlap strip
                val blended = frame.copy(Bitmap.Config.ARGB_8888, true)
                val pixels = IntArray(blended.width * blended.height)
                blended.getPixels(pixels, 0, blended.width, 0, 0, blended.width, blended.height)
                for (y in 0 until blended.height) {
                    val row = y * blended.width
                    for (x in 0 until overlapW.coerceAtMost(blended.width)) {
                        val alpha = ((x.toFloat() / overlapW) * 255f).roundToInt().coerceIn(0, 255)
                        val c = pixels[row + x]
                        pixels[row + x] = (alpha shl 24) or (c and 0x00FFFFFF)
                    }
                }
                blended.setPixels(pixels, 0, blended.width, 0, 0, blended.width, blended.height)
                canvas.drawBitmap(blended, xOffset.toFloat(), 0f, Paint(Paint.ANTI_ALIAS_FLAG))
                blended.recycle()
            }
            frame.recycle()
        }
        return result
    }

    /**
     * Builds a ColorMatrix for the Photo Editor (Filters + Brightness/Contrast/Saturation/Warmth).
     */
    fun buildEditColorMatrix(params: ImageEditParams): ColorMatrix {
        val matrix = ColorMatrix()

        // Preset filter first
        when (params.filter) {
            FilterPreset.ORIGINAL -> Unit
            FilterPreset.VIVID -> {
                matrix.setSaturation(1.35f)
            }
            FilterPreset.RIVO_PURPLE -> {
                matrix.postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            1.08f, 0f, 0.12f, 0f, 8f,
                            0f, 0.94f, 0.04f, 0f, 0f,
                            0.14f, 0.04f, 1.18f, 0f, 16f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            FilterPreset.NOIR -> {
                matrix.setSaturation(0f)
                matrix.postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            1.25f, 0f, 0f, 0f, -18f,
                            0f, 1.25f, 0f, 0f, -18f,
                            0f, 0f, 1.25f, 0f, -18f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            FilterPreset.VINTAGE -> {
                matrix.postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            1.05f, 0.10f, 0.05f, 0f, 12f,
                            0.04f, 0.96f, 0.02f, 0f, 6f,
                            0f, 0.06f, 0.80f, 0f, -8f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            FilterPreset.CINEMA -> {
                matrix.setSaturation(0.88f)
                matrix.postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            1.10f, 0f, 0f, 0f, -6f,
                            0f, 1.04f, 0.05f, 0f, 0f,
                            0f, 0.06f, 1.14f, 0f, 8f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
        }

        // Saturation
        if (params.saturation != 1f) {
            val sat = ColorMatrix().apply { setSaturation(params.saturation) }
            matrix.postConcat(sat)
        }

        // Contrast & Brightness
        val c = params.contrast
        val b = params.brightness
        val t = (1f - c) * 128f + b
        val bcMatrix = ColorMatrix(
            floatArrayOf(
                c, 0f, 0f, 0f, t,
                0f, c, 0f, 0f, t,
                0f, 0f, c, 0f, t,
                0f, 0f, 0f, 1f, 0f
            )
        )
        matrix.postConcat(bcMatrix)

        // Warmth (shifts R vs B)
        if (params.warmth != 0f) {
            val w = params.warmth * 26f
            val warmMatrix = ColorMatrix(
                floatArrayOf(
                    1f, 0f, 0f, 0f, w,
                    0f, 1f, 0f, 0f, w * 0.25f,
                    0f, 0f, 1f, 0f, -w,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            matrix.postConcat(warmMatrix)
        }

        return matrix
    }

    fun applyEditsToBitmap(source: Bitmap, params: ImageEditParams): Bitmap {
        val result = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(buildEditColorMatrix(params))
        }
        canvas.drawBitmap(source, 0f, 0f, paint)
        return if (params.sharpness > 0.05f) {
            val sharp = applyUnsharpMask(result, params.sharpness * 0.7f)
            if (sharp !== result) result.recycle()
            sharp
        } else {
            result
        }
    }

    /**
     * Fast 3x3 Unsharp Mask sharpening on ARGB_8888 Bitmap.
     */
    fun applyUnsharpMask(source: Bitmap, amount: Float): Bitmap {
        if (amount <= 0.01f) return source
        val w = source.width
        val h = source.height
        val src = IntArray(w * h)
        val dst = IntArray(w * h)
        source.getPixels(src, 0, w, 0, 0, w, h)
        System.arraycopy(src, 0, dst, 0, src.size)

        val k = amount.coerceIn(0f, 1.0f)
        for (y in 1 until h - 1) {
            val row = y * w
            val prevRow = (y - 1) * w
            val nextRow = (y + 1) * w
            for (x in 1 until w - 1) {
                val c = src[row + x]
                val n = src[prevRow + x]
                val s = src[nextRow + x]
                val e = src[row + x + 1]
                val west = src[row + x - 1]

                val cr = (c shr 16) and 0xFF
                val cg = (c shr 8) and 0xFF
                val cb = c and 0xFF

                val avgR = (((n shr 16) and 0xFF) + ((s shr 16) and 0xFF) + ((e shr 16) and 0xFF) + ((west shr 16) and 0xFF)) shr 2
                val avgG = (((n shr 8) and 0xFF) + ((s shr 8) and 0xFF) + ((e shr 8) and 0xFF) + ((west shr 8) and 0xFF)) shr 2
                val avgB = ((n and 0xFF) + (s and 0xFF) + (e and 0xFF) + (west and 0xFF)) shr 2

                val nr = (cr + ((cr - avgR) * k)).roundToInt().coerceIn(0, 255)
                val ng = (cg + ((cg - avgG) * k)).roundToInt().coerceIn(0, 255)
                val nb = (cb + ((cb - avgB) * k)).roundToInt().coerceIn(0, 255)

                dst[row + x] = (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
            }
        }
        return Bitmap.createBitmap(dst, w, h, Bitmap.Config.ARGB_8888)
    }

    fun rotateBitmapIfNeeded(bitmap: Bitmap, rotationDegrees: Int): Bitmap {
        if (rotationDegrees == 0) return bitmap
        val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    fun saveBitmapToMediaStore(
        context: Context,
        bitmap: Bitmap,
        displayName: String,
        saveLocation: SaveLocationOption,
        quality: Int = 96
    ): Uri? {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, saveLocation.relativePath)
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        return try {
            resolver.openOutputStream(uri)?.use { out ->
                val stream = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream)
                out.write(stream.toByteArray())
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            null
        }
    }
}
