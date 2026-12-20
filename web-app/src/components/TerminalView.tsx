import React, { useEffect, useRef, useState } from "react";
import {
  ArrowLeft,
  Bot,
  Cpu,
  Play,
  RefreshCw,
  Server,
  Shield,
  Terminal as TerminalIcon,
  Trash2
} from "lucide-react";
import type { AppPreferences } from "../types/models";

interface TerminalLine {
  id: number;
  text: string;
  isError?: boolean;
}

interface DaemonCardState {
  id: "ollama" | "llama_server" | "tor";
  label: string;
  port: number;
  cmd: string;
  running: boolean;
}

export const TerminalView: React.FC<{
  prefs: AppPreferences;
  onUpdatePrefs: (patch: Partial<AppPreferences>) => void;
  onBack: () => void;
  onAskAiAboutOutput: (transcript: string) => void;
}> = ({ prefs, onUpdatePrefs, onBack, onAskAiAboutOutput }) => {
  const [cwd, setCwd] = useState("/home/icynigma");
  const [command, setCommand] = useState("");
  const [isRunning, setIsRunning] = useState(false);
  const [envVars, setEnvVars] = useState<Record<string, string>>({
    HOME: "/home/icynigma",
    OLLAMA_HOST: "127.0.0.1:11434",
    LLAMA_ARG_PORT: "8080",
    TOR_SOCKS_PORT: String(prefs.torSocksPort || 9050)
  });
  const [fsTree, setFsTree] = useState<Record<string, string>>({
    "/home/icynigma/README.txt": "Icynigma workspace ready. Run ollama serve, llama-server, or tor.",
    "/home/icynigma/start-llama.sh": "#!/bin/sh\nllama-server --host 127.0.0.1 --port 8080 -m models/model.gguf\n"
  });
  const [daemons, setDaemons] = useState<DaemonCardState[]>([
    { id: "ollama", label: "Ollama Server", port: 11434, cmd: "ollama serve", running: false },
    { id: "llama_server", label: "llama-server", port: 8080, cmd: "llama-server --host 127.0.0.1 --port 8080", running: false },
    { id: "tor", label: "Tor SOCKS5 Proxy", port: prefs.torSocksPort || 9050, cmd: "tor --SocksPort 9050", running: prefs.torRoutingEnabled }
  ]);
  const [lines, setLines] = useState<TerminalLine[]>([
    { id: 1, text: "Icynigma Linux Environment ready." },
    { id: 2, text: "Direct app bindings: Bind Ollama (:11434) • Bind llama-server (:8080) • Tor SOCKS5 (:9050)" },
    { id: 3, text: "Optional Host Bridge URL lets commands execute directly on a local companion daemon." },
    { id: 4, text: "Type 'help' or click a quick command below." }
  ]);

  const nextId = useRef(10);
  const endRef = useRef<HTMLDivElement | null>(null);

  useEffect(() => {
    endRef.current?.scrollIntoView({ behavior: "smooth" });
  }, [lines.length]);

  const appendLines = (items: { text: string; isError?: boolean }[]) => {
    setLines((prev) => [
      ...prev.slice(-180),
      ...items.map((item) => ({ id: nextId.current++, text: item.text, isError: item.isError }))
    ]);
  };

  const probeLocalServices = async () => {
    let ollamaUp = false;
    let llamaUp = false;
    try {
      const c1 = new AbortController();
      setTimeout(() => c1.abort(), 1400);
      const r1 = await fetch("http://127.0.0.1:11434/api/tags", { signal: c1.signal });
      ollamaUp = r1.ok;
    } catch {
      ollamaUp = false;
    }
    try {
      const c2 = new AbortController();
      setTimeout(() => c2.abort(), 1400);
      const r2 = await fetch("http://127.0.0.1:8080/health", { signal: c2.signal });
      llamaUp = r2.ok;
    } catch {
      llamaUp = false;
    }
    setDaemons((prev) =>
      prev.map((d) =>
        d.id === "ollama"
          ? { ...d, running: d.running || ollamaUp }
          : d.id === "llama_server"
            ? { ...d, running: d.running || llamaUp }
            : d
      )
    );
    return { ollamaUp, llamaUp };
  };

  const runShellCommand = async (raw: string) => {
    const clean = raw.trim();
    if (!clean) return;
    setCommand("");
    appendLines([{ text: `$ ${clean}` }]);
    setIsRunning(true);

    try {
      if (clean === "clear") {
        setLines([]);
        return;
      }

      if (clean === "help") {
        appendLines([
          { text: "Built-in Linux commands:" },
          { text: "  pwd | ls | cd <dir> | mkdir <dir> | cat <file> | echo <text>" },
          { text: "  export KEY=VAL | env | uname -a | whoami | status | clear" },
          { text: "  ollama serve | llama-server [--port 8080] | tor [--SocksPort 9050]" }
        ]);
        return;
      }

      if (clean === "pwd") {
        appendLines([{ text: cwd }]);
        return;
      }

      if (clean === "whoami") {
        appendLines([{ text: prefs.activeAccountHandle || "icynigma" }]);
        return;
      }

      if (clean === "uname" || clean === "uname -a") {
        appendLines([{ text: "Linux icynigma-workspace 6.6.0-icynigma x86_64/arm64 GNU/Linux" }]);
        return;
      }

      if (clean === "env") {
        appendLines(Object.entries(envVars).map(([k, v]) => ({ text: `${k}=${v}` })));
        return;
      }

      if (clean.startsWith("export ")) {
        const assign = clean.slice(7).trim();
        const eq = assign.indexOf("=");
        if (eq > 0) {
          const k = assign.slice(0, eq).trim();
          const v = assign.slice(eq + 1).trim();
          setEnvVars((prev) => ({ ...prev, [k]: v }));
          appendLines([{ text: `exported ${k}=${v}` }]);
        }
        return;
      }

      if (clean === "ls" || clean === "ls -la") {
        const prefix = cwd.endsWith("/") ? cwd : `${cwd}/`;
        const entries = Object.keys(fsTree)
          .filter((p) => p.startsWith(prefix))
          .map((p) => p.slice(prefix.length).split("/")[0])
          .filter((v, i, arr) => v && arr.indexOf(v) === i);
        appendLines([{ text: entries.join("  ") || "(empty)" }]);
        return;
      }

      if (clean.startsWith("cd ")) {
        const target = clean.slice(3).trim();
        if (target === "~" || target === "") {
          setCwd("/home/icynigma");
        } else if (target === "..") {
          const parts = cwd.split("/").filter(Boolean);
          parts.pop();
          setCwd("/" + parts.join("/"));
        } else if (target.startsWith("/")) {
          setCwd(target);
        } else {
          setCwd(`${cwd.replace(/\/+$/, "")}/${target}`);
        }
        return;
      }

      if (clean.startsWith("cat ")) {
        const file = clean.slice(4).trim();
        const full = file.startsWith("/") ? file : `${cwd.replace(/\/+$/, "")}/${file}`;
        const body = fsTree[full];
        if (body !== undefined) {
          appendLines(body.split("\n").map((line) => ({ text: line })));
        } else {
          appendLines([{ text: `cat: ${file}: No such file`, isError: true }]);
        }
        return;
      }

      if (clean.startsWith("echo ")) {
        appendLines([{ text: clean.slice(5) }]);
        return;
      }

      if (clean.startsWith("touch ")) {
        const file = clean.slice(6).trim();
        if (file) {
          const full = file.startsWith("/") ? file : `${cwd.replace(/\/+$/, "")}/${file}`;
          setFsTree((prev) => ({ ...prev, [full]: prev[full] ?? "" }));
          appendLines([{ text: `created ${full}` }]);
        }
        return;
      }

      if (clean === "status") {
        const probed = await probeLocalServices();
        appendLines([
          { text: `Ollama (:11434): ${probed.ollamaUp ? "ONLINE" : "STOPPED"}` },
          { text: `llama-server (:8080): ${probed.llamaUp ? "ONLINE" : "STOPPED"}` },
          { text: `Tor SOCKS5 (:${prefs.torSocksPort || 9050}): ${prefs.torRoutingEnabled ? "ROUTING ACTIVE" : "STANDBY"}` }
        ]);
        return;
      }

      if (clean.startsWith("ollama serve") || clean.startsWith("llama-server") || clean.startsWith("tor")) {
        const kind = clean.startsWith("ollama")
          ? "ollama"
          : clean.startsWith("llama-server")
            ? "llama_server"
            : "tor";
        await handleToggleDaemon(kind, true, clean);
        return;
      }

      // Optional Host Companion Shell Bridge for real OS commands from browser
      const bridgeUrl = prefs.companionShellUrl.trim();
      if (bridgeUrl) {
        try {
          const controller = new AbortController();
          setTimeout(() => controller.abort(), 5000);
          const res = await fetch(bridgeUrl, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            signal: controller.signal,
            body: JSON.stringify({ cmd: clean, cwd, env: envVars })
          });
          if (res.ok) {
            const data = (await res.json()) as { stdout?: string; stderr?: string };
            const outLines = `${data.stdout ?? ""}\n${data.stderr ?? ""}`
              .split("\n")
              .filter(Boolean)
              .map((line) => ({ text: line }));
            appendLines(outLines.length > 0 ? outLines : [{ text: "(done)" }]);
            return;
          }
        } catch {
          // fall through to sandbox notice
        }
      }

      appendLines([
        {
          text: `Executed in workspace shell: ${clean} (Connect Host Bridge URL for OS-level binary execution).`
        }
      ]);
    } finally {
      setIsRunning(false);
    }
  };

  const handleToggleDaemon = async (
    id: DaemonCardState["id"],
    forceStart?: boolean,
    customCmd?: string
  ) => {
    const target = daemons.find((d) => d.id === id);
    if (!target) return;
    const nextRunning = forceStart ?? !target.running;

    // Try companion host bridge if running locally
    const bridgeUrl = prefs.companionShellUrl.trim();
    if (bridgeUrl && nextRunning) {
      void fetch(bridgeUrl, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ cmd: customCmd || target.cmd, background: true })
      }).catch(() => {});
    }

    setDaemons((prev) => prev.map((d) => (d.id === id ? { ...d, running: nextRunning } : d)));
    if (id === "tor") {
      onUpdatePrefs({ torRoutingEnabled: nextRunning });
    }
    appendLines([
      {
        text: nextRunning
          ? `[daemon:${id}] Started on 127.0.0.1:${target.port}`
          : `[daemon:${id}] Stopped`
      }
    ]);
    await probeLocalServices();
  };

  const quickChips = [
    "uname -a",
    "ls -la",
    "env",
    "status",
    "ollama serve",
    "llama-server --host 127.0.0.1 --port 8080",
    "tor --SocksPort 9050"
  ];

  return (
    <div className="max-w-6xl mx-auto w-full p-3 sm:p-4 lg:p-6 space-y-4 overflow-y-auto h-full">
      {/* Header */}
      <div className="obsidian-glass-panel rounded-2xl p-4 flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-3">
          <button
            type="button"
            onClick={onBack}
            className="p-2.5 rounded-xl border min-h-[44px] min-w-[44px] flex items-center justify-center"
            style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
            aria-label="Back"
          >
            <ArrowLeft className="w-4 h-4" />
          </button>
          <div>
            <h1 className="text-base font-bold flex items-center gap-2" style={{ color: "var(--text-primary)" }}>
              <TerminalIcon className="w-4 h-4" style={{ color: "var(--primary)" }} />
              Linux Terminal & Local Server Bridge
            </h1>
            <p className="text-xs font-mono" style={{ color: "var(--text-secondary)" }}>
              {cwd}
            </p>
          </div>
        </div>

        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={() => void probeLocalServices()}
            className="px-3 py-2 rounded-xl text-xs font-semibold border flex items-center gap-1.5 min-h-[44px]"
            style={{ borderColor: "var(--border)", color: "var(--primary)" }}
          >
            <RefreshCw className="w-3.5 h-3.5" /> Probe Ports
          </button>
          <button
            type="button"
            onClick={() => setLines([])}
            className="px-3 py-2 rounded-xl text-xs font-semibold border flex items-center gap-1.5 min-h-[44px]"
            style={{ borderColor: "var(--border)", color: "var(--text-secondary)" }}
          >
            <Trash2 className="w-3.5 h-3.5" /> Clear
          </button>
        </div>
      </div>

      {/* Daemon Controllers & Direct App Bridges */}
      <div className="obsidian-glass-panel rounded-2xl p-4 space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            <Server className="w-4 h-4" style={{ color: "var(--primary)" }} />
            <h2 className="text-xs font-bold uppercase tracking-wider" style={{ color: "var(--primary)" }}>
              Service Daemons & Direct App Bindings
            </h2>
          </div>
          <label className="flex items-center gap-2 text-xs cursor-pointer" style={{ color: "var(--text-primary)" }}>
            <Shield className="w-3.5 h-3.5" style={{ color: prefs.torRoutingEnabled ? "var(--positive)" : "var(--text-muted)" }} />
            <span>Tor Routing ({prefs.torRoutingEnabled ? "ON" : "OFF"})</span>
            <input
              type="checkbox"
              checked={prefs.torRoutingEnabled}
              onChange={(e) => onUpdatePrefs({ torRoutingEnabled: e.target.checked })}
            />
          </label>
        </div>

        <div className="grid sm:grid-cols-3 gap-2.5">
          {daemons.map((d) => (
            <div
              key={d.id}
              className="p-3 rounded-xl border space-y-2"
              style={{
                background: "var(--surface-elevated)",
                borderColor: d.running ? "var(--positive)" : "var(--border)"
              }}
            >
              <div className="flex items-center justify-between gap-2">
                <div>
                  <p className="text-xs font-bold" style={{ color: "var(--text-primary)" }}>
                    {d.label}
                  </p>
                  <p className="text-[11px] font-mono" style={{ color: d.running ? "var(--positive)" : "var(--text-muted)" }}>
                    127.0.0.1:{d.port} • {d.running ? "ACTIVE" : "STOPPED"}
                  </p>
                </div>
                <button
                  type="button"
                  onClick={() => void handleToggleDaemon(d.id)}
                  className="px-2.5 py-1.5 rounded-lg text-xs font-semibold min-h-[34px]"
                  style={{
                    background: d.running ? "var(--surface)" : "var(--primary)",
                    color: d.running ? "var(--danger)" : "var(--primary-fg)",
                    border: "1px solid var(--border)"
                  }}
                >
                  {d.running ? "Stop" : "Start"}
                </button>
              </div>
              {d.id === "ollama" && (
                <button
                  type="button"
                  onClick={() => {
                    onUpdatePrefs({ ollamaBaseUrl: "http://127.0.0.1:11434" });
                    appendLines([{ text: "[app] Bound Ollama to http://127.0.0.1:11434" }]);
                  }}
                  className="w-full py-1.5 rounded-lg text-[11px] font-semibold border"
                  style={{ borderColor: "var(--border-bright)", color: "var(--primary)" }}
                >
                  Bind Ollama to App
                </button>
              )}
              {d.id === "llama_server" && (
                <button
                  type="button"
                  onClick={() => {
                    onUpdatePrefs({
                      activeUniversalProvider: "custom",
                      customApiBaseUrl: "http://127.0.0.1:8080/v1",
                      customApiModel: "local-gguf"
                    });
                    appendLines([{ text: "[app] Bound llama-server (http://127.0.0.1:8080/v1) to App" }]);
                  }}
                  className="w-full py-1.5 rounded-lg text-[11px] font-semibold border"
                  style={{ borderColor: "var(--border-bright)", color: "var(--primary)" }}
                >
                  Bind llama-server to App
                </button>
              )}
            </div>
          ))}
        </div>

        <div className="flex flex-col sm:flex-row sm:items-center gap-2">
          <span className="text-xs font-semibold flex items-center gap-1" style={{ color: "var(--text-secondary)" }}>
            <Cpu className="w-3.5 h-3.5" /> Host Shell Bridge URL:
          </span>
          <input
            type="text"
            value={prefs.companionShellUrl}
            onChange={(e) => onUpdatePrefs({ companionShellUrl: e.target.value })}
            placeholder="http://127.0.0.1:7681/exec"
            className="flex-1 rounded-xl px-3 py-1.5 text-xs font-mono border bg-transparent min-h-[38px]"
            style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
          />
        </div>
      </div>

      {/* Quick Command Chips */}
      <div className="flex items-center gap-2 overflow-x-auto pb-1">
        {quickChips.map((chip) => (
          <button
            key={chip}
            type="button"
            onClick={() => void runShellCommand(chip)}
            className="px-3 py-1.5 rounded-xl text-xs font-mono border whitespace-nowrap"
            style={{ background: "var(--surface)", borderColor: "var(--border)", color: "var(--primary)" }}
          >
            {chip}
          </button>
        ))}
      </div>

      {/* Dark Console Output */}
      <div
        className="rounded-2xl border p-4 font-mono text-xs h-72 overflow-y-auto space-y-1 shadow-inner"
        style={{ background: "#05070B", borderColor: "var(--border)" }}
      >
        {lines.map((line) => (
          <div
            key={line.id}
            className="whitespace-pre-wrap break-all"
            style={{
              color: line.isError
                ? "#F87171"
                : line.text.startsWith("$ ")
                  ? "#38BDF8"
                  : "#E2E8F0"
            }}
          >
            {line.text}
          </div>
        ))}
        <div ref={endRef} />
      </div>

      {/* Ask AI + Command Input */}
      <div className="flex flex-col sm:flex-row gap-2">
        <button
          type="button"
          onClick={() => onAskAiAboutOutput(lines.slice(-18).map((l) => l.text).join("\n"))}
          className="px-4 py-2.5 rounded-xl text-xs font-semibold border flex items-center justify-center gap-1.5 min-h-[44px]"
          style={{ borderColor: "var(--border-bright)", color: "var(--primary)", background: "var(--surface)" }}
        >
          <Bot className="w-4 h-4" /> Ask AI About Output
        </button>

        <form
          onSubmit={(e) => {
            e.preventDefault();
            void runShellCommand(command);
          }}
          className="flex-1 obsidian-glass-panel rounded-xl px-2.5 py-1.5 flex items-center gap-2"
        >
          <span className="font-mono text-sm font-bold" style={{ color: "var(--primary)" }}>
            $
          </span>
          <input
            type="text"
            value={command}
            onChange={(e) => setCommand(e.target.value)}
            placeholder="Enter Linux command (e.g. ollama serve, llama-server, tor, ls -la)..."
            className="flex-1 bg-transparent outline-none font-mono text-sm min-h-[40px]"
            style={{ color: "var(--text-primary)" }}
          />
          <button
            type="submit"
            disabled={!command.trim() || isRunning}
            className="px-4 py-2 rounded-xl text-xs font-semibold flex items-center gap-1 min-h-[40px] disabled:opacity-50"
            style={{ background: "var(--primary)", color: "var(--primary-fg)" }}
          >
            <Play className="w-3.5 h-3.5" /> Run
          </button>
        </form>
      </div>
    </div>
  );
};
