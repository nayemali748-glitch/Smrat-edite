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
import java.net.URI
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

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
 * In-memory runtime session configuration for the secure Smart Edit server-side proxy.
 *
 * SECURITY:
 * - No API keys or bearer tokens are ever packaged in the APK or written to disk.
 * - The bearer token lives strictly in process memory and can be cleared at any time.
 */
object ProxySessionConfig {
    private val runtimeProxyUrl = AtomicReference("")
    private val runtimeBearerToken = AtomicReference("")

    fun configure(proxyUrl: String, bearerToken: String) {
        runtimeProxyUrl.set(proxyUrl.trim().trimEnd('/'))
        runtimeBearerToken.set(bearerToken.trim())
    }

    fun clear() {
        runtimeProxyUrl.set("")
        runtimeBearerToken.set("")
    }

    fun effectiveProxyUrl(): String {
        val override = runtimeProxyUrl.get()
        if (override.isNotBlank()) return override
        return BuildConfig.SMART_EDIT_PROXY_URL.trim().trimEnd('/')
    }

    fun effectiveBearerToken(): String = runtimeBearerToken.get()
}

/**
 * Layer 2: Multimodal font classification client backed strictly by the Smart Edit server-side proxy.
 *
 * SECURITY:
 * - Contains ZERO Gemini API keys, headers, or direct Google AI endpoints.
 * - Enforces HTTPS transport in release builds (loopback HTTP allowed only in debug builds).
 * - Redacts tokens/key-like substrings from all surfaced error messages.
 * - Never fabricates font names or confidence scores when the proxy is unreachable or unauthenticated.
 */
object GeminiMultimodalFontAnalyzer {
    private const val ANALYSIS_PATH = "/v1/font-analysis"
    private val LOOPBACK_HOSTS = setOf("127.0.0.1", "localhost", "10.0.2.2")
    private val KEY_PATTERN = Regex("AIza[0-9A-Za-z\\-_]{20,}")
    private val BEARER_PATTERN = Regex("Bearer\\s+[A-Za-z0-9\\-._~+/]+=*", RegexOption.IGNORE_CASE)

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    fun isProxyConfigured(
        proxyUrl: String = ProxySessionConfig.effectiveProxyUrl(),
        bearerToken: String = ProxySessionConfig.effectiveBearerToken(),
        allowDebugLoopback: Boolean = BuildConfig.DEBUG
    ): Boolean {
        return validateProxyBaseUrl(proxyUrl, allowDebugLoopback) != null && bearerToken.trim().isNotEmpty()
    }

    internal fun validateProxyBaseUrl(rawUrl: String, allowDebugLoopback: Boolean): String? {
        val trimmed = rawUrl.trim().trimEnd('/')
        if (trimmed.isEmpty()) return null
        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            return null
        }
        val scheme = uri.scheme?.lowercase() ?: return null
        val host = uri.host?.lowercase() ?: return null
        if (uri.userInfo != null) return null

        val schemeAllowed = scheme == "https" ||
            (allowDebugLoopback && scheme == "http" && host in LOOPBACK_HOSTS)
        return if (schemeAllowed) trimmed else null
    }

    internal fun redactSensitive(message: String?, bearerToken: String = ""): String {
        var out = message.orEmpty()
        if (bearerToken.length >= 6) {
            out = out.replace(bearerToken, "[REDACTED]")
        }
        out = out.replace(KEY_PATTERN, "[REDACTED]")
        out = out.replace(BEARER_PATTERN, "Bearer [REDACTED]")
        return out.take(220)
    }

    suspend fun analyzeRegionCrop(
        cropBitmap: Bitmap,
        region: TextRegion,
        embeddedPdfFonts: List<EmbeddedPdfFontInfo>,
        availableFonts: List<FontProfile>,
        proxyUrl: String = ProxySessionConfig.effectiveProxyUrl(),
        bearerToken: String = ProxySessionConfig.effectiveBearerToken(),
        allowDebugLoopback: Boolean = BuildConfig.DEBUG
    ): GeminiFontResult = withContext(Dispatchers.IO) {
        val safeBaseUrl = validateProxyBaseUrl(proxyUrl, allowDebugLoopback)
        if (safeBaseUrl == null) {
            val message = if (proxyUrl.isBlank()) {
                "AI service unavailable: secure server proxy URL is not configured."
            } else {
                "AI service unavailable: proxy URL must use HTTPS."
            }
            return@withContext GeminiFontResult.Unavailable(message)
        }

        val token = bearerToken.trim()
        if (token.isEmpty()) {
            return@withContext GeminiFontResult.Unavailable(
                "AI service unavailable: sign in or enter a short-lived proxy session token."
            )
        }

        try {
            val base64Jpeg = encodeBitmapAsJpegBase64(cropBitmap)
            val embeddedArray = JSONArray().apply {
                embeddedPdfFonts.take(24).forEach { f ->
                    put(
                        JSONObject().apply {
                            put("baseFontName", f.baseFontName.take(80))
                            put("isEmbeddedStream", f.isEmbeddedStream)
                        }
                    )
                }
            }
            val fontsArray = JSONArray().apply {
                availableFonts.take(60).forEach { f ->
                    put(
                        JSONObject().apply {
                            put("id", f.id)
                            put("displayName", f.displayName)
                            put("category", f.category.label)
                            put("isMonospace", f.isMonospace)
                            put("isCustom", f.isCustom)
                            put("supportedScripts", JSONArray(f.supportedScripts.map { it.name }))
                        }
                    )
                }
            }

            val payload = JSONObject().apply {
                put("mimeType", "image/jpeg")
                put("imageBase64", base64Jpeg)
                put("regionLabel", region.sectionLabel.take(80))
                put("textHint", region.currentText.ifBlank { region.originalText }.take(240))
                put("sampledInkHex", region.matchReport.sampledInkHex)
                put("sampledBgHex", region.matchReport.sampledBgHex)
                put("estimatedStrokePx", region.matchReport.estimatedStrokePx.toDouble())
                put("currentFontId", region.selectedFontId)
                put("currentStyle", region.editedStyle.name)
                put("currentScript", region.scriptType.name)
                put("currentSizePt", region.matchReport.sizeEstimatePt.toDouble())
                put("currentCharSpacingEm", region.matchReport.charSpacingEm.toDouble())
                put("currentLineHeightMult", region.matchReport.lineHeightMult.toDouble())
                put("currentIsMonospace", region.matchReport.isMonospaceDetected)
                put("embeddedPdfFonts", embeddedArray)
                put("availableFonts", fontsArray)
            }

            val request = Request.Builder()
                .url("$safeBaseUrl$ANALYSIS_PATH")
                .addHeader("Authorization", "Bearer $token")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val serverErr = try {
                        JSONObject(body).optString("error").orEmpty()
                    } catch (_: Exception) {
                        ""
                    }
                    val safeReason = redactSensitive(
                        when {
                            response.code == 401 -> "Authentication required — session token rejected."
                            response.code == 429 -> serverErr.ifBlank { "Rate limit reached — please wait and retry." }
                            serverErr.isNotBlank() -> serverErr
                            else -> "HTTP ${response.code}"
                        },
                        token
                    )
                    return@withContext GeminiFontResult.Unavailable("AI service unavailable: $safeReason")
                }

                val root = JSONObject(body)
                val parsed = root.optJSONObject("analysis")
                    ?: return@withContext GeminiFontResult.Unavailable(
                        "AI service unavailable: proxy returned an unexpected response."
                    )

                val fontIds = availableFonts.map { it.id }.toSet()
                val rawMatchedId = parsed.optString("matchedLocalFontId")
                val safeMatchedId = if (rawMatchedId in fontIds) rawMatchedId else region.selectedFontId

                // Client-side defense in depth: never allow VERIFIED_ORIGINAL without embedded PDF stream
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

                val maxConfidence = when (safeTier) {
                    MatchTier.VERIFIED_ORIGINAL -> 99
                    MatchTier.PROBABLE_MATCH -> 92
                    MatchTier.CLOSEST_SUBSTITUTE -> 74
                }

                GeminiFontResult.Success(
                    detectedFontName = parsed.optString("detectedFontName").ifBlank { "Visual Font Estimate" },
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
                        "Classified from cropped region pixels via secure server-side Gemini proxy."
                    },
                    scriptDetected = safeScript,
                    bengaliNotes = parsed.optString("bengaliNotes").takeIf { it.isNotBlank() && it != "null" },
                    alternatives = altList
                )
            }
        } catch (e: Exception) {
            val safeError = redactSensitive(e.localizedMessage ?: "Network or parsing error", token)
            GeminiFontResult.Unavailable("AI service unavailable: $safeError")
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
