import { createMemoryFactRecord, createPromptTemplateRecord } from "../src/services/workspaceStore";
import { handleSlashCommand, runDualAgentTurn } from "../src/agents/dualAgentRouter";
import { DEFAULT_PROFILE, type ChatMessage, type MemoryFact, type PromptTemplate, type UserProfile } from "../src/core/types";
import type { ToolExecutionContext } from "../src/tools/toolExecutor";

/**
 * Standalone Node/TS CLI entry point for running the Icynigma Dual-Agent Bot
 * headlessly against Mistral AI Agents (`MISTRAL_API_KEY`) and Firebase AI Logic
 * (`VITE_FIREBASE_PROJECT_ID` + `VITE_FIREBASE_API_KEY` + App Check).
 *
 * Example:
 *   MISTRAL_API_KEY=... node --experimental-strip-types cli/agentBot.ts "Summarize our plan"
 */
export async function runCliTurn(prompt: string): Promise<void> {
  let profile: UserProfile = { ...DEFAULT_PROFILE, userId: "cli-user" };
  let memories: MemoryFact[] = [];
  let templates: PromptTemplate[] = [];
  const history: ChatMessage[] = [];

  const toolCtx: ToolExecutionContext = {
    userId: profile.userId,
    getProfile: () => profile,
    updateProfile: async (patch) => {
      profile = { ...profile, ...patch, updatedAt: Date.now() };
      return profile;
    },
    getMemories: () => memories,
    rememberFact: async (input) => {
      const rec = createMemoryFactRecord(profile.userId, input);
      memories = [rec, ...memories];
      return rec;
    },
    forgetFact: async (idOrTitle) => {
      const q = idOrTitle.toLowerCase();
      const before = memories.length;
      memories = memories.filter((m) => m.id !== idOrTitle && !m.title.toLowerCase().includes(q));
      return memories.length < before;
    },
    getTemplates: () => templates,
    saveTemplate: async (input) => {
      const rec = createPromptTemplateRecord(profile.userId, input);
      templates = [rec, ...templates];
      return rec;
    },
    getConnectors: () => [],
    updateConnectorTools: () => {},
    speakText: (text) => {
      console.log(`[VOICE]: ${text}`);
    }
  };

  const slash = await handleSlashCommand(prompt, toolCtx);
  if (slash.handled && slash.reply) {
    console.log(slash.reply);
    return;
  }

  const result = await runDualAgentTurn({
    prompt,
    history,
    mode: "AUTO_DUAL",
    toolCtx,
    onToolEvent: (ev) => {
      if (ev.status !== "running") {
        console.log(`[TOOL #${ev.step}] ${ev.engine} -> ${ev.toolName} (${ev.status}, ${ev.latencyMs}ms)`);
      }
    }
  });

  console.log(`\n[${result.crew.codename} • ${result.modelLabel}]`);
  console.log(result.reply);
}

const procArgs = (globalThis as unknown as { process?: { argv?: string[] } }).process?.argv?.slice(2) ?? [];
if (procArgs.length > 0) {
  void runCliTurn(procArgs.join(" "));
}
