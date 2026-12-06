package com.example.data.model

import java.util.UUID

enum class AppThemeMode(val label: String) {
    LIGHT("Light"),
    DARK("Dark"),
    SYSTEM("System")
}

enum class PinkAccentPreset(val label: String, val primaryHex: Long) {
    SIGNATURE_PINK("Signature Pink", 0xFFEC4899),
    BERRY_ORCHID("Berry Orchid", 0xFFD946EF),
    ROSE_CORAL("Rose Coral", 0xFFF43F5E)
}

enum class PageSizeOption(val label: String, val widthPt: Int, val heightPt: Int) {
    A4("A4", 595, 842),
    A3("A3", 842, 1191),
    A5("A5", 420, 595),
    LETTER("Letter", 612, 792),
    LEGAL("Legal", 612, 1008),
    AUTO("Auto", 0, 0)
}

enum class OrientationOption(val label: String) {
    PORTRAIT("Portrait"),
    LANDSCAPE("Landscape"),
    AUTO("Auto")
}

enum class MarginOption(val label: String, val marginPt: Int) {
    NONE("None", 0),
    SMALL("Small", 18),
    MEDIUM("Medium", 36),
    LARGE("Large", 54)
}

enum class ImageQualityOption(val label: String, val jpegQuality: Int, val maxDimension: Int) {
    LOW("Low (Compact)", 55, 1100),
    MEDIUM("Medium (Balanced)", 76, 1650),
    HIGH("High (Sharp)", 90, 2200),
    ORIGINAL("Original", 98, 3200)
}

enum class PageNumberPosition(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right")
}

enum class ImageFitMode(val label: String) {
    FIT("Fit Inside"),
    FILL("Fill Page"),
    CENTER("Original Center")
}

enum class PageBackgroundOption(val label: String, val colorInt: Int) {
    WHITE("Pure White", 0xFFFFFFFF.toInt()),
    SOFT_BLUSH("Soft Blush", 0xFFFFF8FC.toInt()),
    WARM_PAPER("Warm Paper", 0xFFFDFBF7.toInt()),
    DARK_SLATE("Dark Slate", 0xFF1F1B24.toInt())
}

enum class ScanFilter(val label: String) {
    ORIGINAL("Original"),
    COLOR("Color Boost"),
    GRAYSCALE("Grayscale"),
    BLACK_AND_WHITE("Black & White"),
    ENHANCED_DOCUMENT("Enhanced Doc"),
    HIGH_CONTRAST("High Contrast")
}

enum class CompressionLevel(
    val label: String,
    val description: String,
    val renderScale: Float,
    val jpegQuality: Int
) {
    LOW("Low Compression", "Best visual sharpness, modest size reduction", 1.8f, 84),
    MEDIUM("Medium Compression", "Balanced readability and compact size", 1.35f, 66),
    HIGH("High Compression", "Smallest file size; fine details may soften", 1.0f, 45)
}

enum class ExportImageFormat(val label: String, val extension: String, val mimeType: String) {
    JPG("JPG", "jpg", "image/jpeg"),
    PNG("PNG", "png", "image/png")
}

enum class ExportResolution(val label: String, val scale: Float) {
    STANDARD("Standard (150 DPI)", 2.0f),
    HIGH("High (220 DPI)", 2.8f),
    ULTRA("Ultra (300 DPI)", 3.5f)
}

enum class OcrLanguage(val label: String, val subtitle: String) {
    ENGLISH("English (Latin)", "On-device ML Kit Latin script recognition"),
    HINDI("Hindi (Devanagari)", "On-device ML Kit Devanagari + Latin recognition")
}

enum class DocumentSortOrder(val label: String) {
    DATE_NEWEST("Newest First"),
    DATE_OLDEST("Oldest First"),
    NAME_ASC("Name (A-Z)"),
    SIZE_DESC("Largest Size")
}

enum class DocumentCategoryTab(val label: String) {
    ALL("All"),
    RECENT("Recent"),
    STARRED("Starred"),
    FOLDERS("Folders"),
    SCANNED("Scanned"),
    IMPORTED("Imported"),
    EXPORTED("Exported")
}

enum class DocumentTypeFilter(val label: String) {
    ALL("All Types"),
    PDF("PDFs"),
    IMAGES("Images")
}

data class NormalizedQuad(
    val topLeftX: Float = 0.06f,
    val topLeftY: Float = 0.06f,
    val topRightX: Float = 0.94f,
    val topRightY: Float = 0.06f,
    val bottomRightX: Float = 0.94f,
    val bottomRightY: Float = 0.94f,
    val bottomLeftX: Float = 0.06f,
    val bottomLeftY: Float = 0.94f
) {
    fun isFullFrame(): Boolean =
        topLeftX <= 0.01f && topLeftY <= 0.01f &&
            topRightX >= 0.99f && topRightY <= 0.01f &&
            bottomRightX >= 0.99f && bottomRightY >= 0.99f &&
            bottomLeftX <= 0.01f && bottomLeftY >= 0.99f

    companion object {
        val Full = NormalizedQuad(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f)
    }
}

data class PageEditParams(
    val rotationDegrees: Int = 0,
    val straightenAngle: Float = 0f,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val brightness: Float = 0f,     // -100f..100f
    val contrast: Float = 1f,       // 0.5f..2.0f
    val saturation: Float = 1f,     // 0f..2.0f
    val filter: ScanFilter = ScanFilter.ORIGINAL,
    val cropQuad: NormalizedQuad = NormalizedQuad.Full
)

data class WorkingPage(
    val id: String = UUID.randomUUID().toString(),
    val originalPath: String,
    val renderedPath: String = originalPath,
    val editParams: PageEditParams = PageEditParams(),
    val sourceType: String = DocumentSource.SCANNED
)

data class PdfAnnotation(
    val pageIndex: Int,
    val text: String,
    val normalizedX: Float = 0.08f,
    val normalizedY: Float = 0.12f,
    val fontSizeSp: Float = 16f,
    val colorInt: Int = 0xFFDB2777.toInt()
)

data class PdfConfig(
    val fileName: String = "",
    val pageSize: PageSizeOption = PageSizeOption.A4,
    val orientation: OrientationOption = OrientationOption.AUTO,
    val margins: MarginOption = MarginOption.SMALL,
    val imageQuality: ImageQualityOption = ImageQualityOption.HIGH,
    val showPageNumbers: Boolean = false,
    val pageNumberPosition: PageNumberPosition = PageNumberPosition.CENTER,
    val addWhiteBorders: Boolean = false,
    val grayscaleConversion: Boolean = false,
    val background: PageBackgroundOption = PageBackgroundOption.WHITE,
    val imageFitMode: ImageFitMode = ImageFitMode.FIT,
    val watermarkText: String = "",
    val annotations: List<PdfAnnotation> = emptyList()
)

data class UserPreferences(
    val themeMode: AppThemeMode = AppThemeMode.LIGHT,
    val accentPreset: PinkAccentPreset = PinkAccentPreset.SIGNATURE_PINK,
    val defaultPageSize: PageSizeOption = PageSizeOption.A4,
    val defaultOrientation: OrientationOption = OrientationOption.AUTO,
    val defaultImageQuality: ImageQualityOption = ImageQualityOption.HIGH,
    val autoSaveToLibrary: Boolean = true,
    val defaultOcrLanguage: OcrLanguage = OcrLanguage.ENGLISH
)

data class StorageStats(
    val documentsBytes: Long = 0L,
    val thumbnailsBytes: Long = 0L,
    val tempCacheBytes: Long = 0L,
    val documentCount: Int = 0
) {
    val totalBytes: Long get() = documentsBytes + thumbnailsBytes + tempCacheBytes
}
