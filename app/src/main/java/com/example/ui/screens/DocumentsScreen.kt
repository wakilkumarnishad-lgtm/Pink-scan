package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ViewList
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DocumentCategoryTab
import com.example.data.model.DocumentEntity
import com.example.data.model.DocumentFileType
import com.example.data.model.DocumentSortOrder
import com.example.data.model.DocumentSource
import com.example.data.model.DocumentTypeFilter
import com.example.data.model.FolderEntity
import com.example.data.model.StorageStats
import com.example.engine.FileExportHelper
import com.example.ui.components.DeleteConfirmationDialog
import com.example.ui.components.DocumentGridCard
import com.example.ui.components.DocumentListRow
import com.example.ui.components.FolderPickerDialog
import com.example.ui.components.PinkEmptyState
import com.example.ui.components.RenameDialog

@Composable
fun DocumentsScreen(
    documents: List<DocumentEntity>,
    folders: List<FolderEntity>,
    storageStats: StorageStats,
    onOpenDocument: (DocumentEntity) -> Unit,
    onEditDocument: (DocumentEntity) -> Unit,
    onToggleStar: (DocumentEntity) -> Unit,
    onRenameDocument: (Long, String) -> Unit,
    onMoveDocument: (Long, Long?) -> Unit,
    onDuplicateDocument: (DocumentEntity) -> Unit,
    onShareDocument: (DocumentEntity) -> Unit,
    onExportDocument: (DocumentEntity) -> Unit,
    onDeleteDocument: (DocumentEntity) -> Unit,
    onDeleteDocuments: (List<DocumentEntity>) -> Unit,
    onCreateFolder: (String) -> Unit,
    onRenameFolder: (Long, String) -> Unit,
    onDeleteFolder: (Long) -> Unit,
    onScanDocument: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var isGridView by remember { mutableStateOf(false) }
    var sortOrder by remember { mutableStateOf(DocumentSortOrder.DATE_NEWEST) }
    var selectedTab by remember { mutableStateOf(DocumentCategoryTab.ALL) }
    var typeFilter by remember { mutableStateOf(DocumentTypeFilter.ALL) }
    var activeFolderId by remember { mutableStateOf<Long?>(null) }

    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    var sortMenuOpen by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var folderToRename by remember { mutableStateOf<FolderEntity?>(null) }
    var folderToDelete by remember { mutableStateOf<FolderEntity?>(null) }

    var docToRename by remember { mutableStateOf<DocumentEntity?>(null) }
    var docToMove by remember { mutableStateOf<DocumentEntity?>(null) }
    var docToDelete by remember { mutableStateOf<DocumentEntity?>(null) }
    var showBatchDeleteConfirm by remember { mutableStateOf(false) }

    val filteredDocs = remember(documents, searchQuery, sortOrder, selectedTab, typeFilter, activeFolderId) {
        var list = documents

        if (activeFolderId != null) {
            list = list.filter { it.folderId == activeFolderId }
        } else {
            list = when (selectedTab) {
                DocumentCategoryTab.ALL -> list
                DocumentCategoryTab.RECENT -> list.sortedByDescending { it.updatedAt }.take(15)
                DocumentCategoryTab.STARRED -> list.filter { it.isStarred }
                DocumentCategoryTab.FOLDERS -> list
                DocumentCategoryTab.SCANNED -> list.filter { it.sourceType == DocumentSource.SCANNED }
                DocumentCategoryTab.IMPORTED -> list.filter { it.sourceType == DocumentSource.IMPORTED }
                DocumentCategoryTab.EXPORTED -> list.filter { it.exportedAt != null }
            }
        }

        list = when (typeFilter) {
            DocumentTypeFilter.ALL -> list
            DocumentTypeFilter.PDF -> list.filter { it.fileType == DocumentFileType.PDF }
            DocumentTypeFilter.IMAGES -> list.filter { it.fileType == DocumentFileType.IMAGE }
        }

        if (searchQuery.isNotBlank()) {
            val q = searchQuery.trim()
            list = list.filter { it.title.contains(q, ignoreCase = true) }
        }

        when (sortOrder) {
            DocumentSortOrder.DATE_NEWEST -> list.sortedByDescending { it.createdAt }
            DocumentSortOrder.DATE_OLDEST -> list.sortedBy { it.createdAt }
            DocumentSortOrder.NAME_ASC -> list.sortedBy { it.title.lowercase() }
            DocumentSortOrder.SIZE_DESC -> list.sortedByDescending { it.sizeBytes }
        }
    }

    val activeFolder = remember(folders, activeFolderId) { folders.firstOrNull { it.id == activeFolderId } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (activeFolder != null) {
                    IconButton(onClick = { activeFolderId = null }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "All folders")
                    }
                }
                Column {
                    Text(
                        text = activeFolder?.name ?: "Documents",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "${documents.size} files • ${FileExportHelper.formatFileSize(storageStats.documentsBytes)} local",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { showCreateFolderDialog = true },
                    modifier = Modifier.testTag("docs_new_folder_button")
                ) {
                    Icon(Icons.Outlined.CreateNewFolder, contentDescription = "Create folder", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(
                    onClick = {
                        selectionMode = !selectionMode
                        if (!selectionMode) selectedIds = emptySet()
                    },
                    modifier = Modifier.testTag("docs_multiselect_toggle")
                ) {
                    Icon(
                        imageVector = if (selectionMode) Icons.Outlined.Close else Icons.Outlined.CheckBox,
                        contentDescription = "Toggle multi-select",
                        tint = if (selectionMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { isGridView = !isGridView },
                    modifier = Modifier.testTag("docs_view_toggle")
                ) {
                    Icon(
                        imageVector = if (isGridView) Icons.Outlined.ViewList else Icons.Outlined.GridView,
                        contentDescription = "Switch grid or list view"
                    )
                }
                Box {
                    IconButton(
                        onClick = { sortMenuOpen = true },
                        modifier = Modifier.testTag("docs_sort_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort documents")
                    }
                    DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                        DocumentSortOrder.entries.forEach { order ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (order == sortOrder) "✓ ${order.label}" else order.label,
                                        color = if (order == sortOrder) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                onClick = {
                                    sortOrder = order
                                    sortMenuOpen = false
                                }
                            )
                        }
                    }
                }
            }
        }

        // Batch Selection Bar
        if (selectionMode) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${selectedIds.size} selected",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                selectedIds = if (selectedIds.size == filteredDocs.size) emptySet()
                                else filteredDocs.map { it.id }.toSet()
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text(if (selectedIds.size == filteredDocs.size && filteredDocs.isNotEmpty()) "None" else "All")
                        }
                        Button(
                            onClick = { showBatchDeleteConfirm = true },
                            enabled = selectedIds.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("docs_batch_delete_button")
                        ) {
                            Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Delete")
                        }
                    }
                }
            }
        }

        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search documents by filename...") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("docs_search_input")
        )

        // Category Tabs
        if (activeFolder == null) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(DocumentCategoryTab.entries) { tab ->
                    FilterChip(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        label = { Text(tab.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        }

        // File Type Filter Row (hidden in Folders root view)
        if (selectedTab != DocumentCategoryTab.FOLDERS || activeFolder != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DocumentTypeFilter.entries.forEach { tf ->
                    FilterChip(
                        selected = typeFilter == tf,
                        onClick = { typeFilter = tf },
                        label = { Text(tf.label, style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }
        }

        // Main Content Area
        if (selectedTab == DocumentCategoryTab.FOLDERS && activeFolder == null) {
            if (folders.isEmpty()) {
                PinkEmptyState(
                    title = "No folders created yet",
                    subtitle = "Organize receipts, contracts, notes, and IDs into tidy local folders.",
                    actionLabel = "Create First Folder",
                    onAction = { showCreateFolderDialog = true }
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(folders, key = { it.id }) { folder ->
                        val count = documents.count { it.folderId == folder.id }
                        FolderRowCard(
                            folder = folder,
                            fileCount = count,
                            onClick = { activeFolderId = folder.id },
                            onRename = { folderToRename = folder },
                            onDelete = { folderToDelete = folder }
                        )
                    }
                }
            }
        } else if (filteredDocs.isEmpty()) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                PinkEmptyState(
                    title = if (activeFolder != null) "This folder is empty" else "No documents in this view",
                    subtitle = if (activeFolder != null)
                        "Use the 3-dot menu on any document to move it into \"${activeFolder.name}\"."
                    else "Scan a new document or import files from your device to get started.",
                    actionLabel = "Scan Document",
                    onAction = onScanDocument
                )
            }
        } else if (isGridView) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 154.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(filteredDocs, key = { it.id }) { doc ->
                    DocumentGridCard(
                        doc = doc,
                        selectionMode = selectionMode,
                        isSelected = doc.id in selectedIds,
                        onClick = { onOpenDocument(doc) },
                        onToggleSelect = {
                            selectedIds = if (doc.id in selectedIds) selectedIds - doc.id else selectedIds + doc.id
                        },
                        onStar = { onToggleStar(doc) },
                        onRename = { docToRename = doc },
                        onMoveToFolder = { docToMove = doc },
                        onDuplicate = { onDuplicateDocument(doc) },
                        onShare = { onShareDocument(doc) },
                        onExport = { onExportDocument(doc) },
                        onEdit = { onEditDocument(doc) },
                        onDelete = { docToDelete = doc }
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(filteredDocs, key = { it.id }) { doc ->
                    DocumentListRow(
                        doc = doc,
                        selectionMode = selectionMode,
                        isSelected = doc.id in selectedIds,
                        onClick = { onOpenDocument(doc) },
                        onToggleSelect = {
                            selectedIds = if (doc.id in selectedIds) selectedIds - doc.id else selectedIds + doc.id
                        },
                        onStar = { onToggleStar(doc) },
                        onRename = { docToRename = doc },
                        onMoveToFolder = { docToMove = doc },
                        onDuplicate = { onDuplicateDocument(doc) },
                        onShare = { onShareDocument(doc) },
                        onExport = { onExportDocument(doc) },
                        onEdit = { onEditDocument(doc) },
                        onDelete = { docToDelete = doc }
                    )
                }
            }
        }
    }

    if (showCreateFolderDialog) {
        RenameDialog(
            title = "Create Folder",
            initialValue = "",
            onDismiss = { showCreateFolderDialog = false },
            onConfirm = { name ->
                onCreateFolder(name)
                showCreateFolderDialog = false
            }
        )
    }

    folderToRename?.let { folder ->
        RenameDialog(
            title = "Rename Folder",
            initialValue = folder.name,
            onDismiss = { folderToRename = null },
            onConfirm = { newName ->
                onRenameFolder(folder.id, newName)
                folderToRename = null
            }
        )
    }

    folderToDelete?.let { folder ->
        DeleteConfirmationDialog(
            title = "Delete Folder?",
            message = "Delete folder \"${folder.name}\"? Documents inside will remain safely in your main library.",
            onDismiss = { folderToDelete = null },
            onConfirm = {
                onDeleteFolder(folder.id)
                folderToDelete = null
            }
        )
    }

    docToRename?.let { target ->
        RenameDialog(
            title = "Rename Document",
            initialValue = target.title,
            onDismiss = { docToRename = null },
            onConfirm = { newName ->
                onRenameDocument(target.id, newName)
                docToRename = null
            }
        )
    }

    docToMove?.let { target ->
        FolderPickerDialog(
            folders = folders,
            currentFolderId = target.folderId,
            onDismiss = { docToMove = null },
            onCreateNewFolder = { showCreateFolderDialog = true },
            onSelectFolder = { folderId ->
                onMoveDocument(target.id, folderId)
                docToMove = null
            }
        )
    }

    docToDelete?.let { target ->
        DeleteConfirmationDialog(
            title = "Delete Document?",
            message = "Permanently delete \"${target.title}\"?",
            onDismiss = { docToDelete = null },
            onConfirm = {
                onDeleteDocument(target)
                docToDelete = null
            }
        )
    }

    if (showBatchDeleteConfirm) {
        val docsToRemove = documents.filter { it.id in selectedIds }
        DeleteConfirmationDialog(
            title = "Delete ${docsToRemove.size} Documents?",
            message = "This will permanently remove ${docsToRemove.size} selected file(s) from PinkScan.",
            onDismiss = { showBatchDeleteConfirm = false },
            onConfirm = {
                onDeleteDocuments(docsToRemove)
                selectedIds = emptySet()
                selectionMode = false
                showBatchDeleteConfirm = false
            }
        )
    }
}

@Composable
private fun FolderRowCard(
    folder: FolderEntity,
    fileCount: Int,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("folder_row_${folder.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(46.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Folder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$fileCount file${if (fileCount == 1) "" else "s"} • Created ${FileExportHelper.formatShortDate(folder.createdAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Folder options")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("Rename Folder") },
                        leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                        onClick = { menuOpen = false; onRename() }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete Folder", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                        onClick = { menuOpen = false; onDelete() }
                    )
                }
            }
        }
    }
}
