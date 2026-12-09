# Icynigma.ai [R.I] Systems v2.1 FROSTBITE — Android AI, ControlRoom & CodeReddit

**Icynigma.ai** (`applicationId = com.aistudio.icynigma.rxk9qv`, `namespace = com.example`) is a Kotlin + Jetpack Compose (Material 3) Android AI platform built around a 5-tab workspace, hybrid local/cloud/offline AI routing, full-duplex voice & CameraX vision, an Open-Jarvis-inspired Android automation side module (**ControlRoom**), an IDE-styled developer community browser (**CodeReddit**), and a **WorkManager `DataSyncWorker`** that keeps Room Graphify memory synchronized bidirectionally between Icynigma.ai Core and ControlRoom.

---

## Key Capabilities

1. **5-Tab Primary Workspace (Visual Layout Preserved)**
   - **Chat**: Multi-thread conversations, 5-Mind R.I Crew Switchboard (`/oracle`, `/rogue`, `/forge`, `/eye`, `/pulse`, `/auto`, `/council`), slash commands, Studio math (`/bpm`, `/key`, `/tap`), attachments, CameraX snapshot analysis, and clickable web/MCP traces.
   - **Live**: `NIGMA-01` turn-based voice loop and `FLOW DUPLX` full-duplex mode with hands-free barge-in, RMS waveform visualization, CameraX vision luma telemetry, and `FaceEvolutionEngine` custom AI portrait generation.
   - **Models**: Zero-URL Ollama discovery (Cloud / LAN / Localhost), Free Cloud LLMs (Firebase AI Logic Gemini, Pollinations, OpenRouter `:free`, Groq Free), and local **Loci** `.gguf` model catalog & offline runtime.
   - **Memory**: Persistent **Vault** pinned facts (`memory_facts`), thread-scoped **AI Session Memories** (`ai_session_memories`), and sandboxed **Rogue Workspace** markdown/code files.
   - **Settings**: 4 full-app **Liquid Glass 3D** theme presets, IME Account switcher, Ollama / ElevenLabs / OpenRouter / Groq config, MCP & REST tool connectors, and entry cards for **ControlRoom** and **CodeReddit**.

2. **ControlRoom Side Module (`com.example.controlroom`)**
   - Guided Accessibility setup card (`ControlRoomAccessibilityService`) with a safe **Interactive Fallback Simulator** when Accessibility permission is off.
   - 3-tier Autonomous Task Planner (`Ollama` → `Firebase AI Logic` → `Loci Offline Deterministic`) wired to both the ControlRoom UI and Chat `/control <task>`.
   - Dedicated **Room SQLite Graphify** database (`controlroom_graphify.db`: `graph_nodes`, `graph_edges`, `automation_tasks`, `screen_snapshots`).

3. **Bidirectional `DataSyncWorker` (`com.example.sync`)**
   - Periodically (every 15 minutes via WorkManager) and reactively (on task completion, checkpoint save, or Vault memory updates) synchronizes `IcynigmaDatabase` and `ControlRoomGraphDatabase` idempotently with anti-echo provenance tags (`icynigma_sync` vs. `ControlRoom Sync`).

4. **CodeReddit Side Module (`com.example.codereddit`)**
   - Non-breaking IDE-styled Reddit browser (`r/programming`, `r/androiddev`, `r/LocalLLaMA`, `r/rust`, `r/kotlin`, etc.) formatting threads & comment trees as syntax-like code buffers with automatic offline JSON caching in `filesDir/codereddit_cache/`.

5. **4 Universal Liquid Glass 3D Themes**
   - `void_obsidian` (Dark default), `cryo_frost_glass` (Light), `solar_amber_forge` (Dark), `alabaster_jade_prism` (Light) — applied across all 5 tabs, ControlRoom, CodeReddit, dialogs, and bottom sheets.

---

## Documentation Index

- **[docs/MANUS_WEB_APP_MASTER_GUIDE.md](docs/MANUS_WEB_APP_MASTER_GUIDE.md)** & **[docs/ICYNIGMA_MANUS_WEB_APP_MASTER_GUIDE.pdf](docs/ICYNIGMA_MANUS_WEB_APP_MASTER_GUIDE.pdf)** — Complete Manus Web App Master Guide & Upgrade Prompt in Markdown and formatted PDF (regenerate PDF via `python3 scripts/generate_docs_pdf.py`).
- **[docs/ARCHITECTURE_AND_FEATURES.md](docs/ARCHITECTURE_AND_FEATURES.md)** — Complete architecture, AI routing, schemas, Graphify `DataSyncWorker` internals, theming, permissions, and testing guide.
- **[docs/CONTROLROOM_AND_CODEREDDIT.md](docs/CONTROLROOM_AND_CODEREDDIT.md)** — Detailed specification for ControlRoom automation, Graphify memory sync, and CodeReddit offline/online IDE module.
- **[docs/MANUS_UPGRADE_PROMPT.md](docs/MANUS_UPGRADE_PROMPT.md)** — Comprehensive, regression-proof prompt for **Manus** to upgrade an existing app build with every feature in this release without breaking anything.
- **[docs/GIT_AND_GITHUB_SYNC_GUIDE.md](docs/GIT_AND_GITHUB_SYNC_GUIDE.md)** — Git repository, GitHub remote configuration, ZIP release packaging, and push instructions (`scripts/push_to_github.sh`).
- **[GEMINI.md](GEMINI.md)** — AI coding assistant workspace guide & build invariants.

---

## Web App Edition (`web-app/`)

A complete React 19 + Vite 6 + Tailwind CSS v4 web counterpart lives in `web-app/` for Manus web deployments and desktop/mobile browser access:
- **5-Tab Shell + Side Modules**: Desktop Navigation Rail & mobile bottom bar (`Chat`, `Live`, `Models`, `Memory`, `Settings`) plus non-breaking `ControlRoom` and `CodeReddit` side workspaces.
- **Browser Equivalents**: IndexedDB (`IcynigmaCoreStore` + `ControlRoomGraphStore`), `WebDataSyncWorker` bidirectional idempotent sync (15m + events), Web Speech API voice + WebRTC webcam telemetry, `WebControlRoomSimulator`, and CodeReddit with offline cache + live Module Health Audit.
- **Universal 4-Theme Liquid Glass 3D CSS**: `void_obsidian`, `cryo_frost_glass`, `solar_amber_forge`, `alabaster_jade_prism`.

```bash
# Verify & build Web App Edition
npm --prefix web-app install
npm --prefix web-app run lint
npm --prefix web-app test
npm --prefix web-app run build
```

---

## Quick Build & Verification (Android)

> Always invoke `gradle` directly (not `./gradlew`).

```bash
# Run all 30 JVM unit, Robolectric Compose UI, and WorkManager tests
gradle :app:testDebugUnitTest

# Build debug APK
gradle assembleDebug

# Push to your GitHub remote once configured
bash scripts/push_to_github.sh https://github.com/inomokgoko/Icynigma.ai-LABS.git
```
