package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.model.DocumentEntity
import com.example.data.model.DocumentFileType
import com.example.data.model.PageEditParams
import com.example.engine.FileExportHelper
import com.example.ui.components.ProcessingOverlay
import com.example.ui.navigation.PinkScanRoutes
import com.example.ui.screens.CompressPdfScreen
import com.example.ui.screens.DocumentsScreen
import com.example.ui.screens.GalleryWorkspaceScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ImageEditorScreen
import com.example.ui.screens.MergePdfScreen
import com.example.ui.screens.OcrScreen
import com.example.ui.screens.PdfBuilderScreen
import com.example.ui.screens.PdfEditorScreen
import com.example.ui.screens.PdfToImagesScreen
import com.example.ui.screens.PdfViewerScreen
import com.example.ui.screens.ScannerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplitPdfScreen
import com.example.ui.screens.ToolsHubScreen
import com.example.ui.theme.PinkScanTheme
import com.example.viewmodel.PinkScanViewModel
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: PinkScanViewModel = viewModel()
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()

            PinkScanTheme(
                themeMode = prefs.themeMode,
                accentPreset = prefs.accentPreset
            ) {
                PinkScanApp(viewModel = viewModel)
            }
        }
    }
}

private data class BottomNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@Composable
fun PinkScanApp(viewModel: PinkScanViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val documents by viewModel.documents.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val storageStats by viewModel.storageStats.collectAsStateWithLifecycle()
    val processing by viewModel.processing.collectAsStateWithLifecycle()
    val workingPages by viewModel.workingPages.collectAsStateWithLifecycle()
    val editingPageId by viewModel.editingPageId.collectAsStateWithLifecycle()
    val editingLibraryImageDoc by viewModel.editingLibraryImageDoc.collectAsStateWithLifecycle()
    val pdfConfig by viewModel.pdfConfig.collectAsStateWithLifecycle()
    val ocrState by viewModel.ocrState.collectAsStateWithLifecycle()
    val compressState by viewModel.compressState.collectAsStateWithLifecycle()
    val pdfToImagesOutput by viewModel.pdfToImagesOutput.collectAsStateWithLifecycle()
    val pdfEditorState by viewModel.pdfEditorState.collectAsStateWithLifecycle()
    val homeSearchQuery by viewModel.homeSearchQuery.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.snackbar.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Export Document Launcher (SAF CreateDocument)
    var pendingExportDoc by remember { mutableStateOf<DocumentEntity?>(null) }
    val exportPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val doc = pendingExportDoc
        pendingExportDoc = null
        if (uri != null && doc != null) {
            scope.launch {
                val res = FileExportHelper.copyFileToExportUri(context, File(doc.filePath), uri)
                if (res.isSuccess) {
                    viewModel.markDocumentExported(doc.id)
                    viewModel.emitMessage("Saved \"${doc.title}.pdf\" to device")
                } else {
                    viewModel.emitMessage(res.exceptionOrNull()?.localizedMessage ?: "Export failed.")
                }
            }
        }
    }

    val exportImageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/*")
    ) { uri ->
        val doc = pendingExportDoc
        pendingExportDoc = null
        if (uri != null && doc != null) {
            scope.launch {
                val res = FileExportHelper.copyFileToExportUri(context, File(doc.filePath), uri)
                if (res.isSuccess) {
                    viewModel.markDocumentExported(doc.id)
                    viewModel.emitMessage("Saved image \"${doc.title}\" to device")
                } else {
                    viewModel.emitMessage(res.exceptionOrNull()?.localizedMessage ?: "Export failed.")
                }
            }
        }
    }

    var pendingExportTxt by remember { mutableStateOf<String?>(null) }
    val exportTxtLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        val text = pendingExportTxt
        pendingExportTxt = null
        if (uri != null && text != null) {
            scope.launch {
                val res = FileExportHelper.writeTextToExportUri(context, text, uri)
                if (res.isSuccess) {
                    viewModel.emitMessage("Saved extracted text as .txt")
                } else {
                    viewModel.emitMessage(res.exceptionOrNull()?.localizedMessage ?: "Failed to save .txt file.")
                }
            }
        }
    }

    // Import Files Launcher (PDFs and Images)
    val importFilesLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importFiles(uris)
        }
    }

    // Import single PDF directly into PDF Editor
    val importPdfForEditLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importFiles(listOf(uri)) { imported ->
                if (imported != null && imported.fileType == DocumentFileType.PDF) {
                    viewModel.loadPdfForEditing(imported.id)
                    navController.navigate(PinkScanRoutes.pdfEditor(imported.id))
                } else {
                    viewModel.emitMessage("Please choose a PDF file to edit.")
                }
            }
        }
    }

    // Pick single image directly into Image Editor
    val pickImageForEditorLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.startEditingStandaloneUri(uri) {
                navController.navigate(PinkScanRoutes.IMAGE_EDITOR)
            }
        }
    }

    fun exportDocument(doc: DocumentEntity) {
        pendingExportDoc = doc
        val cleanName = doc.title.replace(Regex("[^a-zA-Z0-9._ -]"), "_").ifBlank { "PinkScan_Doc" }
        if (doc.fileType == DocumentFileType.PDF) {
            exportPdfLauncher.launch("$cleanName.pdf")
        } else {
            val ext = File(doc.filePath).extension.ifBlank { "jpg" }
            exportImageLauncher.launch("$cleanName.$ext")
        }
    }

    fun shareDocument(doc: DocumentEntity) {
        val res = FileExportHelper.shareFile(context, File(doc.filePath), doc.mimeType, doc.title)
        if (res.isSuccess) {
            viewModel.markDocumentExported(doc.id)
        } else {
            viewModel.emitMessage(res.exceptionOrNull()?.localizedMessage ?: "Unable to share file.")
        }
    }

    fun openDocumentForEdit(doc: DocumentEntity) {
        if (doc.fileType == DocumentFileType.PDF) {
            viewModel.loadPdfForEditing(doc.id)
            navController.navigate(PinkScanRoutes.pdfEditor(doc.id))
        } else {
            viewModel.startEditingStandaloneImage(doc)
            navController.navigate(PinkScanRoutes.IMAGE_EDITOR)
        }
    }

    val navTabs = remember {
        listOf(
            BottomNavTab(PinkScanRoutes.HOME, "Home", Icons.Rounded.Home, Icons.Outlined.Home),
            BottomNavTab(PinkScanRoutes.DOCUMENTS, "Documents", Icons.Rounded.Folder, Icons.Outlined.Folder),
            BottomNavTab(PinkScanRoutes.TOOLS, "Tools", Icons.Rounded.Build, Icons.Outlined.Build),
            BottomNavTab(PinkScanRoutes.SETTINGS, "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings)
        )
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showTopLevelNav = currentRoute in setOf(
        PinkScanRoutes.HOME,
        PinkScanRoutes.DOCUMENTS,
        PinkScanRoutes.TOOLS,
        PinkScanRoutes.SETTINGS
    )

    fun navigateTopTab(route: String) {
        navController.navigate(route) {
            popUpTo(PinkScanRoutes.HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Box(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.fillMaxSize()) {
                if (showTopLevelNav && useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        navTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag("nav_tab_${tab.route}")
                            )
                        }
                    }
                }

                Scaffold(
                    modifier = Modifier.weight(1f),
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = if (showTopLevelNav) WindowInsets.safeDrawing else WindowInsets(0, 0, 0, 0),
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        if (showTopLevelNav && !useNavRail) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                windowInsets = WindowInsets.navigationBars
                            ) {
                                navTabs.forEach { tab ->
                                    val selected = currentRoute == tab.route
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateTopTab(tab.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = { Text(tab.label) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                        ),
                                        modifier = Modifier.testTag("nav_tab_${tab.route}")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    val topLevelModifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .let { mod ->
                            if (useNavRail) mod.widthIn(max = 880.dp) else mod
                        }

                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = PinkScanRoutes.HOME
                        ) {
                            composable(PinkScanRoutes.HOME) {
                                HomeScreen(
                                    documents = documents,
                                    folders = folders,
                                    storageStats = storageStats,
                                    searchQuery = homeSearchQuery,
                                    onSearchQueryChange = viewModel::setHomeSearchQuery,
                                    onOpenSettings = { navigateTopTab(PinkScanRoutes.SETTINGS) },
                                    onScanDocument = { navController.navigate(PinkScanRoutes.SCANNER) },
                                    onImagesToPdf = { navController.navigate(PinkScanRoutes.GALLERY) },
                                    onCreatePdf = {
                                        viewModel.preparePdfConfigFromDefaults()
                                        if (workingPages.isEmpty()) navController.navigate(PinkScanRoutes.GALLERY)
                                        else navController.navigate(PinkScanRoutes.PDF_BUILDER)
                                    },
                                    onImportFiles = {
                                        importFilesLauncher.launch(arrayOf("application/pdf", "image/*"))
                                    },
                                    onOpenMerge = { navController.navigate(PinkScanRoutes.TOOL_MERGE) },
                                    onOpenSplit = { navController.navigate(PinkScanRoutes.TOOL_SPLIT) },
                                    onOpenCompress = { navController.navigate(PinkScanRoutes.TOOL_COMPRESS) },
                                    onEditImage = {
                                        pickImageForEditorLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    onOpenOcr = { navController.navigate(PinkScanRoutes.TOOL_OCR) },
                                    onOpenPdfToImages = { navController.navigate(PinkScanRoutes.TOOL_PDF_TO_IMAGES) },
                                    onOrganizeFiles = { navigateTopTab(PinkScanRoutes.DOCUMENTS) },
                                    onOpenDocument = { doc -> navController.navigate(PinkScanRoutes.pdfViewer(doc.id)) },
                                    onEditDocument = ::openDocumentForEdit,
                                    onToggleStar = viewModel::toggleStar,
                                    onRenameDocument = viewModel::renameDocument,
                                    onMoveDocument = viewModel::moveDocumentToFolder,
                                    onCreateFolder = viewModel::createFolder,
                                    onDuplicateDocument = viewModel::duplicateDocument,
                                    onShareDocument = ::shareDocument,
                                    onExportDocument = ::exportDocument,
                                    onDeleteDocument = viewModel::deleteDocument,
                                    modifier = topLevelModifier
                                )
                            }

                            composable(PinkScanRoutes.DOCUMENTS) {
                                DocumentsScreen(
                                    documents = documents,
                                    folders = folders,
                                    storageStats = storageStats,
                                    onOpenDocument = { doc -> navController.navigate(PinkScanRoutes.pdfViewer(doc.id)) },
                                    onEditDocument = ::openDocumentForEdit,
                                    onToggleStar = viewModel::toggleStar,
                                    onRenameDocument = viewModel::renameDocument,
                                    onMoveDocument = viewModel::moveDocumentToFolder,
                                    onDuplicateDocument = viewModel::duplicateDocument,
                                    onShareDocument = ::shareDocument,
                                    onExportDocument = ::exportDocument,
                                    onDeleteDocument = viewModel::deleteDocument,
                                    onDeleteDocuments = viewModel::deleteDocuments,
                                    onCreateFolder = viewModel::createFolder,
                                    onRenameFolder = viewModel::renameFolder,
                                    onDeleteFolder = viewModel::deleteFolder,
                                    onScanDocument = { navController.navigate(PinkScanRoutes.SCANNER) },
                                    modifier = topLevelModifier
                                )
                            }

                            composable(PinkScanRoutes.TOOLS) {
                                ToolsHubScreen(
                                    onOpenMerge = { navController.navigate(PinkScanRoutes.TOOL_MERGE) },
                                    onOpenSplit = { navController.navigate(PinkScanRoutes.TOOL_SPLIT) },
                                    onOpenCompress = { navController.navigate(PinkScanRoutes.TOOL_COMPRESS) },
                                    onOpenPdfToImages = { navController.navigate(PinkScanRoutes.TOOL_PDF_TO_IMAGES) },
                                    onOpenImagesToPdf = { navController.navigate(PinkScanRoutes.GALLERY) },
                                    onOpenOcr = { navController.navigate(PinkScanRoutes.TOOL_OCR) },
                                    onEditImage = {
                                        pickImageForEditorLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    onImportPdfToEdit = {
                                        importPdfForEditLauncher.launch(arrayOf("application/pdf"))
                                    },
                                    modifier = topLevelModifier
                                )
                            }

                            composable(PinkScanRoutes.SETTINGS) {
                                SettingsScreen(
                                    preferences = preferences,
                                    storageStats = storageStats,
                                    onSetThemeMode = viewModel::setThemeMode,
                                    onSetAccentPreset = viewModel::setAccentPreset,
                                    onSetDefaultPageSize = viewModel::setDefaultPageSize,
                                    onSetDefaultOrientation = viewModel::setDefaultOrientation,
                                    onSetDefaultImageQuality = viewModel::setDefaultImageQuality,
                                    onSetAutoSave = viewModel::setAutoSaveToLibrary,
                                    onSetDefaultOcrLanguage = viewModel::setDefaultOcrLanguage,
                                    onClearTemporaryFiles = viewModel::clearTemporaryFiles,
                                    onClearAllData = viewModel::clearAllLocalData,
                                    modifier = topLevelModifier
                                )
                            }

                            composable(PinkScanRoutes.SCANNER) {
                                ScannerScreen(
                                    workingPages = workingPages,
                                    createCaptureFile = { viewModel.repository.createWorkspaceImageFile("jpg") },
                                    onAcceptScannedPage = { file, params ->
                                        viewModel.addScannedPageFile(file, params)
                                    },
                                    onImportGalleryUris = { uris ->
                                        viewModel.addGalleryImages(uris)
                                    },
                                    onRemovePage = viewModel::removeWorkingPage,
                                    onMovePage = viewModel::moveWorkingPage,
                                    onEditPage = { pageId ->
                                        viewModel.startEditingWorkingPage(pageId)
                                        navController.navigate(PinkScanRoutes.IMAGE_EDITOR)
                                    },
                                    onContinueToPdf = {
                                        viewModel.preparePdfConfigFromDefaults()
                                        navController.navigate(PinkScanRoutes.PDF_BUILDER)
                                    },
                                    onNavigateBack = { navController.popBackStack() },
                                    onShowMessage = viewModel::emitMessage
                                )
                            }

                            composable(PinkScanRoutes.GALLERY) {
                                GalleryWorkspaceScreen(
                                    workingPages = workingPages,
                                    isBusy = processing.isProcessing,
                                    onAddImages = { uris -> viewModel.addGalleryImages(uris) },
                                    onOpenScanner = { navController.navigate(PinkScanRoutes.SCANNER) },
                                    onMovePage = viewModel::moveWorkingPage,
                                    onRotatePage = { id -> viewModel.quickRotateWorkingPage(id, 90) },
                                    onEditPage = { id ->
                                        viewModel.startEditingWorkingPage(id)
                                        navController.navigate(PinkScanRoutes.IMAGE_EDITOR)
                                    },
                                    onRemovePage = viewModel::removeWorkingPage,
                                    onClearAll = viewModel::clearWorkingPages,
                                    onContinueToPdf = {
                                        viewModel.preparePdfConfigFromDefaults()
                                        navController.navigate(PinkScanRoutes.PDF_BUILDER)
                                    },
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }

                            composable(PinkScanRoutes.IMAGE_EDITOR) {
                                val workingPage = workingPages.firstOrNull { it.id == editingPageId }
                                val path = workingPage?.originalPath ?: editingLibraryImageDoc?.filePath
                                val initParams = workingPage?.editParams ?: PageEditParams()
                                if (path != null) {
                                    ImageEditorScreen(
                                        sourceImagePath = path,
                                        initialParams = initParams,
                                        isBusy = processing.isProcessing,
                                        onSave = { newParams ->
                                            viewModel.saveEditedImage(newParams) {
                                                navController.popBackStack()
                                            }
                                        },
                                        onNavigateBack = { navController.popBackStack() }
                                    )
                                } else {
                                    LaunchedEffect(Unit) { navController.popBackStack() }
                                }
                            }

                            composable(PinkScanRoutes.PDF_BUILDER) {
                                PdfBuilderScreen(
                                    workingPages = workingPages,
                                    config = pdfConfig,
                                    isBusy = processing.isProcessing,
                                    onUpdateConfig = viewModel::updatePdfConfig,
                                    onGeneratePdf = {
                                        viewModel.generatePdfFromWorkspace { createdDocId ->
                                            viewModel.clearWorkingPages()
                                            navController.navigate(PinkScanRoutes.pdfViewer(createdDocId)) {
                                                popUpTo(PinkScanRoutes.HOME) { inclusive = false }
                                            }
                                        }
                                    },
                                    onAddMorePages = { navController.navigate(PinkScanRoutes.GALLERY) },
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }

                            composable(
                                route = PinkScanRoutes.PDF_VIEWER,
                                arguments = listOf(navArgument("docId") { type = NavType.LongType })
                            ) { entry ->
                                val docId = entry.arguments?.getLong("docId") ?: -1L
                                val doc = documents.firstOrNull { it.id == docId }
                                PdfViewerScreen(
                                    document = doc,
                                    onNavigateBack = { navController.popBackStack() },
                                    onRename = viewModel::renameDocument,
                                    onToggleStar = viewModel::toggleStar,
                                    onShare = ::shareDocument,
                                    onExport = ::exportDocument,
                                    onEditDocument = ::openDocumentForEdit
                                )
                            }

                            composable(
                                route = PinkScanRoutes.PDF_EDITOR,
                                arguments = listOf(navArgument("docId") { type = NavType.LongType })
                            ) {
                                PdfEditorScreen(
                                    state = pdfEditorState,
                                    isBusy = processing.isProcessing,
                                    onAddImages = viewModel::pdfEditorAddImages,
                                    onDeletePage = viewModel::pdfEditorDeletePage,
                                    onMovePage = viewModel::pdfEditorMovePage,
                                    onRotatePage = viewModel::pdfEditorRotatePage,
                                    onToggleSelectExtract = viewModel::pdfEditorToggleExtractSelection,
                                    onAddAnnotation = viewModel::pdfEditorAddAnnotation,
                                    onRemoveAnnotation = viewModel::pdfEditorRemoveAnnotation,
                                    onSetWatermark = viewModel::pdfEditorSetWatermark,
                                    onSetShowPageNumbers = viewModel::pdfEditorSetShowPageNumbers,
                                    onSaveCopy = { extractOnly ->
                                        viewModel.saveEditedPdfCopy(extractOnly) { newDocId ->
                                            navController.navigate(PinkScanRoutes.pdfViewer(newDocId)) {
                                                popUpTo(PinkScanRoutes.HOME) { inclusive = false }
                                            }
                                        }
                                    },
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }

                            composable(PinkScanRoutes.TOOL_MERGE) {
                                MergePdfScreen(
                                    allDocuments = documents,
                                    isBusy = processing.isProcessing,
                                    onImportPdfs = { importFilesLauncher.launch(arrayOf("application/pdf")) },
                                    onMerge = { list, name ->
                                        viewModel.mergePdfDocuments(list, name) { newId ->
                                            navController.navigate(PinkScanRoutes.pdfViewer(newId))
                                        }
                                    },
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }

                            composable(PinkScanRoutes.TOOL_SPLIT) {
                                SplitPdfScreen(
                                    allDocuments = documents,
                                    isBusy = processing.isProcessing,
                                    onImportPdf = { importFilesLauncher.launch(arrayOf("application/pdf")) },
                                    onExtractRange = { doc, range, name ->
                                        viewModel.splitPdfExtractRange(doc, range, name) { newId ->
                                            navController.navigate(PinkScanRoutes.pdfViewer(newId))
                                        }
                                    },
                                    onSplitAllIndividual = { doc ->
                                        viewModel.splitPdfIntoIndividualFiles(doc) {
                                            navigateTopTab(PinkScanRoutes.DOCUMENTS)
                                        }
                                    },
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }

                            composable(PinkScanRoutes.TOOL_COMPRESS) {
                                CompressPdfScreen(
                                    allDocuments = documents,
                                    state = compressState,
                                    isBusy = processing.isProcessing,
                                    onImportPdf = { importFilesLauncher.launch(arrayOf("application/pdf")) },
                                    onSelectDoc = viewModel::selectCompressDoc,
                                    onSelectLevel = viewModel::setCompressionLevel,
                                    onCompress = viewModel::runCompressPdf,
                                    onOpenSavedDoc = { id -> navController.navigate(PinkScanRoutes.pdfViewer(id)) },
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }

                            composable(PinkScanRoutes.TOOL_PDF_TO_IMAGES) {
                                PdfToImagesScreen(
                                    allDocuments = documents,
                                    generatedImages = pdfToImagesOutput,
                                    isBusy = processing.isProcessing,
                                    onImportPdf = { importFilesLauncher.launch(arrayOf("application/pdf")) },
                                    onConvert = viewModel::runPdfToImages,
                                    onShareImage = ::shareDocument,
                                    onExportImage = ::exportDocument,
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }

                            composable(PinkScanRoutes.TOOL_OCR) {
                                OcrScreen(
                                    allDocuments = documents,
                                    state = ocrState,
                                    isBusy = processing.isProcessing,
                                    onSelectDocument = viewModel::selectOcrDocument,
                                    onSelectExternalUri = viewModel::selectOcrExternalUri,
                                    onSelectLanguage = viewModel::setOcrLanguage,
                                    onRunOcr = viewModel::runOcrExtraction,
                                    onTextChanged = viewModel::updateOcrExtractedText,
                                    onCopyText = { text ->
                                        FileExportHelper.copyToClipboard(context, "PinkScan OCR", text)
                                        viewModel.emitMessage("Copied extracted text to clipboard")
                                    },
                                    onDownloadTxt = { text ->
                                        pendingExportTxt = text
                                        exportTxtLauncher.launch("${FileExportHelper.defaultPdfFileName("OCR")}.txt")
                                    },
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }
                        }
                    }
                }
            }

            // Global Modal Progress Overlay
            ProcessingOverlay(state = processing)
        }
    }
}
