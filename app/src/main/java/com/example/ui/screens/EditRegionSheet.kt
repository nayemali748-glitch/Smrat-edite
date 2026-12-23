package com.example.ui.screens

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Colorize
import androidx.compose.material.icons.outlined.Compare
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.FontProfile
import com.example.data.FontStyleVariant
import com.example.data.LocalFontCatalog
import com.example.data.TextAlignmentMode
import com.example.data.TextRegion
import com.example.ui.components.MatchTierBadge

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditRegionSheet(
    region: TextRegion,
    customFonts: List<FontProfile>,
    onDismiss: () -> Unit,
    onUpdateRegion: ((TextRegion) -> TextRegion) -> Unit,
    onResampleColors: () -> Unit,
    onUploadCustomFont: () -> Unit,
    onOpenLivePreview: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val allFonts = remember(customFonts) { customFonts + LocalFontCatalog.bundledFonts }
    val selectedProfile = LocalFontCatalog.resolveProfile(region.selectedFontId, customFonts)
    val previewFamily = remember(selectedProfile.id, selectedProfile.customFilePath) {
        LocalFontCatalog.getComposeFontFamily(selectedProfile)
    }

    val inkSwatches = remember(region.matchReport.sampledInkHex) {
        listOf(
            AndroidColor.rgb(20, 24, 31),
            AndroidColor.rgb(20, 48, 96),
            AndroidColor.rgb(15, 118, 110),
            AndroidColor.rgb(168, 50, 20),
            AndroidColor.rgb(78, 62, 48),
            AndroidColor.rgb(166, 124, 52),
            AndroidColor.WHITE
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Edit Selected Region",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = region.sectionLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        MatchTierBadge(tier = region.matchReport.tier, compact = true)
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_back))
                }
            }

            // Text Input (supports Bengali, Hindi, English, Numerals)
            OutlinedTextField(
                value = region.currentText,
                onValueChange = { newText ->
                    onUpdateRegion { it.copy(currentText = newText) }
                },
                label = { Text("Replacement Text (original script preserved)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_region_text_input"),
                minLines = 2,
                maxLines = 5,
                shape = RoundedCornerShape(14.dp),
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = previewFamily,
                    fontSize = 18.sp
                )
            )

            // Font Family Picker Strip
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Font Family (${selectedProfile.displayName})",
                        style = MaterialTheme.typography.titleSmall
                    )
                    OutlinedButton(
                        onClick = onUploadCustomFont,
                        shape = RoundedCornerShape(8.dp)
                    ) { Text("+ .TTF/.OTF", style = MaterialTheme.typography.labelSmall) }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(allFonts, key = { it.id }) { font ->
                        val isSelected = font.id == region.selectedFontId
                        val fam = remember(font.id, font.customFilePath) {
                            LocalFontCatalog.getComposeFontFamily(font)
                        }
                        Surface(
                            modifier = Modifier
                                .clickable {
                                    onUpdateRegion { it.copy(selectedFontId = font.id) }
                                }
                                .testTag("pick_font_${font.id}"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                if (isSelected) 1.5.dp else 1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = if (font.supportedScripts.contains(region.scriptType)) "অAa" else "Aa Bb",
                                    fontFamily = fam,
                                    fontSize = 16.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = font.displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Style & Alignment Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FontStyleVariant.entries.forEach { variant ->
                    FilterChip(
                        selected = region.editedStyle == variant,
                        onClick = { onUpdateRegion { it.copy(editedStyle = variant) } },
                        label = {
                            Text(
                                when (variant) {
                                    FontStyleVariant.REGULAR -> "Reg"
                                    FontStyleVariant.BOLD -> "Bold"
                                    FontStyleVariant.ITALIC -> "Ital"
                                    FontStyleVariant.BOLD_ITALIC -> "B+I"
                                },
                                maxLines = 1
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TextAlignmentMode.entries.forEach { mode ->
                    FilterChip(
                        selected = region.editedAlignment == mode,
                        onClick = { onUpdateRegion { it.copy(editedAlignment = mode) } },
                        label = { Text(mode.label) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Precision Typography Sliders
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TypographySlider(
                        label = "Font Size",
                        valueLabel = "${"%.1f".format(region.editedSizePx)} px",
                        value = region.editedSizePx,
                        range = 16f..96f,
                        onValueChange = { v -> onUpdateRegion { it.copy(editedSizePx = v) } }
                    )
                    TypographySlider(
                        label = "Character Spacing",
                        valueLabel = "${"%.3f".format(region.editedLetterSpacingEm)} em",
                        value = region.editedLetterSpacingEm,
                        range = -0.05f..0.22f,
                        onValueChange = { v -> onUpdateRegion { it.copy(editedLetterSpacingEm = v) } }
                    )
                    TypographySlider(
                        label = "Horizontal Width",
                        valueLabel = "${"%.0f".format(region.editedScaleX * 100)}%",
                        value = region.editedScaleX,
                        range = 0.78f..1.25f,
                        onValueChange = { v -> onUpdateRegion { it.copy(editedScaleX = v) } }
                    )
                    TypographySlider(
                        label = "Line Height",
                        valueLabel = "${"%.2f".format(region.editedLineHeight)}×",
                        value = region.editedLineHeight,
                        range = 0.95f..1.9f,
                        onValueChange = { v -> onUpdateRegion { it.copy(editedLineHeight = v) } }
                    )
                    TypographySlider(
                        label = "Baseline Offset Y",
                        valueLabel = "${"%.1f".format(region.editedBaselineOffsetPx)} px",
                        value = region.editedBaselineOffsetPx,
                        range = -24f..24f,
                        onValueChange = { v -> onUpdateRegion { it.copy(editedBaselineOffsetPx = v) } }
                    )
                }
            }

            // Color & Paper Grain Matching
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Ink Color Match", style = MaterialTheme.typography.titleSmall)
                        OutlinedButton(
                            onClick = onResampleColors,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Outlined.Colorize, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Resample", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        inkSwatches.forEach { swatch ->
                            val selected = swatch == region.editedInkColorInt
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(44.dp)
                                    .clickable { onUpdateRegion { it.copy(editedInkColorInt = swatch) } },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(Color(swatch))
                                        .border(
                                            if (selected) 3.dp else 1.dp,
                                            if (selected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outline,
                                            CircleShape
                                        )
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Match Scanned Paper Grain", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Adds subtle texture inside erased text bounds.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = region.applyPaperGrain,
                            onCheckedChange = { checked ->
                                onUpdateRegion { it.copy(applyPaperGrain = checked) }
                            }
                        )
                    }
                }
            }

            Button(
                onClick = onOpenLivePreview,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_open_live_preview_button")
            ) {
                Icon(Icons.Outlined.Compare, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Live Font Match Preview (Zoom Compare)")
            }
        }
    }
}

@Composable
private fun TypographySlider(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(valueLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range
        )
    }
}
