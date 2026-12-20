import type { AgentToolCallEvent, ChatMessage, CrewMemberSpec } from "../core/types";
import { maskDiagnostic } from "../core/secrets";
import { CANONICAL_TOOLS, compileToolsForFirebaseAi } from "../tools/toolRegistry";
import { executeCanonicalTool, type ToolExecutionContext } from "../tools/toolExecutor";

const MAX_TOOL_HOPS = 6;

export interface FirebaseAgentConfig {
  projectId: string;
  apiKey: string;
  appCheckToken?: string;
  primaryModel?: string;
  fastModel?: string;
  fetchImpl?: typeof fetch;
}

export interface FirebaseAgentRunOutput {
  reply: string;
  modelLabel: string;
  toolTrace: AgentToolCallEvent[];
}

interface GeminiPart {
  text?: string;
  functionCall?: { name: string; args?: Record<string, unknown> };
  functionResponse?: { name: string; response: { result: string; ok: boolean } };
}

/**
 * Firebase Agentic Agent runtime using Firebase AI Logic (`gemini-4-hydrogen` with
 * `ThinkingLevel.LOW` + `gemini-3.5-flash-lite` with `ThinkingLevel.MINIMAL` fallback)
 * authenticated via Firebase App Check — zero GEMINI_API_KEY required.
 */
export async function runFirebaseAgentTurn(params: {
  config: FirebaseAgentConfig;
  crew: CrewMemberSpec;
  prompt: string;
  history: ChatMessage[];
  memoryContext: string;
  toolCtx: ToolExecutionContext;
  onToolEvent?: (ev: AgentToolCallEvent) => void;
}): Promise<FirebaseAgentRunOutput> {
  const { config, crew, prompt, history, memoryContext, toolCtx, onToolEvent } = params;
  if (!config.projectId || !config.apiKey) {
    throw new Error("Firebase AI Logic config (VITE_FIREBASE_PROJECT_ID / VITE_FIREBASE_API_KEY) is not configured.");
  }
  const fetchImpl = config.fetchImpl ?? globalThis.fetch.bind(globalThis);
  const primaryModel = config.primaryModel || "gemini-4-hydrogen";
  const fastModel = config.fastModel || "gemini-3.5-flash-lite";
  const declarations = compileToolsForFirebaseAi(CANONICAL_TOOLS);

  const modelsToTry: Array<{ model: string; thinkingLevel: "LOW" | "MINIMAL" }> = [
    { model: primaryModel, thinkingLevel: primaryModel === fastModel ? "MINIMAL" : "LOW" },
    ...(primaryModel !== fastModel ? [{ model: fastModel, thinkingLevel: "MINIMAL" as const }] : [])
  ];

  let lastError: unknown;
  for (const candidate of modelsToTry) {
    try {
      const toolTrace: AgentToolCallEvent[] = [];
      const contents: Array<{ role: string; parts: GeminiPart[] }> = [
        ...history.slice(-10).map((m) => ({
          role: m.role === "assistant" ? "model" : "user",
          parts: [{ text: m.content }]
        })),
        { role: "user", parts: [{ text: prompt }] }
      ];

      for (let hop = 1; hop <= MAX_TOOL_HOPS; hop++) {
        const endpoint = `https://firebasevertexai.googleapis.com/v1beta/projects/${encodeURIComponent(
          config.projectId
        )}/models/${encodeURIComponent(candidate.model)}:generateContent`;

        const headers: Record<string, string> = {
          "Content-Type": "application/json",
          "x-goog-api-key": config.apiKey
        };
        if (config.appCheckToken) {
          headers["X-Firebase-AppCheck"] = config.appCheckToken;
        }

        const resp = await fetchImpl(endpoint, {
          method: "POST",
          headers,
          body: JSON.stringify({
            systemInstruction: {
              parts: [{ text: [crew.systemPersona, memoryContext].filter(Boolean).join("\n\n") }]
            },
            contents,
            tools: [{ functionDeclarations: declarations }],
            generationConfig: {
              temperature: crew.temperature,
              maxOutputTokens: 4096,
              thinkingConfig: { thinkingLevel: candidate.thinkingLevel }
            }
          })
        });

        if (!resp.ok) {
          throw new Error(`Firebase AI Logic HTTP ${resp.status}`);
        }
        const data = (await resp.json()) as {
          candidates?: Array<{ content?: { role?: string; parts?: GeminiPart[] } }>;
        };
        const parts = data.candidates?.[0]?.content?.parts ?? [];
        const fnCalls = parts.filter((p) => p.functionCall?.name);

        if (fnCalls.length === 0) {
          const text = parts.map((p) => p.text ?? "").join("").trim();
          if (!text) throw new Error("Firebase AI Logic returned empty content.");
          return {
            reply: text,
            modelLabel: `Firebase AI (${candidate.model})`,
            toolTrace
          };
        }

        contents.push({ role: "model", parts });
        const responseParts: GeminiPart[] = [];

        for (const p of fnCalls) {
          const fn = p.functionCall!;
          const start = Date.now();
          const argsJson = JSON.stringify(fn.args ?? {});
          const running: AgentToolCallEvent = {
            id: `fb_tc_${hop}_${fn.name}`,
            step: hop,
            engine: "FIREBASE_AGENT",
            toolName: fn.name,
            argsSummary: maskDiagnostic(argsJson).slice(0, 140),
            status: "running",
            latencyMs: 0,
            outputPreview: ""
          };
          onToolEvent?.(running);

          const exec = await executeCanonicalTool(fn.name, fn.args ?? {}, toolCtx);
          const done: AgentToolCallEvent = {
            ...running,
            status: exec.ok ? "ok" : "error",
            latencyMs: Math.max(1, Date.now() - start),
            outputPreview: exec.output.slice(0, 220)
          };
          toolTrace.push(done);
          onToolEvent?.(done);

          responseParts.push({
            functionResponse: {
              name: fn.name,
              response: { ok: exec.ok, result: exec.output }
            }
          });
        }

        contents.push({ role: "user", parts: responseParts });
      }

      return {
        reply: "Reached maximum Firebase agent tool steps for this turn.",
        modelLabel: `Firebase AI (${candidate.model})`,
        toolTrace
      };
    } catch (err) {
      lastError = err;
    }
  }

  throw lastError instanceof Error ? lastError : new Error("Firebase AI Logic unavailable.");
}
