import React, { useEffect, useRef, useState } from "react";
import {
  Camera,
  CameraOff,
  Mic,
  MicOff,
  Plus,
  Send,
  Sparkles,
  Trash2,
  Volume2,
  VolumeX
} from "lucide-react";
import {
  CYBER_AVATARS,
  FROSTBITE_CREW,
  type AppPreferences,
  type ChatMessage,
  type ChatThread,
  type CrewMemberSpec
} from "../types/models";
import { Living3DPortrait, type LivePhase } from "./Living3DPortrait";
import {
  computeVideoFrameLuma,
  startBrowserSpeechRecognition,
  stopBrowserSpeech
} from "../services/webSpeechAndCam";

export const ChatView: React.FC<{
  threads: ChatThread[];
  activeThreadId: number;
  messages: ChatMessage[];
  lockedCrewId?: CrewMemberSpec["id"];
  isGenerating: boolean;
  isOffline: boolean;
  onSelectThread: (id: number) => void;
  onNewThread: () => void;
  onDeleteThread: (id: number) => void;
  onSelectCrew: (id?: CrewMemberSpec["id"]) => void;
  onSendPrompt: (text: string, imageDataUrl?: string) => void;
  onSpeakText: (text: string) => void;
}> = ({
  threads,
  activeThreadId,
  messages,
  lockedCrewId,
  isGenerating,
  isOffline,
  onSelectThread,
  onNewThread,
  onDeleteThread,
  onSelectCrew,
  onSendPrompt,
  onSpeakText
}) => {
  const [composer, setComposer] = useState("");
  const [imageDataUrl, setImageDataUrl] = useState<string | undefined>(undefined);
  const [isListening, setIsListening] = useState(false);
  const fileRef = useRef<HTMLInputElement | null>(null);
  const endRef = useRef<HTMLDivElement | null>(null);
  const stopRecRef = useRef<(() => void) | null>(null);

  useEffect(() => {
    endRef.current?.scrollIntoView({ behavior: "smooth" });
  }, [messages.length]);

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    const clean = composer.trim();
    if (!clean || isGenerating) return;
    setComposer("");
    const img = imageDataUrl;
    setImageDataUrl(undefined);
    onSendPrompt(clean, img);
  };

  const handleMicToggle = () => {
    if (isListening) {
      stopRecRef.current?.();
      setIsListening(false);
      return;
    }
    stopBrowserSpeech();
    setIsListening(true);
    stopRecRef.current = startBrowserSpeechRecognition(
      (partial) => setComposer(partial),
      (finalText) => {
        setComposer(finalText);
        setIsListening(false);
        const clean = finalText.trim();
        if (clean) {
          setComposer("");
          const img = imageDataUrl;
          setImageDataUrl(undefined);
          onSendPrompt(clean, img);
        }
      },
      () => {
        setIsListening(false);
      }
    );
  };

  const handleImagePick = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = () => setImageDataUrl(String(reader.result));
    reader.readAsDataURL(file);
  };

  return (
    <div className="flex flex-col h-full max-w-5xl mx-auto w-full gap-3 p-3 md:p-5">
      {/* Header & Thread Selector */}
      <div className="obsidian-glass-panel rounded-2xl p-3.5 flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2 min-w-0">
          <Sparkles className="w-5 h-5 shrink-0" style={{ color: "var(--primary)" }} />
          <div>
            <h1 className="text-sm font-bold tracking-wider uppercase" style={{ color: "var(--text-primary)" }}>
              Icynigma.ai [R.I] v2.1 FROSTBITE
            </h1>
            <p className="text-xs" style={{ color: "var(--text-secondary)" }}>
              {isOffline ? "Loci Offline Agent Locked" : "5-Mind Switchboard • Graphify Sync Active"}
            </p>
          </div>
        </div>
        <div className="flex items-center gap-2 overflow-x-auto">
          {threads.slice(0, 4).map((t) => (
            <button
              key={t.id}
              type="button"
              onClick={() => onSelectThread(t.id)}
              className="px-3 py-1.5 rounded-xl text-xs font-medium border transition-colors whitespace-nowrap min-h-[36px]"
              style={{
                background: t.id === activeThreadId ? "var(--primary)" : "var(--surface-elevated)",
                color: t.id === activeThreadId ? "var(--primary-fg)" : "var(--text-primary)",
                borderColor: t.id === activeThreadId ? "var(--primary)" : "var(--border)"
              }}
            >
              {t.title.slice(0, 20)}
            </button>
          ))}
          <button
            type="button"
            onClick={onNewThread}
            className="px-2.5 py-1.5 rounded-xl text-xs font-semibold border flex items-center gap-1 min-h-[36px]"
            style={{
              background: "var(--surface-elevated)",
              color: "var(--primary)",
              borderColor: "var(--border-bright)"
            }}
          >
            <Plus className="w-3.5 h-3.5" /> New
          </button>
          {threads.length > 1 && (
            <button
              type="button"
              onClick={() => onDeleteThread(activeThreadId)}
              aria-label="Delete thread"
              className="p-2 rounded-xl border min-h-[36px]"
              style={{ borderColor: "var(--border)", color: "var(--text-muted)" }}
            >
              <Trash2 className="w-3.5 h-3.5" />
            </button>
          )}
        </div>
      </div>

      {/* 5-Mind R.I Crew Selector */}
      <div className="flex items-center gap-2 overflow-x-auto pb-1">
        <button
          type="button"
          onClick={() => onSelectCrew(undefined)}
          className="px-3 py-1.5 rounded-full text-xs font-semibold border whitespace-nowrap"
          style={{
            background: !lockedCrewId ? "var(--primary)" : "var(--surface)",
            color: !lockedCrewId ? "var(--primary-fg)" : "var(--text-secondary)",
            borderColor: !lockedCrewId ? "var(--primary)" : "var(--border)"
          }}
        >
          AUTO SWITCHBOARD
        </button>
        {FROSTBITE_CREW.map((c) => {
          const active = lockedCrewId === c.id;
          return (
            <button
              key={c.id}
              type="button"
              onClick={() => onSelectCrew(c.id)}
              className="px-3 py-1.5 rounded-full text-xs font-semibold border whitespace-nowrap"
              style={{
                background: active ? "var(--tertiary)" : "var(--surface)",
                color: active ? "#FFFFFF" : "var(--text-primary)",
                borderColor: active ? "var(--tertiary)" : "var(--border)"
              }}
            >
              {c.codename}
            </button>
          );
        })}
      </div>

      {/* Message Stream */}
      <div className="flex-1 overflow-y-auto space-y-3 pr-1">
        {messages.length === 0 && (
          <div className="obsidian-glass-panel rounded-2xl p-6 text-center space-y-3">
            <div className="flex justify-center">
              <Living3DPortrait phase={isGenerating ? "THINKING" : "IDLE"} size={120} />
            </div>
            <h2 className="text-base font-semibold" style={{ color: "var(--text-primary)" }}>
              R.I Command Session Ready
            </h2>
            <p className="text-xs max-w-md mx-auto" style={{ color: "var(--text-secondary)" }}>
              Try `/control Open Wi-Fi settings`, `/remember key is F minor`, `/bpm 113`, `/controlroom`, `/codereddit`, or `/help`.
            </p>
            <div className="flex flex-wrap justify-center gap-2 pt-1">
              {["/help", "/control Open Wi-Fi settings", "/bpm 113", "/codereddit"].map((chip) => (
                <button
                  key={chip}
                  type="button"
                  onClick={() => onSendPrompt(chip)}
                  className="px-3 py-1.5 rounded-xl text-xs border font-mono"
                  style={{
                    background: "var(--surface-elevated)",
                    borderColor: "var(--border)",
                    color: "var(--primary)"
                  }}
                >
                  {chip}
                </button>
              ))}
            </div>
          </div>
        )}

        {messages.map((m) => {
          const isUser = m.role === "user";
          return (
            <div key={m.id} className={`flex ${isUser ? "justify-end" : "justify-start"}`}>
              <div
                className="obsidian-glass-panel rounded-2xl px-4 py-3 max-w-[88%] md:max-w-[78%] space-y-1.5"
                style={{
                  background: isUser ? "var(--surface-elevated)" : "var(--surface)",
                  borderColor: isUser ? "var(--primary)" : "var(--border)"
                }}
              >
                <div className="flex items-center justify-between gap-3">
                  <span className="text-[11px] font-bold tracking-wide uppercase" style={{ color: isUser ? "var(--primary)" : "var(--tertiary)" }}>
                    {isUser ? "OPERATIVE" : m.providerTag || "ICYNIGMA.AI"}
                  </span>
                  {!isUser && (
                    <button
                      type="button"
                      onClick={() => onSpeakText(m.content)}
                      aria-label="Speak response"
                      className="p-1 rounded-lg"
                      style={{ color: "var(--text-secondary)" }}
                    >
                      <Volume2 className="w-3.5 h-3.5" />
                    </button>
                  )}
                </div>
                {m.imageDataUrl && (
                  <img
                    src={m.imageDataUrl}
                    alt="Prompt attachment"
                    className="max-h-44 rounded-xl border"
                    style={{ borderColor: "var(--border)" }}
                  />
                )}
                <div className="text-sm whitespace-pre-wrap leading-relaxed" style={{ color: "var(--text-primary)" }}>
                  {m.content}
                </div>
                {m.toolTrace && (
                  <div className="text-[11px] font-mono pt-1 border-t" style={{ borderColor: "var(--border)", color: "var(--text-muted)" }}>
                    {m.toolTrace}
                  </div>
                )}
              </div>
            </div>
          );
        })}
        <div ref={endRef} />
      </div>

      {/* Composer */}
      <form onSubmit={handleSubmit} className="obsidian-glass-panel rounded-2xl p-2.5 flex items-center gap-2">
        <input
          ref={fileRef}
          type="file"
          accept="image/*"
          onChange={handleImagePick}
          className="hidden"
        />
        <button
          type="button"
          onClick={() => fileRef.current?.click()}
          aria-label="Attach image"
          className="p-2.5 rounded-xl border min-w-[44px] min-h-[44px] flex items-center justify-center"
          style={{ borderColor: "var(--border)", color: imageDataUrl ? "var(--positive)" : "var(--text-secondary)" }}
        >
          <Plus className="w-4 h-4" />
        </button>
        <button
          type="button"
          onClick={handleMicToggle}
          aria-label="Voice input"
          className="p-2.5 rounded-xl border min-w-[44px] min-h-[44px] flex items-center justify-center transition-colors"
          style={{
            borderColor: isListening ? "var(--danger)" : "var(--border)",
            color: isListening ? "var(--danger)" : "var(--text-secondary)",
            background: isListening ? "var(--surface-elevated)" : "transparent"
          }}
        >
          {isListening ? <MicOff className="w-4 h-4 animate-pulse" /> : <Mic className="w-4 h-4" />}
        </button>
        <input
          type="text"
          value={composer}
          onChange={(e) => setComposer(e.target.value)}
          placeholder="Message Icynigma.ai or run /control, /remember, /bpm..."
          className="flex-1 bg-transparent outline-none text-sm px-2 min-h-[44px]"
          style={{ color: "var(--text-primary)" }}
        />
        <button
          type="submit"
          disabled={!composer.trim() || isGenerating}
          className="px-4 py-2.5 rounded-xl font-semibold text-sm flex items-center gap-1.5 min-h-[44px] disabled:opacity-50"
          style={{ background: "var(--primary)", color: "var(--primary-fg)" }}
        >
          <Send className="w-4 h-4" />
          <span className="hidden sm:inline">{isGenerating ? "Thinking..." : "Send"}</span>
        </button>
      </form>
    </div>
  );
};

export const LiveView: React.FC<{
  prefs: AppPreferences;
  onRunPrompt: (text: string, snapshotDataUrl?: string) => Promise<string>;
  onSpeakText: (text: string, onDone: () => void) => void;
}> = ({ onRunPrompt, onSpeakText }) => {
  const [mode, setMode] = useState<"NIGMA-01" | "FLOW DUPLX">("NIGMA-01");
  const [phase, setPhase] = useState<LivePhase>("IDLE");
  const [selectedAvatarId, setSelectedAvatarId] = useState(1);
  const [transcript, setTranscript] = useState("");
  const [lastReply, setLastReply] = useState("Tap Start Voice or enter a live prompt to converse.");
  const [camEnabled, setCamEnabled] = useState(false);
  const [camLuma, setCamLuma] = useState(0);
  const [voiceNote, setVoiceNote] = useState<string | null>(null);
  const videoRef = useRef<HTMLVideoElement | null>(null);
  const streamRef = useRef<MediaStream | null>(null);
  const stopRecRef = useRef<(() => void) | null>(null);

  useEffect(() => {
    if (!camEnabled) {
      streamRef.current?.getTracks().forEach((t) => t.stop());
      streamRef.current = null;
      return;
    }
    let timer: number | undefined;
    navigator.mediaDevices
      ?.getUserMedia({ video: true })
      .then((stream) => {
        streamRef.current = stream;
        if (videoRef.current) {
          videoRef.current.srcObject = stream;
          void videoRef.current.play();
        }
        timer = window.setInterval(() => {
          if (videoRef.current) {
            const { luma } = computeVideoFrameLuma(videoRef.current);
            setCamLuma(luma);
          }
        }, 1200);
      })
      .catch(() => {
        setVoiceNote("Camera permission unavailable; Live Vision works via Chat attachments.");
        setCamEnabled(false);
      });
    return () => {
      if (timer) window.clearInterval(timer);
      streamRef.current?.getTracks().forEach((t) => t.stop());
    };
  }, [camEnabled]);

  const handleTurn = async (text: string) => {
    const clean = text.trim();
    if (!clean) return;
    setPhase("THINKING");
    let snap: string | undefined;
    if (camEnabled && videoRef.current) {
      snap = computeVideoFrameLuma(videoRef.current).snapshotDataUrl;
    }
    const reply = await onRunPrompt(clean, snap);
    setLastReply(reply);
    setPhase("SPEAKING");
    onSpeakText(reply, () => setPhase("IDLE"));
  };

  const handleMicToggle = () => {
    if (phase === "LISTENING") {
      stopRecRef.current?.();
      setPhase("IDLE");
      return;
    }
    stopBrowserSpeech();
    setVoiceNote(null);
    setPhase("LISTENING");
    stopRecRef.current = startBrowserSpeechRecognition(
      (partial) => setTranscript(partial),
      (finalText) => {
        setTranscript(finalText);
        void handleTurn(finalText);
      },
      (err) => {
        setVoiceNote(err);
        setPhase("IDLE");
      }
    );
  };

  const activeAvatar = CYBER_AVATARS.find((a) => a.id === selectedAvatarId) ?? CYBER_AVATARS[0];

  return (
    <div className="max-w-4xl mx-auto w-full p-4 space-y-4 overflow-y-auto h-full">
      <div className="obsidian-glass-panel rounded-2xl p-5 flex flex-col items-center gap-4 text-center">
        <div className="flex items-center gap-2">
          {(["NIGMA-01", "FLOW DUPLX"] as const).map((m) => (
            <button
              key={m}
              type="button"
              onClick={() => setMode(m)}
              className="px-4 py-1.5 rounded-full text-xs font-bold border min-h-[36px]"
              style={{
                background: mode === m ? "var(--primary)" : "var(--surface-elevated)",
                color: mode === m ? "var(--primary-fg)" : "var(--text-secondary)",
                borderColor: mode === m ? "var(--primary)" : "var(--border)"
              }}
            >
              {m}
            </button>
          ))}
        </div>

        <Living3DPortrait
          phase={phase}
          accentHex={activeAvatar.primary}
          secondaryHex={activeAvatar.accent}
          size={196}
        />

        <AudioWaveVisualizer phase={phase} accentHex={activeAvatar.primary} />

        <div>
          <p className="text-xs font-mono uppercase tracking-widest" style={{ color: "var(--primary)" }}>
            {activeAvatar.name} • {phase}
          </p>
          <p className="text-sm mt-1 max-w-xl" style={{ color: "var(--text-primary)" }}>
            {lastReply}
          </p>
          {voiceNote && (
            <p className="text-xs mt-1" style={{ color: "var(--warning)" }}>
              {voiceNote}
            </p>
          )}
        </div>

        {camEnabled && (
          <div className="flex flex-col items-center gap-1">
            <video ref={videoRef} muted className="w-44 h-32 rounded-xl object-cover border" style={{ borderColor: "var(--primary)" }} />
            <span className="text-[11px] font-mono" style={{ color: "var(--positive)" }}>
              Live WebRTC Luma Telemetry: {camLuma}
            </span>
          </div>
        )}

        <div className="flex flex-wrap items-center justify-center gap-3">
          <button
            type="button"
            onClick={handleMicToggle}
            className="px-5 py-3 rounded-2xl font-semibold text-sm flex items-center gap-2 min-h-[48px]"
            style={{
              background: phase === "LISTENING" ? "var(--danger)" : "var(--primary)",
              color: phase === "LISTENING" ? "#FFFFFF" : "var(--primary-fg)"
            }}
          >
            {phase === "LISTENING" ? <MicOff className="w-4 h-4" /> : <Mic className="w-4 h-4" />}
            {phase === "LISTENING" ? "Stop Listening" : `Start ${mode} Voice`}
          </button>

          <button
            type="button"
            onClick={() => setCamEnabled((v) => !v)}
            className="px-4 py-3 rounded-2xl font-semibold text-sm border flex items-center gap-2 min-h-[48px]"
            style={{
              borderColor: camEnabled ? "var(--positive)" : "var(--border-bright)",
              color: camEnabled ? "var(--positive)" : "var(--text-primary)",
              background: "var(--surface-elevated)"
            }}
          >
            {camEnabled ? <CameraOff className="w-4 h-4" /> : <Camera className="w-4 h-4" />}
            {camEnabled ? "Disable Cam" : "Live Webcam"}
          </button>

          <button
            type="button"
            onClick={() => {
              stopBrowserSpeech();
              setPhase("IDLE");
            }}
            className="px-4 py-3 rounded-2xl text-sm border flex items-center gap-2 min-h-[48px]"
            style={{ borderColor: "var(--border)", color: "var(--text-secondary)" }}
          >
            <VolumeX className="w-4 h-4" /> Barge-In Stop
          </button>
        </div>

        {/* Typed Live Turn Input */}
        <form
          onSubmit={(e) => {
            e.preventDefault();
            void handleTurn(transcript);
          }}
          className="w-full max-w-lg flex gap-2 pt-2"
        >
          <input
            type="text"
            value={transcript}
            onChange={(e) => setTranscript(e.target.value)}
            placeholder="Or type a Live Voice turn here..."
            className="flex-1 rounded-xl px-3 py-2 text-sm border bg-transparent outline-none min-h-[44px]"
            style={{ borderColor: "var(--border)", color: "var(--text-primary)" }}
          />
          <button
            type="submit"
            className="px-4 py-2 rounded-xl text-sm font-semibold min-h-[44px]"
            style={{ background: "var(--tertiary)", color: "#FFFFFF" }}
          >
            Speak
          </button>
        </form>
      </div>

      {/* 8 Cyber-Illustrated Avatar Matrix */}
      <div className="obsidian-glass-panel rounded-2xl p-4 space-y-3">
        <h3 className="text-xs font-bold uppercase tracking-wider" style={{ color: "var(--primary)" }}>
          Active Avatar Matrix (8 Cyber Personas)
        </h3>
        <div className="grid grid-cols-2 sm:grid-cols-4 gap-2.5">
          {CYBER_AVATARS.map((av) => {
            const active = av.id === selectedAvatarId;
            return (
              <button
                key={av.id}
                type="button"
                onClick={() => setSelectedAvatarId(av.id)}
                className="p-2.5 rounded-xl border text-left transition-all min-h-[48px]"
                style={{
                  background: active ? "var(--surface-elevated)" : "var(--surface)",
                  borderColor: active ? "var(--primary)" : "var(--border)"
                }}
              >
                <div className="flex items-center gap-2">
                  <span
                    className="w-3 h-3 rounded-full shrink-0"
                    style={{ background: `linear-gradient(135deg, ${av.primary}, ${av.accent})` }}
                  />
                  <span className="text-xs font-semibold truncate" style={{ color: "var(--text-primary)" }}>
                    {av.name}
                  </span>
                </div>
                <p className="text-[11px] truncate mt-0.5" style={{ color: "var(--text-secondary)" }}>
                  {av.archetype}
                </p>
              </button>
            );
          })}
        </div>
      </div>
    </div>
  );
};

export const AudioWaveVisualizer: React.FC<{ phase: LivePhase; accentHex: string }> = ({ phase, accentHex }) => {
  const canvasRef = useRef<HTMLCanvasElement | null>(null);

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext("2d");
    if (!ctx) return;

    let animId: number;
    let step = 0;

    const render = () => {
      step += phase === "LISTENING" || phase === "SPEAKING" ? 0.08 : 0.03;
      ctx.clearRect(0, 0, canvas.width, canvas.height);

      const w = canvas.width;
      const h = canvas.height;
      const centerY = h / 2;
      const bars = 32;
      const barWidth = w / bars;

      for (let i = 0; i < bars; i++) {
        const freq = Math.sin(step + i * 0.3) * Math.cos(step * 0.5 + i * 0.1);
        const intensity = phase === "LISTENING" || phase === "SPEAKING" ? 0.85 : 0.3;
        const barHeight = Math.abs(freq) * (h * 0.75) * intensity + 4;

        const x = i * barWidth + 2;
        const y = centerY - barHeight / 2;

        const grad = ctx.createLinearGradient(x, y, x, y + barHeight);
        grad.addColorStop(0, accentHex);
        grad.addColorStop(1, "rgba(0, 240, 255, 0.2)");

        ctx.fillStyle = grad;
        ctx.beginPath();
        if (typeof ctx.roundRect === "function") {
          ctx.roundRect(x, y, barWidth - 4, barHeight, 4);
        } else {
          ctx.rect(x, y, barWidth - 4, barHeight);
        }
        ctx.fill();
      }

      animId = requestAnimationFrame(render);
    };

    render();
    return () => cancelAnimationFrame(animId);
  }, [phase, accentHex]);

  return (
    <div className="w-full max-w-xs mx-auto py-1">
      <canvas ref={canvasRef} width={280} height={52} className="w-full h-12 rounded-xl" />
    </div>
  );
};

