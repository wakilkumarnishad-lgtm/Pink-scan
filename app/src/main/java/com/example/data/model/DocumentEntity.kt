package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

object DocumentSource {
    const val SCANNED = "SCANNED"
    const val IMPORTED = "IMPORTED"
    const val GENERATED = "GENERATED"
    const val TOOL_OUTPUT = "TOOL_OUTPUT"
}

object DocumentFileType {
    const val PDF = "PDF"
    const val IMAGE = "IMAGE"
}

@Entity(tableName = "documents")
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val filePath: String,
    val thumbnailPath: String? = null,
    val mimeType: String,
    val fileType: String = DocumentFileType.PDF,
    val sourceType: String = DocumentSource.GENERATED,
    val pageCount: Int = 1,
    val sizeBytes: Long = 0L,
    val folderId: Long? = null,
    val isStarred: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val exportedAt: Long? = null
)
