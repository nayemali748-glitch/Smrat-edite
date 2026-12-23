package com.example.data

import android.content.Context
import android.graphics.Typeface
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.ui.theme.CinzelFamily
import com.example.ui.theme.CourierPrimeFamily
import com.example.ui.theme.EbGaramondFamily
import com.example.ui.theme.HindSiliguriFamily
import com.example.ui.theme.IbmPlexMonoFamily
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LobsterFamily
import com.example.ui.theme.MerriweatherFamily
import com.example.ui.theme.NotoSansBengaliFamily
import com.example.ui.theme.NotoSansDevanagariFamily
import com.example.ui.theme.NotoSerifBengaliFamily
import com.example.ui.theme.NotoSerifDevanagariFamily
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.ui.theme.PlusJakartaSansFamily
import com.example.ui.theme.SpaceGroteskFamily
import java.io.File
import java.util.concurrent.ConcurrentHashMap

object LocalFontCatalog {
    val bundledFonts: List<FontProfile> = listOf(
        // Bengali Matching Engine Fonts
        FontProfile(
            id = "noto_serif_bengali",
            displayName = "Noto Serif Bengali",
            familyName = "Noto Serif Bengali",
            category = FontCategory.BENGALI,
            supportedScripts = setOf(ScriptType.BENGALI, ScriptType.LATIN, ScriptType.NUMERIC),
            resId = R.font.noto_serif_bengali,
            matraSupport = true,
            description = "Formal serif Bengali with crisp মাত্রা headline and strong conjunct shaping.",
            samplePreview = "পশ্চিমবঙ্গ সরকার • ৪৫৮৯/২০২৬"
        ),
        FontProfile(
            id = "noto_sans_bengali",
            displayName = "Noto Sans Bengali",
            familyName = "Noto Sans Bengali",
            category = FontCategory.BENGALI,
            supportedScripts = setOf(ScriptType.BENGALI, ScriptType.LATIN, ScriptType.NUMERIC),
            resId = R.font.noto_sans_bengali,
            matraSupport = true,
            description = "Balanced neutral sans Bengali preserving কার, ফলা, and যুক্তাক্ষর.",
            samplePreview = "বাংলা প্রশাসনিক বিজ্ঞপ্তি ও তথ্য"
        ),
        FontProfile(
            id = "hind_siliguri",
            displayName = "Hind Siliguri",
            familyName = "Hind Siliguri",
            category = FontCategory.BENGALI,
            supportedScripts = setOf(ScriptType.BENGALI, ScriptType.LATIN, ScriptType.NUMERIC),
            resId = R.font.hind_siliguri,
            matraSupport = true,
            description = "Geometric Bengali typeface ideal for UI forms, certificates, and modern print.",
            samplePreview = "স্মার্ট এডিট ফন্ট ম্যাচিং • ১২৩"
        ),
        // Hindi / Devanagari Fonts
        FontProfile(
            id = "noto_serif_devanagari",
            displayName = "Noto Serif Devanagari",
            familyName = "Noto Serif Devanagari",
            category = FontCategory.DEVANAGARI,
            supportedScripts = setOf(ScriptType.DEVANAGARI, ScriptType.LATIN, ScriptType.NUMERIC),
            resId = R.font.noto_serif_devanagari,
            matraSupport = true,
            description = "Traditional Devanagari serif with continuous shirorekha headline.",
            samplePreview = "भारत सरकार • सूचना पत्र २०२६"
        ),
        FontProfile(
            id = "noto_sans_devanagari",
            displayName = "Noto Sans Devanagari",
            familyName = "Noto Sans Devanagari",
            category = FontCategory.DEVANAGARI,
            supportedScripts = setOf(ScriptType.DEVANAGARI, ScriptType.LATIN, ScriptType.NUMERIC),
            resId = R.font.noto_sans_devanagari,
            matraSupport = true,
            description = "Clean contemporary Devanagari sans for official records and notices.",
            samplePreview = "कार्यालय आदेश संख्या ४२/२०२६"
        ),
        // Monospace / Receipts (WBSEDCL)
        FontProfile(
            id = "courier_prime",
            displayName = "Courier Prime",
            familyName = "Courier Prime",
            category = FontCategory.MONOSPACE,
            supportedScripts = setOf(ScriptType.LATIN, ScriptType.NUMERIC),
            isMonospace = true,
            resId = R.font.courier_prime,
            description = "Fixed-width slab receipt typeface matching dot-matrix & thermal printouts.",
            samplePreview = "RCPT: WB-2026-8841  ₹1,842.00"
        ),
        FontProfile(
            id = "ibm_plex_mono",
            displayName = "IBM Plex Mono",
            familyName = "IBM Plex Mono",
            category = FontCategory.MONOSPACE,
            supportedScripts = setOf(ScriptType.LATIN, ScriptType.NUMERIC),
            isMonospace = true,
            resId = R.font.ibm_plex_mono,
            description = "Technical tabular monospace for banking slips, invoices, and IDs.",
            samplePreview = "CONSUMER ID: 4009128371"
        ),
        FontProfile(
            id = "jetbrains_mono",
            displayName = "JetBrains Mono",
            familyName = "JetBrains Mono",
            category = FontCategory.MONOSPACE,
            supportedScripts = setOf(ScriptType.LATIN, ScriptType.NUMERIC),
            isMonospace = true,
            resId = R.font.jetbrains_mono,
            description = "High-x-height monospace with crisp zero & numeral distinction.",
            samplePreview = "TXN-9042-OK  18:42:09 IST"
        ),
        // Serif / Editorial & Formal
        FontProfile(
            id = "eb_garamond",
            displayName = "EB Garamond",
            familyName = "EB Garamond",
            category = FontCategory.SERIF,
            supportedScripts = setOf(ScriptType.LATIN, ScriptType.NUMERIC),
            resId = R.font.eb_garamond,
            description = "Classical old-style book serif with graceful stroke modulation.",
            samplePreview = "Official Statement & Archive"
        ),
        FontProfile(
            id = "merriweather",
            displayName = "Merriweather",
            familyName = "Merriweather",
            category = FontCategory.SERIF,
            supportedScripts = setOf(ScriptType.LATIN, ScriptType.NUMERIC),
            resId = R.font.merriweather,
            description = "Sturdy high-legibility serif suited for dense legal and scanned pages.",
            samplePreview = "Public Notification Bulletin"
        ),
        // Decorative / Display English
        FontProfile(
            id = "playfair_display",
            displayName = "Playfair Display",
            familyName = "Playfair Display",
            category = FontCategory.DISPLAY,
            supportedScripts = setOf(ScriptType.LATIN, ScriptType.NUMERIC),
            resId = R.font.playfair_display,
            description = "High-contrast transitional display serif for headlines and certificates.",
            samplePreview = "Certificate of Distinction"
        ),
        FontProfile(
            id = "cinzel",
            displayName = "Cinzel",
            familyName = "Cinzel",
            category = FontCategory.DISPLAY,
            supportedScripts = setOf(ScriptType.LATIN, ScriptType.NUMERIC),
            resId = R.font.cinzel,
            description = "Engraved Roman display capitals for formal awards and seals.",
            samplePreview = "GRAND EXHIBITION AWARD"
        ),
        FontProfile(
            id = "lobster",
            displayName = "Lobster",
            familyName = "Lobster",
            category = FontCategory.DISPLAY,
            supportedScripts = setOf(ScriptType.LATIN, ScriptType.NUMERIC),
            resId = R.font.lobster,
            description = "Expressive connected script font for decorative titles and invitations.",
            samplePreview = "With Warmest Regards"
        ),
        // Clean Sans
        FontProfile(
            id = "plus_jakarta_sans",
            displayName = "Plus Jakarta Sans",
            familyName = "Plus Jakarta Sans",
            category = FontCategory.SANS,
            supportedScripts = setOf(ScriptType.LATIN, ScriptType.NUMERIC),
            resId = R.font.plus_jakarta_sans,
            description = "Contemporary geometric humanist sans for modern corporate forms.",
            samplePreview = "Annual Operations Summary"
        ),
        FontProfile(
            id = "space_grotesk",
            displayName = "Space Grotesk",
            familyName = "Space Grotesk",
            category = FontCategory.SANS,
            supportedScripts = setOf(ScriptType.LATIN, ScriptType.NUMERIC),
            resId = R.font.space_grotesk,
            description = "Architectural grotesque with distinctive terminals for headers.",
            samplePreview = "TYPOGRAPHY SPECIMEN NO. 07"
        )
    )

    private val typefaceCache = ConcurrentHashMap<String, Typeface>()
    private val composeFamilyCache = ConcurrentHashMap<String, FontFamily>()

    fun bundledById(id: String): FontProfile =
        bundledFonts.firstOrNull { it.id == id } ?: bundledFonts.first { it.id == "plus_jakarta_sans" }

    fun resolveProfile(id: String, customFonts: List<FontProfile>): FontProfile =
        customFonts.firstOrNull { it.id == id }
            ?: bundledFonts.firstOrNull { it.id == id }
            ?: bundledFonts.first { it.id == "plus_jakarta_sans" }

    fun getAndroidTypeface(
        context: Context,
        profile: FontProfile,
        style: FontStyleVariant = FontStyleVariant.REGULAR
    ): Typeface {
        val baseKey = "${profile.id}:${profile.customFilePath ?: profile.resId}"
        val base = typefaceCache.getOrPut(baseKey) {
            when {
                profile.isCustom && !profile.customFilePath.isNullOrBlank() -> {
                    val file = File(profile.customFilePath)
                    if (file.exists()) Typeface.createFromFile(file) else Typeface.DEFAULT
                }
                profile.resId != null -> {
                    ResourcesCompat.getFont(context, profile.resId) ?: Typeface.DEFAULT
                }
                else -> Typeface.DEFAULT
            }
        }
        val targetStyle = when (style) {
            FontStyleVariant.REGULAR -> Typeface.NORMAL
            FontStyleVariant.BOLD -> Typeface.BOLD
            FontStyleVariant.ITALIC -> Typeface.ITALIC
            FontStyleVariant.BOLD_ITALIC -> Typeface.BOLD_ITALIC
        }
        return if (targetStyle == Typeface.NORMAL) base else Typeface.create(base, targetStyle)
    }

    fun getComposeFontFamily(profile: FontProfile): FontFamily {
        if (profile.isCustom && !profile.customFilePath.isNullOrBlank()) {
            return composeFamilyCache.getOrPut(profile.customFilePath) {
                val file = File(profile.customFilePath)
                if (file.exists()) {
                    try {
                        FontFamily(Font(file, weight = FontWeight.Normal))
                    } catch (_: Exception) {
                        FontFamily.Default
                    }
                } else {
                    FontFamily.Default
                }
            }
        }
        return when (profile.id) {
            "noto_sans_bengali" -> NotoSansBengaliFamily
            "noto_serif_bengali" -> NotoSerifBengaliFamily
            "hind_siliguri" -> HindSiliguriFamily
            "noto_sans_devanagari" -> NotoSansDevanagariFamily
            "noto_serif_devanagari" -> NotoSerifDevanagariFamily
            "courier_prime" -> CourierPrimeFamily
            "ibm_plex_mono" -> IbmPlexMonoFamily
            "jetbrains_mono" -> JetBrainsMonoFamily
            "eb_garamond" -> EbGaramondFamily
            "merriweather" -> MerriweatherFamily
            "playfair_display" -> PlayfairDisplayFamily
            "cinzel" -> CinzelFamily
            "lobster" -> LobsterFamily
            "space_grotesk" -> SpaceGroteskFamily
            else -> PlusJakartaSansFamily
        }
    }

    fun detectScript(text: String): ScriptType {
        var hasBengali = false
        var hasDevanagari = false
        var hasLatin = false
        var hasDigit = false
        for (ch in text) {
            when (ch.code) {
                in 0x0980..0x09FF -> hasBengali = true
                in 0x0900..0x097F -> hasDevanagari = true
                in 'A'.code..'Z'.code, in 'a'.code..'z'.code -> hasLatin = true
                in '0'.code..'9'.code -> hasDigit = true
            }
        }
        val scriptCount = listOf(hasBengali, hasDevanagari, hasLatin).count { it }
        return when {
            scriptCount >= 2 -> ScriptType.MIXED
            hasBengali -> ScriptType.BENGALI
            hasDevanagari -> ScriptType.DEVANAGARI
            hasLatin -> ScriptType.LATIN
            hasDigit -> ScriptType.NUMERIC
            else -> ScriptType.LATIN
        }
    }

    fun analyzeBengaliMetrics(text: String, strokePx: Float): BengaliTypographyMetrics? {
        val hasBengali = text.any { it.code in 0x0980..0x09FF }
        if (!hasBengali) return null

        val vowelSigns = buildList {
            if ('\u09BE' in text) add("া (আ-কার)")
            if ('\u09BF' in text) add("ি (ই-কার)")
            if ('\u09C0' in text) add("ী (ঈ-কার)")
            if ('\u09C1' in text) add("ু (উ-কার)")
            if ('\u09C2' in text) add("ূ (ঊ-কার)")
            if ('\u09C7' in text) add("ে (এ-কার)")
            if ('\u09C8' in text) add("ৈ (ঐ-কার)")
            if ('\u09CB' in text) add("ো (ও-কার)")
        }
        val hasHasanta = '\u09CD' in text
        val falaList = buildList {
            if (text.contains("\u09CD\u09AF")) add("্য (য-ফলা)")
            if (text.contains("\u09CD\u09B0")) add("্র (র-ফলা)")
            if (text.contains("\u09CD\u09AC")) add("্ব (ব-ফলা)")
            if (text.contains("\u09CD\u09AE")) add("্ম (ম-ফলা)")
            if (text.contains("\u09B0\u09CD")) add("র্ (রেফ)")
        }
        val hasBnDigits = text.any { it.code in 0x09E6..0x09EF }
        val hasEnDigits = text.any { it in '0'..'9' }
        val numeralDesc = when {
            hasBnDigits && hasEnDigits -> "Mixed (বাংলা + Western)"
            hasBnDigits -> "Bengali Numerals (০-৯)"
            hasEnDigits -> "Western Numerals (0-9)"
            else -> "No numerals in region"
        }
        val strokeLabel = when {
            strokePx >= 2.8f -> "Bold / Heavy (${"%.1f".format(strokePx)} px)"
            strokePx >= 1.9f -> "Regular Medium (${"%.1f".format(strokePx)} px)"
            else -> "Fine / Light (${"%.1f".format(strokePx)} px)"
        }
        return BengaliTypographyMetrics(
            matraStructure = if (hasBengali) "Continuous top মাত্রা aligned" else "N/A",
            conjunctIntegrity = if (hasHasanta) "যুক্তাক্ষর active (HarfBuzz shaped)" else "No conjunct clusters",
            vowelSignsDetected = vowelSigns.ifEmpty { listOf("Standard intrinsic vowels") },
            falaDetected = falaList.ifEmpty { listOf("None detected") },
            numeralScript = numeralDesc,
            baselineConsistencyPercent = if (hasHasanta) 96 else 98,
            strokeThicknessLabel = strokeLabel
        )
    }

    fun recommendedAlternatives(
        primaryId: String,
        scriptType: ScriptType,
        isMonospace: Boolean,
        customFonts: List<FontProfile>
    ): List<FontAlternative> {
        val candidates = mutableListOf<FontAlternative>()
        // Prioritize matching script custom fonts first!
        customFonts.filter {
            it.id != primaryId && (
                scriptType == ScriptType.LATIN ||
                    scriptType == ScriptType.NUMERIC ||
                    it.supportedScripts.contains(scriptType) ||
                    scriptType == ScriptType.MIXED
                )
        }.take(2).forEach { custom ->
            candidates.add(
                FontAlternative(
                    fontId = custom.id,
                    displayName = "${custom.displayName} (Custom)",
                    similarityPercent = 91,
                    reason = "User-uploaded font file supporting target script."
                )
            )
        }

        val pool = when {
            scriptType == ScriptType.BENGALI -> bundledFonts.filter { it.category == FontCategory.BENGALI }
            scriptType == ScriptType.DEVANAGARI -> bundledFonts.filter { it.category == FontCategory.DEVANAGARI }
            scriptType == ScriptType.MIXED -> bundledFonts.filter {
                it.category == FontCategory.BENGALI || it.category == FontCategory.DEVANAGARI || it.category == FontCategory.SANS
            }
            isMonospace -> bundledFonts.filter { it.isMonospace }
            else -> bundledFonts.filter { it.id != primaryId && it.supportedScripts.contains(ScriptType.LATIN) }
        }

        val baseScores = listOf(89, 82, 76, 71)
        pool.filter { it.id != primaryId }.take(4).forEachIndexed { idx, font ->
            val reason = when {
                font.category == FontCategory.BENGALI -> "Preserves Bengali মাত্রা, কার, ফলা, and conjunct shaping."
                font.category == FontCategory.DEVANAGARI -> "Maintains Devanagari shirorekha headline continuity."
                font.isMonospace -> "Fixed-width glyph advance matching tabular/receipt alignment."
                font.category == FontCategory.DISPLAY -> "Similar high-contrast decorative stroke profile."
                font.category == FontCategory.SERIF -> "Comparable serif bracket shape and x-height ratio."
                else -> "Clean geometric proportion substitute."
            }
            candidates.add(
                FontAlternative(
                    fontId = font.id,
                    displayName = font.displayName,
                    similarityPercent = baseScores.getOrElse(idx) { 68 },
                    reason = reason
                )
            )
        }
        return candidates.take(5)
    }
}
