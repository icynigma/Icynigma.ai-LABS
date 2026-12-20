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
import {
  clampTtsPitch,
  clampTtsRate,
  mapBrowserSpeechError,
  startBrowserSpeechRecognition
} from "../services/webSpeechAndCam";
import { computeAdaptiveTypewriterStep } from "../services/typewriter";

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

  it("sets default speech synthesis preferences and clamps rate/pitch bounds safely", () => {
    expect(DEFAULT_PREFERENCES.ttsSpeechRate).toBe(1.0);
    expect(DEFAULT_PREFERENCES.ttsPitch).toBe(1.0);
    expect(DEFAULT_PREFERENCES.ttsVoiceURI).toBe("");

    expect(clampTtsRate(0.2)).toBe(0.6);
    expect(clampTtsRate(1.35)).toBe(1.35);
    expect(clampTtsRate(3.2)).toBe(2.0);
    expect(clampTtsRate(Number.NaN)).toBe(1.0);

    expect(clampTtsPitch(0.3)).toBe(0.7);
    expect(clampTtsPitch(1.15)).toBe(1.15);
    expect(clampTtsPitch(2.1)).toBe(1.4);
    expect(clampTtsPitch(undefined)).toBe(1.0);
  });

  it("handles browser speech recognition errors, partial recovery on end, and prevents duplicate finals", () => {
    expect(mapBrowserSpeechError("not-allowed")).toContain("permission");
    expect(mapBrowserSpeechError("no-speech")).toContain("No speech detected");

    class MockSpeechRecognition {
      lang = "";
      interimResults = false;
      continuous = false;
      maxAlternatives = 1;
      onresult: ((e: { results: ArrayLike<{ isFinal: boolean; 0: { transcript: string } }> }) => void) | null = null;
      onerror: ((e: { error?: string }) => void) | null = null;
      onend: (() => void) | null = null;
      started = false;
      aborted = false;
      start() {
        this.started = true;
      }
      stop() {
        this.onend?.();
      }
      abort() {
        this.aborted = true;
        this.onend?.();
      }
    }

    const prevWindow = (globalThis as { window?: unknown }).window;
    const instances: MockSpeechRecognition[] = [];
    (globalThis as { window?: unknown }).window = {
      SpeechRecognition: class extends MockSpeechRecognition {
        constructor() {
          super();
          instances.push(this);
        }
      }
    };

    try {
      const finals: string[] = [];
      const errors: string[] = [];
      let ended = 0;

      startBrowserSpeechRecognition(
        () => {},
        (t) => finals.push(t),
        (e) => errors.push(e),
        () => { ended += 1; }
      );
      const rec = instances[0];
      expect(rec?.started).toBe(true);
      rec.onresult?.({ results: [{ isFinal: false, 0: { transcript: "hello world" } }] });
      rec.onend?.();
      rec.onresult?.({ results: [{ isFinal: true, 0: { transcript: "duplicate" } }] });
      expect(finals).toEqual(["hello world"]);
      expect(errors).toEqual([]);
      expect(ended).toBe(1);
    } finally {
      (globalThis as { window?: unknown }).window = prevWindow;
    }
  });

  it("scales typewriter chunks adaptively and pauses naturally on punctuation boundaries", () => {
    const shortStep = computeAdaptiveTypewriterStep(80, 40, "a");
    const longStep = computeAdaptiveTypewriterStep(1200, 600, "a");
    const sentencePause = computeAdaptiveTypewriterStep(200, 50, ".");
    const finalClamp = computeAdaptiveTypewriterStep(1200, 2, "a");

    expect(shortStep.chunk).toBe(3);
    expect(longStep.chunk).toBeGreaterThan(shortStep.chunk);
    expect(sentencePause.delayMs).toBeGreaterThan(shortStep.delayMs);
    expect(finalClamp.chunk).toBe(2);
  });
});
