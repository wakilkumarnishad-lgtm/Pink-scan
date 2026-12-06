package com.example.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.example.data.model.CompressionLevel
import com.example.data.model.ExportImageFormat
import com.example.data.model.ExportResolution
import com.example.data.model.ImageFitMode
import com.example.data.model.OrientationOption
import com.example.data.model.PageNumberPosition
import com.example.data.model.PageSizeOption
import com.example.data.model.PdfConfig
import com.example.data.model.WorkingPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min
import kotlin.math.roundToInt

data class CompressionResult(
    val outputFile: File,
    val originalBytes: Long,
    val compressedBytes: Long,
    val pageCount: Int
)

object PdfEngine {

    /**
     * Generates a real, multi-page PDF file from WorkingPages respecting page dimensions,
     * orientation, margins, white borders, background, grayscale, image fitting, quality,
     * page numbering, watermark, and overlay annotations.
     */
    suspend fun generatePdfFromPages(
        pages: List<WorkingPage>,
        config: PdfConfig,
        outputFile: File,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): File = withContext(Dispatchers.IO) {
        if (pages.isEmpty()) throw IllegalArgumentException("Please select at least one page.")

        val pdfDocument = PdfDocument()
        try {
            pages.forEachIndexed { index, page ->
                val progress = index.toFloat() / pages.size.toFloat()
                onProgress(progress, "Rendering page ${index + 1} of ${pages.size}...")

                val imageFile = File(page.renderedPath).takeIf { it.exists() } ?: File(page.originalPath)
                var rawBmp = ImageProcessor.decodeSampledBitmap(
                    imageFile,
                    maxDimension = config.imageQuality.maxDimension
                ) ?: throw IllegalStateException("Failed to decode image for page ${index + 1}.")

                if (config.grayscaleConversion) {
                    val gray = ImageProcessor.applyGrayscaleCopy(rawBmp)
                    rawBmp.recycle()
                    rawBmp = gray
                }

                // Re-encode bitmap at configured JPEG quality to optimize output PDF size
                val optimizedBmp = if (config.imageQuality.jpegQuality < 98) {
                    val baos = ByteArrayOutputStream()
                    rawBmp.compress(Bitmap.CompressFormat.JPEG, config.imageQuality.jpegQuality, baos)
                    val bytes = baos.toByteArray()
                    val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    if (decoded != null) {
                        rawBmp.recycle()
                        decoded
                    } else rawBmp
                } else rawBmp

                val (pageW, pageH) = resolvePageDimensions(
                    config.pageSize,
                    config.orientation,
                    optimizedBmp.width,
                    optimizedBmp.height
                )

                val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, index + 1).create()
                val pdfPage = pdfDocument.startPage(pageInfo)

                drawPageContent(
                    canvas = pdfPage.canvas,
                    pageWidth = pageW,
                    pageHeight = pageH,
                    bitmap = optimizedBmp,
                    config = config,
                    pageIndex = index,
                    totalPages = pages.size
                )

                pdfDocument.finishPage(pdfPage)
                optimizedBmp.recycle()
            }

            onProgress(0.95f, "Writing PDF file...")
            FileOutputStream(outputFile).use { fos ->
                pdfDocument.writeTo(fos)
            }
            onProgress(1f, "PDF created successfully")
            outputFile
        } finally {
            pdfDocument.close()
        }
    }

    /**
     * Renders a crisp live preview bitmap for the Create PDF configuration screen using
     * the exact same layout math as generatePdfFromPages.
     */
    suspend fun renderLivePreviewBitmap(
        page: WorkingPage,
        config: PdfConfig,
        pageIndex: Int,
        totalPages: Int,
        previewMaxWidth: Int = 720
    ): Bitmap? = withContext(Dispatchers.Default) {
        val imageFile = File(page.renderedPath).takeIf { it.exists() } ?: File(page.originalPath)
        var bmp = ImageProcessor.decodeSampledBitmap(imageFile, 900) ?: return@withContext null
        if (config.grayscaleConversion) {
            val g = ImageProcessor.applyGrayscaleCopy(bmp)
            bmp.recycle()
            bmp = g
        }
        val (ptW, ptH) = resolvePageDimensions(config.pageSize, config.orientation, bmp.width, bmp.height)
        val scale = previewMaxWidth.toFloat() / ptW.toFloat()
        val outW = (ptW * scale).roundToInt().coerceAtLeast(120)
        val outH = (ptH * scale).roundToInt().coerceAtLeast(120)

        val preview = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(preview)
        canvas.save()
        canvas.scale(scale, scale)
        drawPageContent(canvas, ptW, ptH, bmp, config, pageIndex, totalPages)
        canvas.restore()
        bmp.recycle()
        preview
    }

    fun resolvePageDimensions(
        pageSize: PageSizeOption,
        orientation: OrientationOption,
        imgW: Int,
        imgH: Int
    ): Pair<Int, Int> {
        if (pageSize == PageSizeOption.AUTO) {
            val maxTarget = 842f
            val scale = min(1f, maxTarget / maxOf(imgW, imgH).coerceAtLeast(1).toFloat())
            val w = (imgW * scale).roundToInt().coerceAtLeast(200)
            val h = (imgH * scale).roundToInt().coerceAtLeast(200)
            return when (orientation) {
                OrientationOption.PORTRAIT -> if (w > h) h to w else w to h
                OrientationOption.LANDSCAPE -> if (h > w) h to w else w to h
                OrientationOption.AUTO -> w to h
            }
        }

        val baseW = pageSize.widthPt
        val baseH = pageSize.heightPt
        val isLandscape = when (orientation) {
            OrientationOption.PORTRAIT -> false
            OrientationOption.LANDSCAPE -> true
            OrientationOption.AUTO -> imgW > imgH
        }
        return if (isLandscape) baseH to baseW else baseW to baseH
    }

    private fun drawPageContent(
        canvas: Canvas,
        pageWidth: Int,
        pageHeight: Int,
        bitmap: Bitmap,
        config: PdfConfig,
        pageIndex: Int,
        totalPages: Int
    ) {
        // Background fill
        canvas.drawColor(config.background.colorInt)

        val margin = config.margins.marginPt.toFloat()
        val bottomReserve = if (config.showPageNumbers) 24f else 0f
        val contentRect = RectF(
            margin,
            margin,
            (pageWidth - margin).coerceAtLeast(margin + 32f),
            (pageHeight - margin - bottomReserve).coerceAtLeast(margin + 32f)
        )

        val borderInset = if (config.addWhiteBorders) 12f else 0f
        if (config.addWhiteBorders) {
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.FILL
            }
            canvas.drawRect(contentRect, borderPaint)
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(235, 224, 232)
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }
            canvas.drawRect(contentRect, strokePaint)
        }

        val targetRect = RectF(
            contentRect.left + borderInset,
            contentRect.top + borderInset,
            (contentRect.right - borderInset).coerceAtLeast(contentRect.left + 16f),
            (contentRect.bottom - borderInset).coerceAtLeast(contentRect.top + 16f)
        )

        val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        when (config.imageFitMode) {
            ImageFitMode.FIT -> {
                val scale = min(
                    targetRect.width() / bitmap.width.toFloat(),
                    targetRect.height() / bitmap.height.toFloat()
                )
                val drawW = bitmap.width * scale
                val drawH = bitmap.height * scale
                val left = targetRect.left + (targetRect.width() - drawW) / 2f
                val top = targetRect.top + (targetRect.height() - drawH) / 2f
                canvas.drawBitmap(bitmap, null, RectF(left, top, left + drawW, top + drawH), bmpPaint)
            }
            ImageFitMode.FILL -> {
                val srcAspect = bitmap.width.toFloat() / bitmap.height.toFloat()
                val dstAspect = targetRect.width() / targetRect.height()
                val srcRect = if (srcAspect > dstAspect) {
                    val cropW = (bitmap.height * dstAspect).roundToInt()
                    val x = (bitmap.width - cropW) / 2
                    Rect(x, 0, x + cropW, bitmap.height)
                } else {
                    val cropH = (bitmap.width / dstAspect).roundToInt()
                    val y = (bitmap.height - cropH) / 2
                    Rect(0, y, bitmap.width, y + cropH)
                }
                canvas.drawBitmap(bitmap, srcRect, targetRect, bmpPaint)
            }
            ImageFitMode.CENTER -> {
                val scale = min(1f, min(targetRect.width() / bitmap.width, targetRect.height() / bitmap.height))
                val drawW = bitmap.width * scale
                val drawH = bitmap.height * scale
                val left = targetRect.left + (targetRect.width() - drawW) / 2f
                val top = targetRect.top + (targetRect.height() - drawH) / 2f
                canvas.drawBitmap(bitmap, null, RectF(left, top, left + drawW, top + drawH), bmpPaint)
            }
        }

        // Optional Watermark overlay
        if (config.watermarkText.isNotBlank()) {
            canvas.save()
            val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(46, 219, 39, 119)
                textSize = (min(pageWidth, pageHeight) * 0.085f).coerceIn(24f, 64f)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.rotate(-32f, pageWidth / 2f, pageHeight / 2f)
            canvas.drawText(config.watermarkText.trim(), pageWidth / 2f, pageHeight / 2f, wmPaint)
            canvas.restore()
        }

        // Optional Text Annotations for this page
        config.annotations.filter { it.pageIndex == pageIndex }.forEach { note ->
            val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = note.colorInt
                textSize = note.fontSizeSp
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(215, 255, 248, 252)
            }
            val x = (note.normalizedX * pageWidth).coerceIn(16f, pageWidth - 60f)
            val y = (note.normalizedY * pageHeight).coerceIn(28f, pageHeight - 24f)
            val textWidth = notePaint.measureText(note.text)
            val pad = 6f
            canvas.drawRoundRect(
                RectF(x - pad, y - note.fontSizeSp - pad / 2f, x + textWidth + pad, y + pad),
                6f, 6f, bgPaint
            )
            canvas.drawText(note.text, x, y, notePaint)
        }

        // Optional Page Numbers
        if (config.showPageNumbers) {
            val isDarkBg = config.background.colorInt == 0xFF1F1B24.toInt()
            val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isDarkBg) Color.LTGRAY else Color.rgb(110, 102, 118)
                textSize = 11f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                textAlign = when (config.pageNumberPosition) {
                    PageNumberPosition.LEFT -> Paint.Align.LEFT
                    PageNumberPosition.CENTER -> Paint.Align.CENTER
                    PageNumberPosition.RIGHT -> Paint.Align.RIGHT
                }
            }
            val label = "Page ${pageIndex + 1} of $totalPages"
            val x = when (config.pageNumberPosition) {
                PageNumberPosition.LEFT -> maxOf(20f, margin)
                PageNumberPosition.CENTER -> pageWidth / 2f
                PageNumberPosition.RIGHT -> pageWidth - maxOf(20f, margin)
            }
            canvas.drawText(label, x, pageHeight - 10f, numPaint)
        }
    }

    suspend fun getPdfPageCount(pdfFile: File): Int = withContext(Dispatchers.IO) {
        if (!pdfFile.exists() || pdfFile.length() == 0L) {
            throw IllegalArgumentException("PDF file does not exist or is empty.")
        }
        ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                renderer.pageCount
            }
        }
    }

    suspend fun renderPdfPage(pdfFile: File, pageIndex: Int, scale: Float = 2.0f): Bitmap? =
        withContext(Dispatchers.IO) {
            if (!pdfFile.exists()) return@withContext null
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (pageIndex < 0 || pageIndex >= renderer.pageCount) return@withContext null
                    renderer.openPage(pageIndex).use { page ->
                        val w = (page.width * scale).roundToInt().coerceIn(64, 2600)
                        val h = (page.height * scale).roundToInt().coerceIn(64, 3400)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                }
            }
        }

    suspend fun generatePdfThumbnail(pdfFile: File, outputFile: File): Pair<File?, Int> =
        withContext(Dispatchers.IO) {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val count = renderer.pageCount
                    if (count <= 0) return@withContext (null to 0)
                    renderer.openPage(0).use { page ->
                        val scale = 320f / maxOf(page.width, page.height).coerceAtLeast(1)
                        val w = (page.width * scale).roundToInt().coerceAtLeast(80)
                        val h = (page.height * scale).roundToInt().coerceAtLeast(80)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        FileOutputStream(outputFile).use { fos ->
                            bmp.compress(Bitmap.CompressFormat.JPEG, 82, fos)
                        }
                        bmp.recycle()
                        outputFile to count
                    }
                }
            }
        }

    suspend fun mergePdfs(
        sourceFiles: List<File>,
        outputFile: File,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Int = withContext(Dispatchers.IO) {
        if (sourceFiles.size < 2) {
            throw IllegalArgumentException("Select at least two PDF files to merge.")
        }
        val mergedDoc = PdfDocument()
        var outPageNumber = 0
        try {
            val pageCounts = sourceFiles.map { getPdfPageCount(it) }
            val totalPages = pageCounts.sum().coerceAtLeast(1)

            sourceFiles.forEachIndexed { fileIdx, file ->
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        for (p in 0 until renderer.pageCount) {
                            onProgress(
                                outPageNumber.toFloat() / totalPages.toFloat(),
                                "Merging file ${fileIdx + 1}/${sourceFiles.size} — page ${p + 1}"
                            )
                            renderer.openPage(p).use { srcPage ->
                                val renderScale = 2.0f
                                val bmpW = (srcPage.width * renderScale).roundToInt().coerceIn(64, 2200)
                                val bmpH = (srcPage.height * renderScale).roundToInt().coerceIn(64, 3000)
                                val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                                bmp.eraseColor(Color.WHITE)
                                srcPage.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                                outPageNumber++
                                val info = PdfDocument.PageInfo.Builder(
                                    srcPage.width,
                                    srcPage.height,
                                    outPageNumber
                                ).create()
                                val dstPage = mergedDoc.startPage(info)
                                dstPage.canvas.drawBitmap(
                                    bmp,
                                    null,
                                    RectF(0f, 0f, srcPage.width.toFloat(), srcPage.height.toFloat()),
                                    Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                                )
                                mergedDoc.finishPage(dstPage)
                                bmp.recycle()
                            }
                        }
                    }
                }
            }

            onProgress(0.95f, "Saving merged PDF...")
            FileOutputStream(outputFile).use { fos ->
                mergedDoc.writeTo(fos)
            }
            onProgress(1f, "Merged $outPageNumber pages")
            outPageNumber
        } finally {
            mergedDoc.close()
        }
    }

    /**
     * Parses a human-entered page range string like "1-3, 5, 7-8" into 0-based page indices.
     */
    fun parsePageRange(rangeInput: String, totalPages: Int): List<Int> {
        if (totalPages <= 0) return emptyList()
        val cleaned = rangeInput.trim()
        if (cleaned.isEmpty()) return (0 until totalPages).toList()

        val result = linkedSetOf<Int>()
        cleaned.split(",").forEach { token ->
            val part = token.trim()
            if (part.isEmpty()) return@forEach
            if (part.contains("-")) {
                val bounds = part.split("-").mapNotNull { it.trim().toIntOrNull() }
                if (bounds.size == 2) {
                    val start = bounds[0].coerceIn(1, totalPages)
                    val end = bounds[1].coerceIn(1, totalPages)
                    if (start <= end) {
                        for (p in start..end) result.add(p - 1)
                    } else {
                        for (p in start downTo end) result.add(p - 1)
                    }
                }
            } else {
                part.toIntOrNull()?.let { p ->
                    if (p in 1..totalPages) result.add(p - 1)
                }
            }
        }
        return result.toList()
    }

    suspend fun splitPdfExtract(
        sourceFile: File,
        zeroBasedPages: List<Int>,
        outputFile: File,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Int = withContext(Dispatchers.IO) {
        if (zeroBasedPages.isEmpty()) throw IllegalArgumentException("No valid pages specified.")
        val outDoc = PdfDocument()
        try {
            ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val validPages = zeroBasedPages.filter { it in 0 until renderer.pageCount }
                    if (validPages.isEmpty()) throw IllegalArgumentException("Page range is outside document bounds.")

                    validPages.forEachIndexed { idx, pageIdx ->
                        onProgress(idx.toFloat() / validPages.size, "Extracting page ${pageIdx + 1}...")
                        renderer.openPage(pageIdx).use { srcPage ->
                            val scale = 2.0f
                            val bmp = Bitmap.createBitmap(
                                (srcPage.width * scale).roundToInt().coerceIn(64, 2200),
                                (srcPage.height * scale).roundToInt().coerceIn(64, 3000),
                                Bitmap.Config.ARGB_8888
                            )
                            bmp.eraseColor(Color.WHITE)
                            srcPage.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                            val info = PdfDocument.PageInfo.Builder(srcPage.width, srcPage.height, idx + 1).create()
                            val dstPage = outDoc.startPage(info)
                            dstPage.canvas.drawBitmap(
                                bmp,
                                null,
                                RectF(0f, 0f, srcPage.width.toFloat(), srcPage.height.toFloat()),
                                Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                            )
                            outDoc.finishPage(dstPage)
                            bmp.recycle()
                        }
                    }

                    FileOutputStream(outputFile).use { fos -> outDoc.writeTo(fos) }
                    onProgress(1f, "Extracted ${validPages.size} page(s)")
                    validPages.size
                }
            }
        } finally {
            outDoc.close()
        }
    }

    suspend fun compressPdf(
        sourceFile: File,
        level: CompressionLevel,
        outputFile: File,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): CompressionResult = withContext(Dispatchers.IO) {
        val originalSize = sourceFile.length()
        val outDoc = PdfDocument()
        try {
            ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val total = renderer.pageCount
                    for (i in 0 until total) {
                        onProgress(i.toFloat() / total.coerceAtLeast(1), "Optimizing page ${i + 1} of $total...")
                        renderer.openPage(i).use { srcPage ->
                            val w = (srcPage.width * level.renderScale).roundToInt().coerceIn(120, 1800)
                            val h = (srcPage.height * level.renderScale).roundToInt().coerceIn(120, 2400)
                            val raw = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            raw.eraseColor(Color.WHITE)
                            srcPage.render(raw, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                            val baos = ByteArrayOutputStream()
                            raw.compress(Bitmap.CompressFormat.JPEG, level.jpegQuality, baos)
                            raw.recycle()
                            val jpegBytes = baos.toByteArray()
                            val compressedBmp = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size)
                                ?: error("Failed to compress page ${i + 1}")

                            val info = PdfDocument.PageInfo.Builder(srcPage.width, srcPage.height, i + 1).create()
                            val dstPage = outDoc.startPage(info)
                            dstPage.canvas.drawBitmap(
                                compressedBmp,
                                null,
                                RectF(0f, 0f, srcPage.width.toFloat(), srcPage.height.toFloat()),
                                Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                            )
                            outDoc.finishPage(dstPage)
                            compressedBmp.recycle()
                        }
                    }

                    onProgress(0.95f, "Saving optimized PDF...")
                    FileOutputStream(outputFile).use { fos -> outDoc.writeTo(fos) }
                    onProgress(1f, "Compression complete")
                    CompressionResult(
                        outputFile = outputFile,
                        originalBytes = originalSize,
                        compressedBytes = outputFile.length(),
                        pageCount = total
                    )
                }
            }
        } finally {
            outDoc.close()
        }
    }

    suspend fun pdfToImages(
        sourceFile: File,
        format: ExportImageFormat,
        resolution: ExportResolution,
        createOutputFile: suspend (pageNumber: Int) -> File,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): List<File> = withContext(Dispatchers.IO) {
        val outputFiles = mutableListOf<File>()
        ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val total = renderer.pageCount
                for (i in 0 until total) {
                    onProgress(i.toFloat() / total.coerceAtLeast(1), "Converting page ${i + 1} of $total...")
                    renderer.openPage(i).use { page ->
                        val w = (page.width * resolution.scale).roundToInt().coerceIn(200, 2600)
                        val h = (page.height * resolution.scale).roundToInt().coerceIn(200, 3400)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                        val outFile = createOutputFile(i + 1)
                        val compressFormat = when (format) {
                            ExportImageFormat.JPG -> Bitmap.CompressFormat.JPEG
                            ExportImageFormat.PNG -> Bitmap.CompressFormat.PNG
                        }
                        FileOutputStream(outFile).use { fos ->
                            bmp.compress(compressFormat, 92, fos)
                        }
                        bmp.recycle()
                        outputFiles.add(outFile)
                    }
                }
            }
        }
        onProgress(1f, "Converted ${outputFiles.size} image(s)")
        outputFiles
    }
}
