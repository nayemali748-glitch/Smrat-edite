package com.example.ui

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CustomFontEntity
import com.example.data.DocumentProject
import com.example.data.DocumentSourceType
import com.example.data.FontAnalysisRepository
import com.example.data.FontCategory
import com.example.data.FontFileParser
import com.example.data.FontProfile
import com.example.data.FontStyleVariant
import com.example.data.GeminiMultimodalFontAnalyzer
import com.example.data.LocalFontCatalog
import com.example.data.LocalHeuristicFontAnalysisRepository
import com.example.data.PdfFontInspector
import com.example.data.ProxySessionConfig
import com.example.data.SavedProjectEntity
import com.example.data.ScriptType
import com.example.data.SmartEditDatabase
import com.example.data.TextAlignmentMode
import com.example.data.TextRegion
import com.example.engine.DocumentRenderer
import com.example.engine.SampleDocumentGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

sealed interface AnalysisUiState {
    data object Idle : AnalysisUiState
    data class Loading(val message: String) : AnalysisUiState
    data class Ready(val notice: String) : AnalysisUiState
    data class Error(val message: String) : AnalysisUiState
}

enum class StudioTab(val label: String) {
    STUDIO("Studio"),
    FONTS("Fonts"),
    REPORT("Report")
}

data class ActiveEditorState(
    val project: DocumentProject? = null,
    val originalBitmap: Bitmap? = null,
    val renderedBitmap: Bitmap? = null,
    val selectedRegionId: String? = null,
    val showRegionBoxes: Boolean = true,
    val compareOriginal: Boolean = false,
    val previewOriginalCrop: Bitmap? = null,
    val previewEditedCrop: Bitmap? = null,
    val previewModeSideBySide: Boolean = true,
    val previewShowGuides: Boolean = true,
    val activeUndoStack: List<List<TextRegion>> = emptyList(),
    val showFontReportSheet: Boolean = false,
    val showEditSheet: Boolean = false,
    val showLivePreviewScreen: Boolean = false,
    val isInEditor: Boolean = false,
    val isAiAnalyzingRegion: Boolean = false,
    val proxyConfigured: Boolean = false
) {
    val selectedRegion: TextRegion?
        get() = project?.regions?.firstOrNull { it.id == selectedRegionId }
}

class SmartEditViewModel(application: Application) : AndroidViewModel(application) {
    private val db = SmartEditDatabase.getInstance(application)
    private val fontDao = db.customFontDao()
    private val projectDao = db.savedProjectDao()
    private val analysisRepo: FontAnalysisRepository = LocalHeuristicFontAnalysisRepository()
    private val heuristicAnalyzer = LocalHeuristicFontAnalysisRepository()

    val isCloudAiEnabled: Boolean get() = analysisRepo.isCloudAiEnabled

    private val _selectedTab = MutableStateFlow(StudioTab.STUDIO)
    val selectedTab: StateFlow<StudioTab> = _selectedTab.asStateFlow()

    private val _analysisState = MutableStateFlow<AnalysisUiState>(AnalysisUiState.Idle)
    val analysisState: StateFlow<AnalysisUiState> = _analysisState.asStateFlow()

    private val _customFonts = MutableStateFlow<List<FontProfile>>(emptyList())
    val customFonts: StateFlow<List<FontProfile>> = _customFonts.asStateFlow()

    private val _recentProjects = MutableStateFlow<List<SavedProjectEntity>>(emptyList())
    val recentProjects: StateFlow<List<SavedProjectEntity>> = _recentProjects.asStateFlow()

    private val _sampleThumbnails = MutableStateFlow<Map<Int, Bitmap>>(emptyMap())
    val sampleThumbnails: StateFlow<Map<Int, Bitmap>> = _sampleThumbnails.asStateFlow()

    private val _editor = MutableStateFlow(ActiveEditorState())
    val editor: StateFlow<ActiveEditorState> = _editor.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events.asSharedFlow()

    init {
        observePersistence()
        pregenerateSampleThumbnails()
    }

    private fun observePersistence() {
        viewModelScope.launch {
            fontDao.observeAll().collect { entities ->
                _customFonts.value = entities.map { entity ->
                    val scripts = buildSet {
                        add(ScriptType.LATIN)
                        add(ScriptType.NUMERIC)
                        if (entity.supportsBengali) add(ScriptType.BENGALI)
                        if (entity.supportsDevanagari) add(ScriptType.DEVANAGARI)
                    }
                    FontProfile(
                        id = entity.id,
                        displayName = entity.displayName,
                        familyName = entity.familyName,
                        category = FontCategory.CUSTOM,
                        supportedScripts = scripts,
                        isMonospace = entity.isMonospace,
                        isCustom = true,
                        customFilePath = entity.filePath,
                        matraSupport = entity.supportsBengali,
                        description = "Uploaded custom font (${entity.styleLabel})",
                        samplePreview = if (entity.supportsBengali) {
                            "বাংলা নমুনা • Aa 123"
                        } else {
                            "Aa Bb Gg 0123456789"
                        }
                    )
                }
            }
        }
        viewModelScope.launch {
            projectDao.observeRecent().collect { list ->
                _recentProjects.value = list
            }
        }
    }

    private fun pregenerateSampleThumbnails() {
        viewModelScope.launch(Dispatchers.Default) {
            val ctx = getApplication<Application>()
            val map = mutableMapOf<Int, Bitmap>()
            SampleDocumentGenerator.specs.forEach { spec ->
                val (_, fullBmp) = SampleDocumentGenerator.generate(ctx, spec.index)
                val thumbW = 360
                val thumbH = (fullBmp.height * (thumbW.toFloat() / fullBmp.width)).toInt().coerceAtLeast(1)
                map[spec.index] = Bitmap.createScaledBitmap(fullBmp, thumbW, thumbH, true)
                fullBmp.recycle()
            }
            _sampleThumbnails.value = map
        }
    }

    fun allFonts(): List<FontProfile> = _customFonts.value + LocalFontCatalog.bundledFonts

    fun selectTab(tab: StudioTab) {
        _selectedTab.value = tab
    }

    fun openSampleDocument(index: Int) {
        viewModelScope.launch {
            _analysisState.value = AnalysisUiState.Loading("Analyzing typography & regions...")
            try {
                val (project, bmp) = withContext(Dispatchers.Default) {
                    SampleDocumentGenerator.generate(getApplication(), index)
                }
                val firstRegionId = project.regions.firstOrNull()?.id
                _editor.value = ActiveEditorState(
                    project = project,
                    originalBitmap = bmp,
                    renderedBitmap = bmp,
                    selectedRegionId = firstRegionId,
                    showRegionBoxes = true,
                    isInEditor = true
                )
                persistProjectSummary(project)
                _analysisState.value = AnalysisUiState.Ready(
                    "${project.regions.size} text regions analyzed (${project.distinctFontCount} fonts)."
                )
            } catch (e: Exception) {
                _analysisState.value = AnalysisUiState.Error(e.localizedMessage ?: "Failed to load test document.")
            }
        }
    }

    fun openUploadedImage(uri: Uri) {
        viewModelScope.launch {
            _analysisState.value = AnalysisUiState.Loading("Sampling strokes & background pixels...")
            try {
                val ctx = getApplication<Application>()
                val displayName = resolveDisplayName(uri) ?: "Uploaded Document"
                val bmp = withContext(Dispatchers.IO) {
                    decodeScaledBitmap(uri, maxDimension = 1800)
                } ?: throw IllegalStateException("Could not decode image file.")

                val regions = withContext(Dispatchers.Default) {
                    analysisRepo.analyzeDocument(
                        bitmap = bmp,
                        sourceType = DocumentSourceType.SCANNED_IMAGE,
                        embeddedPdfFonts = emptyList(),
                        customFonts = _customFonts.value
                    )
                }
                val project = DocumentProject(
                    id = "img_${UUID.randomUUID().toString().take(8)}",
                    title = displayName.substringBeforeLast('.').take(28),
                    subtitle = "Uploaded image • Local heuristic sampling",
                    categoryTag = "IMAGE",
                    sourceType = DocumentSourceType.SCANNED_IMAGE,
                    width = bmp.width,
                    height = bmp.height,
                    isScannedPaper = true,
                    regions = regions,
                    sourceUriString = uri.toString()
                )
                _editor.value = ActiveEditorState(
                    project = project,
                    originalBitmap = bmp,
                    renderedBitmap = bmp,
                    selectedRegionId = regions.firstOrNull()?.id,
                    showRegionBoxes = true,
                    isInEditor = true
                )
                persistProjectSummary(project)
                _analysisState.value = AnalysisUiState.Ready(
                    analysisRepo.engineStatusLabel
                )
            } catch (e: Exception) {
                _analysisState.value = AnalysisUiState.Error(e.localizedMessage ?: "Failed to open image.")
                _events.tryEmit("Image import failed: ${e.localizedMessage ?: "Unknown error"}")
            }
        }
    }

    fun openUploadedPdf(uri: Uri) {
        viewModelScope.launch {
            _analysisState.value = AnalysisUiState.Loading("Inspecting PDF embedded fonts...")
            try {
                val ctx = getApplication<Application>()
                val displayName = resolveDisplayName(uri) ?: "Imported PDF"
                val (inspection, pageBmp, pageCount) = withContext(Dispatchers.IO) {
                    val info = PdfFontInspector.inspect(ctx, uri)
                    val pfd = ctx.contentResolver.openFileDescriptor(uri, "r")
                        ?: throw IllegalStateException("Unable to open PDF descriptor.")
                    pfd.use { descriptor ->
                        PdfRenderer(descriptor).use { renderer ->
                            val count = renderer.pageCount.coerceAtLeast(1)
                            val page = renderer.openPage(0)
                            val scale = (1440f / page.width.coerceAtLeast(1)).coerceIn(1f, 2.5f)
                            val bmpW = (page.width * scale).toInt().coerceAtLeast(1)
                            val bmpH = (page.height * scale).toInt().coerceAtLeast(1)
                            val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(android.graphics.Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            page.close()
                            Triple(info, bmp, count)
                        }
                    }
                }

                val sourceType = if (inspection.embeddedFonts.isNotEmpty()) {
                    DocumentSourceType.PDF_EMBEDDED
                } else {
                    DocumentSourceType.PDF_SCANNED
                }

                val regions = withContext(Dispatchers.Default) {
                    analysisRepo.analyzeDocument(
                        bitmap = pageBmp,
                        sourceType = sourceType,
                        embeddedPdfFonts = inspection.embeddedFonts,
                        customFonts = _customFonts.value
                    )
                }

                val project = DocumentProject(
                    id = "pdf_${UUID.randomUUID().toString().take(8)}",
                    title = displayName.substringBeforeLast('.').take(28),
                    subtitle = if (inspection.embeddedFonts.isNotEmpty()) {
                        "${inspection.embeddedFonts.size} embedded PDF font(s) found"
                    } else {
                        "Image-only scanned PDF • Substitute mode"
                    },
                    categoryTag = if (inspection.embeddedFonts.isNotEmpty()) "PDF VECTOR" else "PDF SCAN",
                    sourceType = sourceType,
                    width = pageBmp.width,
                    height = pageBmp.height,
                    pageCount = pageCount,
                    isScannedPaper = sourceType == DocumentSourceType.PDF_SCANNED,
                    embeddedPdfFonts = inspection.embeddedFonts,
                    regions = regions,
                    sourceUriString = uri.toString()
                )
                _editor.value = ActiveEditorState(
                    project = project,
                    originalBitmap = pageBmp,
                    renderedBitmap = pageBmp,
                    selectedRegionId = regions.firstOrNull()?.id,
                    showRegionBoxes = true,
                    isInEditor = true
                )
                persistProjectSummary(project)
                _analysisState.value = AnalysisUiState.Ready(
                    if (inspection.embeddedFonts.isNotEmpty()) {
                        "Extracted ${inspection.embeddedFonts.size} PDF font entries."
                    } else {
                        "Scanned PDF detected — no embedded font streams."
                    }
                )
            } catch (e: Exception) {
                _analysisState.value = AnalysisUiState.Error(e.localizedMessage ?: "Failed to inspect PDF.")
                _events.tryEmit("PDF import failed: ${e.localizedMessage ?: "Unsupported PDF"}")
            }
        }
    }

    fun importCustomFont(uri: Uri) {
        viewModelScope.launch {
            try {
                val ctx = getApplication<Application>()
                val rawFileName = resolveDisplayName(uri) ?: "custom_${System.currentTimeMillis()}.ttf"
                val ext = rawFileName.substringAfterLast('.', "ttf").lowercase()
                if (ext !in setOf("ttf", "otf")) {
                    _events.tryEmit("Please select a valid .ttf or .otf font file.")
                    return@launch
                }
                val fontDir = File(ctx.filesDir, "custom_fonts").apply { mkdirs() }
                val safeId = "custom_${UUID.randomUUID().toString().take(8)}"
                val outFile = File(fontDir, "$safeId.$ext")

                withContext(Dispatchers.IO) {
                    ctx.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(outFile).use { output -> input.copyTo(output) }
                    } ?: throw IllegalStateException("Cannot read font file.")
                }

                val meta = withContext(Dispatchers.IO) { FontFileParser.parse(outFile) }
                val entity = CustomFontEntity(
                    id = safeId,
                    displayName = meta.fullName.take(36),
                    familyName = meta.familyName,
                    styleLabel = meta.subfamilyName,
                    categoryName = FontCategory.CUSTOM.name,
                    supportsBengali = meta.supportsBengaliHint,
                    supportsDevanagari = meta.familyName.contains("devanagari", true) || meta.familyName.contains("hindi", true),
                    isMonospace = meta.isMonospaceHint,
                    filePath = outFile.absolutePath,
                    fileSizeBytes = outFile.length(),
                    addedAtMs = System.currentTimeMillis()
                )
                fontDao.insert(entity)
                _events.tryEmit("Added custom font: ${meta.fullName}")
            } catch (e: Exception) {
                _events.tryEmit("Font upload failed: ${e.localizedMessage ?: "Invalid font file"}")
            }
        }
    }

    fun deleteCustomFont(fontId: String) {
        viewModelScope.launch {
            val existing = _customFonts.value.firstOrNull { it.id == fontId }
            fontDao.deleteById(fontId)
            existing?.customFilePath?.let { path ->
                withContext(Dispatchers.IO) { File(path).delete() }
            }
            _events.tryEmit("Custom font removed.")
        }
    }

    fun closeEditor() {
        _editor.update {
            it.copy(
                isInEditor = false,
                showFontReportSheet = false,
                showEditSheet = false,
                showLivePreviewScreen = false
            )
        }
    }

    fun openCurrentProjectInEditor() {
        if (_editor.value.project != null) {
            _editor.update { it.copy(isInEditor = true) }
        }
    }

    fun openRecentProject(saved: SavedProjectEntity) {
        val sampleIdx = saved.testCaseIndex
        if (sampleIdx != null) {
            openSampleDocument(sampleIdx)
        } else if (!saved.sourceUriString.isNullOrBlank()) {
            val uri = Uri.parse(saved.sourceUriString)
            if (saved.sourceTypeName.startsWith("PDF")) {
                openUploadedPdf(uri)
            } else {
                openUploadedImage(uri)
            }
        }
    }

    fun selectRegion(regionId: String) {
        _editor.update { it.copy(selectedRegionId = regionId) }
    }

    fun toggleRegionBoxes() {
        _editor.update { it.copy(showRegionBoxes = !it.showRegionBoxes) }
    }

    fun setCompareOriginal(showOriginal: Boolean) {
        _editor.update { it.copy(compareOriginal = showOriginal) }
    }

    fun openFontReport(regionId: String? = null) {
        val state = _editor.value
        val targetId = regionId ?: state.selectedRegionId ?: state.project?.regions?.firstOrNull()?.id
        if (targetId != null) {
            _editor.update {
                it.copy(
                    selectedRegionId = targetId,
                    showFontReportSheet = true,
                    showEditSheet = false
                )
            }
            refreshCropForRegion(targetId)
        }
    }

    fun dismissFontReport() {
        _editor.update { it.copy(showFontReportSheet = false) }
    }

    fun openEditSheet(regionId: String? = null) {
        val state = _editor.value
        val targetId = regionId ?: state.selectedRegionId ?: state.project?.regions?.firstOrNull()?.id
        if (targetId != null) {
            _editor.update {
                it.copy(
                    selectedRegionId = targetId,
                    showEditSheet = true,
                    showFontReportSheet = false
                )
            }
            refreshCropForRegion(targetId)
        }
    }

    fun dismissEditSheet() {
        _editor.update { it.copy(showEditSheet = false) }
    }

    fun openLivePreview(regionId: String? = null) {
        val state = _editor.value
        val targetId = regionId ?: state.selectedRegionId ?: state.project?.regions?.firstOrNull()?.id
        if (targetId != null) {
            _editor.update {
                it.copy(
                    selectedRegionId = targetId,
                    showLivePreviewScreen = true,
                    showEditSheet = false,
                    showFontReportSheet = false
                )
            }
            refreshCropForRegion(targetId)
        }
    }

    fun dismissLivePreview() {
        _editor.update { it.copy(showLivePreviewScreen = false) }
    }

    fun setPreviewSideBySide(sideBySide: Boolean) {
        _editor.update { it.copy(previewModeSideBySide = sideBySide) }
    }

    fun togglePreviewGuides() {
        _editor.update { it.copy(previewShowGuides = !it.previewShowGuides) }
    }

    fun updateSelectedRegion(pushUndo: Boolean = false, transform: (TextRegion) -> TextRegion) {
        val current = _editor.value
        val project = current.project ?: return
        val targetId = current.selectedRegionId ?: return
        val oldRegions = project.regions
        val newRegions = oldRegions.map { region ->
            if (region.id == targetId) {
                val updated = transform(region)
                val newScript = LocalFontCatalog.detectScript(updated.currentText.ifBlank { updated.originalText })
                val updatedBn = LocalFontCatalog.analyzeBengaliMetrics(
                    updated.currentText.ifBlank { updated.originalText },
                    updated.matchReport.estimatedStrokePx
                )
                updated.copy(
                    scriptType = newScript,
                    isModified = true,
                    matchReport = updated.matchReport.copy(bengaliMetrics = updatedBn)
                )
            } else region
        }
        val updatedProject = project.copy(regions = newRegions, lastEditedMs = System.currentTimeMillis())
        _editor.update { state ->
            state.copy(
                project = updatedProject,
                activeUndoStack = if (pushUndo) (state.activeUndoStack + listOf(oldRegions)).takeLast(12) else state.activeUndoStack
            )
        }
        rerenderDocument(updatedProject)
        refreshCropForRegion(targetId)
        viewModelScope.launch { persistProjectSummary(updatedProject) }
    }

    fun applyFontToSelectedRegion(fontId: String) {
        val profile = LocalFontCatalog.resolveProfile(fontId, _customFonts.value)
        updateSelectedRegion(pushUndo = true) { region ->
            region.copy(
                selectedFontId = profile.id,
                editedLetterSpacingEm = if (profile.isMonospace) 0.015f else region.editedLetterSpacingEm
            )
        }
        _events.tryEmit("Matched font set to ${profile.displayName}")
    }

    fun resampleSelectedRegionColors() {
        val state = _editor.value
        val bmp = state.originalBitmap ?: return
        val region = state.selectedRegion ?: return
        val sample = heuristicAnalyzer.sampleRegionMetrics(
            bmp, region.normLeft, region.normTop, region.normRight, region.normBottom
        )
        updateSelectedRegion(pushUndo = true) {
            it.copy(
                editedInkColorInt = sample.inkColor,
                editedBgColorInt = sample.bgColor,
                matchReport = it.matchReport.copy(
                    sampledInkHex = LocalHeuristicFontAnalysisRepository.colorToHex(sample.inkColor),
                    sampledBgHex = LocalHeuristicFontAnalysisRepository.colorToHex(sample.bgColor),
                    estimatedStrokePx = sample.estimatedStrokePx
                )
            )
        }
        _events.tryEmit("Resampled original ink & background colors.")
    }

    fun configureProxySession(proxyUrl: String, bearerToken: String) {
        val validUrl = GeminiMultimodalFontAnalyzer.validateProxyBaseUrl(proxyUrl, com.example.BuildConfig.DEBUG)
        if (validUrl == null) {
            _events.tryEmit("Enter a valid HTTPS proxy URL (HTTP loopback allowed only in debug builds).")
            return
        }
        if (bearerToken.trim().isEmpty()) {
            _events.tryEmit("Enter a short-lived bearer session token from your proxy server.")
            return
        }
        ProxySessionConfig.configure(validUrl, bearerToken)
        _editor.update { it.copy(proxyConfigured = true) }
        _events.tryEmit("Secure server proxy configured in memory for this session.")
    }

    fun clearProxySession() {
        ProxySessionConfig.clear()
        _editor.update { it.copy(proxyConfigured = GeminiMultimodalFontAnalyzer.isProxyConfigured()) }
        _events.tryEmit("Proxy session token cleared from memory.")
    }

    fun analyzeSelectedRegionWithAi() {
        val state = _editor.value
        val project = state.project ?: return
        val region = state.selectedRegion ?: return
        val originalBmp = state.originalBitmap ?: return
        if (state.isAiAnalyzingRegion) return

        viewModelScope.launch {
            _editor.update { it.copy(isAiAnalyzingRegion = true) }
            try {
                val (cropBmp, _) = withContext(Dispatchers.Default) {
                    DocumentRenderer.cropRegionPair(
                        context = getApplication(),
                        originalBitmap = originalBmp,
                        region = region,
                        customFonts = _customFonts.value,
                        marginFraction = 0.015f
                    )
                }
                val updatedReport = analysisRepo.analyzeRegionWithAi(
                    cropBitmap = cropBmp,
                    region = region,
                    embeddedPdfFonts = project.embeddedPdfFonts,
                    availableFonts = allFonts()
                )
                cropBmp.recycle()

                val updatedRegions = project.regions.map { r ->
                    if (r.id == region.id) {
                        r.copy(
                            matchReport = updatedReport,
                            selectedFontId = if (updatedReport.aiVerified) {
                                updatedReport.matchedLocalFontId
                            } else r.selectedFontId,
                            editedStyle = if (updatedReport.aiVerified) {
                                updatedReport.styleVariant
                            } else r.editedStyle
                        )
                    } else r
                }
                val updatedProject = project.copy(
                    regions = updatedRegions,
                    lastEditedMs = System.currentTimeMillis()
                )
                _editor.update { it.copy(project = updatedProject, isAiAnalyzingRegion = false) }
                if (updatedReport.aiVerified) {
                    rerenderDocument(updatedProject)
                    refreshCropForRegion(region.id)
                    _events.tryEmit("Gemini AI classified: ${updatedReport.detectedFontName} (${updatedReport.confidencePercent}%)")
                } else {
                    _events.tryEmit(updatedReport.aiStatusMessage ?: "AI service unavailable.")
                }
                persistProjectSummary(updatedProject)
            } catch (e: Exception) {
                _editor.update { it.copy(isAiAnalyzingRegion = false) }
                _events.tryEmit("AI service unavailable: ${e.localizedMessage ?: "Request failed"}")
            }
        }
    }

    fun acceptSelectedReplacement() {
        updateSelectedRegion(pushUndo = false) { it.copy(isAccepted = true, isModified = true) }
        _editor.update { it.copy(showLivePreviewScreen = false) }
        _events.tryEmit("Replacement accepted — untouched pixels preserved.")
    }

    fun rejectSelectedReplacement() {
        val current = _editor.value
        val project = current.project ?: return
        val targetId = current.selectedRegionId ?: return
        val oldRegions = project.regions
        val newRegions = oldRegions.map { region ->
            if (region.id == targetId) {
                region.copy(
                    currentText = region.originalText,
                    selectedFontId = region.matchReport.matchedLocalFontId,
                    editedStyle = region.matchReport.styleVariant,
                    editedLetterSpacingEm = region.matchReport.charSpacingEm,
                    editedScaleX = 1.0f,
                    editedLineHeight = region.matchReport.lineHeightMult,
                    editedBaselineOffsetPx = 0f,
                    isModified = false,
                    isAccepted = false
                )
            } else region
        }
        val updatedProject = project.copy(regions = newRegions, lastEditedMs = System.currentTimeMillis())
        _editor.update {
            it.copy(
                project = updatedProject,
                showLivePreviewScreen = false,
                activeUndoStack = (it.activeUndoStack + listOf(oldRegions)).takeLast(12)
            )
        }
        rerenderDocument(updatedProject)
        refreshCropForRegion(targetId)
        _events.tryEmit("Replacement rejected — restored original region.")
    }

    fun undoLastChange() {
        val current = _editor.value
        val project = current.project ?: return
        val last = current.activeUndoStack.lastOrNull() ?: return
        val updatedProject = project.copy(regions = last)
        _editor.update {
            it.copy(
                project = updatedProject,
                activeUndoStack = it.activeUndoStack.dropLast(1)
            )
        }
        rerenderDocument(updatedProject)
        current.selectedRegionId?.let { refreshCropForRegion(it) }
        _events.tryEmit("Undid last change.")
    }

    fun exportCurrentDocument() {
        val state = _editor.value
        val bmp = state.renderedBitmap ?: return
        val title = state.project?.title ?: "smart_edit"
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                DocumentRenderer.exportToGallery(getApplication(), bmp, title)
            }
            result.onSuccess { msg -> _events.tryEmit(msg) }
                .onFailure { err -> _events.tryEmit("Export failed: ${err.localizedMessage}") }
        }
    }

    fun shareCurrentDocument(onIntentReady: (Intent) -> Unit) {
        val state = _editor.value
        val bmp = state.renderedBitmap ?: return
        val title = state.project?.title ?: "smart_edit"
        viewModelScope.launch {
            val intent = withContext(Dispatchers.IO) {
                DocumentRenderer.buildShareIntent(getApplication(), bmp, title)
            }
            if (intent != null) {
                onIntentReady(intent)
            } else {
                _events.tryEmit("Could not prepare share image.")
            }
        }
    }

    private fun rerenderDocument(project: DocumentProject) {
        val orig = _editor.value.originalBitmap ?: return
        val customs = _customFonts.value
        viewModelScope.launch(Dispatchers.Default) {
            val rendered = DocumentRenderer.renderDocument(
                context = getApplication(),
                originalBitmap = orig,
                regions = project.regions,
                customFonts = customs,
                includeUnaccepted = true
            )
            _editor.update { state ->
                if (state.project?.id == project.id) state.copy(renderedBitmap = rendered) else state
            }
        }
    }

    private fun refreshCropForRegion(regionId: String) {
        val state = _editor.value
        val orig = state.originalBitmap ?: return
        val region = state.project?.regions?.firstOrNull { it.id == regionId } ?: return
        val customs = _customFonts.value
        viewModelScope.launch(Dispatchers.Default) {
            val (origCrop, editedCrop) = DocumentRenderer.cropRegionPair(
                context = getApplication(),
                originalBitmap = orig,
                region = region,
                customFonts = customs
            )
            _editor.update { cur ->
                if (cur.selectedRegionId == regionId) {
                    cur.copy(previewOriginalCrop = origCrop, previewEditedCrop = editedCrop)
                } else cur
            }
        }
    }

    private suspend fun persistProjectSummary(project: DocumentProject) {
        projectDao.upsert(
            SavedProjectEntity(
                id = project.id,
                title = project.title,
                subtitle = project.subtitle,
                sourceTypeName = project.sourceType.name,
                primaryTierCode = project.primaryTier.code,
                regionCount = project.regions.size,
                modifiedCount = project.modifiedCount,
                distinctFontCount = project.distinctFontCount,
                testCaseIndex = project.testCaseIndex,
                sourceUriString = project.sourceUriString,
                lastEditedMs = project.lastEditedMs
            )
        )
    }

    private fun decodeScaledBitmap(uri: Uri, maxDimension: Int): Bitmap? {
        val resolver = getApplication<Application>().contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sampleSize = 1
        while (bounds.outWidth / sampleSize > maxDimension || bounds.outHeight / sampleSize > maxDimension) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return try {
            getApplication<Application>().contentResolver.query(
                uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (_: Exception) {
            null
        }
    }
}
