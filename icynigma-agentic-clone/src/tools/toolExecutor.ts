import type { McpConnector, MemoryFact, PromptTemplate, TemplateCategory, UserProfile } from "../core/types";
import { maskDiagnostic } from "../core/secrets";

const MAX_TOOL_OUTPUT_CHARS = 4000;
const TOOL_TIMEOUT_MS = 10_000;

export interface ToolExecutionContext {
  userId: string;
  getProfile: () => UserProfile;
  updateProfile: (patch: Partial<UserProfile>) => Promise<UserProfile>;
  getMemories: () => MemoryFact[];
  rememberFact: (input: { title: string; content: string; category?: string; isPinned?: boolean }) => Promise<MemoryFact>;
  forgetFact: (idOrTitle: string) => Promise<boolean>;
  getTemplates: () => PromptTemplate[];
  saveTemplate: (input: { title: string; category: TemplateCategory; content: string }) => Promise<PromptTemplate>;
  getConnectors: () => McpConnector[];
  updateConnectorTools: (connectorId: string, tools: string[]) => void;
  speakText: (text: string) => void;
  fetchImpl?: typeof fetch;
}

/**
 * Validates outbound HTTP/HTTPS URLs and blocks unsafe schemes and cloud metadata endpoints.
 */
export function validateSafeExternalUrl(rawUrl: string, allowLocalMcp = false): { ok: boolean; normalized: string; reason?: string } {
  const trimmed = rawUrl.trim();
  if (!trimmed) return { ok: false, normalized: "", reason: "Empty URL." };
  const candidate = /^[a-zA-Z][a-zA-Z0-9+.-]*:/.test(trimmed) ? trimmed : `https://${trimmed}`;
  let parsed: URL;
  try {
    parsed = new URL(candidate);
  } catch {
    return { ok: false, normalized: "", reason: "Malformed URL." };
  }
  if (parsed.protocol !== "https:" && parsed.protocol !== "http:") {
    return { ok: false, normalized: "", reason: `Blocked URL scheme: ${parsed.protocol}` };
  }
  const host = parsed.hostname.toLowerCase();
  const isMetadata =
    host === "169.254.169.254" ||
    host === "metadata.google.internal" ||
    host === "metadata.goog" ||
    host.endsWith(".internal");
  if (isMetadata) {
    return { ok: false, normalized: "", reason: "Blocked metadata host." };
  }
  const isLocal = host === "localhost" || host === "127.0.0.1" || host === "0.0.0.0" || host === "::1";
  if (isLocal && !allowLocalMcp) {
    return { ok: false, normalized: "", reason: "Local/loopback URL blocked for web reader." };
  }
  return { ok: true, normalized: parsed.toString() };
}

function truncateOutput(value: unknown): string {
  const str = typeof value === "string" ? value : JSON.stringify(value);
  return maskDiagnostic(str).slice(0, MAX_TOOL_OUTPUT_CHARS);
}

async function fetchWithTimeout(
  url: string,
  init: RequestInit,
  fetchImpl: typeof fetch,
  timeoutMs = TOOL_TIMEOUT_MS
): Promise<Response> {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  try {
    return await fetchImpl(url, { ...init, signal: controller.signal });
  } finally {
    clearTimeout(timer);
  }
}

export async function executeCanonicalTool(
  toolName: string,
  rawArgs: unknown,
  ctx: ToolExecutionContext
): Promise<{ ok: boolean; output: string }> {
  const fetchImpl = ctx.fetchImpl ?? globalThis.fetch.bind(globalThis);
  let args: Record<string, unknown> = {};
  if (typeof rawArgs === "string") {
    try {
      const parsed = JSON.parse(rawArgs);
      if (parsed && typeof parsed === "object") args = parsed as Record<string, unknown>;
    } catch {
      return { ok: false, output: "Invalid JSON arguments passed to tool." };
    }
  } else if (rawArgs && typeof rawArgs === "object") {
    args = rawArgs as Record<string, unknown>;
  }

  try {
    switch (toolName) {
      case "memory_search": {
        const query = String(args.query ?? "").trim().toLowerCase();
        const limit = Math.min(20, Math.max(1, Number(args.limit ?? 8) || 8));
        const all = ctx.getMemories();
        const filtered = query
          ? all.filter(
              (m) =>
                m.title.toLowerCase().includes(query) ||
                m.content.toLowerCase().includes(query) ||
                m.category.toLowerCase().includes(query)
            )
          : all;
        const sorted = [...filtered].sort((a, b) => {
          if (a.isPinned !== b.isPinned) return a.isPinned ? -1 : 1;
          return b.updatedAt - a.updatedAt;
        });
        return {
          ok: true,
          output: truncateOutput({
            count: sorted.length,
            items: sorted.slice(0, limit).map((m) => ({
              id: m.id,
              title: m.title,
              category: m.category,
              content: m.content,
              isPinned: m.isPinned
            }))
          })
        };
      }
      case "memory_remember": {
        const title = String(args.title ?? "").trim().slice(0, 120);
        const content = String(args.content ?? "").trim().slice(0, 4000);
        if (!title || !content) {
          return { ok: false, output: "Both title and content are required." };
        }
        const category = String(args.category ?? "Vault").trim().slice(0, 40) || "Vault";
        const isPinned = Boolean(args.isPinned ?? false);
        const saved = await ctx.rememberFact({ title, content, category, isPinned });
        return { ok: true, output: truncateOutput({ saved: true, id: saved.id, title: saved.title, category: saved.category }) };
      }
      case "memory_forget": {
        const target = String(args.idOrTitle ?? "").trim();
        if (!target) return { ok: false, output: "idOrTitle is required." };
        const deleted = await ctx.forgetFact(target);
        return { ok: deleted, output: truncateOutput({ deleted, target }) };
      }
      case "template_list": {
        const cat = String(args.category ?? "").trim();
        const items = ctx.getTemplates().filter((t) => !cat || t.category === cat);
        return {
          ok: true,
          output: truncateOutput({
            count: items.length,
            templates: items.slice(0, 20).map((t) => ({ id: t.id, title: t.title, category: t.category, content: t.content }))
          })
        };
      }
      case "template_save": {
        const title = String(args.title ?? "").trim().slice(0, 64);
        const content = String(args.content ?? "").trim().slice(0, 2500);
        const validCats: TemplateCategory[] = ["Coding", "Writing", "Strategy", "Creative", "Custom"];
        const rawCat = String(args.category ?? "Custom") as TemplateCategory;
        const category: TemplateCategory = validCats.includes(rawCat) ? rawCat : "Custom";
        if (!title || !content) return { ok: false, output: "Both title and content are required." };
        const saved = await ctx.saveTemplate({ title, category, content });
        return { ok: true, output: truncateOutput({ saved: true, id: saved.id, title: saved.title, category: saved.category }) };
      }
      case "web_search": {
        const query = String(args.query ?? "").trim().slice(0, 200);
        if (!query) return { ok: false, output: "Search query is required." };
        if (!ctx.getProfile().webSearchEnabled) {
          return { ok: false, output: "Live web search is disabled in Settings." };
        }
        const url = `https://s.jina.ai/${encodeURIComponent(query)}`;
        const resp = await fetchWithTimeout(url, { headers: { Accept: "text/plain" } }, fetchImpl);
        if (!resp.ok) return { ok: false, output: `Web search returned HTTP ${resp.status}` };
        const text = await resp.text();
        return { ok: true, output: truncateOutput(text || "No search results returned.") };
      }
      case "web_read_page": {
        const check = validateSafeExternalUrl(String(args.url ?? ""), false);
        if (!check.ok) return { ok: false, output: check.reason ?? "Invalid URL." };
        const resp = await fetchWithTimeout(
          `https://r.jina.ai/${check.normalized}`,
          { headers: { Accept: "text/plain" } },
          fetchImpl
        );
        if (!resp.ok) return { ok: false, output: `Page reader HTTP ${resp.status}` };
        return { ok: true, output: truncateOutput(await resp.text()) };
      }
      case "mcp_discover": {
        const key = String(args.connectorNameOrUrl ?? "").trim();
        const connectors = ctx.getConnectors();
        const matched = connectors.find(
          (c) => c.name.toLowerCase() === key.toLowerCase() || c.endpointUrl === key
        );
        const rawUrl = matched?.endpointUrl ?? key;
        const check = validateSafeExternalUrl(rawUrl, true);
        if (!check.ok) return { ok: false, output: check.reason ?? "Invalid MCP endpoint." };
        const isRest = matched?.connectorType === "REST_WEBHOOK";
        if (isRest) {
          const tools = ["webhook_post", "webhook_get"];
          if (matched) ctx.updateConnectorTools(matched.id, tools);
          return { ok: true, output: truncateOutput({ tools }) };
        }
        const resp = await fetchWithTimeout(
          check.normalized,
          {
            method: "POST",
            headers: { "Content-Type": "application/json", Accept: "application/json, text/event-stream" },
            body: JSON.stringify({ jsonrpc: "2.0", id: 1, method: "tools/list", params: {} })
          },
          fetchImpl
        );
        if (!resp.ok) return { ok: false, output: `MCP discovery HTTP ${resp.status}` };
        const raw = await resp.text();
        const jsonText = raw.trim().startsWith("{")
          ? raw
          : (raw.split("\n").find((l) => l.startsWith("data:"))?.slice(5).trim() ?? raw);
        const parsed = JSON.parse(jsonText) as { result?: { tools?: Array<{ name?: string }> }; tools?: Array<{ name?: string }> };
        const names = (parsed.result?.tools ?? parsed.tools ?? [])
          .map((t) => t.name?.trim() ?? "")
          .filter(Boolean);
        if (matched && names.length > 0) ctx.updateConnectorTools(matched.id, names);
        return { ok: true, output: truncateOutput({ tools: names }) };
      }
      case "mcp_invoke": {
        const query = String(args.query ?? "").trim().slice(0, 600);
        const wanted = String(args.connectorName ?? "").trim().toLowerCase();
        const connector =
          ctx.getConnectors().find((c) => c.isEnabled && (!wanted || c.name.toLowerCase() === wanted)) ??
          null;
        if (!connector) {
          return { ok: false, output: "No matching enabled MCP/REST connector found." };
        }
        const check = validateSafeExternalUrl(connector.endpointUrl, true);
        if (!check.ok) return { ok: false, output: check.reason ?? "Invalid connector endpoint." };
        const tool = String(args.toolName ?? connector.discoveredTools[0] ?? "query").trim();
        const payload =
          connector.connectorType === "REST_WEBHOOK"
            ? { query, source: "icynigma-agentic-clone" }
            : { jsonrpc: "2.0", id: 2, method: "tools/call", params: { name: tool, arguments: { query } } };
        const resp = await fetchWithTimeout(
          check.normalized,
          {
            method: "POST",
            headers: { "Content-Type": "application/json", Accept: "application/json, text/event-stream" },
            body: JSON.stringify(payload)
          },
          fetchImpl
        );
        if (!resp.ok) return { ok: false, output: `Connector HTTP ${resp.status}` };
        return { ok: true, output: truncateOutput(await resp.text()) };
      }
      case "voice_speak_aloud": {
        const text = String(args.text ?? "").trim().slice(0, 500);
        if (!text) return { ok: false, output: "Text is required for speech playback." };
        ctx.speakText(text);
        return { ok: true, output: truncateOutput({ spoken: true, length: text.length }) };
      }
      case "voice_update_settings": {
        const patch: Partial<UserProfile> = {};
        if (typeof args.rate === "number" && Number.isFinite(args.rate)) {
          patch.ttsSpeechRate = Math.min(2.0, Math.max(0.6, Math.round(args.rate * 100) / 100));
        }
        if (typeof args.pitch === "number" && Number.isFinite(args.pitch)) {
          patch.ttsPitch = Math.min(1.4, Math.max(0.7, Math.round(args.pitch * 100) / 100));
        }
        if (typeof args.autoSpeak === "boolean") {
          patch.voiceAutoSpeak = args.autoSpeak;
        }
        const updated = await ctx.updateProfile(patch);
        return {
          ok: true,
          output: truncateOutput({
            ttsSpeechRate: updated.ttsSpeechRate,
            ttsPitch: updated.ttsPitch,
            voiceAutoSpeak: updated.voiceAutoSpeak
          })
        };
      }
      default:
        return { ok: false, output: `Unknown tool: ${toolName}` };
    }
  } catch (err) {
    const msg = err instanceof Error ? err.message : "Tool execution failed.";
    return { ok: false, output: maskDiagnostic(msg) };
  }
}
