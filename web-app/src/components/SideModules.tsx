import React, { useEffect, useState } from "react";
import {
  ArrowLeft,
  BookmarkCheck,
  CheckCircle2,
  Code2,
  Home,
  MousePointerClick,
  Network,
  Play,
  Plus,
  RefreshCw,
  ShieldCheck,
  Trash2,
  AlertTriangle
} from "lucide-react";
import type { AutomationTask, GraphEdge, GraphNode } from "../types/models";
import type { SimulatorDeviceState } from "../services/controlRoomEngine";
import {
  fetchPostComments,
  fetchSubredditFeed,
  formatPostWithComments,
  runCodeHealthAudit,
  type CodeAuditCheck,
  type RedditPostItem
} from "../services/codeRedditClient";

export const ControlRoomView: React.FC<{
  simState: SimulatorDeviceState;
  nodes: GraphNode[];
  edges: GraphEdge[];
  tasks: AutomationTask[];
  syncStatus: string;
  logs: string[];
  onBack: () => void;
  onExecuteTask: (prompt: string) => void;
  onSimulatorClick: (text: string) => void;
  onSimulatorBack: () => void;
  onSimulatorHome: () => void;
  onAddNode: (label: string, category: string) => void;
  onDeleteNode: (id: number) => void;
  onSaveCheckpoint: () => void;
  onSyncNow: () => void;
}> = ({
  simState,
  nodes,
  edges,
  tasks,
  syncStatus,
  logs,
  onBack,
  onExecuteTask,
  onSimulatorClick,
  onSimulatorBack,
  onSimulatorHome,
  onAddNode,
  onDeleteNode,
  onSaveCheckpoint,
  onSyncNow
}) => {
  const [prompt, setPrompt] = useState("");
  const [newNodeLabel, setNewNodeLabel] = useState("");
  const [newNodeCat, setNewNodeCat] = useState("FACT");

  return (
    <div className="max-w-5xl mx-auto w-full p-4 space-y-4 overflow-y-auto h-full">
      {/* Header */}
      <div className="obsidian-glass-panel rounded-2xl p-3.5 flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={onBack}
            className="p-2 rounded-xl border min-w-[44px] min-h-[44px] flex items-center justify-center"
            style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
            aria-label="Back to Icynigma.ai"
          >
            <ArrowLeft className="w-4 h-4" />
          </button>
          <div>
            <h1 className="text-base font-bold tracking-wide" style={{ color: "var(--text-primary)" }}>
              CONTROLROOM • OPEN-JARVIS
            </h1>
            <p className="text-xs" style={{ color: "var(--primary)" }}>
              Side Module • Browser Simulator & IndexedDB Graphify
            </p>
          </div>
        </div>
        <button
          type="button"
          onClick={onSaveCheckpoint}
          className="px-4 py-2 rounded-xl text-xs font-semibold border flex items-center gap-1.5 min-h-[44px]"
          style={{ borderColor: "var(--tertiary)", color: "var(--tertiary)" }}
        >
          <BookmarkCheck className="w-4 h-4" /> Checkpoint
        </button>
      </div>

      {/* Autonomous Task Planner */}
      <div className="obsidian-glass-panel rounded-2xl p-4 space-y-3">
        <h2 className="text-sm font-bold" style={{ color: "var(--text-primary)" }}>
          Autonomous Task Planner
        </h2>
        <div className="flex flex-wrap gap-2">
          {["Open Wi-Fi settings", "Toggle Bluetooth", "Remember prefer dark mode", "Go Home"].map((cmd) => (
            <button
              key={cmd}
              type="button"
              onClick={() => setPrompt(cmd)}
              className="px-3 py-1.5 rounded-xl text-xs border"
              style={{ background: "var(--surface-elevated)", borderColor: "var(--border)", color: "var(--primary)" }}
            >
              {cmd}
            </button>
          ))}
        </div>
        <form
          onSubmit={(e) => {
            e.preventDefault();
            if (!prompt.trim()) return;
            onExecuteTask(prompt.trim());
            setPrompt("");
          }}
          className="flex flex-col sm:flex-row gap-2"
        >
          <input
            type="text"
            value={prompt}
            onChange={(e) => setPrompt(e.target.value)}
            placeholder="e.g. Open Wi-Fi settings, Toggle Bluetooth..."
            className="flex-1 rounded-xl px-3 py-2 text-sm border bg-transparent min-h-[44px]"
            style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
          />
          <button
            type="submit"
            disabled={!prompt.trim()}
            className="px-4 py-2 rounded-xl text-sm font-semibold flex items-center justify-center gap-1.5 min-h-[44px] disabled:opacity-50"
            style={{ background: "var(--primary)", color: "var(--primary-fg)" }}
          >
            <Play className="w-4 h-4" /> Run Task
          </button>
        </form>
      </div>

      {/* Interactive Simulator & IndexedDB Graphify Inspector */}
      <div className="grid md:grid-cols-2 gap-4">
        <div className="obsidian-glass-panel rounded-2xl p-4 space-y-2.5">
          <div className="flex items-center justify-between">
            <div>
              <p className="text-[11px] font-bold uppercase" style={{ color: "var(--primary)" }}>
                SIMULATOR SCREEN TREE
              </p>
              <p className="text-sm font-semibold" style={{ color: "var(--text-primary)" }}>
                {simState.activeScreenTitle} ({simState.nodes.length} nodes)
              </p>
            </div>
            <div className="flex items-center gap-1">
              <button
                type="button"
                onClick={onSimulatorBack}
                className="p-2 rounded-xl border min-w-[40px] min-h-[40px]"
                style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
                aria-label="Simulator Back"
              >
                <ArrowLeft className="w-4 h-4" />
              </button>
              <button
                type="button"
                onClick={onSimulatorHome}
                className="p-2 rounded-xl border min-w-[40px] min-h-[40px]"
                style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
                aria-label="Simulator Home"
              >
                <Home className="w-4 h-4" />
              </button>
            </div>
          </div>
          <p className="text-xs font-mono" style={{ color: "var(--positive)" }}>
            Last Gesture: {simState.lastGestureNote}
          </p>
          <div className="space-y-2">
            {simState.nodes.map((n, i) => (
              <button
                key={`${n.text}-${i}`}
                type="button"
                onClick={() => onSimulatorClick(n.text)}
                className="w-full p-2.5 rounded-xl border text-left flex items-center justify-between min-h-[48px]"
                style={{ background: "var(--surface-elevated)", borderColor: "var(--border)" }}
              >
                <div>
                  <p className="text-sm font-medium" style={{ color: "var(--text-primary)" }}>
                    {n.text}
                  </p>
                  <p className="text-[11px] font-mono" style={{ color: "var(--text-secondary)" }}>
                    {n.className} • {n.bounds}
                  </p>
                </div>
                <MousePointerClick className="w-4 h-4 shrink-0" style={{ color: "var(--primary)" }} />
              </button>
            ))}
          </div>
        </div>

        {/* IndexedDB Graphify & Bidirectional Sync */}
        <div className="obsidian-glass-panel rounded-2xl p-4 space-y-2.5">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="flex items-center gap-1.5">
              <Network className="w-4 h-4" style={{ color: "var(--tertiary)" }} />
              <span className="text-xs font-bold uppercase" style={{ color: "var(--tertiary)" }}>
                GRAPHIFY ({nodes.length} Nodes • {edges.length} Edges)
              </span>
            </div>
            <button
              type="button"
              onClick={onSyncNow}
              className="px-3 py-1.5 rounded-xl text-xs font-semibold border flex items-center gap-1.5 min-h-[38px]"
              style={{ borderColor: "var(--tertiary)", color: "var(--tertiary)" }}
            >
              <RefreshCw className="w-3.5 h-3.5" /> Sync
            </button>
          </div>
          <p className="text-[11px] font-mono" style={{ color: "var(--text-secondary)" }}>
            {syncStatus}
          </p>

          <form
            onSubmit={(e) => {
              e.preventDefault();
              if (!newNodeLabel.trim()) return;
              onAddNode(newNodeLabel.trim(), newNodeCat);
              setNewNodeLabel("");
            }}
            className="flex gap-2"
          >
            <input
              type="text"
              value={newNodeLabel}
              onChange={(e) => setNewNodeLabel(e.target.value)}
              placeholder="New Graphify node..."
              className="flex-1 rounded-xl px-2.5 py-1.5 text-xs border bg-transparent min-h-[40px]"
              style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
            />
            <select
              value={newNodeCat}
              onChange={(e) => setNewNodeCat(e.target.value)}
              className="rounded-xl px-2 py-1.5 text-xs border bg-transparent min-h-[40px]"
              style={{ borderColor: "var(--border)", color: "var(--text-primary)", background: "var(--surface)" }}
            >
              <option value="FACT">FACT</option>
              <option value="INTENT">INTENT</option>
              <option value="APP">APP</option>
            </select>
            <button
              type="submit"
              className="px-3 py-1.5 rounded-xl text-xs font-semibold min-h-[40px]"
              style={{ background: "var(--primary)", color: "var(--primary-fg)" }}
            >
              <Plus className="w-4 h-4" />
            </button>
          </form>

          <div className="space-y-1.5 max-h-60 overflow-y-auto">
            {nodes.slice(0, 10).map((node) => (
              <div
                key={node.id}
                className="p-2.5 rounded-xl border flex items-center justify-between gap-2"
                style={{ background: "var(--surface-elevated)", borderColor: "var(--border)" }}
              >
                <div className="min-w-0">
                  <p className="text-xs font-semibold truncate" style={{ color: "var(--text-primary)" }}>
                    #{node.id} {node.label}
                  </p>
                  <p className="text-[11px] font-mono truncate" style={{ color: "var(--primary)" }}>
                    {node.category} [{node.checkpointTag}]
                  </p>
                </div>
                <button
                  type="button"
                  onClick={() => onDeleteNode(node.id)}
                  aria-label="Delete graph node"
                  className="p-1.5 rounded-lg"
                  style={{ color: "var(--text-muted)" }}
                >
                  <Trash2 className="w-3.5 h-3.5" />
                </button>
              </div>
            ))}
          </div>
        </div>
      </div>

      {/* Trace & Persisted Tasks */}
      <div className="obsidian-glass-panel rounded-2xl p-4 space-y-2">
        <h3 className="text-xs font-bold uppercase tracking-wider" style={{ color: "var(--primary)" }}>
          Agent Execution Trace ({tasks.length} Persisted Runs)
        </h3>
        <div className="space-y-1 font-mono text-xs max-h-44 overflow-y-auto">
          {logs.slice(-10).map((line, idx) => (
            <p
              key={idx}
              style={{
                color: line.startsWith(">>>")
                  ? "var(--primary)"
                  : line.startsWith("<<<")
                    ? "var(--positive)"
                    : "var(--text-secondary)"
              }}
            >
              {line}
            </p>
          ))}
        </div>
      </div>
    </div>
  );
};

export const CodeRedditView: React.FC<{
  themeCount: number;
  coreFactsCount: number;
  graphNodesCount: number;
  syncStatus: string;
  onBack: () => void;
}> = ({ themeCount, coreFactsCount, graphNodesCount, syncStatus, onBack }) => {
  const subreddits = ["r/programming", "r/androiddev", "r/LocalLLaMA", "r/rust", "r/reactjs"];
  const [selectedSub, setSelectedSub] = useState("r/programming");
  const [posts, setPosts] = useState<RedditPostItem[]>([]);
  const [selectedPost, setSelectedPost] = useState<RedditPostItem | null>(null);
  const [editorText, setEditorText] = useState("// Loading subreddit IDE buffer...");
  const [sourceNote, setSourceNote] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);
  const [audits, setAudits] = useState<CodeAuditCheck[]>([]);

  const loadFeed = async (sub: string) => {
    setSelectedSub(sub);
    setLoading(true);
    const { posts: fetched, sourceNote: note } = await fetchSubredditFeed(sub);
    setPosts(fetched);
    setSelectedPost(fetched[0] ?? null);
    setEditorText(fetched[0]?.codeSnippet ?? "// No posts returned.");
    setSourceNote(note);
    setLoading(false);
  };

  useEffect(() => {
    void loadFeed(selectedSub);
    setAudits(runCodeHealthAudit({ themeCount, coreFactsCount, graphNodesCount, syncStatus }));
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [themeCount, coreFactsCount, graphNodesCount, syncStatus]);

  const handleSelectPost = async (post: RedditPostItem) => {
    setSelectedPost(post);
    setEditorText(post.codeSnippet);
    const comments = await fetchPostComments(post);
    setEditorText(formatPostWithComments(post, comments));
  };

  return (
    <div className="max-w-6xl mx-auto w-full p-4 space-y-3 overflow-y-auto h-full">
      {/* IDE Header */}
      <div className="obsidian-glass-panel rounded-2xl p-3 flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={onBack}
            className="p-2 rounded-xl border min-w-[44px] min-h-[44px] flex items-center justify-center"
            style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
            aria-label="Back to Icynigma.ai"
          >
            <ArrowLeft className="w-4 h-4" />
          </button>
          <Code2 className="w-5 h-5" style={{ color: "var(--primary)" }} />
          <div>
            <h1 className="text-sm font-bold font-mono" style={{ color: "var(--text-primary)" }}>
              CodeReddit • {selectedPost ? `thread_${selectedPost.id}.rs` : "feed.rs"}
            </h1>
            <p className="text-xs" style={{ color: "var(--text-secondary)" }}>
              Side IDE Browser & Module Health Tracker
            </p>
          </div>
        </div>

        <button
          type="button"
          onClick={() => {
            void loadFeed(selectedSub);
            setAudits(runCodeHealthAudit({ themeCount, coreFactsCount, graphNodesCount, syncStatus }));
          }}
          className="px-3.5 py-2 rounded-xl text-xs font-semibold border flex items-center gap-1.5 min-h-[40px]"
          style={{ borderColor: "var(--primary)", color: "var(--primary)" }}
        >
          <RefreshCw className={`w-3.5 h-3.5 ${loading ? "animate-spin" : ""}`} /> Refresh & Audit
        </button>
      </div>

      {/* Subreddit Chips */}
      <div className="flex items-center gap-2 overflow-x-auto pb-1">
        {subreddits.map((sub) => {
          const active = selectedSub === sub;
          return (
            <button
              key={sub}
              type="button"
              onClick={() => void loadFeed(sub)}
              className="px-3 py-1.5 rounded-full text-xs font-mono font-semibold border whitespace-nowrap"
              style={{
                background: active ? "var(--primary)" : "var(--surface)",
                color: active ? "var(--primary-fg)" : "var(--text-primary)",
                borderColor: active ? "var(--primary)" : "var(--border)"
              }}
            >
              {sub}
            </button>
          );
        })}
      </div>

      {sourceNote && (
        <div
          className="rounded-xl px-3 py-2 text-xs border"
          style={{ borderColor: "var(--warning)", color: "var(--warning)", background: "var(--surface)" }}
        >
          {sourceNote}
        </div>
      )}

      {/* Split Explorer + Rust IDE Buffer */}
      <div className="grid md:grid-cols-12 gap-3">
        <div className="md:col-span-5 obsidian-glass-panel rounded-2xl p-3 space-y-2 max-h-96 overflow-y-auto">
          <p className="text-[11px] font-mono font-bold uppercase" style={{ color: "var(--primary)" }}>
            EXPLORER ({posts.length} THREADS)
          </p>
          {posts.map((p) => {
            const active = selectedPost?.id === p.id;
            return (
              <button
                key={p.id}
                type="button"
                onClick={() => void handleSelectPost(p)}
                className="w-full p-2.5 rounded-xl border text-left space-y-1"
                style={{
                  background: active ? "var(--surface-elevated)" : "var(--surface)",
                  borderColor: active ? "var(--primary)" : "var(--border)"
                }}
              >
                <p className="text-xs font-semibold line-clamp-2" style={{ color: "var(--text-primary)" }}>
                  {p.title}
                </p>
                <p className="text-[11px] font-mono" style={{ color: "var(--text-secondary)" }}>
                  u/{p.author} • ▲{p.score} • {p.numComments} comments
                </p>
              </button>
            );
          })}
        </div>

        <div className="md:col-span-7 obsidian-glass-panel rounded-2xl p-3 max-h-96 overflow-auto">
          <pre className="text-xs font-mono whitespace-pre-wrap leading-relaxed" style={{ color: "var(--text-primary)" }}>
            {editorText}
          </pre>
        </div>
      </div>

      {/* Live App & Code Tracker Panel */}
      <div className="obsidian-glass-panel rounded-2xl p-4 space-y-2.5">
        <div className="flex items-center gap-2">
          <ShieldCheck className="w-4 h-4" style={{ color: "var(--positive)" }} />
          <h2 className="text-xs font-bold uppercase tracking-wider" style={{ color: "var(--positive)" }}>
            CodeReddit Module Integrity & Sync Tracker
          </h2>
        </div>
        <div className="grid sm:grid-cols-2 gap-2.5">
          {audits.map((a) => (
            <div
              key={a.module}
              className="p-3 rounded-xl border flex items-start gap-2.5"
              style={{ background: "var(--surface-elevated)", borderColor: "var(--border)" }}
            >
              {a.status === "PASS" ? (
                <CheckCircle2 className="w-4 h-4 shrink-0 mt-0.5" style={{ color: "var(--positive)" }} />
              ) : (
                <AlertTriangle className="w-4 h-4 shrink-0 mt-0.5" style={{ color: "var(--warning)" }} />
              )}
              <div>
                <p className="text-xs font-bold" style={{ color: "var(--text-primary)" }}>
                  {a.module}
                </p>
                <p className="text-[11px] mt-0.5" style={{ color: "var(--text-secondary)" }}>
                  {a.detail}
                </p>
              </div>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
};
