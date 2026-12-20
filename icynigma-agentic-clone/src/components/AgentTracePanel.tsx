import React, { useState } from "react";
import { Activity, CheckCircle2, ChevronDown, ChevronRight, AlertTriangle, Loader2 } from "lucide-react";
import type { AgentToolCallEvent } from "../core/types";

export const AgentTracePanel: React.FC<{
  events: AgentToolCallEvent[];
  compact?: boolean;
}> = ({ events, compact = false }) => {
  const [expandedId, setExpandedId] = useState<string | null>(null);

  if (events.length === 0) {
    return compact ? null : (
      <div className="glass-panel rounded-2xl p-4 text-xs" style={{ color: "var(--text-secondary)" }}>
        <div className="flex items-center gap-2 font-semibold mb-1" style={{ color: "var(--primary)" }}>
          <Activity className="w-4 h-4" /> Agent Trace Ready
        </div>
        Tool calls from Mistral Agents and Firebase AI Logic appear here with latency, sanitized inputs, and results.
      </div>
    );
  }

  return (
    <div className={compact ? "space-y-1.5 mt-2" : "space-y-2"}>
      {!compact && (
        <div className="flex items-center gap-2 text-xs font-bold uppercase tracking-wider px-1" style={{ color: "var(--primary)" }}>
          <Activity className="w-3.5 h-3.5" /> Tool Trace ({events.length})
        </div>
      )}
      {events.map((ev) => {
        const isOpen = expandedId === ev.id;
        return (
          <div
            key={ev.id}
            className="rounded-xl border overflow-hidden text-xs"
            style={{ background: "var(--surface-elevated)", borderColor: "var(--border)" }}
          >
            <button
              type="button"
              onClick={() => setExpandedId(isOpen ? null : ev.id)}
              className="w-full px-3 py-2 flex items-center justify-between gap-2 text-left min-h-[44px]"
            >
              <div className="flex items-center gap-2 min-w-0">
                {ev.status === "running" && <Loader2 className="w-3.5 h-3.5 animate-spin shrink-0" style={{ color: "var(--primary)" }} />}
                {ev.status === "ok" && <CheckCircle2 className="w-3.5 h-3.5 shrink-0" style={{ color: "var(--positive)" }} />}
                {ev.status === "error" && <AlertTriangle className="w-3.5 h-3.5 shrink-0" style={{ color: "var(--warning)" }} />}
                <span className="font-mono font-semibold truncate" style={{ color: "var(--text-primary)" }}>
                  #{ev.step} {ev.toolName}
                </span>
              </div>
              <div className="flex items-center gap-2 shrink-0" style={{ color: "var(--text-secondary)" }}>
                <span>{ev.engine === "MISTRAL_AGENT" ? "Mistral" : "Firebase"}</span>
                {ev.latencyMs > 0 && <span>{ev.latencyMs}ms</span>}
                {isOpen ? <ChevronDown className="w-3.5 h-3.5" /> : <ChevronRight className="w-3.5 h-3.5" />}
              </div>
            </button>
            {isOpen && (
              <div className="px-3 pb-3 pt-1 border-t space-y-1.5 font-mono text-[11px]" style={{ borderColor: "var(--border)", color: "var(--text-secondary)" }}>
                <div>
                  <span style={{ color: "var(--primary)" }}>Args:</span> {ev.argsSummary || "{}"}
                </div>
                {ev.outputPreview && (
                  <div className="whitespace-pre-wrap break-words">
                    <span style={{ color: "var(--positive)" }}>Output:</span> {ev.outputPreview}
                  </div>
                )}
              </div>
            )}
          </div>
        );
      })}
    </div>
  );
};
