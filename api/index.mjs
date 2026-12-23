import { createProxyHandler, loadConfigFromEnv } from "../proxy/server.mjs";

const ALLOWED_PATHS = new Set(["/health", "/v1/auth/session", "/v1/font-analysis"]);
const proxyHandler = createProxyHandler(loadConfigFromEnv(process.env));

export default async function handler(req, res) {
  try {
    const rawUrl = new URL(req.url || "/", "http://proxy.local");
    const rewrittenPath = rawUrl.searchParams.get("__path");
    if (rewrittenPath && ALLOWED_PATHS.has(rewrittenPath)) {
      req.url = rewrittenPath;
    } else if (rewrittenPath === "/" || (!rewrittenPath && rawUrl.pathname === "/")) {
      res.statusCode = 200;
      res.setHeader("Content-Type", "application/json; charset=utf-8");
      res.setHeader("Cache-Control", "no-store");
      res.setHeader("X-Content-Type-Options", "nosniff");
      res.end(
        JSON.stringify({
          service: "Smart Edit Gemini Proxy",
          status: "ok",
          note: "This deployment hosts the server-side AI proxy for the Smart Edit Android app.",
          endpoints: ["/health", "/v1/auth/session", "/v1/font-analysis"],
        })
      );
      return;
    } else if (rewrittenPath) {
      req.url = "/not-found";
    }
    return await proxyHandler(req, res);
  } catch {
    res.statusCode = 500;
    res.setHeader("Content-Type", "application/json; charset=utf-8");
    res.end(JSON.stringify({ error: "Internal server error." }));
  }
}
