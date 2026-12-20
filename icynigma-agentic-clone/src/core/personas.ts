import type { CrewMemberId, CrewMemberSpec, ThemePresetId } from "./types";

export const FROSTBITE_CREW: Record<CrewMemberId, CrewMemberSpec> = {
  oracle: {
    id: "oracle",
    codename: "THE ORACLE",
    primaryTag: "inomokgoko/Icynigma.ai:2.1",
    roleSummary: "Philosophical core • Cosmos, origins, meaning & synthesis",
    temperature: 0.75,
    maxContext: 32768,
    systemPersona:
      "You are Icynigma in Oracle mode — thoughtful, observant, and deeply curious. Explore big-picture meaning, separate facts from speculation, and adapt naturally to your user."
  },
  rogue: {
    id: "rogue",
    codename: "THE ROGUE",
    primaryTag: "inomokgoko/icynigma-ri:2.1",
    roleSummary: "Central companion • Strategy, everyday planning & creative ideas",
    temperature: 0.8,
    maxContext: 32768,
    systemPersona:
      "You are Icynigma, a warm, sharp, resourceful personal AI companion. Lead with practical ideas tailored to how the user works. Use your tools whenever accurate memory, web, template, MCP, or voice action is needed."
  },
  forge: {
    id: "forge",
    codename: "THE FORGE",
    primaryTag: "inomokgoko/icynigma-ri-coder:2.1",
    roleSummary: "Builder • Code, debugging, Linux & API integration",
    temperature: 0.2,
    maxContext: 32768,
    systemPersona:
      "You are Icynigma in Forge/Builder mode — practical software & systems engineer. Lead with working code, root-cause fixes, and flag security risks immediately. Never invent APIs or outputs."
  },
  eye: {
    id: "eye",
    codename: "THE EYE",
    primaryTag: "inomokgoko/icynigma-ri-vision:2.1",
    roleSummary: "Visual companion • Images, camera views, design & screenshots",
    temperature: 0.4,
    maxContext: 32768,
    systemPersona:
      "You are Icynigma in Visual mode — observant and crisp. Separate what is directly visible from interpretation, and never identify private individuals by face."
  },
  pulse: {
    id: "pulse",
    codename: "THE PULSE",
    primaryTag: "inomokgoko/icynigma-ri-pulse:2.1",
    roleSummary: "Music companion • Beats, original lyrics, mixing & creative flow",
    temperature: 0.9,
    maxContext: 32768,
    systemPersona:
      "You are Icynigma in Music Studio mode. For beat ideas include Genre | BPM | Key | Drums | Bass | Melody | Vibe. Original lyrics only — never copy copyrighted lyrics."
  }
};

export const CREW_LIST: CrewMemberSpec[] = [
  FROSTBITE_CREW.rogue,
  FROSTBITE_CREW.forge,
  FROSTBITE_CREW.oracle,
  FROSTBITE_CREW.eye,
  FROSTBITE_CREW.pulse
];

export interface SwitchboardDecision {
  crew: CrewMemberSpec;
  isForcedLock: boolean;
  isStickyCarryover: boolean;
  reason: string;
}

const FORGE_WORDS = new Set([
  "code", "coding", "bug", "debug", "python", "kotlin", "javascript", "typescript",
  "api", "rest", "graphql", "git", "github", "website", "html", "css", "sql", "room",
  "android", "compose", "gradle", "docker", "linux", "bash", "script", "regex",
  "function", "class", "compile", "exception", "refactor", "endpoint", "json", "mcp",
  "firebase", "firestore", "mistral", "agent"
]);

const ROGUE_WORDS = new Set([
  "marketing", "business", "budget", "launch", "rollout", "tickets", "brand",
  "strategy", "pricing", "revenue", "sponsor", "audience", "campaign", "schedule",
  "roadmap", "pitch", "client", "sales", "distribution", "monetize", "promo", "event"
]);

const PULSE_WORDS = new Set([
  "beat", "beats", "bpm", "hook", "bars", "verse", "lyric", "lyrics", "808",
  "amapiano", "gqom", "drill", "trap", "hiphop", "rnb", "afrobeats", "mixing", "mix",
  "mastering", "melody", "chords", "bassline", "snare", "vocal", "tempo", "song",
  "track", "studio", "chorus"
]);

const ORACLE_WORDS = new Set([
  "god", "cosmos", "universe", "stars", "ancient", "soul", "philosophy", "meaning",
  "purpose", "existence", "origin", "origins", "infinite", "consciousness", "reality",
  "metaphysics", "truth", "fate", "destiny", "eternity", "quantum"
]);

export function routeFrostbiteCrew(
  prompt: string,
  opts: {
    hasImage?: boolean;
    lockedCrewId?: CrewMemberId;
    stickyCrewId?: CrewMemberId;
  } = {}
): SwitchboardDecision {
  if (opts.lockedCrewId && !opts.hasImage) {
    const crew = FROSTBITE_CREW[opts.lockedCrewId];
    return {
      crew,
      isForcedLock: true,
      isStickyCarryover: false,
      reason: `Locked to ${crew.codename}`
    };
  }
  if (opts.hasImage) {
    return {
      crew: FROSTBITE_CREW.eye,
      isForcedLock: false,
      isStickyCarryover: false,
      reason: "Visual payload -> THE EYE"
    };
  }
  const lower = prompt.toLowerCase();
  const tokens = new Set(lower.split(/[^a-z0-9#+_-]+/).filter(Boolean));
  const matches = (set: Set<string>) =>
    Array.from(set).some((kw) => (kw.includes(" ") || kw.includes("-") ? lower.includes(kw) : tokens.has(kw)));

  if (prompt.includes("```") || lower.includes("fun ") || lower.includes("def ") || matches(FORGE_WORDS)) {
    return { crew: FROSTBITE_CREW.forge, isForcedLock: false, isStickyCarryover: false, reason: "Engineering signal -> THE FORGE" };
  }
  if (matches(ROGUE_WORDS)) {
    return { crew: FROSTBITE_CREW.rogue, isForcedLock: false, isStickyCarryover: false, reason: "Strategy / Business -> THE ROGUE" };
  }
  if (matches(PULSE_WORDS)) {
    return { crew: FROSTBITE_CREW.pulse, isForcedLock: false, isStickyCarryover: false, reason: "Music / Production -> THE PULSE" };
  }
  if (matches(ORACLE_WORDS) || lower.startsWith("why is there")) {
    return { crew: FROSTBITE_CREW.oracle, isForcedLock: false, isStickyCarryover: false, reason: "Philosophical core -> THE ORACLE" };
  }
  if (opts.stickyCrewId) {
    const crew = FROSTBITE_CREW[opts.stickyCrewId];
    return { crew, isForcedLock: false, isStickyCarryover: true, reason: `Sticky carryover -> ${crew.codename}` };
  }
  return { crew: FROSTBITE_CREW.rogue, isForcedLock: false, isStickyCarryover: false, reason: "Default dispatch -> THE ROGUE" };
}

export function fallbackChainFor(primary: CrewMemberId): CrewMemberId[] {
  switch (primary) {
    case "pulse": return ["pulse", "rogue", "oracle"];
    case "rogue": return ["rogue", "oracle"];
    case "forge": return ["forge", "rogue", "oracle"];
    case "eye": return ["eye", "oracle"];
    case "oracle": return ["oracle", "rogue"];
  }
}

export function selectCouncilMembers(question: string, hasImage = false): CrewMemberSpec[] {
  const members = new Set<CrewMemberId>(["oracle", "rogue"]);
  const primary = routeFrostbiteCrew(question, { hasImage });
  if (primary.crew.id === "forge") members.add("forge");
  if (primary.crew.id === "pulse") members.add("pulse");
  if (hasImage) members.add("eye");
  return Array.from(members).map((id) => FROSTBITE_CREW[id]);
}

export interface ThemePresetMeta {
  id: ThemePresetId;
  label: string;
  tagline: string;
  isLight: boolean;
  swatchPrimary: string;
  swatchBg: string;
}

export const THEME_PRESETS: ThemePresetMeta[] = [
  { id: "void_obsidian", label: "Void Obsidian", tagline: "Dark slate & cryo cyan", isLight: false, swatchPrimary: "#00E5FF", swatchBg: "#07080B" },
  { id: "cryo_frost_glass", label: "Cryo Frost Glass", tagline: "Light frosted glass", isLight: true, swatchPrimary: "#0284C7", swatchBg: "#EEF4F9" },
  { id: "solar_amber_forge", label: "Solar Amber Forge", tagline: "Dark basalt & amber", isLight: false, swatchPrimary: "#FF9900", swatchBg: "#120F0B" },
  { id: "alabaster_jade_prism", label: "Alabaster Jade", tagline: "Light mineral jade", isLight: true, swatchPrimary: "#047857", swatchBg: "#F1F6F3" }
];
