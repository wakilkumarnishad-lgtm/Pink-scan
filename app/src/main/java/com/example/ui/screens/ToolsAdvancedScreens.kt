package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.DocumentEntity
import com.example.data.model.DocumentFileType
import com.example.data.model.ExportImageFormat
import com.example.data.model.ExportResolution
import com.example.data.model.OcrLanguage
import com.example.data.model.PdfAnnotation
import com.example.ui.components.PinkEmptyState
import com.example.viewmodel.OcrUiState
import com.example.viewmodel.PdfEditorUiState
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfToImagesScreen(
    allDocuments: List<DocumentEntity>,
    generatedImages: List<DocumentEntity>,
    isBusy: Boolean,
    onImportPdf: () -> Unit,
    onConvert: (DocumentEntity, ExportImageFormat, ExportResolution) -> Unit,
    onShareImage: (DocumentEntity) -> Unit,
    onExportImage: (DocumentEntity) -> Unit,
    onNavigateBack: () -> Unit
) {
    val pdfDocs = remember(allDocuments) { allDocuments.filter { it.fileType == DocumentFileType.PDF } }
    var selectedDoc by remember { mutableStateOf<DocumentEntity?>(null) }
    var format by remember { mutableStateOf(ExportImageFormat.JPG) }
    var resolution by remember { mutableStateOf(ExportResolution.HIGH) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("PDF to Images", style = MaterialTheme.typography.titleLarge) },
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
                    ) { Text("Import PDF") }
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
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Output Format", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ExportImageFormat.entries.forEach { f ->
                                FilterChip(
                                    selected = format == f,
                                    onClick = { format = f },
                                    label = { Text(f.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                        }

                        Text("Output Resolution", style = MaterialTheme.typography.titleSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ExportResolution.entries) { res ->
                                FilterChip(
                                    selected = resolution == res,
                                    onClick = { resolution = res },
                                    label = { Text(res.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                        }

                        Button(
                            onClick = { selectedDoc?.let { onConvert(it, format, resolution) } },
                            enabled = selectedDoc != null && !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pdf_to_img_execute")
                        ) {
                            Icon(Icons.Outlined.Collections, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                selectedDoc?.let { "Convert ${it.pageCount} Page(s) to ${format.label}" }
                                    ?: "Select a PDF below"
                            )
                        }
                    }
                }
            }

            if (generatedImages.isNotEmpty()) {
                item {
                    Text(
                        "Converted Images (${generatedImages.size} saved to Documents)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                items(generatedImages, key = { "out_${it.id}" }) { img ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = File(img.filePath),
                                contentDescription = img.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp))
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(img.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            IconButton(onClick = { onExportImage(img) }) {
                                Icon(Icons.Outlined.Download, contentDescription = "Save image")
                            }
                            IconButton(onClick = { onShareImage(img) }) {
                                Icon(Icons.Outlined.Share, contentDescription = "Share image", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }

            item { Text("Choose PDF from Library", style = MaterialTheme.typography.titleSmall) }

            if (pdfDocs.isEmpty()) {
                item {
                    PinkEmptyState(
                        title = "No PDFs in library",
                        subtitle = "Import a PDF or create one first to convert its pages into images.",
                        actionLabel = "Import PDF",
                        onAction = onImportPdf
                    )
                }
            } else {
                items(pdfDocs, key = { it.id }) { doc ->
                    PdfSelectableCard(
                        doc = doc,
                        selected = selectedDoc?.id == doc.id,
                        onClick = { selectedDoc = doc }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OcrScreen(
    allDocuments: List<DocumentEntity>,
    state: OcrUiState,
    isBusy: Boolean,
    onSelectDocument: (DocumentEntity) -> Unit,
    onSelectExternalUri: (Uri) -> Unit,
    onSelectLanguage: (OcrLanguage) -> Unit,
    onRunOcr: () -> Unit,
    onTextChanged: (String) -> Unit,
    onCopyText: (String) -> Unit,
    onDownloadTxt: (String) -> Unit,
    onNavigateBack: () -> Unit
) {
    val externalPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onSelectExternalUri(uri)
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onSelectExternalUri(uri)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Extract Text (OCR)", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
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
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("1. Choose Source File (Image or PDF)", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.weight(1f).testTag("ocr_pick_image_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Gallery Image")
                            }
                            OutlinedButton(
                                onClick = { externalPicker.launch(arrayOf("application/pdf", "image/*")) },
                                modifier = Modifier.weight(1f).testTag("ocr_pick_file_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Pick PDF/File")
                            }
                        }

                        if (state.sourceFilePath != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Selected: ${state.sourceLabel} (${if (state.isPdf) "PDF" else "Image"})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        Text("2. Language Pack (100% On-Device)", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OcrLanguage.entries.forEach { lang ->
                                FilterChip(
                                    selected = state.language == lang,
                                    onClick = { onSelectLanguage(lang) },
                                    label = { Text(lang.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                        }

                        Button(
                            onClick = onRunOcr,
                            enabled = state.sourceFilePath != null && !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("ocr_extract_button")
                        ) {
                            Icon(Icons.Outlined.TextFields, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Extract Text Now")
                        }
                    }
                }
            }

            if (state.error != null) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.error,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            if (state.extractedText.isNotEmpty() || state.hasRun) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Extracted Text (Editable)", style = MaterialTheme.typography.titleSmall)
                            OutlinedTextField(
                                value = state.extractedText,
                                onValueChange = onTextChanged,
                                minLines = 6,
                                maxLines = 14,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().testTag("ocr_result_text")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = { onCopyText(state.extractedText) },
                                    enabled = state.extractedText.isNotBlank(),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).testTag("ocr_copy_button")
                                ) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Copy")
                                }
                                Button(
                                    onClick = { onDownloadTxt(state.extractedText) },
                                    enabled = state.extractedText.isNotBlank(),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).testTag("ocr_save_txt_button")
                                ) {
                                    Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Save .TXT")
                                }
                            }
                        }
                    }
                }
            }

            if (allDocuments.isNotEmpty()) {
                item { Text("Or Pick from Your PinkScan Library", style = MaterialTheme.typography.titleSmall) }
                items(allDocuments, key = { it.id }) { doc ->
                    PdfSelectableCard(
                        doc = doc,
                        selected = state.sourceFilePath == doc.filePath,
                        onClick = { onSelectDocument(doc) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfEditorScreen(
    state: PdfEditorUiState,
    isBusy: Boolean,
    onAddImages: (List<Uri>) -> Unit,
    onDeletePage: (String) -> Unit,
    onMovePage: (Int, Int) -> Unit,
    onRotatePage: (String) -> Unit,
    onToggleSelectExtract: (String) -> Unit,
    onAddAnnotation: (PdfAnnotation) -> Unit,
    onRemoveAnnotation: (Int) -> Unit,
    onSetWatermark: (String) -> Unit,
    onSetShowPageNumbers: (Boolean) -> Unit,
    onSaveCopy: (Boolean) -> Unit,
    onNavigateBack: () -> Unit
) {
    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) onAddImages(uris)
    }

    var annotationPageIdx by remember { mutableIntStateOf(-1) }
    var annotationText by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("PDF Editor", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = state.sourceDoc?.title ?: "Editing copy",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        enabled = !isBusy,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Page")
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (state.selectedForExtract.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { onSaveCopy(true) },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Extract (${state.selectedForExtract.size})")
                        }
                    }
                    Button(
                        onClick = { onSaveCopy(false) },
                        enabled = state.pages.isNotEmpty() && !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1.3f).height(48.dp).testTag("pdf_editor_save_button")
                    ) {
                        Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Edited Copy")
                    }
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
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Outlined.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "You can reorder, rotate, delete, add, or extract pages, plus add text overlay annotations, page numbers, and watermarks. Annotations are placed over the page rather than altering embedded PDF text, and your original file is preserved.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            // Document-wide Watermark & Page Numbers
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = state.watermarkText,
                            onValueChange = onSetWatermark,
                            label = { Text("Watermark Overlay (optional)") },
                            placeholder = { Text("e.g. APPROVED or CONFIDENTIAL") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Add Page Numbers", style = MaterialTheme.typography.bodyLarge)
                            Switch(checked = state.showPageNumbers, onCheckedChange = onSetShowPageNumbers)
                        }
                    }
                }
            }

            if (state.annotations.isNotEmpty()) {
                item {
                    Text("Overlay Text Annotations (${state.annotations.size})", style = MaterialTheme.typography.titleSmall)
                }
                itemsIndexed(state.annotations) { idx, note ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Page ${note.pageIndex + 1}: \"${note.text}\"",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onRemoveAnnotation(idx) }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Remove annotation", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            item {
                Text("Pages (${state.pages.size}) — Tap check to mark for extraction", style = MaterialTheme.typography.titleSmall)
            }

            itemsIndexed(state.pages, key = { _, p -> p.id }) { idx, page ->
                val isMarked = page.id in state.selectedForExtract
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        if (isMarked) 1.5.dp else 1.dp,
                        if (isMarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { onToggleSelectExtract(page.id) }) {
                            Icon(
                                imageVector = if (isMarked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = "Mark page for extraction",
                                tint = if (isMarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        AsyncImage(
                            model = File(page.renderedPath),
                            contentDescription = "PDF Page ${idx + 1}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(width = 58.dp, height = 74.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Page ${idx + 1}", style = MaterialTheme.typography.titleSmall)
                            Row {
                                IconButton(onClick = { onMovePage(idx, idx - 1) }, enabled = idx > 0 && !isBusy) {
                                    Icon(Icons.Outlined.ArrowUpward, contentDescription = "Move up")
                                }
                                IconButton(onClick = { onMovePage(idx, idx + 1) }, enabled = idx < state.pages.lastIndex && !isBusy) {
                                    Icon(Icons.Outlined.ArrowDownward, contentDescription = "Move down")
                                }
                                IconButton(onClick = { onRotatePage(page.id) }, enabled = !isBusy) {
                                    Icon(Icons.Outlined.RotateRight, contentDescription = "Rotate page")
                                }
                                IconButton(onClick = { annotationPageIdx = idx; annotationText = "" }) {
                                    Icon(Icons.Outlined.AddComment, contentDescription = "Add overlay note", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = { onDeletePage(page.id) }, enabled = !isBusy) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Delete page", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (annotationPageIdx >= 0) {
        AlertDialog(
            onDismissRequest = { annotationPageIdx = -1 },
            title = { Text("Add Text Overlay — Page ${annotationPageIdx + 1}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Places a styled note label over the top of this page.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = annotationText,
                        onValueChange = { annotationText = it },
                        label = { Text("Annotation Text") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (annotationText.isNotBlank()) {
                            onAddAnnotation(PdfAnnotation(pageIndex = annotationPageIdx, text = annotationText.trim()))
                        }
                        annotationPageIdx = -1
                    },
                    enabled = annotationText.isNotBlank()
                ) { Text("Add Overlay") }
            },
            dismissButton = {
                TextButton(onClick = { annotationPageIdx = -1 }) { Text("Cancel") }
            }
        )
    }
}
