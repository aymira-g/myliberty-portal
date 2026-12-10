import http from "node:http";
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const PROJECT_ROOT = path.resolve(__dirname, "..", "..");
const SCHEMA_PATH = path.join(PROJECT_ROOT, "docs", "maker-checker-schema.json");
const INDEX_PATH = path.join(PROJECT_ROOT, "web", "governance-studio", "index.html");
const PORT = Number(process.env.PORT || 4173);

function sendJson(res, status, data) {
  res.writeHead(status, {
    "Content-Type": "application/json; charset=utf-8",
    "Cache-Control": "no-store",
  });
  res.end(JSON.stringify(data));
}

const VALID_DOMAINS = new Set(["finance", "staff", "students", "classes", "attendance"]);
const VALID_PHASES = new Set(["phase1", "phase2", "existing", "off"]);
const VALID_MODES = new Set(["blocking", "logged"]);
const VALID_SCOPES = new Set(["same_branch", "all_branches"]);
const VALID_HANDOFF_TYPES = new Set(["manual", "planned_auto"]);
const VALID_ROLES = new Set([
  "Owner", "Director", "Vice Director", "Division Manager",
  "Operational Leader", "Operational Admin", "Front Office",
  "Instructor Leader", "Instructor", "Division Marketing",
  "Social Media Marketing", "Janitor", "Any Staff", "Parent / Guardian"
]);

function validateSchema(parsed) {
  if (!parsed || typeof parsed !== "object" || !Array.isArray(parsed.workflows)) {
    return "Schema must include a 'workflows' array.";
  }
  const ids = new Set();
  for (const wf of parsed.workflows) {
    if (!wf || typeof wf.id !== "string" || !wf.id.trim() || typeof wf.title !== "string" || !wf.title.trim()) {
      return "Every workflow must have a non-empty string 'id' and 'title'.";
    }
    if (ids.has(wf.id)) return `Duplicate workflow id: ${wf.id}`;
    ids.add(wf.id);
    if (!VALID_DOMAINS.has(wf.domain)) return `Workflow '${wf.title}' has invalid domain '${wf.domain}'.`;
    if (!VALID_PHASES.has(wf.phase)) return `Workflow '${wf.title}' has invalid phase '${wf.phase}'.`;
    if (!VALID_MODES.has(wf.mode)) return `Workflow '${wf.title}' has invalid mode '${wf.mode}'.`;
    if (!VALID_SCOPES.has(wf.scope)) return `Workflow '${wf.title}' has invalid scope '${wf.scope}'.`;
    if (!Array.isArray(wf.makers) || !Array.isArray(wf.checkers)) {
      return `Workflow '${wf.title}' must have 'makers' and 'checkers' arrays.`;
    }
    for (const r of wf.makers) {
      if (!VALID_ROLES.has(r)) return `Workflow '${wf.title}' has unknown Maker role '${r}'.`;
    }
    for (const r of wf.checkers) {
      if (!VALID_ROLES.has(r)) return `Workflow '${wf.title}' has unknown Checker role '${r}'.`;
    }
    if (wf.notify !== undefined) {
      if (!Array.isArray(wf.notify)) {
        return `Workflow '${wf.title}' field 'notify' must be an array when provided.`;
      }
      for (const r of wf.notify) {
        if (!VALID_ROLES.has(r)) return `Workflow '${wf.title}' has unknown Notify role '${r}'.`;
      }
    }
    if (wf.phase !== "off" && (wf.makers.length === 0 || wf.checkers.length === 0)) {
      return `Active rule '${wf.title}' must have at least 1 Maker and 1 Checker (or set Phase to Off / Skip).`;
    }
  }
  if (Array.isArray(parsed.connections)) {
    for (const c of parsed.connections) {
      if (!c || !ids.has(c.from) || !ids.has(c.to)) {
        return "Every connection must reference valid workflow IDs.";
      }
      if (c.handoffType !== undefined && !VALID_HANDOFF_TYPES.has(c.handoffType)) {
        return `Connection '${c.id || c.from}' has invalid handoffType '${c.handoffType}'.`;
      }
    }
  }
  if (parsed.companyPolicies !== undefined) {
    if (!Array.isArray(parsed.companyPolicies)) {
      return "'companyPolicies' must be an array when provided.";
    }
    for (const pol of parsed.companyPolicies) {
      if (!pol || typeof pol.id !== "string" || !pol.id.trim() || typeof pol.title !== "string" || !pol.title.trim()) {
        return "Every company policy must have a non-empty 'id' and 'title'.";
      }
      if (pol.linkedWorkflowId && !ids.has(pol.linkedWorkflowId)) {
        return `Policy '${pol.title}' links to unknown workflow '${pol.linkedWorkflowId}'.`;
      }
    }
  }
  return null;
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
        const validationError = validateSchema(parsed);
        if (validationError) {
          sendJson(res, 400, { ok: false, error: validationError });
          return;
        }
        parsed.updatedAt = new Date().toISOString();
        fs.mkdirSync(path.dirname(SCHEMA_PATH), { recursive: true });
        if (fs.existsSync(SCHEMA_PATH)) {
          fs.copyFileSync(SCHEMA_PATH, SCHEMA_PATH + ".bak");
        }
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
