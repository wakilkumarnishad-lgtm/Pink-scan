package com.example.data.local

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.model.DocumentEntity
import com.example.data.model.DocumentFileType
import com.example.data.model.DocumentSource
import com.example.data.model.FolderEntity
import com.example.data.model.StorageStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class DocumentRepository(
    private val context: Context,
    private val documentDao: DocumentDao,
    private val folderDao: FolderDao
) {
    val documentsDir: File
        get() = File(context.filesDir, "documents").apply { mkdirs() }

    val thumbnailsDir: File
        get() = File(context.filesDir, "thumbnails").apply { mkdirs() }

    val workspaceDir: File
        get() = File(context.filesDir, "workspace").apply { mkdirs() }

    val exportsCacheDir: File
        get() = File(context.cacheDir, "exports").apply { mkdirs() }

    val allDocuments: Flow<List<DocumentEntity>> = documentDao.observeAllDocuments()
    val allFolders: Flow<List<FolderEntity>> = folderDao.observeAllFolders()

    fun observeDocument(id: Long): Flow<DocumentEntity?> = documentDao.observeById(id)

    suspend fun getDocumentById(id: Long): DocumentEntity? = documentDao.getById(id)

    suspend fun createDocumentFile(extension: String, prefix: String = "pinkscan"): File =
        withContext(Dispatchers.IO) {
            File(documentsDir, "${prefix}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.$extension")
        }

    suspend fun createThumbnailFile(): File = withContext(Dispatchers.IO) {
        File(thumbnailsDir, "thumb_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg")
    }

    suspend fun createWorkspaceImageFile(extension: String = "jpg"): File = withContext(Dispatchers.IO) {
        File(workspaceDir, "page_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.$extension")
    }

    suspend fun copyUriToFile(uri: Uri, targetFile: File): File = withContext(Dispatchers.IO) {
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(targetFile).use { output ->
                input.copyTo(output)
            }
        } ?: error("Unable to read selected file.")
        targetFile
    }

    fun resolveDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (cursor.moveToFirst() && nameIdx >= 0) cursor.getString(nameIdx) else null
                }
        }.getOrNull()
    }

    suspend fun insertDocument(
        title: String,
        file: File,
        thumbnailFile: File?,
        mimeType: String,
        fileType: String,
        sourceType: String,
        pageCount: Int,
        folderId: Long? = null
    ): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val entity = DocumentEntity(
            title = title.trim().ifEmpty { "PinkScan Document" },
            filePath = file.absolutePath,
            thumbnailPath = thumbnailFile?.absolutePath,
            mimeType = mimeType,
            fileType = fileType,
            sourceType = sourceType,
            pageCount = pageCount.coerceAtLeast(1),
            sizeBytes = file.length(),
            folderId = folderId,
            createdAt = now,
            updatedAt = now
        )
        documentDao.insert(entity)
    }

    suspend fun renameDocument(id: Long, newTitle: String) {
        val trimmed = newTitle.trim()
        if (trimmed.isNotEmpty()) {
            documentDao.rename(id, trimmed, System.currentTimeMillis())
        }
    }

    suspend fun toggleStar(doc: DocumentEntity) {
        documentDao.setStarred(doc.id, !doc.isStarred, System.currentTimeMillis())
    }

    suspend fun moveDocumentToFolder(id: Long, folderId: Long?) {
        documentDao.moveToFolder(id, folderId, System.currentTimeMillis())
    }

    suspend fun markExported(id: Long) {
        documentDao.markExported(id, System.currentTimeMillis())
    }

    suspend fun duplicateDocument(doc: DocumentEntity): Long? = withContext(Dispatchers.IO) {
        val src = File(doc.filePath)
        if (!src.exists()) return@withContext null
        val ext = src.extension.ifBlank { if (doc.fileType == DocumentFileType.PDF) "pdf" else "jpg" }
        val dst = createDocumentFile(ext, "copy")
        src.copyTo(dst, overwrite = true)

        val thumbDst = doc.thumbnailPath?.let { File(it) }?.takeIf { it.exists() }?.let { thumbSrc ->
            createThumbnailFile().also { thumbSrc.copyTo(it, overwrite = true) }
        }

        insertDocument(
            title = "${doc.title} (Copy)",
            file = dst,
            thumbnailFile = thumbDst,
            mimeType = doc.mimeType,
            fileType = doc.fileType,
            sourceType = doc.sourceType,
            pageCount = doc.pageCount,
            folderId = doc.folderId
        )
    }

    suspend fun deleteDocument(doc: DocumentEntity) = withContext(Dispatchers.IO) {
        runCatching { File(doc.filePath).delete() }
        doc.thumbnailPath?.let { runCatching { File(it).delete() } }
        documentDao.deleteById(doc.id)
    }

    suspend fun deleteDocuments(docs: List<DocumentEntity>) = withContext(Dispatchers.IO) {
        docs.forEach { doc ->
            runCatching { File(doc.filePath).delete() }
            doc.thumbnailPath?.let { runCatching { File(it).delete() } }
        }
        documentDao.deleteByIds(docs.map { it.id })
    }

    suspend fun createFolder(name: String, colorHex: Long = 0xFFEC4899): Long? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        return folderDao.insert(FolderEntity(name = trimmed, colorHex = colorHex))
    }

    suspend fun renameFolder(id: Long, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isNotEmpty()) {
            folderDao.rename(id, trimmed)
        }
    }

    suspend fun deleteFolder(id: Long) {
        documentDao.clearFolderFromDocuments(id)
        folderDao.deleteById(id)
    }

    suspend fun clearTemporaryFiles(): Long = withContext(Dispatchers.IO) {
        var freed = 0L
        workspaceDir.listFiles()?.forEach { file ->
            freed += file.length()
            file.delete()
        }
        exportsCacheDir.listFiles()?.forEach { file ->
            freed += file.length()
            file.delete()
        }
        freed
    }

    suspend fun clearAllAppData() = withContext(Dispatchers.IO) {
        documentDao.deleteAll()
        folderDao.deleteAll()
        documentsDir.listFiles()?.forEach { it.delete() }
        thumbnailsDir.listFiles()?.forEach { it.delete() }
        workspaceDir.listFiles()?.forEach { it.delete() }
        exportsCacheDir.listFiles()?.forEach { it.delete() }
    }

    suspend fun computeStorageStats(docCount: Int): StorageStats = withContext(Dispatchers.IO) {
        fun dirSize(dir: File): Long =
            dir.listFiles()?.sumOf { if (it.isFile) it.length() else dirSize(it) } ?: 0L

        StorageStats(
            documentsBytes = dirSize(documentsDir),
            thumbnailsBytes = dirSize(thumbnailsDir),
            tempCacheBytes = dirSize(workspaceDir) + dirSize(exportsCacheDir),
            documentCount = docCount
        )
    }

    suspend fun importExternalFile(
        uri: Uri,
        onGenerateThumbnail: suspend (File, String) -> Pair<File?, Int>
    ): DocumentEntity = withContext(Dispatchers.IO) {
        val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
        val displayName = resolveDisplayName(uri) ?: "Imported_${System.currentTimeMillis()}"
        val cleanTitle = displayName.substringBeforeLast('.').ifBlank { displayName }

        val isPdf = mime.contains("pdf", ignoreCase = true) || displayName.endsWith(".pdf", ignoreCase = true)
        val isImage = mime.startsWith("image/", ignoreCase = true) ||
            displayName.lowercase().let {
                it.endsWith(".jpg") || it.endsWith(".jpeg") || it.endsWith(".png") || it.endsWith(".webp")
            }

        if (!isPdf && !isImage) {
            throw IllegalArgumentException("Unsupported file type. Please choose a PDF, JPG, PNG, or WEBP file.")
        }

        val ext = when {
            isPdf -> "pdf"
            mime.contains("png") || displayName.endsWith(".png", ignoreCase = true) -> "png"
            mime.contains("webp") || displayName.endsWith(".webp", ignoreCase = true) -> "webp"
            else -> "jpg"
        }

        val destFile = createDocumentFile(ext, "import")
        copyUriToFile(uri, destFile)

        val resolvedMime = if (isPdf) "application/pdf" else if (ext == "png") "image/png" else if (ext == "webp") "image/webp" else "image/jpeg"
        val (thumbFile, pageCount) = onGenerateThumbnail(destFile, resolvedMime)

        val id = insertDocument(
            title = cleanTitle,
            file = destFile,
            thumbnailFile = thumbFile,
            mimeType = resolvedMime,
            fileType = if (isPdf) DocumentFileType.PDF else DocumentFileType.IMAGE,
            sourceType = DocumentSource.IMPORTED,
            pageCount = pageCount
        )
        documentDao.getById(id) ?: error("Failed to save imported document.")
    }
}
