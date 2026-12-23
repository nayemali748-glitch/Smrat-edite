package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.data.DocumentProject
import com.example.data.DocumentSourceType
import com.example.data.EmbeddedPdfFontInfo
import com.example.data.FontMatchReport
import com.example.data.FontStyleVariant
import com.example.data.LocalFontCatalog
import com.example.data.MatchTier
import com.example.data.ScriptType
import com.example.data.TextAlignmentMode
import com.example.data.TextRegion
import kotlin.random.Random

data class SampleDocumentSpec(
    val index: Int,
    val id: String,
    val title: String,
    val subtitle: String,
    val badge: String,
    val scriptLabel: String,
    val tier: MatchTier,
    val accentHex: Int
)

/**
 * Generates crisp, authentic, editable Bitmaps for all 7 mandatory real-world tests
 * requested in the Smart Edit specification.
 */
object SampleDocumentGenerator {
    val specs: List<SampleDocumentSpec> = listOf(
        SampleDocumentSpec(
            index = 1,
            id = "sample_wbsedcl",
            title = "WBSEDCL Receipt",
            subtitle = "Monospaced electricity payment slip",
            badge = "MONO",
            scriptLabel = "EN • NUM",
            tier = MatchTier.VERIFIED_ORIGINAL,
            accentHex = Color.rgb(15, 118, 110)
        ),
        SampleDocumentSpec(
            index = 2,
            id = "sample_bengali_gov",
            title = "Bengali Gov. Order",
            subtitle = "পশ্চিমবঙ্গ সরকার • যুক্তাক্ষর ও মাত্রা",
            badge = "বাংলা",
            scriptLabel = "BN • SERIF",
            tier = MatchTier.PROBABLE_MATCH,
            accentHex = Color.rgb(180, 83, 9)
        ),
        SampleDocumentSpec(
            index = 3,
            id = "sample_bengali_scan",
            title = "Bengali Scanned PDF",
            subtitle = "Aged scan with uncommon typography",
            badge = "SCAN",
            scriptLabel = "BN • PDF",
            tier = MatchTier.CLOSEST_SUBSTITUTE,
            accentHex = Color.rgb(71, 85, 105)
        ),
        SampleDocumentSpec(
            index = 4,
            id = "sample_hindi_doc",
            title = "Hindi Notice",
            subtitle = "भारत सरकार • सूचना पत्र २०२६",
            badge = "हिन्दी",
            scriptLabel = "HI • DEVA",
            tier = MatchTier.PROBABLE_MATCH,
            accentHex = Color.rgb(194, 65, 12)
        ),
        SampleDocumentSpec(
            index = 5,
            id = "sample_english_deco",
            title = "Decorative Award",
            subtitle = "Engraved serif & script certificate",
            badge = "DECO",
            scriptLabel = "EN • DISP",
            tier = MatchTier.PROBABLE_MATCH,
            accentHex = Color.rgb(30, 64, 175)
        ),
        SampleDocumentSpec(
            index = 6,
            id = "sample_mixed_lang",
            title = "Mixed-Language Form",
            subtitle = "English + বাংলা + हिन्दी notice",
            badge = "MIXED",
            scriptLabel = "3 SCRIPTS",
            tier = MatchTier.PROBABLE_MATCH,
            accentHex = Color.rgb(20, 35, 60)
        ),
        SampleDocumentSpec(
            index = 7,
            id = "sample_multi_font",
            title = "Multi-Font Bulletin",
            subtitle = "5 distinct font families on one page",
            badge = "MULTI",
            scriptLabel = "5 FONTS",
            tier = MatchTier.VERIFIED_ORIGINAL,
            accentHex = Color.rgb(15, 118, 110)
        )
    )

    fun generate(context: Context, index: Int): Pair<DocumentProject, Bitmap> = when (index) {
        1 -> buildWbsedclReceipt(context)
        2 -> buildBengaliGovDocument(context)
        3 -> buildBengaliScannedPdf(context)
        4 -> buildHindiDocument(context)
        5 -> buildEnglishDecorativeDoc(context)
        6 -> buildMixedLanguageDoc(context)
        else -> buildMultiFontBulletin(context)
    }

    private fun buildWbsedclReceipt(context: Context): Pair<DocumentProject, Bitmap> {
        val w = 1080
        val h = 1480
        val paper = Color.rgb(246, 244, 236)
        val ink = Color.rgb(22, 26, 33)
        val muted = Color.rgb(74, 80, 92)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(paper)
        addSubtlePaperNoise(canvas, w, h, paper, 101, 2400)

        val borderPaint = Paint().apply {
            color = Color.rgb(190, 186, 174)
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRect(56f, 56f, w - 56f, h - 56f, borderPaint)

        val dashPaint = Paint().apply {
            color = muted
            strokeWidth = 2.5f
            pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
        }
        canvas.drawLine(90f, 265f, w - 90f, 265f, dashPaint)
        canvas.drawLine(90f, 995f, w - 90f, 995f, dashPaint)
        canvas.drawLine(90f, 1150f, w - 90f, 1150f, dashPaint)

        val regions = listOf(
            makeRegion(
                id = "wb_header", label = "Utility Header", text = "WBSEDCL PAYMENT RECEIPT",
                fontId = "courier_prime", style = FontStyleVariant.BOLD, sizePx = 46f,
                l = 0.09f, t = 0.075f, r = 0.91f, b = 0.125f, ink = ink, bg = paper,
                align = TextAlignmentMode.CENTER, tier = MatchTier.VERIFIED_ORIGINAL,
                detected = "CourierPrime-Bold (Embedded PDF)", conf = 97, isRaster = false,
                rationale = "Fixed-width advance width variance < 0.4%. Embedded TrueType monospace stream identified in receipt PDF."
            ),
            makeRegion(
                id = "wb_sub", label = "Office Division", text = "WEST BENGAL STATE ELECTRICITY DIST. CO. LTD\nBIDHANNAGAR DIVISION  •  UNIT: 042",
                fontId = "courier_prime", style = FontStyleVariant.REGULAR, sizePx = 28f,
                l = 0.09f, t = 0.128f, r = 0.91f, b = 0.174f, ink = muted, bg = paper,
                align = TextAlignmentMode.CENTER, tier = MatchTier.VERIFIED_ORIGINAL,
                detected = "CourierPrime-Regular", conf = 96, isRaster = false,
                rationale = "Uniform tabular character pitch matching receipt header font family."
            ),
            makeRegion(
                id = "wb_rcpt", label = "Receipt Number", text = "RECEIPT NO   : WB-2026-884129",
                fontId = "courier_prime", style = FontStyleVariant.REGULAR, sizePx = 34f,
                l = 0.09f, t = 0.21f, r = 0.91f, b = 0.26f, ink = ink, bg = paper,
                tier = MatchTier.VERIFIED_ORIGINAL, detected = "CourierPrime-Regular", conf = 98, isRaster = false
            ),
            makeRegion(
                id = "wb_date", label = "Transaction Date", text = "TXN DATE     : 23-12-2026  18:42:09",
                fontId = "courier_prime", style = FontStyleVariant.REGULAR, sizePx = 34f,
                l = 0.09f, t = 0.27f, r = 0.91f, b = 0.32f, ink = ink, bg = paper,
                tier = MatchTier.VERIFIED_ORIGINAL, detected = "CourierPrime-Regular", conf = 97, isRaster = false
            ),
            makeRegion(
                id = "wb_cid", label = "Consumer ID", text = "CONSUMER ID  : 4009128371",
                fontId = "courier_prime", style = FontStyleVariant.BOLD, sizePx = 36f,
                l = 0.09f, t = 0.34f, r = 0.91f, b = 0.39f, ink = ink, bg = paper,
                tier = MatchTier.VERIFIED_ORIGINAL, detected = "CourierPrime-Bold", conf = 97, isRaster = false
            ),
            makeRegion(
                id = "wb_name", label = "Consumer Name", text = "NAME         : SUBHASHIS ROY",
                fontId = "courier_prime", style = FontStyleVariant.REGULAR, sizePx = 34f,
                l = 0.09f, t = 0.405f, r = 0.91f, b = 0.455f, ink = ink, bg = paper,
                tier = MatchTier.VERIFIED_ORIGINAL, detected = "CourierPrime-Regular", conf = 96, isRaster = false
            ),
            makeRegion(
                id = "wb_period", label = "Billing Cycle", text = "BILL PERIOD  : OCT 2026 - DEC 2026\nUNITS USED   : 268 kWh (DOMESTIC)",
                fontId = "courier_prime", style = FontStyleVariant.REGULAR, sizePx = 33f,
                l = 0.09f, t = 0.47f, r = 0.91f, b = 0.56f, ink = ink, bg = paper,
                tier = MatchTier.VERIFIED_ORIGINAL, detected = "CourierPrime-Regular", conf = 95, isRaster = false
            ),
            makeRegion(
                id = "wb_mode", label = "Payment Mode", text = "PAYMENT MODE : UPI / ONLINE\nSTATUS       : TRANSACTION SUCCESSFUL",
                fontId = "ibm_plex_mono", style = FontStyleVariant.REGULAR, sizePx = 32f,
                l = 0.09f, t = 0.575f, r = 0.91f, b = 0.655f, ink = Color.rgb(15, 118, 110), bg = paper,
                tier = MatchTier.PROBABLE_MATCH, detected = "IBM Plex Mono (Secondary Table)", conf = 84, isRaster = false
            ),
            makeRegion(
                id = "wb_amount", label = "Total Paid Amount", text = "AMOUNT PAID  : Rs. 1,842.00",
                fontId = "courier_prime", style = FontStyleVariant.BOLD, sizePx = 46f,
                l = 0.09f, t = 0.695f, r = 0.91f, b = 0.76f, ink = Color.rgb(15, 23, 42), bg = paper,
                tier = MatchTier.VERIFIED_ORIGINAL, detected = "CourierPrime-Bold", conf = 98, isRaster = false
            ),
            makeRegion(
                id = "wb_foot", label = "Verification Footer", text = "SYSTEM GENERATED RECEIPT • NO SIGNATURE NEEDED\nAUTH CODE: #WBS-9042-77B1",
                fontId = "jetbrains_mono", style = FontStyleVariant.REGULAR, sizePx = 25f,
                l = 0.09f, t = 0.80f, r = 0.91f, b = 0.875f, ink = muted, bg = paper,
                align = TextAlignmentMode.CENTER, tier = MatchTier.PROBABLE_MATCH,
                detected = "JetBrains Mono", conf = 82, isRaster = false
            )
        )

        drawRegionsOntoCanvas(context, canvas, w.toFloat(), h.toFloat(), regions)

        val project = DocumentProject(
            id = "sample_wbsedcl",
            title = "WBSEDCL Receipt",
            subtitle = "Monospaced receipt • 10 editable fields",
            categoryTag = "MONO RECEIPT",
            sourceType = DocumentSourceType.PDF_EMBEDDED,
            width = w,
            height = h,
            isScannedPaper = true,
            embeddedPdfFonts = listOf(
                EmbeddedPdfFontInfo("ABCDEF+CourierPrime-Regular", "CIDFontType2", true, true, "Identity-H", "courier_prime"),
                EmbeddedPdfFontInfo("ABCDEF+CourierPrime-Bold", "CIDFontType2", true, true, "Identity-H", "courier_prime"),
                EmbeddedPdfFontInfo("GHIJKL+IBMPlexMono-Regular", "TrueType", true, true, "WinAnsiEncoding", "ibm_plex_mono")
            ),
            regions = regions,
            testCaseIndex = 1
        )
        return project to bmp
    }

    private fun buildBengaliGovDocument(context: Context): Pair<DocumentProject, Bitmap> {
        val w = 1080
        val h = 1480
        val paper = Color.rgb(252, 250, 244)
        val ink = Color.rgb(20, 24, 31)
        val sealBlue = Color.rgb(20, 48, 96)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(paper)

        val framePaint = Paint().apply {
            color = sealBlue
            style = Paint.Style.STROKE
            strokeWidth = 6f
        }
        canvas.drawRect(44f, 44f, w - 44f, h - 44f, framePaint)
        framePaint.strokeWidth = 2f
        canvas.drawRect(56f, 56f, w - 56f, h - 56f, framePaint)

        // Minimalist official emblem circle
        val emblemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(225, 232, 245)
            style = Paint.Style.FILL
        }
        canvas.drawCircle(w / 2f, 155f, 56f, emblemPaint)
        emblemPaint.color = sealBlue
        emblemPaint.style = Paint.Style.STROKE
        emblemPaint.strokeWidth = 4f
        canvas.drawCircle(w / 2f, 155f, 56f, emblemPaint)
        val emblemText = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = sealBlue
            textSize = 42f
            textAlign = Paint.Align.CENTER
            typeface = LocalFontCatalog.getAndroidTypeface(
                context, LocalFontCatalog.bundledById("noto_serif_bengali"), FontStyleVariant.BOLD
            )
        }
        canvas.drawText("পব", w / 2f, 171f, emblemText)

        // Divider
        val rulePaint = Paint().apply { color = sealBlue; strokeWidth = 3f }
        canvas.drawLine(100f, 388f, w - 100f, 388f, rulePaint)

        val regions = listOf(
            makeRegion(
                id = "bn_gov_title", label = "Government Title", text = "পশ্চিমবঙ্গ সরকার",
                fontId = "noto_serif_bengali", style = FontStyleVariant.BOLD, sizePx = 62f,
                l = 0.12f, t = 0.155f, r = 0.88f, b = 0.215f, ink = sealBlue, bg = paper,
                align = TextAlignmentMode.CENTER, tier = MatchTier.PROBABLE_MATCH,
                detected = "Noto Serif Bengali Bold", conf = 88, isRaster = true,
                rationale = "Strong Bengali serif headline match; continuous top মাত্রা and triangular terminals match Noto Serif Bengali."
            ),
            makeRegion(
                id = "bn_gov_dept", label = "Department Name", text = "তথ্য ও সংস্কৃতি দপ্তর • নবান্ন, হাওড়া",
                fontId = "noto_serif_bengali", style = FontStyleVariant.REGULAR, sizePx = 34f,
                l = 0.12f, t = 0.218f, r = 0.88f, b = 0.258f, ink = ink, bg = paper,
                align = TextAlignmentMode.CENTER, tier = MatchTier.PROBABLE_MATCH,
                detected = "Noto Serif Bengali Regular", conf = 86, isRaster = true
            ),
            makeRegion(
                id = "bn_gov_memo", label = "Memo Number & Date", text = "স্মারক সংখ্যা: ৪৫৮৯/২০২৬/প্রশাসন      তারিখ: ২৩ ডিসেম্বর ২০২৬",
                fontId = "noto_sans_bengali", style = FontStyleVariant.BOLD, sizePx = 30f,
                l = 0.09f, t = 0.285f, r = 0.91f, b = 0.335f, ink = ink, bg = paper,
                tier = MatchTier.PROBABLE_MATCH, detected = "Noto Sans Bengali", conf = 83, isRaster = true
            ),
            makeRegion(
                id = "bn_gov_subject", label = "Notification Subject", text = "বিষয়: সরকারি নথিপত্র যাচাইকরণ ও স্বাক্ষর নিশ্চিতকরণ প্রসঙ্গে",
                fontId = "noto_serif_bengali", style = FontStyleVariant.BOLD, sizePx = 35f,
                l = 0.09f, t = 0.365f, r = 0.91f, b = 0.435f, ink = sealBlue, bg = paper,
                tier = MatchTier.PROBABLE_MATCH, detected = "Noto Serif Bengali Bold", conf = 85, isRaster = true
            ),
            makeRegion(
                id = "bn_gov_body", label = "Official Body Text",
                text = "এতদ্বারা সংশ্লিষ্ট সকল দপ্তর ও আধিকারিককে জানানো যাইতেছে যে, ডিজিটাল নথি সংরক্ষণের ক্ষেত্রে মূল বাংলা অক্ষরের গঠন, মাত্রা, কার, ফলা এবং যুক্তাক্ষর অক্ষুণ্ণ রাখা বাধ্যতামূলক।",
                fontId = "noto_serif_bengali", style = FontStyleVariant.REGULAR, sizePx = 34f,
                l = 0.09f, t = 0.46f, r = 0.91f, b = 0.65f, ink = ink, bg = paper,
                lineHeight = 1.45f, tier = MatchTier.PROBABLE_MATCH, detected = "Noto Serif Bengali Regular", conf = 84, isRaster = true
            ),
            makeRegion(
                id = "bn_gov_sign", label = "Signatory Block",
                text = "আদেশক্রমে,\nযুগ্ম সচিব, পশ্চিমবঙ্গ সরকার\nকোড: WB-৪৫৮৯",
                fontId = "noto_serif_bengali", style = FontStyleVariant.REGULAR, sizePx = 31f,
                l = 0.50f, t = 0.72f, r = 0.90f, b = 0.855f, ink = ink, bg = paper,
                align = TextAlignmentMode.RIGHT, lineHeight = 1.38f, tier = MatchTier.PROBABLE_MATCH,
                detected = "Noto Serif Bengali Regular", conf = 82, isRaster = true
            )
        )

        drawRegionsOntoCanvas(context, canvas, w.toFloat(), h.toFloat(), regions)

        val project = DocumentProject(
            id = "sample_bengali_gov",
            title = "Bengali Gov. Order",
            subtitle = "যুক্তাক্ষর, কার, ফলা ও মাত্রা preserved",
            categoryTag = "বাংলা GOV",
            sourceType = DocumentSourceType.IMAGE_UPLOAD,
            width = w,
            height = h,
            regions = regions,
            testCaseIndex = 2
        )
        return project to bmp
    }

    private fun buildBengaliScannedPdf(context: Context): Pair<DocumentProject, Bitmap> {
        val w = 1080
        val h = 1480
        val agedPaper = Color.rgb(239, 231, 211)
        val sepiaInk = Color.rgb(46, 39, 32)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(agedPaper)
        addSubtlePaperNoise(canvas, w, h, agedPaper, 303, 5200)

        // Subtle scan crease line
        val creasePaint = Paint().apply {
            color = Color.argb(42, 110, 92, 68)
            strokeWidth = 6f
        }
        canvas.drawLine(0f, h * 0.52f, w.toFloat(), h * 0.525f, creasePaint)

        val regions = listOf(
            makeRegion(
                id = "bn_scan_title", label = "Scanned Headline", text = "পুরোনো বাংলা দলিলের অনুলিপি",
                fontId = "hind_siliguri", style = FontStyleVariant.BOLD, sizePx = 52f,
                l = 0.09f, t = 0.11f, r = 0.91f, b = 0.18f, ink = sepiaInk, bg = agedPaper,
                align = TextAlignmentMode.CENTER, tier = MatchTier.CLOSEST_SUBSTITUTE,
                detected = "Uncommon Regional Print (Raster)", conf = 58, isRaster = true, grain = true,
                rationale = "Scanned image-only PDF with grain and uncommon Bengali glyph proportions. Exact original font file cannot be recovered; Hind Siliguri chosen as closest visual substitute."
            ),
            makeRegion(
                id = "bn_scan_meta", label = "Archive Stamp", text = "নথি নং: ১৭২/ক   সাল: ১৯৯৮   পৃষ্ঠা: ০৩",
                fontId = "noto_serif_bengali", style = FontStyleVariant.REGULAR, sizePx = 31f,
                l = 0.09f, t = 0.22f, r = 0.91f, b = 0.28f, ink = Color.rgb(78, 62, 48), bg = agedPaper,
                tier = MatchTier.CLOSEST_SUBSTITUTE, detected = "Legacy Lead-Type Bengali (Substitute)", conf = 54, isRaster = true, grain = true
            ),
            makeRegion(
                id = "bn_scan_body", label = "Scanned Paragraph",
                text = "উক্ত জমির সীমানা ও স্বত্বাধিকার সংক্রান্ত বিবরণ মূল খতিয়ান অনুযায়ী লিপিবদ্ধ করা হইল। সকল যুক্তাক্ষর ও স্বরচিহ্ন অপরিবর্তিত রাখিয়া কেবল নির্বাচিত অংশ সংশোধনযোগ্য।",
                fontId = "noto_serif_bengali", style = FontStyleVariant.REGULAR, sizePx = 35f,
                l = 0.09f, t = 0.34f, r = 0.91f, b = 0.56f, ink = sepiaInk, bg = agedPaper,
                lineHeight = 1.5f, tier = MatchTier.CLOSEST_SUBSTITUTE,
                detected = "Uncommon Bengali Serif (Raster)", conf = 52, isRaster = true, grain = true
            ),
            makeRegion(
                id = "bn_scan_note", label = "Margin Annotation",
                text = "দ্রষ্টব্য: মূল ফন্ট ফাইল আপলোড করলে আরও নিখুঁত ম্যাচ সম্ভব।",
                fontId = "noto_sans_bengali", style = FontStyleVariant.ITALIC, sizePx = 29f,
                l = 0.09f, t = 0.66f, r = 0.91f, b = 0.74f, ink = Color.rgb(92, 64, 51), bg = agedPaper,
                tier = MatchTier.CLOSEST_SUBSTITUTE, detected = "Raster Italic Note (Substitute)", conf = 49, isRaster = true, grain = true
            )
        )

        drawRegionsOntoCanvas(context, canvas, w.toFloat(), h.toFloat(), regions)

        val project = DocumentProject(
            id = "sample_bengali_scan",
            title = "Bengali Scanned PDF",
            subtitle = "Image-only scan • Tier C honest substitute",
            categoryTag = "SCANNED PDF",
            sourceType = DocumentSourceType.PDF_SCANNED,
            width = w,
            height = h,
            pageCount = 3,
            isScannedPaper = true,
            embeddedPdfFonts = emptyList(),
            regions = regions,
            testCaseIndex = 3
        )
        return project to bmp
    }

    private fun buildHindiDocument(context: Context): Pair<DocumentProject, Bitmap> {
        val w = 1080
        val h = 1480
        val paper = Color.rgb(252, 250, 246)
        val ink = Color.rgb(26, 26, 30)
        val accent = Color.rgb(168, 50, 20)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(paper)

        val barPaint = Paint().apply { color = accent }
        canvas.drawRect(0f, 0f, w.toFloat(), 26f, barPaint)
        canvas.drawRect(88f, 290f, w - 88f, 296f, barPaint)

        val regions = listOf(
            makeRegion(
                id = "hi_head", label = "Devanagari Header", text = "भारत सरकार • सूचना पत्र",
                fontId = "noto_serif_devanagari", style = FontStyleVariant.BOLD, sizePx = 56f,
                l = 0.09f, t = 0.09f, r = 0.91f, b = 0.16f, ink = accent, bg = paper,
                align = TextAlignmentMode.CENTER, tier = MatchTier.PROBABLE_MATCH,
                detected = "Noto Serif Devanagari Bold", conf = 87, isRaster = true
            ),
            makeRegion(
                id = "hi_ref", label = "Reference Number", text = "आदेश संख्या: ४२/२०२६          दिनांक: २३ दिसम्बर २०२६",
                fontId = "noto_sans_devanagari", style = FontStyleVariant.BOLD, sizePx = 31f,
                l = 0.09f, t = 0.22f, r = 0.91f, b = 0.27f, ink = ink, bg = paper,
                tier = MatchTier.PROBABLE_MATCH, detected = "Noto Sans Devanagari", conf = 84, isRaster = true
            ),
            makeRegion(
                id = "hi_body", label = "Main Notice Text",
                text = "सभी संबंधित विभागों को सूचित किया जाता है कि दस्तावेज़ों के संपादन में मूल शिरोरेखा, मात्राओं और अक्षरों के स्वरूप को यथावत बनाए रखना अनिवार्य है।",
                fontId = "noto_serif_devanagari", style = FontStyleVariant.REGULAR, sizePx = 36f,
                l = 0.09f, t = 0.34f, r = 0.91f, b = 0.56f, ink = ink, bg = paper,
                lineHeight = 1.48f, tier = MatchTier.PROBABLE_MATCH, detected = "Noto Serif Devanagari", conf = 83, isRaster = true
            ),
            makeRegion(
                id = "hi_sign", label = "Office Signatory", text = "हस्ताक्षर: मुख्य अधिकारी\nकार्यालय: नई दिल्ली",
                fontId = "noto_sans_devanagari", style = FontStyleVariant.REGULAR, sizePx = 32f,
                l = 0.48f, t = 0.67f, r = 0.91f, b = 0.78f, ink = accent, bg = paper,
                align = TextAlignmentMode.RIGHT, lineHeight = 1.4f, tier = MatchTier.PROBABLE_MATCH,
                detected = "Noto Sans Devanagari", conf = 81, isRaster = true
            )
        )
        drawRegionsOntoCanvas(context, canvas, w.toFloat(), h.toFloat(), regions)

        val project = DocumentProject(
            id = "sample_hindi_doc",
            title = "Hindi Notice",
            subtitle = "Devanagari shirorekha & numerals",
            categoryTag = "हिन्दी DOC",
            sourceType = DocumentSourceType.IMAGE_UPLOAD,
            width = w,
            height = h,
            regions = regions,
            testCaseIndex = 4
        )
        return project to bmp
    }

    private fun buildEnglishDecorativeDoc(context: Context): Pair<DocumentProject, Bitmap> {
        val w = 1080
        val h = 1480
        val cream = Color.rgb(250, 245, 232)
        val gold = Color.rgb(166, 124, 52)
        val navy = Color.rgb(22, 34, 58)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(cream)

        val border = Paint().apply {
            color = gold
            style = Paint.Style.STROKE
            strokeWidth = 10f
        }
        canvas.drawRect(42f, 42f, w - 42f, h - 42f, border)
        border.strokeWidth = 3f
        canvas.drawRect(64f, 64f, w - 64f, h - 64f, border)

        val regions = listOf(
            makeRegion(
                id = "en_deco_crest", label = "Engraved Display Title", text = "CERTIFICATE OF EXCELLENCE",
                fontId = "cinzel", style = FontStyleVariant.BOLD, sizePx = 50f,
                l = 0.09f, t = 0.14f, r = 0.91f, b = 0.22f, ink = navy, bg = cream,
                align = TextAlignmentMode.CENTER, letterSpacing = 0.08f,
                tier = MatchTier.PROBABLE_MATCH, detected = "Cinzel Decorative Caps", conf = 86, isRaster = true
            ),
            makeRegion(
                id = "en_deco_sub", label = "Presentation Subtitle", text = "Proudly Presented To",
                fontId = "lobster", style = FontStyleVariant.REGULAR, sizePx = 48f,
                l = 0.15f, t = 0.28f, r = 0.85f, b = 0.35f, ink = gold, bg = cream,
                align = TextAlignmentMode.CENTER, tier = MatchTier.PROBABLE_MATCH,
                detected = "Lobster Connected Script", conf = 84, isRaster = true
            ),
            makeRegion(
                id = "en_deco_name", label = "Recipient Name", text = "Ananya Chatterjee",
                fontId = "playfair_display", style = FontStyleVariant.BOLD_ITALIC, sizePx = 68f,
                l = 0.10f, t = 0.40f, r = 0.90f, b = 0.49f, ink = navy, bg = cream,
                align = TextAlignmentMode.CENTER, tier = MatchTier.PROBABLE_MATCH,
                detected = "Playfair Display Italic", conf = 89, isRaster = true
            ),
            makeRegion(
                id = "en_deco_body", label = "Citation Body",
                text = "For extraordinary craftsmanship in typographic preservation,\narchival layout design, and multilingual print fidelity.",
                fontId = "eb_garamond", style = FontStyleVariant.REGULAR, sizePx = 33f,
                l = 0.11f, t = 0.56f, r = 0.89f, b = 0.67f, ink = Color.rgb(55, 62, 74), bg = cream,
                align = TextAlignmentMode.CENTER, lineHeight = 1.4f,
                tier = MatchTier.PROBABLE_MATCH, detected = "EB Garamond Old-Style", conf = 82, isRaster = true
            ),
            makeRegion(
                id = "en_deco_date", label = "Issue Date", text = "DECEMBER 23, 2026  •  KOLKATA",
                fontId = "cinzel", style = FontStyleVariant.REGULAR, sizePx = 28f,
                l = 0.14f, t = 0.78f, r = 0.86f, b = 0.84f, ink = gold, bg = cream,
                align = TextAlignmentMode.CENTER, letterSpacing = 0.06f,
                tier = MatchTier.PROBABLE_MATCH, detected = "Cinzel Regular", conf = 80, isRaster = true
            )
        )
        drawRegionsOntoCanvas(context, canvas, w.toFloat(), h.toFloat(), regions)

        val project = DocumentProject(
            id = "sample_english_deco",
            title = "Decorative Award",
            subtitle = "Cinzel, Lobster & Playfair Display",
            categoryTag = "DECORATIVE",
            sourceType = DocumentSourceType.IMAGE_UPLOAD,
            width = w,
            height = h,
            regions = regions,
            testCaseIndex = 5
        )
        return project to bmp
    }

    private fun buildMixedLanguageDoc(context: Context): Pair<DocumentProject, Bitmap> {
        val w = 1080
        val h = 1480
        val paper = Color.rgb(251, 252, 253)
        val ink = Color.rgb(20, 26, 36)
        val cobalt = Color.rgb(30, 64, 175)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(paper)

        val stripPaint = Paint().apply { color = Color.rgb(20, 35, 60) }
        canvas.drawRect(0f, 0f, w.toFloat(), 180f, stripPaint)

        val regions = listOf(
            makeRegion(
                id = "mix_en_head", label = "English Header", text = "REGIONAL VERIFICATION NOTICE",
                fontId = "space_grotesk", style = FontStyleVariant.BOLD, sizePx = 46f,
                l = 0.08f, t = 0.04f, r = 0.92f, b = 0.10f, ink = Color.WHITE, bg = Color.rgb(20, 35, 60),
                align = TextAlignmentMode.CENTER, tier = MatchTier.PROBABLE_MATCH,
                detected = "Space Grotesk Bold", conf = 87, isRaster = true
            ),
            makeRegion(
                id = "mix_bn", label = "Bengali Section",
                text = "বাংলা: আবেদনকারীর নাম ও ঠিকানা মূল নথির সাথে মিলিয়ে নিন। নম্বর: ২০২৬/৯০৪",
                fontId = "noto_sans_bengali", style = FontStyleVariant.REGULAR, sizePx = 35f,
                l = 0.08f, t = 0.20f, r = 0.92f, b = 0.34f, ink = ink, bg = paper,
                lineHeight = 1.42f, tier = MatchTier.PROBABLE_MATCH, detected = "Noto Sans Bengali", conf = 86, isRaster = true
            ),
            makeRegion(
                id = "mix_hi", label = "Hindi Section",
                text = "हिन्दी: कृपया सत्यापन के लिए मूल रसीद एवं पहचान पत्र प्रस्तुत करें।",
                fontId = "noto_sans_devanagari", style = FontStyleVariant.REGULAR, sizePx = 35f,
                l = 0.08f, t = 0.39f, r = 0.92f, b = 0.52f, ink = ink, bg = paper,
                lineHeight = 1.42f, tier = MatchTier.PROBABLE_MATCH, detected = "Noto Sans Devanagari", conf = 85, isRaster = true
            ),
            makeRegion(
                id = "mix_en_body", label = "English Instructions",
                text = "English: Only selected lines are modified while keeping all other scripts, alignments, and baselines unchanged.",
                fontId = "plus_jakarta_sans", style = FontStyleVariant.REGULAR, sizePx = 32f,
                l = 0.08f, t = 0.57f, r = 0.92f, b = 0.69f, ink = cobalt, bg = paper,
                lineHeight = 1.38f, tier = MatchTier.PROBABLE_MATCH, detected = "Plus Jakarta Sans", conf = 88, isRaster = true
            ),
            makeRegion(
                id = "mix_code", label = "Tracking Code", text = "REF: MULTI-IND-2026-0912",
                fontId = "jetbrains_mono", style = FontStyleVariant.BOLD, sizePx = 34f,
                l = 0.08f, t = 0.77f, r = 0.92f, b = 0.84f, ink = Color.rgb(15, 118, 110), bg = paper,
                align = TextAlignmentMode.CENTER, tier = MatchTier.VERIFIED_ORIGINAL,
                detected = "JetBrainsMono-Bold", conf = 94, isRaster = false
            )
        )
        drawRegionsOntoCanvas(context, canvas, w.toFloat(), h.toFloat(), regions)

        val project = DocumentProject(
            id = "sample_mixed_lang",
            title = "Mixed-Language Form",
            subtitle = "English + বাংলা + हिन्दी independent fonts",
            categoryTag = "3 SCRIPTS",
            sourceType = DocumentSourceType.IMAGE_UPLOAD,
            width = w,
            height = h,
            regions = regions,
            testCaseIndex = 6
        )
        return project to bmp
    }

    private fun buildMultiFontBulletin(context: Context): Pair<DocumentProject, Bitmap> {
        val w = 1080
        val h = 1480
        val paper = Color.rgb(248, 246, 241)
        val ink = Color.rgb(20, 24, 31)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(paper)

        val linePaint = Paint().apply { color = Color.rgb(210, 205, 194); strokeWidth = 3f }
        canvas.drawLine(82f, 258f, w - 82f, 258f, linePaint)
        canvas.drawLine(82f, 1140f, w - 82f, 1140f, linePaint)

        val regions = listOf(
            makeRegion(
                id = "mf_display", label = "Masthead (Display Serif)", text = "The Typographic Dispatch",
                fontId = "playfair_display", style = FontStyleVariant.BOLD, sizePx = 62f,
                l = 0.08f, t = 0.08f, r = 0.92f, b = 0.15f, ink = ink, bg = paper,
                align = TextAlignmentMode.CENTER, tier = MatchTier.VERIFIED_ORIGINAL,
                detected = "PlayfairDisplay-Bold", conf = 96, isRaster = false
            ),
            makeRegion(
                id = "mf_mono", label = "Issue Reference (Mono)", text = "VOL. XIV  •  ISSUE 2026-12  •  ID: TD-4091",
                fontId = "ibm_plex_mono", style = FontStyleVariant.REGULAR, sizePx = 28f,
                l = 0.08f, t = 0.21f, r = 0.92f, b = 0.255f, ink = Color.rgb(194, 65, 12), bg = paper,
                align = TextAlignmentMode.CENTER, tier = MatchTier.VERIFIED_ORIGINAL,
                detected = "IBMPlexMono-Regular", conf = 95, isRaster = false
            ),
            makeRegion(
                id = "mf_sans", label = "Summary Block (Sans)",
                text = "Each paragraph on this bulletin uses an intentionally distinct typeface to verify independent per-region font detection.",
                fontId = "plus_jakarta_sans", style = FontStyleVariant.REGULAR, sizePx = 33f,
                l = 0.08f, t = 0.30f, r = 0.92f, b = 0.41f, ink = ink, bg = paper,
                lineHeight = 1.38f, tier = MatchTier.VERIFIED_ORIGINAL,
                detected = "PlusJakartaSans-Regular", conf = 94, isRaster = false
            ),
            makeRegion(
                id = "mf_serif", label = "Editorial Quote (Old-Style Serif)",
                text = "“Typography exists to honor content, never to overwrite its voice with a generic substitute.”",
                fontId = "eb_garamond", style = FontStyleVariant.ITALIC, sizePx = 38f,
                l = 0.10f, t = 0.47f, r = 0.90f, b = 0.60f, ink = Color.rgb(30, 64, 175), bg = paper,
                lineHeight = 1.38f, tier = MatchTier.VERIFIED_ORIGINAL,
                detected = "EBGaramond-Italic", conf = 95, isRaster = false
            ),
            makeRegion(
                id = "mf_bn", label = "Bengali Footnote",
                text = "বাংলা নোট: প্রতিটি সেকশনের ফন্ট আলাদাভাবে শনাক্ত ও সংরক্ষণ করা হয়।",
                fontId = "noto_serif_bengali", style = FontStyleVariant.REGULAR, sizePx = 33f,
                l = 0.08f, t = 0.67f, r = 0.92f, b = 0.755f, ink = Color.rgb(15, 118, 110), bg = paper,
                tier = MatchTier.VERIFIED_ORIGINAL, detected = "NotoSerifBengali-Regular", conf = 93, isRaster = false
            ),
            makeRegion(
                id = "mf_sign", label = "Signature Stamp", text = "Approved — Chief Editor",
                fontId = "lobster", style = FontStyleVariant.REGULAR, sizePx = 42f,
                l = 0.38f, t = 0.80f, r = 0.92f, b = 0.86f, ink = ink, bg = paper,
                align = TextAlignmentMode.RIGHT, tier = MatchTier.PROBABLE_MATCH,
                detected = "Lobster-Regular", conf = 88, isRaster = false
            )
        )
        drawRegionsOntoCanvas(context, canvas, w.toFloat(), h.toFloat(), regions)

        val project = DocumentProject(
            id = "sample_multi_font",
            title = "Multi-Font Bulletin",
            subtitle = "6 independent font sections verified",
            categoryTag = "5+ FONTS",
            sourceType = DocumentSourceType.PDF_EMBEDDED,
            width = w,
            height = h,
            embeddedPdfFonts = listOf(
                EmbeddedPdfFontInfo("AAAAAA+PlayfairDisplay-Bold", "CIDFontType2", true, true, "Identity-H", "playfair_display"),
                EmbeddedPdfFontInfo("BBBBBB+IBMPlexMono-Regular", "TrueType", true, true, "WinAnsiEncoding", "ibm_plex_mono"),
                EmbeddedPdfFontInfo("CCCCCC+PlusJakartaSans", "TrueType", true, true, "WinAnsiEncoding", "plus_jakarta_sans"),
                EmbeddedPdfFontInfo("DDDDDD+EBGaramond-Italic", "TrueType", true, true, "WinAnsiEncoding", "eb_garamond"),
                EmbeddedPdfFontInfo("EEEEEE+NotoSerifBengali", "CIDFontType2", true, true, "Identity-H", "noto_serif_bengali")
            ),
            regions = regions,
            testCaseIndex = 7
        )
        return project to bmp
    }

    private fun makeRegion(
        id: String,
        label: String,
        text: String,
        fontId: String,
        style: FontStyleVariant,
        sizePx: Float,
        l: Float,
        t: Float,
        r: Float,
        b: Float,
        ink: Int,
        bg: Int,
        align: TextAlignmentMode = TextAlignmentMode.LEFT,
        letterSpacing: Float = 0f,
        lineHeight: Float = 1.25f,
        tier: MatchTier,
        detected: String,
        conf: Int,
        isRaster: Boolean,
        grain: Boolean = false,
        rationale: String = ""
    ): TextRegion {
        val profile = LocalFontCatalog.bundledById(fontId)
        val script = LocalFontCatalog.detectScript(text)
        val strokePx = if (style.isBold) 3.1f else 2.0f
        val bnMetrics = LocalFontCatalog.analyzeBengaliMetrics(text, strokePx)
        val defaultRationale = when (tier) {
            MatchTier.VERIFIED_ORIGINAL -> "Identified from embedded PDF font dictionary and matched directly to local font file."
            MatchTier.PROBABLE_MATCH -> "Sample heuristic match based on script, stroke contrast, and baseline metrics. Connect the secure Smart Edit proxy for multimodal Gemini analysis."
            MatchTier.CLOSEST_SUBSTITUTE -> "Raster scan with no embedded font stream. Closest compatible substitute chosen — exact original font cannot be guaranteed."
        }
        val report = FontMatchReport(
            tier = tier,
            detectedFontName = detected,
            matchedLocalFontId = fontId,
            styleVariant = style,
            sizeEstimatePt = (sizePx * 0.72f),
            weightNumeric = if (style.isBold) 700 else 400,
            confidencePercent = conf,
            isRasterImage = isRaster,
            isAiPlaceholder = true,
            isMonospaceDetected = profile.isMonospace,
            estimatedStrokePx = strokePx,
            charSpacingEm = letterSpacing,
            lineHeightMult = lineHeight,
            sampledInkHex = String.format("#%06X", 0xFFFFFF and ink),
            sampledBgHex = String.format("#%06X", 0xFFFFFF and bg),
            rationale = rationale.ifBlank { defaultRationale },
            alternatives = LocalFontCatalog.recommendedAlternatives(fontId, script, profile.isMonospace, emptyList()),
            bengaliMetrics = bnMetrics
        )
        return TextRegion(
            id = id,
            sectionLabel = label,
            originalText = text,
            currentText = text,
            scriptType = script,
            normLeft = l,
            normTop = t,
            normRight = r,
            normBottom = b,
            matchReport = report,
            selectedFontId = fontId,
            editedStyle = style,
            editedSizePx = sizePx,
            editedLetterSpacingEm = letterSpacing,
            editedLineHeight = lineHeight,
            editedInkColorInt = ink,
            editedBgColorInt = bg,
            editedAlignment = align,
            applyPaperGrain = grain
        )
    }

    private fun drawRegionsOntoCanvas(
        context: Context,
        canvas: Canvas,
        docW: Float,
        docH: Float,
        regions: List<TextRegion>
    ) {
        regions.forEach { region ->
            val left = region.normLeft * docW
            val top = region.normTop * docH
            val right = region.normRight * docW
            val bottom = region.normBottom * docH
            val boxW = (right - left).toInt().coerceAtLeast(16)
            val boxH = bottom - top

            val profile = LocalFontCatalog.bundledById(region.selectedFontId)
            val tf = LocalFontCatalog.getAndroidTypeface(context, profile, region.editedStyle)
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
                typeface = tf
                color = region.editedInkColorInt
                textSize = region.editedSizePx
                letterSpacing = region.editedLetterSpacingEm
                isFakeBoldText = region.editedStyle.isBold && !tf.isBold
                if (region.editedStyle.isItalic && !tf.isItalic) {
                    textSkewX = -0.2f
                }
            }
            val align = when (region.editedAlignment) {
                TextAlignmentMode.LEFT -> Layout.Alignment.ALIGN_NORMAL
                TextAlignmentMode.CENTER -> Layout.Alignment.ALIGN_CENTER
                TextAlignmentMode.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
            }
            val layout = StaticLayout.Builder
                .obtain(region.originalText, 0, region.originalText.length, paint, boxW)
                .setAlignment(align)
                .setLineSpacing(0f, region.editedLineHeight)
                .setIncludePad(false)
                .build()
            canvas.save()
            canvas.clipRect(RectF(left - 2f, top - 2f, right + 2f, bottom + 2f))
            canvas.translate(left, top + (boxH - layout.height) / 2f)
            layout.draw(canvas)
            canvas.restore()
        }
    }

    private fun addSubtlePaperNoise(
        canvas: Canvas,
        w: Int,
        h: Int,
        baseColor: Int,
        seed: Int,
        count: Int
    ) {
        val rng = Random(seed)
        val r = Color.red(baseColor)
        val g = Color.green(baseColor)
        val b = Color.blue(baseColor)
        val paint = Paint()
        repeat(count) {
            val d = rng.nextInt(-18, 14)
            paint.color = Color.argb(
                rng.nextInt(14, 38),
                (r + d).coerceIn(0, 255),
                (g + d).coerceIn(0, 255),
                (b + d).coerceIn(0, 255)
            )
            val x = rng.nextFloat() * w
            val y = rng.nextFloat() * h
            canvas.drawRect(x, y, x + 2.5f, y + 2.5f, paint)
        }
    }
}
