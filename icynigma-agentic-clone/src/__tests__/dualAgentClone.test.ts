import { describe, expect, it, vi } from "vitest";
import { getSecretsReadiness, maskDiagnostic, sanitizeSecret } from "../core/secrets";
import { routeFrostbiteCrew, selectCouncilMembers } from "../core/personas";
import { CANONICAL_TOOLS, compileToolsForFirebaseAi, compileToolsForMistral } from "../tools/toolRegistry";
import { executeCanonicalTool, validateSafeExternalUrl, type ToolExecutionContext } from "../tools/toolExecutor";
import { bootstrapFrostbiteMistralAgents } from "../agents/mistralAgentRuntime";
import { handleSlashCommand, runDualAgentTurn } from "../agents/dualAgentRouter";
import { DEFAULT_PROFILE, type McpConnector, type MemoryFact, type PromptTemplate, type UserProfile } from "../core/types";
import { clampPitch, clampRate, mapSpeechError } from "../services/voiceService";

function createTestContext() {
  let profile: UserProfile = { ...DEFAULT_PROFILE };
  let memories: MemoryFact[] = [];
  let templates: PromptTemplate[] = [];
  const connectors: McpConnector[] = [];
  const spoken: string[] = [];

  const ctx: ToolExecutionContext = {
    userId: "test-uid",
    getProfile: () => profile,
    updateProfile: async (patch) => {
      profile = { ...profile, ...patch };
      return profile;
    },
    getMemories: () => memories,
    rememberFact: async (input) => {
      const rec: MemoryFact = {
        id: `mem_${memories.length + 1}`,
        userId: "test-uid",
        title: input.title,
        content: input.content,
        category: input.category ?? "Vault",
        isPinned: Boolean(input.isPinned),
        createdAt: 1,
        updatedAt: Date.now()
      };
      memories = [rec, ...memories];
      return rec;
    },
    forgetFact: async (idOrTitle) => {
      const q = idOrTitle.toLowerCase();
      const before = memories.length;
      memories = memories.filter((m) => m.id !== idOrTitle && m.title.toLowerCase() !== q);
      return memories.length < before;
    },
    getTemplates: () => templates,
    saveTemplate: async (input) => {
      const rec: PromptTemplate = {
        id: `tpl_${templates.length + 1}`,
        userId: "test-uid",
        title: input.title,
        category: input.category,
        content: input.content,
        isPreset: false,
        createdAt: 1,
        updatedAt: 1
      };
      templates = [rec, ...templates];
      return rec;
    },
    getConnectors: () => connectors,
    updateConnectorTools: () => {},
    speakText: (t) => spoken.push(t)
  };
  return { ctx, getProfile: () => profile, getMemories: () => memories, getTemplates: () => templates, spoken };
}

describe("Icynigma.ai Standalone Dual-Agent Clone", () => {
  it("sanitizes placeholders and masks secrets without exposing raw values", () => {
    expect(sanitizeSecret("placeholder")).toBe("");
    expect(sanitizeSecret("YOUR_MISTRAL_KEY")).toBe("");
    expect(sanitizeSecret("changeme")).toBe("");
    expect(sanitizeSecret("  live-token-123  ")).toBe("live-token-123");

    const readiness = getSecretsReadiness({
      MISTRAL_API_KEY: "placeholder",
      VITE_FIREBASE_PROJECT_ID: "demo-proj",
      VITE_FIREBASE_API_KEY: "demo-key"
    });
    expect(readiness.find((s) => s.key === "MISTRAL_API_KEY")?.status).toBe("placeholder");
    expect(readiness.find((s) => s.key === "FIREBASE_AI_LOGIC_APP_CHECK")?.status).toBe("app_check_ready");
    expect(JSON.stringify(readiness)).not.toContain("demo-key");

    expect(maskDiagnostic("Authorization: Bearer sk-abcdefghijklmnop")).toContain("[REDACTED]");
  });

  it("compiles canonical tools for both Mistral Agents and Firebase AI Logic", () => {
    const mistral = compileToolsForMistral(CANONICAL_TOOLS);
    const firebase = compileToolsForFirebaseAi(CANONICAL_TOOLS);
    expect(mistral).toHaveLength(CANONICAL_TOOLS.length);
    expect(firebase).toHaveLength(CANONICAL_TOOLS.length);
    expect(mistral[0]?.type).toBe("function");
    expect(firebase[0]?.parameters.type).toBe("OBJECT");
    expect(mistral.map((t) => t.function.name)).toContain("memory_remember");
    expect(firebase.map((t) => t.name)).toContain("voice_speak_aloud");
  });

  it("blocks unsafe URLs in web reader while allowing valid HTTPS URLs", () => {
    expect(validateSafeExternalUrl("javascript:alert(1)").ok).toBe(false);
    expect(validateSafeExternalUrl("http://169.254.169.254/latest/meta-data").ok).toBe(false);
    expect(validateSafeExternalUrl("http://localhost:3000/secret", false).ok).toBe(false);
    expect(validateSafeExternalUrl("http://localhost:3000/mcp", true).ok).toBe(true);
    expect(validateSafeExternalUrl("https://mistral.ai/docs").ok).toBe(true);
  });

  it("routes Frostbite personas and council members accurately", () => {
    expect(routeFrostbiteCrew("debug this kotlin bug").crew.id).toBe("forge");
    expect(routeFrostbiteCrew("plan an album marketing launch").crew.id).toBe("rogue");
    expect(routeFrostbiteCrew("make an amapiano beat at 113 bpm").crew.id).toBe("pulse");
    expect(routeFrostbiteCrew("what is consciousness?").crew.id).toBe("oracle");
    expect(routeFrostbiteCrew("describe this photo", { hasImage: true }).crew.id).toBe("eye");
    expect(selectCouncilMembers("debug this kotlin api").map((m) => m.id)).toContain("forge");
  });

  it("executes slash commands and canonical tools (Memory, Templates, Voice)", async () => {
    const { ctx, getMemories, getTemplates, getProfile, spoken } = createTestContext();
    const r1 = await handleSlashCommand("/remember I love dark cryo themes", ctx);
    expect(r1.handled).toBe(true);
    expect(getMemories()).toHaveLength(1);

    const r2 = await handleSlashCommand("/save Summarize [topic] in 3 bullets", ctx);
    expect(r2.handled).toBe(true);
    expect(getTemplates()).toHaveLength(1);

    const speakRes = await executeCanonicalTool("voice_speak_aloud", { text: "Hello agent" }, ctx);
    expect(speakRes.ok).toBe(true);
    expect(spoken).toEqual(["Hello agent"]);

    const voiceCfg = await executeCanonicalTool("voice_update_settings", { rate: 1.5, pitch: 1.1 }, ctx);
    expect(voiceCfg.ok).toBe(true);
    expect(getProfile().ttsSpeechRate).toBe(1.5);
    expect(getProfile().ttsPitch).toBe(1.1);
  });

  it("bootstraps all 5 Frostbite crew personas to Mistral /v1/agents", async () => {
    const calls: string[] = [];
    const mockFetch = vi.fn(async (url: string | URL | Request) => {
      calls.push(String(url));
      return new Response(
        JSON.stringify({ id: `ag_${calls.length}`, name: "Icynigma Agent", model: "mistral-small-latest" }),
        { status: 200, headers: { "Content-Type": "application/json" } }
      );
    }) as unknown as typeof fetch;

    const synced = await bootstrapFrostbiteMistralAgents({
      apiKey: "test-mistral-token",
      defaultModel: "mistral-small-latest",
      fetchImpl: mockFetch
    });
    expect(Object.keys(synced)).toHaveLength(5);
    expect(calls.every((u) => u.endsWith("/v1/agents"))).toBe(true);
  });

  it("runs Mistral tool loop and fails over cleanly to Firebase AI Logic agent", async () => {
    const { ctx, getMemories } = createTestContext();
    let fbHits = 0;

    const mockFetch = vi.fn(async (url: string | URL | Request, init?: RequestInit) => {
      const target = String(url);
      if (target.includes("api.mistral.ai")) {
        // Simulate Mistral outage -> should fail over to Firebase Agent!
        return new Response("rate limit", { status: 429 });
      }
      fbHits++;
      const body = JSON.parse(String(init?.body ?? "{}"));
      if (fbHits === 1) {
        expect(body.tools[0].functionDeclarations.length).toBe(CANONICAL_TOOLS.length);
        return new Response(
          JSON.stringify({
            candidates: [
              {
                content: {
                  role: "model",
                  parts: [
                    {
                      functionCall: {
                        name: "memory_remember",
                        args: { title: "User Role", content: "Builder", category: "Profile" }
                      }
                    }
                  ]
                }
              }
            ]
          }),
          { status: 200, headers: { "Content-Type": "application/json" } }
        );
      }
      return new Response(
        JSON.stringify({
          candidates: [
            {
              content: {
                role: "model",
                parts: [{ text: "Saved your Builder profile via Firebase Agentic loop." }]
              }
            }
          ]
        }),
        { status: 200, headers: { "Content-Type": "application/json" } }
      );
    }) as unknown as typeof fetch;

    const res = await runDualAgentTurn({
      prompt: "Remember I am a Builder",
      history: [],
      mode: "AUTO_DUAL",
      overrideEnv: {
        MISTRAL_API_KEY: "test-mistral-token",
        VITE_FIREBASE_PROJECT_ID: "test-project",
        VITE_FIREBASE_API_KEY: "test-fb-key"
      },
      fetchImpl: mockFetch,
      toolCtx: ctx
    });

    expect(res.engineUsed).toBe("FIREBASE_AGENT");
    expect(res.failoverNote).toContain("Failed over");
    expect(res.toolTrace).toHaveLength(1);
    expect(res.toolTrace[0]?.toolName).toBe("memory_remember");
    expect(getMemories()).toHaveLength(1);
    expect(res.reply).toContain("Firebase Agentic loop");
  });

  it("clamps voice synthesis bounds and maps speech errors clearly", () => {
    expect(clampRate(0.1)).toBe(0.6);
    expect(clampRate(2.9)).toBe(2.0);
    expect(clampPitch(0.2)).toBe(0.7);
    expect(clampPitch(2.0)).toBe(1.4);
    expect(mapSpeechError("not-allowed")).toContain("permission");
  });
});
