import React, { useState } from "react";
import {
  Activity,
  LogIn,
  CheckCircle2,
  Cpu,
  Database,
  KeyRound,
  Network,
  Palette,
  Pin,
  Play,
  Plus,
  RefreshCw,
  Shield,
  Sliders,
  Sparkles,
  Square,
  Terminal,
  Trash2,
  Volume2
} from "lucide-react";
import {
  FREE_OPEN_MODELS,
  RECOMMENDED_CONNECTORS,
  THEME_PRESETS,
  UNIVERSAL_API_PROVIDERS,
  type AiSessionMemory,
  type AppPreferences,
  type CustomCrewPersona,
  type McpConnector,
  type MemoryFact,
  type NavRoute,
  type ThemePresetId,
  type UniversalProviderId
} from "../types/models";
import type { OllamaModelTag } from "../services/aiRouter";
import type { BrowserVoiceOption } from "../services/webSpeechAndCam";
import {
  AudioSettingsCard,
  CustomPersonaBuilderCard,
  WorkspaceExportCard
} from "./WorkspacePanels";

export const ModelsView: React.FC<{
  prefs: AppPreferences;
  discoveredModels: OllamaModelTag[];
  isScanning: boolean;
  onScanOllama: () => void;
  onSelectModel: (name: string) => void;
  onToggleOffline: (offline: boolean) => void;
  onUpdatePrefs: (patch: Partial<AppPreferences>) => void;
  onOpenTerminal: () => void;
}> = ({
  prefs,
  discoveredModels,
  isScanning,
  onScanOllama,
  onSelectModel,
  onToggleOffline,
  onUpdatePrefs,
  onOpenTerminal
}) => {
  const defaultCatalog = [
    "qwen2.5:latest",
    "llama3.2:latest",
    "mistral:latest",
    "deepseek-r1:latest",
    "llama3.1:latest",
    "phi3:latest",
    "dolphin-mistral:latest",
    "dolphin-llama3:latest",
    "nous-hermes2:latest"
  ];

  return (
    <div className="max-w-6xl mx-auto w-full p-3 sm:p-4 lg:p-6 space-y-4 overflow-y-auto h-full">
      <div className="obsidian-glass-panel rounded-2xl p-4 space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h2 className="text-base font-bold" style={{ color: "var(--text-primary)" }}>
              AI Models & Local Server Connection
            </h2>
            <p className="text-xs" style={{ color: "var(--text-secondary)" }}>
              Android runs embedded ARM64 llama.cpp offline without Ollama or Termux. On web, connect optional remote Ollama, llama-server, or drop-in API providers.
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={onOpenTerminal}
              className="px-3.5 py-2 rounded-xl text-xs font-semibold border flex items-center gap-1.5 min-h-[44px]"
              style={{ borderColor: "var(--border)", color: "var(--primary)", background: "var(--surface-elevated)" }}
            >
              <Terminal className="w-3.5 h-3.5" /> Terminal
            </button>
            <button
              type="button"
              onClick={onScanOllama}
              disabled={isScanning}
              className="px-4 py-2 rounded-xl text-xs font-semibold flex items-center gap-1.5 min-h-[44px]"
              style={{ background: "var(--primary)", color: "var(--primary-fg)" }}
            >
              <RefreshCw className={`w-3.5 h-3.5 ${isScanning ? "animate-spin" : ""}`} />
              {isScanning ? "Scanning..." : "Scan Host"}
            </button>
          </div>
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
            {prefs.forceOfflineMode ? "Offline Only" : "Online Auto-Route"}
          </button>
        </div>
      </div>

      <div className="obsidian-glass-panel rounded-2xl p-4 space-y-2.5">
        <div>
          <h3 className="text-xs font-bold uppercase tracking-wider" style={{ color: "var(--primary)" }}>
            Free Uncensored & Open-Weight Cloud Models
          </h3>
          <p className="text-[11px] mt-0.5" style={{ color: "var(--text-secondary)" }}>
            Every model runs wrapped with our unified iEnigma AI System Instructions prompt. Zero-key models work immediately; OpenRouter :free models use your optional free OpenRouter key.
          </p>
        </div>
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-2.5">
          {FREE_OPEN_MODELS.map((m) => {
            const active = prefs.selectedModelId === m.id;
            return (
              <button
                key={m.id}
                type="button"
                onClick={() => onSelectModel(m.id)}
                className="p-3 rounded-xl border text-left flex items-center justify-between gap-2 min-h-[52px]"
                style={{
                  background: active ? "var(--surface-elevated)" : "var(--surface)",
                  borderColor: active ? "var(--primary)" : "var(--border)"
                }}
              >
                <div className="min-w-0">
                  <p className="text-sm font-semibold truncate" style={{ color: "var(--text-primary)" }}>
                    {m.title}
                  </p>
                  <p className="text-[11px] truncate" style={{ color: "var(--text-secondary)" }}>
                    {m.badge}
                  </p>
                </div>
                {active ? (
                  <CheckCircle2 className="w-4 h-4 shrink-0" style={{ color: "var(--positive)" }} />
                ) : (
                  <Sparkles className="w-4 h-4 shrink-0" style={{ color: "var(--primary)" }} />
                )}
              </button>
            );
          })}
        </div>
      </div>

      <div className="obsidian-glass-panel rounded-2xl p-4 space-y-2.5">
        <h3 className="text-xs font-bold uppercase tracking-wider" style={{ color: "var(--primary)" }}>
          Available Models ({discoveredModels.length > 0 ? `${discoveredModels.length} live` : "Presets"})
        </h3>
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-2.5">
          {(discoveredModels.length > 0
            ? discoveredModels
            : defaultCatalog.map((name) => ({ name, sizeLabel: "Preset" }))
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
  onAddFact: (category: string, title: string, content: string) => void;
  onTogglePinFact: (fact: MemoryFact) => void;
  onDeleteFact: (id: number) => void;
  onDeleteSession: (id: number) => void;
}> = ({
  facts,
  sessions,
  onAddFact,
  onTogglePinFact,
  onDeleteFact,
  onDeleteSession
}) => {
  const [title, setTitle] = useState("");
  const [content, setContent] = useState("");

  return (
    <div className="max-w-6xl mx-auto w-full p-3 sm:p-4 lg:p-6 overflow-y-auto h-full">
      <div className="grid grid-cols-1 lg:grid-cols-[1.2fr_0.8fr] gap-4 items-start">
        <div className="obsidian-glass-panel rounded-2xl p-4 space-y-3">
          <div className="flex items-center gap-2">
            <Database className="w-4 h-4" style={{ color: "var(--primary)" }} />
            <div>
              <h2 className="text-base font-bold" style={{ color: "var(--text-primary)" }}>
                Personal Memory & Knowledge ({facts.length})
              </h2>
              <p className="text-xs" style={{ color: "var(--text-secondary)" }}>
                Isolated per profile — starts as a clean slate and grows organically from your conversations.
              </p>
            </div>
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
              placeholder="Title or topic"
              className="rounded-xl px-3 py-2 text-sm border bg-transparent min-h-[44px]"
              style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
            />
            <input
              type="text"
              value={content}
              onChange={(e) => setContent(e.target.value)}
              placeholder="What should Icynigma remember?"
              className="rounded-xl px-3 py-2 text-sm border bg-transparent min-h-[44px]"
              style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
            />
            <button
              type="submit"
              className="rounded-xl px-4 py-2 text-sm font-semibold flex items-center justify-center gap-1 min-h-[44px]"
              style={{ background: "var(--primary)", color: "var(--primary-fg)" }}
            >
              <Plus className="w-4 h-4" /> Remember
            </button>
          </form>

          {facts.length === 0 ? (
            <div
              className="p-4 rounded-xl border text-center space-y-1"
              style={{ background: "var(--surface-elevated)", borderColor: "var(--border)" }}
            >
              <p className="text-sm font-semibold" style={{ color: "var(--text-primary)" }}>
                Clean Slate Memory
              </p>
              <p className="text-xs" style={{ color: "var(--text-secondary)" }}>
                No pre-loaded memories yet. Chat naturally or add preferences above so Icynigma can adapt to you.
              </p>
            </div>
          ) : (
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
                      className="p-2.5 rounded-lg min-w-[44px] min-h-[44px] flex items-center justify-center"
                      style={{ color: f.isPinned ? "var(--primary)" : "var(--text-muted)" }}
                    >
                      <Pin className="w-4 h-4" />
                    </button>
                    <button
                      type="button"
                      onClick={() => onDeleteFact(f.id)}
                      aria-label="Delete fact"
                      className="p-2.5 rounded-lg min-w-[44px] min-h-[44px] flex items-center justify-center"
                      style={{ color: "var(--text-muted)" }}
                    >
                      <Trash2 className="w-4 h-4" />
                    </button>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>

        {/* Learned Session Memories */}
        <div className="obsidian-glass-panel rounded-2xl p-4 space-y-2.5">
          <h3 className="text-xs font-bold uppercase tracking-wider" style={{ color: "var(--primary)" }}>
            Conversation Context Memories ({sessions.length})
          </h3>
          {sessions.length === 0 ? (
            <p className="text-xs" style={{ color: "var(--text-secondary)" }}>
              Session insights appear automatically as you talk with Icynigma.
            </p>
          ) : (
            <div className="space-y-2">
              {sessions.map((s) => (
                <div
                  key={s.id}
                  className="p-3 rounded-xl border flex items-start justify-between gap-3"
                  style={{ background: "var(--surface-elevated)", borderColor: "var(--border)" }}
                >
                  <div className="min-w-0">
                    <p className="text-xs font-mono" style={{ color: "var(--primary)" }}>
                      {s.memoryKey}
                    </p>
                    <p className="text-xs mt-1 break-words" style={{ color: "var(--text-primary)" }}>
                      {s.summary}
                    </p>
                  </div>
                  <button
                    type="button"
                    onClick={() => onDeleteSession(s.id)}
                    aria-label="Delete session memory"
                    className="p-2.5 rounded-lg min-w-[44px] min-h-[44px] flex items-center justify-center shrink-0"
                    style={{ color: "var(--text-muted)" }}
                  >
                    <Trash2 className="w-4 h-4" />
                  </button>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>
    </div>
  );
};

export const SettingsView: React.FC<{
  prefs: AppPreferences;
  connectors: McpConnector[];
  availableVoices?: BrowserVoiceOption[];
  isSpeakingTts?: boolean;
  onSelectTheme: (id: ThemePresetId) => void;
  onUpdatePrefs: (patch: Partial<AppPreferences>) => void;
  onTestTts?: () => void;
  onStopTts?: () => void;
  onAddConnector: (name: string, url: string) => void;
  onDeleteConnector: (id: number) => void;
  onToggleConnector?: (connector: McpConnector) => void;
  onUpdateConnector?: (connector: McpConnector) => void;
  onOpenSideModule: (route: NavRoute) => void;
  onPreviewSfx?: () => void;
  onSaveCustomPersona?: (persona: CustomCrewPersona) => void;
  onDeleteCustomPersona?: (id: string) => void;
  onSelectCustomPersona?: (id?: string) => void;
  onExportWorkspaceJson?: () => void;
  threadsCount?: number;
  memoriesCount?: number;
  lastExportStatus?: string | null;
}> = ({
  prefs,
  connectors,
  availableVoices = [],
  isSpeakingTts = false,
  onSelectTheme,
  onUpdatePrefs,
  onTestTts,
  onStopTts,
  onAddConnector,
  onDeleteConnector,
  onToggleConnector,
  onOpenSideModule,
  onPreviewSfx,
  onSaveCustomPersona,
  onDeleteCustomPersona,
  onSelectCustomPersona,
  onExportWorkspaceJson,
  threadsCount = 0,
  memoriesCount = 0,
  lastExportStatus = null
}) => {
  const [connName, setConnName] = useState("");
  const [connUrl, setConnUrl] = useState("");
  const [selectedMcpId, setSelectedMcpId] = useState<number | null>(null);
  const [isTestingMcp, setIsTestingMcp] = useState(false);
  const [activeMcpLatency, setActiveMcpLatency] = useState<number>(28);
  const [mcpInspectorLogs, setMcpInspectorLogs] = useState<string[]>([
    "MCP client ready."
  ]);

  const [profileInput, setProfileInput] = useState(prefs.activeAccountHandle || "guest");

  const activeSelectedMcp =
    connectors.find((c) => c.id === selectedMcpId) ??
    connectors.find((c) => c.isEnabled) ??
    connectors[0];

  const handleTestMcp = async (conn: McpConnector) => {
    setIsTestingMcp(true);
    const ts = new Date().toLocaleTimeString();
    const startTime = performance.now();
    let reachable = false;
    try {
      const controller = new AbortController();
      const t = setTimeout(() => controller.abort(), 1800);
      const res = await fetch(conn.endpointUrl, { method: "HEAD", signal: controller.signal });
      clearTimeout(t);
      reachable = res.ok;
    } catch {
      reachable = false;
    }
    const elapsed = Math.max(12, Math.round(performance.now() - startTime));
    setActiveMcpLatency(elapsed);

    setMcpInspectorLogs((prev) => [
      ...prev.slice(-20),
      reachable
        ? `[${ts}] ${conn.name}: Connected (${elapsed}ms)`
        : `[${ts}] ${conn.name}: ICynigma cannot reach this endpoint right now.`
    ]);
    setIsTestingMcp(false);
  };

  const handleApplyRecommendation = (rec: (typeof RECOMMENDED_CONNECTORS)[number]) => {
    if (rec.endpointUrl.includes("11434")) {
      onUpdatePrefs({ ollamaBaseUrl: "http://127.0.0.1:11434" });
    } else if (rec.endpointUrl.includes("8080")) {
      onUpdatePrefs({
        activeUniversalProvider: "custom",
        customApiBaseUrl: rec.endpointUrl,
        customApiModel: "local-gguf"
      });
    } else {
      onAddConnector(rec.name, rec.endpointUrl);
    }
  };

  return (
    <div className="max-w-6xl mx-auto w-full p-3 sm:p-4 lg:p-6 space-y-4 overflow-y-auto h-full">
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4 items-start">
        {/* Personal Profile Switch (Clean Slate Per User) */}
        <div className="obsidian-glass-panel rounded-2xl p-4 space-y-3 h-full">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div>
              <h2 className="text-base font-bold" style={{ color: "var(--text-primary)" }}>
                Personal Profile & Workspace
              </h2>
              <p className="text-xs" style={{ color: "var(--text-secondary)" }}>
                Each profile keeps its own private memory, preferences, and conversations.
              </p>
            </div>
            <div className="flex flex-wrap gap-2">
              <button
                type="button"
                onClick={() => onOpenSideModule("workflows")}
                className="px-3.5 py-2 rounded-xl text-xs font-semibold flex items-center gap-1.5 min-h-[44px] border"
                style={{ background: "var(--surface-elevated)", borderColor: "var(--border-bright)", color: "var(--primary)" }}
              >
                <Network className="w-3.5 h-3.5" /> Workflows
              </button>
              <button
                type="button"
                onClick={() => onOpenSideModule("login")}
                className="px-3.5 py-2 rounded-xl text-xs font-semibold flex items-center gap-1.5 min-h-[44px] border"
                style={{ background: "var(--surface-elevated)", borderColor: "var(--border-bright)", color: "var(--primary)" }}
                data-testid="open-login-portal"
              >
                <LogIn className="w-3.5 h-3.5" /> Account
              </button>
              <button
                type="button"
                onClick={() => onOpenSideModule("terminal")}
                className="px-3.5 py-2 rounded-xl text-xs font-semibold flex items-center gap-1.5 min-h-[44px]"
                style={{ background: "var(--primary)", color: "var(--primary-fg)" }}
              >
                <Terminal className="w-3.5 h-3.5" /> Linux Terminal
              </button>
            </div>
          </div>

          <form
            onSubmit={(e) => {
              e.preventDefault();
              onUpdatePrefs({ activeAccountHandle: profileInput.trim().toLowerCase() || "guest" });
            }}
            className="flex flex-col sm:flex-row gap-2"
          >
            <input
              type="text"
              value={profileInput}
              onChange={(e) => setProfileInput(e.target.value)}
              placeholder="Profile name (e.g. guest, alex)"
              className="flex-1 rounded-xl px-3 py-2 text-sm border bg-transparent min-h-[44px]"
              style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
            />
            <button
              type="submit"
              className="px-4 py-2 rounded-xl text-xs font-semibold border min-h-[44px]"
              style={{ borderColor: "var(--border-bright)", color: "var(--primary)", background: "var(--surface-elevated)" }}
            >
              Switch Profile
            </button>
          </form>
        </div>

        {/* Appearance & Themes */}
        <div className="obsidian-glass-panel rounded-2xl p-4 space-y-3">
          <div className="flex items-center gap-2">
            <Palette className="w-4 h-4" style={{ color: "var(--primary)" }} />
            <h2 className="text-base font-bold" style={{ color: "var(--text-primary)" }}>
              Appearance & Glass Themes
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
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4 items-start">
        {/* Speech Synthesis & Voice Picker */}
        <div className="obsidian-glass-panel rounded-2xl p-4 space-y-3.5">
          <div className="flex items-center justify-between gap-2">
            <div className="flex items-center gap-2">
              <Volume2 className="w-4 h-4" style={{ color: "var(--primary)" }} />
              <div>
                <h3 className="text-sm font-bold" style={{ color: "var(--text-primary)" }}>
                  Speech Synthesis & Voice
                </h3>
                <p className="text-[11px]" style={{ color: "var(--text-secondary)" }}>
                  Tune Web Speech API rate, pitch, and system voice
                </p>
              </div>
            </div>
            <button
              type="button"
              onClick={() =>
                onUpdatePrefs({
                  ttsSpeechRate: 1.0,
                  ttsPitch: 1.0,
                  ttsVoiceURI: ""
                })
              }
              className="px-3 py-1.5 rounded-xl text-xs font-semibold border min-h-[40px]"
              style={{ borderColor: "var(--border)", color: "var(--primary)", background: "var(--surface-elevated)" }}
            >
              Reset 1.0x
            </button>
          </div>

          <div className="space-y-1">
            <div className="flex items-center justify-between text-xs font-semibold" style={{ color: "var(--text-primary)" }}>
              <label htmlFor="tts-rate-slider">Speech Rate</label>
              <span className="font-mono" style={{ color: "var(--primary)" }}>
                {prefs.ttsSpeechRate.toFixed(2)}x
              </span>
            </div>
            <input
              id="tts-rate-slider"
              type="range"
              min={0.6}
              max={2.0}
              step={0.05}
              value={prefs.ttsSpeechRate}
              onChange={(e) => onUpdatePrefs({ ttsSpeechRate: Number(e.target.value) })}
              className="w-full accent-[var(--primary)] cursor-pointer min-h-[36px]"
            />
          </div>

          <div className="space-y-1">
            <div className="flex items-center justify-between text-xs font-semibold" style={{ color: "var(--text-primary)" }}>
              <label htmlFor="tts-pitch-slider">Voice Pitch</label>
              <span className="font-mono" style={{ color: "var(--primary)" }}>
                {prefs.ttsPitch.toFixed(2)}x
              </span>
            </div>
            <input
              id="tts-pitch-slider"
              type="range"
              min={0.7}
              max={1.4}
              step={0.05}
              value={prefs.ttsPitch}
              onChange={(e) => onUpdatePrefs({ ttsPitch: Number(e.target.value) })}
              className="w-full accent-[var(--primary)] cursor-pointer min-h-[36px]"
            />
          </div>

          <div className="space-y-1">
            <label htmlFor="tts-voice-picker" className="text-xs font-semibold block" style={{ color: "var(--text-primary)" }}>
              Voice Picker
            </label>
            <select
              id="tts-voice-picker"
              value={prefs.ttsVoiceURI}
              onChange={(e) => onUpdatePrefs({ ttsVoiceURI: e.target.value })}
              className="w-full rounded-xl px-3 py-2 text-sm border bg-transparent min-h-[44px]"
              style={{
                borderColor: "var(--border)",
                color: "var(--text-primary)",
                background: "var(--surface-elevated)"
              }}
            >
              <option value="">System Default Voice</option>
              {availableVoices.map((v) => (
                <option key={v.voiceURI} value={v.voiceURI}>
                  {v.label}
                </option>
              ))}
            </select>
          </div>

          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              onClick={() => (isSpeakingTts ? onStopTts?.() : onTestTts?.())}
              className="flex-1 px-4 py-2.5 rounded-xl text-xs font-semibold flex items-center justify-center gap-2 min-h-[48px]"
              style={{
                background: isSpeakingTts ? "var(--secondary)" : "var(--primary)",
                color: isSpeakingTts ? "#FFFFFF" : "var(--primary-fg)"
              }}
            >
              {isSpeakingTts ? <Square className="w-3.5 h-3.5" /> : <Volume2 className="w-4 h-4" />}
              {isSpeakingTts ? "Stop Voice" : "Test Voice"}
            </button>
          </div>
        </div>

        {/* Live Voice, Subtitles & Privacy Toggles */}
        <div className="obsidian-glass-panel rounded-2xl p-4 space-y-3">
          <h3 className="text-sm font-bold" style={{ color: "var(--text-primary)" }}>
            Voice, Subtitles & Network Preferences
          </h3>
          <div className="grid sm:grid-cols-2 gap-2.5">
            <label
              className="p-3 rounded-xl border flex items-center justify-between gap-3 cursor-pointer min-h-[48px]"
              style={{ background: "var(--surface-elevated)", borderColor: "var(--border)" }}
            >
              <div>
                <p className="text-xs font-semibold" style={{ color: "var(--text-primary)" }}>
                  Auto-Speak Chat Replies
                </p>
                <p className="text-[11px]" style={{ color: "var(--text-secondary)" }}>
                  Read new chat replies aloud
                </p>
              </div>
              <input
                type="checkbox"
                checked={prefs.chatAutoSpeak}
                onChange={(e) => onUpdatePrefs({ chatAutoSpeak: e.target.checked })}
              />
            </label>

            <label
              className="p-3 rounded-xl border flex items-center justify-between gap-3 cursor-pointer min-h-[48px]"
              style={{ background: "var(--surface-elevated)", borderColor: "var(--border)" }}
            >
              <div>
                <p className="text-xs font-semibold" style={{ color: "var(--text-primary)" }}>
                  Auto-Speak Live Turns
                </p>
                <p className="text-[11px]" style={{ color: "var(--text-secondary)" }}>
                  Speak responses in Live mode
                </p>
              </div>
              <input
                type="checkbox"
                checked={prefs.voiceAutoSpeak}
                onChange={(e) => onUpdatePrefs({ voiceAutoSpeak: e.target.checked })}
              />
            </label>

            <label
              className="p-3 rounded-xl border flex items-center justify-between gap-3 cursor-pointer min-h-[48px]"
              style={{ background: "var(--surface-elevated)", borderColor: "var(--border)" }}
            >
              <div>
                <p className="text-xs font-semibold" style={{ color: "var(--text-primary)" }}>
                  Live Chat Subtitles
                </p>
                <p className="text-[11px]" style={{ color: "var(--text-secondary)" }}>
                  Off by default for natural voice
                </p>
              </div>
              <input
                type="checkbox"
                checked={prefs.liveSubtitlesEnabled}
                onChange={(e) => onUpdatePrefs({ liveSubtitlesEnabled: e.target.checked })}
              />
            </label>

            <label
              className="p-3 rounded-xl border flex items-center justify-between gap-3 cursor-pointer min-h-[48px]"
              style={{ background: "var(--surface-elevated)", borderColor: "var(--border)" }}
            >
              <div>
                <p className="text-xs font-semibold" style={{ color: "var(--text-primary)" }}>
                  UI Sound Effects
                </p>
                <p className="text-[11px]" style={{ color: "var(--text-secondary)" }}>
                  Subtle chimes switching views
                </p>
              </div>
              <input
                type="checkbox"
                checked={prefs.soundEffectsEnabled}
                onChange={(e) => onUpdatePrefs({ soundEffectsEnabled: e.target.checked })}
              />
            </label>

            <label
              className="p-3 rounded-xl border flex items-center justify-between gap-3 cursor-pointer min-h-[48px] sm:col-span-2"
              style={{ background: "var(--surface-elevated)", borderColor: "var(--border)" }}
            >
              <div className="flex items-center gap-2">
                <Shield className="w-4 h-4 shrink-0" style={{ color: prefs.torRoutingEnabled ? "var(--positive)" : "var(--text-muted)" }} />
                <div>
                  <p className="text-xs font-semibold" style={{ color: "var(--text-primary)" }}>
                    Tor SOCKS5 Routing
                  </p>
                  <p className="text-[11px]" style={{ color: "var(--text-secondary)" }}>
                    Route via local Tor proxy when active in Terminal
                  </p>
                </div>
              </div>
              <input
                type="checkbox"
                checked={prefs.torRoutingEnabled}
                onChange={(e) => onUpdatePrefs({ torRoutingEnabled: e.target.checked })}
              />
            </label>
          </div>
        </div>
      </div>

      {/* Audio & Sound Effects Panel */}
      <AudioSettingsCard
        prefs={prefs}
        onUpdatePrefs={onUpdatePrefs}
        onPreviewSfx={() => onPreviewSfx?.()}
      />

      {/* Custom Crew Persona Builder */}
      <CustomPersonaBuilderCard
        personas={prefs.customCrewPersonas}
        activePersonaId={prefs.activeCustomPersonaId}
        onSavePersona={(persona) => onSaveCustomPersona?.(persona)}
        onDeletePersona={(id) => onDeleteCustomPersona?.(id)}
        onSelectPersona={(id) => onSelectCustomPersona?.(id)}
      />

      {/* Workspace Backup & Export */}
      <WorkspaceExportCard
        threadsCount={threadsCount}
        memoriesCount={memoriesCount}
        personasCount={prefs.customCrewPersonas.length}
        connectorsCount={connectors.length}
        lastExportStatus={lastExportStatus}
        onExportJson={() => onExportWorkspaceJson?.()}
      />

      {/* Universal Drop-In API Hub */}
      <div className="obsidian-glass-panel rounded-2xl p-4 space-y-3">
        <div className="flex items-center gap-2">
          <KeyRound className="w-4 h-4" style={{ color: "var(--primary)" }} />
          <div>
            <h3 className="text-sm font-bold" style={{ color: "var(--text-primary)" }}>
              Drop-In API Provider Hub
            </h3>
            <p className="text-xs" style={{ color: "var(--text-secondary)" }}>
              Drop in your key from Google AI Studio, ChatGPT, Claude, Claude Code, Open Code, Mistral, DeepSeek, Hugging Face, OpenRouter, or any custom endpoint.
            </p>
          </div>
        </div>

        <div className="flex flex-wrap gap-1.5">
          {(["auto", ...UNIVERSAL_API_PROVIDERS.map((p) => p.id)] as UniversalProviderId[]).map((pid) => {
            const active = prefs.activeUniversalProvider === pid;
            const label = pid === "auto" ? "Auto Cascade" : UNIVERSAL_API_PROVIDERS.find((p) => p.id === pid)?.label ?? pid;
            return (
              <button
                key={pid}
                type="button"
                onClick={() => onUpdatePrefs({ activeUniversalProvider: pid })}
                className="px-3 py-1.5 rounded-full text-xs font-semibold border"
                style={{
                  background: active ? "var(--primary)" : "var(--surface)",
                  color: active ? "var(--primary-fg)" : "var(--text-primary)",
                  borderColor: active ? "var(--primary)" : "var(--border)"
                }}
              >
                {label}
              </button>
            );
          })}
        </div>

        <div className="grid sm:grid-cols-2 gap-2.5">
          <input
            type="password"
            value={prefs.googleAiStudioApiKey}
            onChange={(e) => onUpdatePrefs({ googleAiStudioApiKey: e.target.value })}
            placeholder="Google AI Studio / Gemini API Key"
            className="rounded-xl px-3 py-2 text-xs border bg-transparent min-h-[42px]"
            style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
          />
          <input
            type="password"
            value={prefs.openAiApiKey}
            onChange={(e) => onUpdatePrefs({ openAiApiKey: e.target.value })}
            placeholder="ChatGPT / OpenAI API Key"
            className="rounded-xl px-3 py-2 text-xs border bg-transparent min-h-[42px]"
            style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
          />
          <input
            type="password"
            value={prefs.claudeApiKey}
            onChange={(e) => onUpdatePrefs({ claudeApiKey: e.target.value })}
            placeholder="Claude & Claude Code API Key"
            className="rounded-xl px-3 py-2 text-xs border bg-transparent min-h-[42px]"
            style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
          />
          <input
            type="password"
            value={prefs.openCodeApiKey}
            onChange={(e) => onUpdatePrefs({ openCodeApiKey: e.target.value })}
            placeholder="Open Code API Key"
            className="rounded-xl px-3 py-2 text-xs border bg-transparent min-h-[42px]"
            style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
          />
          <input
            type="password"
            value={prefs.mistralApiKey}
            onChange={(e) => onUpdatePrefs({ mistralApiKey: e.target.value })}
            placeholder="Mistral API Key"
            className="rounded-xl px-3 py-2 text-xs border bg-transparent min-h-[42px]"
            style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
          />
          <input
            type="password"
            value={prefs.deepSeekApiKey}
            onChange={(e) => onUpdatePrefs({ deepSeekApiKey: e.target.value })}
            placeholder="DeepSeek API Key"
            className="rounded-xl px-3 py-2 text-xs border bg-transparent min-h-[42px]"
            style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
          />
          <input
            type="password"
            value={prefs.huggingFaceApiKey}
            onChange={(e) => onUpdatePrefs({ huggingFaceApiKey: e.target.value })}
            placeholder="Hugging Face Token"
            className="rounded-xl px-3 py-2 text-xs border bg-transparent min-h-[42px]"
            style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
          />
          <input
            type="password"
            value={prefs.openRouterApiKey}
            onChange={(e) => onUpdatePrefs({ openRouterApiKey: e.target.value })}
            placeholder="OpenRouter API Key (workers & :free)"
            className="rounded-xl px-3 py-2 text-xs border bg-transparent min-h-[42px]"
            style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
          />
          <input
            type="password"
            value={prefs.groqApiKey}
            onChange={(e) => onUpdatePrefs({ groqApiKey: e.target.value })}
            placeholder="Groq Cloud API Key"
            className="rounded-xl px-3 py-2 text-xs border bg-transparent min-h-[42px]"
            style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
          />
          <input
            type="text"
            value={prefs.customApiBaseUrl}
            onChange={(e) => onUpdatePrefs({ customApiBaseUrl: e.target.value })}
            placeholder="Custom API / llama-server Base URL (e.g. http://127.0.0.1:8080/v1)"
            className="rounded-xl px-3 py-2 text-xs border bg-transparent min-h-[42px]"
            style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
          />
          <input
            type="password"
            value={prefs.customApiKey}
            onChange={(e) => onUpdatePrefs({ customApiKey: e.target.value })}
            placeholder="Custom API Bearer Key (optional)"
            className="rounded-xl px-3 py-2 text-xs border bg-transparent min-h-[42px]"
            style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
          />
          <input
            type="text"
            value={prefs.customApiModel}
            onChange={(e) => onUpdatePrefs({ customApiModel: e.target.value })}
            placeholder="Custom Model ID (optional)"
            className="rounded-xl px-3 py-2 text-xs border bg-transparent min-h-[42px]"
            style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
          />
        </div>
      </div>

      {/* Recommended APIs, MCPs, Skills & Tools */}
      <div className="obsidian-glass-panel rounded-2xl p-4 space-y-3">
        <div className="flex items-center gap-2">
          <Sparkles className="w-4 h-4" style={{ color: "var(--primary)" }} />
          <div>
            <h3 className="text-sm font-bold" style={{ color: "var(--text-primary)" }}>
              Recommended APIs, MCPs, Skills & Tools
            </h3>
            <p className="text-xs" style={{ color: "var(--text-secondary)" }}>
              One-tap presets to give your companion web search, local inference, documentation lookup, and structured reasoning.
            </p>
          </div>
        </div>
        <div className="grid sm:grid-cols-2 gap-2.5">
          {RECOMMENDED_CONNECTORS.map((rec) => (
            <div
              key={rec.name}
              className="p-3 rounded-xl border flex flex-col justify-between gap-2"
              style={{ background: "var(--surface-elevated)", borderColor: "var(--border)" }}
            >
              <div>
                <div className="flex items-center justify-between gap-2">
                  <p className="text-xs font-bold" style={{ color: "var(--text-primary)" }}>
                    {rec.name}
                  </p>
                  <span
                    className="text-[10px] font-mono px-1.5 py-0.5 rounded"
                    style={{ background: "var(--surface)", color: "var(--primary)" }}
                  >
                    {rec.category}
                  </span>
                </div>
                <p className="text-[11px] mt-1" style={{ color: "var(--text-secondary)" }}>
                  {rec.description}
                </p>
              </div>
              <button
                type="button"
                onClick={() => handleApplyRecommendation(rec)}
                className="self-start px-3 py-1 rounded-lg text-xs font-semibold border"
                style={{ borderColor: "var(--border-bright)", color: "var(--primary)" }}
              >
                + Connect {rec.category}
              </button>
            </div>
          ))}
        </div>
      </div>

      {/* MCP Connectors & Telemetry */}
      <div className="obsidian-glass-panel rounded-2xl p-4 space-y-3">
        <div className="flex items-center gap-2">
          <Sliders className="w-4 h-4" style={{ color: "var(--primary)" }} />
          <h3 className="text-sm font-bold" style={{ color: "var(--text-primary)" }}>
            Custom MCP & Tool Connectors
          </h3>
        </div>

        <div className="flex flex-col sm:flex-row gap-2 pt-1">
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
                  <div className="relative flex h-3 w-3 shrink-0">
                    <span
                      className="relative inline-flex rounded-full h-3 w-3"
                      style={{ background: c.isEnabled ? "#10B981" : "#64748B" }}
                    />
                  </div>
                  <div className="min-w-0">
                    <div className="flex items-center gap-2 flex-wrap">
                      <p className="text-xs font-semibold" style={{ color: "var(--text-primary)" }}>
                        {c.name}
                      </p>
                      <span
                        className="text-[10px] font-mono px-1.5 rounded border"
                        style={{ borderColor: "var(--border)", color: "var(--primary)" }}
                      >
                        {c.connectorType}
                      </span>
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
                    {c.isEnabled ? "Pause" : "Enable"}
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

        {activeSelectedMcp && (
          <div
            className="p-3.5 rounded-xl border space-y-2.5"
            style={{ background: "var(--surface-elevated)", borderColor: "var(--border-bright)" }}
          >
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div className="flex items-center gap-2">
                <Activity className="w-4 h-4" style={{ color: "var(--primary)" }} />
                <span className="text-xs font-bold" style={{ color: "var(--text-primary)" }}>
                  {activeSelectedMcp.name}
                </span>
              </div>
              <div className="flex items-center gap-2">
                <span className="text-[11px] font-mono" style={{ color: "var(--text-secondary)" }}>
                  {activeMcpLatency}ms
                </span>
                <button
                  type="button"
                  onClick={() => void handleTestMcp(activeSelectedMcp)}
                  disabled={isTestingMcp}
                  className="px-3 py-1 rounded-lg text-xs font-semibold flex items-center gap-1.5"
                  style={{ background: "var(--primary)", color: "var(--primary-fg)" }}
                >
                  <Play className="w-3 h-3" /> {isTestingMcp ? "Checking..." : "Test Connection"}
                </button>
              </div>
            </div>
            <div
              className="p-2.5 rounded-lg font-mono text-[11px] h-20 overflow-y-auto space-y-0.5"
              style={{ background: "#06080D", color: "#34D399" }}
            >
              {mcpInspectorLogs.map((log, i) => (
                <div key={i}>{log}</div>
              ))}
            </div>
          </div>
        )}
      </div>
    </div>
  );
};
