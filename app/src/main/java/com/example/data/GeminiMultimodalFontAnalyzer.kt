package com.example.data

import android.graphics.Bitmap
import android.util.Base64
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

sealed interface GeminiFontResult {
    data class Success(
        val detectedFontName: String,
        val matchedLocalFontId: String,
        val tier: MatchTier,
        val styleVariant: FontStyleVariant,
        val sizeEstimatePt: Float,
        val weightNumeric: Int,
        val confidencePercent: Int,
        val isMonospace: Boolean,
        val estimatedStrokePx: Float,
        val charSpacingEm: Float,
        val lineHeightMult: Float,
        val rationale: String,
        val scriptDetected: ScriptType,
        val bengaliNotes: String?,
        val alternatives: List<FontAlternative>
    ) : GeminiFontResult

    data class Unavailable(val reason: String) : GeminiFontResult
}

/**
 * Layer 2: Real Gemini Multimodal REST analyzer for cropped document regions.
 *
 * Reads `BuildConfig.GEMINI_API_KEY` injected via the Secrets Gradle Plugin (`.env` / AI Studio Secrets).
 * Never hardcodes credentials and never fabricates font names or confidence scores when unavailable.
 */
object GeminiMultimodalFontAnalyzer {
    private const val MODEL_ID = "gemini-2.5-flash"
    private const val ENDPOINT =
        "https://generativelanguage.googleapis.com/v1beta/models/$MODEL_ID:generateContent"
    private const val PLACEHOLDER_KEY = "MY_GEMINI_API_KEY"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    fun isApiKeyConfigured(key: String = BuildConfig.GEMINI_API_KEY): Boolean {
        val trimmed = key.trim()
        return trimmed.isNotBlank() && trimmed != PLACEHOLDER_KEY && !trimmed.startsWith("YOUR_")
    }

    suspend fun analyzeRegionCrop(
        cropBitmap: Bitmap,
        region: TextRegion,
        embeddedPdfFonts: List<EmbeddedPdfFontInfo>,
        availableFonts: List<FontProfile>,
        apiKey: String = BuildConfig.GEMINI_API_KEY
    ): GeminiFontResult = withContext(Dispatchers.IO) {
        if (!isApiKeyConfigured(apiKey)) {
            return@withContext GeminiFontResult.Unavailable(
                "AI service unavailable: GEMINI_API_KEY is not configured in AI Studio Secrets."
            )
        }

        try {
            val base64Jpeg = encodeBitmapAsJpegBase64(cropBitmap)
            val fontListSummary = availableFonts.joinToString("\n") { f ->
                "- id=\"${f.id}\" name=\"${f.displayName}\" category=${f.category.label} mono=${f.isMonospace} scripts=${f.supportedScripts.joinToString(",")}"
            }
            val embeddedSummary = if (embeddedPdfFonts.isNotEmpty()) {
                embeddedPdfFonts.joinToString(", ") { "${it.baseFontName} (embedded=${it.isEmbeddedStream})" }
            } else {
                "None (raster image / scan)"
            }

            val promptText = """
                You are a precision typography forensics expert analyzing ONE cropped text region from a document.
                Inspect the ACTUAL visible letterforms, strokes, serifs, x-height, spacing, baseline, alignment, and script.

                Local Layer 1 measurements (for reference):
                - Region label: ${region.sectionLabel}
                - Sampled text hint: "${region.currentText.ifBlank { region.originalText }.take(180)}"
                - Sampled ink hex: ${region.matchReport.sampledInkHex}
                - Sampled background hex: ${region.matchReport.sampledBgHex}
                - Estimated stroke thickness px: ${"%.2f".format(region.matchReport.estimatedStrokePx)}
                - Embedded PDF font dictionaries found in file: $embeddedSummary

                Special script checks:
                - For Bengali (বাংলা): inspect top মাত্রা/headline continuity, কার vowel signs, ফলা subscripts, যুক্তাক্ষর conjunct shapes, Bengali numerals (০-৯), and serif vs sans terminals.
                - For Hindi (हिन्दी): inspect Devanagari shirorekha headline, matras, and numeral style.
                - For English receipts/tabular text: check whether character advance widths are strictly monospaced.

                Strict honesty rules:
                - NEVER return tier "VERIFIED_ORIGINAL" from a raster image alone. Use "VERIFIED_ORIGINAL" ONLY if an embedded PDF font dictionary above explicitly verifies it.
                - Use "PROBABLE_MATCH" only when letterform evidence clearly supports a likely font family.
                - Use "CLOSEST_SUBSTITUTE" when only visual similarity is possible or image quality is low.
                - Do not invent fictional font names. If uncertain, state the visual classification honestly (e.g., "Uncommon Bengali Serif — Visual Estimate").
                - Confidence (0-100) must reflect actual visual certainty.

                Choose matchedLocalFontId and alternatives ONLY from this exact installed/custom font catalog:
                $fontListSummary
            """.trimIndent()

            val responseSchema = JSONObject().apply {
                put("type", "OBJECT")
                put("properties", JSONObject().apply {
                    put("detectedFontName", JSONObject().put("type", "STRING"))
                    put("matchedLocalFontId", JSONObject().put("type", "STRING"))
                    put("tier", JSONObject().put("type", "STRING").put("enum", JSONArray().apply {
                        put("VERIFIED_ORIGINAL")
                        put("PROBABLE_MATCH")
                        put("CLOSEST_SUBSTITUTE")
                    }))
                    put("style", JSONObject().put("type", "STRING").put("enum", JSONArray().apply {
                        put("REGULAR")
                        put("BOLD")
                        put("ITALIC")
                        put("BOLD_ITALIC")
                    }))
                    put("script", JSONObject().put("type", "STRING").put("enum", JSONArray().apply {
                        put("LATIN")
                        put("BENGALI")
                        put("DEVANAGARI")
                        put("MIXED")
                        put("NUMERIC")
                    }))
                    put("sizeEstimatePt", JSONObject().put("type", "NUMBER"))
                    put("weightNumeric", JSONObject().put("type", "INTEGER"))
                    put("confidencePercent", JSONObject().put("type", "INTEGER"))
                    put("isMonospace", JSONObject().put("type", "BOOLEAN"))
                    put("estimatedStrokePx", JSONObject().put("type", "NUMBER"))
                    put("charSpacingEm", JSONObject().put("type", "NUMBER"))
                    put("lineHeightMult", JSONObject().put("type", "NUMBER"))
                    put("rationale", JSONObject().put("type", "STRING"))
                    put("bengaliNotes", JSONObject().put("type", "STRING"))
                    put("alternatives", JSONObject().put("type", "ARRAY").put("items", JSONObject().apply {
                        put("type", "OBJECT")
                        put("properties", JSONObject().apply {
                            put("fontId", JSONObject().put("type", "STRING"))
                            put("similarityPercent", JSONObject().put("type", "INTEGER"))
                            put("reason", JSONObject().put("type", "STRING"))
                        })
                        put("required", JSONArray().apply {
                            put("fontId"); put("similarityPercent"); put("reason")
                        })
                    }))
                })
                put("required", JSONArray().apply {
                    put("detectedFontName")
                    put("matchedLocalFontId")
                    put("tier")
                    put("style")
                    put("script")
                    put("sizeEstimatePt")
                    put("weightNumeric")
                    put("confidencePercent")
                    put("isMonospace")
                    put("rationale")
                    put("alternatives")
                })
            }

            val payload = JSONObject().apply {
                put("contents", JSONArray().put(
                    JSONObject().put("parts", JSONArray().apply {
                        put(JSONObject().put("text", promptText))
                        put(JSONObject().put("inline_data", JSONObject().apply {
                            put("mime_type", "image/jpeg")
                            put("data", base64Jpeg)
                        }))
                    })
                ))
                put("generationConfig", JSONObject().apply {
                    put("temperature", 0.1)
                    put("responseMimeType", "application/json")
                    put("responseSchema", responseSchema)
                })
            }

            val request = Request.Builder()
                .url(ENDPOINT)
                .addHeader("x-goog-api-key", apiKey.trim())
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errDetail = try {
                        JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
                    } catch (_: Exception) { "" }
                    val cleanReason = errDetail.ifBlank { "HTTP ${response.code}" }
                    return@withContext GeminiFontResult.Unavailable(
                        "AI service unavailable ($cleanReason)."
                    )
                }

                val root = JSONObject(body)
                val text = root.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?.optJSONObject(0)
                    ?.optString("text")
                    .orEmpty()

                if (text.isBlank()) {
                    return@withContext GeminiFontResult.Unavailable(
                        "AI service unavailable: Gemini returned an empty response."
                    )
                }

                val parsed = JSONObject(text)
                val fontIds = availableFonts.map { it.id }.toSet()
                val rawMatchedId = parsed.optString("matchedLocalFontId")
                val safeMatchedId = if (rawMatchedId in fontIds) rawMatchedId else region.selectedFontId

                // Enforce strict honesty rule: never allow VERIFIED_ORIGINAL on raster images without embedded PDF font
                val rawTier = parsed.optString("tier")
                val hasPdfVerification = embeddedPdfFonts.any { it.isEmbeddedStream }
                val safeTier = when {
                    rawTier == "VERIFIED_ORIGINAL" && hasPdfVerification -> MatchTier.VERIFIED_ORIGINAL
                    rawTier == "PROBABLE_MATCH" -> MatchTier.PROBABLE_MATCH
                    else -> MatchTier.CLOSEST_SUBSTITUTE
                }

                val safeStyle = FontStyleVariant.entries.firstOrNull {
                    it.name == parsed.optString("style")
                } ?: region.editedStyle

                val safeScript = ScriptType.entries.firstOrNull {
                    it.name == parsed.optString("script")
                } ?: region.scriptType

                val altList = buildList {
                    val arr = parsed.optJSONArray("alternatives")
                    if (arr != null) {
                        for (i in 0 until arr.length().coerceAtMost(5)) {
                            val item = arr.optJSONObject(i) ?: continue
                            val id = item.optString("fontId")
                            if (id !in fontIds) continue
                            val prof = availableFonts.first { it.id == id }
                            add(
                                FontAlternative(
                                    fontId = id,
                                    displayName = if (prof.isCustom) "${prof.displayName} (Custom)" else prof.displayName,
                                    similarityPercent = item.optInt("similarityPercent", 65).coerceIn(1, 99),
                                    reason = item.optString("reason").ifBlank { "Visual typography match." }
                                )
                            )
                        }
                    }
                }

                val maxConfidence = if (safeTier == MatchTier.VERIFIED_ORIGINAL) 99 else if (safeTier == MatchTier.PROBABLE_MATCH) 92 else 74

                GeminiFontResult.Success(
                    detectedFontName = parsed.optString("detectedFontName")
                        .ifBlank { "Visual Font Estimate" },
                    matchedLocalFontId = safeMatchedId,
                    tier = safeTier,
                    styleVariant = safeStyle,
                    sizeEstimatePt = parsed.optDouble("sizeEstimatePt", region.matchReport.sizeEstimatePt.toDouble())
                        .toFloat().coerceIn(6f, 96f),
                    weightNumeric = parsed.optInt("weightNumeric", if (safeStyle.isBold) 700 else 400)
                        .coerceIn(100, 900),
                    confidencePercent = parsed.optInt("confidencePercent", 60).coerceIn(1, maxConfidence),
                    isMonospace = parsed.optBoolean("isMonospace", region.matchReport.isMonospaceDetected),
                    estimatedStrokePx = parsed.optDouble("estimatedStrokePx", region.matchReport.estimatedStrokePx.toDouble())
                        .toFloat().coerceIn(0.8f, 8f),
                    charSpacingEm = parsed.optDouble("charSpacingEm", region.matchReport.charSpacingEm.toDouble())
                        .toFloat().coerceIn(-0.08f, 0.35f),
                    lineHeightMult = parsed.optDouble("lineHeightMult", region.matchReport.lineHeightMult.toDouble())
                        .toFloat().coerceIn(0.9f, 2.2f),
                    rationale = parsed.optString("rationale").ifBlank {
                        "Classified from cropped region pixels by Gemini multimodal analysis."
                    },
                    scriptDetected = safeScript,
                    bengaliNotes = parsed.optString("bengaliNotes").takeIf { it.isNotBlank() },
                    alternatives = altList
                )
            }
        } catch (e: Exception) {
            GeminiFontResult.Unavailable(
                "AI service unavailable: ${e.localizedMessage ?: "Network or parsing error"}."
            )
        }
    }

    private fun encodeBitmapAsJpegBase64(bitmap: Bitmap): String {
        val maxSide = 960
        val scaled = if (bitmap.width > maxSide || bitmap.height > maxSide) {
            val ratio = minOf(maxSide.toFloat() / bitmap.width, maxSide.toFloat() / bitmap.height)
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * ratio).toInt().coerceAtLeast(16),
                (bitmap.height * ratio).toInt().coerceAtLeast(16),
                true
            )
        } else bitmap

        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
        if (scaled !== bitmap) scaled.recycle()
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }
}
