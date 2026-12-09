# ICYNIGMA.AI — Native Android Agent APK

A native Kotlin and Jetpack Compose AI agent application built from scratch to unify hybrid local-to-cloud model routing (`Ollama` primary with automatic `Gemini` fallback), local IME account gating and persistent memory, an interactive `NIGMA-01` Live Voice mode, multimodal Vision input, live 2026 web search, and HTTP MCP/REST connectors inside an Obsidian Cyber-Minimalism interface.

---

## User Review & Critical Decisions

> [!IMPORTANT]
> All architectural and integration choices from our setup interview are locked in below. Approving this plan authorizes provisioning Firebase AI Logic (`ai_logic`) for the Gemini cloud fallback before generating the Android source code.

*   **Confirmed Decision 1 — Hybrid AI Routing**: Boot directly onto `inomokgoko/icynigma.ai` via local or remote Ollama (`http://127.0.0.1:11434`), automatically fail over to `qwen2.5` on Ollama, and seamlessly fall back to **Gemini (`gemini-3.8-flash`) via Firebase AI Logic** when Ollama is unreachable—plus a local `.gguf` catalog for offline model tracking.
*   **Confirmed Decision 2 — Local IME Account & Room Persistence**: Store IME Account profiles, the 8-avatar selection, persistent cross-session memory facts, conversation threads, and MCP/connector configurations in a **local Room database** and DataStore Preferences.
*   **Confirmed Decision 3 — Voice & Live Avatar Pipeline**: Power the `NIGMA-01` Live Mode out of the box using **Android `SpeechRecognizer` and `TextToSpeech`**, with an **optional ElevenLabs API key** setting in-app for neural voice synthesis.
*   **Confirmed Decision 4 — Web Search, MCP & Automation Connectors**: Enable real-time web research (DuckDuckGo + Jina Reader), **HTTP/SSE MCP server discovery & tool execution**, custom **REST webhook connectors**, and an app-scoped **Rogue-Core file CRUD workspace** with strict path-traversal sandboxing.
*   **Platform & Policy Guardrails**: Use the zero-permission Android Photo Picker (`PickVisualMedia`) instead of broad storage permissions, configure `network_security_config` for `127.0.0.1` / `localhost` cleartext Ollama communication, and wire Firebase App Check in `MainActivity` for reliable Gemini fallback calls.

---

## 1. Overview & Core Concept

*   **What It Does**: **ICYNIGMA.AI** is an Obsidian Cyber-Minimalism Android AI workstation featuring multi-turn streaming chat, multimodal camera/photo vision Q&A, real-time `NIGMA-01` voice conversation, a live Ollama + local GGUF + Gemini model manager, a persistent cross-session memory vault (grounded in November 2026 and Iconic Media Entertainment / `[R.I]` Rogue Intelligence context), and a live MCP/web-tool execution hub.
*   **Target Audience / Persona**: Creators, mobile developers, and IME community members running local Ollama instances (e.g., Termux or LAN nodes) who also want zero-friction cloud Gemini resilience, voice interaction, and extensible tool connectors on Android phones and tablets.
*   **Key Value**: Eliminates dead-end local AI setups—users get full local privacy and custom `inomokgoko/*` Ollama model control when their node is online, automatic Gemini cloud continuity on the move, and strict Guest vs. IME Account feature boundaries.

---

## 2. User Experience & Visual Design

### Key User Flows
1.  **Zero-State & Guest Mode**: Launches immediately into the **Chat** workspace (`#07080B` canvas) displaying the active routing badge (`Ollama: inomokgoko/icynigma.ai` or `Fallback: Gemini 3.8 Flash`), starter R.I prompts, and a live `X / 7,000` character counter. Guests can chat freely within the 7,000-character cap; tapping locked actions (File/Vision Upload, Live Voice `NIGMA-01`) opens a clean **IME Account Sign-In** sheet.
2.  **IME Account Unlock & Avatar Identity**: Users sign in or create a local IME Account profile (`inomokgoko` or custom handle), unlock unlimited prompt length, Vision/File uploads, persistent memory, and select one of **8 bespoke cyber-illustrated avatars** (4 Male, 4 Female).
3.  **Multimodal Chat & Tool Execution**: Signed-in users attach photos via the Android Photo Picker or CameraX capture, pick workspace documents via Storage Access Framework, invoke live web search (`@web` or toggle), or trigger Rogue-Core file CRUD and connected HTTP MCP tools directly inside chat with streaming output and source/tool badges.
4.  **`NIGMA-01` Live Voice Mode**: Dedicated full-screen stage featuring the reactive `NIGMA-01` obsidian-ceramic bust avatar, smoked-glass visor with expressive animated LED eyes, three orbiting fractured-hexagon shards, and a live audio-reactive waveform driven by `SpeechRecognizer` input and Android TTS / ElevenLabs playback across `Idle`, `Listening`, `Thinking`, and `Speaking` states.
5.  **Models, Memory & Settings / MCP Hub**:
    *   **Models**: Scans `/api/tags` on the configured Ollama endpoint (`http://127.0.0.1:11434` by default), lists `inomokgoko/icynigma.ai`, `inomokgoko/icynigma-ri:beta`, `inomokgoko/icynigma-ri-vision:beta`, `inomokgoko/icynigma-ri-coder:beta`, `qwen2.5:latest`, local `.gguf` entries, and Gemini fallback controls.
    *   **Memory**: Displays and edits persistent Room-backed Memory Facts, pre-seeded 2026 / IME / `[R.I]` knowledge entries, and the sandboxed Rogue-Core workspace file browser.
    *   **Settings & Connectors**: Manages Ollama host URL, optional ElevenLabs API key & voice ID, HTTP/SSE MCP server endpoints (discover tools, toggle active state, test health), REST webhooks, and IME profile switching.

### Visual Identity & Theme
*   **Aesthetic Direction**: **Obsidian Cyber-Minimalism** — razor-sharp dark telemetry surfaces, asymmetric layered cards, crisp 1dp luminous borders, and zero cluttered gray Material defaults.
*   **Color Palette & Tokens**:
    *   Canvas Background: `#07080B` (Abyssal Obsidian)
    *   Elevated Surface / Cards: `#11131A` (Graphite Alloy) & `#181B26` (Elevated Slate)
    *   Primary Accent: `#00F0FF` (Cryo-Ice Cyan)
    *   Secondary / Rogue Gradient: `#FF2A6D` (Neon Crimson) → `#7000FF` (Ultraviolet Core)
    *   Text Hierarchy: `#F4F6FB` (Primary), `#9AA3B8` (Secondary), `#5C6478` (Muted)
*   **Typography & Hierarchy**: Bundled local Google Fonts via `font-util` — **Space Grotesk** for display titles and `NIGMA-01` status headers, **Inter** for clean chat/body copy, and **JetBrains Mono** for model tags, character counters, tool JSON payloads, and code blocks.
*   **Custom Brand Assets & 8 Avatars**:
    *   Custom **fractured-hexagon Icynigma.ai** adaptive launcher icon and in-app vector mark.
    *   **8 Cyber-Illustrated Vector/Canvas Portraits** (4 Male: *Astral Susanoo*, *Xenon Sovereign*, *Chronos Arcanist*, *Valkyrie-09 Commander*; 4 Female: *Amaterasu Nova*, *Nebula Empress*, *Seraphim Susanoo*, *Aether Oracle*).
*   **Adaptive Layout & Motion**:
    *   Bottom `NavigationBar` on Compact screens (`Chat`, `Live`, `Models`, `Memory`, `Settings`), transitioning to a side `NavigationRail` and max-width constrained panes on Medium/Expanded tablet and foldable screens.
    *   All interactive controls enforce `48.dp` minimum touch targets, Material ripples, spring animations (`spring()`), and zero dead or placeholder buttons.

---

## 3. Key Product Decisions & Trade-Offs

*   **Decision 1 — Resilient 3-Tier AI Routing (`Ollama` -> `qwen2.5` -> `Gemini 3.8 Flash`)**:
    *   *Chosen Approach*: Attempt the selected Ollama model (`inomokgoko/icynigma.ai`) with a fast connection timeout; if that model is missing, fall back to `qwen2.5` on Ollama; if the Ollama daemon is offline, route seamlessly to Firebase AI Logic (`gemini-3.8-flash`) with a clear UI status pill.
    *   *Why*: Guarantees the app never hangs or fails on mobile devices when Termux/LAN Ollama is stopped, while honoring `inomokgoko/icynigma.ai` whenever Ollama is running.
    *   *Alternatives Considered*: Ollama-only networking (would leave mobile users stranded offline from a local server).
*   **Decision 2 — Local Room Database + DataStore Over Cloud Firestore**:
    *   *Chosen Approach*: Persist IME account profiles, chat threads, memory facts, GGUF metadata, and MCP connector configs locally via Room + DataStore.
    *   *Why*: Matches user preference for zero-cloud account storage and works completely offline without requiring Google Sign-In provisioning.
    *   *Alternatives Considered*: Firebase Auth + Firestore cloud sync.
*   **Decision 3 — Play-Compliant Permissions & Cleartext Localhost Security**:
    *   *Chosen Approach*: Use Android Photo Picker (`PickVisualMedia`) and Storage Access Framework (`OpenDocument`) with zero storage permissions; request `RECORD_AUDIO` and `CAMERA` strictly at runtime when entering Voice/Camera flows; restrict cleartext HTTP to `127.0.0.1` and `localhost` via `network_security_config.xml` (while allowing user-entered LAN IPs if configured).
    *   *Why*: Complies with Google Play Developer Program policies while supporting local Termux Ollama (`http://127.0.0.1:11434`).
*   **Decision 4 — Sandboxed Rogue-Core Workspace CRUD**:
    *   *Chosen Approach*: Implement `create`, `read`, `update`, `delete`, and `list` operations in Kotlin inside `context.filesDir/rogue_workspace` with canonical path verification blocking `..` traversal.
    *   *Why*: Delivers real, safe file automation on Android without risking arbitrary filesystem access or Dynamic Code Loading violations.

---

## 4. Technical Architecture & Data Strategy *(Technical Reference)*

```
┌─────────────────────────────────────────────────────────────────────────┐
│                         Jetpack Compose UI Layer                        │
│  ┌──────────┐  ┌────────────┐  ┌──────────┐  ┌──────────┐  ┌─────────┐  │
│  │   Chat   │  │ NIGMA-01   │  │  Models  │  │  Memory  │  │Settings │  │
│  │  Screen  │  │ Live Stage │  │  Manager │  │ & Files  │  │ & MCP   │  │
│  └────┬─────┘  └─────┬──────┘  └────┬─────┘  └────┬─────┘  └────┬────┘  │
└───────┼──────────────┼──────────────┼─────────────┼─────────────┼───────┘
        └──────────────┴──────────────┼─────────────┴─────────────┘
                                      ▼
┌─────────────────────────────────────────────────────────────────────────┐
│                       MVVM State & Gating Layer                         │
│        AppViewModel (StateFlow<AppUiState>, Guest vs IME Gate)          │
└───────┬─────────────────────────────┬───────────────────────────┬───────┘
        │                             │                           │
        ▼                             ▼                           ▼
┌───────────────────┐     ┌───────────────────────┐   ┌───────────────────┐
│  Hybrid AI Router │     │ Voice & Vision Bridge │   │   Tools & Data    │
│ • Ollama Client   │     │ • SpeechRecognizer    │   │ • Room DB (Chats, │
│   (inomokgoko/*,  │     │ • Android TextToSpeech│   │   Memory, IME,    │
│    qwen2.5)       │     │ • ElevenLabs REST TTS │   │   MCP, GGUF)      │
│ • Gemini Fallback │     │ • Photo Picker / Cam  │   │ • Web Search +    │
│   (Firebase.ai +  │     │ • NIGMA-01 Audio Sync │   │   Jina Reader     │
│    App Check)     │     └───────────────────────┘   │ • HTTP/SSE MCP &  │
│ • GGUF Registry   │                                 │   Rogue CRUD      │
└───────────────────┘                                 └───────────────────┘
```

### Data Model & State
*   **IME Account Profile (`ImeAccountEntity`)**: `id`, `handle`, `displayName`, `avatarId` (1–8), `isSignedIn`, `createdAt`.
*   **Chat Sessions & Messages (`ChatThreadEntity`, `ChatMessageEntity`)**: Thread metadata, active model tag, message role (`user`, `assistant`, `tool`), text content, optional image URI/thumbnail reference, active provider badge (`Ollama`, `qwen2.5 Fallback`, `Gemini Cloud`), and tool execution trace.
*   **Persistent Memory & Knowledge (`MemoryFactEntity`)**: `id`, `category` (`Profile`, `2026 Context`, `R.I System`, `User Memory`), `title`, `content`, `isPinned`, `updatedAt` — automatically injected into the system prompt for signed-in IME users.
*   **Models & Connectors (`GgufModelEntity`, `McpConnectorEntity`)**: Local `.gguf` file descriptors (`name`, `uri`, `sizeBytes`, `quantization`), plus HTTP/SSE MCP and REST connector records (`name`, `endpointUrl`, `type`, `isEnabled`, `discoveredToolsJson`, `lastStatus`).

### Interactive Component & State Mapping
*   **Guest Gate Middleware (ViewModel + UI)**: Enforces `maxGuestChars = 7000` on composer input changes and submission; intercepts Photo Picker, Camera, Document Attach, and `NIGMA-01` Live triggers when `imeAccount == null`, presenting the IME Sign-In modal instead of silently failing.
*   **Hybrid Routing Pipeline**: Injects November 2026 temporal anchor, `[R.I]` / IME system identity, active Memory facts, and optional Live Web Search / MCP tool outputs before streaming tokens from Ollama (`/api/chat`) or falling back to `Firebase.ai.generativeModel("gemini-3.8-flash").generateContentStream(...)`.
*   **`NIGMA-01` Live Loop**: Cycles `Idle` -> `Listening` (`SpeechRecognizer` partial RMS level animates visor/waveform) -> `Thinking` (orbiting shards accelerate during AI inference) -> `Speaking` (Android TTS utterance progress or ElevenLabs MP3 playback drives reactive mouth/waveform bars), with one-tap barge-in/stop control.
*   **MCP & Web Tool Runner**: Parses user tool intents or explicit quick-action triggers (`Web Search`, `Read URL`, `MCP Tool`, `Rogue File CRUD`), executes async HTTP/file operations on `Dispatchers.IO`, records structured output cards in chat, and surfaces clear inline error/retry states on failure.
