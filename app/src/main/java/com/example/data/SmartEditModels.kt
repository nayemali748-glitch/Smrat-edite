package com.example.data

import androidx.annotation.FontRes

enum class ScriptType(val label: String) {
    LATIN("Latin"),
    BENGALI("বাংলা"),
    DEVANAGARI("हिन्दी"),
    MIXED("Mixed"),
    NUMERIC("Numeric")
}

enum class MatchTier(
    val code: String,
    val title: String,
    val shortTitle: String,
    val description: String
) {
    VERIFIED_ORIGINAL(
        code = "A",
        title = "A. Verified Original Font",
        shortTitle = "A · Verified",
        description = "Confirmed from embedded PDF font stream or exact uploaded font file."
    ),
    PROBABLE_MATCH(
        code = "B",
        title = "B. Probable Font Match",
        shortTitle = "B · Probable",
        description = "Strong typography, stroke, and script match from visual & pixel analysis."
    ),
    CLOSEST_SUBSTITUTE(
        code = "C",
        title = "C. Closest Visual Substitute",
        shortTitle = "C · Substitute",
        description = "Original raster font file is unavailable; closest compatible font selected."
    )
}

enum class FontStyleVariant(
    val label: String,
    val isBold: Boolean,
    val isItalic: Boolean
) {
    REGULAR("Regular", false, false),
    BOLD("Bold", true, false),
    ITALIC("Italic", false, true),
    BOLD_ITALIC("Bold Italic", true, true)
}

enum class FontCategory(val label: String) {
    CUSTOM("Custom"),
    BENGALI("Bengali"),
    DEVANAGARI("Hindi"),
    MONOSPACE("Monospace"),
    SERIF("Serif"),
    DISPLAY("Decorative"),
    SANS("Sans")
}

enum class TextAlignmentMode(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right")
}

enum class DocumentSourceType(val label: String) {
    SAMPLE_TEST("Test Specimen"),
    IMAGE_UPLOAD("JPG / PNG"),
    SCANNED_IMAGE("Scanned Image"),
    PDF_EMBEDDED("PDF · Embedded Fonts"),
    PDF_SCANNED("PDF · Scanned Raster")
}

data class FontProfile(
    val id: String,
    val displayName: String,
    val familyName: String,
    val category: FontCategory,
    val supportedScripts: Set<ScriptType>,
    val isMonospace: Boolean = false,
    val isCustom: Boolean = false,
    @FontRes val resId: Int? = null,
    val customFilePath: String? = null,
    val defaultWeight: Int = 400,
    val matraSupport: Boolean = false,
    val description: String = "",
    val samplePreview: String = "Aa Bb 123"
)

data class BengaliTypographyMetrics(
    val matraStructure: String,
    val conjunctIntegrity: String,
    val vowelSignsDetected: List<String>,
    val falaDetected: List<String>,
    val numeralScript: String,
    val baselineConsistencyPercent: Int,
    val strokeThicknessLabel: String
)

data class EmbeddedPdfFontInfo(
    val baseFontName: String,
    val subtype: String,
    val isEmbeddedStream: Boolean,
    val isSubset: Boolean,
    val encoding: String,
    val mappedLocalFontId: String?
)

data class FontAlternative(
    val fontId: String,
    val displayName: String,
    val similarityPercent: Int,
    val reason: String
)

data class FontMatchReport(
    val tier: MatchTier,
    val detectedFontName: String,
    val matchedLocalFontId: String,
    val styleVariant: FontStyleVariant,
    val sizeEstimatePt: Float,
    val weightNumeric: Int,
    val confidencePercent: Int,
    val isRasterImage: Boolean,
    val isAiPlaceholder: Boolean = true,
    val isMonospaceDetected: Boolean = false,
    val estimatedStrokePx: Float = 2.0f,
    val charSpacingEm: Float = 0f,
    val lineHeightMult: Float = 1.25f,
    val sampledInkHex: String = "#14181F",
    val sampledBgHex: String = "#FFFFFF",
    val rationale: String = "",
    val alternatives: List<FontAlternative> = emptyList(),
    val bengaliMetrics: BengaliTypographyMetrics? = null,
    val aiVerified: Boolean = false,
    val aiStatusMessage: String? = null
)

data class TextRegion(
    val id: String,
    val sectionLabel: String,
    val originalText: String,
    val currentText: String,
    val scriptType: ScriptType,
    val normLeft: Float,
    val normTop: Float,
    val normRight: Float,
    val normBottom: Float,
    val matchReport: FontMatchReport,
    val selectedFontId: String,
    val editedStyle: FontStyleVariant,
    val editedSizePx: Float,
    val editedLetterSpacingEm: Float = 0f,
    val editedScaleX: Float = 1.0f,
    val editedLineHeight: Float = 1.2f,
    val editedBaselineOffsetPx: Float = 0f,
    val editedInkColorInt: Int,
    val editedBgColorInt: Int,
    val editedAlignment: TextAlignmentMode = TextAlignmentMode.LEFT,
    val applyPaperGrain: Boolean = false,
    val isModified: Boolean = false,
    val isAccepted: Boolean = false,
    val paddingRatio: Float = 0.0f
) {
    fun hasPendingEdit(): Boolean =
        isModified || currentText != originalText || selectedFontId != matchReport.matchedLocalFontId
}

data class DocumentProject(
    val id: String,
    val title: String,
    val subtitle: String,
    val categoryTag: String,
    val sourceType: DocumentSourceType,
    val width: Int,
    val height: Int,
    val pageCount: Int = 1,
    val currentPage: Int = 1,
    val isScannedPaper: Boolean = false,
    val embeddedPdfFonts: List<EmbeddedPdfFontInfo> = emptyList(),
    val regions: List<TextRegion> = emptyList(),
    val testCaseIndex: Int? = null,
    val sourceUriString: String? = null,
    val lastEditedMs: Long = System.currentTimeMillis()
) {
    val distinctFontCount: Int
        get() = regions.map { it.selectedFontId }.distinct().size

    val modifiedCount: Int
        get() = regions.count { it.isModified }

    val highestConfidence: Int
        get() = regions.maxOfOrNull { it.matchReport.confidencePercent } ?: 0

    val primaryTier: MatchTier
        get() = when {
            regions.any { it.matchReport.tier == MatchTier.VERIFIED_ORIGINAL } -> MatchTier.VERIFIED_ORIGINAL
            regions.any { it.matchReport.tier == MatchTier.PROBABLE_MATCH } -> MatchTier.PROBABLE_MATCH
            else -> MatchTier.CLOSEST_SUBSTITUTE
        }
}
