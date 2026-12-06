package com.example.ui.navigation

object PinkScanRoutes {
    const val HOME = "home"
    const val DOCUMENTS = "documents"
    const val TOOLS = "tools"
    const val SETTINGS = "settings"

    const val SCANNER = "scanner"
    const val GALLERY = "gallery"
    const val IMAGE_EDITOR = "image_editor"
    const val PDF_BUILDER = "pdf_builder"
    const val PDF_VIEWER = "pdf_viewer/{docId}"
    const val PDF_EDITOR = "pdf_editor/{docId}"

    const val TOOL_MERGE = "tool_merge"
    const val TOOL_SPLIT = "tool_split"
    const val TOOL_COMPRESS = "tool_compress"
    const val TOOL_PDF_TO_IMAGES = "tool_pdf_to_images"
    const val TOOL_OCR = "tool_ocr"

    fun pdfViewer(docId: Long) = "pdf_viewer/$docId"
    fun pdfEditor(docId: Long) = "pdf_editor/$docId"
}
