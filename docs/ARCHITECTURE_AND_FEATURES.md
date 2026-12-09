# Icynigma.ai Architecture & Complete Feature Reference

## 1. System Overview & Module Map

```
┌────────────────────────────────────────────────────────────────────────────┐
│                        MainActivity (Edge-to-Edge)                         │
│   IcynigmaTheme (4 Liquid Glass 3D Presets + LocalIcynigmaGlassTokens)     │
│   Schedules WorkManager DataSyncWorker (15m periodic + event triggers)     │
└───────────────────────────────────┬────────────────────────────────────────┘
                                    │ NavHost (7 Destinations)
        ┌───────────────────────────┴───────────────────────────┐
        ▼                                                       ▼
┌───────────────────────────────┐               ┌────────────────────────────┐
│     5 Primary Main Tabs       │               │     Side Modules (Pop-In)  │
├───────────────────────────────┤               ├────────────────────────────┤
│ 1. Chat (Switchboard + Tools) │◄── /control ──┤ ControlRoom (Open-Jarvis)  │
│ 2. Live (NIGMA-01 & Duplex)   │               │  - AccessibilityService    │
│ 3. Models (Ollama/Cloud/Loci) │               │  - Fallback Simulator      │
│ 4. Memory (Vault & Sessions)  │◄── /codereddit┤  - AgentActionEngine       │
│ 5. Settings (Themes/MCP/Keys) │               │ CodeReddit (IDE Browser)   │
└───────────────┬───────────────┘               └──────────────┬─────────────┘
                │                                              │
                ▼                                              ▼
┌───────────────────────────────┐               ┌────────────────────────────┐
│  IcynigmaDatabase (Room v3)   │◄── WorkMgr ──►│ ControlRoomGraphDatabase   │
│  - memory_facts (The Vault)   │  DataSync     │  - graph_nodes             │
│  - ai_session_memories        │  Worker +     │  - graph_edges             │
│  - chat_threads / messages    │  GraphifyData │  - automation_tasks        │
│  - ime_accounts / prefs       │  Synchronizer │  - screen_snapshots        │
│  - gguf_models / mcp          │ (Idempotent)  │                            │
└───────────────────────────────┘               └────────────────────────────┘
```

---

## 2. Build Stack & Dependencies

- **AGP**: `9.1.1` | **Kotlin**: `2.4.21` | **KSP**: `2.3.5`
- **SDK**: `minSdk = 24`, `compileSdk = 36`, `targetSdk = 36`, Java `11`
- **UI**: Jetpack Compose BOM `2024.09.00`, Material 3, Navigation Compose `2.8.9`, Coil `2.7.0`
- **Persistence & Background Work**:
  - `androidx.room` `2.7.0` (`room-runtime`, `room-ktx`, KSP `room-compiler`)
  - `androidx.datastore:datastore-preferences:1.1.7`
  - `androidx.work:work-runtime-ktx:2.12.0` (`work-testing:2.12.0` for Robolectric)
- **AI, Cloud & Hardware**:
  - Firebase BoM `35.1.0` (`firebase-ai`, `firebase-appcheck-debug`, `firebase-appcheck-recaptcha`)
  - OkHttp `4.10.0`
  - CameraX `1.5.0` (`camera-core`, `camera-camera2`, `camera-lifecycle`, `camera-view`)
  - Android `SpeechRecognizer` & `TextToSpeech` + optional ElevenLabs HTTP synthesis
- **Testing**: JUnit `4.13.2`, Robolectric `4.16.1` (offline SDK 36 artifact support in `app/build.gradle.kts`), Compose UI Test (`androidx-compose-ui-test-junit4`), `kotlinx-coroutines-test` `1.10.2`.

---

## 3. Core 5-Tab Workspace (`com.example.ui`)

### 3.1 Chat Tab & Switchboard (`ChatScreen`, `AppViewModel`, `HybridAiRouter`)
- **Guest & IME Accounts**: Unlimited signed-in threads via local `ImeAccountEntity` profiles + 8 Cyber Avatars; guest session enforces `IcynigmaDefaults.MAX_GUEST_CHARS` (`7000`).
- **5-Mind [R.I] Crew (`FrostbiteCrew.kt`)**:
  - **THE ORACLE** (`inomokgoko/icynigma.ai`) — deep synthesis & architectural reasoning
  - **THE ROGUE** (`inomokgoko/icynigma-ri`) — fast execution & everyday assistant
  - **THE FORGE** (`inomokgoko/icynigma-ri-coder`) — code & Gradle engineering
  - **THE EYE** (`inomokgoko/icynigma-ri-vision`) — image, attachment & CameraX visual analysis
  - **THE PULSE** (`inomokgoko/icynigma-ri-pulse`) — ultra-fast conversational response
  - Sticky auto-routing or manual lock via pills or slash commands (`/oracle`, `/rogue`, `/forge`, `/eye`, `/pulse`, `/auto`).
  - `/council <prompt>` runs multi-mind deliberation and synthesizes disagreements.
- **Slash Commands**:
  - `/control <task>` — Executes a ControlRoom automation plan directly from Chat and prints step telemetry.
  - `/controlroom` — Opens the ControlRoom side screen.
  - `/codereddit` — Opens the CodeReddit IDE side screen.
  - `/bpm <value>`, `/key <root/mode>`, `/tap` — Offline `FrostbiteStudio` music theory & tap-tempo calculator.
  - `/remember <fact>`, `/memories`, `/forget <id>` — Direct Vault CRUD from Chat.
  - `/read <url>`, `/mcp <query>` — Live webpage markdown reader & enabled MCP/REST connector execution.
  - `/save [name]`, `/new`, `/doctor`, `/help` — Export to Rogue Workspace, new thread, diagnostic crew audit, command help.

### 3.2 Live Tab (`LiveScreen`, `VoiceAndTtsEngine`, `CameraXVisionDialog`, `FaceEvolutionEngine`)
- **Two Modes**: `NIGMA-01` (turn-based voice + animated 3D face) and `FLOW DUPLX` (continuous full-duplex call mode with hands-free barge-in and live expression badges).
- **CameraX Vision**: `CameraXVisionManager` + `IcynigmaCameraSnapshotBridge` stream frame luma and capture frames for multimodal analysis with Gemini / Vision models.
- **Face Evolution**: Generates custom AI avatar visuals dynamically from interaction telemetry (`FaceEvolutionSheet`) or reverts to the built-in procedural 3D `Living3DIcynigmaPortrait`.

### 3.3 Models Tab (`ModelsScreen`, `OllamaClient`, `FreeCloudLlmClient`, `LociLocalModelManager`)
- **Routing Cascade**:
  1. **Zero-URL Ollama Auto-Connect**: Probes override URL -> `BuildConfig.OLLAMA_SHARED_HOST` -> local LAN subnet / `127.0.0.1:11434` / emulator `10.0.2.2:11434` -> Ollama Cloud (`https://ollama.com` when `OLLAMA_API_KEY` is configured).
  2. **Free Cloud Tier**: Firebase AI Logic Gemini (`gemini-3.8-flash`, `gemini-3.5-flash-lite` via App Check, no client API key), Pollinations zero-key gateway, OpenRouter `:free`, Groq free LPU tier.
  3. **Loci Offline Agent**: On-device `.gguf` header validator, hardware RAM/CPU profiler, catalog downloader, and `LocalOfflineAgentEngine` deterministic offline execution (can also be locked via Force Offline Mode).

### 3.4 Memory Tab (`MemoryScreen`, `IcynigmaRepository`, `RogueWorkspaceManager`)
- **The Vault (`memory_facts`)**: Pinned facts ranked alongside AI Session Memories via `getTopRelevantVaultMemories(query, threadId, limit = 5)` and injected into every AI prompt.
- **AI Session Memories (`ai_session_memories`)**: Structured summaries tagged with `importanceScore` (1–5) and `contextTags`.
- **Rogue Workspace**: Sandboxed file storage inside `context.filesDir/rogue_workspace/` for saving notes, code, and exported Chat artifacts.

### 3.5 Settings Tab (`SettingsScreen`, `SettingsStore`)
- **4 Theme Presets**: Instant live switching across all screens, bars, chips, modals, and status/navigation bars.
- **Voice & TTS**: Speech rate/pitch sliders, auto-speak toggles for Live & Chat, and optional ElevenLabs key/voice ID.
- **MCP & REST Connectors**: Add, toggle, probe/discover tools, and execute queries directly into Chat.
- **Side Module Launchers**: Clean navigation cards opening **ControlRoom** and **CodeReddit** without cluttering the 5-tab navigation bar.

---

## 4. Bidirectional `DataSyncWorker` & Graphify Sync Engine (`com.example.sync`)

### 4.1 Synchronization Goals
- Share user facts, session goals, and recent conversation threads from **Icynigma.ai Core** (`icynigma_core.db`) into **ControlRoom Graphify** (`controlroom_graphify.db`) so ControlRoom's `AgentActionEngine` understands user context.
- Mirror ControlRoom's learned `FACT`, `INTENT`, `APP`, `CHECKPOINT`, `TASK`, and `SCREEN` nodes—plus the latest automation task summary and screen snapshot—back into `icynigma_core.db` (`ControlRoom Sync` facts + `controlroom_graph_digest` and `controlroom_latest_activity` session memories) so Icynigma Chat & Live automatically recall device state.

### 4.2 Idempotency & Anti-Echo Design
- **Core → Graphify**:
  - Creates/updates `"Icynigma.ai Core Bridge"` (`SYSTEM`, tag `"icynigma_sync"`), linking to `"ControlRoom Core (open-jarvis)"` via `BRIDGES_TO`.
  - Syncs `MemoryFactEntity` (category != `"ControlRoom Sync"`) as `ICYNIGMA_VAULT` nodes (`SHARES_CONTEXT`), `AiSessionMemoryEntity` (`!memoryKey.startsWith("controlroom_")`) as `ICYNIGMA_SESSION` nodes (`CONTEXT_FOR`), and top 5 `ChatThreadEntity` records as `ICYNIGMA_THREAD` nodes (`ACTIVE_IN`).
  - Lookup via `findNodeByLabelAndCategory` and `findEdge` guarantees zero duplicate rows; nodes only update when serialized payload changes.
- **Graphify → Core**:
  - Filters out nodes tagged `"icynigma_sync"` so synced Core records never echo back in a loop.
  - Upserts native ControlRoom `FACT`, `INTENT`, `APP`, `CHECKPOINT`, `TASK`, `SCREEN` nodes into `memory_facts` under category `"ControlRoom Sync"` (matching by `findFactByCategoryAndTitle`).
  - Maintains two pinned `ai_session_memories` entries (`controlroom_graph_digest` and `controlroom_latest_activity`) matched via `findSessionMemoryByKey`.

### 4.3 Scheduling & Triggers (`DataSyncWorker`)
- **Periodic Schedule**: `DataSyncWorker.schedulePeriodic(context)` registered in `MainActivity.onCreate` (`15` min interval, `5` min flex, `ExistingPeriodicWorkPolicy.KEEP`, `Constraints.Builder().setRequiresStorageNotLow(true)`).
- **Reactive Immediate Triggers** (`ExistingWorkPolicy.REPLACE`):
  - After `ControlRoomCoordinator.executeCommand(...)` completes a device task (`REASON_TASK_COMPLETE`).
  - After ControlRoom checkpoint save or manual `Sync` button tap (`REASON_MANUAL`).
  - After `AppViewModel` creates, pins, or deletes Vault/Session memories (`REASON_CORE_MEMORY_UPDATED`).

---

## 5. 4 Liquid Glass 3D Themes (`com.example.ui.theme`)

| Preset ID | Display Name | Mode | Key Accents |
| :--- | :--- | :--- | :--- |
| `void_obsidian` | Void Obsidian Slate | Dark (Default) | CryoCyan `#00F0FF`, Ultraviolet `#6E56CF`, Obsidian Glass |
| `cryo_frost_glass` | Cryo Frost Glass | Light 3D | FrostCyan `#0077CC`, FrostCrimson `#D61F4D`, Ice Specular Border |
| `solar_amber_forge` | Solar Amber Forge | Dark | SolarAmber `#FF9900`, EmberCopper `#E25515`, PatinaTeal `#2DD4BF` |
| `alabaster_jade_prism` | Alabaster Jade Prism | Light 3D | ImperialJade `#006E46`, Champagne `#9E7B12`, Alabaster Glass |

Every screen, bottom sheet, dialog, top/bottom bar, and side module must read colors from `MaterialTheme.colorScheme` and `LocalIcynigmaGlassTokens.current` (`backdropBrush`, `specularBorderBrush`, `panelContainerColor`, `statusPositiveColor`, `statusWarningColor`, `textMutedColor`).

---

## 6. Permissions, Secrets & Security

- **Manifest Permissions (`AndroidManifest.xml`)**: `INTERNET`, `ACCESS_NETWORK_STATE`, `RECORD_AUDIO`, `CAMERA` (`camera` & `microphone` marked `required="false"`).
- **Accessibility Service**: `ControlRoomAccessibilityService` binds `android.permission.BIND_ACCESSIBILITY_SERVICE` using `@xml/accessibility_service_config` and gracefully falls back to `ControlRoomSimulator` when disabled.
- **Secrets Management**: Never hardcode API keys or commit `.env` or `debug.keystore`. Manage `OLLAMA_API_KEY` and `OLLAMA_SHARED_HOST` via AI Studio Secrets / `.env` (`.env.example` provides safe placeholder keys) and Firebase App Check via `app/google-services.json`.

---

## 7. Test Suite & Verification Commands

| Test Class | Scope |
| :--- | :--- |
| `ExampleUnitTest` | Baseline sanity tests |
| `ControlRoomAndCodeRedditTest` | Room Graphify CRUD, ControlRoom Simulator, deterministic planner, ControlRoom & CodeReddit Compose UI |
| `FullAppVerification10xTest` | All 4 themes across Chat, Live, Models, Memory, Settings, sheets, dialogs, and animation stability |
| `DataSyncWorkerTest` | Bidirectional Core ↔ Graphify sync, idempotency (0 duplicate writes across repeated runs), anti-echo guard, `TestListenableWorkerBuilder`, and WorkManager `WorkManagerTestInitHelper` periodic + immediate scheduling |

```bash
gradle :app:testDebugUnitTest
gradle assembleDebug
```
