export type NavRoute =
  | "chat"
  | "live"
  | "models"
  | "memory"
  | "settings"
  | "login"
  | "terminal"
  | "workflows";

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

export const COMPANION_MIND_MODES: CrewMemberSpec[] = [
  { id: "oracle", codename: "Strategist", model: "qwen2.5:latest", role: "Deep Planning & Analysis", slash: "/oracle" },
  { id: "rogue", codename: "Everyday", model: "llama3.2:latest", role: "Warm Daily Companion", slash: "/rogue" },
  { id: "forge", codename: "Builder", model: "qwen2.5-coder:latest", role: "Code & Terminal", slash: "/forge" },
  { id: "eye", codename: "Vision", model: "llama3.2-vision:latest", role: "Camera & Visuals", slash: "/eye" },
  { id: "pulse", codename: "Voice", model: "llama3.2:latest", role: "Fast Spoken Conversation", slash: "/pulse" }
];

export interface CustomCrewPersona {
  id: string;
  codename: string;
  role: string;
  systemPrompt: string;
  model: string;
  colorHex: string;
  createdAt: number;
}

export const PERSONA_COLOR_TAGS: { label: string; hex: string }[] = [
  { label: "Cyan", hex: "#00F0FF" },
  { label: "Emerald", hex: "#10B981" },
  { label: "Amber", hex: "#F59E0B" },
  { label: "Crimson", hex: "#FF2A6D" },
  { label: "Violet", hex: "#8B5CF6" },
  { label: "Sky", hex: "#38BDF8" },
  { label: "Coral", hex: "#FB7185" },
  { label: "Gold", hex: "#D4AF37" }
];

export interface FreeOpenModelSpec {
  id: string;
  title: string;
  provider: "pollinations" | "openrouter" | "ollama";
  badge: string;
  requiresKey: boolean;
}

export const FREE_OPEN_MODELS: FreeOpenModelSpec[] = [
  {
    id: "hf.co/mradermacher/DeepSeek-V4-Pro-Qwen3.5-4B-UNCENSORED-heretic-GGUF:Q6_K",
    title: "DeepSeek-V4-Pro Qwen3.5 4B Heretic (Q6_K GGUF)",
    provider: "ollama",
    badge: "Default • Free HF Uncensored • Local GGUF",
    requiresKey: false
  },
  {
    id: "pollinations/mistral",
    title: "Mistral (Zero-Key Free)",
    provider: "pollinations",
    badge: "Zero-Key • Open Weights • Unfiltered",
    requiresKey: false
  },
  {
    id: "pollinations/openai",
    title: "iEnigma Auto (Zero-Key Free)",
    provider: "pollinations",
    badge: "Zero-Key • Always-On",
    requiresKey: false
  },
  {
    id: "cognitivecomputations/dolphin-mistral-24b-venice-edition:free",
    title: "Dolphin Mistral 24B Venice",
    provider: "openrouter",
    badge: "Free • Uncensored • 32K Ctx",
    requiresKey: true
  },
  {
    id: "nousresearch/hermes-3-llama-3.1-405b:free",
    title: "Hermes 3 Llama 3.1 405B",
    provider: "openrouter",
    badge: "Free • Unrestricted • Open Weights",
    requiresKey: true
  },
  {
    id: "deepseek/deepseek-r1:free",
    title: "DeepSeek R1",
    provider: "openrouter",
    badge: "Free • Open Reasoning",
    requiresKey: true
  },
  {
    id: "meta-llama/meta-llama-3-8b-instruct:free",
    title: "Llama 3 8B Instruct",
    provider: "openrouter",
    badge: "Free • Open Weights",
    requiresKey: true
  },
  {
    id: "dolphin-mistral:latest",
    title: "Dolphin Mistral (Ollama)",
    provider: "ollama",
    badge: "Local • Uncensored",
    requiresKey: false
  },
  {
    id: "dolphin-llama3:latest",
    title: "Dolphin Llama 3 (Ollama)",
    provider: "ollama",
    badge: "Local • Uncensored",
    requiresKey: false
  },
  {
    id: "nous-hermes2:latest",
    title: "Nous Hermes 2 (Ollama)",
    provider: "ollama",
    badge: "Local • Unfiltered",
    requiresKey: false
  }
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
  accountHandle?: string;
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
  accountHandle?: string;
  category: string;
  title: string;
  content: string;
  isPinned: boolean;
  updatedAt: number;
}

export interface AiSessionMemory {
  id: number;
  accountHandle?: string;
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

export interface McpConnector {
  id: number;
  name: string;
  endpointUrl: string;
  connectorType: "MCP_HTTP" | "REST_WEBHOOK";
  isEnabled: boolean;
  lastStatus: string;
}

export type UniversalProviderId =
  | "auto"
  | "google_ai_studio"
  | "openai"
  | "claude"
  | "claude_code"
  | "opencode"
  | "mistral"
  | "deepseek"
  | "huggingface"
  | "openrouter"
  | "groq"
  | "custom";

export interface UniversalProviderMeta {
  id: Exclude<UniversalProviderId, "auto">;
  label: string;
  defaultModel: string;
  docsHint: string;
}

export const UNIVERSAL_API_PROVIDERS: UniversalProviderMeta[] = [
  { id: "google_ai_studio", label: "Google AI Studio / Gemini", defaultModel: "gemini-2.5-flash", docsHint: "aistudio.google.com API key" },
  { id: "openai", label: "ChatGPT / OpenAI", defaultModel: "gpt-4o-mini", docsHint: "platform.openai.com API key" },
  { id: "claude", label: "Claude (Anthropic)", defaultModel: "claude-3-7-sonnet-latest", docsHint: "console.anthropic.com API key" },
  { id: "claude_code", label: "Claude Code API", defaultModel: "claude-3-7-sonnet-latest", docsHint: "Anthropic coding & workspace mode" },
  { id: "opencode", label: "Open Code API", defaultModel: "opencode/claude-3-7-sonnet", docsHint: "OpenCode compatible key / base" },
  { id: "mistral", label: "Mistral API", defaultModel: "mistral-small-latest", docsHint: "console.mistral.ai API key" },
  { id: "deepseek", label: "DeepSeek API", defaultModel: "deepseek-chat", docsHint: "platform.deepseek.com API key" },
  { id: "huggingface", label: "Hugging Face API", defaultModel: "meta-llama/Llama-3.3-70B-Instruct", docsHint: "hf.co inference token" },
  { id: "openrouter", label: "OpenRouter API", defaultModel: "deepseek/deepseek-r1:free", docsHint: "openrouter.ai key (workers & :free models)" },
  { id: "groq", label: "Groq Cloud", defaultModel: "llama-3.3-70b-versatile", docsHint: "console.groq.com key" },
  { id: "custom", label: "Custom / llama-server / Endpoint", defaultModel: "DeepSeek-V4-Pro-Qwen3.5-4B-UNCENSORED-heretic.Q6_K.gguf", docsHint: "Any OpenAI-compatible URL (llama-server, Cloudflare Worker, vLLM)" }
];

export interface RecommendedConnectorSpec {
  name: string;
  category: "MCP" | "API" | "Skill" | "Tool";
  endpointUrl: string;
  description: string;
}

export const RECOMMENDED_CONNECTORS: RecommendedConnectorSpec[] = [
  {
    name: "Local Ollama Server",
    category: "API",
    endpointUrl: "http://127.0.0.1:11434/v1",
    description: "Run private models directly on your machine with full tool support."
  },
  {
    name: "llama-server (llama.cpp)",
    category: "API",
    endpointUrl: "http://127.0.0.1:8080/v1",
    description: "High-speed GGUF OpenAI-compatible server controllable from Linux Terminal."
  },
  {
    name: "Context7 Docs MCP",
    category: "MCP",
    endpointUrl: "https://mcp.context7.com/mcp",
    description: "Up-to-date library & SDK documentation lookup for coding tasks."
  },
  {
    name: "Sequential Thinking MCP",
    category: "Skill",
    endpointUrl: "http://127.0.0.1:8766/mcp",
    description: "Structured step-by-step reasoning and problem breakdown."
  },
  {
    name: "Brave Web Search MCP",
    category: "Tool",
    endpointUrl: "https://api.search.brave.com/res/v1/web/search",
    description: "Privacy-first live web search grounding for real-time answers."
  },
  {
    name: "GitHub Repository MCP",
    category: "MCP",
    endpointUrl: "https://api.githubcopilot.com/mcp/",
    description: "Inspect pull requests, issues, and repository files directly."
  }
];

export interface AppPreferences {
  themePresetId: ThemePresetId;
  activeAccountHandle: string;
  ollamaAutoConnect: boolean;
  ollamaBaseUrl: string;
  selectedModelId: string;
  fallbackOllamaModel: string;
  preferredCloudModel: string;
  geminiFallbackEnabled: boolean;
  webSearchEnabled: boolean;
  voiceAutoSpeak: boolean;
  chatAutoSpeak: boolean;
  ttsSpeechRate: number;
  ttsPitch: number;
  ttsVolume: number;
  ttsVoiceURI: string;
  soundEffectsEnabled: boolean;
  sfxMasterVolume: number;
  sfxSendMessageEnabled: boolean;
  sfxToolEventsEnabled: boolean;
  sfxRouteSwitchEnabled: boolean;
  liveSubtitlesEnabled: boolean;
  torRoutingEnabled: boolean;
  torSocksPort: number;
  companionShellUrl: string;
  openRouterApiKey: string;
  groqApiKey: string;
  activeUniversalProvider: UniversalProviderId;
  googleAiStudioApiKey: string;
  openAiApiKey: string;
  claudeApiKey: string;
  openCodeApiKey: string;
  mistralApiKey: string;
  deepSeekApiKey: string;
  huggingFaceApiKey: string;
  customApiBaseUrl: string;
  customApiKey: string;
  customApiModel: string;
  forceOfflineMode: boolean;
  customCrewPersonas: CustomCrewPersona[];
  activeCustomPersonaId: string;
}

export const DEFAULT_PREFERENCES: AppPreferences = {
  themePresetId: "void_obsidian",
  activeAccountHandle: "guest",
  ollamaAutoConnect: true,
  ollamaBaseUrl: "http://127.0.0.1:11434",
  selectedModelId: "hf.co/mradermacher/DeepSeek-V4-Pro-Qwen3.5-4B-UNCENSORED-heretic-GGUF:Q6_K",
  fallbackOllamaModel: "llama3.2:latest",
  preferredCloudModel: "pollinations/openai",
  geminiFallbackEnabled: true,
  webSearchEnabled: true,
  voiceAutoSpeak: true,
  chatAutoSpeak: false,
  ttsSpeechRate: 1.0,
  ttsPitch: 1.0,
  ttsVolume: 1.0,
  ttsVoiceURI: "",
  soundEffectsEnabled: true,
  sfxMasterVolume: 0.75,
  sfxSendMessageEnabled: true,
  sfxToolEventsEnabled: true,
  sfxRouteSwitchEnabled: true,
  liveSubtitlesEnabled: false,
  torRoutingEnabled: false,
  torSocksPort: 9050,
  companionShellUrl: "http://127.0.0.1:7681/exec",
  openRouterApiKey: "",
  groqApiKey: "",
  activeUniversalProvider: "auto",
  googleAiStudioApiKey: "",
  openAiApiKey: "",
  claudeApiKey: "",
  openCodeApiKey: "",
  mistralApiKey: "",
  deepSeekApiKey: "",
  huggingFaceApiKey: "",
  customApiBaseUrl: "",
  customApiKey: "",
  customApiModel: "",
  forceOfflineMode: false,
  customCrewPersonas: [],
  activeCustomPersonaId: ""
};

export interface CyberAvatar {
  id: number;
  name: string;
  archetype: string;
  primary: string;
  accent: string;
  hairHex: string;
  irisHex: string;
}

export const CYBER_AVATARS: CyberAvatar[] = [
  { id: 1, name: "Miai Lumin", archetype: "Warm Companion", primary: "#00F0FF", accent: "#7000FF", hairHex: "#1E293B", irisHex: "#00D8F6" },
  { id: 2, name: "Sora Prism", archetype: "Calm Focus", primary: "#00E699", accent: "#00F0FF", hairHex: "#0F172A", irisHex: "#10B981" },
  { id: 3, name: "Rei Velvet", archetype: "Evening Listener", primary: "#A855F7", accent: "#EC4899", hairHex: "#2E1065", irisHex: "#C084FC" },
  { id: 4, name: "Hana Amber", archetype: "Bright Energy", primary: "#FFB800", accent: "#FF2A6D", hairHex: "#451A03", irisHex: "#F59E0B" },
  { id: 5, name: "Kira Nova", archetype: "Creative Spark", primary: "#FF2A6D", accent: "#FFB800", hairHex: "#3B0764", irisHex: "#FB7185" },
  { id: 6, name: "Yuki Frost", archetype: "Clear & Serene", primary: "#38BDF8", accent: "#F472B6", hairHex: "#E2E8F0", irisHex: "#0EA5E9" },
  { id: 7, name: "Nyx Horizon", archetype: "Deep Strategist", primary: "#7000FF", accent: "#00F0FF", hairHex: "#111827", irisHex: "#818CF8" },
  { id: 8, name: "Aoi Jade", archetype: "Mindful Guide", primary: "#10B981", accent: "#7000FF", hairHex: "#064E3B", irisHex: "#34D399" }
];
