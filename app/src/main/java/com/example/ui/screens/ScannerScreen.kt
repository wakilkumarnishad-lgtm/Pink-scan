package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Cameraswitch
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.data.model.NormalizedQuad
import com.example.data.model.PageEditParams
import com.example.data.model.ScanFilter
import com.example.data.model.WorkingPage
import com.example.engine.ImageProcessor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun ScannerScreen(
    workingPages: List<WorkingPage>,
    createCaptureFile: suspend () -> File,
    onAcceptScannedPage: (File, PageEditParams) -> Unit,
    onImportGalleryUris: (List<android.net.Uri>) -> Unit,
    onRemovePage: (String) -> Unit,
    onMovePage: (Int, Int) -> Unit,
    onEditPage: (String) -> Unit,
    onContinueToPdf: () -> Unit,
    onNavigateBack: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            onShowMessage("Camera permission denied. You can still import photos from your gallery.")
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) onImportGalleryUris(uris)
    }

    var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var torchEnabled by remember { mutableStateOf(false) }
    var hasFlash by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var isCapturing by remember { mutableStateOf(false) }

    var cameraInstance by remember { mutableStateOf<Camera?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }

    // Pending capture review state (Retake / Crop / Filter / Accept)
    var pendingCaptureFile by remember { mutableStateOf<File?>(null) }
    var pendingParams by remember { mutableStateOf(PageEditParams()) }
    var pendingPreviewBmp by remember { mutableStateOf<Bitmap?>(null) }
    var previewModalPage by remember { mutableStateOf<WorkingPage?>(null) }

    // Recompute real preview bitmap whenever pending capture or filter/rotation changes
    LaunchedEffect(pendingCaptureFile, pendingParams) {
        val file = pendingCaptureFile
        if (file == null) {
            pendingPreviewBmp = null
            return@LaunchedEffect
        }
        val bmp = withContext(Dispatchers.Default) {
            val raw = ImageProcessor.decodeSampledBitmap(file, 1100) ?: return@withContext null
            val processed = ImageProcessor.applyEdits(raw, pendingParams)
            if (processed !== raw) raw.recycle()
            processed
        }
        pendingPreviewBmp = bmp
    }

    // Request camera permission when opening scanner if not yet granted
    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF120D15))
    ) {
        if (pendingCaptureFile != null) {
            // --- CAPTURE REVIEW & QUICK FILTER / AUTO-EDGE STEP ---
            CaptureReviewOverlay(
                previewBitmap = pendingPreviewBmp,
                params = pendingParams,
                onAutoDetectCrop = {
                    val file = pendingCaptureFile ?: return@CaptureReviewOverlay
                    scope.launch {
                        val quad = withContext(Dispatchers.Default) {
                            val bmp = ImageProcessor.decodeSampledBitmap(file, 800)
                            if (bmp != null) {
                                val q = ImageProcessor.detectDocumentQuad(bmp)
                                bmp.recycle()
                                q
                            } else NormalizedQuad.Full
                        }
                        pendingParams = pendingParams.copy(cropQuad = quad)
                        onShowMessage("Document boundaries detected and cropped")
                    }
                },
                onResetCrop = {
                    pendingParams = pendingParams.copy(cropQuad = NormalizedQuad.Full)
                },
                onRotate = {
                    pendingParams = pendingParams.copy(rotationDegrees = (pendingParams.rotationDegrees + 90) % 360)
                },
                onSelectFilter = { filter ->
                    pendingParams = pendingParams.copy(filter = filter)
                },
                onRetake = {
                    pendingCaptureFile?.delete()
                    pendingCaptureFile = null
                    pendingParams = PageEditParams()
                },
                onAccept = {
                    val file = pendingCaptureFile ?: return@CaptureReviewOverlay
                    val params = pendingParams
                    pendingCaptureFile = null
                    pendingParams = PageEditParams()
                    onAcceptScannedPage(file, params)
                }
            )
        } else {
            // --- LIVE CAMERAX VIEWFINDER OR GRACEFUL PERMISSION FALLBACK ---
            if (hasCameraPermission && cameraError == null) {
                val previewView = remember {
                    PreviewView(context).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                    }
                }

                DisposableEffect(lensFacing, hasCameraPermission) {
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                    val executor = ContextCompat.getMainExecutor(context)
                    var providerRef: ProcessCameraProvider? = null

                    cameraProviderFuture.addListener({
                        runCatching {
                            val cameraProvider = cameraProviderFuture.get()
                            providerRef = cameraProvider
                            val preview = Preview.Builder().build().also {
                                it.surfaceProvider = previewView.surfaceProvider
                            }
                            val capture = ImageCapture.Builder()
                                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                                .build()
                            imageCapture = capture

                            val selector = CameraSelector.Builder()
                                .requireLensFacing(lensFacing)
                                .build()

                            cameraProvider.unbindAll()
                            val cam = cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                selector,
                                preview,
                                capture
                            )
                            cameraInstance = cam
                            hasFlash = cam.cameraInfo.hasFlashUnit()
                            torchEnabled = false
                        }.onFailure { err ->
                            cameraError = err.localizedMessage ?: "Camera unavailable on this device."
                        }
                    }, executor)

                    onDispose {
                        providerRef?.unbindAll()
                    }
                }

                AndroidView(
                    factory = { previewView },
                    modifier = Modifier.fillMaxSize()
                )

                // Document Framing Viewfinder Overlay
                DocumentViewfinderOverlay(modifier = Modifier.fillMaxSize())
            } else {
                // Graceful Permission Denied or Unsupported Camera Fallback
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = if (cameraError != null) "Camera Unavailable" else "Camera Permission Needed",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = cameraError
                            ?: "Grant camera access to scan physical pages locally, or import document photos directly from your gallery.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.78f),
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(20.dp))
                    if (!hasCameraPermission) {
                        Button(
                            onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("scanner_grant_permission_button")
                        ) {
                            Text("Allow Camera Access")
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.5f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("scanner_fallback_import_button")
                    ) {
                        Icon(Icons.Outlined.PhotoLibrary, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Import Images Instead")
                    }
                }
            }

            // Top Camera Controls Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.45f)
                ) {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("scanner_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.48f)
                ) {
                    Text(
                        text = if (workingPages.isEmpty()) "Align document inside frame"
                        else "${workingPages.size} page${if (workingPages.size == 1) "" else "s"} scanned",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (hasFlash && hasCameraPermission && cameraError == null) {
                        Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.45f)) {
                            IconButton(
                                onClick = {
                                    torchEnabled = !torchEnabled
                                    cameraInstance?.cameraControl?.enableTorch(torchEnabled)
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("scanner_flash_toggle")
                            ) {
                                Icon(
                                    imageVector = if (torchEnabled) Icons.Outlined.FlashOn else Icons.Outlined.FlashOff,
                                    contentDescription = "Toggle flashlight",
                                    tint = if (torchEnabled) MaterialTheme.colorScheme.primary else Color.White
                                )
                            }
                        }
                    }
                    if (hasCameraPermission && cameraError == null) {
                        Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.45f)) {
                            IconButton(
                                onClick = {
                                    lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                                        CameraSelector.LENS_FACING_FRONT
                                    } else {
                                        CameraSelector.LENS_FACING_BACK
                                    }
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("scanner_switch_camera")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Cameraswitch,
                                    contentDescription = "Switch camera",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Scanner Dock: Multi-page Thumbnail Strip + Shutter + Continue
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color(0xD9161119))
                    .navigationBarsPadding()
                    .padding(top = 12.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (workingPages.isNotEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(workingPages, key = { _, p -> p.id }) { idx, page ->
                            ScannedThumbChip(
                                index = idx,
                                total = workingPages.size,
                                page = page,
                                onPreview = { previewModalPage = page },
                                onEdit = { onEditPage(page.id) },
                                onMoveLeft = { if (idx > 0) onMovePage(idx, idx - 1) },
                                onDelete = { onRemovePage(page.id) }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Import Image from Gallery shortcut
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            .padding(8.dp)
                            .testTag("scanner_import_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PhotoLibrary,
                            contentDescription = "Import from gallery",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text("Import", style = MaterialTheme.typography.labelSmall, color = Color.White)
                    }

                    // Capture Shutter Button
                    Box(
                        modifier = Modifier
                            .size(74.dp)
                            .clip(CircleShape)
                            .border(3.5.dp, Color.White, CircleShape)
                            .padding(5.dp)
                            .clip(CircleShape)
                            .background(
                                if (hasCameraPermission && cameraError == null && !isCapturing)
                                    MaterialTheme.colorScheme.primary
                                else Color.Gray
                            )
                            .clickable(enabled = hasCameraPermission && cameraError == null && !isCapturing) {
                                val capture = imageCapture ?: return@clickable
                                isCapturing = true
                                scope.launch {
                                    val outFile = createCaptureFile()
                                    val outputOpts = ImageCapture.OutputFileOptions.Builder(outFile).build()
                                    capture.takePicture(
                                        outputOpts,
                                        ContextCompat.getMainExecutor(context),
                                        object : ImageCapture.OnImageSavedCallback {
                                            override fun onImageSaved(res: ImageCapture.OutputFileResults) {
                                                isCapturing = false
                                                pendingCaptureFile = outFile
                                                pendingParams = PageEditParams(filter = ScanFilter.ENHANCED_DOCUMENT)
                                            }

                                            override fun onError(exc: ImageCaptureException) {
                                                isCapturing = false
                                                onShowMessage("Capture failed: ${exc.localizedMessage ?: "Try again"}")
                                            }
                                        }
                                    )
                                }
                            }
                            .testTag("scanner_capture_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = "Capture page",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    // Continue to PDF Builder
                    Button(
                        onClick = onContinueToPdf,
                        enabled = workingPages.isNotEmpty(),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("scanner_continue_button")
                    ) {
                        Text("Continue (${workingPages.size})", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Full-screen preview modal for tapped page thumbnail
        previewModalPage?.let { page ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.92f))
                    .clickable { previewModalPage = null },
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = File(page.renderedPath),
                    contentDescription = "Scanned page preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp)
                )
                IconButton(
                    onClick = { previewModalPage = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(16.dp)
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close preview", tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun DocumentViewfinderOverlay(modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    Canvas(modifier = modifier) {
        val marginX = size.width * 0.10f
        val marginTop = size.height * 0.16f
        val marginBottom = size.height * 0.28f
        val left = marginX
        val right = size.width - marginX
        val top = marginTop
        val bottom = size.height - marginBottom
        val cornerLen = 44.dp.toPx()
        val strokeW = 4.dp.toPx()

        // Subtle bounding guide
        drawRect(
            color = primary.copy(alpha = 0.14f),
            topLeft = Offset(left, top),
            size = androidx.compose.ui.geometry.Size(right - left, bottom - top),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx())
        )

        // Four corner brackets
        val corners = listOf(
            // TL
            Offset(left, top) to Offset(left + cornerLen, top),
            Offset(left, top) to Offset(left, top + cornerLen),
            // TR
            Offset(right, top) to Offset(right - cornerLen, top),
            Offset(right, top) to Offset(right, top + cornerLen),
            // BL
            Offset(left, bottom) to Offset(left + cornerLen, bottom),
            Offset(left, bottom) to Offset(left, bottom - cornerLen),
            // BR
            Offset(right, bottom) to Offset(right - cornerLen, bottom),
            Offset(right, bottom) to Offset(right, bottom - cornerLen)
        )
        corners.forEach { (start, end) ->
            drawLine(
                color = primary,
                start = start,
                end = end,
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun CaptureReviewOverlay(
    previewBitmap: Bitmap?,
    params: PageEditParams,
    onAutoDetectCrop: () -> Unit,
    onResetCrop: () -> Unit,
    onRotate: () -> Unit,
    onSelectFilter: (ScanFilter) -> Unit,
    onRetake: () -> Unit,
    onAccept: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF161119))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Review Scan",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = if (params.cropQuad.isFullFrame()) onAutoDetectCrop else onResetCrop,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Outlined.Crop, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (params.cropQuad.isFullFrame()) "Auto Crop" else "Full Frame",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                IconButton(onClick = onRotate) {
                    Icon(Icons.Outlined.RotateRight, contentDescription = "Rotate 90", tint = Color.White)
                }
            }
        }

        // Processed Bitmap Preview
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            if (previewBitmap != null) {
                Image(
                    bitmap = previewBitmap.asImageBitmap(),
                    contentDescription = "Captured document preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(16.dp))
                )
            } else {
                Text("Processing preview...", color = Color.White.copy(alpha = 0.7f))
            }
        }

        Spacer(Modifier.height(10.dp))

        // Real Scanning Filters Row
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(ScanFilter.entries) { _, filter ->
                FilterChip(
                    selected = params.filter == filter,
                    onClick = { onSelectFilter(filter) },
                    label = { Text(filter.label) },
                    leadingIcon = if (params.filter == filter) {
                        { Icon(Icons.Outlined.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    } else null,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = Color.White,
                        selectedLeadingIconColor = Color.White,
                        labelColor = Color.White.copy(alpha = 0.85f)
                    )
                )
            }
        }

        // Retake / Accept Buttons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onRetake,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("scanner_retake_button"),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.4f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Retake")
            }
            Button(
                onClick = onAccept,
                modifier = Modifier
                    .weight(1.4f)
                    .height(50.dp)
                    .testTag("scanner_accept_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Keep Page")
            }
        }
    }
}

@Composable
private fun ScannedThumbChip(
    index: Int,
    total: Int,
    page: WorkingPage,
    onPreview: () -> Unit,
    onEdit: () -> Unit,
    onMoveLeft: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF281F2E)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(width = 64.dp, height = 76.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onPreview)
            ) {
                AsyncImage(
                    model = File(page.renderedPath),
                    contentDescription = "Page ${index + 1}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(3.dp)
                ) {
                    Text(
                        text = "${index + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (index > 0) {
                    IconButton(onClick = onMoveLeft, modifier = Modifier.size(26.dp)) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Move page earlier",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                IconButton(onClick = onEdit, modifier = Modifier.size(26.dp)) {
                    Icon(
                        Icons.Outlined.Edit,
                        contentDescription = "Edit page",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(26.dp)) {
                    Icon(
                        Icons.Outlined.Delete,
                        contentDescription = "Delete page",
                        tint = Color(0xFFFF8A9B),
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}
