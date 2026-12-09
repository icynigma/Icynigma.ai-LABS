import React from "react";

export type LivePhase = "IDLE" | "LISTENING" | "THINKING" | "SPEAKING";

export const Living3DPortrait: React.FC<{
  phase: LivePhase;
  accentHex?: string;
  secondaryHex?: string;
  size?: number;
}> = ({ phase, accentHex = "var(--primary)", secondaryHex = "var(--tertiary)", size = 184 }) => {
  const pulseClass =
    phase === "SPEAKING"
      ? "scale-105 animate-pulse"
      : phase === "LISTENING"
        ? "scale-[1.03]"
        : phase === "THINKING"
          ? "animate-spin"
          : "";

  return (
    <div
      className="relative flex items-center justify-center select-none"
      style={{ width: size, height: size }}
      aria-label={`Icynigma 3D Neural Face (${phase})`}
    >
      <div
        className="absolute inset-2 rounded-full blur-xl opacity-35 transition-all duration-500"
        style={{
          background: `radial-gradient(circle, ${accentHex}, ${secondaryHex}, transparent 70%)`
        }}
      />
      <svg
        viewBox="0 0 200 200"
        className={`w-full h-full drop-shadow-2xl transition-transform duration-300 ${
          phase === "SPEAKING" ? "scale-105" : "scale-100"
        }`}
      >
        <defs>
          <linearGradient id="icyRing" x1="0%" y1="0%" x2="100%" y2="100%">
            <stop offset="0%" stopColor="var(--primary)" />
            <stop offset="55%" stopColor="var(--tertiary)" />
            <stop offset="100%" stopColor="var(--secondary)" />
          </linearGradient>
          <radialGradient id="icyCore" cx="50%" cy="42%" r="55%">
            <stop offset="0%" stopColor="var(--surface-elevated)" />
            <stop offset="100%" stopColor="var(--bg)" />
          </radialGradient>
        </defs>

        <circle
          cx="100"
          cy="100"
          r="90"
          fill="none"
          stroke="url(#icyRing)"
          strokeWidth="2.5"
          strokeDasharray="10 6"
          className={phase === "THINKING" ? "origin-center animate-spin" : ""}
        />
        <circle cx="100" cy="100" r="76" fill="url(#icyCore)" stroke="var(--border-bright)" strokeWidth="1.5" />

        {/* Faceted 3D Mask Crest */}
        <polygon
          points="100,34 146,72 134,142 100,164 66,142 54,72"
          fill="none"
          stroke="url(#icyRing)"
          strokeWidth="2"
          opacity="0.9"
        />

        {/* Expressive Eyes */}
        <g>
          <polygon points="72,88 90,82 88,96 74,94" fill="var(--primary)" opacity={phase === "THINKING" ? 0.55 : 0.95} />
          <polygon points="128,88 110,82 112,96 126,94" fill="var(--primary)" opacity={phase === "THINKING" ? 0.55 : 0.95} />
        </g>

        {/* Vocal / Telemetry Resonator */}
        <rect
          x="74"
          y={phase === "SPEAKING" ? 116 : 120}
          width="52"
          height={phase === "SPEAKING" ? 14 : 6}
          rx="4"
          fill={phase === "LISTENING" ? "var(--positive)" : "url(#icyRing)"}
          className={pulseClass}
        />
      </svg>
    </div>
  );
};
