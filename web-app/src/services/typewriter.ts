export interface TypewriterStep {
  chunk: number;
  delayMs: number;
}

/**
 * Computes an adaptive chunk size and cadence so short replies feel crisp
 * while long technical replies finish comfortably in ~2 seconds.
 */
export function computeAdaptiveTypewriterStep(
  totalLength: number,
  remaining: number,
  nextBoundaryChar?: string
): TypewriterStep {
  const baseChunk =
    totalLength > 900 ? 16 : totalLength > 400 ? 9 : totalLength > 140 ? 5 : 3;
  const chunk = Math.max(1, Math.min(remaining, baseChunk));
  const delayMs =
    nextBoundaryChar === "." ||
    nextBoundaryChar === "!" ||
    nextBoundaryChar === "?" ||
    nextBoundaryChar === "\n"
      ? 42
      : nextBoundaryChar === "," ||
          nextBoundaryChar === ";" ||
          nextBoundaryChar === ":"
        ? 26
        : 16;
  return { chunk, delayMs };
}

export function prefersReducedMotion(): boolean {
  if (typeof window === "undefined" || typeof window.matchMedia !== "function") {
    return false;
  }
  return window.matchMedia("(prefers-reduced-motion: reduce)").matches;
}
