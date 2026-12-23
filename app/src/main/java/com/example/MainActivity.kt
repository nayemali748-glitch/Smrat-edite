package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.FontDownload
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.AnalysisUiState
import com.example.ui.SmartEditViewModel
import com.example.ui.StudioTab
import com.example.ui.screens.EditRegionSheet
import com.example.ui.screens.EditorScreen
import com.example.ui.screens.FontLibraryScreen
import com.example.ui.screens.FontReportSheet
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LivePreviewScreen
import com.example.ui.screens.ReportOverviewScreen
import com.example.ui.theme.SmartEditTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SmartEditTheme {
                SmartEditApp()
            }
        }
    }
}

@Composable
fun SmartEditApp(vm: SmartEditViewModel = viewModel()) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val selectedTab by vm.selectedTab.collectAsStateWithLifecycle()
    val analysisState by vm.analysisState.collectAsStateWithLifecycle()
    val customFonts by vm.customFonts.collectAsStateWithLifecycle()
    val recentProjects by vm.recentProjects.collectAsStateWithLifecycle()
    val sampleThumbnails by vm.sampleThumbnails.collectAsStateWithLifecycle()
    val editor by vm.editor.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        vm.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Zero-permission Photo Picker for JPG / PNG
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) vm.openUploadedImage(uri)
    }

    // Zero-permission Storage Access Framework picker for PDF documents
    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) vm.openUploadedPdf(uri)
    }

    // Zero-permission SAF picker for custom .ttf / .otf fonts (including Bengali custom fonts)
    val fontPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) vm.importCustomFont(uri)
    }

    val launchImagePicker = {
        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
    val launchPdfPicker = {
        pdfPicker.launch(arrayOf("application/pdf"))
    }
    val launchFontPicker = {
        fontPicker.launch(
            arrayOf(
                "font/ttf",
                "font/otf",
                "application/x-font-ttf",
                "application/x-font-opentype",
                "application/octet-stream"
            )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (editor.isInEditor && editor.project != null) {
            if (editor.showLivePreviewScreen && editor.selectedRegion != null) {
                LivePreviewScreen(
                    region = editor.selectedRegion!!,
                    originalCrop = editor.previewOriginalCrop,
                    editedCrop = editor.previewEditedCrop,
                    sideBySide = editor.previewModeSideBySide,
                    showGuides = editor.previewShowGuides,
                    customFonts = customFonts,
                    onBack = vm::dismissLivePreview,
                    onSetSideBySide = vm::setPreviewSideBySide,
                    onToggleGuides = vm::togglePreviewGuides,
                    onAccept = vm::acceptSelectedReplacement,
                    onReject = vm::rejectSelectedReplacement
                )
            } else {
                EditorScreen(
                    state = editor,
                    customFonts = customFonts,
                    onBack = vm::closeEditor,
                    onSelectRegion = vm::selectRegion,
                    onToggleBoxes = vm::toggleRegionBoxes,
                    onToggleCompareOriginal = vm::setCompareOriginal,
                    onOpenFontReport = vm::openFontReport,
                    onOpenEditSheet = vm::openEditSheet,
                    onOpenLivePreview = vm::openLivePreview,
                    onUndo = vm::undoLastChange,
                    onExport = vm::exportCurrentDocument,
                    onShare = {
                        vm.shareCurrentDocument { intent ->
                            context.startActivity(Intent.createChooser(intent, "Share Smart Edit Document"))
                        }
                    }
                )
            }

            if (editor.showFontReportSheet && editor.selectedRegion != null) {
                FontReportSheet(
                    region = editor.selectedRegion!!,
                    originalCrop = editor.previewOriginalCrop,
                    customFonts = customFonts,
                    isAiAnalyzing = editor.isAiAnalyzingRegion,
                    proxyConfigured = editor.proxyConfigured,
                    onRunAiAnalysis = vm::analyzeSelectedRegionWithAi,
                    onConfigureProxy = vm::configureProxySession,
                    onClearProxy = vm::clearProxySession,
                    onDismiss = vm::dismissFontReport,
                    onSelectAlternativeFont = vm::applyFontToSelectedRegion,
                    onOpenEditor = { vm.openEditSheet(editor.selectedRegionId) },
                    onUploadCustomFont = launchFontPicker
                )
            }

            if (editor.showEditSheet && editor.selectedRegion != null) {
                EditRegionSheet(
                    region = editor.selectedRegion!!,
                    customFonts = customFonts,
                    onDismiss = vm::dismissEditSheet,
                    onUpdateRegion = { transform -> vm.updateSelectedRegion(pushUndo = false, transform = transform) },
                    onResampleColors = vm::resampleSelectedRegionColors,
                    onUploadCustomFont = launchFontPicker,
                    onOpenLivePreview = { vm.openLivePreview(editor.selectedRegionId) }
                )
            }
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 720.dp
                if (useRail) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        NavigationRail(
                            modifier = Modifier
                                .fillMaxHeight()
                                .statusBarsPadding(),
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            StudioTab.entries.forEach { tab ->
                                val selected = tab == selectedTab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { vm.selectTab(tab) },
                                    icon = {
                                        Icon(
                                            imageVector = tabIcon(tab, selected),
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .statusBarsPadding()
                        ) {
                            TabContent(
                                tab = selectedTab,
                                sampleThumbnails = sampleThumbnails,
                                recentProjects = recentProjects,
                                editor = editor,
                                customFonts = customFonts,
                                onUploadImage = launchImagePicker,
                                onImportPdf = launchPdfPicker,
                                onImportFont = launchFontPicker,
                                onOpenSample = vm::openSampleDocument,
                                onOpenRecent = vm::openRecentProject,
                                onResumeActive = vm::openCurrentProjectInEditor,
                                onDeleteCustomFont = vm::deleteCustomFont,
                                onJumpToRegion = { regionId ->
                                    vm.selectRegion(regionId)
                                    vm.openCurrentProjectInEditor()
                                    vm.openFontReport(regionId)
                                }
                            )
                        }
                    }
                } else {
                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                                StudioTab.entries.forEach { tab ->
                                    val selected = tab == selectedTab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { vm.selectTab(tab) },
                                        icon = {
                                            Icon(
                                                imageVector = tabIcon(tab, selected),
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = { Text(tab.label) },
                                        modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    ) { innerPadding ->
                        TabContent(
                            tab = selectedTab,
                            sampleThumbnails = sampleThumbnails,
                            recentProjects = recentProjects,
                            editor = editor,
                            customFonts = customFonts,
                            onUploadImage = launchImagePicker,
                            onImportPdf = launchPdfPicker,
                            onImportFont = launchFontPicker,
                            onOpenSample = vm::openSampleDocument,
                            onOpenRecent = vm::openRecentProject,
                            onResumeActive = vm::openCurrentProjectInEditor,
                            onDeleteCustomFont = vm::deleteCustomFont,
                            onJumpToRegion = { regionId ->
                                vm.selectRegion(regionId)
                                vm.openCurrentProjectInEditor()
                                vm.openFontReport(regionId)
                            },
                            modifier = Modifier.padding(innerPadding)
                        )
                    }
                }
            }
        }

        // Loading overlay during image/PDF font inspection
        if (analysisState is AnalysisUiState.Loading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.42f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 8.dp
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 28.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(34.dp))
                        Text(
                            text = (analysisState as AnalysisUiState.Loading).message,
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                }
            }
        }

        // Keep snackbar accessible inside full-screen Editor / Preview too
        if (editor.isInEditor) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 64.dp, start = 16.dp, end = 16.dp)
            ) {
                SnackbarHost(snackbarHostState)
            }
        }
    }
}

@Composable
private fun TabContent(
    tab: StudioTab,
    sampleThumbnails: Map<Int, android.graphics.Bitmap>,
    recentProjects: List<com.example.data.SavedProjectEntity>,
    editor: com.example.ui.ActiveEditorState,
    customFonts: List<com.example.data.FontProfile>,
    onUploadImage: () -> Unit,
    onImportPdf: () -> Unit,
    onImportFont: () -> Unit,
    onOpenSample: (Int) -> Unit,
    onOpenRecent: (com.example.data.SavedProjectEntity) -> Unit,
    onResumeActive: () -> Unit,
    onDeleteCustomFont: (String) -> Unit,
    onJumpToRegion: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    when (tab) {
        StudioTab.STUDIO -> HomeScreen(
            sampleThumbnails = sampleThumbnails,
            recentProjects = recentProjects,
            activeProject = editor.project,
            customFontCount = customFonts.size,
            onUploadImage = onUploadImage,
            onImportPdf = onImportPdf,
            onImportFont = onImportFont,
            onOpenSample = onOpenSample,
            onOpenRecent = onOpenRecent,
            onResumeActive = onResumeActive,
            modifier = modifier
        )

        StudioTab.FONTS -> FontLibraryScreen(
            customFonts = customFonts,
            onImportFont = onImportFont,
            onDeleteCustomFont = onDeleteCustomFont,
            modifier = modifier
        )

        StudioTab.REPORT -> ReportOverviewScreen(
            project = editor.project,
            customFonts = customFonts,
            onSelectRegionAndEdit = onJumpToRegion,
            onOpenSample = { onOpenSample(7) },
            modifier = modifier
        )
    }
}

private fun tabIcon(tab: StudioTab, selected: Boolean) = when (tab) {
    StudioTab.STUDIO -> if (selected) Icons.Rounded.AutoFixHigh else Icons.Outlined.AutoFixHigh
    StudioTab.FONTS -> if (selected) Icons.Rounded.FontDownload else Icons.Outlined.FontDownload
    StudioTab.REPORT -> if (selected) Icons.Rounded.Analytics else Icons.Outlined.Analytics
}
