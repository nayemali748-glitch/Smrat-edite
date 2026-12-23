package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.Compare
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.GridOff
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DocumentProject
import com.example.data.FontProfile
import com.example.data.LocalFontCatalog
import com.example.data.MatchTier
import com.example.data.TextRegion
import com.example.ui.ActiveEditorState
import com.example.ui.components.MatchTierBadge
import com.example.ui.components.ScriptPill
import com.example.ui.theme.LocalSmartEditColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    state: ActiveEditorState,
    customFonts: List<FontProfile>,
    onBack: () -> Unit,
    onSelectRegion: (String) -> Unit,
    onToggleBoxes: () -> Unit,
    onToggleCompareOriginal: (Boolean) -> Unit,
    onOpenFontReport: (String?) -> Unit,
    onOpenEditSheet: (String?) -> Unit,
    onOpenLivePreview: (String?) -> Unit,
    onUndo: () -> Unit,
    onExport: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    val project = state.project ?: return
    val displayBitmap = if (state.compareOriginal) state.originalBitmap else state.renderedBitmap
    val selectedRegion = state.selectedRegion
    val selectedFont = selectedRegion?.let { LocalFontCatalog.resolveProfile(it.selectedFontId, customFonts) }

    var zoomScale by remember(project.id) { mutableFloatStateOf(1f) }
    var panOffset by remember(project.id) { mutableStateOf(Offset.Zero) }
    var isFullScreen by remember { mutableStateOf(false) }

    ImmersiveSystemBarsEffect(enabled = isFullScreen)

    BackHandler(enabled = true) {
        if (isFullScreen) isFullScreen = false else onBack()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (!isFullScreen) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    windowInsets = WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                    ),
                    navigationIcon = {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("editor_back_button")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back)
                    )
                }
            },
            title = {
                Column {
                    Text(
                        text = project.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (state.compareOriginal) {
                            "Viewing ORIGINAL"
                        } else {
                            "${project.distinctFontCount} fonts • ${project.modifiedCount}/${project.regions.size} edited"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.compareOriginal) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            actions = {
                IconButton(
                    onClick = onToggleBoxes,
                    modifier = Modifier.testTag("toggle_boxes_button")
                ) {
                    Icon(
                        imageVector = if (state.showRegionBoxes) Icons.Rounded.GridOn else Icons.Rounded.GridOff,
                        contentDescription = stringResource(R.string.cd_toggle_boxes),
                        tint = if (state.showRegionBoxes) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { onToggleCompareOriginal(!state.compareOriginal) },
                    modifier = Modifier.testTag("compare_original_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Compare,
                        contentDescription = stringResource(R.string.cd_compare_original),
                        tint = if (state.compareOriginal) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (state.activeUndoStack.isNotEmpty()) {
                    IconButton(onClick = onUndo, modifier = Modifier.testTag("undo_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = stringResource(R.string.cd_undo)
                        )
                    }
                }
                IconButton(
                    onClick = { isFullScreen = true },
                    modifier = Modifier.testTag("editor_fullscreen_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Fullscreen,
                        contentDescription = "Full screen preview"
                    )
                }
                IconButton(onClick = onShare, modifier = Modifier.testTag("share_button")) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = stringResource(R.string.cd_share)
                    )
                }
                IconButton(onClick = onExport, modifier = Modifier.testTag("export_button")) {
                    Icon(
                        imageVector = Icons.Outlined.SaveAlt,
                        contentDescription = stringResource(R.string.cd_export),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        )
            }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val isWide = maxWidth >= 720.dp
            if (isWide) {
                Row(modifier = Modifier.fillMaxSize()) {
                    DocumentCanvasPane(
                        bitmap = displayBitmap,
                        project = project,
                        selectedRegionId = state.selectedRegionId,
                        showRegionBoxes = state.showRegionBoxes && !state.compareOriginal,
                        zoomScale = zoomScale,
                        panOffset = panOffset,
                        onTransform = { z, p ->
                            zoomScale = z
                            panOffset = p
                        },
                        onResetZoom = {
                            zoomScale = 1f
                            panOffset = Offset.Zero
                        },
                        onTapRegion = { onSelectRegion(it) },
                        modifier = Modifier
                            .weight(1.45f)
                            .fillMaxHeight()
                    )
                    RegionInspectorSidePane(
                        project = project,
                        selectedRegionId = state.selectedRegionId,
                        customFonts = customFonts,
                        onSelectRegion = onSelectRegion,
                        onInspectReport = onOpenFontReport,
                        onEdit = onOpenEditSheet,
                        modifier = Modifier
                            .weight(0.85f)
                            .fillMaxHeight()
                    )
                }
            } else {
                DocumentCanvasPane(
                    bitmap = displayBitmap,
                    project = project,
                    selectedRegionId = state.selectedRegionId,
                    showRegionBoxes = state.showRegionBoxes && !state.compareOriginal,
                    zoomScale = zoomScale,
                    panOffset = panOffset,
                    onTransform = { z, p ->
                        zoomScale = z
                        panOffset = p
                    },
                    onResetZoom = {
                        zoomScale = 1f
                        panOffset = Offset.Zero
                    },
                    onTapRegion = { onSelectRegion(it) },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Bottom Contextual Inspector Bar
        if (!isFullScreen) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (selectedRegion != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = selectedRegion.sectionLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                ScriptPill(text = selectedRegion.scriptType.label)
                                if (selectedRegion.isModified) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Edited",
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                text = "${selectedFont?.displayName ?: selectedRegion.selectedFontId} • ${selectedRegion.editedStyle.label} • ${"%.0f".format(selectedRegion.matchReport.sizeEstimatePt)} pt",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        MatchTierBadge(tier = selectedRegion.matchReport.tier, compact = true)
                    }
                } else {
                    Text(
                        text = "Tap any highlighted text region on the document to inspect its original font.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onOpenFontReport(selectedRegion?.id) },
                        enabled = selectedRegion != null,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("open_font_report_button"),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 11.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Analytics,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text("Font Report", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }

                    Button(
                        onClick = { onOpenEditSheet(selectedRegion?.id) },
                        enabled = selectedRegion != null,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("open_edit_region_button"),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 11.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text("Edit Text", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }

                    FilledTonalButton(
                        onClick = { onOpenLivePreview(selectedRegion?.id) },
                        enabled = selectedRegion != null,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(0.95f)
                            .testTag("open_live_preview_button"),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 11.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Compare,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text("Compare", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }
                }
            }
        }
        }
        }

        if (isFullScreen) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.End))
                    .padding(12.dp)
                    .clickable { isFullScreen = false }
                    .testTag("editor_exit_fullscreen_button"),
                color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.88f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FullscreenExit,
                        contentDescription = "Exit full screen",
                        tint = MaterialTheme.colorScheme.inverseOnSurface,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Exit Full Screen",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.inverseOnSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun DocumentCanvasPane(
    bitmap: Bitmap?,
    project: DocumentProject,
    selectedRegionId: String?,
    showRegionBoxes: Boolean,
    zoomScale: Float,
    panOffset: Offset,
    onTransform: (Float, Offset) -> Unit,
    onResetZoom: () -> Unit,
    onTapRegion: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSmartEditColors.current
    val aspect = remember(project.width, project.height) {
        (project.width.toFloat() / project.height.coerceAtLeast(1)).coerceIn(0.45f, 1.8f)
    }

    Box(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f))
            .clipToBounds()
            .pointerInput(project.id) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val newZoom = (zoomScale * zoom).coerceIn(1f, 4.5f)
                    val newPan = if (newZoom > 1.01f) {
                        Offset(
                            (panOffset.x + pan.x).coerceIn(-1200f, 1200f),
                            (panOffset.y + pan.y).coerceIn(-1200f, 1200f)
                        )
                    } else Offset.Zero
                    onTransform(newZoom, newPan)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Box(
                modifier = Modifier
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .aspectRatio(aspect)
                    .graphicsLayer(
                        scaleX = zoomScale,
                        scaleY = zoomScale,
                        translationX = panOffset.x,
                        translationY = panOffset.y
                    )
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.White)
                    .pointerInput(project.regions) {
                        detectTapGestures { offset ->
                            val nx = offset.x / size.width.coerceAtLeast(1)
                            val ny = offset.y / size.height.coerceAtLeast(1)
                            val hit = project.regions.firstOrNull { r ->
                                nx in r.normLeft..r.normRight && ny in r.normTop..r.normBottom
                            }
                            if (hit != null) {
                                onTapRegion(hit.id)
                            }
                        }
                    }
            ) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = project.title,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize()
                )

                if (showRegionBoxes) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
                        project.regions.forEach { region ->
                            val isSelected = region.id == selectedRegionId
                            val baseColor = when (region.matchReport.tier) {
                                MatchTier.VERIFIED_ORIGINAL -> palette.tierAFg
                                MatchTier.PROBABLE_MATCH -> palette.tierBFg
                                MatchTier.CLOSEST_SUBSTITUTE -> palette.tierCFg
                            }
                            val x = region.normLeft * size.width
                            val y = region.normTop * size.height
                            val w = (region.normRight - region.normLeft) * size.width
                            val h = (region.normBottom - region.normTop) * size.height

                            drawRoundRect(
                                color = baseColor.copy(alpha = if (isSelected) 0.16f else 0.05f),
                                topLeft = Offset(x, y),
                                size = Size(w, h),
                                cornerRadius = CornerRadius(6f, 6f)
                            )
                            drawRoundRect(
                                color = baseColor.copy(alpha = if (isSelected) 0.96f else 0.6f),
                                topLeft = Offset(x, y),
                                size = Size(w, h),
                                cornerRadius = CornerRadius(6f, 6f),
                                style = Stroke(
                                    width = if (isSelected) 5f else 2.2f,
                                    pathEffect = if (isSelected) null else dash
                                )
                            )
                            if (region.isModified) {
                                drawCircle(
                                    color = baseColor,
                                    radius = 9f,
                                    center = Offset(x + w - 8f, y + 8f)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (zoomScale > 1.05f) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
                    .clickable { onResetZoom() },
                color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.88f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ZoomOutMap,
                        contentDescription = stringResource(R.string.cd_reset_zoom),
                        tint = MaterialTheme.colorScheme.inverseOnSurface,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "${"%.1f".format(zoomScale)}x • Reset",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.inverseOnSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun RegionInspectorSidePane(
    project: DocumentProject,
    selectedRegionId: String?,
    customFonts: List<FontProfile>,
    onSelectRegion: (String) -> Unit,
    onInspectReport: (String) -> Unit,
    onEdit: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        LazyColumn(
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Text(
                    text = "Detected Regions (${project.regions.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            items(project.regions, key = { it.id }) { region ->
                val active = region.id == selectedRegionId
                val profile = LocalFontCatalog.resolveProfile(region.selectedFontId, customFonts)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectRegion(region.id) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    else MaterialTheme.colorScheme.background,
                    border = BorderStroke(
                        1.dp,
                        if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = region.sectionLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            MatchTierBadge(tier = region.matchReport.tier, compact = true)
                        }
                        Text(
                            text = "${profile.displayName} • ${region.matchReport.confidencePercent}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (active) {
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = { onInspectReport(region.id) },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(vertical = 6.dp)
                                ) { Text("Report", style = MaterialTheme.typography.labelSmall) }
                                Button(
                                    onClick = { onEdit(region.id) },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(vertical = 6.dp)
                                ) { Text("Edit", style = MaterialTheme.typography.labelSmall) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ImmersiveSystemBarsEffect(enabled: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, enabled) {
        val window = view.context.findActivity()?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (enabled) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            val windowOnDispose = view.context.findActivity()?.window
            if (windowOnDispose != null && enabled) {
                WindowCompat.getInsetsController(windowOnDispose, view)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
