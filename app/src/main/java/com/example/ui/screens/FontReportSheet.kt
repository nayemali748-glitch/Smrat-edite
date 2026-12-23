package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.FontProfile
import com.example.data.LocalFontCatalog
import com.example.data.MatchTier
import com.example.data.ProxySessionConfig
import com.example.data.TextRegion
import com.example.ui.components.AiPlaceholderNoticeBanner
import com.example.ui.components.ColorSwatchPill
import com.example.ui.components.MatchTierBadge
import com.example.ui.components.MetricChip
import com.example.ui.components.RasterHonestyNotice
import com.example.ui.components.ScriptPill
import com.example.ui.theme.LocalSmartEditColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FontReportSheet(
    region: TextRegion,
    originalCrop: Bitmap?,
    customFonts: List<FontProfile>,
    isAiAnalyzing: Boolean = false,
    proxyConfigured: Boolean = false,
    onRunAiAnalysis: () -> Unit = {},
    onConfigureProxy: (proxyUrl: String, bearerToken: String) -> Unit = { _, _ -> },
    onClearProxy: () -> Unit = {},
    onDismiss: () -> Unit,
    onSelectAlternativeFont: (String) -> Unit,
    onOpenEditor: () -> Unit,
    onUploadCustomFont: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val report = region.matchReport
    val palette = LocalSmartEditColors.current
    val activeProfile = LocalFontCatalog.resolveProfile(region.selectedFontId, customFonts)
    var showProxyDialog by remember { mutableStateOf(false) }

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
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Font Identification Report",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${region.sectionLabel} • ${region.scriptType.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_back))
                }
            }

            // Tier Distinction Pill + Confidence Meter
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
                        MatchTierBadge(tier = report.tier)
                        Text(
                            text = "${report.confidencePercent}% Match",
                            style = MaterialTheme.typography.titleMedium,
                            color = when (report.tier) {
                                MatchTier.VERIFIED_ORIGINAL -> palette.tierAFg
                                MatchTier.PROBABLE_MATCH -> palette.tierBFg
                                MatchTier.CLOSEST_SUBSTITUTE -> palette.tierCFg
                            }
                        )
                    }

                    LinearProgressIndicator(
                        progress = { (report.confidencePercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = when (report.tier) {
                            MatchTier.VERIFIED_ORIGINAL -> palette.tierAFg
                            MatchTier.PROBABLE_MATCH -> palette.tierBFg
                            MatchTier.CLOSEST_SUBSTITUTE -> palette.tierCFg
                        }
                    )

                    Text(
                        text = report.detectedFontName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = report.rationale,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (report.isRasterImage || report.tier == MatchTier.CLOSEST_SUBSTITUTE) {
                RasterHonestyNotice()
            }

            if (report.isAiPlaceholder || report.aiVerified) {
                AiPlaceholderNoticeBanner(
                    isAiVerified = report.aiVerified,
                    statusMessage = report.aiStatusMessage
                )
            }

            FilledTonalButton(
                onClick = onRunAiAnalysis,
                enabled = !isAiAnalyzing,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("run_gemini_ai_button")
            ) {
                if (isAiAnalyzing) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Analyzing with Gemini Multimodal AI...")
                } else {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (report.aiVerified) "Re-analyze with Gemini AI" else "Analyze Region with Gemini AI")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = { showProxyDialog = true },
                    modifier = Modifier.testTag("configure_proxy_button")
                ) {
                    Text(
                        if (proxyConfigured) "Server Proxy Connected • Manage" else "Configure Server Proxy",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            // Original Pixel Crop
            if (originalCrop != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "SAMPLED ORIGINAL REGION PIXELS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Image(
                            bitmap = originalCrop.asImageBitmap(),
                            contentDescription = "Original text region crop",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(86.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        )
                    }
                }
            }

            // Typography Metrics Grid
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricChip("Style", report.styleVariant.label, Modifier.weight(1f))
                MetricChip("Size Est.", "${"%.1f".format(report.sizeEstimatePt)} pt", Modifier.weight(1f))
                MetricChip("Weight", "${report.weightNumeric}", Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricChip("Stroke", "${"%.1f".format(report.estimatedStrokePx)} px", Modifier.weight(1f))
                MetricChip("Line Height", "${"%.2f".format(report.lineHeightMult)}×", Modifier.weight(1f))
                MetricChip("Pitch", if (report.isMonospaceDetected) "Mono" else "Prop.", Modifier.weight(1f))
            }

            // Sampled Ink & Paper Swatches
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ColorSwatchPill("Ink Sample", report.sampledInkHex, region.editedInkColorInt, Modifier.weight(1f))
                ColorSwatchPill("Paper Sample", report.sampledBgHex, region.editedBgColorInt, Modifier.weight(1f))
            }

            // Mandatory Special Bengali Typography Analysis Card
            report.bengaliMetrics?.let { bn ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.42f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Translate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Bangla Script & Conjunct Preservation",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.2f))
                        BnMetricRow("মাত্রা / Headline", bn.matraStructure)
                        BnMetricRow("যুক্তাক্ষর (Conjuncts)", bn.conjunctIntegrity)
                        BnMetricRow("কার (Vowel Signs)", bn.vowelSignsDetected.joinToString(", "))
                        BnMetricRow("ফলা (Subscripts)", bn.falaDetected.joinToString(", "))
                        BnMetricRow("Numerals", bn.numeralScript)
                        BnMetricRow("Stroke Profile", bn.strokeThicknessLabel)
                        BnMetricRow("Baseline Consistency", "${bn.baselineConsistencyPercent}%")
                    }
                }
            }

            // Available Alternatives (one-tap switch)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Available Matching Alternatives",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Currently selected: ${activeProfile.displayName}. Tap any alternative to switch.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                report.alternatives.forEach { alt ->
                    val profile = LocalFontCatalog.resolveProfile(alt.fontId, customFonts)
                    val family = remember(profile.id, profile.customFilePath) {
                        LocalFontCatalog.getComposeFontFamily(profile)
                    }
                    val isActive = region.selectedFontId == alt.fontId

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectAlternativeFont(alt.fontId) }
                            .testTag("alt_font_${alt.fontId}"),
                        color = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = alt.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (isActive) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Selected",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                ScriptPill(text = "${alt.similarityPercent}%")
                            }
                            Text(
                                text = alt.reason,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = region.currentText.ifBlank { profile.samplePreview }.take(44),
                                fontFamily = family,
                                fontSize = 16.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Action Buttons
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onUploadCustomFont,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Upload .TTF")
                }
                Button(
                    onClick = onOpenEditor,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("report_proceed_edit_button")
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Edit Region Text")
                }
            }
        }
    }

    if (showProxyDialog) {
        var urlInput by remember { mutableStateOf(ProxySessionConfig.effectiveProxyUrl()) }
        var tokenInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showProxyDialog = false },
            title = { Text("Secure Server Proxy") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Enter your deployed HTTPS Smart Edit proxy URL and a short-lived bearer token. Values stay strictly in memory and are never saved in the APK.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text("Proxy HTTPS URL") },
                        placeholder = { Text("https://smart-edit-proxy.example.com") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = tokenInput,
                        onValueChange = { tokenInput = it },
                        label = { Text("Bearer Session Token") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onConfigureProxy(urlInput, tokenInput)
                        showProxyDialog = false
                    }
                ) {
                    Text("Save Session")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (proxyConfigured) {
                        TextButton(
                            onClick = {
                                onClearProxy()
                                showProxyDialog = false
                            }
                        ) {
                            Text("Clear")
                        }
                    }
                    TextButton(onClick = { showProxyDialog = false }) {
                        Text("Cancel")
                    }
                }
            }
        )
    }
}

@Composable
private fun BnMetricRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.78f),
            modifier = Modifier.weight(0.42f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.weight(0.58f)
        )
    }
}
