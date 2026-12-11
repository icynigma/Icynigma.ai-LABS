/**
 * Synthesized Web Audio API feedback cues for navigation and action events.
 * Degrades silently in headless/test environments without Web Audio.
 */

let sharedAudioCtx: AudioContext | null = null;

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
  notes: { freq: number; durationMs: number; delayMs: number; gain: number; type?: OscillatorType }[]
): void {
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
      gainNode.gain.setValueAtTime(0.0001, start);
      gainNode.gain.exponentialRampToValueAtTime(n.gain, start + Math.min(0.015, durSec * 0.25));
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

export function playWebRouteSwitch(enabled = true): void {
  if (!enabled) return;
  playToneSequence([
    { freq: 587.33, durationMs: 45, delayMs: 0, gain: 0.06, type: "sine" },
    { freq: 880.0, durationMs: 65, delayMs: 38, gain: 0.07, type: "triangle" }
  ]);
}

export function playWebControlTaskStart(enabled = true): void {
  if (!enabled) return;
  playToneSequence([
    { freq: 659.25, durationMs: 50, delayMs: 0, gain: 0.08, type: "triangle" },
    { freq: 987.77, durationMs: 80, delayMs: 45, gain: 0.09, type: "sine" }
  ]);
}

export function playWebControlTaskComplete(success = true, enabled = true): void {
  if (!enabled) return;
  if (success) {
    playToneSequence([
      { freq: 523.25, durationMs: 55, delayMs: 0, gain: 0.07, type: "sine" },
      { freq: 659.25, durationMs: 60, delayMs: 48, gain: 0.08, type: "sine" },
      { freq: 783.99, durationMs: 110, delayMs: 96, gain: 0.09, type: "triangle" }
    ]);
  } else {
    playToneSequence([
      { freq: 329.63, durationMs: 75, delayMs: 0, gain: 0.08, type: "triangle" },
      { freq: 246.94, durationMs: 120, delayMs: 70, gain: 0.07, type: "sine" }
    ]);
  }
}
