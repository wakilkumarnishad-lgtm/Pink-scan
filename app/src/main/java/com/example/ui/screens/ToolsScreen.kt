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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.CallSplit
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MergeType
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CompressionLevel
import com.example.data.model.DocumentEntity
import com.example.data.model.DocumentFileType
import com.example.engine.FileExportHelper
import com.example.ui.components.FeatureGridCard
import com.example.ui.components.PinkEmptyState
import com.example.viewmodel.CompressToolUiState

@Composable
fun ToolsHubScreen(
    onOpenMerge: () -> Unit,
    onOpenSplit: () -> Unit,
    onOpenCompress: () -> Unit,
    onOpenPdfToImages: () -> Unit,
    onOpenImagesToPdf: () -> Unit,
    onOpenOcr: () -> Unit,
    onEditImage: () -> Unit,
    onImportPdfToEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("PDF Tools", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "Local, fast utilities to merge, split, compress, convert & extract text",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FeatureGridCard(
                    title = "Merge PDF",
                    subtitle = "Combine & reorder multiple PDFs",
                    icon = Icons.Outlined.MergeType,
                    onClick = onOpenMerge,
                    modifier = Modifier.weight(1f).testTag("tools_merge_card")
                )
                FeatureGridCard(
                    title = "Split PDF",
                    subtitle = "Extract ranges or single pages",
                    icon = Icons.Outlined.CallSplit,
                    onClick = onOpenSplit,
                    modifier = Modifier.weight(1f).testTag("tools_split_card")
                )
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FeatureGridCard(
                    title = "Compress PDF",
                    subtitle = "Low, medium & high optimization",
                    icon = Icons.Outlined.Compress,
                    onClick = onOpenCompress,
                    modifier = Modifier.weight(1f).testTag("tools_compress_card")
                )
                FeatureGridCard(
                    title = "PDF to Images",
                    subtitle = "Export pages as JPG or PNG",
                    icon = Icons.Outlined.Collections,
                    onClick = onOpenPdfToImages,
                    modifier = Modifier.weight(1f).testTag("tools_pdf_to_img_card")
                )
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FeatureGridCard(
                    title = "Images to PDF",
                    subtitle = "Arrange photos into a PDF",
                    icon = Icons.Outlined.PictureAsPdf,
                    onClick = onOpenImagesToPdf,
                    modifier = Modifier.weight(1f).testTag("tools_img_to_pdf_card")
                )
                FeatureGridCard(
                    title = "Extract Text (OCR)",
                    subtitle = "On-device English & Hindi OCR",
                    icon = Icons.Outlined.TextFields,
                    onClick = onOpenOcr,
                    modifier = Modifier.weight(1f).testTag("tools_ocr_card")
                )
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FeatureGridCard(
                    title = "Edit Image",
                    subtitle = "Crop, rotate, filters & tone",
                    icon = Icons.Outlined.AutoFixHigh,
                    onClick = onEditImage,
                    modifier = Modifier.weight(1f).testTag("tools_edit_img_card")
                )
                FeatureGridCard(
                    title = "Edit Existing PDF",
                    subtitle = "Reorder, rotate, annotate & mark",
                    icon = Icons.Outlined.EditNote,
                    onClick = onImportPdfToEdit,
                    modifier = Modifier.weight(1f).testTag("tools_edit_pdf_card")
                )
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MergePdfScreen(
    allDocuments: List<DocumentEntity>,
    isBusy: Boolean,
    onImportPdfs: () -> Unit,
    onMerge: (List<DocumentEntity>, String) -> Unit,
    onNavigateBack: () -> Unit
) {
    val pdfDocs = remember(allDocuments) { allDocuments.filter { it.fileType == DocumentFileType.PDF } }
    val selectedOrder = remember { mutableStateListOf<DocumentEntity>() }
    var outputName by remember { mutableStateOf(FileExportHelper.defaultPdfFileName("Merged")) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Merge PDF", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    OutlinedButton(
                        onClick = onImportPdfs,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Import")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 8.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Button(
                    onClick = { onMerge(selectedOrder.toList(), outputName) },
                    enabled = selectedOrder.size >= 2 && !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(16.dp)
                        .height(50.dp)
                        .testTag("merge_execute_button")
                ) {
                    Icon(Icons.Outlined.MergeType, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Merge ${selectedOrder.size} PDFs (${selectedOrder.sumOf { it.pageCount }} pages)")
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OutlinedTextField(
                    value = outputName,
                    onValueChange = { outputName = it },
                    label = { Text("Merged Output Filename") },
                    suffix = { Text(".pdf") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (selectedOrder.isNotEmpty()) {
                item {
                    Text(
                        "Merge Sequence (${selectedOrder.size} selected — reorder below)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                itemsIndexed(selectedOrder, key = { _, d -> "sel_${d.id}" }) { idx, doc ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${idx + 1}.",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.width(24.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(doc.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${doc.pageCount} pages • ${FileExportHelper.formatFileSize(doc.sizeBytes)}", style = MaterialTheme.typography.labelSmall)
                            }
                            IconButton(
                                onClick = {
                                    if (idx > 0) {
                                        val item = selectedOrder.removeAt(idx)
                                        selectedOrder.add(idx - 1, item)
                                    }
                                },
                                enabled = idx > 0
                            ) {
                                Icon(Icons.Outlined.ArrowUpward, contentDescription = "Move up")
                            }
                            IconButton(
                                onClick = {
                                    if (idx < selectedOrder.lastIndex) {
                                        val item = selectedOrder.removeAt(idx)
                                        selectedOrder.add(idx + 1, item)
                                    }
                                },
                                enabled = idx < selectedOrder.lastIndex
                            ) {
                                Icon(Icons.Outlined.ArrowDownward, contentDescription = "Move down")
                            }
                            IconButton(onClick = { selectedOrder.removeAt(idx) }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Remove", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            item {
                Text("Select PDFs from Library", style = MaterialTheme.typography.titleSmall)
            }

            if (pdfDocs.isEmpty()) {
                item {
                    PinkEmptyState(
                        title = "No PDFs in library yet",
                        subtitle = "Import PDF files from your device or create one first to merge them.",
                        actionLabel = "Import PDF Files",
                        onAction = onImportPdfs
                    )
                }
            } else {
                items(pdfDocs, key = { it.id }) { doc ->
                    val isSelected = selectedOrder.any { it.id == doc.id }
                    PdfSelectableCard(
                        doc = doc,
                        selected = isSelected,
                        onClick = {
                            if (isSelected) selectedOrder.removeAll { it.id == doc.id }
                            else selectedOrder.add(doc)
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SplitPdfScreen(
    allDocuments: List<DocumentEntity>,
    isBusy: Boolean,
    onImportPdf: () -> Unit,
    onExtractRange: (DocumentEntity, String, String) -> Unit,
    onSplitAllIndividual: (DocumentEntity) -> Unit,
    onNavigateBack: () -> Unit
) {
    val pdfDocs = remember(allDocuments) { allDocuments.filter { it.fileType == DocumentFileType.PDF } }
    var selectedDoc by remember { mutableStateOf<DocumentEntity?>(null) }
    var rangeInput by remember { mutableStateOf("1-1") }
    var outputName by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Split PDF", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    OutlinedButton(
                        onClick = onImportPdf,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Text("Import PDF")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            selectedDoc?.let { doc ->
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Selected: ${doc.title} (${doc.pageCount} pages)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            OutlinedTextField(
                                value = rangeInput,
                                onValueChange = { rangeInput = it },
                                label = { Text("Page Range (e.g. 1-2, 4)") },
                                supportingText = { Text("Valid pages: 1 to ${doc.pageCount}") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().testTag("split_range_input")
                            )
                            OutlinedTextField(
                                value = outputName,
                                onValueChange = { outputName = it },
                                label = { Text("Output Filename") },
                                placeholder = { Text("${doc.title}_Extracted") },
                                suffix = { Text(".pdf") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = { onExtractRange(doc, rangeInput, outputName) },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("split_extract_button")
                            ) {
                                Text("Extract Selected Pages")
                            }
                            if (doc.pageCount > 1) {
                                OutlinedButton(
                                    onClick = { onSplitAllIndividual(doc) },
                                    enabled = !isBusy,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Text("Split into ${doc.pageCount} Individual PDFs")
                                }
                            }
                        }
                    }
                }
            }

            item { Text("Choose a PDF to Split", style = MaterialTheme.typography.titleSmall) }

            if (pdfDocs.isEmpty()) {
                item {
                    PinkEmptyState(
                        title = "No PDFs available",
                        subtitle = "Import a PDF or create one from images to split its pages.",
                        actionLabel = "Import PDF",
                        onAction = onImportPdf
                    )
                }
            } else {
                items(pdfDocs, key = { it.id }) { doc ->
                    PdfSelectableCard(
                        doc = doc,
                        selected = selectedDoc?.id == doc.id,
                        onClick = {
                            selectedDoc = doc
                            rangeInput = if (doc.pageCount > 1) "1-${doc.pageCount}" else "1"
                            outputName = "${doc.title}_Split"
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompressPdfScreen(
    allDocuments: List<DocumentEntity>,
    state: CompressToolUiState,
    isBusy: Boolean,
    onImportPdf: () -> Unit,
    onSelectDoc: (DocumentEntity) -> Unit,
    onSelectLevel: (CompressionLevel) -> Unit,
    onCompress: () -> Unit,
    onOpenSavedDoc: (Long) -> Unit,
    onNavigateBack: () -> Unit
) {
    val pdfDocs = remember(allDocuments) { allDocuments.filter { it.fileType == DocumentFileType.PDF } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Compress PDF", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    OutlinedButton(
                        onClick = onImportPdf,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Text("Import PDF")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(Icons.Outlined.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "Image-based PDF optimization re-renders and compresses embedded page imagery. Higher compression produces smaller files but may soften fine text or image sharpness. Your original file is always preserved.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Compression Level Cards
            item {
                Text("Compression Level", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompressionLevel.entries.forEach { lvl ->
                        val selected = state.level == lvl
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable { onSelectLevel(lvl) },
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                else MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Column {
                                    Text(lvl.label, style = MaterialTheme.typography.titleSmall)
                                    Text(lvl.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }

            // Compression Result Card
            if (state.compressedBytes != null && state.originalBytes != null && state.savedDocumentId != null) {
                item {
                    val savedPct = if (state.originalBytes > 0) {
                        (((state.originalBytes - state.compressedBytes).toDouble() / state.originalBytes) * 100.0).toInt()
                    } else 0
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Compression Result", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = "Original: ${FileExportHelper.formatFileSize(state.originalBytes)}  →  Compressed: ${FileExportHelper.formatFileSize(state.compressedBytes)}" +
                                    if (savedPct > 0) "  (Saved $savedPct%)" else "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Button(
                                onClick = { onOpenSavedDoc(state.savedDocumentId) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Preview & Save Compressed PDF")
                            }
                        }
                    }
                }
            }

            if (state.selectedDoc != null) {
                item {
                    Button(
                        onClick = onCompress,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("compress_execute_button")
                    ) {
                        Icon(Icons.Outlined.Compress, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Compress \"${state.selectedDoc.title}\"")
                    }
                }
            }

            item { Text("Select PDF to Compress", style = MaterialTheme.typography.titleSmall) }

            if (pdfDocs.isEmpty()) {
                item {
                    PinkEmptyState(
                        title = "No PDFs to compress",
                        subtitle = "Import a PDF from your device or generate one first.",
                        actionLabel = "Import PDF",
                        onAction = onImportPdf
                    )
                }
            } else {
                items(pdfDocs, key = { it.id }) { doc ->
                    PdfSelectableCard(
                        doc = doc,
                        selected = state.selectedDoc?.id == doc.id,
                        onClick = { onSelectDoc(doc) }
                    )
                }
            }
        }
    }
}

@Composable
fun PdfSelectableCard(
    doc: DocumentEntity,
    selected: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Icon(
                imageVector = Icons.Outlined.Description,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(doc.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${doc.pageCount} pg • ${FileExportHelper.formatFileSize(doc.sizeBytes)} • ${FileExportHelper.formatShortDate(doc.createdAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
