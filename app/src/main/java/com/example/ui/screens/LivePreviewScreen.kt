package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FontProfile
import com.example.data.LocalFontCatalog
import com.example.data.TextRegion
import com.example.ui.components.MatchTierBadge
import com.example.ui.components.ScriptPill
import com.example.ui.theme.LocalSmartEditColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LivePreviewScreen(
    region: TextRegion,
    originalCrop: Bitmap?,
    editedCrop: Bitmap?,
    sideBySide: Boolean,
    showGuides: Boolean,
    customFonts: List<FontProfile>,
    onBack: () -> Unit,
    onSetSideBySide: (Boolean) -> Unit,
    onToggleGuides: () -> Unit,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {
    val palette = LocalSmartEditColors.current
    val selectedProfile = LocalFontCatalog.resolveProfile(region.selectedFontId, customFonts)
    var zoom by remember { mutableFloatStateOf(1.5f) }
    var splitRatio by remember { mutableFloatStateOf(0.5f) }
    var isFullScreen by remember { mutableStateOf(false) }

    ImmersiveSystemBarsEffect(enabled = isFullScreen)

    BackHandler(enabled = true) {
        if (isFullScreen) isFullScreen = false else onBack()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
    Column(modifier = Modifier.fillMaxSize()) {
        if (!isFullScreen) {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                windowInsets = WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                ),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("preview_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                title = {
                    Column {
                        Text("Live Font Match Preview", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${region.sectionLabel} • Zoom ${"%.1f".format(zoom)}x",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onToggleGuides, modifier = Modifier.testTag("toggle_guides_button")) {
                        Icon(
                            imageVector = Icons.Rounded.Straighten,
                            contentDescription = stringResource(R.string.cd_toggle_guides),
                            tint = if (showGuides) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { isFullScreen = true },
                        modifier = Modifier.testTag("preview_fullscreen_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fullscreen,
                            contentDescription = "Full screen preview"
                        )
                    }
                }
            )

            // Mode & Zoom Controls
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = sideBySide,
                        onClick = { onSetSideBySide(true) },
                        label = { Text("Side-by-Side") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = !sideBySide,
                        onClick = { onSetSideBySide(false) },
                        label = { Text("Split Slider") },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1f, 2f, 4f, 6f).forEach { preset ->
                        FilterChip(
                            selected = kotlin.math.abs(zoom - preset) < 0.25f,
                            onClick = { zoom = preset },
                            label = { Text("${preset.toInt()}×") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Comparison Canvas
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(if (isFullScreen) 0.dp else 8.dp),
            verticalArrangement = Arrangement.spacedBy(if (isFullScreen) 2.dp else 8.dp)
        ) {
            if (sideBySide) {
                CompareCropCard(
                    badge = "ORIGINAL APPEARANCE",
                    subtitle = "${region.matchReport.detectedFontName} • ${region.matchReport.tier.shortTitle}",
                    bitmap = originalCrop,
                    zoom = zoom,
                    showGuides = showGuides,
                    onZoomChange = { zoom = it },
                    modifier = Modifier.weight(1f)
                )
                CompareCropCard(
                    badge = "RECONSTRUCTED REPLACEMENT",
                    subtitle = "${selectedProfile.displayName} • ${region.editedStyle.label} • ${"%.1f".format(region.editedSizePx)}px",
                    bitmap = editedCrop,
                    zoom = zoom,
                    showGuides = showGuides,
                    onZoomChange = { zoom = it },
                    accentColor = palette.tierAFg,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .clipToBounds()
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .pointerInput(Unit) {
                                    detectTransformGestures { _, _, z, _ ->
                                        zoom = (zoom * z).coerceIn(1f, 6f)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (editedCrop != null) {
                                Image(
                                    bitmap = editedCrop.asImageBitmap(),
                                    contentDescription = "Edited crop",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer(scaleX = zoom, scaleY = zoom)
                                )
                            }
                            if (originalCrop != null) {
                                Image(
                                    bitmap = originalCrop.asImageBitmap(),
                                    contentDescription = "Original split crop",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .drawWithContent {
                                            clipRect(right = size.width * splitRatio) {
                                                this@drawWithContent.drawContent()
                                            }
                                        }
                                        .graphicsLayer(scaleX = zoom, scaleY = zoom)
                                )
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val splitX = size.width * splitRatio
                                    drawLine(
                                        color = Color(0xFF1E40AF),
                                        start = Offset(splitX, 0f),
                                        end = Offset(splitX, size.height),
                                        strokeWidth = 5f
                                    )
                                }
                            }
                            if (showGuides) {
                                BaselineGuideOverlay()
                            }
                        }
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                ScriptPill(text = "ORIGINAL ${(splitRatio * 100).toInt()}%")
                                ScriptPill(
                                    text = "EDITED ${100 - (splitRatio * 100).toInt()}%",
                                    containerColor = palette.tierABg,
                                    contentColor = palette.tierAFg
                                )
                            }
                            Slider(
                                value = splitRatio,
                                onValueChange = { splitRatio = it },
                                valueRange = 0.05f..0.95f
                            )
                        }
                    }
                }
            }
        }

        // Metadata Summary + Accept / Reject Actions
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
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Replacing with ${selectedProfile.displayName}",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Only this selected region changes; the rest of the document stays untouched.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    MatchTierBadge(tier = region.matchReport.tier, compact = true)
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onReject,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("reject_replacement_button"),
                        contentPadding = PaddingValues(vertical = 13.dp)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Reject")
                    }
                    Button(
                        onClick = onAccept,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.tierAFg),
                        modifier = Modifier
                            .weight(1.3f)
                            .testTag("accept_replacement_button"),
                        contentPadding = PaddingValues(vertical = 13.dp)
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Accept Replacement")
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
                    .testTag("preview_exit_fullscreen_button"),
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
private fun CompareCropCard(
    badge: String,
    subtitle: String,
    bitmap: Bitmap?,
    zoom: Float,
    showGuides: Boolean,
    onZoomChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = accentColor
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, _, z, _ ->
                            onZoomChange((zoom * z).coerceIn(1f, 6f))
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = badge,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(2.dp)
                            .graphicsLayer(scaleX = zoom, scaleY = zoom)
                    )
                }
                if (showGuides) {
                    BaselineGuideOverlay()
                }
            }
        }
    }
}

@Composable
private fun BaselineGuideOverlay() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
        val blue = Color(0x551E40AF)
        val amber = Color(0x66C2410C)
        // Top মাত্রা / cap-height guide
        drawLine(blue, Offset(0f, size.height * 0.28f), Offset(size.width, size.height * 0.28f), 2f, pathEffect = dash)
        // Center x-height guide
        drawLine(blue, Offset(0f, size.height * 0.50f), Offset(size.width, size.height * 0.50f), 1.5f, pathEffect = dash)
        // Baseline guide
        drawLine(amber, Offset(0f, size.height * 0.72f), Offset(size.width, size.height * 0.72f), 2.5f)
    }
}
