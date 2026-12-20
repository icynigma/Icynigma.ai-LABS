import React, { useEffect, useState } from "react";
import { Bot, KeyRound, Plug, RefreshCw, ShieldCheck, Trash2, Volume2, Wrench } from "lucide-react";
import { THEME_PRESETS } from "../core/personas";
import { getSecretsReadiness } from "../core/secrets";
import type {
  AgentProviderMode,
  McpConnector,
  MistralAgentProfile,
  UserProfile
} from "../core/types";
import { CANONICAL_TOOLS } from "../tools/toolRegistry";
import { getAvailableVoices, speakAloud, type VoiceOption } from "../services/voiceService";

export const StudioAndSettingsView: React.FC<{
  profile: UserProfile;
  connectors: McpConnector[];
  mistralAgents: Partial<Record<string, MistralAgentProfile>>;
  isSyncingAgents: boolean;
  syncStatusMessage: string | null;
  onUpdateProfile: (patch: Partial<UserProfile>) => void;
  onBootstrapMistralAgents: () => void;
  onAddConnector: (c: Omit<McpConnector, "id" | "discoveredTools">) => void;
  onToggleConnector: (id: string) => void;
  onDeleteConnector: (id: string) => void;
}> = ({
  profile,
  connectors,
  mistralAgents,
  isSyncingAgents,
  syncStatusMessage,
  onUpdateProfile,
  onBootstrapMistralAgents,
  onAddConnector,
  onToggleConnector,
  onDeleteConnector
}) => {
  const [voices, setVoices] = useState<VoiceOption[]>([]);
  const [connName, setConnName] = useState("");
  const [connUrl, setConnUrl] = useState("");
  const [connType, setConnType] = useState<McpConnector["connectorType"]>("MCP_HTTP");

  useEffect(() => {
    setVoices(getAvailableVoices());
    if (typeof window !== "undefined" && "speechSynthesis" in window) {
      const update = () => setVoices(getAvailableVoices());
      window.speechSynthesis.addEventListener?.("voiceschanged", update);
      return () => window.speechSynthesis.removeEventListener?.("voiceschanged", update);
    }
  }, []);

  const readiness = getSecretsReadiness();

  const statusColor = (s: string) =>
    s === "configured" || s === "app_check_ready"
      ? "var(--positive)"
      : s === "placeholder"
        ? "var(--warning)"
        : "var(--text-secondary)";

  return (
    <div className="h-full overflow-y-auto p-3 sm:p-5 max-w-6xl mx-auto w-full space-y-4">
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4 items-start">
        {/* Dual-Agent Studio */}
        <section className="glass-panel rounded-2xl p-4 space-y-3">
          <div className="flex items-center justify-between gap-2">
            <h2 className="text-sm font-bold flex items-center gap-2" style={{ color: "var(--primary)" }}>
              <Bot className="w-4 h-4" /> Dual-Agent Router & Mistral Studio
            </h2>
            <button
              type="button"
              onClick={onBootstrapMistralAgents}
              disabled={isSyncingAgents}
              className="px-3 py-1.5 rounded-xl text-xs font-semibold flex items-center gap-1.5 min-h-[44px] disabled:opacity-50"
              style={{ background: "var(--primary)", color: "var(--primary-fg)" }}
            >
              <RefreshCw className={`w-3.5 h-3.5 ${isSyncingAgents ? "animate-spin" : ""}`} />
              Sync 5 Agents
            </button>
          </div>

          <div className="flex flex-wrap gap-2">
            {(
              [
                ["AUTO_DUAL", "Auto Dual-Router"],
                ["MISTRAL_AGENT", "Mistral Agent"],
                ["FIREBASE_AGENT", "Firebase Agent"]
              ] as Array<[AgentProviderMode, string]>
            ).map(([val, label]) => (
              <button
                key={val}
                type="button"
                onClick={() => onUpdateProfile({ agentProviderMode: val })}
                className="px-3 py-2 rounded-xl text-xs font-semibold border min-h-[44px]"
                style={{
                  background: profile.agentProviderMode === val ? "var(--primary)" : "var(--surface-elevated)",
                  color: profile.agentProviderMode === val ? "var(--primary-fg)" : "var(--text-primary)",
                  borderColor: profile.agentProviderMode === val ? "var(--primary)" : "var(--border)"
                }}
              >
                {label}
              </button>
            ))}
          </div>

          {syncStatusMessage && (
            <p className="text-xs rounded-xl p-2.5 border" style={{ borderColor: "var(--border-bright)", color: "var(--text-secondary)" }}>
              {syncStatusMessage}
            </p>
          )}

          <div className="space-y-1.5">
            {Object.values(mistralAgents).map((ag) =>
              ag ? (
                <div
                  key={ag.crewId}
                  className="text-xs flex items-center justify-between rounded-xl px-3 py-2 border"
                  style={{ background: "var(--surface-elevated)", borderColor: "var(--border)" }}
                >
                  <span className="font-semibold">{ag.name}</span>
                  <span className="font-mono text-[11px]" style={{ color: "var(--positive)" }}>
                    {ag.agentId ? ag.agentId.slice(0, 14) : "unsynced"}
                  </span>
                </div>
              ) : null
            )}
          </div>

          <div className="pt-1">
            <div className="text-xs font-semibold flex items-center gap-1.5 mb-2" style={{ color: "var(--text-secondary)" }}>
              <Wrench className="w-3.5 h-3.5" /> Canonical Shared Tools ({CANONICAL_TOOLS.length})
            </div>
            <div className="flex flex-wrap gap-1.5">
              {CANONICAL_TOOLS.map((t) => (
                <span
                  key={t.name}
                  className="px-2 py-1 rounded-lg border font-mono text-[11px]"
                  style={{ background: "var(--surface-elevated)", borderColor: "var(--border)", color: "var(--text-primary)" }}
                >
                  {t.name}
                </span>
              ))}
            </div>
          </div>
        </section>

        {/* Speech Synthesis Controls */}
        <section className="glass-panel rounded-2xl p-4 space-y-3">
          <h2 className="text-sm font-bold flex items-center gap-2" style={{ color: "var(--primary)" }}>
            <Volume2 className="w-4 h-4" /> Speech Synthesis & Voice
          </h2>
          <label className="flex items-center justify-between text-xs min-h-[44px]">
            <span>Auto-speak assistant responses</span>
            <input
              type="checkbox"
              checked={profile.voiceAutoSpeak}
              onChange={(e) => onUpdateProfile({ voiceAutoSpeak: e.target.checked })}
            />
          </label>
          <div className="space-y-1">
            <div className="flex justify-between text-xs">
              <span>Speech Rate</span>
              <span className="font-mono">{profile.ttsSpeechRate.toFixed(2)}x</span>
            </div>
            <input
              type="range"
              min={0.6}
              max={2.0}
              step={0.05}
              value={profile.ttsSpeechRate}
              onChange={(e) => onUpdateProfile({ ttsSpeechRate: Number(e.target.value) })}
              className="w-full"
            />
          </div>
          <div className="space-y-1">
            <div className="flex justify-between text-xs">
              <span>Voice Pitch</span>
              <span className="font-mono">{profile.ttsPitch.toFixed(2)}x</span>
            </div>
            <input
              type="range"
              min={0.7}
              max={1.4}
              step={0.05}
              value={profile.ttsPitch}
              onChange={(e) => onUpdateProfile({ ttsPitch: Number(e.target.value) })}
              className="w-full"
            />
          </div>
          <div className="space-y-1">
            <label className="text-xs block">Preferred Voice</label>
            <select
              value={profile.ttsVoiceName}
              onChange={(e) => onUpdateProfile({ ttsVoiceName: e.target.value })}
              className="w-full rounded-xl border px-3 py-2 text-xs min-h-[44px]"
              style={{ background: "var(--surface-elevated)", borderColor: "var(--border)", color: "var(--text-primary)" }}
            >
              <option value="">System Default Voice</option>
              {voices.map((v) => (
                <option key={v.voiceURI} value={v.voiceURI}>{v.label}</option>
              ))}
            </select>
          </div>
          <button
            type="button"
            onClick={() =>
              speakAloud("Icynigma dual-agent voice check online.", {
                rate: profile.ttsSpeechRate,
                pitch: profile.ttsPitch,
                voiceName: profile.ttsVoiceName
              })
            }
            className="px-4 py-2 rounded-xl text-xs font-semibold flex items-center gap-1.5 min-h-[44px]"
            style={{ background: "var(--primary)", color: "var(--primary-fg)" }}
          >
            <Volume2 className="w-4 h-4" /> Test Voice
          </button>
        </section>

        {/* Secrets Readiness (Masked — Never displays raw keys) */}
        <section className="glass-panel rounded-2xl p-4 space-y-3">
          <div className="flex items-center justify-between gap-2">
            <h2 className="text-sm font-bold flex items-center gap-2" style={{ color: "var(--primary)" }}>
              <KeyRound className="w-4 h-4" /> Secrets & App Check Readiness
            </h2>
            <ShieldCheck className="w-4 h-4" style={{ color: "var(--positive)" }} />
          </div>
          <p className="text-xs" style={{ color: "var(--text-secondary)" }}>
            Set live values in AI Studio Secrets or a local gitignored <code>.env</code> file. Raw secret values are never stored in browser storage, Firestore, or shown here.
          </p>
          <div className="space-y-1.5 max-h-72 overflow-y-auto pr-1">
            {readiness.map((slot) => (
              <div
                key={slot.key}
                className="rounded-xl border px-3 py-2 flex items-center justify-between gap-2 text-xs"
                style={{ background: "var(--surface-elevated)", borderColor: "var(--border)" }}
              >
                <div className="min-w-0">
                  <div className="font-semibold truncate">{slot.label}</div>
                  <div className="font-mono text-[10px] truncate" style={{ color: "var(--text-secondary)" }}>{slot.key}</div>
                </div>
                <span className="uppercase text-[10px] font-bold shrink-0" style={{ color: statusColor(slot.status) }}>
                  {slot.status.replace("_", " ")}
                </span>
              </div>
            ))}
          </div>
        </section>

        {/* Themes & MCP Connectors */}
        <section className="glass-panel rounded-2xl p-4 space-y-4">
          <div className="space-y-2">
            <h2 className="text-sm font-bold" style={{ color: "var(--primary)" }}>Liquid Glass 3D Themes</h2>
            <div className="grid grid-cols-2 gap-2">
              {THEME_PRESETS.map((t) => {
                const active = profile.themePresetId === t.id && !profile.hackerThemeEnabled;
                return (
                  <button
                    key={t.id}
                    type="button"
                    onClick={() => onUpdateProfile({ themePresetId: t.id, hackerThemeEnabled: false })}
                    className="p-2.5 rounded-xl border text-left min-h-[48px]"
                    style={{
                      background: "var(--surface-elevated)",
                      borderColor: active ? "var(--primary)" : "var(--border)"
                    }}
                  >
                    <div className="flex items-center gap-2 text-xs font-semibold">
                      <span className="w-3 h-3 rounded-full shrink-0" style={{ background: t.swatchPrimary }} />
                      {t.label}
                    </div>
                  </button>
                );
              })}
            </div>
            <label className="flex items-center justify-between text-xs min-h-[44px]">
              <span>Hacker Terminal Override</span>
              <input
                type="checkbox"
                checked={profile.hackerThemeEnabled}
                onChange={(e) => onUpdateProfile({ hackerThemeEnabled: e.target.checked })}
              />
            </label>
          </div>

          <div className="border-t pt-3 space-y-2" style={{ borderColor: "var(--border)" }}>
            <h3 className="text-xs font-bold flex items-center gap-1.5" style={{ color: "var(--primary)" }}>
              <Plug className="w-3.5 h-3.5" /> MCP / REST Connectors ({connectors.length})
            </h3>
            <form
              onSubmit={(e) => {
                e.preventDefault();
                if (!connName.trim() || !connUrl.trim()) return;
                onAddConnector({ name: connName.trim(), endpointUrl: connUrl.trim(), connectorType: connType, isEnabled: true });
                setConnName("");
                setConnUrl("");
              }}
              className="space-y-2"
            >
              <div className="flex gap-2">
                <input
                  value={connName}
                  onChange={(e) => setConnName(e.target.value)}
                  placeholder="Connector name"
                  className="flex-1 rounded-xl border bg-transparent px-3 py-2 text-xs min-h-[44px]"
                  style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
                />
                <select
                  value={connType}
                  onChange={(e) => setConnType(e.target.value as McpConnector["connectorType"])}
                  className="rounded-xl border px-2 text-xs min-h-[44px]"
                  style={{ background: "var(--surface-elevated)", borderColor: "var(--border)", color: "var(--text-primary)" }}
                >
                  <option value="MCP_HTTP">MCP HTTP</option>
                  <option value="REST_WEBHOOK">REST</option>
                </select>
              </div>
              <div className="flex gap-2">
                <input
                  value={connUrl}
                  onChange={(e) => setConnUrl(e.target.value)}
                  placeholder="https://your-mcp-endpoint/mcp"
                  className="flex-1 rounded-xl border bg-transparent px-3 py-2 text-xs min-h-[44px]"
                  style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
                />
                <button
                  type="submit"
                  className="px-3 py-2 rounded-xl text-xs font-semibold min-h-[44px]"
                  style={{ background: "var(--primary)", color: "var(--primary-fg)" }}
                >
                  Add
                </button>
              </div>
            </form>
            {connectors.map((c) => (
              <div
                key={c.id}
                className="rounded-xl border px-3 py-2 flex items-center justify-between gap-2 text-xs"
                style={{ background: "var(--surface-elevated)", borderColor: "var(--border)" }}
              >
                <div className="min-w-0">
                  <div className="font-semibold truncate">{c.name}</div>
                  <div className="text-[10px] font-mono truncate" style={{ color: "var(--text-secondary)" }}>{c.endpointUrl}</div>
                </div>
                <div className="flex items-center gap-1 shrink-0">
                  <input type="checkbox" checked={c.isEnabled} onChange={() => onToggleConnector(c.id)} />
                  <button
                    type="button"
                    onClick={() => onDeleteConnector(c.id)}
                    aria-label="Delete connector"
                    className="p-2 rounded-lg min-w-[44px] min-h-[44px] flex items-center justify-center"
                    style={{ color: "var(--danger)" }}
                  >
                    <Trash2 className="w-3.5 h-3.5" />
                  </button>
                </div>
              </div>
            ))}
          </div>
        </section>
      </div>
    </div>
  );
};
