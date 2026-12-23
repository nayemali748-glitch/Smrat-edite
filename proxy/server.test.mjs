import test from "node:test";
import assert from "node:assert/strict";
import { createProxyServer } from "./server.mjs";

const SAMPLE_JPEG_BASE64 = Buffer.from([0xff, 0xd8, 0xff, 0xe0, 0x00, 0x10, 0x4a, 0x46, 0x49, 0x46]).toString("base64");
const TEST_GEMINI_KEY = "AIzaSyFAKE_TEST_SERVER_SECRET_KEY_123456";
const TEST_ACCESS_TOKEN = "smart-edit-test-bearer-token-abcdef";
const TEST_CLIENT_SECRET = "server-side-client-secret-987654";

function validBody(overrides = {}) {
  return {
    mimeType: "image/jpeg",
    imageBase64: SAMPLE_JPEG_BASE64,
    regionLabel: "Bengali Header",
    textHint: "পশ্চিমবঙ্গ সরকার",
    sampledInkHex: "#1A1F2B",
    sampledBgHex: "#F8F6F1",
    estimatedStrokePx: 2.4,
    currentFontId: "noto_sans_bengali",
    currentStyle: "BOLD",
    currentScript: "BENGALI",
    currentSizePt: 18,
    embeddedPdfFonts: [],
    availableFonts: [
      { id: "noto_sans_bengali", displayName: "Noto Sans Bengali", category: "Bengali", isMonospace: false, supportedScripts: ["BENGALI"] },
      { id: "noto_serif_bengali", displayName: "Noto Serif Bengali", category: "Bengali", isMonospace: false, supportedScripts: ["BENGALI"] },
    ],
    ...overrides,
  };
}

async function startTestServer(overrides = {}) {
  const logs = [];
  const server = createProxyServer({
    geminiApiKey: TEST_GEMINI_KEY,
    proxyAccessTokens: [TEST_ACCESS_TOKEN],
    proxyClientSecret: TEST_CLIENT_SECRET,
    sessionSigningSecret: "unit-test-hmac-secret-0123456789",
    rateLimitPerMinute: 5,
    rateLimitPerDay: 20,
    dailyGlobalQuota: 100,
    logger: (entry) => logs.push(JSON.stringify(entry)),
    ...overrides,
  });
  await new Promise((resolve) => server.listen(0, "127.0.0.1", resolve));
  const { port } = server.address();
  return {
    baseUrl: `http://127.0.0.1:${port}`,
    logs,
    close: () => new Promise((resolve) => server.close(resolve)),
  };
}

test("GET /health reports readiness without exposing any secrets", async () => {
  const srv = await startTestServer();
  try {
    const res = await fetch(`${srv.baseUrl}/health`);
    assert.equal(res.status, 200);
    const body = await res.json();
    assert.equal(body.status, "ok");
    assert.equal(body.model, "gemini-2.5-flash");
    assert.equal(body.aiConfigured, true);
    assert.equal(body.authConfigured, true);
    const raw = JSON.stringify(body);
    assert.ok(!raw.includes(TEST_GEMINI_KEY));
    assert.ok(!raw.includes(TEST_ACCESS_TOKEN));
    assert.ok(!raw.includes(TEST_CLIENT_SECRET));
  } finally {
    await srv.close();
  }
});

test("POST /v1/font-analysis rejects missing or invalid bearer tokens", async () => {
  const srv = await startTestServer();
  try {
    const r1 = await fetch(`${srv.baseUrl}/v1/font-analysis`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(validBody()),
    });
    assert.equal(r1.status, 401);

    const r2 = await fetch(`${srv.baseUrl}/v1/font-analysis`, {
      method: "POST",
      headers: { "Content-Type": "application/json", Authorization: "Bearer wrong-token" },
      body: JSON.stringify(validBody()),
    });
    assert.equal(r2.status, 401);
  } finally {
    await srv.close();
  }
});

test("POST /v1/auth/session issues short-lived token and proxies Gemini 2.5 Flash request", async () => {
  let capturedUrl = "";
  let capturedApiKey = "";
  const srv = await startTestServer({
    fetchImpl: async (url, init) => {
      capturedUrl = url;
      capturedApiKey = init.headers["x-goog-api-key"];
      return new Response(
        JSON.stringify({
          candidates: [
            {
              content: {
                parts: [
                  {
                    text: JSON.stringify({
                      detectedFontName: "Noto Serif Bengali",
                      matchedLocalFontId: "noto_serif_bengali",
                      tier: "VERIFIED_ORIGINAL", // Should be downgraded to CLOSEST_SUBSTITUTE without embedded PDF
                      style: "BOLD",
                      script: "BENGALI",
                      sizeEstimatePt: 18.5,
                      weightNumeric: 700,
                      confidencePercent: 95, // Should be capped at 74 after downgrade
                      isMonospace: false,
                      estimatedStrokePx: 2.3,
                      charSpacingEm: 0.01,
                      lineHeightMult: 1.32,
                      rationale: "Continuous Bengali matra with slight serif terminals.",
                      bengaliNotes: "Strong continuous মাত্রা and intact যুক্তাক্ষর.",
                      alternatives: [
                        { fontId: "noto_sans_bengali", similarityPercent: 72, reason: "Cleaner sans fallback." },
                        { fontId: "unknown_font_id", similarityPercent: 99, reason: "Must be filtered out." },
                      ],
                    }),
                  },
                ],
              },
            },
          ],
        }),
        { status: 200, headers: { "Content-Type": "application/json" } }
      );
    },
  });

  try {
    const authRes = await fetch(`${srv.baseUrl}/v1/auth/session`, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        "X-Proxy-Client-Secret": TEST_CLIENT_SECRET,
      },
      body: JSON.stringify({ clientId: "pixel-9-test" }),
    });
    assert.equal(authRes.status, 200);
    const { token } = await authRes.json();
    assert.ok(token.includes("."));

    const res = await fetch(`${srv.baseUrl}/v1/font-analysis`, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${token}`,
      },
      body: JSON.stringify(validBody()),
    });
    assert.equal(res.status, 200);
    const data = await res.json();

    assert.equal(
      capturedUrl,
      "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"
    );
    assert.equal(capturedApiKey, TEST_GEMINI_KEY);
    assert.equal(data.analysis.tier, "CLOSEST_SUBSTITUTE");
    assert.equal(data.analysis.confidencePercent, 74);
    assert.equal(data.analysis.matchedLocalFontId, "noto_serif_bengali");
    assert.equal(data.analysis.alternatives.length, 1);
    assert.equal(data.analysis.alternatives[0].fontId, "noto_sans_bengali");

    const allLogs = srv.logs.join("\n");
    assert.ok(!allLogs.includes(TEST_GEMINI_KEY));
    assert.ok(!allLogs.includes(TEST_CLIENT_SECRET));
    assert.ok(!allLogs.includes(token));
  } finally {
    await srv.close();
  }
});

test("Rate limiting blocks bursts with 429 and Retry-After header", async () => {
  const srv = await startTestServer({
    rateLimitPerMinute: 2,
    fetchImpl: async () =>
      new Response(
        JSON.stringify({
          candidates: [
            {
              content: {
                parts: [
                  {
                    text: JSON.stringify({
                      detectedFontName: "Noto Sans Bengali",
                      matchedLocalFontId: "noto_sans_bengali",
                      tier: "PROBABLE_MATCH",
                      style: "REGULAR",
                      script: "BENGALI",
                      sizeEstimatePt: 14,
                      weightNumeric: 400,
                      confidencePercent: 80,
                      isMonospace: false,
                      rationale: "Visual estimate.",
                      alternatives: [],
                    }),
                  },
                ],
              },
            },
          ],
        }),
        { status: 200 }
      ),
  });
  try {
    for (let i = 0; i < 2; i++) {
      const ok = await fetch(`${srv.baseUrl}/v1/font-analysis`, {
        method: "POST",
        headers: { "Content-Type": "application/json", Authorization: `Bearer ${TEST_ACCESS_TOKEN}` },
        body: JSON.stringify(validBody()),
      });
      assert.equal(ok.status, 200);
    }
    const blocked = await fetch(`${srv.baseUrl}/v1/font-analysis`, {
      method: "POST",
      headers: { "Content-Type": "application/json", Authorization: `Bearer ${TEST_ACCESS_TOKEN}` },
      body: JSON.stringify(validBody()),
    });
    assert.equal(blocked.status, 429);
    assert.ok(blocked.headers.get("Retry-After"));
  } finally {
    await srv.close();
  }
});

test("Upstream error messages and logs never leak GEMINI_API_KEY", async () => {
  const srv = await startTestServer({
    fetchImpl: async () =>
      new Response(JSON.stringify({ error: { message: `Invalid key ${TEST_GEMINI_KEY}` } }), { status: 403 }),
  });
  try {
    const res = await fetch(`${srv.baseUrl}/v1/font-analysis`, {
      method: "POST",
      headers: { "Content-Type": "application/json", Authorization: `Bearer ${TEST_ACCESS_TOKEN}` },
      body: JSON.stringify(validBody()),
    });
    assert.equal(res.status, 502);
    const bodyText = await res.text();
    assert.ok(!bodyText.includes(TEST_GEMINI_KEY));
    assert.ok(!srv.logs.join("\n").includes(TEST_GEMINI_KEY));
  } finally {
    await srv.close();
  }
});

test("Rejects spoofed image mime bytes with 400", async () => {
  const srv = await startTestServer();
  try {
    const fakeBytes = Buffer.from("not-a-real-jpeg").toString("base64");
    const res = await fetch(`${srv.baseUrl}/v1/font-analysis`, {
      method: "POST",
      headers: { "Content-Type": "application/json", Authorization: `Bearer ${TEST_ACCESS_TOKEN}` },
      body: JSON.stringify(validBody({ imageBase64: fakeBytes })),
    });
    assert.equal(res.status, 400);
  } finally {
    await srv.close();
  }
});

test("Handles pre-parsed req.body (Vercel Serverless runtime compatibility)", async () => {
  const { createProxyHandler } = await import("./server.mjs");
  const handler = createProxyHandler({
    geminiApiKey: TEST_GEMINI_KEY,
    proxyAccessTokens: [TEST_ACCESS_TOKEN],
    logger: () => {},
    fetchImpl: async () =>
      new Response(
        JSON.stringify({
          candidates: [
            {
              content: {
                parts: [
                  {
                    text: JSON.stringify({
                      detectedFontName: "Noto Sans Bengali",
                      matchedLocalFontId: "noto_sans_bengali",
                      tier: "PROBABLE_MATCH",
                      style: "REGULAR",
                      script: "BENGALI",
                      sizeEstimatePt: 14,
                      weightNumeric: 400,
                      confidencePercent: 78,
                      isMonospace: false,
                      rationale: "Parsed from serverless pre-parsed body.",
                      alternatives: [],
                    }),
                  },
                ],
              },
            },
          ],
        }),
        { status: 200 }
      ),
  });

  let statusCode = 0;
  let rawResponse = "";
  const headers = {};
  const fakeReq = {
    method: "POST",
    url: "/v1/font-analysis",
    headers: {
      "content-type": "application/json",
      authorization: `Bearer ${TEST_ACCESS_TOKEN}`,
    },
    socket: { remoteAddress: "127.0.0.1" },
    body: validBody(),
  };
  const fakeRes = {
    setHeader(k, v) { headers[k.toLowerCase()] = v; },
    writeHead(code, h = {}) {
      statusCode = code;
      for (const [k, v] of Object.entries(h)) headers[k.toLowerCase()] = v;
    },
    end(chunk) { rawResponse = String(chunk || ""); },
  };

  await handler(fakeReq, fakeRes);
  assert.equal(statusCode, 200);
  const parsed = JSON.parse(rawResponse);
  assert.equal(parsed.analysis.matchedLocalFontId, "noto_sans_bengali");
  assert.equal(parsed.analysis.tier, "PROBABLE_MATCH");
});
