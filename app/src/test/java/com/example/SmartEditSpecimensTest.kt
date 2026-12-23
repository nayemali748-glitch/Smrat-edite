package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.data.FontStyleVariant
import com.example.data.GeminiFontResult
import com.example.data.GeminiMultimodalFontAnalyzer
import com.example.data.LocalFontCatalog
import com.example.data.LocalHeuristicFontAnalysisRepository
import com.example.data.MatchTier
import com.example.data.PdfFontInspector
import com.example.data.ScriptType
import com.example.engine.DocumentRenderer
import com.example.engine.SampleDocumentGenerator
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SmartEditSpecimensTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun `specimen 1 - WBSEDCL receipt preserves monospaced embedded font`() {
        val (project, bmp) = SampleDocumentGenerator.generate(context, 1)
        assertTrue(project.regions.isNotEmpty())
        assertTrue(bmp.width > 0 && bmp.height > 0)
        assertTrue(project.embeddedPdfFonts.isNotEmpty())
        assertTrue(project.regions.any { it.matchReport.isMonospaceDetected })
        assertTrue(project.regions.any { it.matchReport.tier == MatchTier.VERIFIED_ORIGINAL })
        verifyNonDestructiveSingleRegionEdit(bmp, project.regions.first().id, project.regions, "WBSEDCL TEST EDIT")
    }

    @Test
    fun `specimen 2 - Bengali government document preserves conjuncts matra and numerals`() {
        val (project, bmp) = SampleDocumentGenerator.generate(context, 2)
        assertTrue(project.regions.any { it.scriptType == ScriptType.BENGALI || it.scriptType == ScriptType.MIXED })
        val bodyRegion = project.regions.first { it.id == "bn_gov_body" }
        assertNotNull(bodyRegion.matchReport.bengaliMetrics)
        assertTrue(bodyRegion.matchReport.bengaliMetrics!!.conjunctIntegrity.contains("যুক্তাক্ষর"))
        assertTrue(bodyRegion.matchReport.bengaliMetrics!!.vowelSignsDetected.isNotEmpty())
        verifyNonDestructiveSingleRegionEdit(bmp, bodyRegion.id, project.regions, "পশ্চিমবঙ্গ সরকার সংশোধিত")
    }

    @Test
    fun `specimen 3 - Bengali scanned PDF uses Tier C substitute honestly`() {
        val (project, bmp) = SampleDocumentGenerator.generate(context, 3)
        assertTrue(project.isScannedPaper)
        assertTrue(project.embeddedPdfFonts.isEmpty())
        assertTrue(project.regions.all { it.matchReport.tier == MatchTier.CLOSEST_SUBSTITUTE })
        assertTrue(project.regions.all { it.matchReport.isRasterImage })
        assertTrue(bmp.width > 0 && bmp.height > 0)
    }

    @Test
    fun `specimen 4 - Hindi document detects Devanagari script`() {
        val (project, bmp) = SampleDocumentGenerator.generate(context, 4)
        assertTrue(project.regions.any { it.scriptType == ScriptType.DEVANAGARI || it.scriptType == ScriptType.MIXED })
        assertTrue(project.regions.any { it.selectedFontId.contains("devanagari") })
        verifyNonDestructiveSingleRegionEdit(bmp, project.regions.first().id, project.regions, "भारत सरकार सूचना")
    }

    @Test
    fun `specimen 5 - English decorative document uses display and script fonts`() {
        val (project, bmp) = SampleDocumentGenerator.generate(context, 5)
        val fonts = project.regions.map { it.selectedFontId }.toSet()
        assertTrue(fonts.contains("cinzel"))
        assertTrue(fonts.contains("lobster"))
        assertTrue(fonts.contains("playfair_display"))
        assertTrue(bmp.width > 0 && bmp.height > 0)
    }

    @Test
    fun `specimen 6 - Mixed-language document keeps separate script fonts`() {
        val (project, bmp) = SampleDocumentGenerator.generate(context, 6)
        val scripts = project.regions.map { it.scriptType }.toSet()
        assertTrue(scripts.contains(ScriptType.LATIN))
        assertTrue(scripts.any { it == ScriptType.BENGALI || it == ScriptType.MIXED })
        assertTrue(scripts.any { it == ScriptType.DEVANAGARI || it == ScriptType.MIXED })
        assertTrue(project.distinctFontCount >= 4)
        assertTrue(bmp.width > 0)
    }

    @Test
    fun `specimen 7 - Multi-font bulletin verifies 5+ distinct font families`() {
        val (project, bmp) = SampleDocumentGenerator.generate(context, 7)
        assertTrue("Expected at least 5 distinct fonts, found ${project.distinctFontCount}", project.distinctFontCount >= 5)
        assertTrue(project.embeddedPdfFonts.size >= 5)
        assertTrue(project.regions.any { it.matchReport.tier == MatchTier.VERIFIED_ORIGINAL })
        assertTrue(bmp.width > 0)
    }

    @Test
    fun `layer 2 Gemini fallback truthfully reports AI service unavailable without fake fonts`() = runBlocking {
        assertFalse(GeminiMultimodalFontAnalyzer.isApiKeyConfigured(""))
        assertFalse(GeminiMultimodalFontAnalyzer.isApiKeyConfigured("MY_GEMINI_API_KEY"))

        val (project, bmp) = SampleDocumentGenerator.generate(context, 2)
        val region = project.regions.first()
        val crop = Bitmap.createBitmap(bmp, 0, 0, 120, 60)

        val rawResult = GeminiMultimodalFontAnalyzer.analyzeRegionCrop(
            cropBitmap = crop,
            region = region,
            embeddedPdfFonts = project.embeddedPdfFonts,
            availableFonts = LocalFontCatalog.bundledFonts,
            apiKey = "MY_GEMINI_API_KEY"
        )
        assertTrue(rawResult is GeminiFontResult.Unavailable)
        val unavailable = rawResult as GeminiFontResult.Unavailable
        assertTrue(unavailable.reason.contains("AI service unavailable", ignoreCase = true))

        val repo = LocalHeuristicFontAnalysisRepository()
        val fallbackReport = repo.analyzeRegionWithAi(
            cropBitmap = crop,
            region = region,
            embeddedPdfFonts = project.embeddedPdfFonts,
            availableFonts = LocalFontCatalog.bundledFonts
        )
        assertEquals(region.matchReport.detectedFontName, fallbackReport.detectedFontName)
        assertEquals(region.matchReport.confidencePercent, fallbackReport.confidencePercent)
        assertFalse(fallbackReport.aiVerified)
        assertTrue(fallbackReport.aiStatusMessage?.contains("AI service unavailable", ignoreCase = true) == true)
    }

    @Test
    fun `pdf font mapper recognizes Bengali Hindi mono and serif fonts`() {
        assertEquals("noto_sans_bengali", PdfFontInspector.mapPdfFontToLocal("ABCDEF+NotoSansBengali-Regular"))
        assertEquals("noto_serif_bengali", PdfFontInspector.mapPdfFontToLocal("SolaimanLipi"))
        assertEquals("noto_sans_devanagari", PdfFontInspector.mapPdfFontToLocal("Mangal-Regular"))
        assertEquals("courier_prime", PdfFontInspector.mapPdfFontToLocal("CourierNewPSMT"))
        assertEquals("playfair_display", PdfFontInspector.mapPdfFontToLocal("PlayfairDisplay-Bold"))
    }

    private fun verifyNonDestructiveSingleRegionEdit(
        original: Bitmap,
        targetRegionId: String,
        regions: List<com.example.data.TextRegion>,
        newText: String
    ) {
        val editedRegions = regions.map {
            if (it.id == targetRegionId) {
                it.copy(
                    currentText = newText,
                    editedStyle = FontStyleVariant.REGULAR,
                    isModified = true
                )
            } else it
        }
        val rendered = DocumentRenderer.renderDocument(
            context = context,
            originalBitmap = original,
            regions = editedRegions,
            customFonts = emptyList(),
            includeUnaccepted = true
        )
        assertEquals(original.width, rendered.width)
        assertEquals(original.height, rendered.height)

        // Confirm corner pixel outside every text region is 100% untouched
        val cornerOrig = original.getPixel(5, 5)
        val cornerNew = rendered.getPixel(5, 5)
        assertEquals(Color.alpha(cornerOrig), Color.alpha(cornerNew))
        assertEquals(Color.red(cornerOrig), Color.red(cornerNew))
        assertEquals(Color.green(cornerOrig), Color.green(cornerNew))
        assertEquals(Color.blue(cornerOrig), Color.blue(cornerNew))
    }
}
