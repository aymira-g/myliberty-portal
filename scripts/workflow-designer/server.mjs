import http from "node:http";
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const PROJECT_ROOT = path.resolve(__dirname, "..", "..");
const SCHEMA_PATH = path.join(PROJECT_ROOT, "docs", "maker-checker-schema.json");
const INDEX_PATH = path.join(__dirname, "index.html");
const PORT = Number(process.env.PORT || 4173);

function sendJson(res, status, data) {
  res.writeHead(status, {
    "Content-Type": "application/json; charset=utf-8",
    "Cache-Control": "no-store",
  });
  res.end(JSON.stringify(data));
}

const server = http.createServer((req, res) => {
  const url = new URL(req.url || "/", `http://localhost:${PORT}`);

  if (req.method === "GET" && (url.pathname === "/" || url.pathname === "/index.html")) {
    try {
      const html = fs.readFileSync(INDEX_PATH, "utf8");
      res.writeHead(200, { "Content-Type": "text/html; charset=utf-8", "Cache-Control": "no-store" });
      res.end(html);
    } catch (err) {
      res.writeHead(500, { "Content-Type": "text/plain; charset=utf-8" });
      res.end("Could not read designer UI: " + err.message);
    }
    return;
  }

  if (req.method === "GET" && url.pathname === "/api/schema") {
    try {
      const raw = fs.readFileSync(SCHEMA_PATH, "utf8");
      res.writeHead(200, { "Content-Type": "application/json; charset=utf-8", "Cache-Control": "no-store" });
      res.end(raw);
    } catch (err) {
      sendJson(res, 500, { ok: false, error: "Could not read schema: " + err.message });
    }
    return;
  }

  if (req.method === "POST" && url.pathname === "/api/schema") {
    let body = "";
    req.on("data", (chunk) => {
      body += chunk.toString("utf8");
      if (body.length > 2 * 1024 * 1024) {
        res.writeHead(413);
        res.end("Payload too large");
        req.destroy();
      }
    });
    req.on("end", () => {
      try {
        const parsed = JSON.parse(body);
        parsed.updatedAt = new Date().toISOString();
        fs.mkdirSync(path.dirname(SCHEMA_PATH), { recursive: true });
        fs.writeFileSync(SCHEMA_PATH, JSON.stringify(parsed, null, 2) + "\n", "utf8");
        sendJson(res, 200, { ok: true, savedTo: "docs/maker-checker-schema.json", updatedAt: parsed.updatedAt });
      } catch (err) {
        sendJson(res, 400, { ok: false, error: "Invalid JSON: " + err.message });
      }
    });
    return;
  }

  res.writeHead(404, { "Content-Type": "text/plain; charset=utf-8" });
  res.end("Not found");
});

server.on("error", (err) => {
  if (err.code === "EADDRINUSE") {
    console.log(`\nMyLiberty Workflow Designer is ALREADY running at http://localhost:${PORT}`);
    console.log("You can just open that link in your browser!\n");
    process.exit(0);
  }
  console.error("Server error:", err);
  process.exit(1);
});

server.listen(PORT, "127.0.0.1", () => {
  console.log("============================================================");
  console.log("  MyLiberty Portal — Visual Maker-Checker Workflow Designer");
  console.log("============================================================");
  console.log(`  Open in browser: http://localhost:${PORT}`);
  console.log(`  Saves directly to: docs/maker-checker-schema.json`);
  console.log("  Keep this window open while designing (close when done).");
  console.log("============================================================\n");
});
