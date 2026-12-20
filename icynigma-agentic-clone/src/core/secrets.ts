import type { SecretSlotStatus } from "./types";

const PLACEHOLDER_PREFIXES = ["your_", "replace_", "changeme", "example_", "<"];
const PLACEHOLDER_EXACT = new Set([
  "",
  "placeholder",
  "none",
  "null",
  "undefined",
  "changeme",
  "replace_me",
  "todo",
  "n/a"
]);

/**
 * Strips whitespace and rejects template placeholders so unconfigured keys
 * never trigger failed authenticated HTTP requests.
 */
export function sanitizeSecret(raw?: string | null): string {
  const trimmed = (raw ?? "").trim();
  if (!trimmed) return "";
  const lower = trimmed.toLowerCase();
  if (
    PLACEHOLDER_EXACT.has(lower) ||
    lower.endsWith("_default_value") ||
    PLACEHOLDER_PREFIXES.some((p) => lower.startsWith(p))
  ) {
    return "";
  }
  return trimmed;
}

/**
 * Reads an env variable cleanly in both Node CLI (`process.env`) and browser Vite (`import.meta.env`).
 */
export function readEnvValue(key: string): string {
  try {
    const meta = (import.meta as unknown as { env?: Record<string, string | undefined> })?.env;
    if (meta && typeof meta[key] === "string") {
      return meta[key] ?? "";
    }
    if (meta && typeof meta[`VITE_${key}`] === "string") {
      return meta[`VITE_${key}`] ?? "";
    }
  } catch {
    // ignore outside Vite
  }
  try {
    const proc = (globalThis as unknown as { process?: { env?: Record<string, string | undefined> } })?.process;
    if (proc?.env && typeof proc.env[key] === "string") {
      return proc.env[key] ?? "";
    }
  } catch {
    // ignore outside Node
  }
  return "";
}

export interface ResolvedRuntimeSecrets {
  mistralApiKey: string;
  mistralDefaultModel: string;
  firebaseProjectId: string;
  firebaseAppId: string;
  firebaseApiKey: string;
  firebaseAuthDomain: string;
  firebaseDatabaseId: string;
  firebasePrimaryModel: string;
  firebaseFastModel: string;
  recaptchaSiteKey: string;
  customBaseUrl: string;
  customApiKey: string;
  ollamaHost: string;
}

export function resolveRuntimeSecrets(
  overrideEnv?: Record<string, string | undefined>
): ResolvedRuntimeSecrets {
  const get = (k: string) => overrideEnv?.[k] ?? readEnvValue(k);
  return {
    mistralApiKey: sanitizeSecret(get("MISTRAL_API_KEY")),
    mistralDefaultModel: sanitizeSecret(get("VITE_MISTRAL_DEFAULT_MODEL")) || "mistral-small-latest",
    firebaseProjectId: sanitizeSecret(get("VITE_FIREBASE_PROJECT_ID")),
    firebaseAppId: sanitizeSecret(get("VITE_FIREBASE_APP_ID")),
    firebaseApiKey: sanitizeSecret(get("VITE_FIREBASE_API_KEY")),
    firebaseAuthDomain: sanitizeSecret(get("VITE_FIREBASE_AUTH_DOMAIN")),
    firebaseDatabaseId:
      sanitizeSecret(get("VITE_FIREBASE_DATABASE_ID")) ||
      "ai-studio-android-icynigma-5fa2f3de-bb13-449b-b5d8-78eb7a6c07a1",
    firebasePrimaryModel: sanitizeSecret(get("VITE_FIREBASE_AI_PRIMARY_MODEL")) || "gemini-4-hydrogen",
    firebaseFastModel: sanitizeSecret(get("VITE_FIREBASE_AI_FAST_MODEL")) || "gemini-3.5-flash-lite",
    recaptchaSiteKey: sanitizeSecret(get("VITE_RECAPTCHA_ENTERPRISE_SITE_KEY")),
    customBaseUrl: sanitizeSecret(get("CUSTOM_API_BASE_URL")) || "https://api.openai.com/v1",
    customApiKey: sanitizeSecret(get("CUSTOM_API_KEY")),
    ollamaHost: sanitizeSecret(get("OLLAMA_SHARED_HOST")) || "http://localhost:11434"
  };
}

/**
 * Returns ONLY boolean/enum readiness flags — never raw secret strings —
 * so the Settings panel can show connection health safely.
 */
export function getSecretsReadiness(
  overrideEnv?: Record<string, string | undefined>
): SecretSlotStatus[] {
  const get = (k: string) => overrideEnv?.[k] ?? readEnvValue(k);
  const classify = (raw: string): "configured" | "placeholder" | "missing" => {
    const trimmed = raw.trim();
    if (!trimmed) return "missing";
    return sanitizeSecret(trimmed) ? "configured" : "placeholder";
  };

  const optionalSlots: Array<[string, string, string]> = [
    ["GOOGLE_AI_STUDIO_API_KEY", "Google AI Studio", "Optional direct Gemini REST fallback"],
    ["OPENAI_API_KEY", "OpenAI / ChatGPT", "Optional GPT-4o worker provider"],
    ["CLAUDE_API_KEY", "Anthropic Claude", "Optional Claude reasoning provider"],
    ["OPENCODE_API_KEY", "Open Code", "Optional coding gateway"],
    ["DEEPSEEK_API_KEY", "DeepSeek", "Optional DeepSeek V3 / R1 provider"],
    ["HUGGINGFACE_API_KEY", "Hugging Face", "Optional inference router"],
    ["OPENROUTER_API_KEY", "OpenRouter", "Optional 200+ worker gateway"],
    ["GROQ_API_KEY", "Groq", "Optional ultra-fast LPU inference"],
    ["CUSTOM_API_KEY", "Custom Endpoint Key", "Optional custom OpenAI-compatible URL"]
  ];

  const hasFirebaseClient = Boolean(
    sanitizeSecret(get("VITE_FIREBASE_PROJECT_ID")) &&
      sanitizeSecret(get("VITE_FIREBASE_API_KEY"))
  );

  return [
    {
      key: "MISTRAL_API_KEY",
      label: "Mistral AI Agents Key",
      group: "Mistral",
      status: classify(get("MISTRAL_API_KEY")),
      requiredFor: "Mistral /v1/agents & /v1/conversations"
    },
    {
      key: "FIREBASE_AI_LOGIC_APP_CHECK",
      label: "Firebase AI Logic (App Check)",
      group: "Firebase",
      status: hasFirebaseClient ? "app_check_ready" : "placeholder",
      requiredFor: "Gemini 4 Hydrogen & 3.5 Flash Lite (No GEMINI_API_KEY needed)"
    },
    {
      key: "VITE_FIREBASE_PROJECT_ID",
      label: "Firebase Project ID",
      group: "Firebase",
      status: classify(get("VITE_FIREBASE_PROJECT_ID")),
      requiredFor: "Owner-isolated Firestore sync & restore"
    },
    {
      key: "VITE_RECAPTCHA_ENTERPRISE_SITE_KEY",
      label: "reCAPTCHA Enterprise Site Key",
      group: "Firebase",
      status: classify(get("VITE_RECAPTCHA_ENTERPRISE_SITE_KEY")),
      requiredFor: "Production App Check attestation"
    },
    ...optionalSlots.map(([key, label, requiredFor]) => ({
      key,
      label,
      group: "Optional Provider" as const,
      status: classify(get(key)),
      requiredFor
    })),
    {
      key: "OLLAMA_SHARED_HOST",
      label: "Local / Shared Ollama Host",
      group: "Local",
      status: classify(get("OLLAMA_SHARED_HOST")),
      requiredFor: "Optional local model discovery"
    }
  ];
}

/**
 * Redacts potential secret-like tokens before writing diagnostics or traces.
 */
export function maskDiagnostic(text: string): string {
  return text
    .replace(/Bearer\s+[A-Za-z0-9._\-+/=]+/gi, "Bearer [REDACTED]")
    .replace(/sk-[A-Za-z0-9_\-]{12,}/g, "[REDACTED_KEY]")
    .replace(/AIza[0-9A-Za-z_\-]{20,}/g, "[REDACTED_KEY]")
    .replace(/([?&]key=)[^&\s]+/gi, "$1[REDACTED]");
}
