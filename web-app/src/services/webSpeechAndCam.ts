export function isWebSpeechRecognitionSupported(): boolean {
  if (typeof window === "undefined") return false;
  const w = window as unknown as {
    SpeechRecognition?: unknown;
    webkitSpeechRecognition?: unknown;
  };
  return Boolean(w.SpeechRecognition || w.webkitSpeechRecognition);
}

export function startBrowserSpeechRecognition(
  onPartial: (text: string) => void,
  onFinal: (text: string) => void,
  onError: (msg: string) => void
): () => void {
  if (typeof window === "undefined") {
    onError("Window unavailable");
    return () => {};
  }
  const w = window as unknown as {
    SpeechRecognition?: new () => {
      lang: string;
      interimResults: boolean;
      continuous: boolean;
      onresult: ((e: { results: ArrayLike<{ isFinal: boolean; 0: { transcript: string } }> }) => void) | null;
      onerror: ((e: { error?: string }) => void) | null;
      start: () => void;
      stop: () => void;
    };
    webkitSpeechRecognition?: new () => {
      lang: string;
      interimResults: boolean;
      continuous: boolean;
      onresult: ((e: { results: ArrayLike<{ isFinal: boolean; 0: { transcript: string } }> }) => void) | null;
      onerror: ((e: { error?: string }) => void) | null;
      start: () => void;
      stop: () => void;
    };
  };
  const Ctor = w.SpeechRecognition ?? w.webkitSpeechRecognition;
  if (!Ctor) {
    onError("Web SpeechRecognition unavailable in this browser; type your Live prompt below.");
    return () => {};
  }
  const rec = new Ctor();
  rec.lang = "en-US";
  rec.interimResults = true;
  rec.continuous = false;
  rec.onresult = (event) => {
    let transcript = "";
    let isFinal = false;
    for (let i = 0; i < event.results.length; i++) {
      const r = event.results[i];
      transcript += r[0].transcript;
      if (r.isFinal) isFinal = true;
    }
    if (isFinal) {
      onFinal(transcript.trim());
    } else {
      onPartial(transcript.trim());
    }
  };
  rec.onerror = (ev) => {
    onError(`Speech recognition: ${ev.error ?? "unavailable"}`);
  };
  rec.start();
  return () => {
    try {
      rec.stop();
    } catch {
      // ignore stop errors
    }
  };
}

export interface BrowserVoiceOption {
  voiceURI: string;
  name: string;
  lang: string;
  isDefault: boolean;
  label: string;
}

export interface BrowserSpeechOptions {
  rate?: number;
  pitch?: number;
  voiceURI?: string;
  onStart?: () => void;
  onEnd?: () => void;
}

export function clampTtsRate(rate?: number): number {
  if (typeof rate !== "number" || !Number.isFinite(rate)) return 1.0;
  return Math.min(2.0, Math.max(0.6, Math.round(rate * 100) / 100));
}

export function clampTtsPitch(pitch?: number): number {
  if (typeof pitch !== "number" || !Number.isFinite(pitch)) return 1.0;
  return Math.min(1.4, Math.max(0.7, Math.round(pitch * 100) / 100));
}

export function isWebSpeechSynthesisSupported(): boolean {
  return typeof window !== "undefined" && "speechSynthesis" in window;
}

export function getBrowserVoices(): BrowserVoiceOption[] {
  if (!isWebSpeechSynthesisSupported()) return [];
  try {
    const raw = window.speechSynthesis.getVoices() ?? [];
    const seen = new Set<string>();
    return raw
      .filter((v) => {
        if (!v.voiceURI || seen.has(v.voiceURI)) return false;
        seen.add(v.voiceURI);
        return true;
      })
      .sort((a, b) => {
        if (a.default !== b.default) return a.default ? -1 : 1;
        const langCmp = a.lang.localeCompare(b.lang);
        return langCmp !== 0 ? langCmp : a.name.localeCompare(b.name);
      })
      .slice(0, 50)
      .map((v) => ({
        voiceURI: v.voiceURI,
        name: v.name,
        lang: v.lang,
        isDefault: Boolean(v.default),
        label: `${v.name} (${v.lang})${v.localService ? "" : " • Cloud"}`
      }));
  } catch {
    return [];
  }
}

export function subscribeBrowserVoices(onVoicesChanged: (voices: BrowserVoiceOption[]) => void): () => void {
  onVoicesChanged(getBrowserVoices());
  if (!isWebSpeechSynthesisSupported()) return () => {};
  const handler = () => onVoicesChanged(getBrowserVoices());
  const synth = window.speechSynthesis;
  synth.addEventListener?.("voiceschanged", handler);
  const timer = window.setTimeout(handler, 250);
  return () => {
    window.clearTimeout(timer);
    synth.removeEventListener?.("voiceschanged", handler);
  };
}

export function speakBrowserText(
  text: string,
  optionsOrOnEnd?: BrowserSpeechOptions | (() => void)
): void {
  const options: BrowserSpeechOptions =
    typeof optionsOrOnEnd === "function" ? { onEnd: optionsOrOnEnd } : (optionsOrOnEnd ?? {});
  if (!isWebSpeechSynthesisSupported()) {
    options.onEnd?.();
    return;
  }
  try {
    window.speechSynthesis.cancel();
    const clean = text.replace(/[#*_`]/g, "").slice(0, 600);
    const utter = new SpeechSynthesisUtterance(clean);
    utter.rate = clampTtsRate(options.rate);
    utter.pitch = clampTtsPitch(options.pitch);
    if (options.voiceURI) {
      const match = window.speechSynthesis.getVoices().find((v) => v.voiceURI === options.voiceURI);
      if (match) {
        utter.voice = match;
      }
    }
    utter.onstart = () => options.onStart?.();
    utter.onend = () => options.onEnd?.();
    utter.onerror = () => options.onEnd?.();
    window.speechSynthesis.speak(utter);
  } catch {
    options.onEnd?.();
  }
}

export function stopBrowserSpeech(): void {
  if (isWebSpeechSynthesisSupported()) {
    try {
      window.speechSynthesis.cancel();
    } catch {
      // ignore
    }
  }
}

export function computeVideoFrameLuma(video: HTMLVideoElement): { luma: number; snapshotDataUrl?: string } {
  try {
    const canvas = document.createElement("canvas");
    canvas.width = 64;
    canvas.height = 48;
    const ctx = canvas.getContext("2d");
    if (!ctx) return { luma: 0 };
    ctx.drawImage(video, 0, 0, canvas.width, canvas.height);
    const pixels = ctx.getImageData(0, 0, canvas.width, canvas.height).data;
    let total = 0;
    for (let i = 0; i < pixels.length; i += 4) {
      total += 0.299 * pixels[i] + 0.587 * pixels[i + 1] + 0.114 * pixels[i + 2];
    }
    const avg = Math.round(total / (pixels.length / 4));
    return { luma: avg, snapshotDataUrl: canvas.toDataURL("image/jpeg", 0.72) };
  } catch {
    return { luma: 0 };
  }
}
