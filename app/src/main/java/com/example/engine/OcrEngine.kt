package com.example.engine

import android.graphics.Bitmap
import com.example.data.model.OcrLanguage
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File

object OcrEngine {

    /**
     * Extracts text locally on-device from an image file using Google ML Kit
     * (English/Latin or Hindi/Devanagari script). No external servers are contacted.
     */
    suspend fun extractTextFromImage(
        imageFile: File,
        language: OcrLanguage,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): String = withContext(Dispatchers.Default) {
        onProgress(0.2f, "Loading image for OCR...")
        val bitmap = ImageProcessor.decodeSampledBitmap(imageFile, 2200)
            ?: throw IllegalStateException("Unable to read image for text extraction.")
        try {
            onProgress(0.55f, "Recognizing ${language.label} text on-device...")
            val text = recognizeBitmap(bitmap, language)
            onProgress(1f, "Text extraction complete")
            text
        } finally {
            bitmap.recycle()
        }
    }

    /**
     * Renders each page of a local PDF file and runs on-device ML Kit OCR page by page.
     */
    suspend fun extractTextFromPdf(
        pdfFile: File,
        language: OcrLanguage,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): String = withContext(Dispatchers.Default) {
        val totalPages = PdfEngine.getPdfPageCount(pdfFile)
        if (totalPages <= 0) throw IllegalStateException("PDF contains no pages to scan.")

        val sb = StringBuilder()
        for (i in 0 until totalPages) {
            onProgress(
                i.toFloat() / totalPages.toFloat(),
                "Scanning page ${i + 1} of $totalPages (${language.label})..."
            )
            val pageBmp = PdfEngine.renderPdfPage(pdfFile, i, scale = 2.2f)
            if (pageBmp != null) {
                try {
                    val pageText = recognizeBitmap(pageBmp, language).trim()
                    if (totalPages > 1) {
                        sb.append("--- Page ${i + 1} ---\n")
                    }
                    sb.append(if (pageText.isNotEmpty()) pageText else "[No readable text detected on this page]")
                    if (i < totalPages - 1) sb.append("\n\n")
                } finally {
                    pageBmp.recycle()
                }
            }
        }
        onProgress(1f, "OCR complete across $totalPages page(s)")
        sb.toString().trim()
    }

    private suspend fun recognizeBitmap(bitmap: Bitmap, language: OcrLanguage): String {
        val recognizer = when (language) {
            OcrLanguage.ENGLISH -> TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            OcrLanguage.HINDI -> TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
        }
        return try {
            val inputImage = InputImage.fromBitmap(bitmap, 0)
            val result = recognizer.process(inputImage).await()
            result.text
        } finally {
            recognizer.close()
        }
    }
}
