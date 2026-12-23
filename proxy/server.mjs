import http from "node:http";
import crypto from "node:crypto";
import { pathToFileURL } from "node:url";

const GEMINI_MODEL_ID = "gemini-2.5-flash";
const GEMINI_ENDPOINT = `https://generativelanguage.googleapis.com/v1beta/models/${GEMINI_MODEL_ID}:generateContent`;

const MAX_BODY_BYTES = 2_500_000; // 2.5 MB JSON envelope
const MAX_IMAGE_BYTES = 1_500_000; // 1.5 MB decoded image
const MAX_OUTPUT_TOKENS = 1024;
const UPSTREAM_TIMEOUT_MS = 30_000;

const VALID_TIERS = new Set(["VERIFIED_ORIGINAL", "PROBABLE_MATCH", "CLOSEST_SUBSTITUTE"]);
const VALID_STYLES = new Set(["REGULAR", "BOLD", "ITALIC", "BOLD_ITALIC"]);
const VALID_SCRIPTS = new Set(["LATIN", "BENGALI", "DEVANAGARI", "MIXED", "NUMERIC"]);
const VALID_MIME_TYPES = new Set(["image/jpeg", "image/png"]);

const DEFAULT_CONFIG = {
  geminiApiKey: "",
  proxyAccessTokens: [],
  proxyClientSecret: "",
  sessionSigningSecret: "",
  sessionTtlSeconds: 3600,
  rateLimitPerMinute: 10,
  rateLimitPerDay: 100,
  dailyGlobalQuota: 1000,
  maxConcurrentRequests: 8,
  port: 8080,
  host: "0.0.0.0",
  allowedOrigins: [],
  trustProxy: false,
  fetchImpl: globalThis.fetch,
  nowMs: () => Date.now(),
  logger: (entry) => console.log(JSON.stringify(entry)),
};

export function loadConfigFromEnv(env = process.env) {
  const parseList = (v) =>
    String(v || "")
      .split(",")
      .map((s) => s.trim())
      .filter(Boolean);

  const parsePositiveInt = (v, fallback) => {
    const n = Number.parseInt(String(v ?? ""), 10);
    return Number.isFinite(n) && n > 0 ? n : fallback;
  };

  return {
    geminiApiKey: String(env.GEMINI_API_KEY || "").trim(),
    proxyAccessTokens: parseList(env.PROXY_ACCESS_TOKENS),
    proxyClientSecret: String(env.PROXY_CLIENT_SECRET || "").trim(),
    sessionSigningSecret: String(env.SESSION_SIGNING_SECRET || "").trim(),
    sessionTtlSeconds: Math.min(86400, parsePositiveInt(env.SESSION_TTL_SECONDS, 3600)),
    rateLimitPerMinute: parsePositiveInt(env.RATE_LIMIT_PER_MINUTE, 10),
    rateLimitPerDay: parsePositiveInt(env.RATE_LIMIT_PER_DAY, 100),
    dailyGlobalQuota: parsePositiveInt(env.DAILY_GLOBAL_QUOTA, 1000),
    maxConcurrentRequests: parsePositiveInt(env.MAX_CONCURRENT_REQUESTS, 8),
    port: parsePositiveInt(env.PORT, 8080),
    host: String(env.HOST || "0.0.0.0").trim(),
    allowedOrigins: parseList(env.ALLOWED_ORIGINS),
    trustProxy: String(env.TRUST_PROXY || "").toLowerCase() === "true",
    fetchImpl: globalThis.fetch,
    nowMs: () => Date.now(),
    logger: (entry) => console.log(JSON.stringify(entry)),
  };
}

function sha256(value) {
  return crypto.createHash("sha256").update(String(value), "utf8").digest();
}

function safeEqualString(a, b) {
  if (typeof a !== "string" || typeof b !== "string" || a.length === 0 || b.length === 0) {
    return false;
  }
  return crypto.timingSafeEqual(sha256(a), sha256(b));
}

function base64UrlEncode(buf) {
  return Buffer.from(buf).toString("base64url");
}

function base64UrlDecode(str) {
  return Buffer.from(str, "base64url");
}

export function createSecretRedactor(secrets = []) {
  const literals = secrets.filter((s) => typeof s === "string" && s.length >= 6);
  return function redact(input) {
    let out = String(input ?? "");
    for (const secret of literals) {
      out = out.split(secret).join("[REDACTED]");
    }
    // Scrub Google API key patterns and bearer tokens if they ever appear in error strings
    out = out.replace(/AIza[0-9A-Za-z\-_]{20,}/g, "[REDACTED_KEY]");
    out = out.replace(/Bearer\s+[A-Za-z0-9\-._~+/]+=*/gi, "Bearer [REDACTED]");
    return out;
  };
}

function isPlaceholderKey(key) {
  const trimmed = String(key || "").trim();
  return !trimmed || trimmed === "MY_GEMINI_API_KEY" || trimmed.startsWith("YOUR_");
}

function hasValidImageMagicBytes(buf, mimeType) {
  if (mimeType === "image/jpeg") {
    return buf.length >= 3 && buf[0] === 0xff && buf[1] === 0xd8 && buf[2] === 0xff;
  }
  if (mimeType === "image/png") {
    return (
      buf.length >= 8 &&
      buf[0] === 0x89 &&
      buf[1] === 0x50 &&
      buf[2] === 0x4e &&
      buf[3] === 0x47 &&
      buf[4] === 0x0d &&
      buf[5] === 0x0a &&
      buf[6] === 0x1a &&
      buf[7] === 0x0a
    );
  }
  return false;
}

function clampString(value, maxLen, fallback = "") {
  if (typeof value !== "string") return fallback;
  return value.replace(/[\u0000-\u0008\u000B\u000C\u000E-\u001F\u007F]/g, " ").trim().slice(0, maxLen);
}

function clampNumber(value, min, max, fallback) {
  const n = Number(value);
  if (!Number.isFinite(n)) return fallback;
  return Math.min(max, Math.max(min, n));
}

function utcDayKey(nowMs) {
  return new Date(nowMs).toISOString().slice(0, 10);
}

function getClientIp(req, trustProxy) {
  if (trustProxy) {
    const xff = req.headers["x-forwarded-for"];
    if (typeof xff === "string" && xff.trim()) {
      return xff.split(",")[0].trim().slice(0, 64);
    }
  }
  return String(req.socket?.remoteAddress || "unknown").slice(0, 64);
}

function setSecurityHeaders(res, origin, allowedOrigins) {
  res.setHeader("Cache-Control", "no-store");
  res.setHeader("X-Content-Type-Options", "nosniff");
  res.setHeader("Referrer-Policy", "no-referrer");
  res.setHeader("X-Frame-Options", "DENY");
  res.setHeader("Content-Security-Policy", "default-src 'none'");
  if (origin && allowedOrigins.length > 0 && allowedOrigins.includes(origin)) {
    res.setHeader("Access-Control-Allow-Origin", origin);
    res.setHeader("Vary", "Origin");
    res.setHeader("Access-Control-Allow-Headers", "Authorization, Content-Type, X-Proxy-Client-Secret");
    res.setHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
  }
}

function sendJson(res, statusCode, body, extraHeaders = {}) {
  const payload = JSON.stringify(body);
  res.writeHead(statusCode, {
    "Content-Type": "application/json; charset=utf-8",
    "Content-Length": Buffer.byteLength(payload),
    ...extraHeaders,
  });
  res.end(payload);
}

async function readJsonBody(req, maxBytes) {
  // Support serverless runtimes (e.g., Vercel) that pre-parse req.body before invoking the handler.
  if (req.body !== undefined && req.body !== null) {
    if (Buffer.isBuffer(req.body)) {
      if (req.body.length > maxBytes) {
        throw Object.assign(new Error("Payload too large."), { statusCode: 413 });
      }
      try {
        const parsed = JSON.parse(req.body.toString("utf8"));
        if (!parsed || typeof parsed !== "object" || Array.isArray(parsed)) {
          throw Object.assign(new Error("JSON body must be an object."), { statusCode: 400 });
        }
        return parsed;
      } catch (err) {
        throw err?.statusCode ? err : Object.assign(new Error("Invalid JSON body."), { statusCode: 400 });
      }
    }
    if (typeof req.body === "string") {
      if (Buffer.byteLength(req.body, "utf8") > maxBytes) {
        throw Object.assign(new Error("Payload too large."), { statusCode: 413 });
      }
      try {
        const parsed = JSON.parse(req.body);
        if (!parsed || typeof parsed !== "object" || Array.isArray(parsed)) {
          throw Object.assign(new Error("JSON body must be an object."), { statusCode: 400 });
        }
        return parsed;
      } catch (err) {
        throw err?.statusCode ? err : Object.assign(new Error("Invalid JSON body."), { statusCode: 400 });
      }
    }
    if (typeof req.body === "object" && !Array.isArray(req.body)) {
      const approxBytes = Buffer.byteLength(JSON.stringify(req.body), "utf8");
      if (approxBytes > maxBytes) {
        throw Object.assign(new Error("Payload too large."), { statusCode: 413 });
      }
      return req.body;
    }
    throw Object.assign(new Error("JSON body must be an object."), { statusCode: 400 });
  }

  return new Promise((resolve, reject) => {
    const chunks = [];
    let total = 0;
    let failed = false;

    req.on("data", (chunk) => {
      if (failed) return;
      total += chunk.length;
      if (total > maxBytes) {
        failed = true;
        reject(Object.assign(new Error("Payload too large."), { statusCode: 413 }));
        req.destroy();
        return;
      }
      chunks.push(chunk);
    });

    req.on("end", () => {
      if (failed) return;
      try {
        const raw = Buffer.concat(chunks).toString("utf8");
        if (!raw.trim()) {
          reject(Object.assign(new Error("Request body must be valid JSON."), { statusCode: 400 }));
          return;
        }
        const parsed = JSON.parse(raw);
        if (!parsed || typeof parsed !== "object" || Array.isArray(parsed)) {
          reject(Object.assign(new Error("JSON body must be an object."), { statusCode: 400 }));
          return;
        }
        resolve(parsed);
      } catch {
        reject(Object.assign(new Error("Invalid JSON body."), { statusCode: 400 }));
      }
    });

    req.on("error", () => {
      if (!failed) {
        failed = true;
        reject(Object.assign(new Error("Request stream error."), { statusCode: 400 }));
      }
    });
  });
}

function validateFontAnalysisPayload(body) {
  const mimeType = clampString(body.mimeType, 32, "image/jpeg").toLowerCase();
  if (!VALID_MIME_TYPES.has(mimeType)) {
    return { error: "mimeType must be image/jpeg or image/png." };
  }

  const imageBase64 = typeof body.imageBase64 === "string" ? body.imageBase64.trim() : "";
  if (!imageBase64 || imageBase64.length > Math.ceil((MAX_IMAGE_BYTES * 4) / 3) + 16) {
    return { error: "imageBase64 is missing or exceeds maximum allowed size." };
  }
  if (!/^[A-Za-z0-9+/=]+$/.test(imageBase64)) {
    return { error: "imageBase64 contains invalid base64 characters." };
  }

  const imageBytes = Buffer.from(imageBase64, "base64");
  if (imageBytes.length === 0 || imageBytes.length > MAX_IMAGE_BYTES) {
    return { error: "Decoded image exceeds maximum allowed size (1.5 MB)." };
  }
  if (!hasValidImageMagicBytes(imageBytes, mimeType)) {
    return { error: "Image bytes do not match declared mimeType." };
  }

  const regionLabel = clampString(body.regionLabel, 80, "Text Region");
  const textHint = clampString(body.textHint, 240, "");
  const sampledInkHex = clampString(body.sampledInkHex, 16, "#14181F");
  const sampledBgHex = clampString(body.sampledBgHex, 16, "#FFFFFF");
  const estimatedStrokePx = clampNumber(body.estimatedStrokePx, 0.5, 12.0, 2.0);
  const currentFontId = clampString(body.currentFontId, 64, "plus_jakarta_sans");
  const currentStyle = VALID_STYLES.has(body.currentStyle) ? body.currentStyle : "REGULAR";
  const currentScript = VALID_SCRIPTS.has(body.currentScript) ? body.currentScript : "LATIN";
  const currentSizePt = clampNumber(body.currentSizePt, 6, 96, 14);
  const currentCharSpacingEm = clampNumber(body.currentCharSpacingEm, -0.08, 0.35, 0);
  const currentLineHeightMult = clampNumber(body.currentLineHeightMult, 0.9, 2.2, 1.25);
  const currentIsMonospace = Boolean(body.currentIsMonospace);

  const rawEmbedded = Array.isArray(body.embeddedPdfFonts) ? body.embeddedPdfFonts : [];
  const embeddedPdfFonts = rawEmbedded.slice(0, 24).map((item) => ({
    baseFontName: clampString(item?.baseFontName, 80, "UnknownFont"),
    isEmbeddedStream: Boolean(item?.isEmbeddedStream),
  }));

  const rawCatalog = Array.isArray(body.availableFonts) ? body.availableFonts : [];
  const availableFonts = rawCatalog
    .slice(0, 60)
    .map((item) => ({
      id: clampString(item?.id, 64, ""),
      displayName: clampString(item?.displayName, 64, ""),
      category: clampString(item?.category, 32, "Sans"),
      isMonospace: Boolean(item?.isMonospace),
      isCustom: Boolean(item?.isCustom),
      supportedScripts: Array.isArray(item?.supportedScripts)
        ? item.supportedScripts.slice(0, 6).map((s) => clampString(s, 20, ""))
        : [],
    }))
    .filter((f) => f.id && f.displayName);

  if (availableFonts.length === 0) {
    return { error: "availableFonts must contain at least one font entry." };
  }

  return {
    data: {
      mimeType,
      imageBase64,
      regionLabel,
      textHint,
      sampledInkHex,
      sampledBgHex,
      estimatedStrokePx,
      currentFontId,
      currentStyle,
      currentScript,
      currentSizePt,
      currentCharSpacingEm,
      currentLineHeightMult,
      currentIsMonospace,
      embeddedPdfFonts,
      availableFonts,
    },
  };
}

function buildGeminiRequestPayload(input) {
  const fontListSummary = input.availableFonts
    .map(
      (f) =>
        `- id="${f.id}" name="${f.displayName}" category=${f.category} mono=${f.isMonospace} scripts=${f.supportedScripts.join(",")}`
    )
    .join("\n");

  const embeddedSummary =
    input.embeddedPdfFonts.length > 0
      ? input.embeddedPdfFonts.map((e) => `${e.baseFontName} (embedded=${e.isEmbeddedStream})`).join(", ")
      : "None (raster image / scan)";

  const promptText = [
    "You are a precision typography forensics expert analyzing ONE cropped text region from a document.",
    "Inspect the ACTUAL visible letterforms, strokes, serifs, x-height, spacing, baseline, alignment, and script.",
    "",
    "Local Layer 1 measurements (for reference):",
    `- Region label: ${input.regionLabel}`,
    `- Sampled text hint: "${input.textHint}"`,
    `- Sampled ink hex: ${input.sampledInkHex}`,
    `- Sampled background hex: ${input.sampledBgHex}`,
    `- Estimated stroke thickness px: ${input.estimatedStrokePx.toFixed(2)}`,
    `- Embedded PDF font dictionaries found in file: ${embeddedSummary}`,
    "",
    "Special script checks:",
    "- For Bengali (বাংলা): inspect top মাত্রা/headline continuity, কার vowel signs, ফলা subscripts, যুক্তাক্ষর conjunct shapes, Bengali numerals (০-৯), and serif vs sans terminals.",
    "- For Hindi (हिन्दी): inspect Devanagari shirorekha headline, matras, and numeral style.",
    "- For English receipts/tabular text: check whether character advance widths are strictly monospaced.",
    "",
    "Strict honesty rules:",
    '- NEVER return tier "VERIFIED_ORIGINAL" from a raster image alone. Use "VERIFIED_ORIGINAL" ONLY if an embedded PDF font dictionary above explicitly verifies it.',
    '- Use "PROBABLE_MATCH" only when letterform evidence clearly supports a likely font family.',
    '- Use "CLOSEST_SUBSTITUTE" when only visual similarity is possible or image quality is low.',
    "- Do not invent fictional font names. If uncertain, state the visual classification honestly.",
    "- Confidence (0-100) must reflect actual visual certainty.",
    "",
    "Choose matchedLocalFontId and alternatives ONLY from this exact installed/custom font catalog:",
    fontListSummary,
  ].join("\n");

  const responseSchema = {
    type: "OBJECT",
    properties: {
      detectedFontName: { type: "STRING" },
      matchedLocalFontId: { type: "STRING" },
      tier: { type: "STRING", enum: ["VERIFIED_ORIGINAL", "PROBABLE_MATCH", "CLOSEST_SUBSTITUTE"] },
      style: { type: "STRING", enum: ["REGULAR", "BOLD", "ITALIC", "BOLD_ITALIC"] },
      script: { type: "STRING", enum: ["LATIN", "BENGALI", "DEVANAGARI", "MIXED", "NUMERIC"] },
      sizeEstimatePt: { type: "NUMBER" },
      weightNumeric: { type: "INTEGER" },
      confidencePercent: { type: "INTEGER" },
      isMonospace: { type: "BOOLEAN" },
      estimatedStrokePx: { type: "NUMBER" },
      charSpacingEm: { type: "NUMBER" },
      lineHeightMult: { type: "NUMBER" },
      rationale: { type: "STRING" },
      bengaliNotes: { type: "STRING" },
      alternatives: {
        type: "ARRAY",
        items: {
          type: "OBJECT",
          properties: {
            fontId: { type: "STRING" },
            similarityPercent: { type: "INTEGER" },
            reason: { type: "STRING" },
          },
          required: ["fontId", "similarityPercent", "reason"],
        },
      },
    },
    required: [
      "detectedFontName",
      "matchedLocalFontId",
      "tier",
      "style",
      "script",
      "sizeEstimatePt",
      "weightNumeric",
      "confidencePercent",
      "isMonospace",
      "rationale",
      "alternatives",
    ],
  };

  return {
    contents: [
      {
        parts: [
          { text: promptText },
          {
            inline_data: {
              mime_type: input.mimeType,
              data: input.imageBase64,
            },
          },
        ],
      },
    ],
    generationConfig: {
      temperature: 0.1,
      maxOutputTokens: MAX_OUTPUT_TOKENS,
      responseMimeType: "application/json",
      responseSchema,
    },
  };
}

function sanitizeModelOutput(parsed, input) {
  const fontById = new Map(input.availableFonts.map((f) => [f.id, f]));
  const rawMatchedId = clampString(parsed.matchedLocalFontId, 64, "");
  const matchedLocalFontId = fontById.has(rawMatchedId) ? rawMatchedId : input.currentFontId;

  const hasPdfVerification = input.embeddedPdfFonts.some((f) => f.isEmbeddedStream);
  const rawTier = VALID_TIERS.has(parsed.tier) ? parsed.tier : "CLOSEST_SUBSTITUTE";
  const tier =
    rawTier === "VERIFIED_ORIGINAL" && hasPdfVerification
      ? "VERIFIED_ORIGINAL"
      : rawTier === "PROBABLE_MATCH"
        ? "PROBABLE_MATCH"
        : "CLOSEST_SUBSTITUTE";

  const style = VALID_STYLES.has(parsed.style) ? parsed.style : input.currentStyle;
  const script = VALID_SCRIPTS.has(parsed.script) ? parsed.script : input.currentScript;
  const maxConfidence = tier === "VERIFIED_ORIGINAL" ? 99 : tier === "PROBABLE_MATCH" ? 92 : 74;

  const rawAlts = Array.isArray(parsed.alternatives) ? parsed.alternatives : [];
  const alternatives = [];
  for (const item of rawAlts.slice(0, 5)) {
    const id = clampString(item?.fontId, 64, "");
    if (!fontById.has(id)) continue;
    alternatives.push({
      fontId: id,
      similarityPercent: Math.round(clampNumber(item?.similarityPercent, 1, 99, 65)),
      reason: clampString(item?.reason, 180, "Visual typography match."),
    });
  }

  return {
    detectedFontName: clampString(parsed.detectedFontName, 80, "Visual Font Estimate"),
    matchedLocalFontId,
    tier,
    style,
    script,
    sizeEstimatePt: clampNumber(parsed.sizeEstimatePt, 6, 96, input.currentSizePt),
    weightNumeric: Math.round(
      clampNumber(parsed.weightNumeric, 100, 900, style === "BOLD" || style === "BOLD_ITALIC" ? 700 : 400)
    ),
    confidencePercent: Math.round(clampNumber(parsed.confidencePercent, 1, maxConfidence, 60)),
    isMonospace: typeof parsed.isMonospace === "boolean" ? parsed.isMonospace : input.currentIsMonospace,
    estimatedStrokePx: clampNumber(parsed.estimatedStrokePx, 0.8, 8.0, input.estimatedStrokePx),
    charSpacingEm: clampNumber(parsed.charSpacingEm, -0.08, 0.35, input.currentCharSpacingEm),
    lineHeightMult: clampNumber(parsed.lineHeightMult, 0.9, 2.2, input.currentLineHeightMult),
    rationale: clampString(
      parsed.rationale,
      400,
      "Classified from cropped region pixels by Gemini 2.5 Flash multimodal analysis."
    ),
    bengaliNotes: clampString(parsed.bengaliNotes, 300, "") || null,
    alternatives,
  };
}

export function createProxyHandler(userConfig = {}) {
  const config = { ...DEFAULT_CONFIG, ...userConfig };
  const signingKey = config.sessionSigningSecret
    ? Buffer.from(config.sessionSigningSecret, "utf8")
    : crypto.randomBytes(32);
  const redact = createSecretRedactor([
    config.geminiApiKey,
    config.proxyClientSecret,
    config.sessionSigningSecret,
    ...config.proxyAccessTokens,
  ]);

  // In-memory rate limiting & usage tracking
  const minuteBuckets = new Map(); // key -> number[] timestamps
  const dailySubjectCounts = new Map(); // "YYYY-MM-DD|subject" -> count
  let globalDailyCount = { day: "", count: 0 };
  let activeRequests = 0;

  function pruneMinuteBucket(key, now) {
    const cutoff = now - 60_000;
    const arr = minuteBuckets.get(key) || [];
    const kept = arr.filter((t) => t > cutoff);
    if (kept.length > 0) minuteBuckets.set(key, kept);
    else minuteBuckets.delete(key);
    return kept;
  }

  function mintSessionToken(subjectId) {
    const nowSec = Math.floor(config.nowMs() / 1000);
    const payload = {
      sub: subjectId,
      iat: nowSec,
      exp: nowSec + config.sessionTtlSeconds,
      jti: crypto.randomBytes(8).toString("hex"),
    };
    const encodedPayload = base64UrlEncode(JSON.stringify(payload));
    const sig = crypto.createHmac("sha256", signingKey).update(encodedPayload).digest("base64url");
    return {
      token: `${encodedPayload}.${sig}`,
      expiresAt: (nowSec + config.sessionTtlSeconds) * 1000,
      expiresInSeconds: config.sessionTtlSeconds,
    };
  }

  function verifySessionToken(token) {
    const parts = token.split(".");
    if (parts.length !== 2) return null;
    const [encodedPayload, sig] = parts;
    const expectedSig = crypto.createHmac("sha256", signingKey).update(encodedPayload).digest("base64url");
    if (!safeEqualString(sig, expectedSig)) return null;
    try {
      const payload = JSON.parse(base64UrlDecode(encodedPayload).toString("utf8"));
      const nowSec = Math.floor(config.nowMs() / 1000);
      if (typeof payload.sub !== "string" || typeof payload.exp !== "number" || payload.exp <= nowSec) {
        return null;
      }
      return payload;
    } catch {
      return null;
    }
  }

  function authenticateRequest(req) {
    const authHeader = String(req.headers.authorization || "");
    if (!authHeader.startsWith("Bearer ")) {
      return null;
    }
    const token = authHeader.slice(7).trim();
    if (!token) return null;

    // 1. Check short-lived HMAC session token
    const session = verifySessionToken(token);
    if (session) {
      return { subjectId: `session:${session.sub}` };
    }

    // 2. Check configured static bearer tokens (constant-time hash compare)
    for (let i = 0; i < config.proxyAccessTokens.length; i++) {
      if (safeEqualString(token, config.proxyAccessTokens[i])) {
        const tokenHash = crypto.createHash("sha256").update(token).digest("hex").slice(0, 12);
        return { subjectId: `token:${tokenHash}` };
      }
    }

    return null;
  }

  function checkAndRecordQuota(subjectId, clientIp) {
    const now = config.nowMs();
    const day = utcDayKey(now);

    if (globalDailyCount.day !== day) {
      globalDailyCount = { day, count: 0 };
    }
    if (globalDailyCount.count >= config.dailyGlobalQuota) {
      return {
        allowed: false,
        reason: "Daily service quota reached. Please try again tomorrow.",
        retryAfterSec: 3600,
        remainingMinute: 0,
      };
    }

    const ipBucket = pruneMinuteBucket(`ip:${clientIp}`, now);
    const subjBucket = pruneMinuteBucket(`sub:${subjectId}`, now);
    const effectiveLimit = config.rateLimitPerMinute;
    if (ipBucket.length >= effectiveLimit || subjBucket.length >= effectiveLimit) {
      const oldest = Math.min(
        ipBucket.length > 0 ? ipBucket[0] : now,
        subjBucket.length > 0 ? subjBucket[0] : now
      );
      const retryAfterSec = Math.max(1, Math.ceil((oldest + 60_000 - now) / 1000));
      return {
        allowed: false,
        reason: "Rate limit exceeded. Please wait before retrying.",
        retryAfterSec,
        remainingMinute: 0,
      };
    }

    const dailyKey = `${day}|${subjectId}`;
    const usedToday = dailySubjectCounts.get(dailyKey) || 0;
    if (usedToday >= config.rateLimitPerDay) {
      return {
        allowed: false,
        reason: "Daily per-client usage limit reached.",
        retryAfterSec: 3600,
        remainingMinute: 0,
      };
    }

    ipBucket.push(now);
    subjBucket.push(now);
    minuteBuckets.set(`ip:${clientIp}`, ipBucket);
    minuteBuckets.set(`sub:${subjectId}`, subjBucket);
    dailySubjectCounts.set(dailyKey, usedToday + 1);
    globalDailyCount.count += 1;

    return {
      allowed: true,
      remainingMinute: Math.max(0, effectiveLimit - subjBucket.length),
      remainingDay: Math.max(0, config.rateLimitPerDay - (usedToday + 1)),
    };
  }

  function logEvent(level, event, details = {}) {
    const safeDetails = {};
    for (const [k, v] of Object.entries(details)) {
      safeDetails[k] = typeof v === "string" ? redact(v) : v;
    }
    config.logger({
      ts: new Date(config.nowMs()).toISOString(),
      level,
      event,
      ...safeDetails,
    });
  }

  const handler = async (req, res) => {
    const requestId = crypto.randomBytes(6).toString("hex");
    const origin = typeof req.headers.origin === "string" ? req.headers.origin : "";
    setSecurityHeaders(res, origin, config.allowedOrigins);
    res.setHeader("X-Request-Id", requestId);

    const parsedUrl = new URL(req.url || "/", "http://proxy.local");
    const pathname = parsedUrl.pathname;
    const method = String(req.method || "GET").toUpperCase();
    const clientIp = getClientIp(req, config.trustProxy);

    if (method === "OPTIONS") {
      if (origin && config.allowedOrigins.length > 0 && !config.allowedOrigins.includes(origin)) {
        sendJson(res, 403, { error: "Origin not allowed." });
        return;
      }
      res.writeHead(204);
      res.end();
      return;
    }

    if (method === "GET" && pathname === "/health") {
      sendJson(res, 200, {
        status: "ok",
        model: GEMINI_MODEL_ID,
        aiConfigured: !isPlaceholderKey(config.geminiApiKey),
        authConfigured: config.proxyAccessTokens.length > 0 || Boolean(config.proxyClientSecret),
      });
      return;
    }

    if (method === "POST" && pathname === "/v1/auth/session") {
      if (!config.proxyClientSecret) {
        sendJson(res, 503, { error: "Session exchange is not configured on this server." });
        return;
      }
      const presentedSecret = String(req.headers["x-proxy-client-secret"] || "").trim();
      if (!safeEqualString(presentedSecret, config.proxyClientSecret)) {
        logEvent("warn", "auth_session_denied", { requestId, clientIp });
        sendJson(res, 401, { error: "Unauthorized." });
        return;
      }
      let body = {};
      try {
        body = await readJsonBody(req, 4096);
      } catch {
        // Allow empty/minimal body if caller only sends secret header
      }
      const rawClientId = clampString(body.clientId, 48, "android_client").replace(/[^A-Za-z0-9_\-]/g, "");
      const subjectId = rawClientId || "android_client";
      const session = mintSessionToken(subjectId);
      logEvent("info", "auth_session_issued", { requestId, subjectId });
      sendJson(res, 200, session);
      return;
    }

    if (method === "POST" && pathname === "/v1/font-analysis") {
      if (origin && config.allowedOrigins.length > 0 && !config.allowedOrigins.includes(origin)) {
        sendJson(res, 403, { error: "Origin not allowed." });
        return;
      }

      if (config.proxyAccessTokens.length === 0 && !config.proxyClientSecret) {
        sendJson(res, 503, { error: "AI service unavailable: proxy authentication is not configured." });
        return;
      }

      const auth = authenticateRequest(req);
      if (!auth) {
        logEvent("warn", "font_analysis_unauthorized", { requestId, clientIp });
        sendJson(res, 401, { error: "Unauthorized: valid bearer token required." });
        return;
      }

      if (isPlaceholderKey(config.geminiApiKey)) {
        logEvent("error", "gemini_key_missing", { requestId });
        sendJson(res, 503, { error: "AI service unavailable: server AI credential is not configured." });
        return;
      }

      const quota = checkAndRecordQuota(auth.subjectId, clientIp);
      if (!quota.allowed) {
        logEvent("warn", "rate_limit_blocked", { requestId, subjectId: auth.subjectId, clientIp });
        sendJson(
          res,
          429,
          { error: quota.reason },
          {
            "Retry-After": String(quota.retryAfterSec),
            "X-RateLimit-Limit": String(config.rateLimitPerMinute),
            "X-RateLimit-Remaining": "0",
          }
        );
        return;
      }

      if (activeRequests >= config.maxConcurrentRequests) {
        sendJson(res, 503, { error: "AI service busy. Please retry shortly." }, { "Retry-After": "3" });
        return;
      }

      const contentType = String(req.headers["content-type"] || "").toLowerCase();
      if (!contentType.includes("application/json")) {
        sendJson(res, 415, { error: "Content-Type must be application/json." });
        return;
      }

      let rawBody;
      try {
        rawBody = await readJsonBody(req, MAX_BODY_BYTES);
      } catch (err) {
        sendJson(res, err.statusCode || 400, { error: redact(err.message || "Invalid request body.") });
        return;
      }

      const validation = validateFontAnalysisPayload(rawBody);
      if (validation.error) {
        sendJson(res, 400, { error: validation.error });
        return;
      }

      const input = validation.data;
      const geminiPayload = buildGeminiRequestPayload(input);
      activeRequests += 1;

      try {
        const upstreamRes = await config.fetchImpl(GEMINI_ENDPOINT, {
          method: "POST",
          headers: {
            "Content-Type": "application/json",
            "x-goog-api-key": config.geminiApiKey,
          },
          body: JSON.stringify(geminiPayload),
          signal: AbortSignal.timeout(UPSTREAM_TIMEOUT_MS),
        });

        const upstreamText = await upstreamRes.text();
        if (!upstreamRes.ok) {
          logEvent("error", "gemini_upstream_error", {
            requestId,
            subjectId: auth.subjectId,
            status: upstreamRes.status,
          });
          const status = upstreamRes.status === 429 ? 429 : 502;
          const message =
            status === 429
              ? "AI service quota temporarily exhausted upstream. Please retry later."
              : "AI service unavailable due to an upstream error.";
          sendJson(res, status, { error: message });
          return;
        }

        let root;
        try {
          root = JSON.parse(upstreamText);
        } catch {
          sendJson(res, 502, { error: "AI service unavailable: invalid upstream response format." });
          return;
        }

        const candidateText = root?.candidates?.[0]?.content?.parts?.[0]?.text || "";
        if (!candidateText.trim()) {
          sendJson(res, 502, { error: "AI service unavailable: upstream returned an empty analysis." });
          return;
        }

        let parsedModelJson;
        try {
          parsedModelJson = JSON.parse(candidateText);
        } catch {
          sendJson(res, 502, { error: "AI service unavailable: upstream returned malformed JSON." });
          return;
        }

        const sanitized = sanitizeModelOutput(parsedModelJson, input);
        logEvent("info", "font_analysis_ok", {
          requestId,
          subjectId: auth.subjectId,
          tier: sanitized.tier,
          confidence: sanitized.confidencePercent,
        });

        sendJson(
          res,
          200,
          {
            model: GEMINI_MODEL_ID,
            analysis: sanitized,
          },
          {
            "X-RateLimit-Limit": String(config.rateLimitPerMinute),
            "X-RateLimit-Remaining": String(quota.remainingMinute),
            "X-Quota-Remaining-Day": String(quota.remainingDay),
          }
        );
      } catch (err) {
        logEvent("error", "gemini_upstream_exception", {
          requestId,
          subjectId: auth.subjectId,
          reason: err?.name || "error",
        });
        sendJson(res, 502, { error: "AI service unavailable: upstream connection failed." });
      } finally {
        activeRequests = Math.max(0, activeRequests - 1);
      }
      return;
    }

    sendJson(res, 404, { error: "Not found." });
  };

  return handler;
}

export function createProxyServer(userConfig = {}) {
  return http.createServer(createProxyHandler(userConfig));
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const cfg = loadConfigFromEnv(process.env);
  const server = createProxyServer(cfg);
  server.listen(cfg.port, cfg.host, () => {
    cfg.logger({
      ts: new Date().toISOString(),
      level: "info",
      event: "proxy_started",
      host: cfg.host,
      port: cfg.port,
      model: GEMINI_MODEL_ID,
      aiConfigured: !isPlaceholderKey(cfg.geminiApiKey),
      authConfigured: cfg.proxyAccessTokens.length > 0 || Boolean(cfg.proxyClientSecret),
    });
  });
}
