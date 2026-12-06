package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.RotateLeft
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.data.model.NormalizedQuad
import com.example.data.model.PageEditParams
import com.example.data.model.ScanFilter
import com.example.engine.ImageProcessor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.hypot

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageEditorScreen(
    sourceImagePath: String,
    initialParams: PageEditParams,
    isBusy: Boolean,
    onSave: (PageEditParams) -> Unit,
    onNavigateBack: () -> Unit
) {
    val scope = rememberCoroutineScope()

    var currentParams by remember(sourceImagePath) { mutableStateOf(initialParams) }
    var undoStack by remember(sourceImagePath) { mutableStateOf<List<PageEditParams>>(emptyList()) }
    var redoStack by remember(sourceImagePath) { mutableStateOf<List<PageEditParams>>(emptyList()) }

    var selectedTab by remember { mutableIntStateOf(0) } // 0=Filters, 1=Crop, 2=Transform, 3=Adjust
    var rawBitmap by remember(sourceImagePath) { mutableStateOf<Bitmap?>(null) }
    var previewBitmap by remember(sourceImagePath) { mutableStateOf<Bitmap?>(null) }

    fun pushParams(newParams: PageEditParams) {
        if (newParams == currentParams) return
        undoStack = (undoStack + currentParams).takeLast(25)
        redoStack = emptyList()
        currentParams = newParams
    }

    LaunchedEffect(sourceImagePath) {
        rawBitmap = withContext(Dispatchers.IO) {
            ImageProcessor.decodeSampledBitmap(File(sourceImagePath), 1100)
        }
    }

    LaunchedEffect(rawBitmap, currentParams, selectedTab) {
        val raw = rawBitmap ?: return@LaunchedEffect
        // In Crop tab, display uncropped image with draggable 4-corner handles so the user can adjust edges freely
        val effectiveParams = if (selectedTab == 1) {
            currentParams.copy(cropQuad = NormalizedQuad.Full)
        } else {
            currentParams
        }
        previewBitmap = withContext(Dispatchers.Default) {
            ImageProcessor.applyEdits(raw, effectiveParams)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Image Editor", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("editor_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            if (undoStack.isNotEmpty()) {
                                redoStack = redoStack + currentParams
                                currentParams = undoStack.last()
                                undoStack = undoStack.dropLast(1)
                            }
                        },
                        enabled = undoStack.isNotEmpty(),
                        modifier = Modifier.testTag("editor_undo_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo")
                    }
                    IconButton(
                        onClick = {
                            if (redoStack.isNotEmpty()) {
                                undoStack = undoStack + currentParams
                                currentParams = redoStack.last()
                                redoStack = redoStack.dropLast(1)
                            }
                        },
                        enabled = redoStack.isNotEmpty(),
                        modifier = Modifier.testTag("editor_redo_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo")
                    }
                    IconButton(
                        onClick = { pushParams(PageEditParams()) },
                        modifier = Modifier.testTag("editor_reset_button")
                    ) {
                        Icon(Icons.Outlined.RestartAlt, contentDescription = "Reset to original")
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
                Column(modifier = Modifier.navigationBarsPadding()) {
                    TabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            text = { Text("Filters") },
                            icon = { Icon(Icons.Outlined.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp)) }
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            text = { Text("Crop") },
                            icon = { Icon(Icons.Outlined.Crop, contentDescription = null, modifier = Modifier.size(18.dp)) }
                        )
                        Tab(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            text = { Text("Transform") },
                            icon = { Icon(Icons.Outlined.RotateRight, contentDescription = null, modifier = Modifier.size(18.dp)) }
                        )
                        Tab(
                            selected = selectedTab == 3,
                            onClick = { selectedTab = 3 },
                            text = { Text("Adjust") },
                            icon = { Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(18.dp)) }
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        when (selectedTab) {
                            0 -> {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(ScanFilter.entries) { filter ->
                                        FilterChip(
                                            selected = currentParams.filter == filter,
                                            onClick = { pushParams(currentParams.copy(filter = filter)) },
                                            label = { Text(filter.label) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                                selectedLabelColor = Color.White
                                            )
                                        )
                                    }
                                }
                            }
                            1 -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            val raw = rawBitmap ?: return@OutlinedButton
                                            scope.launch {
                                                val quad = withContext(Dispatchers.Default) {
                                                    ImageProcessor.detectDocumentQuad(raw)
                                                }
                                                pushParams(currentParams.copy(cropQuad = quad))
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Auto Detect Edges")
                                    }
                                    OutlinedButton(
                                        onClick = { pushParams(currentParams.copy(cropQuad = NormalizedQuad.Full)) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Full Frame")
                                    }
                                }
                            }
                            2 -> {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                pushParams(
                                                    currentParams.copy(rotationDegrees = (currentParams.rotationDegrees + 270) % 360)
                                                )
                                            },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Outlined.RotateLeft, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Left")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                pushParams(
                                                    currentParams.copy(rotationDegrees = (currentParams.rotationDegrees + 90) % 360)
                                                )
                                            },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Outlined.RotateRight, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Right")
                                        }
                                        OutlinedButton(
                                            onClick = { pushParams(currentParams.copy(flipHorizontal = !currentParams.flipHorizontal)) },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Outlined.Flip, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Flip H")
                                        }
                                        OutlinedButton(
                                            onClick = { pushParams(currentParams.copy(flipVertical = !currentParams.flipVertical)) },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Text("Flip V")
                                        }
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text("Straighten (${currentParams.straightenAngle.toInt()}°)", style = MaterialTheme.typography.labelMedium)
                                        Slider(
                                            value = currentParams.straightenAngle,
                                            onValueChange = { currentParams = currentParams.copy(straightenAngle = it) },
                                            valueRange = -15f..15f,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                            3 -> {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    SliderRow(
                                        label = "Brightness",
                                        value = currentParams.brightness,
                                        range = -80f..80f,
                                        onValueChange = { currentParams = currentParams.copy(brightness = it) }
                                    )
                                    SliderRow(
                                        label = "Contrast",
                                        value = currentParams.contrast,
                                        range = 0.5f..2.0f,
                                        onValueChange = { currentParams = currentParams.copy(contrast = it) }
                                    )
                                    SliderRow(
                                        label = "Saturation",
                                        value = currentParams.saturation,
                                        range = 0f..2.0f,
                                        onValueChange = { currentParams = currentParams.copy(saturation = it) }
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = { onSave(currentParams) },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
                            .height(50.dp)
                            .testTag("editor_save_button")
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Save Edited Image")
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Color(0xFF1A141E))
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            val bmp = previewBitmap
            if (bmp != null) {
                var boxSize by remember { mutableStateOf(IntSize.Zero) }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { boxSize = it },
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Editable image preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(12.dp))
                    )

                    if (selectedTab == 1 && boxSize.width > 0 && boxSize.height > 0) {
                        PerspectiveCropOverlay(
                            quad = currentParams.cropQuad,
                            onQuadChange = { q -> currentParams = currentParams.copy(cropQuad = q) },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            } else {
                Text("Loading image...", color = Color.White.copy(alpha = 0.7f))
            }
        }
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.width(74.dp)
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun PerspectiveCropOverlay(
    quad: NormalizedQuad,
    onQuadChange: (NormalizedQuad) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeCorner by remember { mutableIntStateOf(-1) }
    val primary = MaterialTheme.colorScheme.primary

    Canvas(
        modifier = modifier.pointerInput(quad) {
            detectDragGestures(
                onDragStart = { offset ->
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    val pts = listOf(
                        Offset(quad.topLeftX * w, quad.topLeftY * h),
                        Offset(quad.topRightX * w, quad.topRightY * h),
                        Offset(quad.bottomRightX * w, quad.bottomRightY * h),
                        Offset(quad.bottomLeftX * w, quad.bottomLeftY * h)
                    )
                    var closest = -1
                    var minDist = 110f
                    pts.forEachIndexed { idx, pt ->
                        val d = hypot(offset.x - pt.x, offset.y - pt.y)
                        if (d < minDist) {
                            minDist = d
                            closest = idx
                        }
                    }
                    activeCorner = closest
                },
                onDragEnd = { activeCorner = -1 },
                onDragCancel = { activeCorner = -1 },
                onDrag = { change, dragAmount ->
                    change.consume()
                    if (activeCorner == -1) return@detectDragGestures
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    val dx = dragAmount.x / w
                    val dy = dragAmount.y / h
                    val updated = when (activeCorner) {
                        0 -> quad.copy(
                            topLeftX = (quad.topLeftX + dx).coerceIn(0f, quad.topRightX - 0.12f),
                            topLeftY = (quad.topLeftY + dy).coerceIn(0f, quad.bottomLeftY - 0.12f)
                        )
                        1 -> quad.copy(
                            topRightX = (quad.topRightX + dx).coerceIn(quad.topLeftX + 0.12f, 1f),
                            topRightY = (quad.topRightY + dy).coerceIn(0f, quad.bottomRightY - 0.12f)
                        )
                        2 -> quad.copy(
                            bottomRightX = (quad.bottomRightX + dx).coerceIn(quad.bottomLeftX + 0.12f, 1f),
                            bottomRightY = (quad.bottomRightY + dy).coerceIn(quad.topRightY + 0.12f, 1f)
                        )
                        3 -> quad.copy(
                            bottomLeftX = (quad.bottomLeftX + dx).coerceIn(0f, quad.bottomRightX - 0.12f),
                            bottomLeftY = (quad.bottomLeftY + dy).coerceIn(quad.topLeftY + 0.12f, 1f)
                        )
                        else -> quad
                    }
                    onQuadChange(updated)
                }
            )
        }
    ) {
        val tl = Offset(quad.topLeftX * size.width, quad.topLeftY * size.height)
        val tr = Offset(quad.topRightX * size.width, quad.topRightY * size.height)
        val br = Offset(quad.bottomRightX * size.width, quad.bottomRightY * size.height)
        val bl = Offset(quad.bottomLeftX * size.width, quad.bottomLeftY * size.height)

        val path = Path().apply {
            moveTo(tl.x, tl.y)
            lineTo(tr.x, tr.y)
            lineTo(br.x, br.y)
            lineTo(bl.x, bl.y)
            close()
        }
        drawPath(path, color = primary.copy(alpha = 0.16f))
        drawPath(path, color = primary, style = Stroke(width = 3.dp.toPx()))

        listOf(tl, tr, br, bl).forEach { corner ->
            drawCircle(color = Color.White, radius = 12.dp.toPx(), center = corner)
            drawCircle(color = primary, radius = 9.dp.toPx(), center = corner)
        }
    }
}
