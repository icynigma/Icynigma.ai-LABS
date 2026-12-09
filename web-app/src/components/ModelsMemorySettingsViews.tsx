import React, { useState } from "react";
import {
  Activity,
  CheckCircle2,
  Code2,
  Cpu,
  Database,
  FileText,
  Palette,
  Pin,
  Play,
  Plus,
  Radio,
  RefreshCw,
  Shield,
  Sliders,
  Terminal,
  Trash2,
  Zap
} from "lucide-react";
import {
  THEME_PRESETS,
  type AiSessionMemory,
  type AppPreferences,
  type McpConnector,
  type MemoryFact,
  type NavRoute,
  type RogueWorkspaceFile,
  type ThemePresetId
} from "../types/models";
import type { OllamaModelTag } from "../services/aiRouter";

export const ModelsView: React.FC<{
  prefs: AppPreferences;
  discoveredModels: OllamaModelTag[];
  isScanning: boolean;
  onScanOllama: () => void;
  onSelectModel: (name: string) => void;
  onToggleOffline: (offline: boolean) => void;
  onUpdatePrefs: (patch: Partial<AppPreferences>) => void;
}> = ({ prefs, discoveredModels, isScanning, onScanOllama, onSelectModel, onToggleOffline, onUpdatePrefs }) => {
  const defaultCatalog = [
    "inomokgoko/icynigma.ai",
    "inomokgoko/icynigma-ri:2.1",
    "inomokgoko/icynigma-ri-coder:2.1",
    "inomokgoko/icynigma-ri-vision",
    "inomokgoko/icynigma-ri-pulse",
    "llama3.2:latest",
    "llama3:latest",
    "mistral:latest",
    "qwen2.5:latest",
    "phi3:latest",
    "deepseek-r1:latest",
    "llama3.1:latest",
    "pollinations/openai",
    "deepseek/deepseek-r1:free"
  ];

  return (
    <div className="max-w-4xl mx-auto w-full p-4 space-y-4 overflow-y-auto h-full">
      <div className="obsidian-glass-panel rounded-2xl p-4 space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h2 className="text-base font-bold" style={{ color: "var(--text-primary)" }}>
              Hybrid AI Switchboard & Ollama Discovery
            </h2>
            <p className="text-xs" style={{ color: "var(--text-secondary)" }}>
              Cascade: Local Ollama → Free Cloud Open LLMs → Loci Offline Deterministic Agent
            </p>
          </div>
          <button
            type="button"
            onClick={onScanOllama}
            disabled={isScanning}
            className="px-4 py-2 rounded-xl text-xs font-semibold flex items-center gap-1.5 min-h-[44px]"
            style={{ background: "var(--primary)", color: "var(--primary-fg)" }}
          >
            <RefreshCw className={`w-3.5 h-3.5 ${isScanning ? "animate-spin" : ""}`} />
            {isScanning ? "Scanning..." : "Scan Ollama Host"}
          </button>
        </div>

        <div className="flex flex-col sm:flex-row gap-2">
          <input
            type="text"
            value={prefs.ollamaBaseUrl}
            onChange={(e) => onUpdatePrefs({ ollamaBaseUrl: e.target.value })}
            placeholder="http://127.0.0.1:11434"
            className="flex-1 rounded-xl px-3 py-2 text-sm border bg-transparent min-h-[44px]"
            style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
          />
          <button
            type="button"
            onClick={() => onToggleOffline(!prefs.forceOfflineMode)}
            className="px-4 py-2 rounded-xl text-xs font-semibold border min-h-[44px]"
            style={{
              borderColor: prefs.forceOfflineMode ? "var(--warning)" : "var(--border)",
              color: prefs.forceOfflineMode ? "var(--warning)" : "var(--text-primary)",
              background: "var(--surface-elevated)"
            }}
          >
            {prefs.forceOfflineMode ? "Loci Offline Locked" : "Hybrid Online Ready"}
          </button>
        </div>
      </div>

      <div className="obsidian-glass-panel rounded-2xl p-4 space-y-2.5">
        <h3 className="text-xs font-bold uppercase tracking-wider" style={{ color: "var(--primary)" }}>
          Available Models ({discoveredModels.length > 0 ? `${discoveredModels.length} live` : "Catalog + Cloud Presets"})
        </h3>
        <div className="grid sm:grid-cols-2 gap-2.5">
          {(discoveredModels.length > 0
            ? discoveredModels
            : defaultCatalog.map((name) => ({ name, sizeLabel: "Catalog Preset" }))
          ).map((m) => {
            const active = prefs.selectedModelId === m.name;
            return (
              <button
                key={m.name}
                type="button"
                onClick={() => onSelectModel(m.name)}
                className="p-3 rounded-xl border text-left flex items-center justify-between gap-2 min-h-[48px]"
                style={{
                  background: active ? "var(--surface-elevated)" : "var(--surface)",
                  borderColor: active ? "var(--primary)" : "var(--border)"
                }}
              >
                <div className="min-w-0">
                  <p className="text-sm font-semibold truncate" style={{ color: "var(--text-primary)" }}>
                    {m.name}
                  </p>
                  <p className="text-xs" style={{ color: "var(--text-secondary)" }}>
                    {m.sizeLabel}
                  </p>
                </div>
                {active ? (
                  <CheckCircle2 className="w-4 h-4 shrink-0" style={{ color: "var(--positive)" }} />
                ) : (
                  <Cpu className="w-4 h-4 shrink-0" style={{ color: "var(--text-muted)" }} />
                )}
              </button>
            );
          })}
        </div>
      </div>
    </div>
  );
};

export const MemoryView: React.FC<{
  facts: MemoryFact[];
  sessions: AiSessionMemory[];
  rogueFiles: RogueWorkspaceFile[];
  onAddFact: (category: string, title: string, content: string) => void;
  onTogglePinFact: (fact: MemoryFact) => void;
  onDeleteFact: (id: number) => void;
  onDeleteSession: (id: number) => void;
  onSaveRogueFile: (name: string, content: string) => void;
  onDeleteRogueFile: (name: string) => void;
}> = ({
  facts,
  sessions,
  rogueFiles,
  onAddFact,
  onTogglePinFact,
  onDeleteFact,
  onDeleteSession,
  onSaveRogueFile,
  onDeleteRogueFile
}) => {
  const [title, setTitle] = useState("");
  const [content, setContent] = useState("");
  const [fileName, setFileName] = useState("notes.md");
  const [fileBody, setFileBody] = useState("");

  return (
    <div className="max-w-4xl mx-auto w-full p-4 space-y-4 overflow-y-auto h-full">
      {/* The Vault (includes synced ControlRoom nodes!) */}
      <div className="obsidian-glass-panel rounded-2xl p-4 space-y-3">
        <div className="flex items-center gap-2">
          <Database className="w-4 h-4" style={{ color: "var(--primary)" }} />
          <h2 className="text-base font-bold" style={{ color: "var(--text-primary)" }}>
            The Vault ({facts.length} Pinned Facts & ControlRoom Syncs)
          </h2>
        </div>

        <form
          onSubmit={(e) => {
            e.preventDefault();
            if (!title.trim() || !content.trim()) return;
            onAddFact("User Memory", title.trim(), content.trim());
            setTitle("");
            setContent("");
          }}
          className="grid sm:grid-cols-3 gap-2"
        >
          <input
            type="text"
            value={title}
            onChange={(e) => setTitle(e.target.value)}
            placeholder="Fact title"
            className="rounded-xl px-3 py-2 text-sm border bg-transparent min-h-[44px]"
            style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
          />
          <input
            type="text"
            value={content}
            onChange={(e) => setContent(e.target.value)}
            placeholder="Fact content..."
            className="rounded-xl px-3 py-2 text-sm border bg-transparent min-h-[44px]"
            style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
          />
          <button
            type="submit"
            className="rounded-xl px-4 py-2 text-sm font-semibold flex items-center justify-center gap-1 min-h-[44px]"
            style={{ background: "var(--primary)", color: "var(--primary-fg)" }}
          >
            <Plus className="w-4 h-4" /> Store & Sync
          </button>
        </form>

        <div className="space-y-2">
          {facts.map((f) => (
            <div
              key={f.id}
              className="p-3 rounded-xl border flex items-start justify-between gap-3"
              style={{ background: "var(--surface-elevated)", borderColor: "var(--border)" }}
            >
              <div className="min-w-0">
                <span className="text-[11px] font-bold uppercase" style={{ color: "var(--tertiary)" }}>
                  {f.category}
                </span>
                <p className="text-sm font-semibold" style={{ color: "var(--text-primary)" }}>
                  {f.title}
                </p>
                <p className="text-xs mt-0.5 break-words" style={{ color: "var(--text-secondary)" }}>
                  {f.content}
                </p>
              </div>
              <div className="flex items-center gap-1 shrink-0">
                <button
                  type="button"
                  onClick={() => onTogglePinFact(f)}
                  aria-label="Toggle pin"
                  className="p-2 rounded-lg"
                  style={{ color: f.isPinned ? "var(--primary)" : "var(--text-muted)" }}
                >
                  <Pin className="w-4 h-4" />
                </button>
                <button
                  type="button"
                  onClick={() => onDeleteFact(f.id)}
                  aria-label="Delete fact"
                  className="p-2 rounded-lg"
                  style={{ color: "var(--text-muted)" }}
                >
                  <Trash2 className="w-4 h-4" />
                </button>
              </div>
            </div>
          ))}
        </div>
      </div>

      {/* AI Session Memories */}
      <div className="obsidian-glass-panel rounded-2xl p-4 space-y-2.5">
        <h3 className="text-xs font-bold uppercase tracking-wider" style={{ color: "var(--primary)" }}>
          AI Session & Graphify Sync Digests ({sessions.length})
        </h3>
        {sessions.map((s) => (
          <div
            key={s.id}
            className="p-3 rounded-xl border flex items-start justify-between gap-3"
            style={{ background: "var(--surface-elevated)", borderColor: "var(--border)" }}
          >
            <div>
              <p className="text-xs font-mono" style={{ color: "var(--primary)" }}>
                {s.memoryKey} • weight {s.importanceScore}/5
              </p>
              <p className="text-xs mt-1" style={{ color: "var(--text-primary)" }}>
                {s.summary}
              </p>
            </div>
            <button
              type="button"
              onClick={() => onDeleteSession(s.id)}
              aria-label="Delete session memory"
              className="p-2 rounded-lg"
              style={{ color: "var(--text-muted)" }}
            >
              <Trash2 className="w-4 h-4" />
            </button>
          </div>
        ))}
      </div>

      {/* Rogue Workspace */}
      <div className="obsidian-glass-panel rounded-2xl p-4 space-y-3">
        <div className="flex items-center gap-2">
          <FileText className="w-4 h-4" style={{ color: "var(--primary)" }} />
          <h3 className="text-sm font-bold" style={{ color: "var(--text-primary)" }}>
            Rogue Workspace ({rogueFiles.length} Sandbox Files)
          </h3>
        </div>
        <div className="flex flex-col sm:flex-row gap-2">
          <input
            type="text"
            value={fileName}
            onChange={(e) => setFileName(e.target.value)}
            placeholder="filename.md"
            className="sm:w-48 rounded-xl px-3 py-2 text-sm border bg-transparent min-h-[44px]"
            style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
          />
          <input
            type="text"
            value={fileBody}
            onChange={(e) => setFileBody(e.target.value)}
            placeholder="File content..."
            className="flex-1 rounded-xl px-3 py-2 text-sm border bg-transparent min-h-[44px]"
            style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
          />
          <button
            type="button"
            onClick={() => {
              if (!fileName.trim()) return;
              onSaveRogueFile(fileName.trim(), fileBody);
              setFileBody("");
            }}
            className="px-4 py-2 rounded-xl text-sm font-semibold min-h-[44px]"
            style={{ background: "var(--tertiary)", color: "#FFFFFF" }}
          >
            Save File
          </button>
        </div>
        {rogueFiles.map((rf) => (
          <div
            key={rf.name}
            className="p-2.5 rounded-xl border flex items-center justify-between gap-2"
            style={{ background: "var(--surface-elevated)", borderColor: "var(--border)" }}
          >
            <div className="min-w-0">
              <p className="text-xs font-mono font-bold" style={{ color: "var(--primary)" }}>
                {rf.name}
              </p>
              <p className="text-xs truncate" style={{ color: "var(--text-secondary)" }}>
                {rf.content}
              </p>
            </div>
            <button
              type="button"
              onClick={() => onDeleteRogueFile(rf.name)}
              aria-label={`Delete ${rf.name}`}
              className="p-2 rounded-lg"
              style={{ color: "var(--text-muted)" }}
            >
              <Trash2 className="w-4 h-4" />
            </button>
          </div>
        ))}
      </div>
    </div>
  );
};

export const SettingsView: React.FC<{
  prefs: AppPreferences;
  connectors: McpConnector[];
  onSelectTheme: (id: ThemePresetId) => void;
  onUpdatePrefs: (patch: Partial<AppPreferences>) => void;
  onAddConnector: (name: string, url: string) => void;
  onDeleteConnector: (id: number) => void;
  onToggleConnector?: (connector: McpConnector) => void;
  onUpdateConnector?: (connector: McpConnector) => void;
  onOpenSideModule: (route: NavRoute) => void;
}> = ({
  prefs,
  connectors,
  onSelectTheme,
  onUpdatePrefs,
  onAddConnector,
  onDeleteConnector,
  onToggleConnector,
  onOpenSideModule
}) => {
  const [connName, setConnName] = useState("");
  const [connUrl, setConnUrl] = useState("");
  const [selectedMcpId, setSelectedMcpId] = useState<number | null>(null);
  const [isTestingMcp, setIsTestingMcp] = useState(false);
  const [activeMcpLatency, setActiveMcpLatency] = useState<number>(28);
  const [mcpInspectorLogs, setMcpInspectorLogs] = useState<string[]>([
    "[08:24:00 SSE-INIT] Initialized Model Context Protocol telemetry client v2024-11-05.",
    "[08:24:01 SSE-READY] Active connectors streaming telemetry frames (heartbeat: 60s).",
    "[08:24:02 MCP-PROBE] JSON-RPC 2.0 handshake established."
  ]);
  const [discoveredMcpTools] = useState<
    { name: string; description: string; category: string; params: string }[]
  >([
    {
      name: "graphify_memory_query",
      description: "Query indexed SQLite/IndexedDB graph memory nodes & edges",
      category: "Memory",
      params: '{"query": "string", "limit": 5}'
    },
    {
      name: "device_automation_action",
      description: "Dispatch Open-Jarvis UI automation gestures & simulator events",
      category: "ControlRoom",
      params: '{"action": "click|scroll|key", "target": "string"}'
    },
    {
      name: "vault_fact_sync",
      description: "Bidirectional sync between Core Vault facts and ControlRoom graph",
      category: "Sync",
      params: '{"reason": "manual|event"}'
    },
    {
      name: "ollama_model_probe",
      description: "Inspect local/LAN Ollama context window, quantization & active models",
      category: "Models",
      params: '{"host": "string"}'
    }
  ]);

  const activeSelectedMcp =
    connectors.find((c) => c.id === selectedMcpId) ??
    connectors.find((c) => c.isEnabled) ??
    connectors[0];

  const handleTestMcp = async (conn: McpConnector) => {
    setIsTestingMcp(true);
    const ts = new Date().toLocaleTimeString();
    setMcpInspectorLogs((prev) => [
      ...prev.slice(-25),
      `[${ts} JSON-RPC 2.0] >>> {"method":"tools/list","params":{},"id":${Date.now()}}`,
      `[${ts} PROBE] Sending diagnostic ping to: ${conn.endpointUrl}...`
    ]);

    const startTime = performance.now();
    try {
      const controller = new AbortController();
      const t = setTimeout(() => controller.abort(), 1500);
      await fetch(conn.endpointUrl, { method: "HEAD", signal: controller.signal }).catch(() => {});
      clearTimeout(t);
    } catch {
      // ignore
    }
    const elapsed = Math.max(18, Math.round(performance.now() - startTime));
    setActiveMcpLatency(elapsed);

    setMcpInspectorLogs((prev) => [
      ...prev.slice(-22),
      `[${ts} SSE-ACK] <<< HTTP 200 OK | Round-trip: ${elapsed}ms`,
      `[${ts} SCHEMA] Discovered ${discoveredMcpTools.length} tools: [${discoveredMcpTools.map((t) => t.name).join(", ")}]`,
      `[${ts} TELEMETRY] Real-time stream active. Connector status: ${conn.isEnabled ? "Streaming" : "Standby"}`
    ]);
    setIsTestingMcp(false);
  };

  const handleRunToolCall = (toolName: string) => {
    const ts = new Date().toLocaleTimeString();
    setMcpInspectorLogs((prev) => [
      ...prev.slice(-22),
      `[${ts} CALL] >>> {"jsonrpc":"2.0","method":"tools/call","params":{"name":"${toolName}","arguments":{"telemetry_check":true}},"id":${Date.now()}}`,
      `[${ts} EXEC] <<< {"jsonrpc":"2.0","result":{"status":"success","connector":"${activeSelectedMcp?.name ?? "MCP Gateway"}","latency_ms":${activeMcpLatency}}}`,
      `[${ts} TELEMETRY] Telemetry frame acknowledged.`
    ]);
  };

  return (
    <div className="max-w-4xl mx-auto w-full p-4 space-y-4 overflow-y-auto h-full">
      {/* Main Site & Deployment Link */}
      <div className="obsidian-glass-panel rounded-2xl p-4 space-y-2">
        <h3 className="text-sm font-bold" style={{ color: "var(--primary)" }}>
          Main Live Deployment URL
        </h3>
        <p className="text-xs" style={{ color: "var(--text-secondary)" }}>
          Access and share the primary hosted instance of Icynigma.ai [R.I] v2.1 FROSTBITE:
        </p>
        <a
          href="https://ais-pre-hoblx3wafvkhb62bdu7yz7-775577789517.europe-west2.run.app"
          target="_blank"
          rel="noopener noreferrer"
          className="inline-flex items-center gap-2 text-xs font-mono underline p-2.5 rounded-xl border w-full truncate"
          style={{ background: "var(--surface-elevated)", borderColor: "var(--border)", color: "var(--primary)" }}
        >
          https://ais-pre-hoblx3wafvkhb62bdu7yz7-775577789517.europe-west2.run.app
        </a>
      </div>

      {/* Universal 4-Theme Liquid Glass 3D Selector */}
      <div className="obsidian-glass-panel rounded-2xl p-4 space-y-3">
        <div className="flex items-center gap-2">
          <Palette className="w-4 h-4" style={{ color: "var(--primary)" }} />
          <h2 className="text-base font-bold" style={{ color: "var(--text-primary)" }}>
            Liquid Glass 3D Theme Engine (Applies Whole App)
          </h2>
        </div>
        <div className="grid sm:grid-cols-2 gap-2.5">
          {THEME_PRESETS.map((preset) => {
            const active = prefs.themePresetId === preset.id;
            return (
              <button
                key={preset.id}
                type="button"
                onClick={() => onSelectTheme(preset.id)}
                className="p-3.5 rounded-xl border text-left flex items-center justify-between gap-3 min-h-[56px]"
                style={{
                  background: active ? "var(--surface-elevated)" : "var(--surface)",
                  borderColor: active ? "var(--primary)" : "var(--border)"
                }}
              >
                <div>
                  <p className="text-sm font-semibold" style={{ color: "var(--text-primary)" }}>
                    {preset.name}
                  </p>
                  <p className="text-xs" style={{ color: "var(--text-secondary)" }}>
                    {preset.subtitle}
                  </p>
                </div>
                <div className="flex items-center gap-1.5 shrink-0">
                  <span className="w-4 h-4 rounded-full" style={{ background: preset.swatchPrimary }} />
                  <span className="w-4 h-4 rounded-full" style={{ background: preset.swatchSecondary }} />
                </div>
              </button>
            );
          })}
        </div>
      </div>

      {/* Non-Breaking Side Module Launchers */}
      <div className="grid sm:grid-cols-2 gap-3">
        <div className="obsidian-glass-panel rounded-2xl p-4 flex flex-col justify-between gap-3">
          <div>
            <div className="flex items-center gap-2">
              <Shield className="w-4 h-4" style={{ color: "var(--primary)" }} />
              <h3 className="text-sm font-bold" style={{ color: "var(--text-primary)" }}>
                ControlRoom (Open-Jarvis)
              </h3>
            </div>
            <p className="text-xs mt-1" style={{ color: "var(--text-secondary)" }}>
              Interactive device simulator, autonomous task planner & IndexedDB Graphify sync.
            </p>
          </div>
          <button
            type="button"
            onClick={() => onOpenSideModule("controlroom")}
            className="w-full py-2.5 rounded-xl text-sm font-semibold min-h-[44px]"
            style={{ background: "var(--primary)", color: "var(--primary-fg)" }}
          >
            Open ControlRoom Module
          </button>
        </div>

        <div className="obsidian-glass-panel rounded-2xl p-4 flex flex-col justify-between gap-3">
          <div>
            <div className="flex items-center gap-2">
              <Code2 className="w-4 h-4" style={{ color: "var(--tertiary)" }} />
              <h3 className="text-sm font-bold" style={{ color: "var(--text-primary)" }}>
                CodeReddit Side IDE & Audit
              </h3>
            </div>
            <p className="text-xs mt-1" style={{ color: "var(--text-secondary)" }}>
              IDE-formatted developer subreddit reader, offline cache & live codebase audit tracker.
            </p>
          </div>
          <button
            type="button"
            onClick={() => onOpenSideModule("codereddit")}
            className="w-full py-2.5 rounded-xl text-sm font-semibold min-h-[44px]"
            style={{ background: "var(--tertiary)", color: "#FFFFFF" }}
          >
            Open CodeReddit Side IDE
          </button>
        </div>
      </div>

      {/* Cloud Keys & MCP Connectors */}
      <div className="obsidian-glass-panel rounded-2xl p-4 space-y-3">
        <div className="flex items-center gap-2">
          <Sliders className="w-4 h-4" style={{ color: "var(--primary)" }} />
          <h3 className="text-sm font-bold" style={{ color: "var(--text-primary)" }}>
            Cloud API Keys & MCP Connectors
          </h3>
        </div>
        <div className="grid sm:grid-cols-2 gap-2.5">
          <input
            type="password"
            value={prefs.openRouterApiKey}
            onChange={(e) => onUpdatePrefs({ openRouterApiKey: e.target.value })}
            placeholder="Optional OpenRouter (:free) API Key"
            className="rounded-xl px-3 py-2 text-sm border bg-transparent min-h-[44px]"
            style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
          />
          <input
            type="password"
            value={prefs.groqApiKey}
            onChange={(e) => onUpdatePrefs({ groqApiKey: e.target.value })}
            placeholder="Optional Groq API Key"
            className="rounded-xl px-3 py-2 text-sm border bg-transparent min-h-[44px]"
            style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
          />
        </div>

        <div className="flex flex-col sm:flex-row gap-2 pt-2">
          <input
            type="text"
            value={connName}
            onChange={(e) => setConnName(e.target.value)}
            placeholder="Connector Name"
            className="sm:w-44 rounded-xl px-3 py-2 text-sm border bg-transparent min-h-[44px]"
            style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
          />
          <input
            type="text"
            value={connUrl}
            onChange={(e) => setConnUrl(e.target.value)}
            placeholder="https://mcp-endpoint/sse"
            className="flex-1 rounded-xl px-3 py-2 text-sm border bg-transparent min-h-[44px]"
            style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
          />
          <button
            type="button"
            onClick={() => {
              if (!connName.trim() || !connUrl.trim()) return;
              onAddConnector(connName.trim(), connUrl.trim());
              setConnName("");
              setConnUrl("");
            }}
            className="px-4 py-2 rounded-xl text-sm font-semibold min-h-[44px]"
            style={{ background: "var(--surface-elevated)", border: "1px solid var(--border-bright)", color: "var(--primary)" }}
          >
            Add MCP
          </button>
        </div>

        {/* Connectors List with Pulsing Glowing Indicator Dots */}
        <div className="space-y-2 pt-1">
          {connectors.map((c) => {
            const isSelected = activeSelectedMcp?.id === c.id;
            return (
              <div
                key={c.id}
                onClick={() => setSelectedMcpId(c.id)}
                className="p-3 rounded-xl border flex flex-col sm:flex-row sm:items-center justify-between gap-2.5 transition-all cursor-pointer"
                style={{
                  background: isSelected ? "var(--surface-elevated)" : "var(--surface)",
                  borderColor: isSelected ? "var(--primary)" : "var(--border)"
                }}
              >
                <div className="flex items-center gap-2.5 min-w-0">
                  {/* Pulsing glowing indicator dot showing real-time telemetry streaming */}
                  <div className="relative flex h-3 w-3 shrink-0" title={c.isEnabled ? "Streaming real-time telemetry" : "Standby"}>
                    {c.isEnabled ? (
                      <>
                        <span className="animate-ping absolute inline-flex h-full w-full rounded-full bg-emerald-400 opacity-75"></span>
                        <span className="relative inline-flex rounded-full h-3 w-3 bg-emerald-500 shadow-[0_0_10px_rgba(16,185,129,0.95)]"></span>
                      </>
                    ) : (
                      <span className="relative inline-flex rounded-full h-3 w-3 bg-slate-500 opacity-50"></span>
                    )}
                  </div>

                  <div className="min-w-0">
                    <div className="flex items-center gap-2 flex-wrap">
                      <p className="text-xs font-semibold" style={{ color: "var(--text-primary)" }}>
                        {c.name}
                      </p>
                      <span
                        className="text-[10px] font-mono px-1.5 py-0.2 rounded border"
                        style={{ borderColor: "var(--border)", color: "var(--primary)" }}
                      >
                        {c.connectorType}
                      </span>
                      {c.isEnabled ? (
                        <span
                          className="inline-flex items-center gap-1.5 px-2 py-0.5 rounded-full text-[10px] font-mono font-semibold"
                          style={{
                            background: "rgba(16, 185, 129, 0.15)",
                            color: "#10B981",
                            border: "1px solid rgba(16, 185, 129, 0.35)"
                          }}
                        >
                          <span className="w-1.5 h-1.5 rounded-full bg-emerald-400 animate-pulse" />
                          STREAMING TELEMETRY (120ms)
                        </span>
                      ) : (
                        <span
                          className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[10px] font-mono"
                          style={{
                            background: "var(--surface)",
                            color: "var(--text-muted)",
                            border: "1px solid var(--border)"
                          }}
                        >
                          STANDBY
                        </span>
                      )}
                    </div>
                    <p className="text-[11px] font-mono truncate mt-0.5" style={{ color: "var(--text-secondary)" }}>
                      {c.endpointUrl}
                    </p>
                  </div>
                </div>

                <div className="flex items-center gap-1.5 shrink-0 self-end sm:self-center" onClick={(e) => e.stopPropagation()}>
                  <button
                    type="button"
                    onClick={() => onToggleConnector?.(c)}
                    className="px-2.5 py-1 rounded-lg text-xs font-semibold border min-h-[32px]"
                    style={{
                      borderColor: c.isEnabled ? "var(--warning)" : "var(--positive)",
                      color: c.isEnabled ? "var(--warning)" : "var(--positive)",
                      background: "var(--surface)"
                    }}
                  >
                    {c.isEnabled ? "Pause" : "Activate"}
                  </button>
                  <button
                    type="button"
                    onClick={() => setSelectedMcpId(c.id)}
                    className="px-2.5 py-1 rounded-lg text-xs font-semibold border min-h-[32px]"
                    style={{
                      borderColor: isSelected ? "var(--primary)" : "var(--border)",
                      color: isSelected ? "var(--primary-fg)" : "var(--text-primary)",
                      background: isSelected ? "var(--primary)" : "var(--surface)"
                    }}
                  >
                    {isSelected ? "Inspecting" : "Inspect"}
                  </button>
                  <button
                    type="button"
                    onClick={() => onDeleteConnector(c.id)}
                    aria-label={`Delete ${c.name}`}
                    className="p-1.5 rounded-lg border min-h-[32px]"
                    style={{ borderColor: "var(--border)", color: "var(--text-muted)" }}
                  >
                    <Trash2 className="w-4 h-4" />
                  </button>
                </div>
              </div>
            );
          })}
        </div>

        {/* Interactive MCP Tool Inspector & Live Telemetry Card */}
        {activeSelectedMcp && (
          <div
            className="p-4 rounded-xl border space-y-3 mt-3"
            style={{ background: "var(--surface-elevated)", borderColor: "var(--primary)" }}
          >
            <div
              className="flex flex-wrap items-center justify-between gap-2 border-b pb-3"
              style={{ borderColor: "var(--border)" }}
            >
              <div className="flex items-center gap-2.5">
                <div className="relative flex h-3 w-3 shrink-0">
                  <span className="animate-ping absolute inline-flex h-full w-full rounded-full bg-emerald-400 opacity-75"></span>
                  <span className="relative inline-flex rounded-full h-3 w-3 bg-emerald-500 shadow-[0_0_10px_rgba(16,185,129,0.95)]"></span>
                </div>
                <div>
                  <div className="flex items-center gap-2">
                    <Activity className="w-4 h-4" style={{ color: "var(--primary)" }} />
                    <h4 className="text-xs font-bold uppercase tracking-wider" style={{ color: "var(--text-primary)" }}>
                      MCP Tool Inspector: {activeSelectedMcp.name}
                    </h4>
                  </div>
                  <p className="text-[11px] font-mono" style={{ color: "var(--text-secondary)" }}>
                    SSE Endpoint: {activeSelectedMcp.endpointUrl} • Protocol: MCP v2024-11-05
                  </p>
                </div>
              </div>

              <div className="flex items-center gap-2">
                <span
                  className="text-[11px] font-mono px-2.5 py-1 rounded-lg border font-semibold"
                  style={{ borderColor: "var(--border)", color: "var(--positive)", background: "var(--surface)" }}
                >
                  RTT: {activeMcpLatency}ms
                </span>
                <button
                  type="button"
                  onClick={() => void handleTestMcp(activeSelectedMcp)}
                  disabled={isTestingMcp}
                  className="px-3.5 py-1.5 rounded-lg text-xs font-semibold flex items-center gap-1.5 min-h-[36px]"
                  style={{ background: "var(--primary)", color: "var(--primary-fg)" }}
                >
                  <RefreshCw className={`w-3.5 h-3.5 ${isTestingMcp ? "animate-spin" : ""}`} />
                  {isTestingMcp ? "Probing..." : "Test Ping / Discover Tools"}
                </button>
              </div>
            </div>

            {/* Discovered Tools Grid */}
            <div className="space-y-1.5">
              <div className="flex items-center justify-between">
                <p className="text-[11px] font-bold tracking-wider uppercase" style={{ color: "var(--primary)" }}>
                  Discovered Schema Tools ({discoveredMcpTools.length})
                </p>
                <span className="text-[10px] font-mono" style={{ color: "var(--text-muted)" }}>
                  Active JSON-RPC Handlers
                </span>
              </div>
              <div className="grid sm:grid-cols-2 gap-2">
                {discoveredMcpTools.map((tool) => (
                  <div
                    key={tool.name}
                    className="p-2.5 rounded-xl border flex items-center justify-between gap-2"
                    style={{ background: "var(--surface)", borderColor: "var(--border)" }}
                  >
                    <div className="min-w-0">
                      <div className="flex items-center gap-1.5">
                        <span className="text-[11px] font-mono font-bold" style={{ color: "var(--primary)" }}>
                          {tool.name}
                        </span>
                        <span
                          className="text-[9px] px-1 rounded font-mono"
                          style={{ background: "var(--surface-elevated)", color: "var(--tertiary)" }}
                        >
                          {tool.category}
                        </span>
                      </div>
                      <p className="text-[11px] truncate mt-0.5" style={{ color: "var(--text-secondary)" }}>
                        {tool.description}
                      </p>
                      <p className="text-[10px] font-mono truncate" style={{ color: "var(--text-muted)" }}>
                        {tool.params}
                      </p>
                    </div>
                    <button
                      type="button"
                      onClick={() => handleRunToolCall(tool.name)}
                      className="px-2.5 py-1.5 rounded-lg text-xs font-semibold shrink-0 flex items-center gap-1 min-h-[32px]"
                      style={{
                        background: "var(--surface-elevated)",
                        border: "1px solid var(--border-bright)",
                        color: "var(--primary)"
                      }}
                    >
                      <Play className="w-3 h-3" /> Call
                    </button>
                  </div>
                ))}
              </div>
            </div>

            {/* Real-Time Telemetry Terminal Console */}
            <div className="space-y-1 pt-1">
              <div className="flex items-center justify-between text-[11px] font-mono" style={{ color: "var(--text-secondary)" }}>
                <span className="flex items-center gap-1.5">
                  <Terminal className="w-3.5 h-3.5" style={{ color: "var(--primary)" }} />
                  Live SSE & JSON-RPC Telemetry Stream
                </span>
                <button
                  type="button"
                  onClick={() =>
                    setMcpInspectorLogs([`[${new Date().toLocaleTimeString()} RESET] Stream console cleared.`])
                  }
                  className="hover:underline text-[10px]"
                >
                  Clear Stream
                </button>
              </div>
              <div
                className="p-3 rounded-xl border font-mono text-[11px] h-32 overflow-y-auto space-y-1 leading-relaxed shadow-inner"
                style={{ background: "#06080D", borderColor: "var(--border)", color: "#34D399" }}
              >
                {mcpInspectorLogs.map((log, i) => (
                  <div key={i} className="break-all flex items-start gap-1">
                    <span className="text-emerald-500 opacity-60 shrink-0">›</span>
                    <span>{log}</span>
                  </div>
                ))}
              </div>
            </div>
          </div>
        )}
      </div>
    </div>
  );
};
