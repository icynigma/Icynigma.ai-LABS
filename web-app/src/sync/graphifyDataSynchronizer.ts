import type { AutomationTask, GraphNode, GraphifySyncSummary, ScreenSnapshot } from "../types/models";
import { ControlRoomGraphStore, IcynigmaCoreStore } from "../storage/indexedDbStores";

export const SYNC_CONSTANTS = {
  TAG_CORE_TO_GRAPH: "icynigma_sync",
  CATEGORY_CONTROLROOM_SYNC: "ControlRoom Sync",
  PREFIX_CONTROLROOM_KEY: "controlroom_",
  KEY_GRAPH_DIGEST: "controlroom_graph_digest",
  KEY_LATEST_ACTIVITY: "controlroom_latest_activity",
  CORE_BRIDGE_LABEL: "Icynigma.ai Core Bridge",
  CATEGORY_SYSTEM: "SYSTEM",
  CATEGORY_ICYNIGMA_VAULT: "ICYNIGMA_VAULT",
  CATEGORY_ICYNIGMA_SESSION: "ICYNIGMA_SESSION",
  CATEGORY_ICYNIGMA_THREAD: "ICYNIGMA_THREAD",
  RELATION_BRIDGES_TO: "BRIDGES_TO",
  RELATION_SHARES_CONTEXT: "SHARES_CONTEXT",
  RELATION_CONTEXT_FOR: "CONTEXT_FOR",
  RELATION_ACTIVE_IN: "ACTIVE_IN",
  SYNCABLE_GRAPH_FACT_CATEGORIES: new Set(["FACT", "INTENT", "APP", "CHECKPOINT", "TASK", "SCREEN"]),
  MAX_SYNC_ITEMS: 24,
  PERIODIC_INTERVAL_MS: 15 * 60 * 1000
} as const;

export function formatSyncSummary(summary: GraphifySyncSummary): string {
  return `Graphify Sync (${summary.reason}): +${summary.coreToGraphUpserts} Core->Graph, +${summary.graphToCoreUpserts} Graph->Core, +${summary.edgesLinked} edges [nodes=${summary.totalGraphNodes}, facts=${summary.totalCoreFacts}]`;
}

/**
 * Web counterpart of Android's `GraphifyDataSynchronizer` + `DataSyncWorker`:
 * idempotently synchronizes IndexedDB `IcynigmaCoreStore` <-> `ControlRoomGraphStore`
 * using matching anti-echo provenance tags (`icynigma_sync` vs `ControlRoom Sync`).
 */
export class GraphifyDataSynchronizer {
  constructor(
    private readonly coreStore: IcynigmaCoreStore,
    private readonly graphStore: ControlRoomGraphStore
  ) {}

  async synchronize(reason = "periodic", nowMs = Date.now()): Promise<GraphifySyncSummary> {
    let coreToGraphUpserts = 0;
    let graphToCoreUpserts = 0;
    let edgesLinked = 0;

    // 1. Deterministic bridge hub node (never includes fluctuating reason so repeated passes write 0)
    const [bridgeNodeId, bridgeChanged] = await this.upsertGraphNode(
      SYNC_CONSTANTS.CORE_BRIDGE_LABEL,
      SYNC_CONSTANTS.CATEGORY_SYSTEM,
      JSON.stringify({ bridge: "icynigma_core_to_controlroom", schema: "graphify_v1" }),
      SYNC_CONSTANTS.TAG_CORE_TO_GRAPH,
      nowMs
    );
    if (bridgeChanged) coreToGraphUpserts++;

    const controlRoomCore = await this.graphStore.findNodeByLabelAndCategory(
      "ControlRoom Core (open-jarvis)",
      SYNC_CONSTANTS.CATEGORY_SYSTEM
    );
    if (
      controlRoomCore &&
      (await this.linkEdgeIfAbsent(
        bridgeNodeId,
        controlRoomCore.id,
        SYNC_CONSTANTS.RELATION_BRIDGES_TO,
        1.0,
        nowMs
      ))
    ) {
      edgesLinked++;
    }

    // 2. Core -> Graphify: Vault MemoryFacts
    const coreFacts = (await this.coreStore.getAllFacts())
      .filter((f) => f.category.toLowerCase() !== SYNC_CONSTANTS.CATEGORY_CONTROLROOM_SYNC.toLowerCase())
      .slice(0, SYNC_CONSTANTS.MAX_SYNC_ITEMS);

    for (const fact of coreFacts) {
      const props = JSON.stringify({
        originDb: "icynigma_core",
        factId: fact.id,
        category: fact.category,
        content: fact.content.slice(0, 280),
        pinned: fact.isPinned,
        sourceUpdatedAt: fact.updatedAt
      });
      const [nodeId, changed] = await this.upsertGraphNode(
        fact.title.trim().slice(0, 80),
        SYNC_CONSTANTS.CATEGORY_ICYNIGMA_VAULT,
        props,
        SYNC_CONSTANTS.TAG_CORE_TO_GRAPH,
        Math.max(1, fact.updatedAt)
      );
      if (changed) coreToGraphUpserts++;
      if (
        await this.linkEdgeIfAbsent(
          nodeId,
          bridgeNodeId,
          SYNC_CONSTANTS.RELATION_SHARES_CONTEXT,
          fact.isPinned ? 1.0 : 0.7,
          nowMs
        )
      ) {
        edgesLinked++;
      }
    }

    // 3. Core -> Graphify: AI Session Memories
    const coreSessions = (await this.coreStore.getAllSessionMemories())
      .filter((m) => !m.memoryKey.startsWith(SYNC_CONSTANTS.PREFIX_CONTROLROOM_KEY))
      .slice(0, SYNC_CONSTANTS.MAX_SYNC_ITEMS);

    for (const mem of coreSessions) {
      const props = JSON.stringify({
        originDb: "icynigma_core",
        threadId: mem.threadId,
        memoryKey: mem.memoryKey,
        sessionTitle: mem.sessionTitle,
        summary: mem.summary.slice(0, 280),
        tags: mem.contextTags,
        importance: mem.importanceScore,
        pinned: mem.isPinned,
        sourceUpdatedAt: mem.updatedAt
      });
      const label = `${mem.sessionTitle.slice(0, 36)} · ${mem.memoryKey.slice(0, 32)}`;
      const [nodeId, changed] = await this.upsertGraphNode(
        label,
        SYNC_CONSTANTS.CATEGORY_ICYNIGMA_SESSION,
        props,
        SYNC_CONSTANTS.TAG_CORE_TO_GRAPH,
        Math.max(1, mem.updatedAt)
      );
      if (changed) coreToGraphUpserts++;
      if (
        await this.linkEdgeIfAbsent(
          nodeId,
          bridgeNodeId,
          SYNC_CONSTANTS.RELATION_CONTEXT_FOR,
          Math.min(5, Math.max(1, mem.importanceScore)) / 5.0,
          nowMs
        )
      ) {
        edgesLinked++;
      }
    }

    // 4. Core -> Graphify: Recent Chat Threads
    const recentThreads = (await this.coreStore.getThreads()).slice(0, 5);
    for (const thread of recentThreads) {
      const props = JSON.stringify({
        originDb: "icynigma_core",
        threadId: thread.id,
        title: thread.title,
        sourceUpdatedAt: thread.updatedAt
      });
      const [nodeId, changed] = await this.upsertGraphNode(
        `Thread: ${thread.title.slice(0, 64)}`,
        SYNC_CONSTANTS.CATEGORY_ICYNIGMA_THREAD,
        props,
        SYNC_CONSTANTS.TAG_CORE_TO_GRAPH,
        Math.max(1, thread.updatedAt)
      );
      if (changed) coreToGraphUpserts++;
      if (
        await this.linkEdgeIfAbsent(
          nodeId,
          bridgeNodeId,
          SYNC_CONSTANTS.RELATION_ACTIVE_IN,
          0.85,
          nowMs
        )
      ) {
        edgesLinked++;
      }
    }

    // 5. Graphify -> Core: Native ControlRoom nodes (anti-echo guard skips TAG_CORE_TO_GRAPH)
    const allNodes = await this.graphStore.getAllNodes();
    const nativeNodes = allNodes
      .filter((n) => n.checkpointTag !== SYNC_CONSTANTS.TAG_CORE_TO_GRAPH)
      .slice(0, SYNC_CONSTANTS.MAX_SYNC_ITEMS);

    for (const node of nativeNodes) {
      if (!SYNC_CONSTANTS.SYNCABLE_GRAPH_FACT_CATEGORIES.has(node.category)) continue;
      const title = `Graphify [${node.category}]: ${node.label}`.slice(0, 120);
      const content = `ControlRoom node #${node.id} (${node.checkpointTag}) — ${node.propertiesJson.slice(0, 260)}`;
      const isPinned =
        node.category === "FACT" || node.category === "INTENT" || node.category === "CHECKPOINT";
      const changed = await this.upsertCoreFact(
        SYNC_CONSTANTS.CATEGORY_CONTROLROOM_SYNC,
        title,
        content,
        isPinned,
        Math.max(1, node.updatedAt)
      );
      if (changed) graphToCoreUpserts++;
    }

    // 6. Graphify -> Core: Digest + Latest Task / Snapshot
    const allEdges = await this.graphStore.getAllEdges();
    const recentTasks = await this.graphStore.getRecentTasks(5);
    const latestSnapshot = await this.graphStore.getLatestSnapshot();
    const primaryThreadId = recentThreads[0]?.id ?? 0;

    const digestSummary = this.buildGraphDigest(nativeNodes, allEdges.length);
    if (
      await this.upsertSessionMemory(
        primaryThreadId,
        "ControlRoom Graphify Bridge",
        SYNC_CONSTANTS.KEY_GRAPH_DIGEST,
        digestSummary,
        "controlroom,graphify,sync,memory",
        5,
        true,
        nowMs
      )
    ) {
      graphToCoreUpserts++;
    }

    const activitySummary = this.buildActivitySummary(recentTasks, latestSnapshot);
    if (activitySummary) {
      if (
        await this.upsertSessionMemory(
          primaryThreadId,
          "ControlRoom Device Activity",
          SYNC_CONSTANTS.KEY_LATEST_ACTIVITY,
          activitySummary,
          "controlroom,automation,screen,snapshot",
          4,
          true,
          nowMs
        )
      ) {
        graphToCoreUpserts++;
      }
    }

    const finalNodes = await this.graphStore.getAllNodes();
    const finalFacts = await this.coreStore.getAllFacts();
    return {
      reason,
      coreToGraphUpserts,
      graphToCoreUpserts,
      edgesLinked,
      totalGraphNodes: finalNodes.length,
      totalCoreFacts: finalFacts.length,
      syncedAtMs: nowMs
    };
  }

  private async upsertGraphNode(
    label: string,
    category: string,
    propertiesJson: string,
    checkpointTag: string,
    nowMs: number
  ): Promise<[number, boolean]> {
    const cleanLabel = label.trim() || "Untitled Node";
    const cleanCategory = category.trim().toUpperCase();
    const existing = await this.graphStore.findNodeByLabelAndCategory(cleanLabel, cleanCategory);
    if (!existing) {
      const id = await this.graphStore.upsertNode({
        label: cleanLabel,
        category: cleanCategory,
        propertiesJson,
        checkpointTag,
        updatedAt: nowMs
      });
      return [id, true];
    }
    if (existing.propertiesJson !== propertiesJson || existing.checkpointTag !== checkpointTag) {
      await this.graphStore.upsertNode({
        ...existing,
        propertiesJson,
        checkpointTag,
        updatedAt: nowMs
      });
      return [existing.id, true];
    }
    return [existing.id, false];
  }

  private async linkEdgeIfAbsent(
    fromNodeId: number,
    toNodeId: number,
    relation: string,
    weight: number,
    nowMs: number
  ): Promise<boolean> {
    if (fromNodeId <= 0 || toNodeId <= 0 || fromNodeId === toNodeId) return false;
    const cleanRelation = relation.trim().toUpperCase();
    const existing = await this.graphStore.findEdge(fromNodeId, toNodeId, cleanRelation);
    if (existing) return false;
    await this.graphStore.insertEdge({
      fromNodeId,
      toNodeId,
      relation: cleanRelation,
      weight,
      createdAt: nowMs
    });
    return true;
  }

  private async upsertCoreFact(
    category: string,
    title: string,
    content: string,
    isPinned: boolean,
    updatedAt: number
  ): Promise<boolean> {
    const existing = await this.coreStore.findFactByCategoryAndTitle(category, title);
    if (!existing) {
      await this.coreStore.upsertFact({ category, title, content, isPinned, updatedAt });
      return true;
    }
    if (existing.content !== content || existing.isPinned !== isPinned) {
      await this.coreStore.upsertFact({ ...existing, content, isPinned, updatedAt });
      return true;
    }
    return false;
  }

  private async upsertSessionMemory(
    threadId: number,
    sessionTitle: string,
    memoryKey: string,
    summary: string,
    contextTags: string,
    importanceScore: number,
    isPinned: boolean,
    nowMs: number
  ): Promise<boolean> {
    const existing = await this.coreStore.findSessionMemoryByKey(memoryKey);
    if (!existing) {
      await this.coreStore.upsertSessionMemory({
        threadId,
        sessionTitle,
        memoryKey,
        summary,
        contextTags,
        importanceScore,
        isPinned,
        createdAt: nowMs,
        updatedAt: nowMs
      });
      return true;
    }
    if (
      existing.summary !== summary ||
      existing.contextTags !== contextTags ||
      existing.importanceScore !== importanceScore
    ) {
      await this.coreStore.upsertSessionMemory({
        ...existing,
        threadId: threadId > 0 ? threadId : existing.threadId,
        sessionTitle,
        summary,
        contextTags,
        importanceScore,
        isPinned,
        updatedAt: nowMs
      });
      return true;
    }
    return false;
  }

  private buildGraphDigest(nativeNodes: GraphNode[], edgeCount: number): string {
    if (nativeNodes.length === 0) {
      return `ControlRoom Graphify initialized (${edgeCount} edges); awaiting automation nodes.`;
    }
    const labels = nativeNodes
      .slice(0, 6)
      .map((n) => `[${n.category}] ${n.label}`)
      .join("; ");
    return `ControlRoom Graphify (${nativeNodes.length} native nodes, ${edgeCount} edges): ${labels}`;
  }

  private buildActivitySummary(
    recentTasks: AutomationTask[],
    latestSnapshot?: ScreenSnapshot
  ): string | null {
    if (recentTasks.length === 0 && !latestSnapshot) return null;
    const parts: string[] = [];
    const latest = recentTasks[0];
    if (latest) {
      parts.push(
        `Latest task [${latest.status}/${latest.executionMode}] "${latest.prompt.slice(0, 80)}" via ${latest.routingEngine}: ${latest.summary.slice(0, 140)}`
      );
    }
    if (latestSnapshot) {
      parts.push(
        `Latest screen: ${latestSnapshot.screenTitle} (${latestSnapshot.packageName}, ${latestSnapshot.nodeCount} UI nodes, ${latestSnapshot.captureSource})`
      );
    }
    return parts.join(" | ");
  }
}

export class WebDataSyncWorker {
  private timerId: number | null = null;
  private isRunning = false;

  constructor(
    private readonly coreStore: IcynigmaCoreStore,
    private readonly graphStore: ControlRoomGraphStore,
    private readonly onSummary?: (summary: GraphifySyncSummary) => void
  ) {}

  startPeriodic(intervalMs = SYNC_CONSTANTS.PERIODIC_INTERVAL_MS): void {
    if (this.timerId !== null) return;
    void this.runOnce("periodic_boot");
    if (typeof window !== "undefined") {
      this.timerId = window.setInterval(() => {
        void this.runOnce("periodic");
      }, intervalMs);
    }
  }

  stopPeriodic(): void {
    if (this.timerId !== null && typeof window !== "undefined") {
      window.clearInterval(this.timerId);
      this.timerId = null;
    }
  }

  async runOnce(reason = "manual"): Promise<GraphifySyncSummary> {
    if (this.isRunning) {
      await new Promise((r) => setTimeout(r, 40));
    }
    this.isRunning = true;
    try {
      const summary = await new GraphifyDataSynchronizer(this.coreStore, this.graphStore).synchronize(reason);
      this.onSummary?.(summary);
      return summary;
    } finally {
      this.isRunning = false;
    }
  }
}
