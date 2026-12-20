import React, { useState } from "react";
import {
  Check,
  Download,
  Edit3,
  Plus,
  Trash2,
  Volume2,
  Waves
} from "lucide-react";
import {
  FREE_OPEN_MODELS,
  PERSONA_COLOR_TAGS,
  type AppPreferences,
  type CustomCrewPersona
} from "../types/models";

export const AudioSettingsCard: React.FC<{
  prefs: AppPreferences;
  onUpdatePrefs: (patch: Partial<AppPreferences>) => void;
  onPreviewSfx: () => void;
}> = ({ prefs, onUpdatePrefs, onPreviewSfx }) => {
  return (
    <div className="obsidian-glass-panel rounded-2xl p-4 space-y-3.5">
      <div className="flex items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <Waves className="w-4 h-4" style={{ color: "var(--primary)" }} />
          <div>
            <h3 className="text-sm font-bold" style={{ color: "var(--text-primary)" }}>
              Audio & Sound Effects
            </h3>
            <p className="text-[11px]" style={{ color: "var(--text-secondary)" }}>
              Granular volume sliders and synthesized UI event toggles
            </p>
          </div>
        </div>
        <button
          type="button"
          disabled={!prefs.soundEffectsEnabled}
          onClick={onPreviewSfx}
          className="px-3 py-2 rounded-xl text-xs font-semibold border min-h-[44px] disabled:opacity-50"
          style={{
            borderColor: "var(--border-bright)",
            color: "var(--primary)",
            background: "var(--surface-elevated)"
          }}
        >
          Preview Cue
        </button>
      </div>

      <label
        className="p-3 rounded-xl border flex items-center justify-between gap-3 cursor-pointer min-h-[48px]"
        style={{ background: "var(--surface-elevated)", borderColor: "var(--border)" }}
      >
        <div>
          <p className="text-xs font-semibold" style={{ color: "var(--text-primary)" }}>
            Master UI Sound Effects
          </p>
          <p className="text-[11px]" style={{ color: "var(--text-secondary)" }}>
            Enable synthesized Web Audio cues across the app
          </p>
        </div>
        <input
          type="checkbox"
          checked={prefs.soundEffectsEnabled}
          onChange={(e) => onUpdatePrefs({ soundEffectsEnabled: e.target.checked })}
        />
      </label>

      <div className="space-y-1">
        <div className="flex items-center justify-between text-xs font-semibold" style={{ color: "var(--text-primary)" }}>
          <label htmlFor="sfx-volume-slider">SFX Master Volume</label>
          <span className="font-mono" style={{ color: "var(--primary)" }}>
            {Math.round(prefs.sfxMasterVolume * 100)}%
          </span>
        </div>
        <input
          id="sfx-volume-slider"
          type="range"
          min={0}
          max={1}
          step={0.05}
          disabled={!prefs.soundEffectsEnabled}
          value={prefs.sfxMasterVolume}
          onChange={(e) => onUpdatePrefs({ sfxMasterVolume: Number(e.target.value) })}
          className="w-full accent-[var(--primary)] cursor-pointer min-h-[40px] disabled:opacity-50"
        />
      </div>

      <div className="space-y-1">
        <div className="flex items-center justify-between text-xs font-semibold" style={{ color: "var(--text-primary)" }}>
          <label htmlFor="tts-volume-slider" className="flex items-center gap-1.5">
            <Volume2 className="w-3.5 h-3.5" style={{ color: "var(--primary)" }} />
            TTS Voice Volume
          </label>
          <span className="font-mono" style={{ color: "var(--primary)" }}>
            {Math.round(prefs.ttsVolume * 100)}%
          </span>
        </div>
        <input
          id="tts-volume-slider"
          type="range"
          min={0}
          max={1}
          step={0.05}
          value={prefs.ttsVolume}
          onChange={(e) => onUpdatePrefs({ ttsVolume: Number(e.target.value) })}
          className="w-full accent-[var(--primary)] cursor-pointer min-h-[40px]"
        />
      </div>

      <div className="grid sm:grid-cols-3 gap-2">
        <label
          className="p-2.5 rounded-xl border flex items-center justify-between gap-2 cursor-pointer min-h-[48px]"
          style={{ background: "var(--surface-elevated)", borderColor: "var(--border)" }}
        >
          <span className="text-xs font-semibold" style={{ color: "var(--text-primary)" }}>
            Message Sent
          </span>
          <input
            type="checkbox"
            disabled={!prefs.soundEffectsEnabled}
            checked={prefs.sfxSendMessageEnabled}
            onChange={(e) => onUpdatePrefs({ sfxSendMessageEnabled: e.target.checked })}
          />
        </label>
        <label
          className="p-2.5 rounded-xl border flex items-center justify-between gap-2 cursor-pointer min-h-[48px]"
          style={{ background: "var(--surface-elevated)", borderColor: "var(--border)" }}
        >
          <span className="text-xs font-semibold" style={{ color: "var(--text-primary)" }}>
            Tool Events
          </span>
          <input
            type="checkbox"
            disabled={!prefs.soundEffectsEnabled}
            checked={prefs.sfxToolEventsEnabled}
            onChange={(e) => onUpdatePrefs({ sfxToolEventsEnabled: e.target.checked })}
          />
        </label>
        <label
          className="p-2.5 rounded-xl border flex items-center justify-between gap-2 cursor-pointer min-h-[48px]"
          style={{ background: "var(--surface-elevated)", borderColor: "var(--border)" }}
        >
          <span className="text-xs font-semibold" style={{ color: "var(--text-primary)" }}>
            Route Switch
          </span>
          <input
            type="checkbox"
            disabled={!prefs.soundEffectsEnabled}
            checked={prefs.sfxRouteSwitchEnabled}
            onChange={(e) => onUpdatePrefs({ sfxRouteSwitchEnabled: e.target.checked })}
          />
        </label>
      </div>
    </div>
  );
};

export const CustomPersonaBuilderCard: React.FC<{
  personas: CustomCrewPersona[];
  activePersonaId: string;
  onSavePersona: (persona: CustomCrewPersona) => void;
  onDeletePersona: (id: string) => void;
  onSelectPersona: (id?: string) => void;
}> = ({ personas, activePersonaId, onSavePersona, onDeletePersona, onSelectPersona }) => {
  const [editingId, setEditingId] = useState<string | null>(null);
  const [codename, setCodename] = useState("");
  const [role, setRole] = useState("Specialist Agent");
  const [model, setModel] = useState("cognitivecomputations/dolphin-mistral-24b-venice-edition:free");
  const [systemPrompt, setSystemPrompt] = useState("");
  const [colorHex, setColorHex] = useState(PERSONA_COLOR_TAGS[0].hex);

  const resetForm = () => {
    setEditingId(null);
    setCodename("");
    setRole("Specialist Agent");
    setModel("cognitivecomputations/dolphin-mistral-24b-venice-edition:free");
    setSystemPrompt("");
    setColorHex(PERSONA_COLOR_TAGS[0].hex);
  };

  const handleEdit = (p: CustomCrewPersona) => {
    setEditingId(p.id);
    setCodename(p.codename);
    setRole(p.role);
    setModel(p.model);
    setSystemPrompt(p.systemPrompt);
    setColorHex(p.colorHex);
  };

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    const clean = codename.trim();
    if (!clean) return;
    onSavePersona({
      id: editingId ?? `custom_${Date.now().toString(36)}`,
      codename: clean.slice(0, 32),
      role: role.trim().slice(0, 64) || "Custom Agent",
      model: model.trim().slice(0, 128) || "pollinations/mistral",
      systemPrompt: systemPrompt.trim().slice(0, 2400),
      colorHex,
      createdAt: Date.now()
    });
    resetForm();
  };

  return (
    <div className="obsidian-glass-panel rounded-2xl p-4 space-y-3.5">
      <div>
        <h3 className="text-sm font-bold" style={{ color: "var(--text-primary)" }}>
          Custom Crew Persona Builder
        </h3>
        <p className="text-xs" style={{ color: "var(--text-secondary)" }}>
          Define custom AI agents with dedicated system prompts, free uncensored/open-weight models, and color tags.
        </p>
      </div>

      <form onSubmit={handleSubmit} className="space-y-2.5 p-3 rounded-xl border" style={{ background: "var(--surface-elevated)", borderColor: "var(--border)" }}>
        <div className="grid sm:grid-cols-2 gap-2">
          <input
            type="text"
            value={codename}
            onChange={(e) => setCodename(e.target.value)}
            placeholder="Codename (e.g. Cipher, Muse)"
            className="rounded-xl px-3 py-2 text-xs border bg-transparent min-h-[44px]"
            style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
          />
          <input
            type="text"
            value={role}
            onChange={(e) => setRole(e.target.value)}
            placeholder="Role summary"
            className="rounded-xl px-3 py-2 text-xs border bg-transparent min-h-[44px]"
            style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
          />
        </div>
        <select
          value={model}
          onChange={(e) => setModel(e.target.value)}
          aria-label="Persona Model"
          className="w-full rounded-xl px-3 py-2 text-xs border min-h-[44px]"
          style={{ borderColor: "var(--border)", color: "var(--text-primary)", background: "var(--surface)" }}
        >
          {FREE_OPEN_MODELS.map((m) => (
            <option key={m.id} value={m.id}>
              {m.title} — {m.badge}
            </option>
          ))}
          <option value="ienigma-ai/default">iEnigma AI Default Cascade</option>
        </select>
        <textarea
          value={systemPrompt}
          onChange={(e) => setSystemPrompt(e.target.value)}
          placeholder="System prompt instructions for this agent (layered with Icynigma System Instructions)..."
          rows={3}
          className="w-full rounded-xl px-3 py-2 text-xs border bg-transparent resize-y"
          style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
        />
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex flex-wrap items-center gap-2">
            {PERSONA_COLOR_TAGS.map((swatch) => {
              const selected = colorHex.toLowerCase() === swatch.hex.toLowerCase();
              return (
                <button
                  key={swatch.hex}
                  type="button"
                  onClick={() => setColorHex(swatch.hex)}
                  aria-label={`Color tag ${swatch.label}`}
                  className="w-8 h-8 rounded-full flex items-center justify-center transition-transform"
                  style={{
                    background: swatch.hex,
                    border: selected ? "2px solid var(--text-primary)" : "2px solid transparent",
                    transform: selected ? "scale(1.1)" : "scale(1)"
                  }}
                >
                  {selected && <Check className="w-3.5 h-3.5 text-black" />}
                </button>
              );
            })}
          </div>
          <div className="flex items-center gap-2">
            {editingId && (
              <button
                type="button"
                onClick={resetForm}
                className="px-3 py-2 rounded-xl text-xs font-semibold border min-h-[44px]"
                style={{ borderColor: "var(--border)", color: "var(--text-secondary)" }}
              >
                Cancel
              </button>
            )}
            <button
              type="submit"
              disabled={!codename.trim()}
              className="px-4 py-2 rounded-xl text-xs font-semibold flex items-center gap-1.5 min-h-[44px] disabled:opacity-50"
              style={{ background: "var(--primary)", color: "var(--primary-fg)" }}
            >
              <Plus className="w-3.5 h-3.5" /> {editingId ? "Update Agent" : "Create Agent"}
            </button>
          </div>
        </div>
      </form>

      {personas.length > 0 && (
        <div className="grid sm:grid-cols-2 gap-2.5">
          {personas.map((p) => {
            const active = activePersonaId === p.id;
            return (
              <div
                key={p.id}
                className="p-3 rounded-xl border space-y-2"
                style={{
                  background: active ? "var(--surface-elevated)" : "var(--surface)",
                  borderColor: active ? p.colorHex : "var(--border)"
                }}
              >
                <div className="flex items-start justify-between gap-2">
                  <div className="flex items-center gap-2 min-w-0">
                    <span className="w-3 h-3 rounded-full shrink-0" style={{ background: p.colorHex }} />
                    <div className="min-w-0">
                      <p className="text-xs font-bold truncate" style={{ color: "var(--text-primary)" }}>
                        {p.codename}
                      </p>
                      <p className="text-[11px] truncate" style={{ color: "var(--text-secondary)" }}>
                        {p.role} • {p.model}
                      </p>
                    </div>
                  </div>
                  <div className="flex items-center gap-1 shrink-0">
                    <button
                      type="button"
                      onClick={() => handleEdit(p)}
                      aria-label={`Edit ${p.codename}`}
                      className="p-2 rounded-lg min-w-[40px] min-h-[40px] flex items-center justify-center"
                      style={{ color: "var(--primary)" }}
                    >
                      <Edit3 className="w-3.5 h-3.5" />
                    </button>
                    <button
                      type="button"
                      onClick={() => onDeletePersona(p.id)}
                      aria-label={`Delete ${p.codename}`}
                      className="p-2 rounded-lg min-w-[40px] min-h-[40px] flex items-center justify-center"
                      style={{ color: "var(--text-muted)" }}
                    >
                      <Trash2 className="w-3.5 h-3.5" />
                    </button>
                  </div>
                </div>
                {p.systemPrompt && (
                  <p className="text-[11px] line-clamp-2" style={{ color: "var(--text-secondary)" }}>
                    {p.systemPrompt}
                  </p>
                )}
                <button
                  type="button"
                  onClick={() => onSelectPersona(active ? undefined : p.id)}
                  className="w-full py-2 rounded-xl text-xs font-semibold border min-h-[44px]"
                  style={{
                    borderColor: active ? p.colorHex : "var(--border)",
                    color: active ? p.colorHex : "var(--primary)",
                    background: "var(--surface-elevated)"
                  }}
                >
                  {active ? "Active in Chat (Release)" : `Use ${p.codename} in Chat`}
                </button>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
};

export const WorkspaceExportCard: React.FC<{
  threadsCount: number;
  memoriesCount: number;
  personasCount: number;
  connectorsCount: number;
  lastExportStatus: string | null;
  onExportJson: () => void;
}> = ({ threadsCount, memoriesCount, personasCount, connectorsCount, lastExportStatus, onExportJson }) => {
  return (
    <div className="obsidian-glass-panel rounded-2xl p-4 space-y-3">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div>
          <h3 className="text-sm font-bold" style={{ color: "var(--text-primary)" }}>
            Workspace Backup & JSON Export
          </h3>
          <p className="text-xs" style={{ color: "var(--text-secondary)" }}>
            Download {threadsCount} threads, {memoriesCount} memories, {personasCount} custom personas, {connectorsCount} connectors, and settings. API keys are redacted automatically.
          </p>
        </div>
        <button
          type="button"
          onClick={onExportJson}
          className="px-4 py-2.5 rounded-xl text-xs font-semibold flex items-center gap-1.5 min-h-[44px]"
          style={{ background: "var(--primary)", color: "var(--primary-fg)" }}
        >
          <Download className="w-4 h-4" /> Export Workspace JSON
        </button>
      </div>
      {lastExportStatus && (
        <p className="text-xs font-medium" style={{ color: "var(--positive)" }}>
          {lastExportStatus}
        </p>
      )}
    </div>
  );
};
