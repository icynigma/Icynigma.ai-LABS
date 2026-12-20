import { CREW_LIST } from "../core/personas";
import type {
  AgentToolCallEvent,
  ChatMessage,
  CrewMemberId,
  CrewMemberSpec,
  MistralAgentProfile
} from "../core/types";
import { maskDiagnostic } from "../core/secrets";
import { CANONICAL_TOOLS, compileToolsForMistral } from "../tools/toolRegistry";
import { executeCanonicalTool, type ToolExecutionContext } from "../tools/toolExecutor";

const MISTRAL_API_BASE = "https://api.mistral.ai/v1";
const MAX_TOOL_HOPS = 6;

export interface MistralRuntimeConfig {
  apiKey: string;
  defaultModel: string;
  existingAgents?: Partial<Record<string, MistralAgentProfile>>;
  fetchImpl?: typeof fetch;
}

export interface MistralAgentRunOutput {
  reply: string;
  modelLabel: string;
  toolTrace: AgentToolCallEvent[];
  conversationId?: string;
}

/**
 * Registers all 5 Frostbite crew personas as real Mistral AI Agents via `POST /v1/agents`
 * equipped with the canonical JSON-Schema function tools.
 */
export async function bootstrapFrostbiteMistralAgents(
  config: MistralRuntimeConfig
): Promise<Record<CrewMemberId, MistralAgentProfile>> {
  if (!config.apiKey) {
    throw new Error("MISTRAL_API_KEY is missing or still set to a placeholder.");
  }
  const fetchImpl = config.fetchImpl ?? globalThis.fetch.bind(globalThis);
  const tools = compileToolsForMistral(CANONICAL_TOOLS);
  const synced = {} as Record<CrewMemberId, MistralAgentProfile>;

  for (const crew of CREW_LIST) {
    const payload = {
      model: config.defaultModel,
      name: `Icynigma ${crew.codename}`,
      description: crew.roleSummary,
      instructions: crew.systemPersona,
      tools,
      completion_args: { temperature: crew.temperature }
    };
    const resp = await fetchImpl(`${MISTRAL_API_BASE}/agents`, {
      method: "POST",
      headers: {
        Authorization: `Bearer ${config.apiKey}`,
        "Content-Type": "application/json"
      },
      body: JSON.stringify(payload)
    });
    if (!resp.ok) {
      throw new Error(`Mistral /v1/agents failed for ${crew.codename}: HTTP ${resp.status}`);
    }
    const data = (await resp.json()) as { id?: string; name?: string; model?: string };
    synced[crew.id] = {
      crewId: crew.id,
      agentId: data.id ?? "",
      name: data.name ?? payload.name,
      model: data.model ?? config.defaultModel,
      toolCount: tools.length,
      syncedAt: Date.now(),
      status: data.id ? "synced" : "error"
    };
  }
  return synced;
}

interface OpenAiStyleToolCall {
  id: string;
  function?: { name?: string; arguments?: string };
}

/**
 * Runs a bounded multi-step tool-calling loop against Mistral AI:
 * - Prefers `POST /v1/conversations` when a synced Mistral Agent ID exists for the active crew.
 * - Falls back seamlessly to `POST /v1/chat/completions` with the exact same compiled tool schemas.
 */
export async function runMistralAgentTurn(params: {
  config: MistralRuntimeConfig;
  crew: CrewMemberSpec;
  prompt: string;
  history: ChatMessage[];
  memoryContext: string;
  toolCtx: ToolExecutionContext;
  onToolEvent?: (ev: AgentToolCallEvent) => void;
}): Promise<MistralAgentRunOutput> {
  const { config, crew, prompt, history, memoryContext, toolCtx, onToolEvent } = params;
  if (!config.apiKey) {
    throw new Error("MISTRAL_API_KEY not configured.");
  }
  const fetchImpl = config.fetchImpl ?? globalThis.fetch.bind(globalThis);
  const tools = compileToolsForMistral(CANONICAL_TOOLS);
  const toolTrace: AgentToolCallEvent[] = [];
  const syncedAgent = config.existingAgents?.[crew.id];

  // Path A: Native Mistral Conversations API when agent is synced
  if (syncedAgent?.agentId) {
    const convRes = await tryMistralConversationApi({
      fetchImpl,
      apiKey: config.apiKey,
      agentId: syncedAgent.agentId,
      prompt: memoryContext ? `${memoryContext}\n\nUser: ${prompt}` : prompt,
      toolCtx,
      toolTrace,
      onToolEvent
    });
    if (convRes) {
      return {
        reply: convRes.reply,
        modelLabel: `Mistral Agent (${syncedAgent.model})`,
        toolTrace,
        conversationId: convRes.conversationId
      };
    }
  }

  // Path B: Tool-calling loop via Mistral /v1/chat/completions
  const messages: Array<Record<string, unknown>> = [
    {
      role: "system",
      content: [crew.systemPersona, memoryContext].filter(Boolean).join("\n\n")
    },
    ...history.slice(-10).map((m) => ({
      role: m.role === "assistant" ? "assistant" : "user",
      content: m.content
    })),
    { role: "user", content: prompt }
  ];

  for (let hop = 1; hop <= MAX_TOOL_HOPS; hop++) {
    const resp = await fetchImpl(`${MISTRAL_API_BASE}/chat/completions`, {
      method: "POST",
      headers: {
        Authorization: `Bearer ${config.apiKey}`,
        "Content-Type": "application/json"
      },
      body: JSON.stringify({
        model: config.defaultModel,
        messages,
        tools,
        tool_choice: "auto",
        temperature: crew.temperature
      })
    });
    if (!resp.ok) {
      throw new Error(`Mistral chat/completions HTTP ${resp.status}`);
    }
    const data = (await resp.json()) as {
      choices?: Array<{
        message?: { content?: string | null; tool_calls?: OpenAiStyleToolCall[] };
      }>;
    };
    const msg = data.choices?.[0]?.message;
    const calls = msg?.tool_calls ?? [];

    if (calls.length === 0) {
      const reply = (msg?.content ?? "").trim();
      if (!reply) throw new Error("Mistral returned an empty response.");
      return {
        reply,
        modelLabel: `Mistral Agent (${config.defaultModel})`,
        toolTrace
      };
    }

    messages.push({
      role: "assistant",
      content: msg?.content ?? "",
      tool_calls: calls
    });

    for (const call of calls) {
      const name = call.function?.name ?? "unknown";
      const rawArgs = call.function?.arguments ?? "{}";
      const start = Date.now();
      const running: AgentToolCallEvent = {
        id: call.id || `m_tc_${hop}_${name}`,
        step: hop,
        engine: "MISTRAL_AGENT",
        toolName: name,
        argsSummary: maskDiagnostic(rawArgs).slice(0, 140),
        status: "running",
        latencyMs: 0,
        outputPreview: ""
      };
      onToolEvent?.(running);

      const exec = await executeCanonicalTool(name, rawArgs, toolCtx);
      const done: AgentToolCallEvent = {
        ...running,
        status: exec.ok ? "ok" : "error",
        latencyMs: Math.max(1, Date.now() - start),
        outputPreview: exec.output.slice(0, 220)
      };
      toolTrace.push(done);
      onToolEvent?.(done);

      messages.push({
        role: "tool",
        tool_call_id: call.id,
        name,
        content: exec.output
      });
    }
  }

  return {
    reply: "I hit the maximum autonomous tool-call steps for this turn. Please refine your request or split it into smaller steps.",
    modelLabel: `Mistral Agent (${config.defaultModel})`,
    toolTrace
  };
}

async function tryMistralConversationApi(params: {
  fetchImpl: typeof fetch;
  apiKey: string;
  agentId: string;
  prompt: string;
  toolCtx: ToolExecutionContext;
  toolTrace: AgentToolCallEvent[];
  onToolEvent?: (ev: AgentToolCallEvent) => void;
}): Promise<{ reply: string; conversationId?: string } | null> {
  try {
    const resp = await params.fetchImpl(`${MISTRAL_API_BASE}/conversations`, {
      method: "POST",
      headers: {
        Authorization: `Bearer ${params.apiKey}`,
        "Content-Type": "application/json"
      },
      body: JSON.stringify({
        agent_id: params.agentId,
        inputs: params.prompt,
        stream: false,
        store: true
      })
    });
    if (!resp.ok) return null;
    const data = (await resp.json()) as {
      conversation_id?: string;
      outputs?: Array<{
        type?: string;
        content?: string | Array<{ text?: string }>;
        name?: string;
        arguments?: string;
        tool_call_id?: string;
      }>;
    };
    const outputs = data.outputs ?? [];
    const fnCalls = outputs.filter((o) => o.type === "function.call" && o.name);
    if (fnCalls.length === 0) {
      const textPart = outputs.find((o) => o.content);
      const reply =
        typeof textPart?.content === "string"
          ? textPart.content
          : Array.isArray(textPart?.content)
            ? textPart.content.map((c) => c.text ?? "").join("")
            : "";
      return reply.trim() ? { reply: reply.trim(), conversationId: data.conversation_id } : null;
    }

    // Execute requested function calls and return results to the conversation
    let currentConvId = data.conversation_id;
    let pendingCalls = fnCalls;
    for (let hop = 1; hop <= MAX_TOOL_HOPS && currentConvId && pendingCalls.length > 0; hop++) {
      const results: Array<{ type: string; tool_call_id: string; result: string }> = [];
      for (const call of pendingCalls) {
        const start = Date.now();
        const ev: AgentToolCallEvent = {
          id: call.tool_call_id ?? `mc_${hop}_${call.name}`,
          step: hop,
          engine: "MISTRAL_AGENT",
          toolName: call.name ?? "tool",
          argsSummary: maskDiagnostic(call.arguments ?? "{}").slice(0, 140),
          status: "running",
          latencyMs: 0,
          outputPreview: ""
        };
        params.onToolEvent?.(ev);
        const exec = await executeCanonicalTool(call.name ?? "", call.arguments ?? "{}", params.toolCtx);
        const done: AgentToolCallEvent = {
          ...ev,
          status: exec.ok ? "ok" : "error",
          latencyMs: Math.max(1, Date.now() - start),
          outputPreview: exec.output.slice(0, 220)
        };
        params.toolTrace.push(done);
        params.onToolEvent?.(done);
        results.push({
          type: "function.result",
          tool_call_id: ev.id,
          result: exec.output
        });
      }

      const nextResp = await params.fetchImpl(`${MISTRAL_API_BASE}/conversations/${currentConvId}`, {
        method: "POST",
        headers: {
          Authorization: `Bearer ${params.apiKey}`,
          "Content-Type": "application/json"
        },
        body: JSON.stringify({ inputs: results, stream: false })
      });
      if (!nextResp.ok) return null;
      const nextData = (await nextResp.json()) as typeof data;
      currentConvId = nextData.conversation_id ?? currentConvId;
      const nextOutputs = nextData.outputs ?? [];
      pendingCalls = nextOutputs.filter((o) => o.type === "function.call" && o.name);
      if (pendingCalls.length === 0) {
        const textPart = nextOutputs.find((o) => o.content);
        const reply =
          typeof textPart?.content === "string"
            ? textPart.content
            : Array.isArray(textPart?.content)
              ? textPart.content.map((c) => c.text ?? "").join("")
              : "";
        return reply.trim() ? { reply: reply.trim(), conversationId: currentConvId } : null;
      }
    }
    return null;
  } catch {
    return null;
  }
}
