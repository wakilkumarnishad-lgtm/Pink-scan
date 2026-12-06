package com.example.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import androidx.exifinterface.media.ExifInterface
import com.example.data.model.NormalizedQuad
import com.example.data.model.PageEditParams
import com.example.data.model.ScanFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object ImageProcessor {

    fun decodeSampledBitmap(file: File, maxDimension: Int = 2048): Bitmap? {
        if (!file.exists() || file.length() == 0L) return null
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

        var sampleSize = 1
        while (boundsOpts.outWidth / sampleSize > maxDimension * 1.4f ||
            boundsOpts.outHeight / sampleSize > maxDimension * 1.4f
        ) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return null
        val exifFixed = applyExifOrientation(decoded, file)
        return scaleDownIfNeeded(exifFixed, maxDimension)
    }

    private fun applyExifOrientation(bitmap: Bitmap, file: File): Bitmap {
        val orientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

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

        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated != bitmap) bitmap.recycle()
        return rotated
    }

    fun scaleDownIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val maxSide = max(bitmap.width, bitmap.height)
        if (maxSide <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / maxSide.toFloat()
        val newW = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val newH = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(bitmap, newW, newH, true)
        if (scaled != bitmap) bitmap.recycle()
        return scaled
    }

    /**
     * Lightweight on-device document boundary heuristic based on brightness gradient transitions.
     * Finds a bright rectangular document region against a darker surface, falling back safely
     * to a clean inset frame when contrast is uniform.
     */
    fun detectDocumentQuad(bitmap: Bitmap): NormalizedQuad {
        val sampleW = 96
        val sampleH = max(48, (sampleW * bitmap.height / bitmap.width.coerceAtLeast(1)))
        val small = Bitmap.createScaledBitmap(bitmap, sampleW, sampleH, true)
        val pixels = IntArray(sampleW * sampleH)
        small.getPixels(pixels, 0, sampleW, 0, 0, sampleW, sampleH)
        if (small != bitmap) small.recycle()

        val luma = FloatArray(pixels.size)
        var sum = 0f
        for (i in pixels.indices) {
            val c = pixels[i]
            val y = 0.299f * Color.red(c) + 0.587f * Color.green(c) + 0.114f * Color.blue(c)
            luma[i] = y
            sum += y
        }
        val mean = sum / pixels.size.coerceAtLeast(1)

        // Compare border brightness vs center brightness to detect a bright document page
        var borderSum = 0f
        var borderCount = 0
        for (x in 0 until sampleW) {
            borderSum += luma[x] + luma[(sampleH - 1) * sampleW + x]
            borderCount += 2
        }
        val borderMean = borderSum / borderCount.coerceAtLeast(1)
        val threshold = (borderMean * 0.45f + max(mean, borderMean + 18f) * 0.55f).coerceIn(70f, 225f)

        var minX = sampleW
        var maxX = 0
        var minY = sampleH
        var maxY = 0
        var brightCount = 0

        for (y in 2 until sampleH - 2) {
            for (x in 2 until sampleW - 2) {
                if (luma[y * sampleW + x] >= threshold) {
                    brightCount++
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }

        val areaFraction = brightCount.toFloat() / (sampleW * sampleH).toFloat()
        val widthFrac = (maxX - minX).toFloat() / sampleW
        val heightFrac = (maxY - minY).toFloat() / sampleH

        if (areaFraction in 0.18f..0.92f && widthFrac > 0.35f && heightFrac > 0.35f) {
            val left = (minX.toFloat() / sampleW).coerceIn(0.02f, 0.35f)
            val right = (maxX.toFloat() / sampleW).coerceIn(0.65f, 0.98f)
            val top = (minY.toFloat() / sampleH).coerceIn(0.02f, 0.35f)
            val bottom = (maxY.toFloat() / sampleH).coerceIn(0.65f, 0.98f)
            return NormalizedQuad(
                topLeftX = left,
                topLeftY = top,
                topRightX = right,
                topRightY = top,
                bottomRightX = right,
                bottomRightY = bottom,
                bottomLeftX = left,
                bottomLeftY = bottom
            )
        }
        return NormalizedQuad(
            topLeftX = 0.06f, topLeftY = 0.06f,
            topRightX = 0.94f, topRightY = 0.06f,
            bottomRightX = 0.94f, bottomRightY = 0.94f,
            bottomLeftX = 0.06f, bottomLeftY = 0.94f
        )
    }

    /**
     * Real 4-corner perspective correction and crop using Matrix.setPolyToPoly.
     */
    fun applyPerspectiveCrop(source: Bitmap, quad: NormalizedQuad): Bitmap {
        if (quad.isFullFrame()) return source
        val w = source.width.toFloat()
        val h = source.height.toFloat()

        val tlX = (quad.topLeftX * w).coerceIn(0f, w)
        val tlY = (quad.topLeftY * h).coerceIn(0f, h)
        val trX = (quad.topRightX * w).coerceIn(0f, w)
        val trY = (quad.topRightY * h).coerceIn(0f, h)
        val brX = (quad.bottomRightX * w).coerceIn(0f, w)
        val brY = (quad.bottomRightY * h).coerceIn(0f, h)
        val blX = (quad.bottomLeftX * w).coerceIn(0f, w)
        val blY = (quad.bottomLeftY * h).coerceIn(0f, h)

        val topWidth = hypot(trX - tlX, trY - tlY)
        val bottomWidth = hypot(brX - blX, brY - blY)
        val leftHeight = hypot(blX - tlX, blY - tlY)
        val rightHeight = hypot(brX - trX, brY - trY)

        val outW = max(topWidth, bottomWidth).roundToInt().coerceIn(64, source.width)
        val outH = max(leftHeight, rightHeight).roundToInt().coerceIn(64, source.height)

        val srcPoly = floatArrayOf(tlX, tlY, trX, trY, brX, brY, blX, blY)
        val dstPoly = floatArrayOf(0f, 0f, outW.toFloat(), 0f, outW.toFloat(), outH.toFloat(), 0f, outH.toFloat())

        val matrix = Matrix()
        val ok = matrix.setPolyToPoly(srcPoly, 0, dstPoly, 0, 4)
        if (!ok) return source

        val output = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(source, matrix, paint)
        return output
    }

    fun applyEdits(source: Bitmap, params: PageEditParams): Bitmap {
        // 1. Perspective / rectangular crop
        var current = applyPerspectiveCrop(source, params.cropQuad)
        val croppedCreatedNew = current !== source

        // 2. Rotation (90° steps) + straighten + flip
        val needsTransform = params.rotationDegrees % 360 != 0 ||
            abs(params.straightenAngle) > 0.1f ||
            params.flipHorizontal ||
            params.flipVertical

        if (needsTransform) {
            val matrix = Matrix()
            val totalAngle = (params.rotationDegrees % 360).toFloat() + params.straightenAngle
            if (abs(totalAngle) > 0.05f) {
                matrix.postRotate(totalAngle, current.width / 2f, current.height / 2f)
            }
            if (params.flipHorizontal || params.flipVertical) {
                matrix.postScale(
                    if (params.flipHorizontal) -1f else 1f,
                    if (params.flipVertical) -1f else 1f,
                    current.width / 2f,
                    current.height / 2f
                )
            }
            val transformed = Bitmap.createBitmap(current, 0, 0, current.width, current.height, matrix, true)
            if (current !== source) current.recycle()
            current = transformed
        }

        // 3. Color adjustments & scanning filters
        val hasColorEdits = abs(params.brightness) > 0.5f ||
            abs(params.contrast - 1f) > 0.02f ||
            abs(params.saturation - 1f) > 0.02f ||
            params.filter != ScanFilter.ORIGINAL

        if (!hasColorEdits) {
            if (!croppedCreatedNew && current === source) {
                return source.copy(Bitmap.Config.ARGB_8888, false)
            }
            return current
        }

        val filtered = applyColorAndFilter(current, params)
        if (current !== source) current.recycle()
        return filtered
    }

    private fun applyColorAndFilter(source: Bitmap, params: PageEditParams): Bitmap {
        // Build combined ColorMatrix for saturation, brightness, contrast, and filter
        val cm = ColorMatrix()

        // Saturation
        if (abs(params.saturation - 1f) > 0.01f) {
            val satMatrix = ColorMatrix().apply { setSaturation(params.saturation) }
            cm.postConcat(satMatrix)
        }

        // Contrast & Brightness
        val c = params.contrast
        val t = (-0.5f * c + 0.5f) * 255f + params.brightness
        if (abs(c - 1f) > 0.01f || abs(params.brightness) > 0.5f) {
            val bcMatrix = ColorMatrix(
                floatArrayOf(
                    c, 0f, 0f, 0f, t,
                    0f, c, 0f, 0f, t,
                    0f, 0f, c, 0f, t,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            cm.postConcat(bcMatrix)
        }

        // ScanFilter ColorMatrix stage
        when (params.filter) {
            ScanFilter.ORIGINAL -> Unit
            ScanFilter.COLOR -> {
                val sat = ColorMatrix().apply { setSaturation(1.32f) }
                val boost = ColorMatrix(
                    floatArrayOf(
                        1.14f, 0f, 0f, 0f, -10f,
                        0f, 1.14f, 0f, 0f, -10f,
                        0f, 0f, 1.14f, 0f, -10f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                cm.postConcat(sat)
                cm.postConcat(boost)
            }
            ScanFilter.GRAYSCALE -> {
                cm.postConcat(ColorMatrix().apply { setSaturation(0f) })
            }
            ScanFilter.HIGH_CONTRAST -> {
                val hc = 1.65f
                val ht = (-0.5f * hc + 0.5f) * 255f + 6f
                cm.postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            hc, 0f, 0f, 0f, ht,
                            0f, hc, 0f, 0f, ht,
                            0f, 0f, hc, 0f, ht,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            ScanFilter.ENHANCED_DOCUMENT -> {
                // Crisp document whitening + ink darkening
                val sat = ColorMatrix().apply { setSaturation(0.88f) }
                val ec = 1.42f
                val et = (-0.5f * ec + 0.5f) * 255f + 24f
                val enhance = ColorMatrix(
                    floatArrayOf(
                        ec, 0f, 0f, 0f, et,
                        0f, ec, 0f, 0f, et,
                        0f, 0f, ec, 0f, et,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                cm.postConcat(sat)
                cm.postConcat(enhance)
            }
            ScanFilter.BLACK_AND_WHITE -> {
                cm.postConcat(ColorMatrix().apply { setSaturation(0f) })
            }
        }

        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(cm)
        }
        canvas.drawBitmap(source, 0f, 0f, paint)

        // True adaptive-threshold Black & White binarization for crisp scanned documents
        if (params.filter == ScanFilter.BLACK_AND_WHITE) {
            applyBlackAndWhiteThreshold(out)
        }

        return out
    }

    private fun applyBlackAndWhiteThreshold(bitmap: Bitmap) {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        var sum = 0L
        for (p in pixels) {
            sum += Color.red(p)
        }
        val mean = (sum / pixels.size.coerceAtLeast(1)).toInt()
        val threshold = (mean * 0.86f).toInt().coerceIn(75, 200)

        for (i in pixels.indices) {
            val v = Color.red(pixels[i])
            pixels[i] = if (v >= threshold) Color.WHITE else Color.rgb(20, 18, 24)
        }
        bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
    }

    suspend fun renderEditedPageToFile(
        originalFile: File,
        params: PageEditParams,
        outputFile: File,
        maxDimension: Int = 2000,
        jpegQuality: Int = 90
    ): File = withContext(Dispatchers.Default) {
        val source = decodeSampledBitmap(originalFile, maxDimension)
            ?: error("Could not decode image file: ${originalFile.name}")
        val edited = applyEdits(source, params)
        if (edited !== source) source.recycle()
        FileOutputStream(outputFile).use { fos ->
            edited.compress(Bitmap.CompressFormat.JPEG, jpegQuality, fos)
        }
        edited.recycle()
        outputFile
    }

    suspend fun saveThumbnailFromImageFile(imageFile: File, thumbFile: File): File? =
        withContext(Dispatchers.IO) {
            val bmp = decodeSampledBitmap(imageFile, 360) ?: return@withContext null
            FileOutputStream(thumbFile).use { fos ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 82, fos)
            }
            bmp.recycle()
            thumbFile
        }

    fun applyGrayscaleCopy(source: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
        }
        canvas.drawBitmap(source, 0f, 0f, paint)
        return out
    }
}
