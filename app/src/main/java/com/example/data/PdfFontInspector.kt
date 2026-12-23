package com.example.data

import android.content.Context
import android.net.Uri
import java.nio.charset.StandardCharsets

data class PdfInspectionResult(
    val embeddedFonts: List<EmbeddedPdfFontInfo>,
    val hasEmbeddedFontStreams: Boolean,
    val appearsScannedImageOnly: Boolean
)

/**
 * Inspects real PDF bytes for `/BaseFont`, `/FontName`, `/Subtype`, `/Encoding`,
 * and embedded `/FontFile*` streams so Smart Edit can distinguish vector PDFs with
 * embedded fonts from scanned image-only PDFs.
 */
object PdfFontInspector {
    private val BASE_FONT_REGEX = Regex("/BaseFont\\s*/([A-Za-z0-9_+\\-\\.]+)")
    private val FONT_NAME_REGEX = Regex("/FontName\\s*/([A-Za-z0-9_+\\-\\.]+)")
    private val SUBTYPE_REGEX = Regex("/Subtype\\s*/(Type0|Type1|TrueType|MMType1|CIDFontType0|CIDFontType2|Type3)")
    private val ENCODING_REGEX = Regex("/Encoding\\s*/([A-Za-z0-9_+\\-\\.]+)")
    private val IMAGE_XOBJ_REGEX = Regex("/Subtype\\s*/Image\\b")
    private val FONT_FILE_REGEX = Regex("/FontFile(?:2|3)?\\b")

    fun inspect(context: Context, uri: Uri): PdfInspectionResult {
        return try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                val maxRead = 3 * 1024 * 1024 // Read up to 3 MB for dictionary inspection
                stream.readBytes().let { if (it.size > maxRead) it.copyOf(maxRead) else it }
            } ?: return PdfInspectionResult(emptyList(), false, true)

            val content = String(bytes, StandardCharsets.ISO_8859_1)
            val hasFontFiles = FONT_FILE_REGEX.containsMatchIn(content)
            val hasImages = IMAGE_XOBJ_REGEX.containsMatchIn(content)

            val discovered = linkedMapOf<String, EmbeddedPdfFontInfo>()
            val allMatches = BASE_FONT_REGEX.findAll(content).toList() + FONT_NAME_REGEX.findAll(content).toList()

            for (match in allMatches) {
                val rawName = match.groupValues[1]
                val isSubset = rawName.length > 7 && rawName[6] == '+' && rawName.substring(0, 6).all { it in 'A'..'Z' }
                val cleanName = if (isSubset) rawName.substring(7) else rawName
                if (cleanName.isBlank() || discovered.containsKey(cleanName)) continue

                val windowStart = (match.range.first - 220).coerceAtLeast(0)
                val windowEnd = (match.range.last + 260).coerceAtMost(content.length)
                val snippet = content.substring(windowStart, windowEnd)

                val subtype = SUBTYPE_REGEX.find(snippet)?.groupValues?.get(1) ?: "TrueType"
                val encoding = ENCODING_REGEX.find(snippet)?.groupValues?.get(1) ?: "Identity-H / Standard"
                val localStream = FONT_FILE_REGEX.containsMatchIn(snippet) || hasFontFiles
                val mappedId = mapPdfFontToLocal(cleanName)

                discovered[cleanName] = EmbeddedPdfFontInfo(
                    baseFontName = rawName,
                    subtype = subtype,
                    isEmbeddedStream = localStream,
                    isSubset = isSubset,
                    encoding = encoding,
                    mappedLocalFontId = mappedId
                )
            }

            val list = discovered.values.take(16)
            PdfInspectionResult(
                embeddedFonts = list,
                hasEmbeddedFontStreams = hasFontFiles && list.isNotEmpty(),
                appearsScannedImageOnly = list.isEmpty() && hasImages
            )
        } catch (_: Exception) {
            PdfInspectionResult(emptyList(), false, true)
        }
    }

    fun mapPdfFontToLocal(fontName: String): String? {
        val lower = fontName.lowercase()
        return when {
            "notosansbengali" in lower || "lohit" in lower || "vrinda" in lower || "kalpurush" in lower -> "noto_sans_bengali"
            "notoserifbengali" in lower || "shonar" in lower || "solaiman" in lower || "nikosh" in lower -> "noto_serif_bengali"
            "hindsiliguri" in lower || "bangla" in lower || "bengali" in lower -> "hind_siliguri"
            "notosansdevanagari" in lower || "mangal" in lower || "hindi" in lower -> "noto_sans_devanagari"
            "notoserifdevanagari" in lower || "devanagari" in lower -> "noto_serif_devanagari"
            "courier" in lower || "mono" in lower || "consolas" in lower || "fixed" in lower -> "courier_prime"
            "ibmplex" in lower -> "ibm_plex_mono"
            "jetbrains" in lower -> "jetbrains_mono"
            "playfair" in lower -> "playfair_display"
            "cinzel" in lower -> "cinzel"
            "lobster" in lower || "script" in lower || "cursive" in lower -> "lobster"
            "merriweather" in lower -> "merriweather"
            "garamond" in lower || "times" in lower || "serif" in lower -> "eb_garamond"
            "spacegrotesk" in lower -> "space_grotesk"
            "jakarta" in lower || "helvetica" in lower || "arial" in lower || "sans" in lower -> "plus_jakarta_sans"
            else -> null
        }
    }
}
