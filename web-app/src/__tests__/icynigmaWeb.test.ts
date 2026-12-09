import "fake-indexeddb/auto";
import { describe, expect, it } from "vitest";
import { ControlRoomGraphStore, IcynigmaCoreStore } from "../storage/indexedDbStores";
import { GraphifyDataSynchronizer, SYNC_CONSTANTS, WebDataSyncWorker } from "../sync/graphifyDataSynchronizer";
import { WebControlRoomSimulator, executeControlRoomTask } from "../services/controlRoomEngine";
import {
  formatPostWithComments,
  parseRedditCommentsJson,
  parseRedditListingJson,
  runCodeHealthAudit
} from "../services/codeRedditClient";
import { computeStudioBpmReport, routeWebChatPrompt, selectCrewForPrompt } from "../services/aiRouter";
import { DEFAULT_PREFERENCES, THEME_PRESETS } from "../types/models";

describe("Icynigma.ai Web Edition — Core, ControlRoom Graphify Sync & CodeReddit", () => {
  it("synchronizes IndexedDB Core and ControlRoom Graphify idempotently with anti-echo guards", async () => {
    const suffix = `${Date.now()}_${Math.random()}`;
    const core = new IcynigmaCoreStore(`core_test_${suffix}`);
    const graph = new ControlRoomGraphStore(`graph_test_${suffix}`);
    try {
      await core.ensureSeedData();
      await graph.ensureSeedData();

      await core.upsertFact({
        category: "Studio",
        title: "Web Mastering Target",
        content: "Keep LUFS at -9 and key in F minor.",
        isPinned: true,
        updatedAt: 1000
      });

      await graph.upsertNode({
        label: "Bluetooth Web Preference",
        category: "FACT",
        propertiesJson: JSON.stringify({ device: "Studio BT" }),
        checkpointTag: "controlroom",
        updatedAt: 1000
      });

      const syncer = new GraphifyDataSynchronizer(core, graph);
      const pass1 = await syncer.synchronize("test_1", 2000);
      expect(pass1.coreToGraphUpserts).toBeGreaterThan(0);
      expect(pass1.graphToCoreUpserts).toBeGreaterThan(0);
      expect(pass1.edgesLinked).toBeGreaterThan(0);

      const pass2 = await syncer.synchronize("test_2", 3000);
      const pass3 = await syncer.synchronize("test_3", 4000);
      expect(pass2.coreToGraphUpserts).toBe(0);
      expect(pass2.graphToCoreUpserts).toBe(0);
      expect(pass2.edgesLinked).toBe(0);
      expect(pass3.coreToGraphUpserts).toBe(0);
      expect(pass3.graphToCoreUpserts).toBe(0);

      const digest = await core.findSessionMemoryByKey(SYNC_CONSTANTS.KEY_GRAPH_DIGEST);
      expect(digest).toBeDefined();
      expect(digest?.summary).toContain("Bluetooth Web Preference");
    } finally {
      await core.close();
      await graph.close();
    }
  });

  it("executes ControlRoom simulator task and propagates snapshot into Core recall via WebDataSyncWorker", async () => {
    const suffix = `${Date.now()}_${Math.random()}`;
    const core = new IcynigmaCoreStore(`core_sim_${suffix}`);
    const graph = new ControlRoomGraphStore(`graph_sim_${suffix}`);
    try {
      await core.ensureSeedData();
      await graph.ensureSeedData();

      const sim = new WebControlRoomSimulator();
      const report = await executeControlRoomTask({
        prompt: "Open Wi-Fi settings",
        sourceApp: "Icynigma.ai",
        simulator: sim,
        graphStore: graph
      });
      expect(report.status).toBe("SIMULATED");
      expect(sim.getState().activeScreenTitle).toBe("Network & Wi-Fi");

      const worker = new WebDataSyncWorker(core, graph);
      const summary = await worker.runOnce("task_complete");
      expect(summary.graphToCoreUpserts).toBeGreaterThan(0);

      const recalled = await core.getTopRelevantVaultMemories("Wi-Fi Network", 1, 5);
      expect(recalled.some((line) => line.includes("Wi-Fi") || line.includes("Network"))).toBe(true);
    } finally {
      await core.close();
      await graph.close();
    }
  });

  it("parses CodeReddit listings & comments and passes module audit across all 4 themes", () => {
    expect(THEME_PRESETS).toHaveLength(4);
    const listingJson = JSON.stringify({
      data: {
        children: [
          {
            data: {
              id: "xyz1",
              title: "Building Web + Android Parity",
              author: "inomokgoko",
              subreddit: "programming",
              score: 99,
              num_comments: 12,
              permalink: "/r/programming/comments/xyz1/parity/",
              selftext: "Dual platform design works smoothly."
            }
          }
        ]
      }
    });
    const posts = parseRedditListingJson(listingJson, "programming");
    expect(posts).toHaveLength(1);
    expect(posts[0].codeSnippet).toContain("pub fn thread_xyz1()");

    const commentsJson = JSON.stringify([
      {},
      { data: { children: [{ data: { author: "alice", body: "Great sync architecture!", score: 15 } }] } }
    ]);
    const comments = parseRedditCommentsJson(commentsJson);
    const merged = formatPostWithComments(posts[0], comments);
    expect(merged).toContain("mod comment_0_u_alice");

    const audit = runCodeHealthAudit({
      themeCount: THEME_PRESETS.length,
      coreFactsCount: 4,
      graphNodesCount: 7,
      syncStatus: "OK"
    });
    expect(audit.every((a) => a.status === "PASS")).toBe(true);
  });

  it("routes offline Web prompts cleanly with Crew Switchboard and Studio BPM maths", async () => {
    const suffix = `${Date.now()}_${Math.random()}`;
    const core = new IcynigmaCoreStore(`core_ai_${suffix}`);
    try {
      await core.ensureSeedData();
      expect(selectCrewForPrompt("fix react gradle bug").codename).toBe("THE FORGE");
      expect(computeStudioBpmReport(120)).toContain("500.00 ms");

      const res = await routeWebChatPrompt({
        prompt: "Summarize active 2026 crew architecture",
        threadId: 1,
        history: [],
        prefs: { ...DEFAULT_PREFERENCES, forceOfflineMode: true },
        coreStore: core
      });
      expect(res.providerTag).toContain("Offline");
      expect(res.reply).toContain("Offline Fallback");
    } finally {
      await core.close();
    }
  });
});
