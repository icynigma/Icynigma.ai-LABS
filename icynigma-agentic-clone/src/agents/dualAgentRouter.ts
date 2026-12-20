import {
  FROSTBITE_CREW,
  routeFrostbiteCrew,
  selectCouncilMembers
} from "../core/personas";
import type {
  AgentProviderMode,
  AgentToolCallEvent,
  ChatMessage,
  CrewMemberId,
  CrewMemberSpec,
  DualAgentRunResult,
  MistralAgentProfile
} from "../core/types";
import { maskDiagnostic, resolveRuntimeSecrets } from "../core/secrets";
import { executeCanonicalTool, type ToolExecutionContext } from "../tools/toolExecutor";
import { runMistralAgentTurn } from "./mistralAgentRuntime";
import { runFirebaseAgentTurn } from "./firebaseAgentRuntime";

export interface DualAgentRouterOptions {
  prompt: string;
  history: ChatMessage[];
  mode: AgentProviderMode;
  lockedCrewId?: CrewMemberId;
  stickyCrewId?: CrewMemberId;
  hasImage?: boolean;
  appCheckToken?: string;
  mistralAgents?: Partial<Record<string, MistralAgentProfile>>;
  overrideEnv?: Record<string, string | undefined>;
  fetchImpl?: typeof fetch;
  toolCtx: ToolExecutionContext;
  onToolEvent?: (ev: AgentToolCallEvent) => void;
}

export interface SlashResult {
  handled: boolean;
  reply?: string;
  crewLock?: CrewMemberId | null;
  newThread?: boolean;
  councilPrompt?: string;
}

function buildMemoryContext(toolCtx: ToolExecutionContext): string {
  const memories = toolCtx.getMemories();
  const pinned = memories.filter((m) => m.isPinned).slice(0, 6);
  const recent = memories.filter((m) => !m.isPinned).slice(0, 4);
  const selected = [...pinned, ...recent];
  if (selected.length === 0) return "";
  return [
    "Personal Vault Memories (respect these seamlessly):",
    ...selected.map((m) => `- [${m.category}] ${m.title}: ${m.content}`)
  ].join("\n");
}

/**
 * Handles all Icynigma.ai slash commands locally before invoking cloud agents.
 */
export async function handleSlashCommand(
  rawPrompt: string,
  toolCtx: ToolExecutionContext
): Promise<SlashResult> {
  const trimmed = rawPrompt.trim();
  if (!trimmed.startsWith("/")) return { handled: false };
  const spaceIdx = trimmed.indexOf(" ");
  const cmd = (spaceIdx === -1 ? trimmed : trimmed.slice(0, spaceIdx)).toLowerCase();
  const arg = spaceIdx === -1 ? "" : trimmed.slice(spaceIdx + 1).trim();

  switch (cmd) {
    case "/oracle":
    case "/rogue":
    case "/forge":
    case "/eye":
    case "/pulse": {
      const id = cmd.slice(1) as CrewMemberId;
      return {
        handled: !arg,
        crewLock: id,
        reply: arg ? undefined : `Locked to **${FROSTBITE_CREW[id].codename}**.`
      };
    }
    case "/auto":
      return { handled: true, crewLock: null, reply: "Returned to **Auto** Frostbite Switchboard routing." };
    case "/council":
      return arg
        ? { handled: false, councilPrompt: arg }
        : { handled: true, reply: "Usage: `/council <question>`" };
    case "/new":
      return { handled: true, newThread: true, reply: "Started a fresh dual-agent thread." };
    case "/remember": {
      if (!arg) return { handled: true, reply: "Usage: `/remember <fact to save>`" };
      const saved = await toolCtx.rememberFact({
        title: arg.slice(0, 48),
        content: arg,
        category: "Vault",
        isPinned: true
      });
      return { handled: true, reply: `Saved to Vault memory: **${saved.title}**` };
    }
    case "/memories": {
      const items = toolCtx.getMemories();
      if (items.length === 0) return { handled: true, reply: "Your Vault memory is empty. Try `/remember <fact>`." };
      return {
        handled: true,
        reply: items
          .slice(0, 15)
          .map((m) => `- ${m.isPinned ? "[PIN] " : ""}**${m.title}**: ${m.content}`)
          .join("\n")
      };
    }
    case "/forget": {
      if (!arg) return { handled: true, reply: "Usage: `/forget <title or id>`" };
      const ok = await toolCtx.forgetFact(arg);
      return { handled: true, reply: ok ? `Removed memory matching "${arg}".` : `No memory found matching "${arg}".` };
    }
    case "/save": {
      if (!arg) return { handled: true, reply: "Usage: `/save <template content>`" };
      const tpl = await toolCtx.saveTemplate({
        title: arg.slice(0, 36),
        category: "Custom",
        content: arg
      });
      return { handled: true, reply: `Saved prompt template: **${tpl.title}**` };
    }
    case "/read": {
      if (!arg) return { handled: true, reply: "Usage: `/read <https://url>`" };
      const res = await executeCanonicalTool("web_read_page", { url: arg }, toolCtx);
      return { handled: true, reply: res.ok ? res.output : `Could not read page: ${res.output}` };
    }
    case "/mcp": {
      if (!arg) return { handled: true, reply: "Usage: `/mcp <query>`" };
      const res = await executeCanonicalTool("mcp_invoke", { query: arg }, toolCtx);
      return { handled: true, reply: res.ok ? res.output : `MCP call failed: ${res.output}` };
    }
    case "/help":
      return {
        handled: true,
        reply: [
          "**Icynigma Dual-Agent Slash Commands**",
          "- `/oracle`, `/rogue`, `/forge`, `/eye`, `/pulse` — lock persona",
          "- `/auto` — return to automatic switchboard routing",
          "- `/council <question>` — multi-agent Frostbite synthesis",
          "- `/remember <fact>` • `/memories` • `/forget <id|title>`",
          "- `/save <prompt>` — save a reusable template",
          "- `/read <url>` — live web page reader",
          "- `/mcp <query>` — invoke enabled MCP/REST connector",
          "- `/new` — start a fresh conversation thread"
        ].join("\n")
      };
    default:
      return { handled: false };
  }
}

/**
 * Dual-Agent Router combining Mistral AI Agents and Firebase Agentic Agents
 * with shared canonical tools and automatic cross-provider failover.
 */
export async function runDualAgentTurn(opts: DualAgentRouterOptions): Promise<DualAgentRunResult> {
  const secrets = resolveRuntimeSecrets(opts.overrideEnv);
  const decision = routeFrostbiteCrew(opts.prompt, {
    hasImage: opts.hasImage,
    lockedCrewId: opts.lockedCrewId,
    stickyCrewId: opts.stickyCrewId
  });
  const memoryContext = buildMemoryContext(opts.toolCtx);

  const hasMistral = Boolean(secrets.mistralApiKey);
  const hasFirebase = Boolean(secrets.firebaseProjectId && secrets.firebaseApiKey);

  // Council fan-out across selected Frostbite crew members
  if (opts.prompt.trim().toLowerCase().startsWith("/council ")) {
    const question = opts.prompt.trim().slice(9).trim();
    const members = selectCouncilMembers(question, opts.hasImage);
    const allTrace: AgentToolCallEvent[] = [];
    const sections: string[] = [];

    for (const member of members) {
      const sub = await executeSingleCrew({
        crew: member,
        prompt: `${question}\n(Respond concisely from the ${member.codename} perspective.)`,
        opts,
        secrets,
        hasMistral,
        hasFirebase,
        memoryContext
      });
      allTrace.push(...sub.toolTrace);
      sections.push(`### ${member.codename} (${sub.modelLabel})\n${sub.reply}`);
    }
    return {
      reply: sections.join("\n\n"),
      engineUsed: hasMistral && opts.mode !== "FIREBASE_AGENT" ? "MISTRAL_AGENT" : hasFirebase ? "FIREBASE_AGENT" : "LOCAL_ROUTER",
      modelLabel: `Frostbite Council (${members.length} agents)`,
      crew: decision.crew,
      routeReason: "Council multi-agent synthesis",
      toolTrace: allTrace
    };
  }

  const single = await executeSingleCrew({
    crew: decision.crew,
    prompt: opts.prompt,
    opts,
    secrets,
    hasMistral,
    hasFirebase,
    memoryContext
  });
  return {
    ...single,
    crew: decision.crew,
    routeReason: decision.reason
  };
}

async function executeSingleCrew(params: {
  crew: CrewMemberSpec;
  prompt: string;
  opts: DualAgentRouterOptions;
  secrets: ReturnType<typeof resolveRuntimeSecrets>;
  hasMistral: boolean;
  hasFirebase: boolean;
  memoryContext: string;
}): Promise<Omit<DualAgentRunResult, "crew" | "routeReason">> {
  const { crew, prompt, opts, secrets, hasMistral, hasFirebase, memoryContext } = params;

  const preferMistral =
    opts.mode === "MISTRAL_AGENT" ||
    (opts.mode === "AUTO_DUAL" && (crew.id === "forge" || crew.id === "rogue" || !hasFirebase));

  const order: Array<"MISTRAL_AGENT" | "FIREBASE_AGENT"> =
    opts.mode === "MISTRAL_AGENT"
      ? ["MISTRAL_AGENT", "FIREBASE_AGENT"]
      : opts.mode === "FIREBASE_AGENT"
        ? ["FIREBASE_AGENT", "MISTRAL_AGENT"]
        : preferMistral
          ? ["MISTRAL_AGENT", "FIREBASE_AGENT"]
          : ["FIREBASE_AGENT", "MISTRAL_AGENT"];

  const failures: string[] = [];
  for (let i = 0; i < order.length; i++) {
    const engine = order[i];
    if (engine === "MISTRAL_AGENT" && !hasMistral) {
      failures.push("Mistral key placeholder/missing");
      continue;
    }
    if (engine === "FIREBASE_AGENT" && !hasFirebase) {
      failures.push("Firebase config placeholder/missing");
      continue;
    }
    try {
      if (engine === "MISTRAL_AGENT") {
        const res = await runMistralAgentTurn({
          config: {
            apiKey: secrets.mistralApiKey,
            defaultModel: secrets.mistralDefaultModel,
            existingAgents: opts.mistralAgents,
            fetchImpl: opts.fetchImpl
          },
          crew,
          prompt,
          history: opts.history,
          memoryContext,
          toolCtx: opts.toolCtx,
          onToolEvent: opts.onToolEvent
        });
        return {
          reply: res.reply,
          engineUsed: "MISTRAL_AGENT",
          modelLabel: res.modelLabel,
          toolTrace: res.toolTrace,
          failoverNote: i > 0 ? `Failed over to Mistral Agent (${maskDiagnostic(failures.join("; "))})` : undefined
        };
      } else {
        const res = await runFirebaseAgentTurn({
          config: {
            projectId: secrets.firebaseProjectId,
            apiKey: secrets.firebaseApiKey,
            appCheckToken: opts.appCheckToken,
            primaryModel: secrets.firebasePrimaryModel,
            fastModel: secrets.firebaseFastModel,
            fetchImpl: opts.fetchImpl
          },
          crew,
          prompt,
          history: opts.history,
          memoryContext,
          toolCtx: opts.toolCtx,
          onToolEvent: opts.onToolEvent
        });
        return {
          reply: res.reply,
          engineUsed: "FIREBASE_AGENT",
          modelLabel: res.modelLabel,
          toolTrace: res.toolTrace,
          failoverNote: i > 0 ? `Failed over to Firebase Agent (${maskDiagnostic(failures.join("; "))})` : undefined
        };
      }
    } catch (err) {
      const reason = err instanceof Error ? err.message : "unknown error";
      failures.push(`${engine}: ${maskDiagnostic(reason)}`);
    }
  }

  return {
    reply: [
      `No live cloud agent credential is active right now (${crew.codename} standing by).`,
      "Configure `MISTRAL_API_KEY` or Firebase AI Logic (`VITE_FIREBASE_PROJECT_ID` + `VITE_FIREBASE_API_KEY` + App Check) in your Secrets panel / `.env` file.",
      "Local slash commands (`/remember`, `/memories`, `/forget`, `/save`, `/help`) and voice controls remain fully active."
    ].join(" "),
    engineUsed: "LOCAL_ROUTER",
    modelLabel: "Offline Companion Router",
    toolTrace: [],
    failoverNote: failures.length > 0 ? failures.join(" • ") : undefined
  };
}
