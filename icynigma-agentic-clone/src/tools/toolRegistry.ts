import type { CanonicalToolSpec } from "../core/types";

/**
 * Single canonical source of truth for all autonomous agentic tools.
 * Compiled into both Mistral AI Agents JSON format and Firebase AI Logic
 * (`functionDeclarations`) format so both runtimes share identical capabilities.
 */
export const CANONICAL_TOOLS: CanonicalToolSpec[] = [
  {
    name: "memory_search",
    category: "memory",
    description: "Search the user's personal Vault memories by keyword or category. Returns pinned facts first.",
    parameters: {
      query: { type: "string", description: "Search keyword or phrase (leave empty to list recent memories)." },
      limit: { type: "integer", description: "Maximum number of facts to return (1..20)." }
    },
    required: []
  },
  {
    name: "memory_remember",
    category: "memory",
    description: "Save a durable fact or preference into the user's personal Vault memory.",
    parameters: {
      title: { type: "string", description: "Short label (1..120 chars)." },
      content: { type: "string", description: "Memory fact body text (1..4000 chars)." },
      category: {
        type: "string",
        description: "Memory category.",
        enum: ["Preference", "Profile", "Knowledge", "Vault"]
      },
      isPinned: { type: "boolean", description: "Pin this fact so it is prioritized in future turns." }
    },
    required: ["title", "content"]
  },
  {
    name: "memory_forget",
    category: "memory",
    description: "Delete a saved Vault memory fact by ID or matching title.",
    parameters: {
      idOrTitle: { type: "string", description: "Exact memory ID or case-insensitive title to delete." }
    },
    required: ["idOrTitle"]
  },
  {
    name: "template_list",
    category: "templates",
    description: "List saved reusable prompt templates, optionally filtered by category.",
    parameters: {
      category: {
        type: "string",
        description: "Optional category filter.",
        enum: ["Coding", "Writing", "Strategy", "Creative", "Custom"]
      }
    },
    required: []
  },
  {
    name: "template_save",
    category: "templates",
    description: "Save a new reusable prompt template to the user's library.",
    parameters: {
      title: { type: "string", description: "Template title (1..64 chars)." },
      category: {
        type: "string",
        description: "Template category.",
        enum: ["Coding", "Writing", "Strategy", "Creative", "Custom"]
      },
      content: { type: "string", description: "Template body with optional [placeholders]." }
    },
    required: ["title", "content"]
  },
  {
    name: "web_search",
    category: "web",
    description: "Search the live web for up-to-date information and return summarized results.",
    parameters: {
      query: { type: "string", description: "Concise web search query." }
    },
    required: ["query"]
  },
  {
    name: "web_read_page",
    category: "web",
    description: "Read and extract clean text from a public HTTP/HTTPS webpage URL.",
    parameters: {
      url: { type: "string", description: "Public http:// or https:// URL to fetch." }
    },
    required: ["url"]
  },
  {
    name: "mcp_discover",
    category: "mcp",
    description: "Discover available tools on a configured MCP HTTP JSON-RPC 2.0 or REST connector.",
    parameters: {
      connectorNameOrUrl: { type: "string", description: "Connector name or endpoint URL." }
    },
    required: ["connectorNameOrUrl"]
  },
  {
    name: "mcp_invoke",
    category: "mcp",
    description: "Invoke a tool on an enabled MCP HTTP JSON-RPC 2.0 or REST connector.",
    parameters: {
      connectorName: { type: "string", description: "Configured connector name (or leave blank for first enabled)." },
      toolName: { type: "string", description: "Tool name to execute." },
      query: { type: "string", description: "Input query payload for the remote tool." }
    },
    required: ["query"]
  },
  {
    name: "voice_speak_aloud",
    category: "voice",
    description: "Speak a short message aloud using the user's configured speech synthesis rate, pitch, and voice.",
    parameters: {
      text: { type: "string", description: "Plain text to speak aloud (max 500 chars)." }
    },
    required: ["text"]
  },
  {
    name: "voice_update_settings",
    category: "voice",
    description: "Adjust speech synthesis rate (0.6..2.0), pitch (0.7..1.4), or auto-speak toggle.",
    parameters: {
      rate: { type: "number", description: "Speech rate multiplier between 0.6 and 2.0." },
      pitch: { type: "number", description: "Speech pitch multiplier between 0.7 and 1.4." },
      autoSpeak: { type: "boolean", description: "Enable or disable automatic speech playback." }
    },
    required: []
  }
];

export interface MistralToolDefinition {
  type: "function";
  function: {
    name: string;
    description: string;
    parameters: {
      type: "object";
      properties: Record<string, { type: string; description: string; enum?: string[] }>;
      required: string[];
    };
  };
}

export interface FirebaseFunctionDeclaration {
  name: string;
  description: string;
  parameters: {
    type: "OBJECT";
    properties: Record<string, { type: string; description: string; enum?: string[] }>;
    required: string[];
  };
}

export function compileToolsForMistral(
  tools: CanonicalToolSpec[] = CANONICAL_TOOLS
): MistralToolDefinition[] {
  return tools.map((t) => ({
    type: "function",
    function: {
      name: t.name,
      description: t.description,
      parameters: {
        type: "object",
        properties: Object.fromEntries(
          Object.entries(t.parameters).map(([k, v]) => [
            k,
            v.enum ? { type: v.type, description: v.description, enum: v.enum } : { type: v.type, description: v.description }
          ])
        ),
        required: [...t.required]
      }
    }
  }));
}

export function compileToolsForFirebaseAi(
  tools: CanonicalToolSpec[] = CANONICAL_TOOLS
): FirebaseFunctionDeclaration[] {
  const mapType = (t: string): string => {
    switch (t) {
      case "integer": return "INTEGER";
      case "number": return "NUMBER";
      case "boolean": return "BOOLEAN";
      default: return "STRING";
    }
  };
  return tools.map((t) => ({
    name: t.name,
    description: t.description,
    parameters: {
      type: "OBJECT",
      properties: Object.fromEntries(
        Object.entries(t.parameters).map(([k, v]) => [
          k,
          v.enum
            ? { type: mapType(v.type), description: v.description, enum: v.enum }
            : { type: mapType(v.type), description: v.description }
        ])
      ),
      required: [...t.required]
    }
  }));
}
