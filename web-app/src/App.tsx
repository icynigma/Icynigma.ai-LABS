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
  type AutomationTask,
  type ChatMessage,
  type ChatThread,
  type CrewMemberSpec,
  type GraphEdge,
  type GraphNode,
  type McpConnector,
  type MemoryFact,
  type NavRoute,
  type RogueWorkspaceFile,
  type ThemePresetId
} from "./types/models";
import { ControlRoomGraphStore, IcynigmaCoreStore } from "./storage/indexedDbStores";
import { WebDataSyncWorker, formatSyncSummary } from "./sync/graphifyDataSynchronizer";
import {
  computeStudioBpmReport,
  computeStudioKeyReport,
  probeOllamaModels,
  routeWebChatPrompt,
  type OllamaModelTag
} from "./services/aiRouter";
import { WebControlRoomSimulator, executeControlRoomTask } from "./services/controlRoomEngine";
import { speakBrowserText } from "./services/webSpeechAndCam";
import { ChatView, LiveView } from "./components/ChatAndLiveViews";
import { MemoryView, ModelsView, SettingsView } from "./components/ModelsMemorySettingsViews";
import { CodeRedditView, ControlRoomView } from "./components/SideModules";

const PREFS_KEY = "icynigma_web_preferences_v1";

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
  const graphStore = useMemo(() => new ControlRoomGraphStore(), []);
  const simulator = useMemo(() => new WebControlRoomSimulator(), []);

  const [route, setRoute] = useState<NavRoute>("chat");
  const [prefs, setPrefs] = useState<AppPreferences>(() => loadPreferences());
  const [threads, setThreads] = useState<ChatThread[]>([]);
  const [activeThreadId, setActiveThreadId] = useState<number>(1);
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [facts, setFacts] = useState<MemoryFact[]>([]);
  const [sessions, setSessions] = useState<AiSessionMemory[]>([]);
  const [rogueFiles, setRogueFiles] = useState<RogueWorkspaceFile[]>([]);
  const [connectors, setConnectors] = useState<McpConnector[]>([]);
  const [lockedCrewId, setLockedCrewId] = useState<CrewMemberSpec["id"] | undefined>(undefined);
  const [isGenerating, setIsGenerating] = useState(false);

  const [discoveredModels, setDiscoveredModels] = useState<OllamaModelTag[]>([]);
  const [isScanningOllama, setIsScanningOllama] = useState(false);

  const [simState, setSimState] = useState(() => simulator.getState());
  const [graphNodes, setGraphNodes] = useState<GraphNode[]>([]);
  const [graphEdges, setGraphEdges] = useState<GraphEdge[]>([]);
  const [tasks, setTasks] = useState<AutomationTask[]>([]);
  const [syncStatus, setSyncStatus] = useState("Periodic IndexedDB sync active (15m)");
  const [controlLogs, setControlLogs] = useState<string[]>([
    "ControlRoom (open-jarvis) initialized with IndexedDB Graphify Store.",
    "Browser Simulator active — ready for /control & autonomous tasks."
  ]);

  const syncWorkerRef = useRef<WebDataSyncWorker | null>(null);

  const refreshAllState = async (threadIdOverride?: number) => {
    const [t, f, s, rf, mc, gn, ge, tk] = await Promise.all([
      coreStore.getThreads(),
      coreStore.getAllFacts(),
      coreStore.getAllSessionMemories(),
      coreStore.getRogueFiles(),
      coreStore.getMcpConnectors(),
      graphStore.getAllNodes(),
      graphStore.getAllEdges(),
      graphStore.getRecentTasks(25)
    ]);
    setThreads(t);
    const chosenThreadId = threadIdOverride ?? (t.some((x) => x.id === activeThreadId) ? activeThreadId : t[0]?.id ?? 1);
    setActiveThreadId(chosenThreadId);
    setMessages(await coreStore.getMessages(chosenThreadId));
    setFacts(f);
    setSessions(s);
    setRogueFiles(rf);
    setConnectors(mc);
    setGraphNodes(gn);
    setGraphEdges(ge);
    setTasks(tk);
  };

  useEffect(() => {
    document.documentElement.setAttribute("data-theme", prefs.themePresetId);
    try {
      localStorage.setItem(PREFS_KEY, JSON.stringify(prefs));
    } catch {
      // ignore
    }
  }, [prefs]);

  useEffect(() => {
    let cancelled = false;
    const worker = new WebDataSyncWorker(coreStore, graphStore, (summary) => {
      if (cancelled) return;
      const line = formatSyncSummary(summary);
      setSyncStatus(line);
      setControlLogs((prev) => [...prev.slice(-30), line]);
      void refreshAllState();
    });
    syncWorkerRef.current = worker;

    (async () => {
      await coreStore.ensureSeedData();
      await graphStore.ensureSeedData();
      if (!cancelled) {
        await refreshAllState();
        worker.startPeriodic();
      }
    })();

    return () => {
      cancelled = true;
      worker.stopPeriodic();
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const updatePrefs = (patch: Partial<AppPreferences>) => {
    setPrefs((prev) => ({ ...prev, ...patch }));
  };

  const runControlTaskAndSync = async (cmd: string, sourceApp: string) => {
    setControlLogs((prev) => [...prev.slice(-30), `>>> [${sourceApp}] Command: "${cmd}"`]);
    const report = await executeControlRoomTask({
      prompt: cmd,
      sourceApp,
      simulator,
      graphStore
    });
    setSimState(simulator.getState());
    setControlLogs((prev) => [
      ...prev.slice(-28),
      ...report.stepLogs,
      `<<< [${report.status}] ${report.summary}`
    ]);
    await syncWorkerRef.current?.runOnce("task_complete");
    await refreshAllState();
    return report;
  };

  const handleSendChat = async (rawPrompt: string, imageDataUrl?: string) => {
    const trimmed = rawPrompt.trim();
    if (!trimmed) return;
    const tid = activeThreadId;
    await coreStore.addMessage({
      threadId: tid,
      role: "user",
      content: trimmed,
      imageDataUrl,
      createdAt: Date.now()
    });
    await refreshAllState(tid);

    // Handle slash commands preserving full Android parity
    const spaceIdx = trimmed.indexOf(" ");
    const cmd = (spaceIdx === -1 ? trimmed : trimmed.slice(0, spaceIdx)).toLowerCase();
    const arg = spaceIdx === -1 ? "" : trimmed.slice(spaceIdx + 1).trim();

    const postLocalTool = async (tag: string, body: string) => {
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
        await postLocalTool("Switchboard", `Crew locked to **${target.toUpperCase()}**.`);
        return;
      }
    }
    if (cmd === "/auto") {
      setLockedCrewId(undefined);
      await postLocalTool("Switchboard", "Restored Switchboard **Auto-Routing** across all 5 [R.I] minds.");
      return;
    }
    if (cmd === "/controlroom") {
      setRoute("controlroom");
      return;
    }
    if (cmd === "/codereddit") {
      setRoute("codereddit");
      return;
    }
    if (cmd === "/control") {
      if (!arg) {
        setRoute("controlroom");
        return;
      }
      const report = await runControlTaskAndSync(arg, "Icynigma.ai");
      await postLocalTool(
        "ControlRoom /control",
        `## CONTROLROOM DEVICE ACTION (\`${report.status}\`)\n**Task:** ${report.prompt}\n${report.stepLogs.map((l) => `- ${l}`).join("\n")}\n\n${report.summary}`
      );
      return;
    }
    if (cmd === "/bpm") {
      const n = Number(arg) || 120;
      await postLocalTool("FROSTBITE Studio", computeStudioBpmReport(n));
      return;
    }
    if (cmd === "/key") {
      await postLocalTool("FROSTBITE Studio", computeStudioKeyReport(arg));
      return;
    }
    if (cmd === "/remember" && arg) {
      await coreStore.upsertFact({
        category: "Vault",
        title: arg.slice(0, 48),
        content: arg,
        isPinned: true,
        updatedAt: Date.now()
      });
      await syncWorkerRef.current?.runOnce("core_memory_updated");
      await refreshAllState(tid);
      await postLocalTool("Vault", `Pinned fact into Vault & synced to Graphify: *"${arg}"*`);
      return;
    }
    if (cmd === "/memories") {
      const list = (await coreStore.getAllFacts()).map((f) => `- **#${f.id} [${f.category}]** ${f.title}: ${f.content}`);
      await postLocalTool("Vault", list.join("\n") || "Vault is empty.");
      return;
    }
    if (cmd === "/help") {
      await postLocalTool(
        "FROSTBITE /help",
        [
          "## ICYNIGMA.AI [R.I] v2.1 WEB COMMANDS",
          "- `/oracle`, `/rogue`, `/forge`, `/eye`, `/pulse`, `/auto` — Lock or reset Crew routing",
          "- `/control <task>` · `/controlroom` — ControlRoom Simulator & IndexedDB Graphify",
          "- `/codereddit` — Open CodeReddit IDE & Code Health Tracker",
          "- `/bpm 113` · `/key F minor` — Offline Studio music maths",
          "- `/remember <fact>` · `/memories` — Vault persistence & Graphify sync"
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
        speakBrowserText(res.reply);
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
    <div className="icynigma-backdrop h-screen w-screen flex flex-col md:flex-row overflow-hidden">
      {/* Desktop Navigation Rail (5 Primary Tabs Preserved) */}
      <aside
        className="hidden md:flex flex-col items-center py-5 px-2.5 gap-3 border-r z-20"
        style={{ background: "var(--surface)", borderColor: "var(--border)" }}
      >
        <div
          className="w-10 h-10 rounded-xl flex items-center justify-center font-bold text-xs tracking-wider mb-2"
          style={{ background: "var(--primary)", color: "var(--primary-fg)" }}
        >
          R.I
        </div>
        {navItems.map((item) => {
          const active = route === item.route;
          return (
            <button
              key={item.route}
              type="button"
              onClick={() => setRoute(item.route)}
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

      {/* Main Content Area */}
      <main className="flex-1 min-h-0 overflow-hidden">
        {route === "chat" && (
          <ChatView
            threads={threads}
            activeThreadId={activeThreadId}
            messages={messages}
            lockedCrewId={lockedCrewId}
            isGenerating={isGenerating}
            isOffline={prefs.forceOfflineMode}
            onSelectThread={(id) => void refreshAllState(id)}
            onNewThread={async () => {
              const id = await coreStore.createThread(`Session #${threads.length + 1}`);
              await syncWorkerRef.current?.runOnce("core_memory_updated");
              await refreshAllState(id);
            }}
            onDeleteThread={async (id) => {
              await coreStore.deleteThread(id);
              await refreshAllState();
            }}
            onSelectCrew={setLockedCrewId}
            onSendPrompt={(text, img) => void handleSendChat(text, img)}
            onSpeakText={(txt) => speakBrowserText(txt)}
          />
        )}

        {route === "live" && (
          <LiveView
            prefs={prefs}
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
                content: `[LIVE] ${text}`,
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
            onSpeakText={(txt, done) => speakBrowserText(txt, done)}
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
          />
        )}

        {route === "memory" && (
          <MemoryView
            facts={facts}
            sessions={sessions}
            rogueFiles={rogueFiles}
            onAddFact={async (cat, title, body) => {
              await coreStore.upsertFact({ category: cat, title, content: body, isPinned: true, updatedAt: Date.now() });
              await syncWorkerRef.current?.runOnce("core_memory_updated");
              await refreshAllState();
            }}
            onTogglePinFact={async (f) => {
              await coreStore.upsertFact({ ...f, isPinned: !f.isPinned, updatedAt: Date.now() });
              await syncWorkerRef.current?.runOnce("core_memory_updated");
              await refreshAllState();
            }}
            onDeleteFact={async (id) => {
              await coreStore.deleteFact(id);
              await syncWorkerRef.current?.runOnce("core_memory_updated");
              await refreshAllState();
            }}
            onDeleteSession={async (id) => {
              await coreStore.deleteSessionMemory(id);
              await refreshAllState();
            }}
            onSaveRogueFile={async (name, content) => {
              await coreStore.saveRogueFile({ name, content, updatedAt: Date.now() });
              await refreshAllState();
            }}
            onDeleteRogueFile={async (name) => {
              await coreStore.deleteRogueFile(name);
              await refreshAllState();
            }}
          />
        )}

        {route === "settings" && (
          <SettingsView
            prefs={prefs}
            connectors={connectors}
            onSelectTheme={(id: ThemePresetId) => updatePrefs({ themePresetId: id })}
            onUpdatePrefs={updatePrefs}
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
                lastStatus: !conn.isEnabled ? "Streaming" : "Standby"
              });
              await refreshAllState();
            }}
            onUpdateConnector={async (conn) => {
              await coreStore.saveMcpConnector(conn);
              await refreshAllState();
            }}
            onOpenSideModule={(r) => setRoute(r)}
          />
        )}

        {route === "controlroom" && (
          <ControlRoomView
            simState={simState}
            nodes={graphNodes}
            edges={graphEdges}
            tasks={tasks}
            syncStatus={syncStatus}
            logs={controlLogs}
            onBack={() => setRoute("settings")}
            onExecuteTask={(cmd) => void runControlTaskAndSync(cmd, "ControlRoom")}
            onSimulatorClick={(text) => {
              simulator.clickByText(text);
              setSimState(simulator.getState());
            }}
            onSimulatorBack={() => {
              simulator.navigateBack();
              setSimState(simulator.getState());
            }}
            onSimulatorHome={() => {
              simulator.resetToHome();
              setSimState(simulator.getState());
            }}
            onAddNode={async (label, category) => {
              await graphStore.upsertNode({
                label,
                category,
                propertiesJson: JSON.stringify({ source: "user" }),
                checkpointTag: "controlroom",
                updatedAt: Date.now()
              });
              await syncWorkerRef.current?.runOnce("manual");
              await refreshAllState();
            }}
            onDeleteNode={async (id) => {
              await graphStore.deleteNodeAndEdges(id);
              await refreshAllState();
            }}
            onSaveCheckpoint={async () => {
              await graphStore.upsertNode({
                label: "Checkpoint: controlroom",
                category: "CHECKPOINT",
                propertiesJson: JSON.stringify({ nodeCount: graphNodes.length, taskCount: tasks.length }),
                checkpointTag: "controlroom",
                updatedAt: Date.now()
              });
              await syncWorkerRef.current?.runOnce("manual");
              await refreshAllState();
            }}
            onSyncNow={() => void syncWorkerRef.current?.runOnce("manual")}
          />
        )}

        {route === "codereddit" && (
          <CodeRedditView
            themeCount={4}
            coreFactsCount={facts.length}
            graphNodesCount={graphNodes.length}
            syncStatus={syncStatus}
            onBack={() => setRoute("settings")}
          />
        )}
      </main>

      {/* Mobile Bottom Navigation Bar (5 Primary Tabs Preserved) */}
      {isPrimaryTab && (
        <nav
          className="md:hidden flex items-center justify-around py-1.5 px-2 border-t z-20"
          style={{ background: "var(--surface)", borderColor: "var(--border)" }}
        >
          {navItems.map((item) => {
            const active = route === item.route;
            return (
              <button
                key={item.route}
                type="button"
                onClick={() => setRoute(item.route)}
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
