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

export function speakBrowserText(text: string, onEnd?: () => void): void {
  if (typeof window === "undefined" || !("speechSynthesis" in window)) {
    onEnd?.();
    return;
  }
  try {
    window.speechSynthesis.cancel();
    const clean = text.replace(/[#*_`]/g, "").slice(0, 600);
    const utter = new SpeechSynthesisUtterance(clean);
    utter.rate = 1.03;
    utter.onend = () => onEnd?.();
    utter.onerror = () => onEnd?.();
    window.speechSynthesis.speak(utter);
  } catch {
    onEnd?.();
  }
}

export function stopBrowserSpeech(): void {
  if (typeof window !== "undefined" && "speechSynthesis" in window) {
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
