package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.ImageFitMode
import com.example.data.model.ImageQualityOption
import com.example.data.model.MarginOption
import com.example.data.model.OrientationOption
import com.example.data.model.PageBackgroundOption
import com.example.data.model.PageNumberPosition
import com.example.data.model.PageSizeOption
import com.example.data.model.PdfConfig
import com.example.data.model.WorkingPage
import com.example.engine.PdfEngine

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfBuilderScreen(
    workingPages: List<WorkingPage>,
    config: PdfConfig,
    isBusy: Boolean,
    onUpdateConfig: ((PdfConfig) -> PdfConfig) -> Unit,
    onGeneratePdf: () -> Unit,
    onAddMorePages: () -> Unit,
    onNavigateBack: () -> Unit
) {
    var previewIndex by remember(workingPages.size) { mutableIntStateOf(0) }
    val safeIndex = previewIndex.coerceIn(0, (workingPages.size - 1).coerceAtLeast(0))
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(workingPages, safeIndex, config) {
        val page = workingPages.getOrNull(safeIndex)
        previewBitmap = if (page != null) {
            PdfEngine.renderLivePreviewBitmap(
                page = page,
                config = config,
                pageIndex = safeIndex,
                totalPages = workingPages.size
            )
        } else null
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Create PDF", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "${workingPages.size} page${if (workingPages.size == 1) "" else "s"} ready",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("pdf_builder_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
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
                    onClick = onGeneratePdf,
                    enabled = workingPages.isNotEmpty() && !isBusy,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(16.dp)
                        .height(52.dp)
                        .testTag("generate_pdf_button")
                ) {
                    Icon(Icons.Outlined.PictureAsPdf, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Generate Multi-Page PDF (${workingPages.size} pg)")
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Live PDF Page Preview Card
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Live Page Preview", style = MaterialTheme.typography.titleSmall)
                            if (workingPages.size > 1) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { if (safeIndex > 0) previewIndex = safeIndex - 1 },
                                        enabled = safeIndex > 0
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous preview page")
                                    }
                                    Text(
                                        text = "${safeIndex + 1} / ${workingPages.size}",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                    IconButton(
                                        onClick = { if (safeIndex < workingPages.lastIndex) previewIndex = safeIndex + 1 },
                                        enabled = safeIndex < workingPages.lastIndex
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next preview page")
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val bmp = previewBitmap
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Live PDF page preview",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(8.dp))
                                )
                            } else if (workingPages.isEmpty()) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("No images selected yet", style = MaterialTheme.typography.bodyMedium)
                                    Spacer(Modifier.height(8.dp))
                                    Button(onClick = onAddMorePages) {
                                        Text("Add Images")
                                    }
                                }
                            } else {
                                Text("Rendering preview...", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            // 1. Filename
            item {
                ConfigSectionCard(title = "Document Name") {
                    OutlinedTextField(
                        value = config.fileName,
                        onValueChange = { name -> onUpdateConfig { it.copy(fileName = name) } },
                        label = { Text("PDF Filename") },
                        suffix = { Text(".pdf") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pdf_filename_input")
                    )
                }
            }

            // 2. Page Size & 3. Orientation
            item {
                ConfigSectionCard(title = "Page Dimensions & Orientation") {
                    Text("Page Size", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(PageSizeOption.entries) { size ->
                            PinkChoiceChip(
                                label = size.label,
                                selected = config.pageSize == size,
                                onClick = { onUpdateConfig { it.copy(pageSize = size) } }
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text("Orientation", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(OrientationOption.entries) { orient ->
                            PinkChoiceChip(
                                label = orient.label,
                                selected = config.orientation == orient,
                                onClick = { onUpdateConfig { it.copy(orientation = orient) } }
                            )
                        }
                    }
                }
            }

            // 4. Margins, 10. Background & 11. Image Fitting
            item {
                ConfigSectionCard(title = "Layout, Margins & Fitting") {
                    Text("Margins", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(MarginOption.entries) { margin ->
                            PinkChoiceChip(
                                label = margin.label,
                                selected = config.margins == margin,
                                onClick = { onUpdateConfig { it.copy(margins = margin) } }
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text("Image Fitting", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ImageFitMode.entries) { fit ->
                            PinkChoiceChip(
                                label = fit.label,
                                selected = config.imageFitMode == fit,
                                onClick = { onUpdateConfig { it.copy(imageFitMode = fit) } }
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text("Page Background", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(PageBackgroundOption.entries) { bg ->
                            PinkChoiceChip(
                                label = bg.label,
                                selected = config.background == bg,
                                onClick = { onUpdateConfig { it.copy(background = bg) } }
                            )
                        }
                    }
                }
            }

            // 5. Image Quality
            item {
                ConfigSectionCard(title = "Image Quality & File Size") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ImageQualityOption.entries) { quality ->
                            PinkChoiceChip(
                                label = quality.label,
                                selected = config.imageQuality == quality,
                                onClick = { onUpdateConfig { it.copy(imageQuality = quality) } }
                            )
                        }
                    }
                }
            }

            // 6-9. Page Numbers, White Borders, Grayscale, Optional Watermark
            item {
                ConfigSectionCard(title = "Page Styling & Overlays") {
                    ToggleConfigRow(
                        title = "Show Page Numbers",
                        subtitle = "Display \"Page X of Y\" footer on every page",
                        checked = config.showPageNumbers,
                        onCheckedChange = { v -> onUpdateConfig { it.copy(showPageNumbers = v) } }
                    )
                    if (config.showPageNumbers) {
                        Spacer(Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(PageNumberPosition.entries) { pos ->
                                PinkChoiceChip(
                                    label = "Align ${pos.label}",
                                    selected = config.pageNumberPosition == pos,
                                    onClick = { onUpdateConfig { it.copy(pageNumberPosition = pos) } }
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    ToggleConfigRow(
                        title = "Add White Photo Borders",
                        subtitle = "Frame each page image inside a crisp white mat",
                        checked = config.addWhiteBorders,
                        onCheckedChange = { v -> onUpdateConfig { it.copy(addWhiteBorders = v) } }
                    )

                    Spacer(Modifier.height(10.dp))
                    ToggleConfigRow(
                        title = "Grayscale Conversion",
                        subtitle = "Convert all pages to clean black & gray tones",
                        checked = config.grayscaleConversion,
                        onCheckedChange = { v -> onUpdateConfig { it.copy(grayscaleConversion = v) } }
                    )

                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = config.watermarkText,
                        onValueChange = { wm -> onUpdateConfig { it.copy(watermarkText = wm) } },
                        label = { Text("Optional Watermark (leave blank for none)") },
                        placeholder = { Text("e.g., CONFIDENTIAL or DRAFT") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun ConfigSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun PinkChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = Color.White
        )
    )
}

@Composable
private fun ToggleConfigRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
