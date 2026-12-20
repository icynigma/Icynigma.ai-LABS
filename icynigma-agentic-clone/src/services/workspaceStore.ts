import {
  DEFAULT_PROFILE,
  type ChatMessage,
  type ChatThread,
  type McpConnector,
  type MemoryFact,
  type MistralAgentProfile,
  type PromptTemplate,
  type TemplateCategory,
  type UserProfile
} from "../core/types";

const STORAGE_KEY = "icynigma_dual_agent_clone_v1";

export interface WorkspaceSnapshot {
  profile: UserProfile;
  templates: PromptTemplate[];
  memories: MemoryFact[];
  threads: ChatThread[];
  messages: ChatMessage[];
  connectors: McpConnector[];
  mistralAgents: Partial<Record<string, MistralAgentProfile>>;
}

function makeId(prefix: string): string {
  return `${prefix}_${Date.now().toString(36)}_${Math.random().toString(36).slice(2, 7)}`;
}

export function createInitialSnapshot(): WorkspaceSnapshot {
  const now = Date.now();
  const threadId = makeId("thr");
  return {
    profile: { ...DEFAULT_PROFILE, updatedAt: now },
    templates: [
      {
        id: makeId("tpl"),
        userId: DEFAULT_PROFILE.userId,
        title: "Code Review",
        category: "Coding",
        content: "Review [code or feature] for bugs, security risks, and cleaner structure.",
        isPreset: true,
        createdAt: now,
        updatedAt: now
      },
      {
        id: makeId("tpl"),
        userId: DEFAULT_PROFILE.userId,
        title: "Launch Plan",
        category: "Strategy",
        content: "Draft a concise launch checklist for [project] covering audience, milestones, and risks.",
        isPreset: true,
        createdAt: now,
        updatedAt: now
      }
    ],
    memories: [],
    threads: [
      {
        id: threadId,
        userId: DEFAULT_PROFILE.userId,
        title: "Dual-Agent Session",
        messageCount: 0,
        lastMessagePreview: "",
        createdAt: now,
        updatedAt: now
      }
    ],
    messages: [],
    connectors: [],
    mistralAgents: {}
  };
}

/**
 * Persists strictly non-secret workspace state (profile prefs, templates, memories,
 * threads, messages, connector metadata, and Mistral remote agent IDs).
 * Never persists API keys or credentials.
 */
export function loadWorkspaceSnapshot(): WorkspaceSnapshot {
  try {
    if (typeof localStorage === "undefined") return createInitialSnapshot();
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) return createInitialSnapshot();
    const parsed = JSON.parse(raw) as Partial<WorkspaceSnapshot>;
    const fallback = createInitialSnapshot();
    return {
      profile: { ...fallback.profile, ...(parsed.profile ?? {}) },
      templates: Array.isArray(parsed.templates) ? parsed.templates : fallback.templates,
      memories: Array.isArray(parsed.memories) ? parsed.memories : [],
      threads: Array.isArray(parsed.threads) && parsed.threads.length > 0 ? parsed.threads : fallback.threads,
      messages: Array.isArray(parsed.messages) ? parsed.messages : [],
      connectors: Array.isArray(parsed.connectors) ? parsed.connectors : [],
      mistralAgents: parsed.mistralAgents && typeof parsed.mistralAgents === "object" ? parsed.mistralAgents : {}
    };
  } catch {
    return createInitialSnapshot();
  }
}

export function saveWorkspaceSnapshot(snapshot: WorkspaceSnapshot): void {
  try {
    if (typeof localStorage === "undefined") return;
    localStorage.setItem(STORAGE_KEY, JSON.stringify(snapshot));
  } catch {
    // ignore storage quota errors
  }
}

export function createMemoryFactRecord(
  userId: string,
  input: { title: string; content: string; category?: string; isPinned?: boolean }
): MemoryFact {
  const now = Date.now();
  return {
    id: makeId("mem"),
    userId,
    title: input.title.trim().slice(0, 120),
    content: input.content.trim().slice(0, 4000),
    category: (input.category ?? "Vault").trim().slice(0, 40) || "Vault",
    isPinned: Boolean(input.isPinned),
    createdAt: now,
    updatedAt: now
  };
}

export function createPromptTemplateRecord(
  userId: string,
  input: { title: string; category: TemplateCategory; content: string; isPreset?: boolean }
): PromptTemplate {
  const now = Date.now();
  return {
    id: makeId("tpl"),
    userId,
    title: input.title.trim().slice(0, 64),
    category: input.category,
    content: input.content.trim().slice(0, 2500),
    isPreset: Boolean(input.isPreset),
    createdAt: now,
    updatedAt: now
  };
}

export function createThreadRecord(userId: string, title = "New Agent Thread"): ChatThread {
  const now = Date.now();
  return {
    id: makeId("thr"),
    userId,
    title: title.trim().slice(0, 120) || "New Agent Thread",
    messageCount: 0,
    lastMessagePreview: "",
    createdAt: now,
    updatedAt: now
  };
}

export function createMessageRecord(
  threadId: string,
  userId: string,
  role: ChatMessage["role"],
  content: string,
  providerTag: string,
  extra?: Pick<ChatMessage, "crewId" | "toolTrace">
): ChatMessage {
  const now = Date.now();
  return {
    id: makeId("msg"),
    threadId,
    userId,
    role,
    content,
    providerTag,
    ...extra,
    createdAt: now,
    updatedAt: now
  };
}
