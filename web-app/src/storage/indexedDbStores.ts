import type {
  AiSessionMemory,
  AutomationTask,
  ChatMessage,
  ChatThread,
  GraphEdge,
  GraphNode,
  ImeAccount,
  McpConnector,
  MemoryFact,
  RogueWorkspaceFile,
  ScreenSnapshot
} from "../types/models";

const CORE_DB_NAME = "icynigma_core_web";
const CORE_DB_VERSION = 1;
const GRAPH_DB_NAME = "controlroom_graphify_web";
const GRAPH_DB_VERSION = 1;

function openDb(name: string, version: number, upgrade: (db: IDBDatabase) => void): Promise<IDBDatabase> {
  return new Promise((resolve, reject) => {
    const req = indexedDB.open(name, version);
    req.onupgradeneeded = () => {
      upgrade(req.result);
    };
    req.onsuccess = () => resolve(req.result);
    req.onerror = () => reject(req.error ?? new Error(`Failed to open ${name}`));
  });
}

function getAllFromStore<T>(db: IDBDatabase, storeName: string): Promise<T[]> {
  return new Promise((resolve, reject) => {
    const tx = db.transaction(storeName, "readonly");
    const store = tx.objectStore(storeName);
    const req = store.getAll();
    req.onsuccess = () => resolve((req.result as T[]) ?? []);
    req.onerror = () => reject(req.error ?? new Error(`Read error on ${storeName}`));
  });
}

function putInStore<T extends object>(db: IDBDatabase, storeName: string, value: T): Promise<number> {
  return new Promise((resolve, reject) => {
    const tx = db.transaction(storeName, "readwrite");
    const store = tx.objectStore(storeName);
    const copy: Record<string, unknown> = { ...(value as Record<string, unknown>) };
    if (copy.id === undefined || copy.id === 0) {
      delete copy.id;
    }
    const req = store.put(copy);
    req.onsuccess = () => resolve(Number(req.result));
    req.onerror = () => reject(req.error ?? new Error(`Write error on ${storeName}`));
  });
}

function deleteFromStore(db: IDBDatabase, storeName: string, key: IDBValidKey): Promise<void> {
  return new Promise((resolve, reject) => {
    const tx = db.transaction(storeName, "readwrite");
    const store = tx.objectStore(storeName);
    const req = store.delete(key);
    req.onsuccess = () => resolve();
    req.onerror = () => reject(req.error ?? new Error(`Delete error on ${storeName}`));
  });
}

export class IcynigmaCoreStore {
  private dbPromise: Promise<IDBDatabase> | null = null;

  constructor(private readonly dbName = CORE_DB_NAME) {}

  private async db(): Promise<IDBDatabase> {
    if (!this.dbPromise) {
      this.dbPromise = openDb(this.dbName, CORE_DB_VERSION, (db) => {
        if (!db.objectStoreNames.contains("accounts")) {
          db.createObjectStore("accounts", { keyPath: "id", autoIncrement: true });
        }
        if (!db.objectStoreNames.contains("threads")) {
          db.createObjectStore("threads", { keyPath: "id", autoIncrement: true });
        }
        if (!db.objectStoreNames.contains("messages")) {
          db.createObjectStore("messages", { keyPath: "id", autoIncrement: true });
        }
        if (!db.objectStoreNames.contains("memory_facts")) {
          db.createObjectStore("memory_facts", { keyPath: "id", autoIncrement: true });
        }
        if (!db.objectStoreNames.contains("ai_session_memories")) {
          db.createObjectStore("ai_session_memories", { keyPath: "id", autoIncrement: true });
        }
        if (!db.objectStoreNames.contains("rogue_files")) {
          db.createObjectStore("rogue_files", { keyPath: "name" });
        }
        if (!db.objectStoreNames.contains("mcp_connectors")) {
          db.createObjectStore("mcp_connectors", { keyPath: "id", autoIncrement: true });
        }
      });
    }
    return this.dbPromise;
  }

  async ensureSeedData(): Promise<void> {
    const facts = await this.getAllFacts();
    if (facts.length === 0) {
      await this.upsertFact({
        category: "Profile",
        title: "Iconic Media Entertainment (IME) • Iconic.ice",
        content:
          "Icynigma.ai [R.I] Systems v2.1 FROSTBITE — built by Inolofatseng Mokgoko (Iconic.ice). Intelligence, gone rogue.",
        isPinned: true,
        updatedAt: Date.now()
      });
      await this.upsertFact({
        category: "2026 Context",
        title: "Temporal Grounding — December 2026",
        content:
          "Current operating timeline is December 2026 (v2.1 FROSTBITE). Prioritize current 2026 affairs, live research, and modern engineering standards.",
        isPinned: true,
        updatedAt: Date.now()
      });
      await this.upsertFact({
        category: "R.I System",
        title: "The 5-Mind [R.I] Crew & Switchboard",
        content:
          "Crew: THE ORACLE, THE ROGUE, THE FORGE, THE EYE, THE PULSE. Hybrid Cascade: Ollama -> Free Cloud -> Loci Offline.",
        isPinned: true,
        updatedAt: Date.now()
      });
    }

    const threads = await this.getThreads();
    if (threads.length === 0) {
      const tid = await this.createThread("R.I Command Session");
      await this.upsertSessionMemory({
        threadId: tid,
        sessionTitle: "R.I Command Session",
        memoryKey: "boot_context",
        summary:
          "Initialized Icynigma.ai Web Edition with inomokgoko/icynigma.ai primary routing and December 2026 temporal anchor.",
        contextTags: "boot,routing,web,2026",
        importanceScore: 4,
        isPinned: true,
        createdAt: Date.now(),
        updatedAt: Date.now()
      });
    }

    const connectors = await this.getMcpConnectors();
    if (connectors.length === 0) {
      await this.saveMcpConnector({
        name: "Icynigma Graphify Memory MCP",
        endpointUrl: "http://127.0.0.1:8765/mcp/sse",
        connectorType: "MCP_HTTP",
        isEnabled: true,
        lastStatus: "Streaming"
      });
      await this.saveMcpConnector({
        name: "Ollama Model Discovery MCP",
        endpointUrl: "http://127.0.0.1:11434/v1",
        connectorType: "MCP_HTTP",
        isEnabled: true,
        lastStatus: "Streaming"
      });
      await this.saveMcpConnector({
        name: "Web Search & Scraper MCP",
        endpointUrl: "https://mcp.icynigma.ai/v1/sse",
        connectorType: "MCP_HTTP",
        isEnabled: false,
        lastStatus: "Standby"
      });
    }
  }

  async getAccounts(): Promise<ImeAccount[]> {
    const db = await this.db();
    return getAllFromStore<ImeAccount>(db, "accounts");
  }

  async saveAccount(account: Omit<ImeAccount, "id"> & { id?: number }): Promise<number> {
    const db = await this.db();
    return putInStore(db, "accounts", account);
  }

  async getThreads(): Promise<ChatThread[]> {
    const db = await this.db();
    const list = await getAllFromStore<ChatThread>(db, "threads");
    return list.sort((a, b) => b.updatedAt - a.updatedAt);
  }

  async createThread(title = "New R.I Session"): Promise<number> {
    const db = await this.db();
    return putInStore(db, "threads", { title, updatedAt: Date.now() });
  }

  async deleteThread(threadId: number): Promise<void> {
    const db = await this.db();
    const msgs = await this.getMessages(threadId);
    for (const m of msgs) {
      await deleteFromStore(db, "messages", m.id);
    }
    await deleteFromStore(db, "threads", threadId);
  }

  async getMessages(threadId: number): Promise<ChatMessage[]> {
    const db = await this.db();
    const list = await getAllFromStore<ChatMessage>(db, "messages");
    return list.filter((m) => m.threadId === threadId).sort((a, b) => a.createdAt - b.createdAt || a.id - b.id);
  }

  async addMessage(msg: Omit<ChatMessage, "id"> & { id?: number }): Promise<number> {
    const db = await this.db();
    return putInStore(db, "messages", msg);
  }

  async getAllFacts(): Promise<MemoryFact[]> {
    const db = await this.db();
    const list = await getAllFromStore<MemoryFact>(db, "memory_facts");
    return list.sort((a, b) => Number(b.isPinned) - Number(a.isPinned) || b.updatedAt - a.updatedAt);
  }

  async findFactByCategoryAndTitle(category: string, title: string): Promise<MemoryFact | undefined> {
    const all = await this.getAllFacts();
    return all.find((f) => f.category === category && f.title === title);
  }

  async upsertFact(fact: Omit<MemoryFact, "id"> & { id?: number }): Promise<number> {
    const db = await this.db();
    return putInStore(db, "memory_facts", fact);
  }

  async deleteFact(id: number): Promise<void> {
    const db = await this.db();
    await deleteFromStore(db, "memory_facts", id);
  }

  async getAllSessionMemories(): Promise<AiSessionMemory[]> {
    const db = await this.db();
    const list = await getAllFromStore<AiSessionMemory>(db, "ai_session_memories");
    return list.sort(
      (a, b) =>
        Number(b.isPinned) - Number(a.isPinned) ||
        b.importanceScore - a.importanceScore ||
        b.updatedAt - a.updatedAt
    );
  }

  async findSessionMemoryByKey(memoryKey: string): Promise<AiSessionMemory | undefined> {
    const all = await this.getAllSessionMemories();
    return all.find((m) => m.memoryKey === memoryKey);
  }

  async upsertSessionMemory(mem: Omit<AiSessionMemory, "id"> & { id?: number }): Promise<number> {
    const db = await this.db();
    return putInStore(db, "ai_session_memories", mem);
  }

  async deleteSessionMemory(id: number): Promise<void> {
    const db = await this.db();
    await deleteFromStore(db, "ai_session_memories", id);
  }

  async getTopRelevantVaultMemories(query: string, threadId: number, limit = 5): Promise<string[]> {
    const facts = (await this.getAllFacts()).filter((f) => f.isPinned);
    const sessions = (await this.getAllSessionMemories()).filter((m) => m.threadId === threadId || m.isPinned);
    const queryWords = new Set(
      query
        .toLowerCase()
        .split(/[^a-z0-9]+/)
        .filter((w) => w.length >= 3)
    );

    const scored: { line: string; score: number; ts: number }[] = [];
    for (const fact of facts) {
      const hay = `${fact.category} ${fact.title} ${fact.content}`.toLowerCase();
      let hits = 0;
      queryWords.forEach((w) => {
        if (hay.includes(w)) hits++;
      });
      scored.push({
        line: `[Vault #${fact.id} | ${fact.category}] ${fact.title}: ${fact.content}`,
        score: hits * 10 + (fact.isPinned ? 3 : 0),
        ts: fact.updatedAt
      });
    }
    for (const mem of sessions) {
      const hay = `${mem.memoryKey} ${mem.summary} ${mem.contextTags}`.toLowerCase();
      let hits = 0;
      queryWords.forEach((w) => {
        if (hay.includes(w)) hits++;
      });
      scored.push({
        line: `[Session:${mem.memoryKey}] ${mem.summary}`,
        score: hits * 10 + mem.importanceScore,
        ts: mem.updatedAt
      });
    }
    return scored
      .sort((a, b) => b.score - a.score || b.ts - a.ts)
      .slice(0, limit)
      .map((s) => s.line);
  }

  async getRogueFiles(): Promise<RogueWorkspaceFile[]> {
    const db = await this.db();
    const list = await getAllFromStore<RogueWorkspaceFile>(db, "rogue_files");
    return list.sort((a, b) => b.updatedAt - a.updatedAt);
  }

  async saveRogueFile(file: RogueWorkspaceFile): Promise<void> {
    const db = await this.db();
    await new Promise<void>((resolve, reject) => {
      const tx = db.transaction("rogue_files", "readwrite");
      const req = tx.objectStore("rogue_files").put(file);
      req.onsuccess = () => resolve();
      req.onerror = () => reject(req.error);
    });
  }

  async deleteRogueFile(name: string): Promise<void> {
    const db = await this.db();
    await deleteFromStore(db, "rogue_files", name);
  }

  async getMcpConnectors(): Promise<McpConnector[]> {
    const db = await this.db();
    return getAllFromStore<McpConnector>(db, "mcp_connectors");
  }

  async saveMcpConnector(conn: Omit<McpConnector, "id"> & { id?: number }): Promise<number> {
    const db = await this.db();
    return putInStore(db, "mcp_connectors", conn);
  }

  async deleteMcpConnector(id: number): Promise<void> {
    const db = await this.db();
    await deleteFromStore(db, "mcp_connectors", id);
  }

  async close(): Promise<void> {
    if (this.dbPromise) {
      const db = await this.dbPromise;
      db.close();
      this.dbPromise = null;
    }
  }
}

export class ControlRoomGraphStore {
  private dbPromise: Promise<IDBDatabase> | null = null;

  constructor(private readonly dbName = GRAPH_DB_NAME) {}

  private async db(): Promise<IDBDatabase> {
    if (!this.dbPromise) {
      this.dbPromise = openDb(this.dbName, GRAPH_DB_VERSION, (db) => {
        if (!db.objectStoreNames.contains("graph_nodes")) {
          db.createObjectStore("graph_nodes", { keyPath: "id", autoIncrement: true });
        }
        if (!db.objectStoreNames.contains("graph_edges")) {
          db.createObjectStore("graph_edges", { keyPath: "id", autoIncrement: true });
        }
        if (!db.objectStoreNames.contains("automation_tasks")) {
          db.createObjectStore("automation_tasks", { keyPath: "id", autoIncrement: true });
        }
        if (!db.objectStoreNames.contains("screen_snapshots")) {
          db.createObjectStore("screen_snapshots", { keyPath: "id", autoIncrement: true });
        }
      });
    }
    return this.dbPromise;
  }

  async ensureSeedData(): Promise<void> {
    const nodes = await this.getAllNodes();
    if (nodes.length === 0) {
      const now = Date.now();
      const coreId = await this.upsertNode({
        label: "ControlRoom Core (open-jarvis)",
        category: "SYSTEM",
        propertiesJson: JSON.stringify({ version: "2.1", engine: "open-jarvis", bridge: "icynigma.ai" }),
        checkpointTag: "controlroom",
        updatedAt: now
      });
      const accessId = await this.upsertNode({
        label: "Browser Simulator & DOM Bridge",
        category: "PERMISSION",
        propertiesJson: JSON.stringify({ fallbackSimulator: true, webSpeech: true, webCam: true }),
        checkpointTag: "controlroom",
        updatedAt: now
      });
      const bridgeId = await this.upsertNode({
        label: "Icynigma.ai /control Device Bridge",
        category: "INTENT",
        propertiesJson: JSON.stringify({ command: "/control", hybrid: "ollama+cloud+offline" }),
        checkpointTag: "controlroom",
        updatedAt: now
      });
      await this.insertEdge({
        fromNodeId: coreId,
        toNodeId: accessId,
        relation: "DEPENDS_ON",
        weight: 1.0,
        createdAt: now
      });
      await this.insertEdge({
        fromNodeId: bridgeId,
        toNodeId: coreId,
        relation: "TRIGGERS",
        weight: 1.0,
        createdAt: now
      });
    }
  }

  async getAllNodes(): Promise<GraphNode[]> {
    const db = await this.db();
    const list = await getAllFromStore<GraphNode>(db, "graph_nodes");
    return list.sort((a, b) => b.updatedAt - a.updatedAt);
  }

  async findNodeByLabelAndCategory(label: string, category: string): Promise<GraphNode | undefined> {
    const nodes = await this.getAllNodes();
    return nodes.find((n) => n.label === label && n.category === category);
  }

  async upsertNode(node: Omit<GraphNode, "id"> & { id?: number }): Promise<number> {
    const db = await this.db();
    return putInStore(db, "graph_nodes", node);
  }

  async deleteNodeAndEdges(nodeId: number): Promise<void> {
    const db = await this.db();
    const edges = await this.getAllEdges();
    for (const e of edges) {
      if (e.fromNodeId === nodeId || e.toNodeId === nodeId) {
        await deleteFromStore(db, "graph_edges", e.id);
      }
    }
    await deleteFromStore(db, "graph_nodes", nodeId);
  }

  async getAllEdges(): Promise<GraphEdge[]> {
    const db = await this.db();
    const list = await getAllFromStore<GraphEdge>(db, "graph_edges");
    return list.sort((a, b) => b.createdAt - a.createdAt);
  }

  async findEdge(fromNodeId: number, toNodeId: number, relation: string): Promise<GraphEdge | undefined> {
    const edges = await this.getAllEdges();
    return edges.find(
      (e) => e.fromNodeId === fromNodeId && e.toNodeId === toNodeId && e.relation === relation
    );
  }

  async insertEdge(edge: Omit<GraphEdge, "id"> & { id?: number }): Promise<number> {
    const db = await this.db();
    return putInStore(db, "graph_edges", edge);
  }

  async getRecentTasks(limit = 20): Promise<AutomationTask[]> {
    const db = await this.db();
    const list = await getAllFromStore<AutomationTask>(db, "automation_tasks");
    return list.sort((a, b) => b.createdAt - a.createdAt).slice(0, limit);
  }

  async saveTask(task: Omit<AutomationTask, "id"> & { id?: number }): Promise<number> {
    const db = await this.db();
    return putInStore(db, "automation_tasks", task);
  }

  async getLatestSnapshot(): Promise<ScreenSnapshot | undefined> {
    const db = await this.db();
    const list = await getAllFromStore<ScreenSnapshot>(db, "screen_snapshots");
    return list.sort((a, b) => b.capturedAt - a.capturedAt)[0];
  }

  async saveSnapshot(snapshot: Omit<ScreenSnapshot, "id"> & { id?: number }): Promise<number> {
    const db = await this.db();
    return putInStore(db, "screen_snapshots", snapshot);
  }

  async buildGraphContextSummary(query: string): Promise<string> {
    const words = query
      .toLowerCase()
      .split(/\s+/)
      .filter((w) => w.length >= 3)
      .slice(0, 4);
    const all = await this.getAllNodes();
    const matched = all.filter((n) =>
      words.some((w) => n.label.toLowerCase().includes(w) || n.propertiesJson.toLowerCase().includes(w))
    );
    const picked =
      matched.length > 0
        ? matched.slice(0, 8)
        : [
            ...all.filter((n) => n.checkpointTag === "controlroom").slice(0, 4),
            ...all.filter((n) => n.checkpointTag === "icynigma_sync").slice(0, 4)
          ].slice(0, 8);
    if (picked.length === 0) return "Graphify memory empty.";
    return picked.map((n) => `- [#${n.id} ${n.category}] ${n.label}: ${n.propertiesJson.slice(0, 120)}`).join("\n");
  }

  async close(): Promise<void> {
    if (this.dbPromise) {
      const db = await this.dbPromise;
      db.close();
      this.dbPromise = null;
    }
  }
}
