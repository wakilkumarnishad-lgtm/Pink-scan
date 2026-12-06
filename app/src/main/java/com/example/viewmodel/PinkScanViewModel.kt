package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.DocumentRepository
import com.example.data.local.PinkScanDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.model.AppThemeMode
import com.example.data.model.CompressionLevel
import com.example.data.model.DocumentEntity
import com.example.data.model.DocumentFileType
import com.example.data.model.DocumentSource
import com.example.data.model.ExportImageFormat
import com.example.data.model.ExportResolution
import com.example.data.model.FolderEntity
import com.example.data.model.ImageQualityOption
import com.example.data.model.OcrLanguage
import com.example.data.model.OrientationOption
import com.example.data.model.PageEditParams
import com.example.data.model.PageSizeOption
import com.example.data.model.PdfAnnotation
import com.example.data.model.PdfConfig
import com.example.data.model.PinkAccentPreset
import com.example.data.model.StorageStats
import com.example.data.model.UserPreferences
import com.example.data.model.WorkingPage
import com.example.engine.FileExportHelper
import com.example.engine.ImageProcessor
import com.example.engine.OcrEngine
import com.example.engine.PdfEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class ProcessingUiState(
    val isProcessing: Boolean = false,
    val progress: Float = 0f,
    val message: String = ""
)

data class OcrUiState(
    val sourceLabel: String = "",
    val sourceFilePath: String? = null,
    val isPdf: Boolean = false,
    val language: OcrLanguage = OcrLanguage.ENGLISH,
    val extractedText: String = "",
    val hasRun: Boolean = false,
    val error: String? = null
)

data class CompressToolUiState(
    val selectedDoc: DocumentEntity? = null,
    val level: CompressionLevel = CompressionLevel.MEDIUM,
    val originalBytes: Long? = null,
    val compressedBytes: Long? = null,
    val savedDocumentId: Long? = null
)

data class PdfEditorUiState(
    val sourceDoc: DocumentEntity? = null,
    val pages: List<WorkingPage> = emptyList(),
    val selectedForExtract: Set<String> = emptySet(),
    val annotations: List<PdfAnnotation> = emptyList(),
    val watermarkText: String = "",
    val showPageNumbers: Boolean = false,
    val isLoaded: Boolean = false
)

class PinkScanViewModel(application: Application) : AndroidViewModel(application) {

    private val db = PinkScanDatabase.getInstance(application)
    val repository = DocumentRepository(application, db.documentDao(), db.folderDao())
    private val preferencesRepo = PreferencesRepository(application)

    val documents: StateFlow<List<DocumentEntity>> = repository.allDocuments.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val folders: StateFlow<List<FolderEntity>> = repository.allFolders.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val preferences: StateFlow<UserPreferences> = preferencesRepo.preferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserPreferences()
    )

    private val _storageStats = MutableStateFlow(StorageStats())
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    private val _processing = MutableStateFlow(ProcessingUiState())
    val processing: StateFlow<ProcessingUiState> = _processing.asStateFlow()

    private val _workingPages = MutableStateFlow<List<WorkingPage>>(emptyList())
    val workingPages: StateFlow<List<WorkingPage>> = _workingPages.asStateFlow()

    private val _editingPageId = MutableStateFlow<String?>(null)
    val editingPageId: StateFlow<String?> = _editingPageId.asStateFlow()

    private val _editingLibraryImageDoc = MutableStateFlow<DocumentEntity?>(null)
    val editingLibraryImageDoc: StateFlow<DocumentEntity?> = _editingLibraryImageDoc.asStateFlow()

    private val _pdfConfig = MutableStateFlow(PdfConfig(fileName = FileExportHelper.defaultPdfFileName()))
    val pdfConfig: StateFlow<PdfConfig> = _pdfConfig.asStateFlow()

    private val _ocrState = MutableStateFlow(OcrUiState())
    val ocrState: StateFlow<OcrUiState> = _ocrState.asStateFlow()

    private val _compressState = MutableStateFlow(CompressToolUiState())
    val compressState: StateFlow<CompressToolUiState> = _compressState.asStateFlow()

    private val _pdfToImagesOutput = MutableStateFlow<List<DocumentEntity>>(emptyList())
    val pdfToImagesOutput: StateFlow<List<DocumentEntity>> = _pdfToImagesOutput.asStateFlow()

    private val _pdfEditorState = MutableStateFlow(PdfEditorUiState())
    val pdfEditorState: StateFlow<PdfEditorUiState> = _pdfEditorState.asStateFlow()

    private val _snackbar = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbar: SharedFlow<String> = _snackbar.asSharedFlow()

    private val _homeSearchQuery = MutableStateFlow("")
    val homeSearchQuery: StateFlow<String> = _homeSearchQuery.asStateFlow()

    init {
        viewModelScope.launch {
            documents.collect { list ->
                refreshStorageStats(list.size)
            }
        }
        viewModelScope.launch {
            preferences.collect { prefs ->
                _ocrState.update { if (!it.hasRun) it.copy(language = prefs.defaultOcrLanguage) else it }
            }
        }
    }

    fun emitMessage(msg: String) {
        _snackbar.tryEmit(msg)
    }

    fun setHomeSearchQuery(query: String) {
        _homeSearchQuery.value = query
    }

    fun refreshStorageStats(docCount: Int = documents.value.size) {
        viewModelScope.launch {
            _storageStats.value = repository.computeStorageStats(docCount)
        }
    }

    private fun startProcessing(message: String) {
        _processing.value = ProcessingUiState(isProcessing = true, progress = 0.05f, message = message)
    }

    private fun updateProgress(progress: Float, message: String) {
        _processing.value = ProcessingUiState(isProcessing = true, progress = progress.coerceIn(0f, 1f), message = message)
    }

    private fun stopProcessing() {
        _processing.value = ProcessingUiState(isProcessing = false, progress = 0f, message = "")
    }

    // --- Workspace / Gallery / Scanner Page Management ---

    fun clearWorkingPages() {
        _workingPages.value = emptyList()
        _editingPageId.value = null
        _editingLibraryImageDoc.value = null
    }

    fun preparePdfConfigFromDefaults() {
        val prefs = preferences.value
        _pdfConfig.value = PdfConfig(
            fileName = FileExportHelper.defaultPdfFileName("PinkScan"),
            pageSize = prefs.defaultPageSize,
            orientation = prefs.defaultOrientation,
            imageQuality = prefs.defaultImageQuality
        )
    }

    fun updatePdfConfig(transform: (PdfConfig) -> PdfConfig) {
        _pdfConfig.update(transform)
    }

    fun addGalleryImages(uris: List<Uri>, onAdded: () -> Unit = {}) {
        if (uris.isEmpty() || _processing.value.isProcessing) return
        viewModelScope.launch {
            startProcessing("Importing ${uris.size} image(s)...")
            try {
                val addedPages = mutableListOf<WorkingPage>()
                uris.forEachIndexed { idx, uri ->
                    updateProgress((idx + 1f) / uris.size, "Loading image ${idx + 1} of ${uris.size}...")
                    val file = repository.createWorkspaceImageFile("jpg")
                    repository.copyUriToFile(uri, file)
                    addedPages.add(
                        WorkingPage(
                            originalPath = file.absolutePath,
                            renderedPath = file.absolutePath,
                            sourceType = DocumentSource.IMPORTED
                        )
                    )
                }
                _workingPages.update { it + addedPages }
                emitMessage("Added ${addedPages.size} image(s)")
                onAdded()
            } catch (e: Exception) {
                emitMessage(e.localizedMessage ?: "Failed to load selected images.")
            } finally {
                stopProcessing()
            }
        }
    }

    fun addScannedPageFile(file: File, params: PageEditParams = PageEditParams(), onDone: () -> Unit = {}) {
        viewModelScope.launch {
            startProcessing("Processing scanned page...")
            try {
                val rendered = if (params != PageEditParams()) {
                    val out = repository.createWorkspaceImageFile("jpg")
                    ImageProcessor.renderEditedPageToFile(file, params, out)
                } else {
                    file
                }
                _workingPages.update { current ->
                    current + WorkingPage(
                        originalPath = file.absolutePath,
                        renderedPath = rendered.absolutePath,
                        editParams = params,
                        sourceType = DocumentSource.SCANNED
                    )
                }
                emitMessage("Page added to scan session")
                onDone()
            } catch (e: Exception) {
                emitMessage(e.localizedMessage ?: "Failed to process scanned page.")
            } finally {
                stopProcessing()
            }
        }
    }

    fun removeWorkingPage(pageId: String) {
        _workingPages.update { it.filterNot { p -> p.id == pageId } }
    }

    fun moveWorkingPage(fromIndex: Int, toIndex: Int) {
        _workingPages.update { current ->
            if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) {
                current
            } else {
                current.toMutableList().apply {
                    val item = removeAt(fromIndex)
                    add(toIndex, item)
                }
            }
        }
    }

    fun quickRotateWorkingPage(pageId: String, deltaDegrees: Int = 90) {
        val page = _workingPages.value.firstOrNull { it.id == pageId } ?: return
        if (_processing.value.isProcessing) return
        viewModelScope.launch {
            startProcessing("Rotating image...")
            try {
                val newParams = page.editParams.copy(
                    rotationDegrees = (page.editParams.rotationDegrees + deltaDegrees + 360) % 360
                )
                val out = repository.createWorkspaceImageFile("jpg")
                ImageProcessor.renderEditedPageToFile(File(page.originalPath), newParams, out)
                _workingPages.update { list ->
                    list.map {
                        if (it.id == pageId) it.copy(renderedPath = out.absolutePath, editParams = newParams)
                        else it
                    }
                }
            } catch (e: Exception) {
                emitMessage(e.localizedMessage ?: "Failed to rotate page.")
            } finally {
                stopProcessing()
            }
        }
    }

    fun startEditingWorkingPage(pageId: String) {
        _editingLibraryImageDoc.value = null
        _editingPageId.value = pageId
    }

    fun startEditingStandaloneImage(doc: DocumentEntity) {
        _editingPageId.value = null
        _editingLibraryImageDoc.value = doc
    }

    fun startEditingStandaloneUri(uri: Uri, onReady: () -> Unit) {
        if (_processing.value.isProcessing) return
        viewModelScope.launch {
            startProcessing("Opening image in editor...")
            try {
                val imported = repository.importExternalFile(uri) { file, _ ->
                    val thumb = ImageProcessor.saveThumbnailFromImageFile(file, repository.createThumbnailFile())
                    thumb to 1
                }
                _editingPageId.value = null
                _editingLibraryImageDoc.value = imported
                onReady()
            } catch (e: Exception) {
                emitMessage(e.localizedMessage ?: "Unable to open image.")
            } finally {
                stopProcessing()
            }
        }
    }

    fun saveEditedImage(params: PageEditParams, onSaved: () -> Unit) {
        if (_processing.value.isProcessing) return
        val workingId = _editingPageId.value
        val libraryDoc = _editingLibraryImageDoc.value

        viewModelScope.launch {
            startProcessing("Applying edits...")
            try {
                if (workingId != null) {
                    val page = _workingPages.value.firstOrNull { it.id == workingId }
                        ?: error("Working page no longer available.")
                    val out = repository.createWorkspaceImageFile("jpg")
                    ImageProcessor.renderEditedPageToFile(File(page.originalPath), params, out)
                    _workingPages.update { list ->
                        list.map {
                            if (it.id == workingId) it.copy(renderedPath = out.absolutePath, editParams = params)
                            else it
                        }
                    }
                    emitMessage("Edits applied to page")
                    onSaved()
                } else if (libraryDoc != null) {
                    // Always preserve original file by saving an edited copy!
                    val out = repository.createDocumentFile("jpg", "edited")
                    ImageProcessor.renderEditedPageToFile(File(libraryDoc.filePath), params, out)
                    val thumb = ImageProcessor.saveThumbnailFromImageFile(out, repository.createThumbnailFile())
                    repository.insertDocument(
                        title = "${libraryDoc.title} (Edited)",
                        file = out,
                        thumbnailFile = thumb,
                        mimeType = "image/jpeg",
                        fileType = DocumentFileType.IMAGE,
                        sourceType = DocumentSource.TOOL_OUTPUT,
                        pageCount = 1,
                        folderId = libraryDoc.folderId
                    )
                    emitMessage("Saved edited image copy to library")
                    onSaved()
                }
            } catch (e: Exception) {
                emitMessage(e.localizedMessage ?: "Failed to save edited image.")
            } finally {
                stopProcessing()
            }
        }
    }

    // --- Real PDF Generation ---

    fun generatePdfFromWorkspace(onGenerated: (Long) -> Unit) {
        val pages = _workingPages.value
        if (pages.isEmpty()) {
            emitMessage("Please add at least one image before creating a PDF.")
            return
        }
        if (_processing.value.isProcessing) return

        val config = _pdfConfig.value
        val title = config.fileName.trim().ifEmpty { FileExportHelper.defaultPdfFileName("PinkScan") }
        val source = if (pages.any { it.sourceType == DocumentSource.SCANNED }) {
            DocumentSource.SCANNED
        } else {
            DocumentSource.GENERATED
        }

        viewModelScope.launch {
            startProcessing("Preparing PDF...")
            try {
                val outFile = repository.createDocumentFile("pdf", "pdf")
                PdfEngine.generatePdfFromPages(
                    pages = pages,
                    config = config,
                    outputFile = outFile,
                    onProgress = { p, msg -> updateProgress(p, msg) }
                )
                val (thumb, pageCount) = PdfEngine.generatePdfThumbnail(outFile, repository.createThumbnailFile())
                val docId = repository.insertDocument(
                    title = title,
                    file = outFile,
                    thumbnailFile = thumb,
                    mimeType = "application/pdf",
                    fileType = DocumentFileType.PDF,
                    sourceType = source,
                    pageCount = pageCount.coerceAtLeast(pages.size)
                )
                emitMessage("Created \"$title.pdf\" (${FileExportHelper.formatFileSize(outFile.length())})")
                onGenerated(docId)
            } catch (e: Exception) {
                emitMessage(e.localizedMessage ?: "PDF generation failed.")
            } finally {
                stopProcessing()
            }
        }
    }

    // --- Import Files (PDFs & Images) ---

    fun importFiles(uris: List<Uri>, onImported: (DocumentEntity?) -> Unit = {}) {
        if (uris.isEmpty() || _processing.value.isProcessing) return
        viewModelScope.launch {
            startProcessing("Importing ${uris.size} file(s)...")
            try {
                var lastDoc: DocumentEntity? = null
                uris.forEachIndexed { idx, uri ->
                    updateProgress((idx + 1f) / uris.size, "Importing file ${idx + 1} of ${uris.size}...")
                    lastDoc = repository.importExternalFile(uri) { file, mime ->
                        if (mime == "application/pdf") {
                            PdfEngine.generatePdfThumbnail(file, repository.createThumbnailFile())
                        } else {
                            val thumb = ImageProcessor.saveThumbnailFromImageFile(file, repository.createThumbnailFile())
                            thumb to 1
                        }
                    }
                }
                emitMessage("Imported ${uris.size} file(s) into Documents")
                onImported(lastDoc)
            } catch (e: Exception) {
                emitMessage(e.localizedMessage ?: "Import failed. Ensure file is a valid PDF or image.")
            } finally {
                stopProcessing()
            }
        }
    }

    // --- Document & Folder Management ---

    fun renameDocument(id: Long, newTitle: String) {
        viewModelScope.launch {
            repository.renameDocument(id, newTitle)
            emitMessage("Document renamed")
        }
    }

    fun toggleStar(doc: DocumentEntity) {
        viewModelScope.launch {
            repository.toggleStar(doc)
        }
    }

    fun moveDocumentToFolder(docId: Long, folderId: Long?) {
        viewModelScope.launch {
            repository.moveDocumentToFolder(docId, folderId)
            emitMessage(if (folderId == null) "Moved out of folder" else "Moved to folder")
        }
    }

    fun duplicateDocument(doc: DocumentEntity) {
        viewModelScope.launch {
            val id = repository.duplicateDocument(doc)
            if (id != null) emitMessage("Duplicated \"${doc.title}\"")
            else emitMessage("Could not duplicate file — source missing.")
        }
    }

    fun deleteDocument(doc: DocumentEntity) {
        viewModelScope.launch {
            repository.deleteDocument(doc)
            emitMessage("Deleted \"${doc.title}\"")
        }
    }

    fun deleteDocuments(docs: List<DocumentEntity>) {
        if (docs.isEmpty()) return
        viewModelScope.launch {
            repository.deleteDocuments(docs)
            emitMessage("Deleted ${docs.size} document(s)")
        }
    }

    fun markDocumentExported(docId: Long) {
        viewModelScope.launch {
            repository.markExported(docId)
        }
    }

    fun createFolder(name: String) {
        viewModelScope.launch {
            val id = repository.createFolder(name)
            if (id != null) emitMessage("Folder \"$name\" created")
        }
    }

    fun renameFolder(id: Long, newName: String) {
        viewModelScope.launch {
            repository.renameFolder(id, newName)
            emitMessage("Folder renamed")
        }
    }

    fun deleteFolder(id: Long) {
        viewModelScope.launch {
            repository.deleteFolder(id)
            emitMessage("Folder deleted (documents kept in library)")
        }
    }

    // --- PDF TOOLS: Merge, Split, Compress, PDF to Images, OCR ---

    fun mergePdfDocuments(docs: List<DocumentEntity>, outputName: String, onComplete: (Long) -> Unit) {
        if (docs.size < 2) {
            emitMessage("Select at least 2 PDFs to merge.")
            return
        }
        if (_processing.value.isProcessing) return
        viewModelScope.launch {
            startProcessing("Merging ${docs.size} PDFs...")
            try {
                val files = docs.map { File(it.filePath) }
                val outFile = repository.createDocumentFile("pdf", "merged")
                val totalPages = PdfEngine.mergePdfs(files, outFile) { p, msg -> updateProgress(p, msg) }
                val (thumb, _) = PdfEngine.generatePdfThumbnail(outFile, repository.createThumbnailFile())
                val title = outputName.trim().ifEmpty { FileExportHelper.defaultPdfFileName("Merged") }
                val newId = repository.insertDocument(
                    title = title,
                    file = outFile,
                    thumbnailFile = thumb,
                    mimeType = "application/pdf",
                    fileType = DocumentFileType.PDF,
                    sourceType = DocumentSource.TOOL_OUTPUT,
                    pageCount = totalPages
                )
                emitMessage("Merged into \"$title.pdf\" ($totalPages pages)")
                onComplete(newId)
            } catch (e: Exception) {
                emitMessage(e.localizedMessage ?: "Failed to merge PDFs.")
            } finally {
                stopProcessing()
            }
        }
    }

    fun splitPdfExtractRange(
        doc: DocumentEntity,
        rangeText: String,
        outputName: String,
        onComplete: (Long) -> Unit
    ) {
        if (_processing.value.isProcessing) return
        viewModelScope.launch {
            startProcessing("Validating page range...")
            try {
                val file = File(doc.filePath)
                val total = PdfEngine.getPdfPageCount(file)
                val pages = PdfEngine.parsePageRange(rangeText, total)
                if (pages.isEmpty()) {
                    throw IllegalArgumentException("Enter a valid page range between 1 and $total (e.g. 1-2, 4).")
                }
                val outFile = repository.createDocumentFile("pdf", "split")
                val extractedCount = PdfEngine.splitPdfExtract(file, pages, outFile) { p, msg ->
                    updateProgress(p, msg)
                }
                val (thumb, _) = PdfEngine.generatePdfThumbnail(outFile, repository.createThumbnailFile())
                val title = outputName.trim().ifEmpty { "${doc.title}_Pages" }
                val newId = repository.insertDocument(
                    title = title,
                    file = outFile,
                    thumbnailFile = thumb,
                    mimeType = "application/pdf",
                    fileType = DocumentFileType.PDF,
                    sourceType = DocumentSource.TOOL_OUTPUT,
                    pageCount = extractedCount
                )
                emitMessage("Extracted $extractedCount page(s) to \"$title.pdf\"")
                onComplete(newId)
            } catch (e: Exception) {
                emitMessage(e.localizedMessage ?: "Split PDF failed.")
            } finally {
                stopProcessing()
            }
        }
    }

    fun splitPdfIntoIndividualFiles(doc: DocumentEntity, onComplete: (Int) -> Unit) {
        if (_processing.value.isProcessing) return
        viewModelScope.launch {
            startProcessing("Splitting into individual PDFs...")
            try {
                val file = File(doc.filePath)
                val total = PdfEngine.getPdfPageCount(file)
                if (total <= 1) {
                    throw IllegalArgumentException("This PDF only has 1 page.")
                }
                for (i in 0 until total) {
                    updateProgress(i.toFloat() / total, "Creating page ${i + 1} of $total...")
                    val outFile = repository.createDocumentFile("pdf", "page_${i + 1}")
                    PdfEngine.splitPdfExtract(file, listOf(i), outFile)
                    val (thumb, _) = PdfEngine.generatePdfThumbnail(outFile, repository.createThumbnailFile())
                    repository.insertDocument(
                        title = "${doc.title}_Page_${i + 1}",
                        file = outFile,
                        thumbnailFile = thumb,
                        mimeType = "application/pdf",
                        fileType = DocumentFileType.PDF,
                        sourceType = DocumentSource.TOOL_OUTPUT,
                        pageCount = 1,
                        folderId = doc.folderId
                    )
                }
                emitMessage("Split into $total individual PDF files")
                onComplete(total)
            } catch (e: Exception) {
                emitMessage(e.localizedMessage ?: "Failed to split PDF.")
            } finally {
                stopProcessing()
            }
        }
    }

    fun selectCompressDoc(doc: DocumentEntity?) {
        _compressState.update {
            it.copy(
                selectedDoc = doc,
                originalBytes = doc?.sizeBytes,
                compressedBytes = null,
                savedDocumentId = null
            )
        }
    }

    fun setCompressionLevel(level: CompressionLevel) {
        _compressState.update { it.copy(level = level) }
    }

    fun runCompressPdf() {
        val doc = _compressState.value.selectedDoc ?: return
        if (_processing.value.isProcessing) return
        val level = _compressState.value.level

        viewModelScope.launch {
            startProcessing("Compressing PDF...")
            try {
                val outFile = repository.createDocumentFile("pdf", "compressed")
                val result = PdfEngine.compressPdf(File(doc.filePath), level, outFile) { p, msg ->
                    updateProgress(p, msg)
                }
                val (thumb, _) = PdfEngine.generatePdfThumbnail(outFile, repository.createThumbnailFile())
                val newId = repository.insertDocument(
                    title = "${doc.title} (Compressed)",
                    file = outFile,
                    thumbnailFile = thumb,
                    mimeType = "application/pdf",
                    fileType = DocumentFileType.PDF,
                    sourceType = DocumentSource.TOOL_OUTPUT,
                    pageCount = result.pageCount,
                    folderId = doc.folderId
                )
                _compressState.update {
                    it.copy(
                        originalBytes = result.originalBytes,
                        compressedBytes = result.compressedBytes,
                        savedDocumentId = newId
                    )
                }
                emitMessage(
                    "Compressed: ${FileExportHelper.formatFileSize(result.originalBytes)} → ${FileExportHelper.formatFileSize(result.compressedBytes)}"
                )
            } catch (e: Exception) {
                emitMessage(e.localizedMessage ?: "Compression failed.")
            } finally {
                stopProcessing()
            }
        }
    }

    fun runPdfToImages(
        doc: DocumentEntity,
        format: ExportImageFormat,
        resolution: ExportResolution
    ) {
        if (_processing.value.isProcessing) return
        viewModelScope.launch {
            startProcessing("Converting PDF pages to ${format.label}...")
            try {
                val files = PdfEngine.pdfToImages(
                    sourceFile = File(doc.filePath),
                    format = format,
                    resolution = resolution,
                    createOutputFile = { pageNum ->
                        repository.createDocumentFile(format.extension, "p${pageNum}")
                    },
                    onProgress = { p, msg -> updateProgress(p, msg) }
                )
                val savedEntities = mutableListOf<DocumentEntity>()
                files.forEachIndexed { idx, imgFile ->
                    val thumb = ImageProcessor.saveThumbnailFromImageFile(imgFile, repository.createThumbnailFile())
                    val id = repository.insertDocument(
                        title = "${doc.title}_Page_${idx + 1}",
                        file = imgFile,
                        thumbnailFile = thumb,
                        mimeType = format.mimeType,
                        fileType = DocumentFileType.IMAGE,
                        sourceType = DocumentSource.TOOL_OUTPUT,
                        pageCount = 1,
                        folderId = doc.folderId
                    )
                    repository.getDocumentById(id)?.let { savedEntities.add(it) }
                }
                _pdfToImagesOutput.value = savedEntities
                emitMessage("Converted ${savedEntities.size} page(s) to ${format.label}")
            } catch (e: Exception) {
                emitMessage(e.localizedMessage ?: "PDF to Images conversion failed.")
            } finally {
                stopProcessing()
            }
        }
    }

    // --- OCR ---

    fun selectOcrDocument(doc: DocumentEntity) {
        _ocrState.update {
            it.copy(
                sourceLabel = doc.title,
                sourceFilePath = doc.filePath,
                isPdf = doc.fileType == DocumentFileType.PDF,
                error = null
            )
        }
    }

    fun selectOcrExternalUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val name = repository.resolveDisplayName(uri) ?: "Selected Document"
                val mime = getApplication<Application>().contentResolver.getType(uri) ?: ""
                val isPdf = mime.contains("pdf", ignoreCase = true) || name.endsWith(".pdf", ignoreCase = true)
                val temp = repository.createWorkspaceImageFile(if (isPdf) "pdf" else "jpg")
                repository.copyUriToFile(uri, temp)
                _ocrState.update {
                    it.copy(
                        sourceLabel = name,
                        sourceFilePath = temp.absolutePath,
                        isPdf = isPdf,
                        error = null
                    )
                }
            } catch (e: Exception) {
                emitMessage(e.localizedMessage ?: "Could not load file for OCR.")
            }
        }
    }

    fun setOcrLanguage(language: OcrLanguage) {
        _ocrState.update { it.copy(language = language) }
    }

    fun updateOcrExtractedText(text: String) {
        _ocrState.update { it.copy(extractedText = text) }
    }

    fun runOcrExtraction() {
        val state = _ocrState.value
        val path = state.sourceFilePath
        if (path == null) {
            emitMessage("Please choose an image or PDF first.")
            return
        }
        if (_processing.value.isProcessing) return

        viewModelScope.launch {
            startProcessing("Starting on-device OCR...")
            try {
                val file = File(path)
                val text = if (state.isPdf) {
                    OcrEngine.extractTextFromPdf(file, state.language) { p, msg -> updateProgress(p, msg) }
                } else {
                    OcrEngine.extractTextFromImage(file, state.language) { p, msg -> updateProgress(p, msg) }
                }
                _ocrState.update {
                    it.copy(
                        extractedText = text,
                        hasRun = true,
                        error = if (text.isBlank()) "No readable text was detected in this document." else null
                    )
                }
                if (text.isNotBlank()) {
                    emitMessage("Extracted ${text.length} characters on-device")
                }
            } catch (e: Exception) {
                val errMsg = e.localizedMessage ?: "OCR failed. Please try a clearer image."
                _ocrState.update { it.copy(error = errMsg, hasRun = true) }
                emitMessage(errMsg)
            } finally {
                stopProcessing()
            }
        }
    }

    // --- PDF Editor (Preserves original; saves edited copy) ---

    fun loadPdfForEditing(docId: Long) {
        if (_processing.value.isProcessing) return
        viewModelScope.launch {
            startProcessing("Opening PDF pages for editing...")
            try {
                val doc = repository.getDocumentById(docId) ?: error("Document not found.")
                val pdfFile = File(doc.filePath)
                val images = PdfEngine.pdfToImages(
                    sourceFile = pdfFile,
                    format = ExportImageFormat.JPG,
                    resolution = ExportResolution.STANDARD,
                    createOutputFile = { pageNum -> repository.createWorkspaceImageFile("jpg") },
                    onProgress = { p, msg -> updateProgress(p, msg) }
                )
                val pages = images.map { f ->
                    WorkingPage(
                        originalPath = f.absolutePath,
                        renderedPath = f.absolutePath,
                        sourceType = DocumentSource.TOOL_OUTPUT
                    )
                }
                _pdfEditorState.value = PdfEditorUiState(
                    sourceDoc = doc,
                    pages = pages,
                    isLoaded = true
                )
            } catch (e: Exception) {
                emitMessage(e.localizedMessage ?: "Unable to open PDF in editor.")
            } finally {
                stopProcessing()
            }
        }
    }

    fun pdfEditorAddImages(uris: List<Uri>) {
        if (uris.isEmpty() || _processing.value.isProcessing) return
        viewModelScope.launch {
            startProcessing("Adding ${uris.size} page(s)...")
            try {
                val newPages = uris.map { uri ->
                    val file = repository.createWorkspaceImageFile("jpg")
                    repository.copyUriToFile(uri, file)
                    WorkingPage(originalPath = file.absolutePath, renderedPath = file.absolutePath)
                }
                _pdfEditorState.update { it.copy(pages = it.pages + newPages) }
                emitMessage("Added ${newPages.size} page(s)")
            } catch (e: Exception) {
                emitMessage(e.localizedMessage ?: "Failed to add pages.")
            } finally {
                stopProcessing()
            }
        }
    }

    fun pdfEditorDeletePage(pageId: String) {
        _pdfEditorState.update { state ->
            state.copy(
                pages = state.pages.filterNot { it.id == pageId },
                selectedForExtract = state.selectedForExtract - pageId
            )
        }
    }

    fun pdfEditorMovePage(fromIndex: Int, toIndex: Int) {
        _pdfEditorState.update { state ->
            if (fromIndex !in state.pages.indices || toIndex !in state.pages.indices || fromIndex == toIndex) {
                state
            } else {
                val updated = state.pages.toMutableList().apply {
                    val item = removeAt(fromIndex)
                    add(toIndex, item)
                }
                state.copy(pages = updated)
            }
        }
    }

    fun pdfEditorRotatePage(pageId: String) {
        val page = _pdfEditorState.value.pages.firstOrNull { it.id == pageId } ?: return
        if (_processing.value.isProcessing) return
        viewModelScope.launch {
            startProcessing("Rotating page...")
            try {
                val newParams = page.editParams.copy(
                    rotationDegrees = (page.editParams.rotationDegrees + 90) % 360
                )
                val out = repository.createWorkspaceImageFile("jpg")
                ImageProcessor.renderEditedPageToFile(File(page.originalPath), newParams, out)
                _pdfEditorState.update { state ->
                    state.copy(
                        pages = state.pages.map {
                            if (it.id == pageId) it.copy(renderedPath = out.absolutePath, editParams = newParams)
                            else it
                        }
                    )
                }
            } catch (e: Exception) {
                emitMessage(e.localizedMessage ?: "Rotation failed.")
            } finally {
                stopProcessing()
            }
        }
    }

    fun pdfEditorToggleExtractSelection(pageId: String) {
        _pdfEditorState.update { state ->
            val set = state.selectedForExtract
            state.copy(selectedForExtract = if (pageId in set) set - pageId else set + pageId)
        }
    }

    fun pdfEditorAddAnnotation(annotation: PdfAnnotation) {
        _pdfEditorState.update { it.copy(annotations = it.annotations + annotation) }
        emitMessage("Added text overlay to page ${annotation.pageIndex + 1}")
    }

    fun pdfEditorRemoveAnnotation(index: Int) {
        _pdfEditorState.update { state ->
            state.copy(annotations = state.annotations.filterIndexed { i, _ -> i != index })
        }
    }

    fun pdfEditorSetWatermark(text: String) {
        _pdfEditorState.update { it.copy(watermarkText = text) }
    }

    fun pdfEditorSetShowPageNumbers(show: Boolean) {
        _pdfEditorState.update { it.copy(showPageNumbers = show) }
    }

    fun saveEditedPdfCopy(extractOnlySelected: Boolean = false, onSaved: (Long) -> Unit) {
        val state = _pdfEditorState.value
        val sourceDoc = state.sourceDoc ?: return
        val pagesToSave = if (extractOnlySelected) {
            state.pages.filter { it.id in state.selectedForExtract }
        } else {
            state.pages
        }
        if (pagesToSave.isEmpty()) {
            emitMessage(if (extractOnlySelected) "Select at least one page to extract." else "Add at least one page to save.")
            return
        }
        if (_processing.value.isProcessing) return

        viewModelScope.launch {
            startProcessing(if (extractOnlySelected) "Extracting selected pages..." else "Saving edited PDF copy...")
            try {
                val outFile = repository.createDocumentFile("pdf", "edited")
                val cfg = PdfConfig(
                    fileName = sourceDoc.title,
                    pageSize = PageSizeOption.AUTO,
                    orientation = OrientationOption.AUTO,
                    margins = com.example.data.model.MarginOption.NONE,
                    imageQuality = ImageQualityOption.HIGH,
                    showPageNumbers = state.showPageNumbers,
                    watermarkText = state.watermarkText,
                    annotations = if (extractOnlySelected) emptyList() else state.annotations
                )
                PdfEngine.generatePdfFromPages(pagesToSave, cfg, outFile) { p, msg ->
                    updateProgress(p, msg)
                }
                val (thumb, pageCount) = PdfEngine.generatePdfThumbnail(outFile, repository.createThumbnailFile())
                val suffix = if (extractOnlySelected) "(Extracted)" else "(Edited)"
                val newId = repository.insertDocument(
                    title = "${sourceDoc.title} $suffix",
                    file = outFile,
                    thumbnailFile = thumb,
                    mimeType = "application/pdf",
                    fileType = DocumentFileType.PDF,
                    sourceType = DocumentSource.TOOL_OUTPUT,
                    pageCount = pageCount,
                    folderId = sourceDoc.folderId
                )
                emitMessage("Saved \"${sourceDoc.title} $suffix.pdf\" (original preserved)")
                onSaved(newId)
            } catch (e: Exception) {
                emitMessage(e.localizedMessage ?: "Failed to save edited PDF.")
            } finally {
                stopProcessing()
            }
        }
    }

    // --- Settings Actions ---

    fun setThemeMode(mode: AppThemeMode) = viewModelScope.launch { preferencesRepo.setThemeMode(mode) }
    fun setAccentPreset(preset: PinkAccentPreset) = viewModelScope.launch { preferencesRepo.setAccentPreset(preset) }
    fun setDefaultPageSize(size: PageSizeOption) = viewModelScope.launch { preferencesRepo.setDefaultPageSize(size) }
    fun setDefaultOrientation(o: OrientationOption) = viewModelScope.launch { preferencesRepo.setDefaultOrientation(o) }
    fun setDefaultImageQuality(q: ImageQualityOption) = viewModelScope.launch { preferencesRepo.setDefaultImageQuality(q) }
    fun setAutoSaveToLibrary(enabled: Boolean) = viewModelScope.launch { preferencesRepo.setAutoSaveToLibrary(enabled) }
    fun setDefaultOcrLanguage(lang: OcrLanguage) = viewModelScope.launch { preferencesRepo.setDefaultOcrLanguage(lang) }

    fun clearTemporaryFiles() {
        viewModelScope.launch {
            val freed = repository.clearTemporaryFiles()
            refreshStorageStats()
            emitMessage("Cleared ${FileExportHelper.formatFileSize(freed)} of temporary files")
        }
    }

    fun clearAllLocalData() {
        viewModelScope.launch {
            repository.clearAllAppData()
            clearWorkingPages()
            refreshStorageStats(0)
            emitMessage("All local documents and folders cleared")
        }
    }
}
