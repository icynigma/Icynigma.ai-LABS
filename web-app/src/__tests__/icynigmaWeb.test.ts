import "fake-indexeddb/auto";
import { describe, expect, it } from "vitest";
import { IcynigmaCoreStore } from "../storage/indexedDbStores";
import {
  SILENT_UNAVAILABLE_MESSAGE,
  computeStudioBpmReport,
  extractOrganicPreferences,
  routeWebChatPrompt,
  selectCrewForPrompt
} from "../services/aiRouter";
import {
  DEFAULT_PREFERENCES,
  RECOMMENDED_CONNECTORS,
  THEME_PRESETS,
  UNIVERSAL_API_PROVIDERS
} from "../types/models";

describe("Icynigma.ai Web Edition — Companion, Universal API Hub & Clean-Slate Memory", () => {
  it("isolates personal memory per account handle and starts with a clean slate", async () => {
    const suffix = `${Date.now()}_${Math.random()}`;
    const core = new IcynigmaCoreStore(`core_test_${suffix}`);
    try {
      await core.ensureSeedData("guest");
      expect(await core.getAllFacts("guest")).toHaveLength(0);
      expect(await core.getAllFacts("alex")).toHaveLength(0);

      await core.upsertFact({
        accountHandle: "alex",
        category: "Identity",
        title: "Preferred Name",
        content: "Prefers to be called Alex",
        isPinned: true,
        updatedAt: 1000
      });

      const alexFacts = await core.getAllFacts("alex");
      const guestFacts = await core.getAllFacts("guest");
      expect(alexFacts).toHaveLength(1);
      expect(guestFacts).toHaveLength(0);

      const recalled = await core.getTopRelevantVaultMemories("hello", 1, 5, "guest");
      expect(recalled).toHaveLength(0);
    } finally {
      await core.close();
    }
  });

  it("extracts organic user preferences naturally from conversation", () => {
    const learned = extractOrganicPreferences("Please call me Jordan and keep answers short");
    expect(learned.some((f) => f.title === "Preferred Name" && f.content.includes("Jordan"))).toBe(true);
    expect(learned.some((f) => f.title === "Response Style")).toBe(true);
  });

  it("returns exact silent unavailable message without fallback lectures when offline", async () => {
    const suffix = `${Date.now()}_${Math.random()}`;
    const core = new IcynigmaCoreStore(`core_ai_${suffix}`);
    try {
      await core.ensureSeedData("guest");
      expect(selectCrewForPrompt("fix react gradle bug").codename).toBe("Builder");
      expect(computeStudioBpmReport(120)).toContain("500.00 ms");

      const res = await routeWebChatPrompt({
        prompt: "Hello there",
        threadId: 1,
        history: [],
        prefs: { ...DEFAULT_PREFERENCES, forceOfflineMode: true },
        coreStore: core
      });
      expect(res.reply).toBe(SILENT_UNAVAILABLE_MESSAGE);
    } finally {
      await core.close();
    }
  });

  it("exposes Spoken Voice Priority default, Universal API providers, recommendations, and 4 themes", () => {
    expect(DEFAULT_PREFERENCES.liveSubtitlesEnabled).toBe(false);
    expect(THEME_PRESETS).toHaveLength(4);
    expect(RECOMMENDED_CONNECTORS.length).toBeGreaterThanOrEqual(4);
    const providerIds = UNIVERSAL_API_PROVIDERS.map((p) => p.id);
    for (const req of [
      "google_ai_studio",
      "openai",
      "claude",
      "claude_code",
      "opencode",
      "mistral",
      "deepseek",
      "huggingface",
      "openrouter",
      "groq",
      "custom"
    ]) {
      expect(providerIds).toContain(req);
    }
  });
});
