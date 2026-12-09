export type NavRoute =
  | "chat"
  | "live"
  | "models"
  | "memory"
  | "settings"
  | "controlroom"
  | "codereddit";

export type ThemePresetId =
  | "void_obsidian"
  | "cryo_frost_glass"
  | "solar_amber_forge"
  | "alabaster_jade_prism";

export interface ThemePresetMeta {
  id: ThemePresetId;
  name: string;
  subtitle: string;
  isLight: boolean;
  swatchPrimary: string;
  swatchSecondary: string;
}

export const THEME_PRESETS: ThemePresetMeta[] = [
  {
    id: "void_obsidian",
    name: "Void Obsidian Slate",
    subtitle: "Dark Cyber-Minimalism (Default)",
    isLight: false,
    swatchPrimary: "#00F0FF",
    swatchSecondary: "#7000FF"
  },
  {
    id: "cryo_frost_glass",
    name: "Cryo Frost Glass",
    subtitle: "Light Liquid Glass 3D",
    isLight: true,
    swatchPrimary: "#0099EE",
    swatchSecondary: "#EE1155"
  },
  {
    id: "solar_amber_forge",
    name: "Solar Amber Forge",
    subtitle: "Dark Basalt & Ember",
    isLight: false,
    swatchPrimary: "#FF9900",
    swatchSecondary: "#E25515"
  },
  {
    id: "alabaster_jade_prism",
    name: "Alabaster Jade Prism",
    subtitle: "Light Mineral Jade 3D",
    isLight: true,
    swatchPrimary: "#008955",
    swatchSecondary: "#D4AF37"
  }
];

export type CrewId = "oracle" | "rogue" | "forge" | "eye" | "pulse";

export interface CrewMemberSpec {
  id: CrewId;
  codename: string;
  model: string;
  role: string;
  slash: string;
}

export const FROSTBITE_CREW: CrewMemberSpec[] = [
  { id: "oracle", codename: "THE ORACLE", model: "inomokgoko/icynigma.ai", role: "Lead Strategist", slash: "/oracle" },
  { id: "rogue", codename: "THE ROGUE", model: "inomokgoko/icynigma-ri", role: "Fast Execution", slash: "/rogue" },
  { id: "forge", codename: "THE FORGE", model: "inomokgoko/icynigma-ri-coder", role: "Code & Build", slash: "/forge" },
  { id: "eye", codename: "THE EYE", model: "inomokgoko/icynigma-ri-vision", role: "Vision & Cam", slash: "/eye" },
  { id: "pulse", codename: "THE PULSE", model: "inomokgoko/icynigma-ri-pulse", role: "Duplex Voice", slash: "/pulse" }
];

export interface ImeAccount {
  id: number;
  handle: string;
  displayName: string;
  avatarId: number;
  isSignedIn: boolean;
  createdAt: number;
}

export interface ChatThread {
  id: number;
  title: string;
  updatedAt: number;
}

export interface ChatMessage {
  id: number;
  threadId: number;
  role: "user" | "assistant" | "system";
  content: string;
  providerTag?: string;
  toolTrace?: string;
  imageDataUrl?: string;
  createdAt: number;
}

export interface MemoryFact {
  id: number;
  category: string;
  title: string;
  content: string;
  isPinned: boolean;
  updatedAt: number;
}

export interface AiSessionMemory {
  id: number;
  threadId: number;
  sessionTitle: string;
  memoryKey: string;
  summary: string;
  contextTags: string;
  importanceScore: number;
  isPinned: boolean;
  createdAt: number;
  updatedAt: number;
}

export interface RogueWorkspaceFile {
  name: string;
  content: string;
  updatedAt: number;
}

export interface McpConnector {
  id: number;
  name: string;
  endpointUrl: string;
  connectorType: "MCP_HTTP" | "REST_WEBHOOK";
  isEnabled: boolean;
  lastStatus: string;
}

export interface AppPreferences {
  themePresetId: ThemePresetId;
  ollamaAutoConnect: boolean;
  ollamaBaseUrl: string;
  selectedModelId: string;
  fallbackOllamaModel: string;
  preferredCloudModel: string;
  geminiFallbackEnabled: boolean;
  webSearchEnabled: boolean;
  voiceAutoSpeak: boolean;
  chatAutoSpeak: boolean;
  openRouterApiKey: string;
  groqApiKey: string;
  forceOfflineMode: boolean;
}

export const DEFAULT_PREFERENCES: AppPreferences = {
  themePresetId: "void_obsidian",
  ollamaAutoConnect: true,
  ollamaBaseUrl: "http://127.0.0.1:11434",
  selectedModelId: "inomokgoko/icynigma.ai",
  fallbackOllamaModel: "qwen2.5:latest",
  preferredCloudModel: "pollinations/openai",
  geminiFallbackEnabled: true,
  webSearchEnabled: true,
  voiceAutoSpeak: true,
  chatAutoSpeak: false,
  openRouterApiKey: "",
  groqApiKey: "",
  forceOfflineMode: false
};

// ControlRoom & Graphify Types
export interface GraphNode {
  id: number;
  label: string;
  category: string;
  propertiesJson: string;
  checkpointTag: string;
  updatedAt: number;
}

export interface GraphEdge {
  id: number;
  fromNodeId: number;
  toNodeId: number;
  relation: string;
  weight: number;
  createdAt: number;
}

export interface AutomationTask {
  id: number;
  prompt: string;
  sourceApp: string;
  routingEngine: string;
  executionMode: "SIMULATOR" | "WEB_AGENT";
  status: "RUNNING" | "SIMULATED" | "SUCCEEDED" | "FAILED";
  stepsJson: string;
  summary: string;
  createdAt: number;
  completedAt?: number;
}

export interface ScreenSnapshot {
  id: number;
  screenTitle: string;
  packageName: string;
  nodeCount: number;
  nodesJson: string;
  captureSource: string;
  capturedAt: number;
}

export interface GraphifySyncSummary {
  reason: string;
  coreToGraphUpserts: number;
  graphToCoreUpserts: number;
  edgesLinked: number;
  totalGraphNodes: number;
  totalCoreFacts: number;
  syncedAtMs: number;
}

export interface CyberAvatar {
  id: number;
  name: string;
  archetype: string;
  primary: string;
  accent: string;
}

export const CYBER_AVATARS: CyberAvatar[] = [
  { id: 1, name: "Astral Susanoo", archetype: "Storm Blade", primary: "#00F0FF", accent: "#7000FF" },
  { id: 2, name: "Xenon Sovereign", archetype: "High Orbit", primary: "#00E699", accent: "#00F0FF" },
  { id: 3, name: "Chronos Arcanist", archetype: "Time Sigil", primary: "#7000FF", accent: "#FF2A6D" },
  { id: 4, name: "Valkyrie-09", archetype: "Tactical Visor", primary: "#FFB800", accent: "#FF2A6D" },
  { id: 5, name: "Amaterasu Nova", archetype: "Solar Flare", primary: "#FF2A6D", accent: "#FFB800" },
  { id: 6, name: "Nebula Empress", archetype: "Void Crown", primary: "#00F0FF", accent: "#FF2A6D" },
  { id: 7, name: "Seraphim Susanoo", archetype: "Astral Wing", primary: "#7000FF", accent: "#00F0FF" },
  { id: 8, name: "Aether Oracle", archetype: "Cyber Halo", primary: "#00E699", accent: "#7000FF" }
];
