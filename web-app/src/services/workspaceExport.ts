import type {
  AiSessionMemory,
  AppPreferences,
  ChatMessage,
  ChatThread,
  CustomCrewPersona,
  McpConnector,
  MemoryFact
} from "../types/models";

export interface WorkspaceExportInput {
  accountHandle: string;
  threads: ChatThread[];
  messagesByThread: Record<number, ChatMessage[]>;
  memoryFacts: MemoryFact[];
  sessionMemories: AiSessionMemory[];
  mcpConnectors: McpConnector[];
  customPersonas: CustomCrewPersona[];
  prefs: AppPreferences;
  appVersion?: string;
  exportedAtIso?: string;
}

function redactSecret(raw?: string): string {
  return raw && raw.trim().length > 0 ? "[REDACTED]" : "";
}

export function suggestedWorkspaceExportFilename(date = new Date()): string {
  const yyyy = date.getUTCFullYear();
  const mm = String(date.getUTCMonth() + 1).padStart(2, "0");
  const dd = String(date.getUTCDate()).padStart(2, "0");
  return `icynigma-workspace-backup-${yyyy}-${mm}-${dd}.json`;
}

/**
 * Builds a complete, share-safe JSON export payload with all API keys redacted.
 */
export function buildWorkspaceExportPayload(input: WorkspaceExportInput) {
  let messagesCount = 0;
  const threads = input.threads.map((thread) => {
    const msgs = input.messagesByThread[thread.id] ?? [];
    messagesCount += msgs.length;
    return {
      id: thread.id,
      title: thread.title,
      accountHandle: thread.accountHandle ?? input.accountHandle,
      updatedAt: thread.updatedAt,
      messages: msgs.map((m) => ({
        id: m.id,
        role: m.role,
        content: m.content,
        providerTag: m.providerTag ?? null,
        toolTrace: m.toolTrace ?? null,
        createdAt: m.createdAt
      }))
    };
  });

  const p = input.prefs;
  return {
    schemaVersion: 1,
    platform: "web",
    appName: "Icynigma.ai",
    appVersion: input.appVersion ?? "1.2.3",
    exportedAt: input.exportedAtIso ?? new Date().toISOString(),
    accountHandle: input.accountHandle,
    secretsRedacted: true,
    summary: {
      threadsCount: threads.length,
      messagesCount,
      memoryFactsCount: input.memoryFacts.length,
      sessionMemoriesCount: input.sessionMemories.length,
      customPersonasCount: input.customPersonas.length,
      mcpConnectorsCount: input.mcpConnectors.length
    },
    threads,
    memoryFacts: input.memoryFacts,
    sessionMemories: input.sessionMemories,
    customCrewPersonas: input.customPersonas,
    mcpConnectors: input.mcpConnectors,
    settings: {
      themePresetId: p.themePresetId,
      selectedModelId: p.selectedModelId,
      fallbackOllamaModel: p.fallbackOllamaModel,
      preferredCloudModel: p.preferredCloudModel,
      ollamaAutoConnect: p.ollamaAutoConnect,
      ollamaBaseUrl: p.ollamaBaseUrl,
      geminiFallbackEnabled: p.geminiFallbackEnabled,
      webSearchEnabled: p.webSearchEnabled,
      voiceAutoSpeak: p.voiceAutoSpeak,
      chatAutoSpeak: p.chatAutoSpeak,
      liveSubtitlesEnabled: p.liveSubtitlesEnabled,
      torRoutingEnabled: p.torRoutingEnabled,
      torSocksPort: p.torSocksPort,
      ttsSpeechRate: p.ttsSpeechRate,
      ttsPitch: p.ttsPitch,
      ttsVolume: p.ttsVolume,
      ttsVoiceURI: p.ttsVoiceURI,
      soundEffectsEnabled: p.soundEffectsEnabled,
      sfxMasterVolume: p.sfxMasterVolume,
      sfxSendMessageEnabled: p.sfxSendMessageEnabled,
      sfxToolEventsEnabled: p.sfxToolEventsEnabled,
      sfxRouteSwitchEnabled: p.sfxRouteSwitchEnabled,
      activeCustomPersonaId: p.activeCustomPersonaId,
      activeUniversalProvider: p.activeUniversalProvider,
      customApiBaseUrl: p.customApiBaseUrl,
      customApiModel: p.customApiModel,
      apiKeysRedacted: {
        openRouterApiKey: redactSecret(p.openRouterApiKey),
        groqApiKey: redactSecret(p.groqApiKey),
        googleAiStudioApiKey: redactSecret(p.googleAiStudioApiKey),
        openAiApiKey: redactSecret(p.openAiApiKey),
        claudeApiKey: redactSecret(p.claudeApiKey),
        openCodeApiKey: redactSecret(p.openCodeApiKey),
        mistralApiKey: redactSecret(p.mistralApiKey),
        deepSeekApiKey: redactSecret(p.deepSeekApiKey),
        huggingFaceApiKey: redactSecret(p.huggingFaceApiKey),
        customApiKey: redactSecret(p.customApiKey)
      }
    }
  };
}

export function downloadWorkspaceJson(input: WorkspaceExportInput): { filename: string; bytes: number } {
  const payload = buildWorkspaceExportPayload(input);
  const serialized = JSON.stringify(payload, null, 2);
  const filename = suggestedWorkspaceExportFilename();
  const blob = new Blob([serialized], { type: "application/json;charset=utf-8" });
  const url = URL.createObjectURL(blob);
  const link = document.createElement("a");
  link.href = url;
  link.download = filename;
  link.rel = "noopener";
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  window.setTimeout(() => URL.revokeObjectURL(url), 1000);
  return { filename, bytes: blob.size };
}
