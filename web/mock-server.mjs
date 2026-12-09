import http from "node:http";
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const here = path.dirname(fileURLToPath(import.meta.url));
const examples = path.resolve(here, "..", "contracts", "examples");
const port = Number(process.env.MOCK_PORT || 4010);

function example(group, name) {
  const file = path.join(examples, group, name);
  return JSON.parse(fs.readFileSync(file, "utf8"));
}

const routes = [
  { method: "GET", test: (url) => url.pathname === "/api/v1/vehicles", body: () => example("vehicle", "list.json") },
  { method: "GET", test: (url) => /^\/api\/v1\/vehicles\/[^/]+$/.test(url.pathname), body: () => example("vehicle", "detail.json") },
  { method: "PUT", test: (url) => /^\/api\/v1\/vehicles\/[^/]+$/.test(url.pathname), body: () => example("vehicle", "create-success.json") },
  { method: "PUT", test: (url) => /^\/api\/v1\/vehicles\/[^/]+\/terminal$/.test(url.pathname), body: () => example("vehicle", "bind-success.json") },
  { method: "DELETE", test: (url) => /^\/api\/v1\/vehicles\/[^/]+\/terminal$/.test(url.pathname), body: () => example("vehicle", "unbind-success.json") },
  { method: "GET", test: (url) => url.pathname === "/api/v1/terminals", body: () => example("terminal", "list.json") },
  { method: "GET", test: (url) => /^\/api\/v1\/terminals\/[^/]+$/.test(url.pathname), body: () => example("terminal", "detail.json") },
];

const server = http.createServer((req, res) => {
  const url = new URL(req.url, `http://${req.headers.host || "localhost"}`);
  res.setHeader("Access-Control-Allow-Origin", "*");
  res.setHeader("Access-Control-Allow-Headers", "Content-Type, Idempotency-Key, X-Request-Id");
  res.setHeader("Access-Control-Allow-Methods", "GET, PUT, DELETE, OPTIONS");
  res.setHeader("Content-Type", "application/json; charset=utf-8");

  if (req.method === "OPTIONS") {
    res.writeHead(204);
    res.end();
    return;
  }

  const route = routes.find((candidate) => candidate.method === req.method && candidate.test(url));
  if (!route) {
    res.writeHead(404);
    res.end(JSON.stringify({
      code: "A0404",
      message: "mock route not found",
      data: null,
      traceId: "mock-trace",
      timestamp: new Date().toISOString(),
    }));
    return;
  }
  res.writeHead(200);
  res.end(JSON.stringify(route.body()));
});

server.listen(port, "127.0.0.1", () => {
  console.log(`contract mock listening on http://127.0.0.1:${port}`);
  console.log("examples: contracts/examples/** (same files used by backend tests)");
});
