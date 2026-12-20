import React, { useEffect, useMemo, useRef, useState } from "react";
import {
  Activity,
  Bot,
  Brain,
  MessageSquare,
  Mic,
  MicOff,
  Plus,
  Send,
  Settings,
  Volume2,
  VolumeX
} from "lucide-react";
import { CREW_LIST } from "./core/personas";
import { resolveRuntimeSecrets } from "./core/secrets";
import type {
  AgentToolCallEvent,
  CrewMemberId,
  McpConnector,
  TemplateCategory,
  UserProfile
} from "./core/types";
import { handleSlashCommand, runDualAgentTurn } from "./agents/dualAgentRouter";
import { bootstrapFrostbiteMistralAgents } from "./agents/mistralAgentRuntime";
import { speakAloud, startVoiceCapture, stopSpeaking } from "./services/voiceService";
import {
  createMemoryFactRecord,
  createMessageRecord,
  createPromptTemplateRecord,
  createThreadRecord,
  loadWorkspaceSnapshot,
  saveWorkspaceSnapshot,
  type WorkspaceSnapshot
} from "./services/workspaceStore";
import { AgentTracePanel } from "./components/AgentTracePanel";
import { MemoryTemplatesView } from "./components/MemoryTemplatesView";
import { StudioAndSettingsView } from "./components/StudioAndSettings";

type TabId = "chat" | "memory" | "settings";

export const App: React.FC = () => {
  const [snapshot, setSnapshot] = useState<WorkspaceSnapshot>(() => loadWorkspaceSnapshot());
  const [activeTab, setActiveTab] = useState<TabId>("chat");
  const [activeThreadId, setActiveThreadId] = useState<string>(() => snapshot.threads[0]?.id ?? "");
  const [lockedCrewId, setLockedCrewId] = useState<CrewMemberId | undefined>(undefined);
  const [stickyCrewId, setStickyCrewId] = useState<CrewMemberId | undefined>(undefined);
  const [composer, setComposer] = useState("");
  const [isGenerating, setIsGenerating] = useState(false);
  const [liveTrace, setLiveTrace] = useState<AgentToolCallEvent[]>([]);
  const [isListening, setIsListening] = useState(false);
  const [voiceNote, setVoiceNote] = useState<string | null>(null);
  const [isSyncingAgents, setIsSyncingAgents] = useState(false);
  const [syncStatusMessage, setSyncStatusMessage] = useState<string | null>(null);
  const stopRecRef = useRef<(() => void) | null>(null);
  const endRef = useRef<HTMLDivElement | null>(null);
  const snapshotRef = useRef(snapshot);
  snapshotRef.current = snapshot;

  useEffect(() => {
    saveWorkspaceSnapshot(snapshot);
  }, [snapshot]);

  useEffect(() => {
    return () => {
      stopRecRef.current?.();
      stopSpeaking();
    };
  }, []);

  const activeMessages = useMemo(
    () => snapshot.messages.filter((m) => m.threadId === activeThreadId),
    [snapshot.messages, activeThreadId]
  );

  useEffect(() => {
    endRef.current?.scrollIntoView({ behavior: "smooth" });
  }, [activeMessages.length, isGenerating]);

  const updateProfile = async (patch: Partial<UserProfile>): Promise<UserProfile> => {
    const next = { ...snapshotRef.current.profile, ...patch, updatedAt: Date.now() };
    setSnapshot((prev) => ({ ...prev, profile: next }));
    return next;
  };

  const toolCtx = useMemo(
    () => ({
      userId: snapshot.profile.userId,
      getProfile: () => snapshotRef.current.profile,
      updateProfile,
      getMemories: () => snapshotRef.current.memories,
      rememberFact: async (input: { title: string; content: string; category?: string; isPinned?: boolean }) => {
        const rec = createMemoryFactRecord(snapshotRef.current.profile.userId, input);
        setSnapshot((prev) => ({ ...prev, memories: [rec, ...prev.memories] }));
        return rec;
      },
      forgetFact: async (idOrTitle: string) => {
        const needle = idOrTitle.trim().toLowerCase();
        const found = snapshotRef.current.memories.find(
          (m) => m.id === idOrTitle || m.title.toLowerCase() === needle || m.title.toLowerCase().includes(needle)
        );
        if (!found) return false;
        setSnapshot((prev) => ({ ...prev, memories: prev.memories.filter((m) => m.id !== found.id) }));
        return true;
      },
      getTemplates: () => snapshotRef.current.templates,
      saveTemplate: async (input: { title: string; category: TemplateCategory; content: string }) => {
        const rec = createPromptTemplateRecord(snapshotRef.current.profile.userId, input);
        setSnapshot((prev) => ({ ...prev, templates: [rec, ...prev.templates] }));
        return rec;
      },
      getConnectors: () => snapshotRef.current.connectors,
      updateConnectorTools: (connectorId: string, tools: string[]) => {
        setSnapshot((prev) => ({
          ...prev,
          connectors: prev.connectors.map((c) => (c.id === connectorId ? { ...c, discoveredTools: tools } : c))
        }));
      },
      speakText: (text: string) => {
        const p = snapshotRef.current.profile;
        speakAloud(text, { rate: p.ttsSpeechRate, pitch: p.ttsPitch, voiceName: p.ttsVoiceName });
      }
    }),
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [snapshot.profile.userId]
  );

  const handleSend = async (rawText: string) => {
    const clean = rawText.trim();
    if (!clean || isGenerating) return;
    setComposer("");
    setVoiceNote(null);

    const threadId = activeThreadId || snapshotRef.current.threads[0]?.id;
    if (!threadId) return;

    const userMsg = createMessageRecord(threadId, snapshotRef.current.profile.userId, "user", clean, "YOU");
    setSnapshot((prev) => ({
      ...prev,
      messages: [...prev.messages, userMsg],
      threads: prev.threads.map((t) =>
        t.id === threadId
          ? { ...t, messageCount: t.messageCount + 1, lastMessagePreview: clean.slice(0, 120), updatedAt: Date.now() }
          : t
      )
    }));

    const slash = await handleSlashCommand(clean, toolCtx);
    if (slash.crewLock !== undefined) {
      setLockedCrewId(slash.crewLock ?? undefined);
    }
    if (slash.newThread) {
      const fresh = createThreadRecord(snapshotRef.current.profile.userId);
      setSnapshot((prev) => ({ ...prev, threads: [fresh, ...prev.threads] }));
      setActiveThreadId(fresh.id);
      return;
    }
    if (slash.handled && slash.reply) {
      const sysMsg = createMessageRecord(threadId, snapshotRef.current.profile.userId, "assistant", slash.reply, "LOCAL ROUTER");
      setSnapshot((prev) => ({ ...prev, messages: [...prev.messages, sysMsg] }));
      return;
    }

    setIsGenerating(true);
    setLiveTrace([]);
    try {
      const res = await runDualAgentTurn({
        prompt: clean,
        history: snapshotRef.current.messages.filter((m) => m.threadId === threadId),
        mode: snapshotRef.current.profile.agentProviderMode,
        lockedCrewId,
        stickyCrewId,
        mistralAgents: snapshotRef.current.mistralAgents,
        toolCtx,
        onToolEvent: (ev) => {
          setLiveTrace((prev) => {
            const idx = prev.findIndex((x) => x.id === ev.id);
            if (idx === -1) return [...prev, ev];
            const copy = [...prev];
            copy[idx] = ev;
            return copy;
          });
        }
      });
      setStickyCrewId(res.crew.id);
      const replyBody = res.failoverNote ? `${res.reply}\n\n_${res.failoverNote}_` : res.reply;
      const aiMsg = createMessageRecord(
        threadId,
        snapshotRef.current.profile.userId,
        "assistant",
        replyBody,
        `${res.crew.codename} • ${res.modelLabel}`,
        { crewId: res.crew.id, toolTrace: res.toolTrace }
      );
      setSnapshot((prev) => ({
        ...prev,
        messages: [...prev.messages, aiMsg],
        threads: prev.threads.map((t) =>
          t.id === threadId
            ? { ...t, messageCount: t.messageCount + 1, lastMessagePreview: res.reply.slice(0, 120), updatedAt: Date.now() }
            : t
        )
      }));
      if (snapshotRef.current.profile.voiceAutoSpeak) {
        toolCtx.speakText(res.reply);
      }
    } catch (err) {
      const msg = err instanceof Error ? err.message : "Agent request failed.";
      const errMsg = createMessageRecord(threadId, snapshotRef.current.profile.userId, "assistant", `Error: ${msg}`, "ROUTER ERROR");
      setSnapshot((prev) => ({ ...prev, messages: [...prev.messages, errMsg] }));
    } finally {
      setIsGenerating(false);
    }
  };

  const handleMicToggle = () => {
    if (isListening) {
      stopRecRef.current?.();
      stopRecRef.current = null;
      setIsListening(false);
      return;
    }
    stopSpeaking();
    setVoiceNote(null);
    setIsListening(true);
    stopRecRef.current = startVoiceCapture(
      (partial) => setComposer(partial),
      (finalText) => {
        stopRecRef.current = null;
        setIsListening(false);
        void handleSend(finalText);
      },
      (err) => {
        stopRecRef.current = null;
        setVoiceNote(err);
        setIsListening(false);
      },
      () => {
        stopRecRef.current = null;
        setIsListening(false);
      }
    );
  };

  const handleBootstrapMistral = async () => {
    setIsSyncingAgents(true);
    setSyncStatusMessage(null);
    try {
      const secrets = resolveRuntimeSecrets();
      const synced = await bootstrapFrostbiteMistralAgents({
        apiKey: secrets.mistralApiKey,
        defaultModel: secrets.mistralDefaultModel
      });
      setSnapshot((prev) => ({ ...prev, mistralAgents: synced }));
      setSyncStatusMessage("Synced all 5 Frostbite crew personas to Mistral AI Agents.");
    } catch (err) {
      setSyncStatusMessage(err instanceof Error ? err.message : "Could not sync Mistral Agents.");
    } finally {
      setIsSyncingAgents(false);
    }
  };

  const navItems: Array<{ id: TabId; label: string; icon: React.ReactNode }> = [
    { id: "chat", label: "Agents", icon: <MessageSquare className="w-4 h-4" /> },
    { id: "memory", label: "Memory", icon: <Brain className="w-4 h-4" /> },
    { id: "settings", label: "Studio", icon: <Settings className="w-4 h-4" /> }
  ];

  return (
    <div
      data-theme={snapshot.profile.themePresetId}
      data-hacker={snapshot.profile.hackerThemeEnabled ? "true" : "false"}
      className="h-full flex flex-col md:flex-row"
      style={{ background: "var(--bg)", color: "var(--text-primary)" }}
    >
      {/* Tablet / Desktop Navigation Rail */}
      <aside
        className="hidden md:flex flex-col w-20 lg:w-56 border-r p-3 gap-2 shrink-0"
        style={{ background: "var(--surface)", borderColor: "var(--border)" }}
      >
        <div className="flex items-center gap-2 px-2 py-2 mb-2">
          <Bot className="w-6 h-6 shrink-0" style={{ color: "var(--primary)" }} />
          <div className="hidden lg:block min-w-0">
            <div className="text-sm font-bold truncate">Icynigma.ai</div>
            <div className="text-[10px]" style={{ color: "var(--text-secondary)" }}>Dual-Agent Clone</div>
          </div>
        </div>
        {navItems.map((item) => {
          const active = activeTab === item.id;
          return (
            <button
              key={item.id}
              type="button"
              onClick={() => setActiveTab(item.id)}
              className="flex items-center justify-center lg:justify-start gap-2.5 px-3 py-2.5 rounded-xl text-xs font-semibold min-h-[48px]"
              style={{
                background: active ? "var(--primary)" : "transparent",
                color: active ? "var(--primary-fg)" : "var(--text-secondary)"
              }}
            >
              {item.icon}
              <span className="hidden lg:inline">{item.label}</span>
            </button>
          );
        })}
      </aside>

      {/* Main Content */}
      <main className="flex-1 min-w-0 flex flex-col h-full overflow-hidden">
        {activeTab === "chat" && (
          <div className="flex-1 min-h-0 flex flex-col xl:flex-row gap-3 p-2.5 sm:p-4 max-w-7xl mx-auto w-full">
            <div className="flex-1 min-w-0 flex flex-col gap-2.5 min-h-0">
              {/* Top Header */}
              <div className="glass-panel rounded-2xl p-3 flex flex-wrap items-center justify-between gap-2">
                <div>
                  <h1 className="text-sm font-bold flex items-center gap-2">
                    <Bot className="w-4 h-4" style={{ color: "var(--primary)" }} />
                    Icynigma Dual-Agent Bot
                  </h1>
                  <p className="text-[11px]" style={{ color: "var(--text-secondary)" }}>
                    Mode: {snapshot.profile.agentProviderMode.replace("_", " ")} • Mistral AI Agents + Firebase AI Logic
                  </p>
                </div>
                <div className="flex items-center gap-2">
                  <button
                    type="button"
                    onClick={() => {
                      const fresh = createThreadRecord(snapshot.profile.userId);
                      setSnapshot((prev) => ({ ...prev, threads: [fresh, ...prev.threads] }));
                      setActiveThreadId(fresh.id);
                    }}
                    className="px-3 py-1.5 rounded-xl border text-xs font-semibold flex items-center gap-1 min-h-[44px]"
                    style={{ borderColor: "var(--border-bright)", color: "var(--primary)" }}
                  >
                    <Plus className="w-3.5 h-3.5" /> New
                  </button>
                  <button
                    type="button"
                    onClick={stopSpeaking}
                    aria-label="Stop speaking"
                    className="p-2.5 rounded-xl border min-w-[44px] min-h-[44px] flex items-center justify-center"
                    style={{ borderColor: "var(--border)", color: "var(--text-secondary)" }}
                  >
                    <VolumeX className="w-4 h-4" />
                  </button>
                </div>
              </div>

              {/* Crew Lock Pills */}
              <div className="flex items-center gap-2 overflow-x-auto pb-0.5">
                <button
                  type="button"
                  onClick={() => setLockedCrewId(undefined)}
                  className="px-3 py-1.5 rounded-full text-xs font-semibold border whitespace-nowrap min-h-[40px]"
                  style={{
                    background: !lockedCrewId ? "var(--primary)" : "var(--surface)",
                    color: !lockedCrewId ? "var(--primary-fg)" : "var(--text-secondary)",
                    borderColor: !lockedCrewId ? "var(--primary)" : "var(--border)"
                  }}
                >
                  Auto
                </button>
                {CREW_LIST.map((c) => (
                  <button
                    key={c.id}
                    type="button"
                    onClick={() => setLockedCrewId(c.id)}
                    className="px-3 py-1.5 rounded-full text-xs font-semibold border whitespace-nowrap min-h-[40px]"
                    style={{
                      background: lockedCrewId === c.id ? "var(--tertiary)" : "var(--surface)",
                      color: lockedCrewId === c.id ? "#ffffff" : "var(--text-primary)",
                      borderColor: lockedCrewId === c.id ? "var(--tertiary)" : "var(--border)"
                    }}
                  >
                    {c.codename}
                  </button>
                ))}
              </div>

              {/* Messages */}
              <div className="flex-1 min-h-0 overflow-y-auto space-y-2.5 pr-1">
                {activeMessages.length === 0 && (
                  <div className="glass-panel rounded-2xl p-6 text-center space-y-3">
                    <Bot className="w-10 h-10 mx-auto" style={{ color: "var(--primary)" }} />
                    <h2 className="text-base font-bold">Standalone Dual-Agent Clone Ready</h2>
                    <p className="text-xs max-w-md mx-auto" style={{ color: "var(--text-secondary)" }}>
                      Routes autonomously across Mistral AI Agents and Firebase AI Logic with shared Memory, Templates, Web Search, MCP, and Voice tools.
                    </p>
                    <div className="flex flex-wrap justify-center gap-2">
                      {["/help", "/remember Keep answers concise", "/memories", "/council Plan a launch"].map((chip) => (
                        <button
                          key={chip}
                          type="button"
                          onClick={() => void handleSend(chip)}
                          className="px-3 py-1.5 rounded-xl border text-xs min-h-[40px]"
                          style={{ background: "var(--surface-elevated)", borderColor: "var(--border)", color: "var(--primary)" }}
                        >
                          {chip}
                        </button>
                      ))}
                    </div>
                  </div>
                )}

                {activeMessages.map((m) => {
                  const isUser = m.role === "user";
                  return (
                    <div key={m.id} className={`flex ${isUser ? "justify-end" : "justify-start"}`}>
                      <div
                        className="glass-panel rounded-2xl px-4 py-3 max-w-[90%] md:max-w-[80%] space-y-1.5"
                        style={{
                          background: isUser ? "var(--surface-elevated)" : "var(--surface)",
                          borderColor: isUser ? "var(--primary)" : "var(--border)"
                        }}
                      >
                        <div className="flex items-center justify-between gap-3">
                          <span className="text-[10px] font-bold uppercase tracking-wider" style={{ color: isUser ? "var(--primary)" : "var(--tertiary)" }}>
                            {m.providerTag}
                          </span>
                          {!isUser && (
                            <button
                              type="button"
                              onClick={() => toolCtx.speakText(m.content)}
                              aria-label="Speak message"
                              className="p-1 rounded-lg"
                              style={{ color: "var(--text-secondary)" }}
                            >
                              <Volume2 className="w-3.5 h-3.5" />
                            </button>
                          )}
                        </div>
                        <div className="text-sm whitespace-pre-wrap leading-relaxed">{m.content}</div>
                        {m.toolTrace && m.toolTrace.length > 0 && <AgentTracePanel events={m.toolTrace} compact />}
                      </div>
                    </div>
                  );
                })}
                <div ref={endRef} />
              </div>

              {voiceNote && (
                <div
                  role="alert"
                  className="glass-panel rounded-xl px-3 py-2 text-xs flex items-center justify-between gap-2"
                  style={{ borderColor: "var(--warning)", color: "var(--warning)" }}
                >
                  <span>{voiceNote}</span>
                  <button type="button" onClick={() => setVoiceNote(null)} className="underline font-semibold">
                    Dismiss
                  </button>
                </div>
              )}

              {/* Composer */}
              <form
                onSubmit={(e) => {
                  e.preventDefault();
                  void handleSend(composer);
                }}
                className="glass-panel rounded-2xl p-2 flex items-center gap-2"
              >
                <button
                  type="button"
                  onClick={handleMicToggle}
                  aria-label="Voice input"
                  className="p-2.5 rounded-xl border min-w-[44px] min-h-[44px] flex items-center justify-center"
                  style={{
                    borderColor: isListening ? "var(--danger)" : "var(--border)",
                    color: isListening ? "var(--danger)" : "var(--text-secondary)"
                  }}
                >
                  {isListening ? <MicOff className="w-4 h-4 animate-pulse" /> : <Mic className="w-4 h-4" />}
                </button>
                <input
                  value={composer}
                  onChange={(e) => setComposer(e.target.value)}
                  placeholder="Ask the dual-agent bot or run /council, /remember, /mcp, /help..."
                  className="flex-1 bg-transparent outline-none text-sm px-2 min-h-[44px]"
                  style={{ color: "var(--text-primary)" }}
                />
                <button
                  type="submit"
                  disabled={!composer.trim() || isGenerating}
                  className="px-4 py-2 rounded-xl font-semibold text-sm flex items-center gap-1.5 min-h-[44px] disabled:opacity-50"
                  style={{ background: "var(--primary)", color: "var(--primary-fg)" }}
                >
                  <Send className="w-4 h-4" />
                  <span className="hidden sm:inline">{isGenerating ? "Running..." : "Send"}</span>
                </button>
              </form>
            </div>

            {/* Wide-screen Live Agent Trace Inspector */}
            <aside className="hidden xl:flex flex-col w-80 shrink-0 gap-3 overflow-y-auto">
              <div className="glass-panel rounded-2xl p-4 space-y-2">
                <div className="text-xs font-bold uppercase tracking-wider flex items-center gap-2" style={{ color: "var(--primary)" }}>
                  <Activity className="w-4 h-4" /> Live Agent Inspector
                </div>
                <p className="text-[11px]" style={{ color: "var(--text-secondary)" }}>
                  Active Vault facts: {snapshot.memories.length} • Templates: {snapshot.templates.length} • Connectors: {snapshot.connectors.filter((c) => c.isEnabled).length}
                </p>
              </div>
              <AgentTracePanel events={liveTrace} />
            </aside>
          </div>
        )}

        {activeTab === "memory" && (
          <MemoryTemplatesView
            memories={snapshot.memories}
            templates={snapshot.templates}
            onAddMemory={(input) => {
              const rec = createMemoryFactRecord(snapshot.profile.userId, input);
              setSnapshot((prev) => ({ ...prev, memories: [rec, ...prev.memories] }));
            }}
            onTogglePinMemory={(id) =>
              setSnapshot((prev) => ({
                ...prev,
                memories: prev.memories.map((m) => (m.id === id ? { ...m, isPinned: !m.isPinned } : m))
              }))
            }
            onDeleteMemory={(id) =>
              setSnapshot((prev) => ({ ...prev, memories: prev.memories.filter((m) => m.id !== id) }))
            }
            onAddTemplate={(input) => {
              const rec = createPromptTemplateRecord(snapshot.profile.userId, input);
              setSnapshot((prev) => ({ ...prev, templates: [rec, ...prev.templates] }));
            }}
            onDeleteTemplate={(id) =>
              setSnapshot((prev) => ({ ...prev, templates: prev.templates.filter((t) => t.id !== id) }))
            }
            onUseTemplate={(content) => {
              setComposer(content);
              setActiveTab("chat");
            }}
          />
        )}

        {activeTab === "settings" && (
          <StudioAndSettingsView
            profile={snapshot.profile}
            connectors={snapshot.connectors}
            mistralAgents={snapshot.mistralAgents}
            isSyncingAgents={isSyncingAgents}
            syncStatusMessage={syncStatusMessage}
            onUpdateProfile={(patch) => void updateProfile(patch)}
            onBootstrapMistralAgents={() => void handleBootstrapMistral()}
            onAddConnector={(c: Omit<McpConnector, "id" | "discoveredTools">) => {
              const created: McpConnector = { ...c, id: `conn_${Date.now()}`, discoveredTools: [] };
              setSnapshot((prev) => ({ ...prev, connectors: [created, ...prev.connectors] }));
            }}
            onToggleConnector={(id) =>
              setSnapshot((prev) => ({
                ...prev,
                connectors: prev.connectors.map((c) => (c.id === id ? { ...c, isEnabled: !c.isEnabled } : c))
              }))
            }
            onDeleteConnector={(id) =>
              setSnapshot((prev) => ({ ...prev, connectors: prev.connectors.filter((c) => c.id !== id) }))
            }
          />
        )}
      </main>

      {/* Mobile Bottom Navigation */}
      <nav
        className="md:hidden border-t flex items-center justify-around p-1.5 shrink-0"
        style={{ background: "var(--surface)", borderColor: "var(--border)" }}
      >
        {navItems.map((item) => {
          const active = activeTab === item.id;
          return (
            <button
              key={item.id}
              type="button"
              onClick={() => setActiveTab(item.id)}
              className="flex flex-col items-center gap-0.5 px-4 py-1.5 rounded-xl text-[11px] font-semibold min-h-[48px] justify-center"
              style={{ color: active ? "var(--primary)" : "var(--text-secondary)" }}
            >
              {item.icon}
              <span>{item.label}</span>
            </button>
          );
        })}
      </nav>
    </div>
  );
};
