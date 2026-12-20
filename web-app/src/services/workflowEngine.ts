import type { McpConnector } from "../types/models";

export type WorkflowNodeType =
  | "TRIGGER"
  | "AI_AGENT"
  | "TOOL_EVENT"
  | "MCP_CONNECTOR"
  | "CONDITION"
  | "OUTPUT";

export type WorkflowToolAction =
  | "WEB_SEARCH"
  | "READ_WEBPAGE"
  | "SAVE_MEMORY"
  | "PLAY_SFX"
  | "SPEAK_TTS";

export type ConditionOperator = "CONTAINS" | "EQUALS" | "REGEX" | "NOT_EMPTY";

export type WorkflowNodeRunStatus = "IDLE" | "RUNNING" | "SUCCESS" | "SKIPPED" | "ERROR";

export interface WorkflowNodeConfig {
  promptTemplate: string;
  personaId: string;
  modelOverride: string;
  toolAction: WorkflowToolAction;
  connectorId: number | null;
  connectorNameHint: string;
  mcpToolName: string;
  conditionOperator: ConditionOperator;
  conditionValue: string;
  memoryTitle: string;
  memoryCategory: string;
  sendToChat: boolean;
  speakOutput: boolean;
}

export interface WorkflowNode {
  id: string;
  type: WorkflowNodeType;
  title: string;
  x: number;
  y: number;
  config: WorkflowNodeConfig;
}

export interface WorkflowEdge {
  id: string;
  sourceNodeId: string;
  sourcePort: "out" | "true" | "false" | string;
  targetNodeId: string;
  targetPort: "in" | string;
}

export interface WorkflowViewport {
  panX: number;
  panY: number;
  zoom: number;
}

export interface WorkflowDefinition {
  id: string;
  name: string;
  description: string;
  schemaVersion: number;
  nodes: WorkflowNode[];
  edges: WorkflowEdge[];
  viewport: WorkflowViewport;
  updatedAt: number;
}

export interface WorkflowNodeResult {
  nodeId: string;
  status: WorkflowNodeRunStatus;
  outputText: string;
  errorMessage?: string;
  durationMs: number;
  timestampMs: number;
}

export interface WorkflowRunState {
  workflowId: string | null;
  isRunning: boolean;
  activeNodeId: string | null;
  inputText: string;
  nodeResults: Record<string, WorkflowNodeResult>;
  finalOutput: string;
  summaryError?: string;
  announcementText: string;
  lastCompletedAtMs?: number;
}

export interface WorkflowValidationResult {
  isValid: boolean;
  errors: string[];
  warnings: string[];
  orderedNodeIds: string[];
}

export interface WorkflowImportResult {
  workflow: WorkflowDefinition | null;
  missingConnectorHints: string[];
  error?: string;
}

export const WORKFLOWS_STORAGE_KEY = "icynigma_visual_workflows_v1";

export function defaultNodeConfig(overrides: Partial<WorkflowNodeConfig> = {}): WorkflowNodeConfig {
  return {
    promptTemplate: "{{input}}",
    personaId: "auto",
    modelOverride: "",
    toolAction: "WEB_SEARCH",
    connectorId: null,
    connectorNameHint: "",
    mcpToolName: "query",
    conditionOperator: "CONTAINS",
    conditionValue: "",
    memoryTitle: "Workflow Output",
    memoryCategory: "Workflow",
    sendToChat: false,
    speakOutput: false,
    ...overrides
  };
}

export function getOutputPorts(node: WorkflowNode): string[] {
  if (node.type === "CONDITION") return ["true", "false"];
  if (node.type === "OUTPUT") return [];
  return ["out"];
}

export function makeId(prefix: string): string {
  return `${prefix}_${Math.random().toString(36).slice(2, 10)}`;
}

export function createWorkflowTemplates(): WorkflowDefinition[] {
  const now = Date.now();
  return [
    {
      id: "tpl_research_vault",
      name: "Research → Synthesize → Vault",
      description: "Searches the web, asks Strategist to summarize, saves findings to Memory Vault, and outputs the brief.",
      schemaVersion: 1,
      viewport: { panX: 0, panY: 0, zoom: 1 },
      updatedAt: now,
      nodes: [
        {
          id: "trigger_1",
          type: "TRIGGER",
          title: "Topic Input",
          x: 40,
          y: 140,
          config: defaultNodeConfig({ promptTemplate: "Latest breakthroughs in local browser AI inference" })
        },
        {
          id: "tool_search",
          type: "TOOL_EVENT",
          title: "Web Search",
          x: 290,
          y: 60,
          config: defaultNodeConfig({ toolAction: "WEB_SEARCH", promptTemplate: "{{input}}" })
        },
        {
          id: "agent_synth",
          type: "AI_AGENT",
          title: "Strategist Summary",
          x: 540,
          y: 140,
          config: defaultNodeConfig({
            personaId: "oracle",
            promptTemplate: "Synthesize 3 concise takeaways for {{input}} using:\n\n{{tool_search.output}}"
          })
        },
        {
          id: "tool_save",
          type: "TOOL_EVENT",
          title: "Save to Vault",
          x: 790,
          y: 60,
          config: defaultNodeConfig({
            toolAction: "SAVE_MEMORY",
            memoryTitle: "Research: {{input}}",
            memoryCategory: "Research",
            promptTemplate: "{{agent_synth.output}}"
          })
        },
        {
          id: "out_final",
          type: "OUTPUT",
          title: "Final Brief",
          x: 790,
          y: 230,
          config: defaultNodeConfig({ promptTemplate: "{{agent_synth.output}}" })
        }
      ],
      edges: [
        { id: "e1", sourceNodeId: "trigger_1", sourcePort: "out", targetNodeId: "tool_search", targetPort: "in" },
        { id: "e2", sourceNodeId: "tool_search", sourcePort: "out", targetNodeId: "agent_synth", targetPort: "in" },
        { id: "e3", sourceNodeId: "agent_synth", sourcePort: "out", targetNodeId: "tool_save", targetPort: "in" },
        { id: "e4", sourceNodeId: "agent_synth", sourcePort: "out", targetNodeId: "out_final", targetPort: "in" }
      ]
    },
    {
      id: "tpl_docs_code",
      name: "MCP Docs → Code Draft",
      description: "Queries a saved MCP connector and chains Builder to produce concise TypeScript code.",
      schemaVersion: 1,
      viewport: { panX: 0, panY: 0, zoom: 1 },
      updatedAt: now,
      nodes: [
        {
          id: "trigger_docs",
          type: "TRIGGER",
          title: "Task Request",
          x: 40,
          y: 140,
          config: defaultNodeConfig({ promptTemplate: "Accessible React keyboard-navigable node graph hook" })
        },
        {
          id: "mcp_docs",
          type: "MCP_CONNECTOR",
          title: "MCP Docs Lookup",
          x: 290,
          y: 140,
          config: defaultNodeConfig({ connectorNameHint: "Context7 Docs MCP", mcpToolName: "query", promptTemplate: "{{input}}" })
        },
        {
          id: "agent_builder",
          type: "AI_AGENT",
          title: "Builder Draft",
          x: 540,
          y: 140,
          config: defaultNodeConfig({
            personaId: "forge",
            promptTemplate: "Draft an accessible solution for:\n{{input}}\n\nContext:\n{{mcp_docs.output}}"
          })
        },
        {
          id: "out_code",
          type: "OUTPUT",
          title: "Code Result",
          x: 790,
          y: 140,
          config: defaultNodeConfig({ promptTemplate: "{{agent_builder.output}}" })
        }
      ],
      edges: [
        { id: "e1", sourceNodeId: "trigger_docs", sourcePort: "out", targetNodeId: "mcp_docs", targetPort: "in" },
        { id: "e2", sourceNodeId: "mcp_docs", sourcePort: "out", targetNodeId: "agent_builder", targetPort: "in" },
        { id: "e3", sourceNodeId: "agent_builder", sourcePort: "out", targetNodeId: "out_code", targetPort: "in" }
      ]
    },
    {
      id: "tpl_keyword_triage",
      name: "Conditional Triage Branch",
      description: "Splits urgent inputs down the True branch (chime alert) and routine ones down the False branch (AI summary).",
      schemaVersion: 1,
      viewport: { panX: 0, panY: 0, zoom: 1 },
      updatedAt: now,
      nodes: [
        {
          id: "trigger_triage",
          type: "TRIGGER",
          title: "Message Input",
          x: 40,
          y: 150,
          config: defaultNodeConfig({ promptTemplate: "URGENT: Release verification for v1.2" })
        },
        {
          id: "cond_urgent",
          type: "CONDITION",
          title: "Contains Urgent?",
          x: 290,
          y: 150,
          config: defaultNodeConfig({ conditionOperator: "CONTAINS", conditionValue: "urgent" })
        },
        {
          id: "tool_alert",
          type: "TOOL_EVENT",
          title: "Priority Chime",
          x: 540,
          y: 60,
          config: defaultNodeConfig({ toolAction: "PLAY_SFX", promptTemplate: "Priority alert triggered for: {{input}}" })
        },
        {
          id: "agent_calm",
          type: "AI_AGENT",
          title: "Calm Summary",
          x: 540,
          y: 240,
          config: defaultNodeConfig({ personaId: "rogue", promptTemplate: "Write a brief, friendly summary of: {{input}}" })
        },
        {
          id: "out_triage",
          type: "OUTPUT",
          title: "Triage Result",
          x: 790,
          y: 150,
          config: defaultNodeConfig({ promptTemplate: "{{last.output}}" })
        }
      ],
      edges: [
        { id: "e1", sourceNodeId: "trigger_triage", sourcePort: "out", targetNodeId: "cond_urgent", targetPort: "in" },
        { id: "e2", sourceNodeId: "cond_urgent", sourcePort: "true", targetNodeId: "tool_alert", targetPort: "in" },
        { id: "e3", sourceNodeId: "cond_urgent", sourcePort: "false", targetNodeId: "agent_calm", targetPort: "in" },
        { id: "e4", sourceNodeId: "tool_alert", sourcePort: "out", targetNodeId: "out_triage", targetPort: "in" },
        { id: "e5", sourceNodeId: "agent_calm", sourcePort: "out", targetNodeId: "out_triage", targetPort: "in" }
      ]
    }
  ];
}

export function validateWorkflow(
  workflow: WorkflowDefinition,
  connectors: McpConnector[] = []
): WorkflowValidationResult {
  const errors: string[] = [];
  const warnings: string[] = [];
  if (workflow.nodes.length === 0) {
    return { isValid: false, errors: ["Add at least one node before running."], warnings, orderedNodeIds: [] };
  }

  const nodeById = new Map(workflow.nodes.map((n) => [n.id, n]));
  const inDegree = new Map<string, number>();
  const adj = new Map<string, string[]>();
  workflow.nodes.forEach((n) => {
    inDegree.set(n.id, 0);
    adj.set(n.id, []);
  });

  const seenEdges = new Set<string>();
  for (const e of workflow.edges) {
    if (e.sourceNodeId === e.targetNodeId) {
      errors.push(`Self-loop detected on "${nodeById.get(e.sourceNodeId)?.title ?? e.sourceNodeId}".`);
      continue;
    }
    if (!nodeById.has(e.sourceNodeId) || !nodeById.has(e.targetNodeId)) {
      warnings.push("Ignored wire referencing a missing node.");
      continue;
    }
    const key = `${e.sourceNodeId}:${e.sourcePort}->${e.targetNodeId}:${e.targetPort}`;
    if (seenEdges.has(key)) {
      warnings.push("Duplicate wire detected.");
      continue;
    }
    seenEdges.add(key);
    adj.get(e.sourceNodeId)?.push(e.targetNodeId);
    inDegree.set(e.targetNodeId, (inDegree.get(e.targetNodeId) ?? 0) + 1);
  }

  const queue = workflow.nodes
    .filter((n) => (inDegree.get(n.id) ?? 0) === 0)
    .sort((a, b) => a.x - b.x || a.y - b.y);
  const orderedNodeIds: string[] = [];

  while (queue.length > 0) {
    const cur = queue.shift()!;
    orderedNodeIds.push(cur.id);
    for (const nextId of adj.get(cur.id) ?? []) {
      const nextDeg = (inDegree.get(nextId) ?? 1) - 1;
      inDegree.set(nextId, nextDeg);
      if (nextDeg === 0) {
        const nextNode = nodeById.get(nextId);
        if (nextNode) {
          queue.push(nextNode);
          queue.sort((a, b) => a.x - b.x || a.y - b.y);
        }
      }
    }
  }

  if (orderedNodeIds.length < workflow.nodes.length) {
    errors.push("Workflow contains a cycle. Remove the loop before running.");
  }

  const connIds = new Set(connectors.map((c) => c.id));
  for (const node of workflow.nodes) {
    if (node.type === "MCP_CONNECTOR") {
      if (node.config.connectorId == null || (connectors.length > 0 && !connIds.has(node.config.connectorId))) {
        warnings.push(`MCP node "${node.title}" needs a connector assigned.`);
      }
    }
    if (node.type === "CONDITION" && node.config.conditionOperator === "REGEX") {
      try {
        new RegExp(node.config.conditionValue);
      } catch {
        errors.push(`Invalid regex in Condition "${node.title}".`);
      }
    }
  }

  return { isValid: errors.length === 0, errors, warnings, orderedNodeIds };
}

export function wouldCreateCycle(
  workflow: WorkflowDefinition,
  sourceNodeId: string,
  targetNodeId: string
): boolean {
  if (sourceNodeId === targetNodeId) return true;
  const candidate: WorkflowDefinition = {
    ...workflow,
    edges: [
      ...workflow.edges,
      { id: "__check__", sourceNodeId, sourcePort: "out", targetNodeId, targetPort: "in" }
    ]
  };
  return !validateWorkflow(candidate).isValid;
}

export function interpolateTemplate(
  template: string,
  inputText: string,
  lastOutput: string,
  outputsByNodeId: Record<string, string>
): string {
  if (!template.includes("{{")) return template;
  return template.replace(/\{\{\s*([a-zA-Z0-9_.-]+)\s*\}\}/g, (match, rawKey: string) => {
    const key = rawKey.trim();
    if (key.toLowerCase() === "input") return inputText;
    if (key.toLowerCase() === "last.output" || key.toLowerCase() === "last") {
      return lastOutput || inputText;
    }
    if (key.toLowerCase().endsWith(".output")) {
      const nodeId = key.slice(0, -".output".length);
      return outputsByNodeId[nodeId] ?? "";
    }
    if (Object.prototype.hasOwnProperty.call(outputsByNodeId, key)) {
      return outputsByNodeId[key];
    }
    return match;
  });
}

export function evaluateCondition(
  operator: ConditionOperator,
  matchValue: string,
  sourceText: string
): boolean {
  if (operator === "NOT_EMPTY") return sourceText.trim().length > 0;
  if (operator === "EQUALS") return sourceText.trim().toLowerCase() === matchValue.trim().toLowerCase();
  if (operator === "CONTAINS") return sourceText.toLowerCase().includes(matchValue.toLowerCase());
  try {
    return new RegExp(matchValue, "is").test(sourceText);
  } catch {
    return false;
  }
}

function redactInlineSecrets(text: string): string {
  return text.replace(/(api[_-]?key|token|secret|password|authorization)\s*[:=]\s*[^\s,;"']+/gi, (match) => {
    const key = match.split(/[:=]/)[0].trim();
    return `${key}=[REDACTED]`;
  });
}

export function exportWorkflowJson(workflow: WorkflowDefinition): string {
  const sanitized: WorkflowDefinition = {
    ...workflow,
    schemaVersion: 1,
    nodes: workflow.nodes.map((n) => ({
      ...n,
      config: {
        ...n.config,
        promptTemplate: redactInlineSecrets(n.config.promptTemplate)
      }
    }))
  };
  return JSON.stringify(sanitized, null, 2);
}

export function importWorkflowJson(
  rawJson: string,
  existingIds: Set<string>,
  connectors: McpConnector[]
): WorkflowImportResult {
  try {
    const parsed = JSON.parse(rawJson) as Partial<WorkflowDefinition>;
    if (!parsed || typeof parsed !== "object" || !parsed.name || !Array.isArray(parsed.nodes)) {
      return { workflow: null, missingConnectorHints: [], error: "Invalid workflow JSON schema." };
    }
    const nodes: WorkflowNode[] = (parsed.nodes as unknown[])
      .filter((n): n is Partial<WorkflowNode> => Boolean(n && typeof n === "object" && "id" in n && "type" in n))
      .map((n) => ({
        id: String(n.id),
        type: (["TRIGGER", "AI_AGENT", "TOOL_EVENT", "MCP_CONNECTOR", "CONDITION", "OUTPUT"].includes(String(n.type))
          ? n.type
          : "AI_AGENT") as WorkflowNodeType,
        title: String(n.title || n.type).slice(0, 60),
        x: typeof n.x === "number" ? n.x : 40,
        y: typeof n.y === "number" ? n.y : 40,
        config: defaultNodeConfig(n.config as Partial<WorkflowNodeConfig>)
      }));

    const nodeIds = new Set(nodes.map((n) => n.id));
    const edges: WorkflowEdge[] = (Array.isArray(parsed.edges) ? parsed.edges : [])
      .filter((e) => e && nodeIds.has(e.sourceNodeId) && nodeIds.has(e.targetNodeId) && e.sourceNodeId !== e.targetNodeId)
      .map((e) => ({
        id: String(e.id || makeId("e")),
        sourceNodeId: String(e.sourceNodeId),
        sourcePort: String(e.sourcePort || "out"),
        targetNodeId: String(e.targetNodeId),
        targetPort: String(e.targetPort || "in")
      }));

    const missingConnectorHints: string[] = [];
    const normalizedNodes = nodes.map((node) => {
      if (node.type !== "MCP_CONNECTOR") return node;
      const byId = connectors.find((c) => c.id === node.config.connectorId);
      if (byId) return node;
      const byName = connectors.find(
        (c) => node.config.connectorNameHint && c.name.toLowerCase() === node.config.connectorNameHint.toLowerCase()
      );
      if (byName) return { ...node, config: { ...node.config, connectorId: byName.id } };
      const hint = node.config.connectorNameHint || node.title;
      if (!missingConnectorHints.includes(hint)) missingConnectorHints.push(hint);
      return { ...node, config: { ...node.config, connectorId: null, connectorNameHint: hint } };
    });

    const id = parsed.id && !existingIds.has(parsed.id) ? parsed.id : makeId("wf");
    return {
      workflow: {
        id,
        name: String(parsed.name).slice(0, 80),
        description: String(parsed.description || "").slice(0, 240),
        schemaVersion: 1,
        nodes: normalizedNodes,
        edges,
        viewport: {
          panX: typeof parsed.viewport?.panX === "number" ? parsed.viewport.panX : 0,
          panY: typeof parsed.viewport?.panY === "number" ? parsed.viewport.panY : 0,
          zoom: typeof parsed.viewport?.zoom === "number" ? Math.min(2, Math.max(0.5, parsed.viewport.zoom)) : 1
        },
        updatedAt: Date.now()
      },
      missingConnectorHints
    };
  } catch (err) {
    return {
      workflow: null,
      missingConnectorHints: [],
      error: `Could not parse workflow JSON: ${err instanceof Error ? err.message : "unknown error"}`
    };
  }
}

export function loadLocalWorkflows(): WorkflowDefinition[] {
  try {
    const raw = localStorage.getItem(WORKFLOWS_STORAGE_KEY);
    if (!raw) return createWorkflowTemplates();
    const parsed = JSON.parse(raw);
    if (Array.isArray(parsed) && parsed.length > 0) return parsed as WorkflowDefinition[];
  } catch {
    // ignore storage errors
  }
  return createWorkflowTemplates();
}

export function saveLocalWorkflows(workflows: WorkflowDefinition[]): void {
  try {
    localStorage.setItem(WORKFLOWS_STORAGE_KEY, JSON.stringify(workflows));
  } catch {
    // ignore quota errors
  }
}

export interface WebWorkflowCallbacks {
  runAiAgent: (node: WorkflowNode, resolvedPrompt: string, signal: AbortSignal) => Promise<string>;
  runWebSearch: (query: string, signal: AbortSignal) => Promise<string>;
  readWebpage: (url: string, signal: AbortSignal) => Promise<string>;
  saveToMemory: (title: string, category: string, content: string) => Promise<string>;
  invokeMcpConnector: (node: WorkflowNode, queryInput: string, signal: AbortSignal) => Promise<string>;
  playSfxAlert: (message: string) => string;
  speakTts: (text: string) => string;
  postToChat: (label: string, text: string) => Promise<void>;
  onStateUpdate: (state: WorkflowRunState) => void;
}

export async function runWorkflow(
  workflow: WorkflowDefinition,
  inputOverride: string,
  connectors: McpConnector[],
  signal: AbortSignal,
  callbacks: WebWorkflowCallbacks
): Promise<WorkflowRunState> {
  const validation = validateWorkflow(workflow, connectors);
  if (!validation.isValid) {
    const err = validation.errors.join(" ");
    const failed: WorkflowRunState = {
      workflowId: workflow.id,
      isRunning: false,
      activeNodeId: null,
      inputText: inputOverride,
      nodeResults: {},
      finalOutput: "",
      summaryError: err,
      announcementText: `Workflow cannot run. ${err}`
    };
    callbacks.onStateUpdate(failed);
    return failed;
  }

  const nodeById = new Map(workflow.nodes.map((n) => [n.id, n]));
  const incomingByTarget = new Map<string, WorkflowEdge[]>();
  workflow.edges.forEach((e) => {
    const arr = incomingByTarget.get(e.targetNodeId) ?? [];
    arr.push(e);
    incomingByTarget.set(e.targetNodeId, arr);
  });

  const condDecision = new Map<string, boolean>();
  const outputsByNodeId: Record<string, string> = {};
  const nodeResults: Record<string, WorkflowNodeResult> = {};
  workflow.nodes.forEach((n) => {
    nodeResults[n.id] = { nodeId: n.id, status: "IDLE", outputText: "", durationMs: 0, timestampMs: 0 };
  });

  let effectiveInput = inputOverride.trim();
  let lastOutput = effectiveInput;
  let finalOutput = "";
  let summaryError: string | undefined;

  const emit = (patch: Partial<WorkflowRunState>) => {
    const next: WorkflowRunState = {
      workflowId: workflow.id,
      isRunning: true,
      activeNodeId: null,
      inputText: effectiveInput,
      nodeResults: { ...nodeResults },
      finalOutput,
      summaryError,
      announcementText: "",
      ...patch
    };
    callbacks.onStateUpdate(next);
    return next;
  };

  emit({ announcementText: `Starting workflow ${workflow.name} (${validation.orderedNodeIds.length} nodes).` });

  for (const nodeId of validation.orderedNodeIds) {
    if (signal.aborted) {
      return emit({ isRunning: false, activeNodeId: null, announcementText: "Workflow run canceled." });
    }
    const node = nodeById.get(nodeId);
    if (!node) continue;

    const incoming = incomingByTarget.get(nodeId) ?? [];
    if (incoming.length > 0) {
      const hasActive = incoming.some((e) => {
        if (nodeResults[e.sourceNodeId]?.status !== "SUCCESS") return false;
        const d = condDecision.get(e.sourceNodeId);
        if (d !== undefined) {
          if (e.sourcePort === "true") return d;
          if (e.sourcePort === "false") return !d;
        }
        return true;
      });
      if (!hasActive) {
        nodeResults[node.id] = {
          nodeId: node.id,
          status: "SKIPPED",
          outputText: "Skipped (inactive branch or upstream error)",
          durationMs: 0,
          timestampMs: Date.now()
        };
        emit({ announcementText: `${node.title} skipped.` });
        continue;
      }
    }

    const start = Date.now();
    nodeResults[node.id] = { nodeId: node.id, status: "RUNNING", outputText: "", durationMs: 0, timestampMs: start };
    emit({ activeNodeId: node.id, announcementText: `Running ${node.type}: ${node.title}.` });

    const resolved = interpolateTemplate(node.config.promptTemplate, effectiveInput, lastOutput, outputsByNodeId);

    try {
      let text = "";
      if (node.type === "TRIGGER") {
        text = effectiveInput || node.config.promptTemplate.trim();
        effectiveInput = text;
      } else if (node.type === "AI_AGENT") {
        text = await callbacks.runAiAgent(node, resolved, signal);
      } else if (node.type === "TOOL_EVENT") {
        if (node.config.toolAction === "WEB_SEARCH") {
          text = await callbacks.runWebSearch(resolved || effectiveInput, signal);
        } else if (node.config.toolAction === "READ_WEBPAGE") {
          text = await callbacks.readWebpage(resolved || effectiveInput, signal);
        } else if (node.config.toolAction === "SAVE_MEMORY") {
          const title = interpolateTemplate(node.config.memoryTitle, effectiveInput, lastOutput, outputsByNodeId);
          text = await callbacks.saveToMemory(title, node.config.memoryCategory, resolved || lastOutput);
        } else if (node.config.toolAction === "PLAY_SFX") {
          text = callbacks.playSfxAlert(resolved);
        } else {
          text = callbacks.speakTts(resolved || lastOutput);
        }
      } else if (node.type === "MCP_CONNECTOR") {
        text = await callbacks.invokeMcpConnector(node, resolved || effectiveInput, signal);
      } else if (node.type === "CONDITION") {
        const src = resolved || lastOutput;
        const ok = evaluateCondition(node.config.conditionOperator, node.config.conditionValue, src);
        condDecision.set(node.id, ok);
        text = `${ok ? "TRUE" : "FALSE"} • ${src}`;
      } else {
        text = resolved || lastOutput;
        finalOutput = text;
        if (node.config.speakOutput) callbacks.speakTts(text);
        if (node.config.sendToChat) await callbacks.postToChat(node.title, text);
      }

      const durationMs = Math.max(1, Date.now() - start);
      outputsByNodeId[node.id] = text;
      if (node.type !== "CONDITION") lastOutput = text;
      if (node.type === "OUTPUT") finalOutput = text;

      nodeResults[node.id] = {
        nodeId: node.id,
        status: "SUCCESS",
        outputText: text,
        durationMs,
        timestampMs: Date.now()
      };
      emit({
        activeNodeId: null,
        finalOutput: finalOutput || lastOutput,
        announcementText: `${node.title} succeeded in ${durationMs}ms.`
      });
    } catch (err) {
      const durationMs = Math.max(1, Date.now() - start);
      const msg = err instanceof Error ? err.message : "Step failed";
      summaryError = `${node.title}: ${msg}`;
      nodeResults[node.id] = {
        nodeId: node.id,
        status: "ERROR",
        outputText: "",
        errorMessage: msg,
        durationMs,
        timestampMs: Date.now()
      };
      emit({
        activeNodeId: null,
        summaryError,
        announcementText: `Error in ${node.title}: ${msg}`
      });
    }
  }

  return emit({
    isRunning: false,
    activeNodeId: null,
    finalOutput: finalOutput || lastOutput,
    lastCompletedAtMs: Date.now(),
    announcementText: summaryError
      ? `Workflow ${workflow.name} finished with errors.`
      : `Workflow ${workflow.name} finished.`
  });
}
