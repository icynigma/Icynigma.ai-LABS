import {
  FROSTBITE_CREW,
  type AppPreferences,
  type ChatMessage,
  type CrewMemberSpec
} from "../types/models";
import { IcynigmaCoreStore } from "../storage/indexedDbStores";

export interface OllamaModelTag {
  name: string;
  sizeLabel: string;
}

export interface AiRouteResult {
  reply: string;
  providerTag: string;
  toolTrace: string;
  crew: CrewMemberSpec;
}

export async function probeOllamaModels(baseUrl: string): Promise<OllamaModelTag[]> {
  const clean = (baseUrl || "http://127.0.0.1:11434").trim().replace(/\/+$/, "");
  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), 3000);
  try {
    const res = await fetch(`${clean}/api/tags`, { signal: controller.signal });
    if (!res.ok) return [];
    const data = (await res.json()) as { models?: { name: string; size?: number }[] };
    return (data.models ?? []).map((m) => ({
      name: m.name,
      sizeLabel: m.size ? `${(m.size / (1024 * 1024 * 1024)).toFixed(2)} GB` : "Local"
    }));
  } catch {
    return [];
  } finally {
    clearTimeout(timeout);
  }
}

export function selectCrewForPrompt(prompt: string, lockedCrewId?: CrewMemberSpec["id"]): CrewMemberSpec {
  if (lockedCrewId) {
    return FROSTBITE_CREW.find((c) => c.id === lockedCrewId) ?? FROSTBITE_CREW[1];
  }
  const lower = prompt.toLowerCase();
  if (lower.includes("code") || lower.includes("gradle") || lower.includes("bug") || lower.includes("react")) {
    return FROSTBITE_CREW[2]; // THE FORGE
  }
  if (lower.includes("vision") || lower.includes("camera") || lower.includes("image")) {
    return FROSTBITE_CREW[3]; // THE EYE
  }
  if (lower.includes("voice") || lower.includes("duplex") || lower.includes("quick")) {
    return FROSTBITE_CREW[4]; // THE PULSE
  }
  if (lower.includes("architecture") || lower.includes("plan") || lower.includes("analyze")) {
    return FROSTBITE_CREW[0]; // THE ORACLE
  }
  return FROSTBITE_CREW[1]; // THE ROGUE
}

export function computeStudioBpmReport(bpm: number): string {
  const safeBpm = Math.min(300, Math.max(30, bpm));
  const quarterMs = (60000 / safeBpm).toFixed(2);
  const eighthMs = (30000 / safeBpm).toFixed(2);
  const sixteenthMs = (15000 / safeBpm).toFixed(2);
  const dottedEighthMs = ((45000 / safeBpm)).toFixed(2);
  const hz = (safeBpm / 60).toFixed(2);
  return [
    `## STUDIO TIMING MATRIX — ${safeBpm.toFixed(1)} BPM (${hz} Hz)`,
    `- **1/4 Note / Delay:** ${quarterMs} ms`,
    `- **1/8 Note:** ${eighthMs} ms | **Dotted 1/8:** ${dottedEighthMs} ms`,
    `- **1/16 Transient:** ${sixteenthMs} ms`
  ].join("\n");
}

export function computeStudioKeyReport(keyArg: string): string {
  const clean = keyArg.trim() || "F minor";
  return [
    `## STUDIO HARMONIC KEY — ${clean}`,
    `- **Anchor:** ${clean} (December 2026 [R.I] Frostbite Studio)`,
    `- **Harmonic Guidance:** Keep sub-bass fundamental within 41–55 Hz and carve 250–320 Hz boxiness before limiting.`
  ].join("\n");
}

export async function routeWebChatPrompt(opts: {
  prompt: string;
  threadId: number;
  history: ChatMessage[];
  prefs: AppPreferences;
  coreStore: IcynigmaCoreStore;
  lockedCrewId?: CrewMemberSpec["id"];
  imageDataUrl?: string;
}): Promise<AiRouteResult> {
  const { prompt, threadId, history, prefs, coreStore, lockedCrewId, imageDataUrl } = opts;
  const crew = selectCrewForPrompt(prompt, lockedCrewId);
  const vaultMemories = await coreStore.getTopRelevantVaultMemories(prompt, threadId, 5);
  const systemPrompt = [
    "You are ICynigma, an attentive, adaptive personal AI companion who learns and evolves alongside the user. Speak naturally, warmly, and helpfully with empathy and clarity. Do not recite version numbers, internal system architectures, or technical pipelines.",
    vaultMemories.length > 0 ? `User Context & Personal Memories:\n${vaultMemories.join("\n")}` : ""
  ]
    .filter(Boolean)
    .join("\n\n");

  const trace: string[] = [`Crew: ${crew.codename}`, `Vault Recall: ${vaultMemories.length} mem(s)`];
  if (imageDataUrl) trace.push("Attachment: Vision frame queued");

  if (!prefs.forceOfflineMode) {
    // Tier 1: Ollama Direct Browser Fetch (when local/LAN Ollama enables CORS)
    const cleanOllama = (prefs.ollamaBaseUrl || "http://127.0.0.1:11434").trim().replace(/\/+$/, "");
    try {
      const controller = new AbortController();
      const t = setTimeout(() => controller.abort(), 4500);
      const res = await fetch(`${cleanOllama}/api/chat`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        signal: controller.signal,
        body: JSON.stringify({
          model: prefs.selectedModelId || crew.model,
          stream: false,
          messages: [
            { role: "system", content: systemPrompt },
            ...history.slice(-6).map((m) => ({ role: m.role, content: m.content })),
            { role: "user", content: prompt }
          ]
        })
      });
      clearTimeout(t);
      if (res.ok) {
        const json = (await res.json()) as { message?: { content?: string } };
        const text = json.message?.content?.trim();
        if (text) {
          trace.push(`Ollama: ${prefs.selectedModelId}`);
          return {
            reply: text,
            providerTag: `Ollama • ${prefs.selectedModelId}`,
            toolTrace: trace.join(" | "),
            crew
          };
        }
      }
    } catch {
      trace.push("Ollama unreachable (CORS/offline) -> Cloud Cascade");
    }

    // Tier 2A: OpenRouter Free Tier if user entered key
    if (prefs.openRouterApiKey.trim()) {
      try {
        const res = await fetch("https://openrouter.ai/api/v1/chat/completions", {
          method: "POST",
          headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${prefs.openRouterApiKey.trim()}`
          },
          body: JSON.stringify({
            model: "deepseek/deepseek-r1:free",
            messages: [
              { role: "system", content: systemPrompt },
              { role: "user", content: prompt }
            ]
          })
        });
        if (res.ok) {
          const json = (await res.json()) as {
            choices?: { message?: { content?: string } }[];
          };
          const text = json.choices?.[0]?.message?.content?.trim();
          if (text) {
            return {
              reply: text,
              providerTag: "Cloud • OpenRouter (:free)",
              toolTrace: [...trace, "OpenRouter Free OK"].join(" | "),
              crew
            };
          }
        }
      } catch {
        trace.push("OpenRouter fallback failed");
      }
    }

    // Tier 2B: Pollinations Zero-Key Gateway
    if (prefs.geminiFallbackEnabled) {
      try {
        const controller = new AbortController();
        const t = setTimeout(() => controller.abort(), 8000);
        const res = await fetch("https://text.pollinations.ai/openai", {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          signal: controller.signal,
          body: JSON.stringify({
            model: "openai",
            messages: [
              { role: "system", content: systemPrompt },
              { role: "user", content: prompt }
            ]
          })
        });
        clearTimeout(t);
        if (res.ok) {
          const json = (await res.json()) as {
            choices?: { message?: { content?: string } }[];
          };
          const text = json.choices?.[0]?.message?.content?.trim();
          if (text) {
            return {
              reply: text,
              providerTag: "Cloud • Pollinations Zero-Key",
              toolTrace: [...trace, "Pollinations OK"].join(" | "),
              crew
            };
          }
        }
      } catch {
        trace.push("Cloud endpoint unavailable -> Loci Offline");
      }
    }
  } else {
    trace.push("Force Offline Mode Active");
  }

  // Tier 3: Deterministic Loci Offline Fallback (always responds cleanly with Vault & Graphify context)
  const memoryPreview =
    vaultMemories.length > 0
      ? `\n\n### Synced Vault & ControlRoom Graphify Context\n${vaultMemories.map((m) => `- ${m}`).join("\n")}`
      : "";
  const reply = [
    `**[${crew.codename} • Loci Offline Fallback]**`,
    `Processed prompt locally in browser sandbox: *"${prompt}"*`,
    "",
    "- **Routing State:** Local/Cloud LLM endpoints were offline or CORS-restricted, so Icynigma responded deterministically without dropping your session.",
    "- **Tip:** Enable `OLLAMA_ORIGINS=\"*\"` on your Ollama host or enter an OpenRouter/Groq key in **Settings** for live streaming cloud inference.",
    memoryPreview
  ].join("\n");

  return {
    reply,
    providerTag: "Loci • Offline Web Agent",
    toolTrace: trace.join(" | "),
    crew
  };
}
