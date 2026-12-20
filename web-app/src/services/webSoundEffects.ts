/**
 * Synthesized Web Audio API feedback cues for navigation, messaging, and tool events.
 * Degrades silently in headless/test environments without Web Audio.
 */

let sharedAudioCtx: AudioContext | null = null;

export function clampWebVolume(volume?: number): number {
  if (typeof volume !== "number" || !Number.isFinite(volume)) return 0.75;
  return Math.min(1, Math.max(0, Math.round(volume * 100) / 100));
}

function getAudioContext(): AudioContext | null {
  if (typeof window === "undefined") return null;
  const Ctx =
    window.AudioContext ||
    (window as unknown as { webkitAudioContext?: typeof AudioContext }).webkitAudioContext;
  if (!Ctx) return null;
  if (!sharedAudioCtx) {
    try {
      sharedAudioCtx = new Ctx();
    } catch {
      return null;
    }
  }
  if (sharedAudioCtx.state === "suspended") {
    void sharedAudioCtx.resume().catch(() => {});
  }
  return sharedAudioCtx;
}

function playToneSequence(
  notes: { freq: number; durationMs: number; delayMs: number; gain: number; type?: OscillatorType }[],
  volume = 0.75
): void {
  const vol = clampWebVolume(volume);
  if (vol <= 0.001) return;
  const ctx = getAudioContext();
  if (!ctx) return;

  const baseTime = ctx.currentTime;
  for (const n of notes) {
    try {
      const osc = ctx.createOscillator();
      const gainNode = ctx.createGain();
      osc.type = n.type ?? "sine";
      osc.frequency.setValueAtTime(n.freq, baseTime + n.delayMs / 1000);

      const start = baseTime + n.delayMs / 1000;
      const durSec = n.durationMs / 1000;
      const peakGain = Math.max(0.0002, n.gain * vol);
      gainNode.gain.setValueAtTime(0.0001, start);
      gainNode.gain.exponentialRampToValueAtTime(peakGain, start + Math.min(0.015, durSec * 0.25));
      gainNode.gain.exponentialRampToValueAtTime(0.0001, start + durSec);

      osc.connect(gainNode);
      gainNode.connect(ctx.destination);
      osc.start(start);
      osc.stop(start + durSec + 0.01);
    } catch {
      // ignore audio node errors
    }
  }
}

export function playWebRouteSwitch(enabled = true, volume = 0.75): void {
  if (!enabled) return;
  playToneSequence(
    [
      { freq: 587.33, durationMs: 45, delayMs: 0, gain: 0.08, type: "sine" },
      { freq: 880.0, durationMs: 65, delayMs: 38, gain: 0.09, type: "triangle" }
    ],
    volume
  );
}

export function playWebMessageSent(enabled = true, volume = 0.75): void {
  if (!enabled) return;
  playToneSequence(
    [
      { freq: 493.88, durationMs: 36, delayMs: 0, gain: 0.08, type: "sine" },
      { freq: 739.99, durationMs: 52, delayMs: 32, gain: 0.1, type: "triangle" }
    ],
    volume
  );
}

export function playWebToolEvent(success = true, enabled = true, volume = 0.75): void {
  if (!enabled) return;
  if (success) {
    playToneSequence(
      [
        { freq: 587.33, durationMs: 38, delayMs: 0, gain: 0.07, type: "sine" },
        { freq: 783.99, durationMs: 44, delayMs: 34, gain: 0.08, type: "sine" },
        { freq: 1046.5, durationMs: 68, delayMs: 72, gain: 0.09, type: "triangle" }
      ],
      volume
    );
  } else {
    playToneSequence(
      [
        { freq: 349.23, durationMs: 58, delayMs: 0, gain: 0.08, type: "triangle" },
        { freq: 261.63, durationMs: 95, delayMs: 52, gain: 0.07, type: "sine" }
      ],
      volume
    );
  }
}

export function playWebControlTaskStart(enabled = true, volume = 0.75): void {
  if (!enabled) return;
  playToneSequence(
    [
      { freq: 659.25, durationMs: 50, delayMs: 0, gain: 0.09, type: "triangle" },
      { freq: 987.77, durationMs: 80, delayMs: 45, gain: 0.1, type: "sine" }
    ],
    volume
  );
}

export function playWebControlTaskComplete(success = true, enabled = true, volume = 0.75): void {
  playWebToolEvent(success, enabled, volume);
}
