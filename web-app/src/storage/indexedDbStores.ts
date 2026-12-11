import type {
  AiSessionMemory,
  ChatMessage,
  ChatThread,
  ImeAccount,
  McpConnector,
  MemoryFact
} from "../types/models";

const CORE_DB_NAME = "icynigma_core_web";
const CORE_DB_VERSION = 2;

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

function normalizeHandle(handle?: string): string {
  const clean = (handle ?? "guest").trim().toLowerCase();
  return clean || "guest";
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
        if (db.objectStoreNames.contains("rogue_files")) {
          db.deleteObjectStore("rogue_files");
        }
        if (!db.objectStoreNames.contains("mcp_connectors")) {
          db.createObjectStore("mcp_connectors", { keyPath: "id", autoIncrement: true });
        }
      });
    }
    return this.dbPromise;
  }

  async ensureSeedData(accountHandle = "guest"): Promise<void> {
    const threads = await this.getThreads(accountHandle);
    if (threads.length === 0) {
      await this.createThread("Welcome", accountHandle);
    }

    const connectors = await this.getMcpConnectors();
    if (connectors.length === 0) {
      await this.saveMcpConnector({
        name: "Personal Memory MCP",
        endpointUrl: "http://127.0.0.1:8765/mcp/sse",
        connectorType: "MCP_HTTP",
        isEnabled: false,
        lastStatus: "Standby"
      });
      await this.saveMcpConnector({
        name: "Local Ollama Server",
        endpointUrl: "http://127.0.0.1:11434/v1",
        connectorType: "MCP_HTTP",
        isEnabled: true,
        lastStatus: "Ready"
      });
    }
  }

  async getAccounts(): Promise<ImeAccount[]> {
    const db = await this.db();
    return getAllFromStore<ImeAccount>(db, "accounts");
  }

  async saveAccount(account: Omit<ImeAccount, "id"> & { id?: number }): Promise<number> {
    const db = await this.db();
    return putInStore(db, "accounts", {
      ...account,
      handle: normalizeHandle(account.handle)
    });
  }

  async getThreads(accountHandle?: string): Promise<ChatThread[]> {
    const db = await this.db();
    const list = await getAllFromStore<ChatThread>(db, "threads");
    const target = accountHandle ? normalizeHandle(accountHandle) : undefined;
    const filtered = target
      ? list.filter((t) => normalizeHandle(t.accountHandle) === target)
      : list;
    return filtered.sort((a, b) => b.updatedAt - a.updatedAt);
  }

  async createThread(title = "New Conversation", accountHandle = "guest"): Promise<number> {
    const db = await this.db();
    return putInStore(db, "threads", {
      title,
      accountHandle: normalizeHandle(accountHandle),
      updatedAt: Date.now()
    });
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

  async getAllFacts(accountHandle?: string): Promise<MemoryFact[]> {
    const db = await this.db();
    const list = await getAllFromStore<MemoryFact>(db, "memory_facts");
    const target = accountHandle ? normalizeHandle(accountHandle) : undefined;
    const filtered = target
      ? list.filter((f) => normalizeHandle(f.accountHandle) === target)
      : list;
    return filtered.sort((a, b) => Number(b.isPinned) - Number(a.isPinned) || b.updatedAt - a.updatedAt);
  }

  async findFactByCategoryAndTitle(
    category: string,
    title: string,
    accountHandle = "guest"
  ): Promise<MemoryFact | undefined> {
    const all = await this.getAllFacts(accountHandle);
    return all.find((f) => f.category === category && f.title === title);
  }

  async upsertFact(fact: Omit<MemoryFact, "id"> & { id?: number }): Promise<number> {
    const db = await this.db();
    const owner = normalizeHandle(fact.accountHandle);
    const existing = fact.id
      ? undefined
      : await this.findFactByCategoryAndTitle(fact.category, fact.title, owner);
    return putInStore(db, "memory_facts", {
      ...fact,
      id: fact.id ?? existing?.id,
      accountHandle: owner
    });
  }

  async deleteFact(id: number): Promise<void> {
    const db = await this.db();
    await deleteFromStore(db, "memory_facts", id);
  }

  async getAllSessionMemories(accountHandle?: string): Promise<AiSessionMemory[]> {
    const db = await this.db();
    const list = await getAllFromStore<AiSessionMemory>(db, "ai_session_memories");
    const target = accountHandle ? normalizeHandle(accountHandle) : undefined;
    const filtered = target
      ? list.filter((m) => normalizeHandle(m.accountHandle) === target)
      : list;
    return filtered.sort(
      (a, b) =>
        Number(b.isPinned) - Number(a.isPinned) ||
        b.importanceScore - a.importanceScore ||
        b.updatedAt - a.updatedAt
    );
  }

  async findSessionMemoryByKey(memoryKey: string, accountHandle = "guest"): Promise<AiSessionMemory | undefined> {
    const all = await this.getAllSessionMemories(accountHandle);
    return all.find((m) => m.memoryKey === memoryKey);
  }

  async upsertSessionMemory(mem: Omit<AiSessionMemory, "id"> & { id?: number }): Promise<number> {
    const db = await this.db();
    const owner = normalizeHandle(mem.accountHandle);
    const existing = mem.id
      ? undefined
      : await this.findSessionMemoryByKey(mem.memoryKey, owner);
    return putInStore(db, "ai_session_memories", {
      ...mem,
      id: mem.id ?? existing?.id,
      accountHandle: owner
    });
  }

  async deleteSessionMemory(id: number): Promise<void> {
    const db = await this.db();
    await deleteFromStore(db, "ai_session_memories", id);
  }

  async getTopRelevantVaultMemories(
    query: string,
    threadId: number,
    limit = 5,
    accountHandle = "guest"
  ): Promise<string[]> {
    const facts = (await this.getAllFacts(accountHandle)).filter((f) => f.isPinned);
    const sessions = (await this.getAllSessionMemories(accountHandle)).filter(
      (m) => m.threadId === threadId || m.isPinned
    );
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
        line: `${fact.title}: ${fact.content}`,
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
        line: `${mem.summary}`,
        score: hits * 10 + mem.importanceScore,
        ts: mem.updatedAt
      });
    }
    return scored
      .sort((a, b) => b.score - a.score || b.ts - a.ts)
      .slice(0, limit)
      .map((s) => s.line);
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
