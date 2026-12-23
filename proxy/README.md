# Smart Edit — Secure Gemini 2.5 Flash Proxy

Zero-dependency Node.js 22 server-side proxy that keeps `GEMINI_API_KEY` completely off the Android device.

## Endpoints

- `GET /health` — Readiness check (never exposes keys or secrets).
- `POST /v1/auth/session` — Exchanges `X-Proxy-Client-Secret` for a short-lived HMAC-SHA256 bearer session token.
- `POST /v1/font-analysis` — Authenticated Gemini 2.5 Flash multimodal font classification endpoint with strict schema validation, image magic-byte checking, rate limiting, daily quotas, and Tier A honesty enforcement.

## Local Verification

```bash
cd proxy
npm test
```

## Production Deployment

Deploy to Google Cloud Run (or any HTTPS container host) with secrets stored in your host's secret manager—never in the Android APK:

```bash
gcloud run deploy smart-edit-proxy \
  --source ./proxy \
  --region asia-southeast1 \
  --set-secrets GEMINI_API_KEY=GEMINI_API_KEY:latest,PROXY_ACCESS_TOKENS=PROXY_ACCESS_TOKENS:latest,SESSION_SIGNING_SECRET=SESSION_SIGNING_SECRET:latest \
  --set-env-vars TRUST_PROXY=true,RATE_LIMIT_PER_MINUTE=10,RATE_LIMIT_PER_DAY=100,DAILY_GLOBAL_QUOTA=1000
```

Then configure the Android client with only the **non-secret** HTTPS proxy URL (`SMART_EDIT_PROXY_URL`) and enter a short-lived bearer token at runtime inside the app's **Server Proxy** dialog.
