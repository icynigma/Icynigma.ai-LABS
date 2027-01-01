import React, { useEffect, useMemo, useRef, useState } from "react";
import {
  Cpu,
  Database,
  MessageSquare,
  Radio,
  Settings as SettingsIcon
} from "lucide-react";
import {
  DEFAULT_PREFERENCES,
  type AiSessionMemory,
  type AppPreferences,
  type ChatMessage,
  type ChatThread,
  type CrewMemberSpec,
  type CustomCrewPersona,
  type McpConnector,
  type MemoryFact,
  type NavRoute,
  type ThemePresetId
} from "./types/models";
import { IcynigmaCoreStore } from "./storage/indexedDbStores";
import {
  computeStudioBpmReport,
  computeStudioKeyReport,
  extractOrganicPreferences,
  probeOllamaModels,
  routeWebChatPrompt,
  type OllamaModelTag
} from "./services/aiRouter";
import {
  speakBrowserText,
  stopBrowserSpeech,
  subscribeBrowserVoices,
  type BrowserVoiceOption
} from "./services/webSpeechAndCam";
import {
  playWebMessageSent,
  playWebRouteSwitch,
  playWebToolEvent
} from "./services/webSoundEffects";
import { downloadWorkspaceJson } from "./services/workspaceExport";
import { ChatView, LiveView } from "./components/ChatAndLiveViews";
import { MemoryView, ModelsView, SettingsView } from "./components/ModelsMemorySettingsViews";
import { TerminalView } from "./components/TerminalView";
import { WorkflowBuilderView } from "./components/WorkflowBuilderView";
import { LoginView } from "./components/LoginView";

const PREFS_KEY = "icynigma_web_preferences_v2";

function loadPreferences(): AppPreferences {
  try {
    const raw = localStorage.getItem(PREFS_KEY);
    if (!raw) return DEFAULT_PREFERENCES;
    return { ...DEFAULT_PREFERENCES, ...(JSON.parse(raw) as Partial<AppPreferences>) };
  } catch {
    return DEFAULT_PREFERENCES;
  }
}

export const App: React.FC = () => {
  const coreStore = useMemo(() => new IcynigmaCoreStore(), []);

  const [route, setRoute] = useState<NavRoute>("chat");
  const [prefs, setPrefs] = useState<AppPreferences>(() => loadPreferences());
  const [threads, setThreads] = useState<ChatThread[]>([]);
  const [activeThreadId, setActiveThreadId] = useState<number>(1);
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [facts, setFacts] = useState<MemoryFact[]>([]);
  const [sessions, setSessions] = useState<AiSessionMemory[]>([]);
  const [connectors, setConnectors] = useState<McpConnector[]>([]);
  const [lockedCrewId, setLockedCrewId] = useState<CrewMemberSpec["id"] | undefined>(undefined);
  const [isGenerating, setIsGenerating] = useState(false);

  const [discoveredModels, setDiscoveredModels] = useState<OllamaModelTag[]>([]);
  const [isScanningOllama, setIsScanningOllama] = useState(false);
  const [availableVoices, setAvailableVoices] = useState<BrowserVoiceOption[]>([]);
  const [isSpeakingTts, setIsSpeakingTts] = useState(false);
  const [lastExportStatus, setLastExportStatus] = useState<string | null>(null);

  const activeHandle = prefs.activeAccountHandle || "guest";
  const activeHandleRef = useRef(activeHandle);
  activeHandleRef.current = activeHandle;
  const activeCustomPersona = useMemo(
    () => prefs.customCrewPersonas.find((p) => p.id === prefs.activeCustomPersonaId),
    [prefs.customCrewPersonas, prefs.activeCustomPersonaId]
  );

  const refreshAllState = async (threadIdOverride?: number, handleOverride?: string) => {
    const owner = handleOverride ?? activeHandle;
    await coreStore.ensureSeedData(owner);
    const [t, f, s, mc] = await Promise.all([
      coreStore.getThreads(owner),
      coreStore.getAllFacts(owner),
      coreStore.getAllSessionMemories(owner),
      coreStore.getMcpConnectors()
    ]);
    if (owner !== activeHandleRef.current) return;

    setThreads(t);
    const chosenThreadId =
      threadIdOverride ?? (t.some((x) => x.id === activeThreadId) ? activeThreadId : t[0]?.id ?? 1);
    const loadedMessages = await coreStore.getMessages(chosenThreadId);
    if (owner !== activeHandleRef.current) return;

    setActiveThreadId(chosenThreadId);
    setMessages(loadedMessages);
    setFacts(f);
    setSessions(s);
    setConnectors(mc);
  };

  useEffect(() => {
    document.documentElement.setAttribute("data-theme", prefs.themePresetId);
    try {
      // Keep API keys strictly in runtime memory; never persist plaintext secrets in localStorage.
      const sanitizedPrefs: AppPreferences = {
        ...prefs,
        openRouterApiKey: "",
        groqApiKey: "",
        googleAiStudioApiKey: "",
        openAiApiKey: "",
        claudeApiKey: "",
        openCodeApiKey: "",
        mistralApiKey: "",
        deepSeekApiKey: "",
        huggingFaceApiKey: "",
        customApiKey: ""
      };
      localStorage.setItem(PREFS_KEY, JSON.stringify(sanitizedPrefs));
    } catch {
      // ignore storage quota / privacy mode errors
    }
  }, [prefs]);

  useEffect(() => {
    let cancelled = false;
    (async () => {
      if (!cancelled) {
        await refreshAllState(undefined, activeHandle);
      }
    })();
    return () => {
      cancelled = true;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [activeHandle]);

  useEffect(() => subscribeBrowserVoices(setAvailableVoices), []);

  const updatePrefs = (patch: Partial<AppPreferences>) => {
    if (patch.activeAccountHandle !== undefined && patch.activeAccountHandle !== activeHandleRef.current) {
      setThreads([]);
      setActiveThreadId(1);
      setMessages([]);
      setFacts([]);
      setSessions([]);
    }
    setPrefs((prev) => ({ ...prev, ...patch }));
  };

  const navigateTo = (target: NavRoute) => {
    if (target !== route) {
      playWebRouteSwitch(prefs.soundEffectsEnabled && prefs.sfxRouteSwitchEnabled, prefs.sfxMasterVolume);
    }
    setRoute(target);
  };

  const handleSendChat = async (rawPrompt: string, imageDataUrl?: string) => {
    const trimmed = rawPrompt.trim();
    if (!trimmed) return;
    const tid = activeThreadId;

    // Organically adapt personal memory from user messages
    const learned = extractOrganicPreferences(trimmed);
    for (const item of learned) {
      await coreStore.upsertFact({
        accountHandle: activeHandle,
        category: item.category,
        title: item.title,
        content: item.content,
        isPinned: true,
        updatedAt: Date.now()
      });
    }

    await coreStore.addMessage({
      threadId: tid,
      role: "user",
      content: trimmed,
      imageDataUrl,
      createdAt: Date.now()
    });
    playWebMessageSent(prefs.soundEffectsEnabled && prefs.sfxSendMessageEnabled, prefs.sfxMasterVolume);
    await refreshAllState(tid);

    if (trimmed.startsWith("!")) {
      navigateTo("terminal");
      return;
    }

    const spaceIdx = trimmed.indexOf(" ");
    const cmd = (spaceIdx === -1 ? trimmed : trimmed.slice(0, spaceIdx)).toLowerCase();
    const arg = spaceIdx === -1 ? "" : trimmed.slice(spaceIdx + 1).trim();

    const postLocalReply = async (tag: string, body: string) => {
      await coreStore.addMessage({
        threadId: tid,
        role: "assistant",
        content: body,
        providerTag: tag,
        createdAt: Date.now()
      });
      await refreshAllState(tid);
    };

    if (cmd === "/oracle" || cmd === "/rogue" || cmd === "/forge" || cmd === "/eye" || cmd === "/pulse") {
      const target = cmd.slice(1) as CrewMemberSpec["id"];
      setLockedCrewId(target);
      if (!arg) {
        await postLocalReply("Icynigma", `Switched companion style to **${target}**.`);
        return;
      }
    }
    if (cmd === "/auto") {
      setLockedCrewId(undefined);
      await postLocalReply("Icynigma", "Adaptive routing is set to **Auto**.");
      return;
    }
    if (cmd === "/terminal" || cmd === "/sh") {
      navigateTo("terminal");
      return;
    }
    if (cmd === "/workflows" || cmd === "/flow") {
      navigateTo("workflows");
      return;
    }
    if (cmd === "/bpm") {
      const n = Number(arg) || 120;
      await postLocalReply("Studio", computeStudioBpmReport(n));
      return;
    }
    if (cmd === "/key") {
      await postLocalReply("Studio", computeStudioKeyReport(arg));
      return;
    }
    if (cmd === "/remember" && arg) {
      await coreStore.upsertFact({
        accountHandle: activeHandle,
        category: "Personal",
        title: arg.slice(0, 48),
        content: arg,
        isPinned: true,
        updatedAt: Date.now()
      });
      await refreshAllState(tid);
      await postLocalReply("Memory", `Remembered: *"${arg}"*`);
      return;
    }
    if (cmd === "/memories") {
      const list = (await coreStore.getAllFacts(activeHandle)).map((f) => `- **${f.title}**: ${f.content}`);
      await postLocalReply("Memory", list.join("\n") || "Your personal memory is a clean slate.");
      return;
    }
    if (cmd === "/help") {
      await postLocalReply(
        "Icynigma",
        [
          "## Commands",
          "- `/workflows` or `/flow` — Open the Visual Workflow Automation Builder",
          "- `/terminal` or `/sh` — Open the Linux Terminal & local server bridge",
          "- `/remember <note>` · `/memories` — Save or view your personal memory",
          "- `/bpm 113` · `/key F minor` — Tempo and harmonic timing helpers",
          "- `/auto` — Reset conversation style mode"
        ].join("\n")
      );
      return;
    }

    setIsGenerating(true);
    try {
      const history = await coreStore.getMessages(tid);
      const res = await routeWebChatPrompt({
        prompt: arg && cmd.startsWith("/") && ["/oracle", "/rogue", "/forge", "/eye", "/pulse"].includes(cmd) ? arg : trimmed,
        threadId: tid,
        history,
        prefs,
        coreStore,
        lockedCrewId,
        customPersona: activeCustomPersona,
        imageDataUrl
      });
      await coreStore.addMessage({
        threadId: tid,
        role: "assistant",
        content: res.reply,
        providerTag: res.providerTag,
        toolTrace: res.toolTrace,
        createdAt: Date.now()
      });
      await refreshAllState(tid);
      if (prefs.chatAutoSpeak) {
        speakBrowserText(res.reply, {
          rate: prefs.ttsSpeechRate,
          pitch: prefs.ttsPitch,
          volume: prefs.ttsVolume,
          voiceURI: prefs.ttsVoiceURI
        });
      }
    } finally {
      setIsGenerating(false);
    }
  };

  const navItems: { route: NavRoute; label: string; icon: React.ReactNode }[] = [
    { route: "chat", label: "Chat", icon: <MessageSquare className="w-5 h-5" /> },
    { route: "live", label: "Live", icon: <Radio className="w-5 h-5" /> },
    { route: "models", label: "Models", icon: <Cpu className="w-5 h-5" /> },
    { route: "memory", label: "Memory", icon: <Database className="w-5 h-5" /> },
    { route: "settings", label: "Settings", icon: <SettingsIcon className="w-5 h-5" /> }
  ];

  const isPrimaryTab = navItems.some((n) => n.route === route);

  return (
    <div className="icynigma-backdrop h-[100dvh] w-full flex flex-col md:flex-row overflow-hidden safe-x">
      {/* Desktop Navigation Rail */}
      {route !== "login" && (
        <aside
          className="hidden md:flex flex-col items-center py-5 px-2.5 gap-3 border-r z-20 safe-top safe-bottom"
          style={{ background: "var(--surface)", borderColor: "var(--border)" }}
        >
          <div
            className="w-10 h-10 rounded-xl flex items-center justify-center font-bold text-xs tracking-wider mb-2"
            style={{ background: "var(--primary)", color: "var(--primary-fg)" }}
          >
            IA
          </div>
          {navItems.map((item) => {
            const active = route === item.route;
            return (
              <button
                key={item.route}
                type="button"
                onClick={() => navigateTo(item.route)}
                className="w-16 py-2.5 rounded-2xl flex flex-col items-center gap-1 transition-all min-h-[56px]"
                style={{
                  background: active ? "var(--surface-elevated)" : "transparent",
                  color: active ? "var(--primary)" : "var(--text-secondary)",
                  border: active ? "1px solid var(--border-bright)" : "1px solid transparent"
                }}
              >
                {item.icon}
                <span className="text-[11px] font-semibold">{item.label}</span>
              </button>
            );
          })}
        </aside>
      )}

      {/* Main Content Area */}
      <main className="flex-1 min-h-0 overflow-hidden">
        {route === "chat" && (
          <ChatView
            threads={threads}
            activeThreadId={activeThreadId}
            messages={messages}
            lockedCrewId={lockedCrewId}
            customPersonas={prefs.customCrewPersonas}
            activeCustomPersonaId={prefs.activeCustomPersonaId}
            isGenerating={isGenerating}
            isOffline={prefs.forceOfflineMode}
            onSelectThread={(id) => void refreshAllState(id)}
            onNewThread={async () => {
              const id = await coreStore.createThread(`Session #${threads.length + 1}`, activeHandle);
              await refreshAllState(id);
            }}
            onDeleteThread={async (id) => {
              await coreStore.deleteThread(id);
              await refreshAllState();
            }}
            onSelectCrew={(id) => {
              setLockedCrewId(id);
              updatePrefs({ activeCustomPersonaId: "" });
            }}
            onSelectCustomPersona={(id) => {
              setLockedCrewId(undefined);
              updatePrefs({ activeCustomPersonaId: id ?? "" });
            }}
            onSendPrompt={(text, img) => void handleSendChat(text, img)}
            onSpeakText={(txt) =>
              speakBrowserText(txt, {
                rate: prefs.ttsSpeechRate,
                pitch: prefs.ttsPitch,
                volume: prefs.ttsVolume,
                voiceURI: prefs.ttsVoiceURI
              })
            }
            onOpenTerminal={() => navigateTo("terminal")}
            onOpenWorkflows={() => navigateTo("workflows")}
          />
        )}

        {route === "live" && (
          <LiveView
            prefs={prefs}
            onUpdatePrefs={updatePrefs}
            onRunPrompt={async (text, snap) => {
              const res = await routeWebChatPrompt({
                prompt: text,
                threadId: activeThreadId,
                history: messages,
                prefs,
                coreStore,
                lockedCrewId: "pulse",
                imageDataUrl: snap
              });
              await coreStore.addMessage({
                threadId: activeThreadId,
                role: "user",
                content: text,
                imageDataUrl: snap,
                createdAt: Date.now()
              });
              await coreStore.addMessage({
                threadId: activeThreadId,
                role: "assistant",
                content: res.reply,
                providerTag: res.providerTag,
                createdAt: Date.now()
              });
              await refreshAllState(activeThreadId);
              return res.reply;
            }}
            onSpeakText={(txt, done) => {
              if (!prefs.voiceAutoSpeak) {
                done();
                return;
              }
              speakBrowserText(txt, {
                rate: prefs.ttsSpeechRate,
                pitch: prefs.ttsPitch,
                volume: prefs.ttsVolume,
                voiceURI: prefs.ttsVoiceURI,
                onEnd: done
              });
            }}
          />
        )}

        {route === "models" && (
          <ModelsView
            prefs={prefs}
            discoveredModels={discoveredModels}
            isScanning={isScanningOllama}
            onScanOllama={async () => {
              setIsScanningOllama(true);
              const found = await probeOllamaModels(prefs.ollamaBaseUrl);
              setDiscoveredModels(found);
              setIsScanningOllama(false);
            }}
            onSelectModel={(model) => updatePrefs({ selectedModelId: model })}
            onToggleOffline={(offline) => updatePrefs({ forceOfflineMode: offline })}
            onUpdatePrefs={updatePrefs}
            onOpenTerminal={() => navigateTo("terminal")}
          />
        )}

        {route === "memory" && (
          <MemoryView
            facts={facts}
            sessions={sessions}
            onAddFact={async (cat, title, body) => {
              await coreStore.upsertFact({
                accountHandle: activeHandle,
                category: cat,
                title,
                content: body,
                isPinned: true,
                updatedAt: Date.now()
              });
              await refreshAllState();
            }}
            onTogglePinFact={async (f) => {
              await coreStore.upsertFact({ ...f, isPinned: !f.isPinned, updatedAt: Date.now() });
              await refreshAllState();
            }}
            onDeleteFact={async (id) => {
              await coreStore.deleteFact(id);
              await refreshAllState();
            }}
            onDeleteSession={async (id) => {
              await coreStore.deleteSessionMemory(id);
              await refreshAllState();
            }}
          />
        )}

        {route === "settings" && (
          <SettingsView
            prefs={prefs}
            connectors={connectors}
            availableVoices={availableVoices}
            isSpeakingTts={isSpeakingTts}
            onSelectTheme={(id: ThemePresetId) => updatePrefs({ themePresetId: id })}
            onUpdatePrefs={updatePrefs}
            onTestTts={() => {
              setIsSpeakingTts(true);
              speakBrowserText(
                "Icynigma neural voice calibration ready. Rate and pitch settings are active.",
                {
                  rate: prefs.ttsSpeechRate,
                  pitch: prefs.ttsPitch,
                  volume: prefs.ttsVolume,
                  voiceURI: prefs.ttsVoiceURI,
                  onStart: () => setIsSpeakingTts(true),
                  onEnd: () => setIsSpeakingTts(false)
                }
              );
            }}
            onStopTts={() => {
              stopBrowserSpeech();
              setIsSpeakingTts(false);
            }}
            onAddConnector={async (name, url) => {
              await coreStore.saveMcpConnector({
                name,
                endpointUrl: url,
                connectorType: "MCP_HTTP",
                isEnabled: true,
                lastStatus: "Configured"
              });
              await refreshAllState();
            }}
            onDeleteConnector={async (id) => {
              await coreStore.deleteMcpConnector(id);
              await refreshAllState();
            }}
            onToggleConnector={async (conn) => {
              await coreStore.saveMcpConnector({
                ...conn,
                isEnabled: !conn.isEnabled,
                lastStatus: !conn.isEnabled ? "Active" : "Standby"
              });
              await refreshAllState();
            }}
            onUpdateConnector={async (conn) => {
              await coreStore.saveMcpConnector(conn);
              await refreshAllState();
            }}
            onOpenSideModule={(r) => navigateTo(r)}
            onPreviewSfx={() => playWebToolEvent(true, prefs.soundEffectsEnabled, prefs.sfxMasterVolume)}
            onSaveCustomPersona={(persona: CustomCrewPersona) => {
              const exists = prefs.customCrewPersonas.some((p) => p.id === persona.id);
              const next = exists
                ? prefs.customCrewPersonas.map((p) => (p.id === persona.id ? persona : p))
                : [persona, ...prefs.customCrewPersonas];
              updatePrefs({ customCrewPersonas: next });
              playWebToolEvent(true, prefs.soundEffectsEnabled && prefs.sfxToolEventsEnabled, prefs.sfxMasterVolume);
            }}
            onDeleteCustomPersona={(id) => {
              const next = prefs.customCrewPersonas.filter((p) => p.id !== id);
              updatePrefs({
                customCrewPersonas: next,
                activeCustomPersonaId: prefs.activeCustomPersonaId === id ? "" : prefs.activeCustomPersonaId
              });
            }}
            onSelectCustomPersona={(id) => {
              setLockedCrewId(undefined);
              updatePrefs({ activeCustomPersonaId: id ?? "" });
            }}
            onExportWorkspaceJson={async () => {
              const allThreads = await coreStore.getThreads(activeHandle);
              const messagesByThread: Record<number, ChatMessage[]> = {};
              for (const t of allThreads) {
                messagesByThread[t.id] = await coreStore.getMessages(t.id);
              }
              const result = downloadWorkspaceJson({
                accountHandle: activeHandle,
                threads: allThreads,
                messagesByThread,
                memoryFacts: await coreStore.getAllFacts(activeHandle),
                sessionMemories: await coreStore.getAllSessionMemories(activeHandle),
                mcpConnectors: await coreStore.getMcpConnectors(),
                customPersonas: prefs.customCrewPersonas,
                prefs
              });
              setLastExportStatus(`Downloaded ${result.filename} (${result.bytes.toLocaleString()} bytes)`);
              playWebToolEvent(true, prefs.soundEffectsEnabled && prefs.sfxToolEventsEnabled, prefs.sfxMasterVolume);
            }}
            threadsCount={threads.length}
            memoriesCount={facts.length + sessions.length}
            lastExportStatus={lastExportStatus}
          />
        )}

        {route === "login" && (
          <LoginView
            currentHandle={activeHandle}
            onActivateProfile={(handle) => {
              updatePrefs({ activeAccountHandle: handle });
              navigateTo("chat");
            }}
            onContinue={() => navigateTo("chat")}
          />
        )}

        {route === "terminal" && (
          <TerminalView
            prefs={prefs}
            onUpdatePrefs={updatePrefs}
            onBack={() => navigateTo("chat")}
            onAskAiAboutOutput={(transcript) => {
              navigateTo("chat");
              void handleSendChat(`Review this terminal output:\n\`\`\`\n${transcript}\n\`\`\``);
            }}
          />
        )}

        {route === "workflows" && (
          <WorkflowBuilderView
            prefs={prefs}
            connectors={connectors}
            customPersonas={prefs.customCrewPersonas}
            coreStore={coreStore}
            activeThreadId={activeThreadId}
            activeHandle={activeHandle}
            onBack={() => navigateTo("chat")}
            onPostToChat={async (label, text) => {
              await coreStore.addMessage({
                threadId: activeThreadId,
                role: "assistant",
                content: text,
                providerTag: `Workflow • ${label}`,
                createdAt: Date.now()
              });
              await refreshAllState(activeThreadId);
            }}
            onRefreshState={async () => {
              await refreshAllState(activeThreadId);
            }}
          />
        )}
      </main>

      {/* Mobile Bottom Navigation Bar */}
      {isPrimaryTab && (
        <nav
          className="md:hidden flex items-center justify-around py-1.5 px-2 border-t z-20 safe-bottom"
          style={{ background: "var(--surface)", borderColor: "var(--border)" }}
        >
          {navItems.map((item) => {
            const active = route === item.route;
            return (
              <button
                key={item.route}
                type="button"
                onClick={() => navigateTo(item.route)}
                className="flex flex-col items-center justify-center gap-0.5 px-3 py-1 rounded-xl min-w-[56px] min-h-[48px]"
                style={{ color: active ? "var(--primary)" : "var(--text-secondary)" }}
              >
                {item.icon}
                <span className="text-[10px] font-semibold">{item.label}</span>
              </button>
            );
          })}
        </nav>
      )}
    </div>
  );
};

export default App;
