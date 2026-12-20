import React, { useEffect, useRef, useState } from "react";
import {
  Camera,
  CameraOff,
  Captions,
  Eye,
  Mic,
  MicOff,
  Network,
  Plus,
  Send,
  Sparkles,
  Terminal as TerminalIcon,
  Trash2,
  Volume2,
  VolumeX
} from "lucide-react";
import {
  COMPANION_MIND_MODES,
  CYBER_AVATARS,
  type AppPreferences,
  type ChatMessage,
  type ChatThread,
  type CrewMemberSpec,
  type CustomCrewPersona
} from "../types/models";
import { Living3DPortrait, type LivePhase } from "./Living3DPortrait";
import {
  computeVideoFrameLuma,
  startBrowserSpeechRecognition,
  stopBrowserSpeech
} from "../services/webSpeechAndCam";
import {
  computeAdaptiveTypewriterStep,
  prefersReducedMotion
} from "../services/typewriter";

export const ChatView: React.FC<{
  threads: ChatThread[];
  activeThreadId: number;
  messages: ChatMessage[];
  lockedCrewId?: CrewMemberSpec["id"];
  customPersonas?: CustomCrewPersona[];
  activeCustomPersonaId?: string;
  isGenerating: boolean;
  isOffline: boolean;
  onSelectThread: (id: number) => void;
  onNewThread: () => void;
  onDeleteThread: (id: number) => void;
  onSelectCrew: (id?: CrewMemberSpec["id"]) => void;
  onSelectCustomPersona?: (id?: string) => void;
  onSendPrompt: (text: string, imageDataUrl?: string) => void;
  onSpeakText: (text: string) => void;
  onOpenTerminal: () => void;
  onOpenWorkflows?: () => void;
}> = ({
  threads,
  activeThreadId,
  messages,
  lockedCrewId,
  customPersonas = [],
  activeCustomPersonaId = "",
  isGenerating,
  isOffline,
  onSelectThread,
  onNewThread,
  onDeleteThread,
  onSelectCrew,
  onSelectCustomPersona,
  onSendPrompt,
  onSpeakText,
  onOpenTerminal,
  onOpenWorkflows
}) => {
  const [composer, setComposer] = useState("");
  const [imageDataUrl, setImageDataUrl] = useState<string | undefined>(undefined);
  const [isListening, setIsListening] = useState(false);
  const [voiceNote, setVoiceNote] = useState<string | null>(null);
  const [streamingMsgId, setStreamingMsgId] = useState<number | null>(null);
  const [revealedLength, setRevealedLength] = useState(0);
  const fileRef = useRef<HTMLInputElement | null>(null);
  const endRef = useRef<HTMLDivElement | null>(null);
  const stopRecRef = useRef<(() => void) | null>(null);
  const seenThreadRef = useRef<number>(activeThreadId);
  const seenMsgIdsRef = useRef<Set<number>>(new Set(messages.map((m) => m.id)));

  useEffect(() => {
    if (seenThreadRef.current !== activeThreadId) {
      seenThreadRef.current = activeThreadId;
      seenMsgIdsRef.current = new Set(messages.map((m) => m.id));
      setStreamingMsgId(null);
      setRevealedLength(0);
      return;
    }
    const newestAssistant = [...messages]
      .reverse()
      .find((m) => m.role === "assistant" && m.content.length > 0 && !seenMsgIdsRef.current.has(m.id));
    if (newestAssistant && !prefersReducedMotion()) {
      setStreamingMsgId(newestAssistant.id);
      setRevealedLength(0);
    }
    seenMsgIdsRef.current = new Set(messages.map((m) => m.id));
  }, [activeThreadId, messages]);

  useEffect(() => {
    if (streamingMsgId === null) return;
    const target = messages.find((m) => m.id === streamingMsgId);
    if (!target) {
      setStreamingMsgId(null);
      return;
    }
    if (revealedLength >= target.content.length) {
      if (!isGenerating) setStreamingMsgId(null);
      return;
    }
    const remaining = target.content.length - revealedLength;
    const previewNextChar = target.content[Math.min(target.content.length - 1, revealedLength + 2)];
    const { chunk, delayMs } = computeAdaptiveTypewriterStep(
      target.content.length,
      remaining,
      previewNextChar
    );
    const timer = window.setTimeout(() => {
      setRevealedLength((prev) => Math.min(target.content.length, prev + chunk));
    }, delayMs);
    return () => window.clearTimeout(timer);
  }, [streamingMsgId, revealedLength, messages, isGenerating]);

  const scrollBucket = streamingMsgId !== null ? Math.floor(revealedLength / 100) : 0;
  useEffect(() => {
    endRef.current?.scrollIntoView({ behavior: "smooth" });
  }, [messages.length, scrollBucket]);

  useEffect(() => {
    return () => {
      stopRecRef.current?.();
      stopRecRef.current = null;
    };
  }, []);

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    const clean = composer.trim();
    if (!clean || isGenerating) return;
    setComposer("");
    setVoiceNote(null);
    const img = imageDataUrl;
    setImageDataUrl(undefined);
    onSendPrompt(clean, img);
  };

  const handleMicToggle = () => {
    if (isListening) {
      stopRecRef.current?.();
      stopRecRef.current = null;
      setIsListening(false);
      return;
    }
    stopBrowserSpeech();
    setVoiceNote(null);
    setIsListening(true);
    stopRecRef.current = startBrowserSpeechRecognition(
      (partial) => setComposer(partial),
      (finalText) => {
        stopRecRef.current = null;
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

  const handleImagePick = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = () => setImageDataUrl(String(reader.result));
    reader.readAsDataURL(file);
  };

  return (
    <div className="flex flex-col h-full max-w-6xl mx-auto w-full gap-3 p-2.5 sm:p-4 md:p-5">
      {/* Clean Header & Thread Selector */}
      <div className="obsidian-glass-panel rounded-2xl p-3.5 flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2.5 min-w-0">
          <Sparkles className="w-5 h-5 shrink-0" style={{ color: "var(--primary)" }} />
          <div>
            <h1 className="text-sm font-bold tracking-wide" style={{ color: "var(--text-primary)" }}>
              Icynigma.ai
            </h1>
            <p className="text-xs" style={{ color: "var(--text-secondary)" }}>
              {isOffline ? "Offline Mode" : "Personal Adaptive Companion"}
            </p>
          </div>
        </div>
        <div className="flex items-center gap-2 overflow-x-auto max-w-full">
          {threads.slice(0, 4).map((t) => (
            <button
              key={t.id}
              type="button"
              onClick={() => onSelectThread(t.id)}
              className="px-3 py-1.5 rounded-xl text-xs font-medium border transition-colors whitespace-nowrap min-h-[44px]"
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
            className="px-3 py-1.5 rounded-xl text-xs font-semibold border flex items-center gap-1 min-h-[44px]"
            style={{
              background: "var(--surface-elevated)",
              color: "var(--primary)",
              borderColor: "var(--border-bright)"
            }}
          >
            <Plus className="w-3.5 h-3.5" /> New
          </button>
          <button
            type="button"
            onClick={onOpenTerminal}
            aria-label="Open Linux Terminal"
            className="px-3 py-1.5 rounded-xl text-xs font-semibold border flex items-center gap-1 min-h-[44px]"
            style={{
              background: "var(--surface-elevated)",
              color: "var(--text-primary)",
              borderColor: "var(--border)"
            }}
          >
            <TerminalIcon className="w-3.5 h-3.5" style={{ color: "var(--primary)" }} /> Terminal
          </button>
          {onOpenWorkflows && (
            <button
              type="button"
              onClick={onOpenWorkflows}
              aria-label="Open Visual Workflow Builder"
              className="px-3 py-1.5 rounded-xl text-xs font-semibold border flex items-center gap-1 min-h-[44px]"
              style={{
                background: "var(--surface-elevated)",
                color: "var(--text-primary)",
                borderColor: "var(--border-bright)"
              }}
            >
              <Network className="w-3.5 h-3.5" style={{ color: "var(--primary)" }} /> Workflows
            </button>
          )}
          {threads.length > 1 && (
            <button
              type="button"
              onClick={() => onDeleteThread(activeThreadId)}
              aria-label="Delete thread"
              className="p-2 rounded-xl border min-w-[44px] min-h-[44px] flex items-center justify-center"
              style={{ borderColor: "var(--border)", color: "var(--text-muted)" }}
            >
              <Trash2 className="w-4 h-4" />
            </button>
          )}
        </div>
      </div>

      {/* Adaptive Style Mode Selector */}
      <div className="flex items-center gap-2 overflow-x-auto pb-1">
        <button
          type="button"
          onClick={() => onSelectCrew(undefined)}
          className="px-3 py-1.5 rounded-full text-xs font-semibold border whitespace-nowrap"
          style={{
            background: !lockedCrewId && !activeCustomPersonaId ? "var(--primary)" : "var(--surface)",
            color: !lockedCrewId && !activeCustomPersonaId ? "var(--primary-fg)" : "var(--text-secondary)",
            borderColor: !lockedCrewId && !activeCustomPersonaId ? "var(--primary)" : "var(--border)"
          }}
        >
          Auto
        </button>
        {COMPANION_MIND_MODES.map((c) => {
          const active = lockedCrewId === c.id && !activeCustomPersonaId;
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
        {customPersonas.map((p) => {
          const active = activeCustomPersonaId === p.id;
          return (
            <button
              key={p.id}
              type="button"
              onClick={() => onSelectCustomPersona?.(active ? undefined : p.id)}
              className="px-3 py-1.5 rounded-full text-xs font-semibold border whitespace-nowrap flex items-center gap-1.5"
              style={{
                background: active ? `${p.colorHex}33` : "var(--surface)",
                color: "var(--text-primary)",
                borderColor: active ? p.colorHex : `${p.colorHex}80`
              }}
            >
              <span className="w-2 h-2 rounded-full" style={{ background: p.colorHex }} />
              {p.codename}
            </button>
          );
        })}
      </div>

      {/* Message Stream */}
      <div className="flex-1 overflow-y-auto space-y-3 pr-1">
        {messages.length === 0 && (
          <div className="obsidian-glass-panel rounded-2xl p-6 text-center space-y-3">
            <div className="flex justify-center">
              <Living3DPortrait phase={isGenerating ? "THINKING" : "IDLE"} size={136} />
            </div>
            <h2 className="text-base font-semibold" style={{ color: "var(--text-primary)" }}>
              Ready to chat
            </h2>
            <p className="text-xs max-w-md mx-auto" style={{ color: "var(--text-secondary)" }}>
              Start talking naturally — Icynigma learns your preferences over time. Use `/remember`, `/bpm 113`, `/terminal`, or `/help`.
            </p>
            <div className="flex flex-wrap justify-center gap-2 pt-1">
              {["Introduce yourself", "/terminal", "/bpm 113", "/help"].map((chip) => (
                <button
                  key={chip}
                  type="button"
                  onClick={() => onSendPrompt(chip)}
                  className="px-3 py-1.5 rounded-xl text-xs border"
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
          const isTypewriting = !isUser && streamingMsgId === m.id && revealedLength < m.content.length;
          const visibleText = isTypewriting ? m.content.slice(0, revealedLength) : m.content;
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
                    {isUser ? "YOU" : m.providerTag || "ICYNIGMA"}
                  </span>
                  {!isUser && (
                    <div className="flex items-center gap-1">
                      {isTypewriting && (
                        <button
                          type="button"
                          onClick={() => {
                            setRevealedLength(m.content.length);
                            setStreamingMsgId(null);
                          }}
                          aria-label="Skip typing animation"
                          className="px-3 py-1.5 rounded-lg text-xs font-semibold border min-h-[44px] flex items-center justify-center"
                          style={{
                            borderColor: "var(--border)",
                            color: "var(--primary)",
                            background: "var(--surface-elevated)"
                          }}
                        >
                          Skip
                        </button>
                      )}
                      <button
                        type="button"
                        onClick={() => onSpeakText(m.content)}
                        aria-label="Speak response"
                        className="p-1.5 rounded-lg min-w-[36px] min-h-[36px] flex items-center justify-center"
                        style={{ color: "var(--text-secondary)" }}
                      >
                        <Volume2 className="w-3.5 h-3.5" />
                      </button>
                    </div>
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
                  {visibleText}
                  {isTypewriting && (
                    <span className="typewriter-cursor" aria-hidden="true">▌</span>
                  )}
                </div>
              </div>
            </div>
          );
        })}
        <div ref={endRef} />
      </div>

      {/* Voice Input Error Banner */}
      {voiceNote && (
        <div
          role="alert"
          className="obsidian-glass-panel rounded-xl px-3 py-2 text-xs flex items-center justify-between gap-2"
          style={{ borderColor: "var(--warning)", color: "var(--warning)" }}
        >
          <span>{voiceNote}</span>
          <button
            type="button"
            onClick={() => setVoiceNote(null)}
            aria-label="Dismiss voice notice"
            className="font-semibold underline shrink-0"
          >
            Dismiss
          </button>
        </div>
      )}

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
          placeholder="Message Icynigma.ai or run !cmd / /terminal..."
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
  onUpdatePrefs: (patch: Partial<AppPreferences>) => void;
  onRunPrompt: (text: string, snapshotDataUrl?: string) => Promise<string>;
  onSpeakText: (text: string, onDone: () => void) => void;
}> = ({ prefs, onUpdatePrefs, onRunPrompt, onSpeakText }) => {
  const [mode, setMode] = useState<"Voice Stage" | "Face-to-Face">("Voice Stage");
  const [phase, setPhase] = useState<LivePhase>("IDLE");
  const [selectedAvatarId, setSelectedAvatarId] = useState(1);
  const [transcript, setTranscript] = useState("");
  const [lastReply, setLastReply] = useState("");
  const [camEnabled, setCamEnabled] = useState(false);
  const [lookVec, setLookVec] = useState<{ x: number; y: number }>({ x: 0, y: 0 });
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
            // Subtle eye shimmer toward camera brightness shift
            setLookVec({ x: ((luma % 20) - 10) * 0.03, y: 0 });
          }
        }, 1200);
      })
      .catch(() => {
        setVoiceNote("Camera permission unavailable.");
        setCamEnabled(false);
      });
    return () => {
      if (timer) window.clearInterval(timer);
      streamRef.current?.getTracks().forEach((t) => t.stop());
    };
  }, [camEnabled]);

  useEffect(() => {
    return () => {
      stopRecRef.current?.();
      stopRecRef.current = null;
    };
  }, []);

  const handleTurn = async (text: string) => {
    const clean = text.trim();
    if (!clean) {
      setPhase("IDLE");
      return;
    }
    setPhase("THINKING");
    try {
      let snap: string | undefined;
      if (camEnabled && videoRef.current) {
        snap = computeVideoFrameLuma(videoRef.current).snapshotDataUrl;
      }
      const reply = await onRunPrompt(clean, snap);
      setLastReply(reply);
      setPhase("SPEAKING");
      onSpeakText(reply, () => setPhase("IDLE"));
    } catch {
      setVoiceNote("Couldn't complete that voice turn. Please try again.");
      setPhase("IDLE");
    }
  };

  const handleMicToggle = () => {
    if (phase === "LISTENING") {
      stopRecRef.current?.();
      stopRecRef.current = null;
      setPhase("IDLE");
      return;
    }
    stopBrowserSpeech();
    setVoiceNote(null);
    setPhase("LISTENING");
    stopRecRef.current = startBrowserSpeechRecognition(
      (partial) => setTranscript(partial),
      (finalText) => {
        stopRecRef.current = null;
        setTranscript(finalText);
        void handleTurn(finalText);
      },
      (err) => {
        stopRecRef.current = null;
        setVoiceNote(err);
        setPhase("IDLE");
      },
      () => {
        stopRecRef.current = null;
        setPhase((prev) => (prev === "LISTENING" ? "IDLE" : prev));
      }
    );
  };

  const activeAvatar = CYBER_AVATARS.find((a) => a.id === selectedAvatarId) ?? CYBER_AVATARS[0];

  return (
    <div
      className="max-w-6xl mx-auto w-full p-3 sm:p-4 lg:p-6 overflow-y-auto h-full"
      onMouseMove={(e) => {
        if (camEnabled) return;
        const nx = (e.clientX / Math.max(1, window.innerWidth)) * 2 - 1;
        const ny = (e.clientY / Math.max(1, window.innerHeight)) * 2 - 1;
        setLookVec({ x: nx, y: ny });
      }}
    >
      <div className="grid grid-cols-1 lg:grid-cols-[1.15fr_0.85fr] gap-4 items-start">
        <div className="obsidian-glass-panel rounded-2xl p-4 sm:p-5 flex flex-col items-center gap-4 text-center">
          {/* Top Row: Live Mode & Toggleable Subtitles Switch */}
          <div className="w-full flex flex-wrap items-center justify-between gap-2">
            <div className="flex items-center gap-2">
              {(["Voice Stage", "Face-to-Face"] as const).map((m) => (
                <button
                  key={m}
                  type="button"
                  onClick={() => setMode(m)}
                  className="px-4 py-1.5 rounded-full text-xs font-bold border min-h-[44px]"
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

            <button
              type="button"
              onClick={() => onUpdatePrefs({ liveSubtitlesEnabled: !prefs.liveSubtitlesEnabled })}
              className="px-3.5 py-1.5 rounded-full text-xs font-semibold border flex items-center gap-1.5 min-h-[44px]"
              style={{
                background: prefs.liveSubtitlesEnabled ? "var(--surface-elevated)" : "var(--surface)",
                color: prefs.liveSubtitlesEnabled ? "var(--primary)" : "var(--text-secondary)",
                borderColor: prefs.liveSubtitlesEnabled ? "var(--primary)" : "var(--border)"
              }}
            >
              <Captions className="w-3.5 h-3.5" />
              Subtitles: {prefs.liveSubtitlesEnabled ? "ON" : "OFF (Voice Priority)"}
            </button>
          </div>

          <Living3DPortrait
            phase={phase}
            accentHex={activeAvatar.primary}
            secondaryHex={activeAvatar.accent}
            hairHex={activeAvatar.hairHex}
            irisHex={activeAvatar.irisHex}
            camEnabled={camEnabled}
            lookX={lookVec.x}
            lookY={lookVec.y}
            size={212}
          />

          <AudioWaveVisualizer phase={phase} accentHex={activeAvatar.primary} />

          <div className="space-y-1.5">
            <div className="flex items-center justify-center gap-2 flex-wrap">
              <span className="text-xs font-semibold tracking-wider uppercase" style={{ color: "var(--primary)" }}>
                {activeAvatar.name} • {phase}
              </span>
              {camEnabled && (
                <span
                  className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[11px] font-semibold"
                  style={{ background: "rgba(16, 185, 129, 0.16)", color: "#10B981" }}
                >
                  <Eye className="w-3 h-3" /> Eye Contact Active
                </span>
              )}
            </div>

            {prefs.liveSubtitlesEnabled ? (
              <p className="text-sm max-w-xl" style={{ color: "var(--text-primary)" }}>
                {lastReply || "Listening ready — speak whenever you'd like."}
              </p>
            ) : (
              <p className="text-xs" style={{ color: "var(--text-secondary)" }}>
                Spoken Voice Priority active. Toggle Subtitles above if you want live text displayed.
              </p>
            )}

            {voiceNote && (
              <p className="text-xs mt-1" style={{ color: "var(--warning)" }}>
                {voiceNote}
              </p>
            )}
          </div>

          {camEnabled && (
            <div className="flex flex-col items-center gap-1">
              <video ref={videoRef} muted className="w-44 h-32 rounded-xl object-cover border" style={{ borderColor: "var(--primary)" }} />
            </div>
          )}

          <div className="flex flex-wrap items-center justify-center gap-2.5 sm:gap-3">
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
              {phase === "LISTENING" ? "Stop Listening" : `Talk (${mode})`}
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
              {camEnabled ? "Turn Off Camera" : "Enable Eye Contact Cam"}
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
              <VolumeX className="w-4 h-4" /> Stop Speaking
            </button>
          </div>

          {/* Optional typed turn when desired */}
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
              placeholder="Optional message..."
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

        {/* 8 Companion Personas */}
        <div className="obsidian-glass-panel rounded-2xl p-4 space-y-3">
          <h3 className="text-xs font-bold uppercase tracking-wider" style={{ color: "var(--primary)" }}>
            Companion Look & Presence
          </h3>
          <div className="grid grid-cols-2 sm:grid-cols-4 lg:grid-cols-2 gap-2.5">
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
