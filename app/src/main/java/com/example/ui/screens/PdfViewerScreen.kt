package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FitScreen
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DocumentEntity
import com.example.data.model.DocumentFileType
import com.example.engine.FileExportHelper
import com.example.engine.ImageProcessor
import com.example.engine.PdfEngine
import com.example.ui.components.RenameDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfViewerScreen(
    document: DocumentEntity?,
    onNavigateBack: () -> Unit,
    onRename: (Long, String) -> Unit,
    onToggleStar: (DocumentEntity) -> Unit,
    onShare: (DocumentEntity) -> Unit,
    onExport: (DocumentEntity) -> Unit,
    onEditDocument: (DocumentEntity) -> Unit
) {
    if (document == null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Document Preview") },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        ) { pad ->
            Box(
                modifier = Modifier.fillMaxSize().padding(pad),
                contentAlignment = Alignment.Center
            ) {
                Text("Document not found.", style = MaterialTheme.typography.bodyLarge)
            }
        }
        return
    }

    val isPdf = document.fileType == DocumentFileType.PDF
    var pageIndex by remember(document.id) { mutableIntStateOf(0) }
    var totalPages by remember(document.id) { mutableIntStateOf(document.pageCount.coerceAtLeast(1)) }
    var renderedBitmap by remember(document.id) { mutableStateOf<Bitmap?>(null) }
    var isLoadingPage by remember(document.id) { mutableStateOf(true) }
    var errorMessage by remember(document.id) { mutableStateOf<String?>(null) }

    var zoom by remember(document.id, pageIndex) { mutableFloatStateOf(1f) }
    var panOffset by remember(document.id, pageIndex) { mutableStateOf(Offset.Zero) }
    var isFullScreen by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }

    LaunchedEffect(document.id, document.filePath, pageIndex) {
        isLoadingPage = true
        errorMessage = null
        val file = File(document.filePath)
        if (!file.exists()) {
            errorMessage = "File could not be found on local storage."
            isLoadingPage = false
            return@LaunchedEffect
        }
        runCatching {
            if (isPdf) {
                val count = PdfEngine.getPdfPageCount(file)
                totalPages = count.coerceAtLeast(1)
                val safeIdx = pageIndex.coerceIn(0, totalPages - 1)
                renderedBitmap = PdfEngine.renderPdfPage(file, safeIdx, scale = 2.4f)
            } else {
                totalPages = 1
                renderedBitmap = withContext(Dispatchers.IO) {
                    ImageProcessor.decodeSampledBitmap(file, 2000)
                }
            }
        }.onFailure { err ->
            errorMessage = err.localizedMessage ?: "Unable to render document."
        }
        isLoadingPage = false
    }

    Scaffold(
        topBar = {
            if (!isFullScreen) {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = document.title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${document.fileType} • ${FileExportHelper.formatFileSize(document.sizeBytes)} • Page ${pageIndex + 1}/$totalPages",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("viewer_back_button")) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        IconButton(onClick = { onToggleStar(document) }) {
                            Icon(
                                imageVector = if (document.isStarred) Icons.Rounded.Star else Icons.Outlined.StarBorder,
                                contentDescription = "Toggle favorite",
                                tint = if (document.isStarred) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { showRenameDialog = true }, modifier = Modifier.testTag("viewer_rename_button")) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Rename")
                        }
                        IconButton(onClick = { isFullScreen = true }, modifier = Modifier.testTag("viewer_fullscreen_button")) {
                            Icon(Icons.Outlined.Fullscreen, contentDescription = "Full screen")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
                )
            }
        },
        bottomBar = {
            if (!isFullScreen) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 8.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Page Nav + Zoom Controls
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { if (pageIndex > 0) pageIndex-- },
                                    enabled = pageIndex > 0,
                                    modifier = Modifier.testTag("viewer_prev_page")
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous page")
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = "${pageIndex + 1} / $totalPages",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { if (pageIndex < totalPages - 1) pageIndex++ },
                                    enabled = pageIndex < totalPages - 1,
                                    modifier = Modifier.testTag("viewer_next_page")
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next page")
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { zoom = (zoom - 0.35f).coerceAtLeast(1f); if (zoom == 1f) panOffset = Offset.Zero }) {
                                    Icon(Icons.Outlined.ZoomOut, contentDescription = "Zoom out")
                                }
                                Text("${(zoom * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                                IconButton(onClick = { zoom = (zoom + 0.35f).coerceAtMost(3.2f) }) {
                                    Icon(Icons.Outlined.ZoomIn, contentDescription = "Zoom in")
                                }
                                IconButton(onClick = { zoom = 1f; panOffset = Offset.Zero }) {
                                    Icon(Icons.Outlined.FitScreen, contentDescription = "Fit to screen")
                                }
                            }
                        }

                        // Action Buttons: Edit, Save/Download, Share
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onEditDocument(document) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("viewer_edit_button")
                            ) {
                                Icon(Icons.Outlined.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Edit")
                            }
                            OutlinedButton(
                                onClick = { onExport(document) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("viewer_download_button")
                            ) {
                                Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Save")
                            }
                            Button(
                                onClick = { onShare(document) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("viewer_share_button")
                            ) {
                                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Share")
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(if (isFullScreen) Color.Black else MaterialTheme.colorScheme.surfaceVariant)
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, gestureZoom, _ ->
                        val newZoom = (zoom * gestureZoom).coerceIn(1f, 3.5f)
                        zoom = newZoom
                        panOffset = if (newZoom > 1.05f) panOffset + pan else Offset.Zero
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            when {
                isLoadingPage -> CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                errorMessage != null -> {
                    Text(
                        text = errorMessage ?: "Error loading file",
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(24.dp)
                    )
                }
                renderedBitmap != null -> {
                    Image(
                        bitmap = renderedBitmap!!.asImageBitmap(),
                        contentDescription = "${document.title} page ${pageIndex + 1}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(if (isFullScreen) 4.dp else 14.dp)
                            .graphicsLayer(
                                scaleX = zoom,
                                scaleY = zoom,
                                translationX = panOffset.x,
                                translationY = panOffset.y
                            )
                    )
                }
            }

            if (isFullScreen) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.6f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(16.dp)
                ) {
                    IconButton(onClick = { isFullScreen = false }) {
                        Icon(Icons.Outlined.FullscreenExit, contentDescription = "Exit full screen", tint = Color.White)
                    }
                }
            }
        }
    }

    if (showRenameDialog) {
        RenameDialog(
            title = "Rename Document",
            initialValue = document.title,
            onDismiss = { showRenameDialog = false },
            onConfirm = { newName ->
                onRename(document.id, newName)
                showRenameDialog = false
            }
        )
    }
}
