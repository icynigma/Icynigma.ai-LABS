import React, { useEffect, useState } from "react";

export type LivePhase = "IDLE" | "LISTENING" | "THINKING" | "SPEAKING";

/**
 * Expressive 3D Anime-Inspired Companion Portrait (MIAI-style).
 * Supports soft breathing motion, natural blinking, camera/pointer eye contact
 * gaze tracking, warm cheek blush, and spoken mouth lip-sync.
 */
export const Living3DPortrait: React.FC<{
  phase: LivePhase;
  accentHex?: string;
  secondaryHex?: string;
  hairHex?: string;
  irisHex?: string;
  size?: number;
  camEnabled?: boolean;
  lookX?: number; // -1..1
  lookY?: number; // -1..1
}> = ({
  phase,
  accentHex = "var(--primary)",
  secondaryHex = "var(--tertiary)",
  hairHex = "#1E293B",
  irisHex = "#00D8F6",
  size = 204,
  camEnabled = false,
  lookX = 0,
  lookY = 0
}) => {
  const [isBlinking, setIsBlinking] = useState(false);
  const [speakFrame, setSpeakFrame] = useState(0);

  // Natural blinking cycle
  useEffect(() => {
    let timer: number;
    let blinkTimeout: number;
    const scheduleBlink = () => {
      const waitMs = 2400 + Math.random() * 2400;
      timer = window.setTimeout(() => {
        setIsBlinking(true);
        blinkTimeout = window.setTimeout(() => {
          setIsBlinking(false);
          scheduleBlink();
        }, 145);
      }, waitMs);
    };
    scheduleBlink();
    return () => {
      window.clearTimeout(timer);
      window.clearTimeout(blinkTimeout);
    };
  }, []);

  // Lip-sync vowel modulation while speaking
  useEffect(() => {
    if (phase !== "SPEAKING") {
      setSpeakFrame(0);
      return;
    }
    const id = window.setInterval(() => {
      setSpeakFrame((f) => (f + 1) % 4);
    }, 125);
    return () => window.clearInterval(id);
  }, [phase]);

  // Eye gaze stays attentively locked toward the camera lens when camEnabled is active,
  // or follows gentle pointer gaze otherwise.
  const clampedX = camEnabled ? Math.max(-1.6, Math.min(1.6, lookX * 1.4)) : Math.max(-3.8, Math.min(3.8, lookX * 3.8));
  const clampedY = camEnabled ? Math.max(-1.2, Math.min(1.2, lookY * 1.1)) : Math.max(-2.6, Math.min(2.6, lookY * 2.6));

  const headTiltDeg =
    phase === "LISTENING" ? -2.5 : phase === "THINKING" ? 3.2 : phase === "SPEAKING" ? 1.0 : 0;

  const mouthHeight =
    phase === "SPEAKING"
      ? [4.5, 9.5, 6.5, 11.0][speakFrame]
      : phase === "LISTENING"
        ? 3.2
        : 2.2;

  return (
    <div
      className="relative flex items-center justify-center select-none"
      style={{ width: size, height: size }}
      aria-label={`Icynigma 3D Companion (${phase})`}
    >
      {/* Ambient 3D Halo */}
      <div
        className={`absolute inset-2 rounded-full blur-2xl transition-all duration-700 ${
          phase === "SPEAKING" ? "opacity-55 scale-105" : camEnabled ? "opacity-45" : "opacity-30"
        }`}
        style={{
          background: `radial-gradient(circle, ${accentHex}, ${secondaryHex}, transparent 72%)`
        }}
      />

      <svg
        viewBox="0 0 220 220"
        className="w-full h-full drop-shadow-2xl transition-transform duration-500"
        style={{ transform: `rotate(${headTiltDeg}deg)` }}
      >
        <defs>
          <linearGradient id="miaiHaloGrad" x1="0%" y1="0%" x2="100%" y2="100%">
            <stop offset="0%" stopColor={accentHex} />
            <stop offset="55%" stopColor={secondaryHex} />
            <stop offset="100%" stopColor={irisHex} />
          </linearGradient>

          <radialGradient id="miaiSkinGrad" cx="48%" cy="38%" r="62%">
            <stop offset="0%" stopColor="#FFF5EE" />
            <stop offset="68%" stopColor="#FFE1D2" />
            <stop offset="100%" stopColor="#F2C0AF" />
          </radialGradient>

          <linearGradient id="miaiHairGrad" x1="15%" y1="0%" x2="85%" y2="100%">
            <stop offset="0%" stopColor={hairHex} />
            <stop offset="65%" stopColor={hairHex} />
            <stop offset="100%" stopColor={secondaryHex} stopOpacity="0.65" />
          </linearGradient>

          <linearGradient id="miaiIrisGrad" x1="0%" y1="0%" x2="0%" y2="100%">
            <stop offset="0%" stopColor="#0F172A" />
            <stop offset="55%" stopColor={irisHex} />
            <stop offset="100%" stopColor={accentHex} />
          </linearGradient>

          <radialGradient id="miaiBlushGrad" cx="50%" cy="50%" r="50%">
            <stop offset="0%" stopColor="#FF7A9E" stopOpacity="0.48" />
            <stop offset="100%" stopColor="#FF7A9E" stopOpacity="0" />
          </radialGradient>
        </defs>

        {/* Orbiting energy ring */}
        <circle
          cx="110"
          cy="110"
          r="98"
          fill="none"
          stroke="url(#miaiHaloGrad)"
          strokeWidth={phase === "SPEAKING" ? "2.8" : "1.8"}
          strokeDasharray="16 8 4 8"
          opacity="0.72"
          className={phase === "THINKING" ? "origin-center animate-spin" : ""}
        />

        {/* Back hair silhouette */}
        <path
          d="M 44 114 C 38 64, 68 32, 110 32 C 152 32, 182 64, 176 114 L 182 178 C 165 190, 148 188, 140 174 L 80 174 C 72 188, 55 190, 38 178 Z"
          fill="url(#miaiHairGrad)"
        />

        {/* Neck & collar */}
        <path d="M 96 164 L 124 164 L 128 192 Q 110 198 92 192 Z" fill="#F2C0AF" />
        <path
          d="M 72 196 Q 110 182 148 196 L 160 212 Q 110 218 60 212 Z"
          fill="url(#miaiHaloGrad)"
          opacity="0.88"
        />

        {/* Expressive 3D Anime Head / Chin */}
        <path
          d="M 62 104 C 60 66, 82 52, 110 52 C 138 52, 160 66, 158 104 C 157 138, 136 165, 110 170 C 84 165, 63 138, 62 104 Z"
          fill="url(#miaiSkinGrad)"
          stroke="#E5B1A0"
          strokeWidth="1"
        />

        {/* Soft specular cheek & forehead glow for 3D depth */}
        <ellipse cx="95" cy="84" rx="22" ry="12" fill="#FFFFFF" opacity="0.22" />
        <ellipse cx="77" cy="128" rx="14" ry="8" fill="url(#miaiBlushGrad)" />
        <ellipse cx="143" cy="128" rx="14" ry="8" fill="url(#miaiBlushGrad)" />

        {/* Eyebrows reflecting live mood */}
        <path
          d={
            phase === "THINKING"
              ? "M 72 95 Q 84 90 95 96"
              : "M 72 96 Q 84 92 95 95"
          }
          fill="none"
          stroke={hairHex}
          strokeWidth="2.4"
          strokeLinecap="round"
        />
        <path
          d={
            phase === "THINKING"
              ? "M 125 93 Q 137 86 148 92"
              : "M 125 95 Q 136 92 148 96"
          }
          fill="none"
          stroke={hairHex}
          strokeWidth="2.4"
          strokeLinecap="round"
        />

        {/* Eyes + Animated Iris Gaze + Dual Catchlights */}
        {!isBlinking ? (
          <g>
            {/* Left Eye */}
            <ellipse cx="85" cy="113" rx="14.5" ry="13.5" fill="#FFFFFF" />
            <g transform={`translate(${clampedX}, ${clampedY})`}>
              <ellipse cx="85" cy="113.5" rx="9.8" ry="11.2" fill="url(#miaiIrisGrad)" />
              <ellipse cx="85" cy="114.5" rx="4.5" ry="5.5" fill="#0B1120" />
              {/* Primary & secondary catchlights */}
              <circle cx="80.5" cy="108" r="3.4" fill="#FFFFFF" />
              <circle cx="89.5" cy="117.5" r="1.7" fill="#FFFFFF" opacity="0.9" />
            </g>
            {/* Upper Lash */}
            <path
              d="M 68 109 Q 85 96 101 108"
              fill="none"
              stroke="#1E293B"
              strokeWidth="4.2"
              strokeLinecap="round"
            />

            {/* Right Eye */}
            <ellipse cx="135" cy="113" rx="14.5" ry="13.5" fill="#FFFFFF" />
            <g transform={`translate(${clampedX}, ${clampedY})`}>
              <ellipse cx="135" cy="113.5" rx="9.8" ry="11.2" fill="url(#miaiIrisGrad)" />
              <ellipse cx="135" cy="114.5" rx="4.5" ry="5.5" fill="#0B1120" />
              <circle cx="130.5" cy="108" r="3.4" fill="#FFFFFF" />
              <circle cx="139.5" cy="117.5" r="1.7" fill="#FFFFFF" opacity="0.9" />
            </g>
            {/* Upper Lash */}
            <path
              d="M 119 108 Q 135 96 152 109"
              fill="none"
              stroke="#1E293B"
              strokeWidth="4.2"
              strokeLinecap="round"
            />
          </g>
        ) : (
          <g>
            <path d="M 70 113 Q 85 119 100 113" fill="none" stroke="#1E293B" strokeWidth="3.8" strokeLinecap="round" />
            <path d="M 120 113 Q 135 119 150 113" fill="none" stroke="#1E293B" strokeWidth="3.8" strokeLinecap="round" />
          </g>
        )}

        {/* Delicate nose shadow */}
        <path d="M 109 128 L 107.5 134 L 111 135" fill="none" stroke="#D99B89" strokeWidth="1.6" strokeLinecap="round" />

        {/* Expressive Mouth (lip-syncs while speaking, gentle smile otherwise) */}
        {phase === "SPEAKING" ? (
          <g>
            <ellipse cx="110" cy="149" rx="9.5" ry={mouthHeight} fill="#881337" stroke="#E11D48" strokeWidth="1.2" />
            <path d="M 104 152 Q 110 156 116 152" fill="#FB7185" opacity="0.8" />
          </g>
        ) : (
          <path
            d={
              phase === "LISTENING"
                ? "M 101 147 Q 110 153 119 147"
                : "M 100 146 Q 110 155 120 146"
            }
            fill="none"
            stroke="#BE185D"
            strokeWidth="2.4"
            strokeLinecap="round"
          />
        )}

        {/* Layered Anime Bangs & Side Locks */}
        <path
          d="M 52 106 C 50 56, 78 36, 110 36 C 142 36, 170 56, 168 106 C 164 86, 154 74, 144 90 C 138 68, 124 64, 116 90 C 109 64, 96 64, 88 92 C 80 68, 66 72, 52 106 Z"
          fill="url(#miaiHairGrad)"
        />
        {/* Luminous hair ribbon accent */}
        <path
          d="M 74 60 Q 110 47 146 60"
          fill="none"
          stroke={accentHex}
          strokeWidth="2.4"
          strokeLinecap="round"
          opacity="0.72"
        />

        {/* Active eye-contact badge ring dot when camera is live */}
        {camEnabled && (
          <circle cx="176" cy="48" r="6" fill="#10B981" stroke="#FFFFFF" strokeWidth="2" />
        )}
      </svg>
    </div>
  );
};
