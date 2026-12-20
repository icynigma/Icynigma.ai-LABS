export type CrewMemberId = "oracle" | "rogue" | "forge" | "eye" | "pulse";

export type AgentProviderMode = "AUTO_DUAL" | "MISTRAL_AGENT" | "FIREBASE_AGENT";

export type ThemePresetId =
  | "void_obsidian"
  | "cryo_frost_glass"
  | "solar_amber_forge"
  | "alabaster_jade_prism";

export type TemplateCategory = "Coding" | "Writing" | "Strategy" | "Creative" | "Custom";

export type LivePhase = "IDLE" | "LISTENING" | "THINKING" | "SPEAKING";

export interface CrewMemberSpec {
  id: CrewMemberId;
  codename: string;
  primaryTag: string;
  roleSummary: string;
  temperature: number;
  maxContext: number;
  systemPersona: string;
}

export interface UserProfile {
  userId: string;
  displayName: string;
  email?: string;
  avatarId: number;
  selectedModelId: string;
  themePresetId: ThemePresetId;
  hackerThemeEnabled: boolean;
  webSearchEnabled: boolean;
  voiceAutoSpeak: boolean;
  geminiFallbackEnabled: boolean;
  agentProviderMode: AgentProviderMode;
  ttsSpeechRate: number;
  ttsPitch: number;
  ttsVoiceName: string;
  updatedAt: number;
}

export interface PromptTemplate {
  id: string;
  userId: string;
  title: string;
  category: TemplateCategory;
  content: string;
  isPreset: boolean;
  createdAt: number;
  updatedAt: number;
}

export interface MemoryFact {
  id: string;
  userId: string;
  category: string;
  title: string;
  content: string;
  isPinned: boolean;
  createdAt: number;
  updatedAt: number;
}

export interface ChatThread {
  id: string;
  userId: string;
  title: string;
  messageCount: number;
  lastMessagePreview: string;
  createdAt: number;
  updatedAt: number;
}

export interface AgentToolCallEvent {
  id: string;
  step: number;
  engine: "MISTRAL_AGENT" | "FIREBASE_AGENT" | "LOCAL_ROUTER";
  toolName: string;
  argsSummary: string;
  status: "running" | "ok" | "error";
  latencyMs: number;
  outputPreview: string;
}

export interface ChatMessage {
  id: string;
  threadId: string;
  userId: string;
  role: "user" | "assistant" | "system";
  content: string;
  providerTag: string;
  crewId?: CrewMemberId;
  toolTrace?: AgentToolCallEvent[];
  createdAt: number;
  updatedAt: number;
}

export interface McpConnector {
  id: string;
  name: string;
  endpointUrl: string;
  connectorType: "MCP_HTTP" | "REST_WEBHOOK";
  isEnabled: boolean;
  discoveredTools: string[];
}

export interface MistralAgentProfile {
  crewId: CrewMemberId;
  agentId: string;
  name: string;
  model: string;
  toolCount: number;
  syncedAt: number;
  status: "synced" | "unsynced" | "error";
  note?: string;
}

export interface SecretSlotStatus {
  key: string;
  label: string;
  group: "Mistral" | "Firebase" | "Optional Provider" | "Local";
  status: "configured" | "placeholder" | "missing" | "app_check_ready";
  requiredFor: string;
}

export interface DualAgentRunResult {
  reply: string;
  engineUsed: "MISTRAL_AGENT" | "FIREBASE_AGENT" | "LOCAL_ROUTER";
  modelLabel: string;
  crew: CrewMemberSpec;
  routeReason: string;
  toolTrace: AgentToolCallEvent[];
  failoverNote?: string;
}

export interface CanonicalToolParameter {
  type: "string" | "boolean" | "integer" | "number";
  description: string;
  enum?: string[];
}

export interface CanonicalToolSpec {
  name: string;
  category: "memory" | "templates" | "web" | "mcp" | "voice";
  description: string;
  parameters: Record<string, CanonicalToolParameter>;
  required: string[];
}

export const DEFAULT_PROFILE: UserProfile = {
  userId: "local-guest",
  displayName: "Personal Profile",
  avatarId: 1,
  selectedModelId: "mistral-small-latest",
  themePresetId: "void_obsidian",
  hackerThemeEnabled: false,
  webSearchEnabled: true,
  voiceAutoSpeak: true,
  geminiFallbackEnabled: true,
  agentProviderMode: "AUTO_DUAL",
  ttsSpeechRate: 1.0,
  ttsPitch: 1.0,
  ttsVoiceName: "",
  updatedAt: Date.now()
};
