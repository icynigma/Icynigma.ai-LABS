import React, { useEffect, useMemo, useRef, useState } from "react";
import {
  ArrowLeft,
  Download,
  FolderOpen,
  Link2,
  List,
  Maximize2,
  Network,
  Play,
  Plus,
  Square,
  Trash2,
  Unlink,
  Upload,
  X,
  ZoomIn,
  ZoomOut
} from "lucide-react";
import {
  COMPANION_MIND_MODES,
  type AppPreferences,
  type CustomCrewPersona,
  type McpConnector
} from "../types/models";
import {
  createWorkflowTemplates,
  defaultNodeConfig,
  exportWorkflowJson,
  getOutputPorts,
  importWorkflowJson,
  loadLocalWorkflows,
  makeId,
  runWorkflow,
  saveLocalWorkflows,
  validateWorkflow,
  wouldCreateCycle,
  type ConditionOperator,
  type WorkflowDefinition,
  type WorkflowNode,
  type WorkflowNodeRunStatus,
  type WorkflowNodeType,
  type WorkflowRunState,
  type WorkflowToolAction
} from "../services/workflowEngine";
import type { IcynigmaCoreStore } from "../storage/indexedDbStores";
import { routeWebChatPrompt } from "../services/aiRouter";
import { playWebToolEvent } from "../services/webSoundEffects";
import { speakBrowserText } from "../services/webSpeechAndCam";

const NODE_W = 216;
const NODE_H = 112;

const NODE_TYPES: { type: WorkflowNodeType; label: string; short: string; color: string; desc: string }[] = [
  { type: "TRIGGER", label: "Trigger / Input", short: "TRG", color: "var(--primary)", desc: "Entry prompt for the graph" },
  { type: "AI_AGENT", label: "AI Agent", short: "AI", color: "#A855F7", desc: "Mind Mode or custom persona" },
  { type: "TOOL_EVENT", label: "Tool Event", short: "TOOL", color: "#F59E0B", desc: "Web search, reader, Vault, SFX, TTS" },
  { type: "MCP_CONNECTOR", label: "MCP Connector", short: "MCP", color: "#10B981", desc: "JSON-RPC 2.0 or REST webhook" },
  { type: "CONDITION", label: "Condition", short: "IF", color: "#F43F5E", desc: "True / False branch splitter" },
  { type: "OUTPUT", label: "Output / Notify", short: "OUT", color: "var(--text-primary)", desc: "Final output, chat post or TTS" }
];

function nodeColor(type: WorkflowNodeType): string {
  return NODE_TYPES.find((t) => t.type === type)?.color ?? "var(--primary)";
}

function statusColor(status: WorkflowNodeRunStatus): string {
  switch (status) {
    case "RUNNING": return "var(--primary)";
    case "SUCCESS": return "#10B981";
    case "SKIPPED": return "#F59E0B";
    case "ERROR": return "#EF4444";
    default: return "var(--border-bright)";
  }
}

export interface WorkflowBuilderViewProps {
  prefs: AppPreferences;
  connectors: McpConnector[];
  customPersonas: CustomCrewPersona[];
  coreStore: IcynigmaCoreStore;
  activeThreadId: number;
  activeHandle: string;
  onBack: () => void;
  onPostToChat: (label: string, text: string) => Promise<void>;
  onRefreshState: () => Promise<void>;
}

export const WorkflowBuilderView: React.FC<WorkflowBuilderViewProps> = ({
  prefs,
  connectors,
  customPersonas,
  coreStore,
  activeThreadId,
  activeHandle,
  onBack,
  onPostToChat,
  onRefreshState
}) => {
  const [workflows, setWorkflows] = useState<WorkflowDefinition[]>(() => loadLocalWorkflows());
  const [activeId, setActiveId] = useState<string>(() => loadLocalWorkflows()[0]?.id ?? "");
  const [selectedNodeId, setSelectedNodeId] = useState<string | null>(null);
  const [pendingWire, setPendingWire] = useState<{ nodeId: string; port: string } | null>(null);
  const [showOutline, setShowOutline] = useState(false);
  const [showAddModal, setShowAddModal] = useState(false);
  const [showLibrary, setShowLibrary] = useState(false);
  const [showTrace, setShowTrace] = useState(false);
  const [notice, setNotice] = useState<string | null>(null);
  const [runInput, setRunInput] = useState<string>("");
  const [runState, setRunState] = useState<WorkflowRunState>({
    workflowId: null,
    isRunning: false,
    activeNodeId: null,
    inputText: "",
    nodeResults: {},
    finalOutput: "",
    announcementText: ""
  });

  const abortRef = useRef<AbortController | null>(null);
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const dragRef = useRef<{
    kind: "node" | "pan";
    nodeId?: string;
    startX: number;
    startY: number;
    originX: number;
    originY: number;
  } | null>(null);

  const activeWorkflow = useMemo(
    () => workflows.find((w) => w.id === activeId) ?? workflows[0],
    [workflows, activeId]
  );

  useEffect(() => {
    saveLocalWorkflows(workflows);
  }, [workflows]);

  useEffect(() => {
    const trigger = activeWorkflow?.nodes.find((n) => n.type === "TRIGGER");
    setRunInput(trigger?.config.promptTemplate ?? "");
  }, [activeWorkflow?.id]);

  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      const tag = (e.target as HTMLElement | null)?.tagName;
      if (tag === "INPUT" || tag === "TEXTAREA" || tag === "SELECT") return;
      if (e.key === "Escape") {
        setPendingWire(null);
        setShowAddModal(false);
        setShowLibrary(false);
      }
      if ((e.key === "Delete" || e.key === "Backspace") && selectedNodeId && activeWorkflow) {
        e.preventDefault();
        mutateActive((wf) => ({
          ...wf,
          nodes: wf.nodes.filter((n) => n.id !== selectedNodeId),
          edges: wf.edges.filter((edge) => edge.sourceNodeId !== selectedNodeId && edge.targetNodeId !== selectedNodeId)
        }));
        setSelectedNodeId(null);
      }
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  });

  const validation = useMemo(
    () => (activeWorkflow ? validateWorkflow(activeWorkflow, connectors) : { isValid: false, errors: [], warnings: [], orderedNodeIds: [] }),
    [activeWorkflow, connectors]
  );

  if (!activeWorkflow) return null;

  const mutateActive = (fn: (wf: WorkflowDefinition) => WorkflowDefinition) => {
    setWorkflows((prev) =>
      prev.map((w) => (w.id === activeWorkflow.id ? { ...fn(w), updatedAt: Date.now() } : w))
    );
  };

  const tryConnect = (sourceNodeId: string, sourcePort: string, targetNodeId: string) => {
    if (sourceNodeId === targetNodeId) {
      setNotice("Cannot connect a node to itself.");
      return;
    }
    if (
      activeWorkflow.edges.some(
        (e) => e.sourceNodeId === sourceNodeId && e.sourcePort === sourcePort && e.targetNodeId === targetNodeId
      )
    ) {
      setNotice("Those ports are already wired.");
      return;
    }
    if (wouldCreateCycle(activeWorkflow, sourceNodeId, targetNodeId)) {
      setNotice("Blocked: this wire would create a cycle.");
      return;
    }
    mutateActive((wf) => ({
      ...wf,
      edges: [
        ...wf.edges,
        { id: makeId("e"), sourceNodeId, sourcePort, targetNodeId, targetPort: "in" }
      ]
    }));
    setPendingWire(null);
    setNotice("Connected nodes.");
  };

  const handleAddNode = (type: WorkflowNodeType) => {
    const idx = activeWorkflow.nodes.length;
    const col = idx % 3;
    const row = Math.floor(idx / 3);
    const meta = NODE_TYPES.find((t) => t.type === type)!;
    const node: WorkflowNode = {
      id: makeId("n"),
      type,
      title: `${meta.label} ${idx + 1}`,
      x: 60 + col * 240,
      y: 60 + row * 155,
      config: defaultNodeConfig({
        promptTemplate: type === "TRIGGER" ? "Summarize recent open-source AI news" : "{{last.output}}"
      })
    };
    mutateActive((wf) => ({ ...wf, nodes: [...wf.nodes, node] }));
    setSelectedNodeId(node.id);
    setShowAddModal(false);
  };

  const handleRun = async () => {
    abortRef.current?.abort();
    const controller = new AbortController();
    abortRef.current = controller;
    setShowTrace(true);

    const finished = await runWorkflow(activeWorkflow, runInput, connectors, controller.signal, {
      runAiAgent: async (node, resolvedPrompt) => {
        const crewMatch = COMPANION_MIND_MODES.find(
          (c) => c.id.toLowerCase() === node.config.personaId.toLowerCase()
        );
        const customPersona = customPersonas.find((p) => p.id === node.config.personaId);
        const res = await routeWebChatPrompt({
          prompt: resolvedPrompt,
          threadId: activeThreadId,
          history: [],
          prefs,
          coreStore,
          lockedCrewId: crewMatch?.id,
          customPersona
        });
        return res.reply;
      },
      runWebSearch: async (query, signal) => {
        const resp = await fetch(`https://s.jina.ai/${encodeURIComponent(query)}`, {
          headers: { Accept: "text/plain" },
          signal
        });
        if (!resp.ok) throw new Error(`Web search HTTP ${resp.status}`);
        return (await resp.text()).slice(0, 3200);
      },
      readWebpage: async (url, signal) => {
        const normalized = url.startsWith("http") ? url : `https://${url}`;
        const resp = await fetch(`https://r.jina.ai/${normalized}`, {
          headers: { Accept: "text/plain" },
          signal
        });
        if (!resp.ok) throw new Error(`Page reader HTTP ${resp.status}`);
        return (await resp.text()).slice(0, 3600);
      },
      saveToMemory: async (title, category, content) => {
        await coreStore.upsertFact({
          accountHandle: activeHandle,
          category: category || "Workflow",
          title: title || "Workflow Output",
          content: content.slice(0, 4000),
          isPinned: true,
          updatedAt: Date.now()
        });
        await onRefreshState();
        return `Saved memory fact "${title}" to Vault.`;
      },
      invokeMcpConnector: async (node, queryInput, signal) => {
        const conn = connectors.find((c) => c.id === node.config.connectorId);
        if (!conn) throw new Error("Assign an MCP connector in the node inspector.");
        const body =
          conn.connectorType === "REST_WEBHOOK"
            ? { query: queryInput, source: "icynigma-web" }
            : {
                jsonrpc: "2.0",
                id: 2,
                method: "tools/call",
                params: {
                  name: node.config.mcpToolName || "query",
                  arguments: { query: queryInput }
                }
              };
        const resp = await fetch(conn.endpointUrl, {
          method: "POST",
          headers: { "Content-Type": "application/json", Accept: "application/json, text/event-stream" },
          body: JSON.stringify(body),
          signal
        });
        if (!resp.ok) throw new Error(`Connector HTTP ${resp.status}`);
        return (await resp.text()).slice(0, 3000);
      },
      playSfxAlert: (message) => {
        playWebToolEvent(true, prefs.soundEffectsEnabled && prefs.sfxToolEventsEnabled, prefs.sfxMasterVolume);
        return `Played alert chime. ${message}`.trim();
      },
      speakTts: (text) => {
        speakBrowserText(text.slice(0, 800), {
          rate: prefs.ttsSpeechRate,
          pitch: prefs.ttsPitch,
          volume: prefs.ttsVolume,
          voiceURI: prefs.ttsVoiceURI
        });
        return `Spoken via TTS: ${text.slice(0, 120)}`;
      },
      postToChat: async (label, text) => {
        await onPostToChat(label, text);
      },
      onStateUpdate: (st) => setRunState(st)
    });
    playWebToolEvent(!finished.summaryError, prefs.soundEffectsEnabled && prefs.sfxToolEventsEnabled, prefs.sfxMasterVolume);
  };

  const handleExport = () => {
    const json = exportWorkflowJson(activeWorkflow);
    const blob = new Blob([json], { type: "application/json" });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    const slug = activeWorkflow.name.toLowerCase().replace(/[^a-z0-9]+/g, "-").replace(/^-|-$/g, "") || "workflow";
    a.download = `${slug}.icynigma-workflow.json`;
    a.click();
    URL.revokeObjectURL(url);
    setNotice(`Exported "${activeWorkflow.name}" JSON (secrets redacted).`);
  };

  const handleImportFile = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = "";
    if (!file) return;
    const text = await file.text();
    const res = importWorkflowJson(text, new Set(workflows.map((w) => w.id)), connectors);
    if (!res.workflow) {
      setNotice(res.error || "Import failed.");
      return;
    }
    setWorkflows((prev) => [res.workflow!, ...prev]);
    setActiveId(res.workflow.id);
    setNotice(
      res.missingConnectorHints.length > 0
        ? `Imported "${res.workflow.name}". Reassign connectors: ${res.missingConnectorHints.join(", ")}.`
        : `Imported "${res.workflow.name}".`
    );
  };

  const handlePointerMove = (e: React.PointerEvent<HTMLDivElement>) => {
    const drag = dragRef.current;
    if (!drag) return;
    const dx = e.clientX - drag.startX;
    const dy = e.clientY - drag.startY;
    if (drag.kind === "pan") {
      mutateActive((wf) => ({
        ...wf,
        viewport: { ...wf.viewport, panX: drag.originX + dx, panY: drag.originY + dy }
      }));
    } else if (drag.kind === "node" && drag.nodeId) {
      const z = activeWorkflow.viewport.zoom || 1;
      mutateActive((wf) => ({
        ...wf,
        nodes: wf.nodes.map((n) =>
          n.id === drag.nodeId
            ? { ...n, x: Math.max(0, drag.originX + dx / z), y: Math.max(0, drag.originY + dy / z) }
            : n
        )
      }));
    }
  };

  const vp = activeWorkflow.viewport;
  const zoom = Math.min(2, Math.max(0.5, vp.zoom || 1));
  const nodeById = new Map(activeWorkflow.nodes.map((n) => [n.id, n]));
  const selectedNode = activeWorkflow.nodes.find((n) => n.id === selectedNodeId) ?? null;

  return (
    <div className="h-full w-full flex flex-col overflow-hidden" style={{ background: "var(--bg)" }}>
      <input ref={fileInputRef} type="file" accept="application/json,.json" className="hidden" onChange={handleImportFile} />

      {/* Top Studio Header */}
      <header
        className="border-b px-3 py-2 flex flex-col gap-2 z-20"
        style={{ background: "var(--surface)", borderColor: "var(--border)" }}
      >
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={onBack}
            aria-label="Back to workspace"
            className="p-2 rounded-xl border min-w-[44px] min-h-[44px] flex items-center justify-center"
            style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
          >
            <ArrowLeft className="w-4 h-4" />
          </button>
          <div className="flex-1 min-w-0">
            <h1 className="text-sm font-bold truncate" style={{ color: "var(--text-primary)" }}>
              {activeWorkflow.name}
            </h1>
            <p className="text-[11px] font-mono" style={{ color: "var(--text-secondary)" }}>
              {activeWorkflow.nodes.length} nodes • {activeWorkflow.edges.length} wires • {Math.round(zoom * 100)}%
            </p>
          </div>
          {runState.isRunning ? (
            <button
              type="button"
              onClick={() => abortRef.current?.abort()}
              className="px-4 py-2 rounded-xl text-xs font-bold flex items-center gap-1.5 min-h-[44px]"
              style={{ background: "#EF4444", color: "#FFFFFF" }}
            >
              <Square className="w-3.5 h-3.5" /> Stop
            </button>
          ) : (
            <button
              type="button"
              onClick={() => void handleRun()}
              className="px-4 py-2 rounded-xl text-xs font-bold flex items-center gap-1.5 min-h-[44px]"
              style={{ background: "var(--primary)", color: "var(--primary-fg)" }}
            >
              <Play className="w-3.5 h-3.5" /> Run
            </button>
          )}
        </div>

        <div className="flex items-center gap-1.5 overflow-x-auto pb-0.5">
          <button type="button" onClick={() => setShowAddModal(true)} className="px-3 py-1.5 rounded-xl border text-xs font-semibold flex items-center gap-1 min-h-[40px] whitespace-nowrap" style={{ background: "var(--surface-elevated)", borderColor: "var(--border-bright)", color: "var(--primary)" }}>
            <Plus className="w-3.5 h-3.5" /> Add Node
          </button>
          <button type="button" onClick={() => setShowOutline((v) => !v)} className="px-3 py-1.5 rounded-xl border text-xs font-semibold flex items-center gap-1 min-h-[40px] whitespace-nowrap" style={{ background: showOutline ? "var(--primary)" : "var(--surface-elevated)", borderColor: "var(--border)", color: showOutline ? "var(--primary-fg)" : "var(--text-primary)" }}>
            {showOutline ? <Network className="w-3.5 h-3.5" /> : <List className="w-3.5 h-3.5" />}
            {showOutline ? "Canvas" : "Outline"}
          </button>
          <button type="button" onClick={() => setShowLibrary(true)} className="px-3 py-1.5 rounded-xl border text-xs font-semibold flex items-center gap-1 min-h-[40px] whitespace-nowrap" style={{ background: "var(--surface-elevated)", borderColor: "var(--border)", color: "var(--text-primary)" }}>
            <FolderOpen className="w-3.5 h-3.5" /> Library
          </button>
          <button type="button" onClick={() => setShowTrace((v) => !v)} className="px-3 py-1.5 rounded-xl border text-xs font-semibold flex items-center gap-1 min-h-[40px] whitespace-nowrap" style={{ background: "var(--surface-elevated)", borderColor: "var(--border)", color: "var(--text-primary)" }}>
            Trace
          </button>
          <button type="button" aria-label="Zoom out" onClick={() => mutateActive((wf) => ({ ...wf, viewport: { ...wf.viewport, zoom: Math.max(0.5, zoom - 0.15) } }))} className="p-2 rounded-xl border min-w-[40px] min-h-[40px] flex items-center justify-center" style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}>
            <ZoomOut className="w-4 h-4" />
          </button>
          <button type="button" aria-label="Zoom in" onClick={() => mutateActive((wf) => ({ ...wf, viewport: { ...wf.viewport, zoom: Math.min(2, zoom + 0.15) } }))} className="p-2 rounded-xl border min-w-[40px] min-h-[40px] flex items-center justify-center" style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}>
            <ZoomIn className="w-4 h-4" />
          </button>
          <button type="button" aria-label="Reset view" onClick={() => mutateActive((wf) => ({ ...wf, viewport: { panX: 0, panY: 0, zoom: 1 } }))} className="p-2 rounded-xl border min-w-[40px] min-h-[40px] flex items-center justify-center" style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}>
            <Maximize2 className="w-4 h-4" />
          </button>
          <button type="button" aria-label="Export workflow JSON" onClick={handleExport} className="p-2 rounded-xl border min-w-[40px] min-h-[40px] flex items-center justify-center" style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}>
            <Download className="w-4 h-4" />
          </button>
          <button type="button" aria-label="Import workflow JSON" onClick={() => fileInputRef.current?.click()} className="p-2 rounded-xl border min-w-[40px] min-h-[40px] flex items-center justify-center" style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}>
            <Upload className="w-4 h-4" />
          </button>
          <input
            type="text"
            aria-label="Workflow run input"
            value={runInput}
            onChange={(e) => setRunInput(e.target.value)}
            placeholder="Run input ({{input}})..."
            className="flex-1 min-w-[180px] rounded-xl border px-3 py-1.5 text-xs bg-transparent min-h-[40px]"
            style={{ borderColor: "var(--border)", color: "var(--text-primary)", background: "var(--surface-elevated)" }}
          />
        </div>
      </header>

      {/* Polite live region for screen readers */}
      {(runState.announcementText || pendingWire || notice || !validation.isValid) && (
        <div
          role="status"
          aria-live="polite"
          className="px-4 py-1.5 text-xs font-medium flex items-center justify-between border-b"
          style={{
            background: "var(--surface-elevated)",
            borderColor: "var(--border)",
            color: !validation.isValid ? "#EF4444" : "var(--primary)"
          }}
        >
          <span>
            {pendingWire
              ? "Click an input port to complete wire, or press Escape to cancel."
              : !validation.isValid
                ? validation.errors[0]
                : notice || runState.announcementText}
          </span>
          {(notice || pendingWire) && (
            <button type="button" aria-label="Dismiss notice" onClick={() => { setNotice(null); setPendingWire(null); }} className="p-1">
              <X className="w-3.5 h-3.5" />
            </button>
          )}
        </div>
      )}

      {/* Main Studio Body */}
      <div className="flex-1 min-h-0 flex overflow-hidden">
        {showOutline ? (
          <div className="flex-1 overflow-y-auto p-4 space-y-3" aria-label="Accessible workflow outline">
            {(validation.orderedNodeIds.length > 0 ? validation.orderedNodeIds.map((id) => nodeById.get(id)!).filter(Boolean) : activeWorkflow.nodes).map((node, idx) => {
              const res = runState.nodeResults[node.id];
              const outgoing = activeWorkflow.edges.filter((e) => e.sourceNodeId === node.id);
              return (
                <div key={node.id} className="obsidian-glass-panel rounded-2xl p-4 space-y-2 border" style={{ borderColor: selectedNodeId === node.id ? nodeColor(node.type) : "var(--border)" }}>
                  <div className="flex items-center justify-between gap-2">
                    <div className="flex items-center gap-2 min-w-0">
                      <span className="px-2 py-0.5 rounded font-mono text-[11px] font-bold" style={{ background: "var(--surface-elevated)", color: nodeColor(node.type) }}>
                        {idx + 1} • {node.type}
                      </span>
                      <span className="text-sm font-bold truncate" style={{ color: "var(--text-primary)" }}>{node.title}</span>
                    </div>
                    <span className="text-xs font-mono" style={{ color: statusColor(res?.status ?? "IDLE") }}>
                      {res?.status ?? "IDLE"}
                    </span>
                  </div>
                  <p className="text-xs line-clamp-2" style={{ color: "var(--text-secondary)" }}>
                    {node.config.promptTemplate || "(uses upstream output)"}
                  </p>
                  {outgoing.length > 0 && (
                    <div className="space-y-1">
                      {outgoing.map((edge) => (
                        <div key={edge.id} className="flex items-center justify-between text-xs" style={{ color: "var(--text-secondary)" }}>
                          <span>{edge.sourcePort.toUpperCase()} → {nodeById.get(edge.targetNodeId)?.title ?? edge.targetNodeId}</span>
                          <button type="button" aria-label="Disconnect wire" onClick={() => mutateActive((wf) => ({ ...wf, edges: wf.edges.filter((x) => x.id !== edge.id) }))} className="p-1.5 min-w-[36px] min-h-[36px] flex items-center justify-center">
                            <Unlink className="w-3.5 h-3.5" />
                          </button>
                        </div>
                      ))}
                    </div>
                  )}
                  <div className="flex flex-wrap gap-2">
                    <button type="button" onClick={() => setSelectedNodeId(node.id)} className="px-3 py-1.5 rounded-xl border text-xs font-semibold min-h-[40px]" style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}>
                      Edit
                    </button>
                    {getOutputPorts(node).map((port) => (
                      <button key={port} type="button" onClick={() => setPendingWire({ nodeId: node.id, port })} className="px-3 py-1.5 rounded-xl border text-xs font-semibold flex items-center gap-1 min-h-[40px]" style={{ borderColor: "var(--border)", color: "var(--primary)" }}>
                        <Link2 className="w-3.5 h-3.5" /> Wire {port.toUpperCase()}
                      </button>
                    ))}
                    <button type="button" aria-label={`Delete ${node.title}`} onClick={() => mutateActive((wf) => ({ ...wf, nodes: wf.nodes.filter((n) => n.id !== node.id), edges: wf.edges.filter((e) => e.sourceNodeId !== node.id && e.targetNodeId !== node.id) }))} className="p-2 rounded-xl border min-w-[40px] min-h-[40px] flex items-center justify-center" style={{ borderColor: "var(--border)", color: "#EF4444" }}>
                      <Trash2 className="w-4 h-4" />
                    </button>
                  </div>
                </div>
              );
            })}
          </div>
        ) : (
          <div
            role="region"
            aria-label="Interactive workflow node canvas"
            className="relative flex-1 overflow-hidden touch-none select-none"
            style={{
              backgroundImage: "radial-gradient(var(--border-bright) 1px, transparent 1px)",
              backgroundSize: `${Math.max(14, 26 * zoom)}px ${Math.max(14, 26 * zoom)}px`,
              backgroundPosition: `${vp.panX}px ${vp.panY}px`
            }}
            onPointerDown={(e) => {
              if (e.target === e.currentTarget) {
                dragRef.current = { kind: "pan", startX: e.clientX, startY: e.clientY, originX: vp.panX, originY: vp.panY };
                e.currentTarget.setPointerCapture(e.pointerId);
              }
            }}
            onPointerMove={handlePointerMove}
            onPointerUp={() => { dragRef.current = null; }}
            onPointerCancel={() => { dragRef.current = null; }}
          >
            {/* Curved Bezier SVG Wires */}
            <svg className="absolute inset-0 w-full h-full pointer-events-none" aria-hidden="true">
              {activeWorkflow.edges.map((edge) => {
                const src = nodeById.get(edge.sourceNodeId);
                const dst = nodeById.get(edge.targetNodeId);
                if (!src || !dst) return null;
                const ports = getOutputPorts(src);
                const yFrac = ports.length === 2 ? (edge.sourcePort === "true" ? 0.38 : 0.72) : 0.55;
                const sx = vp.panX + (src.x + NODE_W) * zoom;
                const sy = vp.panY + (src.y + NODE_H * yFrac) * zoom;
                const ex = vp.panX + dst.x * zoom;
                const ey = vp.panY + (dst.y + NODE_H * 0.55) * zoom;
                const c = Math.max(46 * zoom, Math.abs(ex - sx) * 0.45);
                const active = runState.activeNodeId === src.id || runState.activeNodeId === dst.id;
                const stroke = active
                  ? "var(--primary)"
                  : edge.sourcePort === "true"
                    ? "#10B981"
                    : edge.sourcePort === "false"
                      ? "#F59E0B"
                      : runState.nodeResults[src.id]?.status === "SUCCESS"
                        ? "#10B981"
                        : "var(--border-bright)";
                return (
                  <path
                    key={edge.id}
                    d={`M ${sx} ${sy} C ${sx + c} ${sy}, ${ex - c} ${ey}, ${ex} ${ey}`}
                    fill="none"
                    stroke={stroke}
                    strokeWidth={(active ? 3.5 : 2.2) * zoom}
                    strokeDasharray={active ? "10 6" : undefined}
                  />
                );
              })}
            </svg>

            {/* Draggable Node Cards */}
            {activeWorkflow.nodes.map((node) => {
              const res = runState.nodeResults[node.id];
              const st = res?.status ?? "IDLE";
              const accent = nodeColor(node.type);
              const isSelected = node.id === selectedNodeId;
              const ports = getOutputPorts(node);
              return (
                <div
                  key={node.id}
                  role="button"
                  tabIndex={0}
                  aria-label={`${node.type}: ${node.title}, status ${st}`}
                  onClick={() => setSelectedNodeId(node.id)}
                  onKeyDown={(e) => {
                    if (e.key === "Enter" || e.key === " ") {
                      e.preventDefault();
                      setSelectedNodeId(node.id);
                    }
                  }}
                  onPointerDown={(e) => {
                    e.stopPropagation();
                    setSelectedNodeId(node.id);
                    dragRef.current = {
                      kind: "node",
                      nodeId: node.id,
                      startX: e.clientX,
                      startY: e.clientY,
                      originX: node.x,
                      originY: node.y
                    };
                    e.currentTarget.setPointerCapture(e.pointerId);
                  }}
                  onPointerMove={handlePointerMove}
                  onPointerUp={() => { dragRef.current = null; }}
                  className="absolute rounded-2xl p-3 flex flex-col justify-between border shadow-lg cursor-grab active:cursor-grabbing"
                  style={{
                    left: vp.panX + node.x * zoom,
                    top: vp.panY + node.y * zoom,
                    width: NODE_W * zoom,
                    height: NODE_H * zoom,
                    background: "var(--surface)",
                    borderColor: isSelected || st === "RUNNING" ? accent : st === "ERROR" ? "#EF4444" : "var(--border-bright)",
                    borderWidth: isSelected || st === "RUNNING" ? 2 : 1
                  }}
                >
                  <div className="flex items-center justify-between gap-1">
                    <span className="px-1.5 py-0.5 rounded text-[10px] font-mono font-bold" style={{ background: "var(--surface-elevated)", color: accent }}>
                      {NODE_TYPES.find((t) => t.type === node.type)?.short}
                    </span>
                    <span className="text-[10px] font-mono font-semibold" style={{ color: statusColor(st) }}>
                      {st}
                    </span>
                  </div>
                  <div className="text-xs font-bold truncate" style={{ color: "var(--text-primary)" }}>
                    {node.title}
                  </div>
                  <div className="text-[11px] truncate" style={{ color: "var(--text-secondary)" }}>
                    {node.type === "AI_AGENT"
                      ? `Persona: ${node.config.personaId}`
                      : node.type === "TOOL_EVENT"
                        ? node.config.toolAction
                        : node.type === "MCP_CONNECTOR"
                          ? node.config.connectorNameHint || node.config.mcpToolName
                          : node.type === "CONDITION"
                            ? `${node.config.conditionOperator} "${node.config.conditionValue}"`
                            : node.type === "TRIGGER"
                              ? "Entry point"
                              : "Final output"}
                  </div>

                  {/* Input Port */}
                  {node.type !== "TRIGGER" && (
                    <button
                      type="button"
                      aria-label={`Input port for ${node.title}`}
                      onPointerDown={(e) => e.stopPropagation()}
                      onClick={(e) => {
                        e.stopPropagation();
                        if (pendingWire) tryConnect(pendingWire.nodeId, pendingWire.port, node.id);
                        else setNotice("Click an output port first to wire nodes.");
                      }}
                      className="absolute -left-5 top-1/2 -translate-y-1/2 w-10 h-10 flex items-center justify-center rounded-full"
                    >
                      <span
                        className="w-3.5 h-3.5 rounded-full border-2"
                        style={{
                          background: pendingWire && pendingWire.nodeId !== node.id ? "var(--primary)" : "var(--surface)",
                          borderColor: pendingWire && pendingWire.nodeId !== node.id ? "var(--primary)" : accent
                        }}
                      />
                    </button>
                  )}

                  {/* Output Port(s) */}
                  {ports.map((port, idx) => {
                    const topPct = ports.length === 2 ? (idx === 0 ? "38%" : "72%") : "55%";
                    const pColor = port === "true" ? "#10B981" : port === "false" ? "#F59E0B" : accent;
                    const armed = pendingWire?.nodeId === node.id && pendingWire.port === port;
                    return (
                      <button
                        key={port}
                        type="button"
                        aria-label={`Output port ${port.toUpperCase()} for ${node.title}`}
                        onPointerDown={(e) => e.stopPropagation()}
                        onClick={(e) => {
                          e.stopPropagation();
                          setPendingWire(armed ? null : { nodeId: node.id, port });
                        }}
                        className="absolute -right-5 -translate-y-1/2 w-10 h-10 flex items-center justify-center rounded-full"
                        style={{ top: topPct }}
                      >
                        <span
                          className="w-3.5 h-3.5 rounded-full border-2"
                          style={{ background: armed ? pColor : "var(--surface)", borderColor: pColor }}
                        />
                      </button>
                    );
                  })}
                </div>
              );
            })}
          </div>
        )}

        {/* Docked Node Inspector */}
        {selectedNode && (
          <aside
            className="w-full max-w-[330px] border-l p-4 overflow-y-auto space-y-3 z-20"
            style={{ background: "var(--surface)", borderColor: "var(--border)" }}
          >
            <div className="flex items-center justify-between">
              <h2 className="text-sm font-bold" style={{ color: nodeColor(selectedNode.type) }}>
                {selectedNode.type}
              </h2>
              <div className="flex gap-1">
                <button
                  type="button"
                  aria-label="Delete selected node"
                  onClick={() => {
                    mutateActive((wf) => ({
                      ...wf,
                      nodes: wf.nodes.filter((n) => n.id !== selectedNode.id),
                      edges: wf.edges.filter((e) => e.sourceNodeId !== selectedNode.id && e.targetNodeId !== selectedNode.id)
                    }));
                    setSelectedNodeId(null);
                  }}
                  className="p-2 rounded-xl border min-w-[36px] min-h-[36px] flex items-center justify-center"
                  style={{ borderColor: "var(--border)", color: "#EF4444" }}
                >
                  <Trash2 className="w-4 h-4" />
                </button>
                <button
                  type="button"
                  aria-label="Close inspector"
                  onClick={() => setSelectedNodeId(null)}
                  className="p-2 rounded-xl border min-w-[36px] min-h-[36px] flex items-center justify-center"
                  style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
                >
                  <X className="w-4 h-4" />
                </button>
              </div>
            </div>

            <label className="block space-y-1 text-xs">
              <span style={{ color: "var(--text-secondary)" }}>Title</span>
              <input
                type="text"
                value={selectedNode.title}
                onChange={(e) => mutateActive((wf) => ({ ...wf, nodes: wf.nodes.map((n) => (n.id === selectedNode.id ? { ...n, title: e.target.value } : n)) }))}
                className="w-full rounded-xl border px-3 py-2 text-xs bg-transparent min-h-[40px]"
                style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
              />
            </label>

            {selectedNode.type === "AI_AGENT" && (
              <label className="block space-y-1 text-xs">
                <span style={{ color: "var(--text-secondary)" }}>Persona / Mind Mode</span>
                <select
                  value={selectedNode.config.personaId}
                  onChange={(e) => mutateActive((wf) => ({ ...wf, nodes: wf.nodes.map((n) => (n.id === selectedNode.id ? { ...n, config: { ...n.config, personaId: e.target.value } } : n)) }))}
                  className="w-full rounded-xl border px-3 py-2 text-xs min-h-[40px]"
                  style={{ borderColor: "var(--border)", color: "var(--text-primary)", background: "var(--surface-elevated)" }}
                >
                  <option value="auto">Auto</option>
                  {COMPANION_MIND_MODES.map((c) => <option key={c.id} value={c.id}>{c.codename}</option>)}
                  {customPersonas.map((p) => <option key={p.id} value={p.id}>{p.codename} (Custom)</option>)}
                </select>
              </label>
            )}

            {selectedNode.type === "TOOL_EVENT" && (
              <>
                <label className="block space-y-1 text-xs">
                  <span style={{ color: "var(--text-secondary)" }}>Tool Action</span>
                  <select
                    value={selectedNode.config.toolAction}
                    onChange={(e) => mutateActive((wf) => ({ ...wf, nodes: wf.nodes.map((n) => (n.id === selectedNode.id ? { ...n, config: { ...n.config, toolAction: e.target.value as WorkflowToolAction } } : n)) }))}
                    className="w-full rounded-xl border px-3 py-2 text-xs min-h-[40px]"
                    style={{ borderColor: "var(--border)", color: "var(--text-primary)", background: "var(--surface-elevated)" }}
                  >
                    <option value="WEB_SEARCH">Web Search</option>
                    <option value="READ_WEBPAGE">Read Webpage</option>
                    <option value="SAVE_MEMORY">Save to Memory Vault</option>
                    <option value="PLAY_SFX">Play Sound Alert</option>
                    <option value="SPEAK_TTS">Speak via Voice (TTS)</option>
                  </select>
                </label>
                {selectedNode.config.toolAction === "SAVE_MEMORY" && (
                  <label className="block space-y-1 text-xs">
                    <span style={{ color: "var(--text-secondary)" }}>Vault Fact Title</span>
                    <input
                      type="text"
                      value={selectedNode.config.memoryTitle}
                      onChange={(e) => mutateActive((wf) => ({ ...wf, nodes: wf.nodes.map((n) => (n.id === selectedNode.id ? { ...n, config: { ...n.config, memoryTitle: e.target.value } } : n)) }))}
                      className="w-full rounded-xl border px-3 py-2 text-xs bg-transparent min-h-[40px]"
                      style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
                    />
                  </label>
                )}
              </>
            )}

            {selectedNode.type === "MCP_CONNECTOR" && (
              <>
                <label className="block space-y-1 text-xs">
                  <span style={{ color: "var(--text-secondary)" }}>Connector</span>
                  <select
                    value={selectedNode.config.connectorId ?? ""}
                    onChange={(e) => {
                      const val = Number(e.target.value) || null;
                      const found = connectors.find((c) => c.id === val);
                      mutateActive((wf) => ({
                        ...wf,
                        nodes: wf.nodes.map((n) =>
                          n.id === selectedNode.id
                            ? { ...n, config: { ...n.config, connectorId: val, connectorNameHint: found?.name ?? "" } }
                            : n
                        )
                      }));
                    }}
                    className="w-full rounded-xl border px-3 py-2 text-xs min-h-[40px]"
                    style={{ borderColor: "var(--border)", color: "var(--text-primary)", background: "var(--surface-elevated)" }}
                  >
                    <option value="">Select MCP Connector...</option>
                    {connectors.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
                  </select>
                </label>
                <label className="block space-y-1 text-xs">
                  <span style={{ color: "var(--text-secondary)" }}>Tool Name</span>
                  <input
                    type="text"
                    value={selectedNode.config.mcpToolName}
                    onChange={(e) => mutateActive((wf) => ({ ...wf, nodes: wf.nodes.map((n) => (n.id === selectedNode.id ? { ...n, config: { ...n.config, mcpToolName: e.target.value } } : n)) }))}
                    className="w-full rounded-xl border px-3 py-2 text-xs bg-transparent min-h-[40px]"
                    style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
                  />
                </label>
              </>
            )}

            {selectedNode.type === "CONDITION" && (
              <>
                <label className="block space-y-1 text-xs">
                  <span style={{ color: "var(--text-secondary)" }}>Operator</span>
                  <select
                    value={selectedNode.config.conditionOperator}
                    onChange={(e) => mutateActive((wf) => ({ ...wf, nodes: wf.nodes.map((n) => (n.id === selectedNode.id ? { ...n, config: { ...n.config, conditionOperator: e.target.value as ConditionOperator } } : n)) }))}
                    className="w-full rounded-xl border px-3 py-2 text-xs min-h-[40px]"
                    style={{ borderColor: "var(--border)", color: "var(--text-primary)", background: "var(--surface-elevated)" }}
                  >
                    <option value="CONTAINS">Contains</option>
                    <option value="EQUALS">Equals</option>
                    <option value="REGEX">Matches Regex</option>
                    <option value="NOT_EMPTY">Is Not Empty</option>
                  </select>
                </label>
                {selectedNode.config.conditionOperator !== "NOT_EMPTY" && (
                  <label className="block space-y-1 text-xs">
                    <span style={{ color: "var(--text-secondary)" }}>Match Value</span>
                    <input
                      type="text"
                      value={selectedNode.config.conditionValue}
                      onChange={(e) => mutateActive((wf) => ({ ...wf, nodes: wf.nodes.map((n) => (n.id === selectedNode.id ? { ...n, config: { ...n.config, conditionValue: e.target.value } } : n)) }))}
                      className="w-full rounded-xl border px-3 py-2 text-xs bg-transparent min-h-[40px]"
                      style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
                    />
                  </label>
                )}
              </>
            )}

            {selectedNode.type === "OUTPUT" && (
              <div className="space-y-2 text-xs">
                <label className="flex items-center justify-between gap-2">
                  <span>Also post result to Chat</span>
                  <input type="checkbox" checked={selectedNode.config.sendToChat} onChange={(e) => mutateActive((wf) => ({ ...wf, nodes: wf.nodes.map((n) => (n.id === selectedNode.id ? { ...n, config: { ...n.config, sendToChat: e.target.checked } } : n)) }))} />
                </label>
                <label className="flex items-center justify-between gap-2">
                  <span>Speak output aloud (TTS)</span>
                  <input type="checkbox" checked={selectedNode.config.speakOutput} onChange={(e) => mutateActive((wf) => ({ ...wf, nodes: wf.nodes.map((n) => (n.id === selectedNode.id ? { ...n, config: { ...n.config, speakOutput: e.target.checked } } : n)) }))} />
                </label>
              </div>
            )}

            <label className="block space-y-1 text-xs">
              <span style={{ color: "var(--text-secondary)" }}>Prompt / Input Template</span>
              <textarea
                rows={4}
                value={selectedNode.config.promptTemplate}
                onChange={(e) => mutateActive((wf) => ({ ...wf, nodes: wf.nodes.map((n) => (n.id === selectedNode.id ? { ...n, config: { ...n.config, promptTemplate: e.target.value } } : n)) }))}
                className="w-full rounded-xl border p-2.5 text-xs bg-transparent font-mono"
                style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
              />
            </label>

            {selectedNode.type !== "TRIGGER" && (
              <div className="flex flex-wrap gap-1.5">
                {["{{input}}", "{{last.output}}", ...activeWorkflow.nodes.filter((n) => n.id !== selectedNode.id).slice(0, 3).map((n) => `{{${n.id}.output}}`)].map((tok) => (
                  <button
                    key={tok}
                    type="button"
                    onClick={() => mutateActive((wf) => ({ ...wf, nodes: wf.nodes.map((n) => (n.id === selectedNode.id ? { ...n, config: { ...n.config, promptTemplate: `${n.config.promptTemplate} ${tok}`.trim() } } : n)) }))}
                    className="px-2 py-1 rounded-lg border text-[10px] font-mono"
                    style={{ borderColor: "var(--border)", color: "var(--primary)", background: "var(--surface-elevated)" }}
                  >
                    {tok}
                  </button>
                ))}
              </div>
            )}

            {runState.nodeResults[selectedNode.id] && runState.nodeResults[selectedNode.id].status !== "IDLE" && (
              <div className="rounded-xl border p-3 space-y-1 text-xs" style={{ borderColor: statusColor(runState.nodeResults[selectedNode.id].status), background: "var(--surface-elevated)" }}>
                <div className="font-mono font-bold" style={{ color: statusColor(runState.nodeResults[selectedNode.id].status) }}>
                  {runState.nodeResults[selectedNode.id].status} • {runState.nodeResults[selectedNode.id].durationMs}ms
                </div>
                <p className="whitespace-pre-wrap break-words" style={{ color: "var(--text-primary)" }}>
                  {runState.nodeResults[selectedNode.id].errorMessage || runState.nodeResults[selectedNode.id].outputText || "(empty)"}
                </p>
              </div>
            )}
          </aside>
        )}
      </div>

      {/* Collapsible Run Trace Drawer */}
      {showTrace && (
        <section className="border-t p-3 max-h-[200px] overflow-y-auto space-y-2" style={{ background: "var(--surface)", borderColor: "var(--border)" }}>
          <div className="flex items-center justify-between">
            <h2 className="text-xs font-bold" style={{ color: "var(--text-primary)" }}>Execution Trace</h2>
            <button type="button" aria-label="Close trace" onClick={() => setShowTrace(false)} className="p-1"><X className="w-4 h-4" /></button>
          </div>
          <div className="grid sm:grid-cols-2 lg:grid-cols-3 gap-2">
            {activeWorkflow.nodes.map((node) => {
              const res = runState.nodeResults[node.id];
              const st = res?.status ?? "IDLE";
              return (
                <div key={node.id} className="rounded-xl border p-2 text-xs space-y-1" style={{ borderColor: statusColor(st), background: "var(--surface-elevated)" }}>
                  <div className="flex items-center justify-between gap-2">
                    <span className="font-bold truncate">{node.title}</span>
                    <span className="font-mono text-[10px]" style={{ color: statusColor(st) }}>
                      {res?.durationMs ? `${res.durationMs}ms` : st}
                    </span>
                  </div>
                  {(res?.errorMessage || res?.outputText) && (
                    <p className="text-[11px] line-clamp-2" style={{ color: "var(--text-secondary)" }}>
                      {res.errorMessage || res.outputText}
                    </p>
                  )}
                </div>
              );
            })}
          </div>
        </section>
      )}

      {/* Add Node Modal */}
      {showAddModal && (
        <div className="fixed inset-0 z-50 bg-black/60 flex items-center justify-center p-4" role="dialog" aria-modal="true" aria-label="Add workflow node">
          <div className="obsidian-glass-panel rounded-2xl p-4 w-full max-w-md space-y-2.5 border" style={{ background: "var(--surface)", borderColor: "var(--border-bright)" }}>
            <div className="flex items-center justify-between">
              <h2 className="text-sm font-bold">Add Node</h2>
              <button type="button" onClick={() => setShowAddModal(false)} aria-label="Close"><X className="w-4 h-4" /></button>
            </div>
            {NODE_TYPES.map((t) => (
              <button
                key={t.type}
                type="button"
                onClick={() => handleAddNode(t.type)}
                className="w-full text-left p-3 rounded-xl border flex items-center gap-3 min-h-[48px]"
                style={{ background: "var(--surface-elevated)", borderColor: "var(--border)" }}
              >
                <span className="px-2 py-1 rounded font-mono text-[11px] font-bold" style={{ color: t.color, background: "var(--surface)" }}>{t.short}</span>
                <div>
                  <div className="text-xs font-bold">{t.label}</div>
                  <div className="text-[11px]" style={{ color: "var(--text-secondary)" }}>{t.desc}</div>
                </div>
              </button>
            ))}
          </div>
        </div>
      )}

      {/* Library & Templates Modal */}
      {showLibrary && (
        <div className="fixed inset-0 z-50 bg-black/60 flex items-center justify-center p-4" role="dialog" aria-modal="true" aria-label="Workflow library">
          <div className="obsidian-glass-panel rounded-2xl p-4 w-full max-w-md max-h-[80vh] overflow-y-auto space-y-3 border" style={{ background: "var(--surface)", borderColor: "var(--border-bright)" }}>
            <div className="flex items-center justify-between">
              <h2 className="text-sm font-bold">Workflows & Templates</h2>
              <button type="button" onClick={() => setShowLibrary(false)} aria-label="Close"><X className="w-4 h-4" /></button>
            </div>
            <button
              type="button"
              onClick={() => {
                const blank: WorkflowDefinition = {
                  id: makeId("wf"),
                  name: `Workflow ${workflows.length + 1}`,
                  description: "",
                  schemaVersion: 1,
                  viewport: { panX: 0, panY: 0, zoom: 1 },
                  updatedAt: Date.now(),
                  nodes: [{ id: makeId("trg"), type: "TRIGGER", title: "Manual Input", x: 60, y: 140, config: defaultNodeConfig({ promptTemplate: "Hello Icynigma!" }) }],
                  edges: []
                };
                setWorkflows((prev) => [blank, ...prev]);
                setActiveId(blank.id);
                setShowLibrary(false);
              }}
              className="w-full py-2.5 rounded-xl text-xs font-bold min-h-[44px]"
              style={{ background: "var(--primary)", color: "var(--primary-fg)" }}
            >
              + New Blank Workflow
            </button>
            <div className="space-y-2">
              <h3 className="text-[11px] font-bold uppercase" style={{ color: "var(--primary)" }}>Saved Locally ({workflows.length})</h3>
              {workflows.map((wf) => (
                <div key={wf.id} className="p-2.5 rounded-xl border flex items-center justify-between gap-2" style={{ background: wf.id === activeWorkflow.id ? "var(--surface-elevated)" : "transparent", borderColor: wf.id === activeWorkflow.id ? "var(--primary)" : "var(--border)" }}>
                  <button type="button" className="flex-1 text-left" onClick={() => { setActiveId(wf.id); setShowLibrary(false); }}>
                    <div className="text-xs font-bold">{wf.name}</div>
                    <div className="text-[11px]" style={{ color: "var(--text-secondary)" }}>{wf.nodes.length} nodes • {wf.edges.length} wires</div>
                  </button>
                  {workflows.length > 1 && (
                    <button type="button" aria-label={`Delete ${wf.name}`} onClick={() => setWorkflows((prev) => prev.filter((x) => x.id !== wf.id))} className="p-1.5" style={{ color: "#EF4444" }}>
                      <Trash2 className="w-4 h-4" />
                    </button>
                  )}
                </div>
              ))}
            </div>
            <div className="space-y-2">
              <h3 className="text-[11px] font-bold uppercase" style={{ color: "var(--primary)" }}>Starter Templates</h3>
              {createWorkflowTemplates().map((tpl) => (
                <button
                  key={tpl.id}
                  type="button"
                  onClick={() => {
                    const fresh = { ...tpl, id: makeId("wf"), updatedAt: Date.now() };
                    setWorkflows((prev) => [fresh, ...prev]);
                    setActiveId(fresh.id);
                    setShowLibrary(false);
                  }}
                  className="w-full text-left p-2.5 rounded-xl border"
                  style={{ background: "var(--surface-elevated)", borderColor: "var(--border)" }}
                >
                  <div className="text-xs font-bold">{tpl.name}</div>
                  <div className="text-[11px]" style={{ color: "var(--text-secondary)" }}>{tpl.description}</div>
                </button>
              ))}
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
