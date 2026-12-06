package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.CallSplit
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.MergeType
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DocumentEntity
import com.example.data.model.DocumentFileType
import com.example.data.model.FolderEntity
import com.example.data.model.StorageStats
import com.example.engine.FileExportHelper
import com.example.ui.components.DeleteConfirmationDialog
import com.example.ui.components.DocumentListRow
import com.example.ui.components.FeatureGridCard
import com.example.ui.components.FolderPickerDialog
import com.example.ui.components.PinkEmptyState
import com.example.ui.components.PinkScanLogoMark
import com.example.ui.components.RenameDialog

@Composable
fun HomeScreen(
    documents: List<DocumentEntity>,
    folders: List<FolderEntity>,
    storageStats: StorageStats,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onScanDocument: () -> Unit,
    onImagesToPdf: () -> Unit,
    onCreatePdf: () -> Unit,
    onImportFiles: () -> Unit,
    onOpenMerge: () -> Unit,
    onOpenSplit: () -> Unit,
    onOpenCompress: () -> Unit,
    onEditImage: () -> Unit,
    onOpenOcr: () -> Unit,
    onOpenPdfToImages: () -> Unit,
    onOrganizeFiles: () -> Unit,
    onOpenDocument: (DocumentEntity) -> Unit,
    onEditDocument: (DocumentEntity) -> Unit,
    onToggleStar: (DocumentEntity) -> Unit,
    onRenameDocument: (Long, String) -> Unit,
    onMoveDocument: (Long, Long?) -> Unit,
    onCreateFolder: (String) -> Unit,
    onDuplicateDocument: (DocumentEntity) -> Unit,
    onShareDocument: (DocumentEntity) -> Unit,
    onExportDocument: (DocumentEntity) -> Unit,
    onDeleteDocument: (DocumentEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val filteredRecent = remember(documents, searchQuery) {
        val base = if (searchQuery.isBlank()) documents
        else documents.filter { it.title.contains(searchQuery.trim(), ignoreCase = true) }
        base.take(8)
    }

    var docToRename by remember { mutableStateOf<DocumentEntity?>(null) }
    var docToMove by remember { mutableStateOf<DocumentEntity?>(null) }
    var docToDelete by remember { mutableStateOf<DocumentEntity?>(null) }
    var showCreateFolder by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PinkScanLogoMark()
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("home_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Open settings",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Greeting & Search
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "What would you like to create today?",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Search your PDFs, scans, and images...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = "Search",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedBorderColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_search_input")
                )
            }
        }

        // Hero Banner Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .testTag("home_hero_card"),
                shape = RoundedCornerShape(24.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_scanner_1796550725386),
                        contentDescription = "PinkScan Studio Banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xE8DB2777),
                                        Color(0xB8EC4899),
                                        Color(0x50EC4899)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(
                            color = Color.White.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = if (documents.isEmpty()) "100% On-Device • Private PDF Studio"
                                else "${documents.size} Local File${if (documents.size == 1) "" else "s"} • ${FileExportHelper.formatFileSize(storageStats.documentsBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Scan & Craft Crisp PDFs",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Multi-page camera capture, perspective crop, filters & OCR.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.92f)
                            )
                        }

                        Button(
                            onClick = onScanDocument,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = Color(0xFFDB2777)
                            ),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("hero_scan_cta")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CameraAlt,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Start Scanning", fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // 4 Primary Action Cards
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Quick Actions",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MainActionCard(
                        title = "Scan Document",
                        subtitle = "Camera capture",
                        icon = Icons.Outlined.DocumentScanner,
                        isPrimary = true,
                        onClick = onScanDocument,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("action_scan_document")
                    )
                    MainActionCard(
                        title = "Images to PDF",
                        subtitle = "Pick from gallery",
                        icon = Icons.Outlined.PhotoLibrary,
                        isPrimary = false,
                        onClick = onImagesToPdf,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("action_images_to_pdf")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MainActionCard(
                        title = "Create PDF",
                        subtitle = "Custom layout",
                        icon = Icons.Outlined.NoteAdd,
                        isPrimary = false,
                        onClick = onCreatePdf,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("action_create_pdf")
                    )
                    MainActionCard(
                        title = "Import Files",
                        subtitle = "PDF or images",
                        icon = Icons.Outlined.UploadFile,
                        isPrimary = false,
                        onClick = onImportFiles,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("action_import_files")
                    )
                }
            }
        }

        // 8 Feature Cards (2 columns x 4 rows)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "PDF & Document Tools",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FeatureGridCard(
                        title = "Merge PDF",
                        subtitle = "Combine multiple PDFs",
                        icon = Icons.Outlined.MergeType,
                        onClick = onOpenMerge,
                        modifier = Modifier.weight(1f).testTag("feature_merge_pdf")
                    )
                    FeatureGridCard(
                        title = "Split PDF",
                        subtitle = "Extract page ranges",
                        icon = Icons.Outlined.CallSplit,
                        onClick = onOpenSplit,
                        modifier = Modifier.weight(1f).testTag("feature_split_pdf")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FeatureGridCard(
                        title = "Compress PDF",
                        subtitle = "Optimize file size",
                        icon = Icons.Outlined.Compress,
                        onClick = onOpenCompress,
                        modifier = Modifier.weight(1f).testTag("feature_compress_pdf")
                    )
                    FeatureGridCard(
                        title = "Edit Image",
                        subtitle = "Crop, filter & enhance",
                        icon = Icons.Outlined.AutoFixHigh,
                        onClick = onEditImage,
                        modifier = Modifier.weight(1f).testTag("feature_edit_image")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FeatureGridCard(
                        title = "Extract Text (OCR)",
                        subtitle = "English & Hindi offline",
                        icon = Icons.Outlined.TextFields,
                        onClick = onOpenOcr,
                        modifier = Modifier.weight(1f).testTag("feature_ocr")
                    )
                    FeatureGridCard(
                        title = "PDF to Images",
                        subtitle = "Save pages as JPG/PNG",
                        icon = Icons.Outlined.Collections,
                        onClick = onOpenPdfToImages,
                        modifier = Modifier.weight(1f).testTag("feature_pdf_to_images")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FeatureGridCard(
                        title = "Image to PDF",
                        subtitle = "Arrange & convert",
                        icon = Icons.Outlined.PictureAsPdf,
                        onClick = onImagesToPdf,
                        modifier = Modifier.weight(1f).testTag("feature_image_to_pdf")
                    )
                    FeatureGridCard(
                        title = "Organize Files",
                        subtitle = "Folders & favorites",
                        icon = Icons.Outlined.FolderOpen,
                        onClick = onOrganizeFiles,
                        modifier = Modifier.weight(1f).testTag("feature_organize_files")
                    )
                }
            }
        }

        // Recent Documents Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (searchQuery.isBlank()) "Recent Documents" else "Matching Documents",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (documents.isNotEmpty()) {
                    TextButton(onClick = onOrganizeFiles) {
                        Text("See All")
                    }
                }
            }
        }

        if (filteredRecent.isEmpty()) {
            item {
                PinkEmptyState(
                    title = if (searchQuery.isBlank()) "No documents yet" else "No matching documents",
                    subtitle = if (searchQuery.isBlank())
                        "Scan a physical document with your camera or pick photos from your gallery to build your first multi-page PDF."
                    else "Try a different keyword or import a new document.",
                    actionLabel = if (searchQuery.isBlank()) "Create First PDF" else "Clear Search",
                    onAction = if (searchQuery.isBlank()) onImagesToPdf else { { onSearchQueryChange("") } }
                )
            }
        } else {
            items(filteredRecent, key = { it.id }) { doc ->
                DocumentListRow(
                    doc = doc,
                    onClick = { onOpenDocument(doc) },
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

        item { Spacer(Modifier.height(12.dp)) }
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
            onCreateNewFolder = { showCreateFolder = true },
            onSelectFolder = { folderId ->
                onMoveDocument(target.id, folderId)
                docToMove = null
            }
        )
    }

    if (showCreateFolder) {
        RenameDialog(
            title = "Create Folder",
            initialValue = "",
            onDismiss = { showCreateFolder = false },
            onConfirm = { name ->
                onCreateFolder(name)
                showCreateFolder = false
            }
        )
    }

    docToDelete?.let { target ->
        DeleteConfirmationDialog(
            title = "Delete Document?",
            message = "Permanently remove \"${target.title}\" from PinkScan? This action cannot be undone.",
            onDismiss = { docToDelete = null },
            onConfirm = {
                onDeleteDocument(target)
                docToDelete = null
            }
        )
    }
}

@Composable
private fun MainActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    isPrimary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isPrimary) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.surface
        ),
        border = if (isPrimary) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (isPrimary) Color.White.copy(alpha = 0.22f)
                        else MaterialTheme.colorScheme.primaryContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (isPrimary) Color.White else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isPrimary) Color.White else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isPrimary) Color.White.copy(alpha = 0.86f)
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}
