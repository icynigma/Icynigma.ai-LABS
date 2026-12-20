export interface VoiceOption {
  voiceURI: string;
  name: string;
  lang: string;
  isDefault: boolean;
  label: string;
}

export function clampRate(rate?: number): number {
  if (typeof rate !== "number" || !Number.isFinite(rate)) return 1.0;
  return Math.min(2.0, Math.max(0.6, Math.round(rate * 100) / 100));
}

export function clampPitch(pitch?: number): number {
  if (typeof pitch !== "number" || !Number.isFinite(pitch)) return 1.0;
  return Math.min(1.4, Math.max(0.7, Math.round(pitch * 100) / 100));
}

export function getAvailableVoices(): VoiceOption[] {
  if (typeof window === "undefined" || !("speechSynthesis" in window)) return [];
  try {
    const seen = new Set<string>();
    return (window.speechSynthesis.getVoices() ?? [])
      .filter((v) => {
        if (!v.voiceURI || seen.has(v.voiceURI)) return false;
        seen.add(v.voiceURI);
        return true;
      })
      .sort((a, b) => (a.default !== b.default ? (a.default ? -1 : 1) : a.lang.localeCompare(b.lang)))
      .slice(0, 50)
      .map((v) => ({
        voiceURI: v.voiceURI,
        name: v.name,
        lang: v.lang,
        isDefault: Boolean(v.default),
        label: `${v.name} (${v.lang})`
      }));
  } catch {
    return [];
  }
}

export function speakAloud(
  text: string,
  opts: { rate?: number; pitch?: number; voiceName?: string; onEnd?: () => void } = {}
): void {
  if (typeof window === "undefined" || !("speechSynthesis" in window)) {
    opts.onEnd?.();
    return;
  }
  try {
    window.speechSynthesis.cancel();
    const utter = new SpeechSynthesisUtterance(text.replace(/[#*_`]/g, "").slice(0, 600));
    utter.rate = clampRate(opts.rate);
    utter.pitch = clampPitch(opts.pitch);
    if (opts.voiceName) {
      const match = window.speechSynthesis
        .getVoices()
        .find((v) => v.voiceURI === opts.voiceName || v.name === opts.voiceName);
      if (match) utter.voice = match;
    }
    utter.onend = () => opts.onEnd?.();
    utter.onerror = () => opts.onEnd?.();
    window.speechSynthesis.speak(utter);
  } catch {
    opts.onEnd?.();
  }
}

export function stopSpeaking(): void {
  if (typeof window !== "undefined" && "speechSynthesis" in window) {
    try {
      window.speechSynthesis.cancel();
    } catch {
      // ignore
    }
  }
}

interface SpeechRecognitionHandle {
  lang: string;
  interimResults: boolean;
  continuous: boolean;
  maxAlternatives?: number;
  onresult: ((e: { results: ArrayLike<{ isFinal: boolean; 0: { transcript: string } }> }) => void) | null;
  onerror: ((e: { error?: string }) => void) | null;
  onend: (() => void) | null;
  start: () => void;
  stop: () => void;
  abort?: () => void;
}

export function mapSpeechError(code?: string): string {
  switch (code) {
    case "not-allowed":
    case "service-not-allowed":
      return "Microphone permission blocked. Allow mic access in browser settings.";
    case "audio-capture":
      return "No working microphone found.";
    case "no-speech":
      return "No speech detected. Tap the mic and speak clearly.";
    case "network":
      return "Speech recognition network error.";
    case "aborted":
      return "Voice input stopped.";
    default:
      return `Speech recognition unavailable${code ? ` (${code})` : ""}.`;
  }
}

export function startVoiceCapture(
  onPartial: (text: string) => void,
  onFinal: (text: string) => void,
  onError: (msg: string) => void,
  onEnd?: () => void
): () => void {
  if (typeof window === "undefined") {
    onError("Window unavailable");
    onEnd?.();
    return () => {};
  }
  const w = window as unknown as {
    SpeechRecognition?: new () => SpeechRecognitionHandle;
    webkitSpeechRecognition?: new () => SpeechRecognitionHandle;
  };
  const Ctor = w.SpeechRecognition ?? w.webkitSpeechRecognition;
  if (!Ctor) {
    onError("Voice input isn't supported in this browser.");
    onEnd?.();
    return () => {};
  }
  let rec: SpeechRecognitionHandle;
  try {
    rec = new Ctor();
  } catch {
    onError("Unable to initialize speech recognition.");
    onEnd?.();
    return () => {};
  }
  rec.lang = typeof navigator !== "undefined" && navigator.language ? navigator.language : "en-US";
  rec.interimResults = true;
  rec.continuous = false;
  if ("maxAlternatives" in rec) rec.maxAlternatives = 1;

  let settled = false;
  let manuallyStopped = false;
  let lastPartial = "";

  const finalize = (text: string) => {
    if (settled) return;
    settled = true;
    const clean = text.trim();
    if (clean) onFinal(clean);
    else onError(mapSpeechError("no-speech"));
    onEnd?.();
  };

  rec.onresult = (e) => {
    if (settled) return;
    let text = "";
    let isFinal = false;
    for (let i = 0; i < e.results.length; i++) {
      const r = e.results[i];
      if (!r?.[0]?.transcript) continue;
      text += r[0].transcript;
      if (r.isFinal) isFinal = true;
    }
    const clean = text.trim();
    if (clean) {
      lastPartial = clean;
      onPartial(clean);
    }
    if (isFinal && clean) finalize(clean);
  };

  rec.onerror = (ev) => {
    if (settled) return;
    if (manuallyStopped && ev.error === "aborted") {
      settled = true;
      onEnd?.();
      return;
    }
    if (lastPartial && ev.error === "no-speech") {
      finalize(lastPartial);
      return;
    }
    settled = true;
    onError(mapSpeechError(ev.error));
    onEnd?.();
  };

  rec.onend = () => {
    if (settled) return;
    if (lastPartial && !manuallyStopped) {
      finalize(lastPartial);
      return;
    }
    settled = true;
    if (!manuallyStopped) onError(mapSpeechError("no-speech"));
    onEnd?.();
  };

  try {
    rec.start();
  } catch {
    settled = true;
    onError("Could not start microphone listening.");
    onEnd?.();
    return () => {};
  }

  return () => {
    manuallyStopped = true;
    try {
      if (typeof rec.abort === "function") rec.abort();
      else rec.stop();
    } catch {
      // ignore
    }
  };
}
