# Icynigma.ai [R.I] v2.1 FROSTBITE — Manus Web App Master Guide & Complete Technical Specification

**Target Platforms:** Web App (`web-app/` — React 19 + Vite 6 + Tailwind CSS v4) & Android Companion (`app/` — Kotlin + Jetpack Compose, `com.aistudio.icynigma.rxk9qv`)  
**Repository / Branch:** `Icynigma.ai-LABS` (`main`)  
**Release Bundle:** `icynigma-controlroom-full-release.zip`  
**Document Purpose:** Complete single-source specification, architecture manual, and **ready-to-paste Manus Web App Upgrade Prompt** engineered so Manus can upgrade an existing site cleanly with zero regressions.

---

## 1. Ready-to-Paste Prompt for Manus (Web App Optimized)

Copy the entire prompt block below directly into **Manus** when upgrading the live Manus Web App from this repository:

```text
ROLE & OBJECTIVE
You are upgrading the live Icynigma.ai / Manus Web App using the verified `web-app/` React 19 + Vite 6 + Tailwind CSS v4 SPA in this repository while maintaining 100% behavioral parity with the Android Kotlin/Compose companion (`app/`).

PRIMARY DIRECTIVE — NON-BREAKING UPGRADE INTEGRITY
1. Deploy and serve the Web App from `web-app/` (`npm --prefix web-app install && npm --prefix web-app run build` -> `web-app/dist/`).
2. Preserve all 5 primary navigation tabs (`chat`, `live`, `models`, `memory`, `settings`) in both the Desktop Navigation Rail (>= 768px) and Mobile Bottom Navigation Bar (< 768px).
3. Keep `controlroom` and `codereddit` strictly as non-breaking side modules launched from Settings cards and Chat slash commands (`/control`, `/controlroom`, `/codereddit`) with explicit Back navigation.
4. NEVER modify Android build/signing/config files (`app/build.gradle.kts`, `debug.keystore`, `signingConfigs`, `localRoboDir`, `applicationId = "com.aistudio.icynigma.rxk9qv"`), `GEMINI.md`, or `metadata.json`.

MANDATORY WEB APP OPTIMIZATIONS & FEATURES TO PRESERVE / APPLY
1. Universal 4-Theme Liquid Glass 3D System (`web-app/src/index.css` & `web-app/src/types/models.ts`):
   - Every view, dialog, composer, message bubble, Navigation Rail/Bar, Manus Web Wrapper, ControlRoom panel, and CodeReddit IDE pane MUST read CSS custom properties from `[data-theme="..."]` on `document.documentElement` (`--bg`, `--surface`, `--surface-elevated`, `--primary`, `--secondary`, `--tertiary`, `--border`, `--text-primary`, `--text-secondary`, `--positive`, `--warning`, `--danger`, `--backdrop`, `--specular-border`).
   - Support all 4 presets seamlessly with zero hardcoded dark/light hex colors in JSX components:
     * `void_obsidian` (Dark Default — CryoCyan `#00F0FF` & Ultraviolet `#6E56CF`)
     * `cryo_frost_glass` (Light 3D — FrostCyan `#0077CC` & Ice Specular Glass)
     * `solar_amber_forge` (Dark Basalt & Ember — SolarAmber `#FF9900` & Copper `#E25515`)
     * `alabaster_jade_prism` (Light Mineral 3D — ImperialJade `#006E46` & Champagne `#9E7B12`)

2. Dual IndexedDB Stores + Idempotent Bidirectional `WebDataSyncWorker`:
   - `IcynigmaCoreStore` (`icynigma_core_web`) stores: `accounts`, `threads`, `messages`, `memory_facts`, `ai_session_memories`, `rogue_files`, `mcp_connectors`.
   - `ControlRoomGraphStore` (`controlroom_graphify_web`) stores: `graph_nodes`, `graph_edges`, `automation_tasks`, `screen_snapshots`.
   - `GraphifyDataSynchronizer` + `WebDataSyncWorker` (`web-app/src/sync/graphifyDataSynchronizer.ts`):
     * Auto-runs every 15 minutes (`PERIODIC_INTERVAL_MS`) and immediately on `task_complete`, `core_memory_updated`, `checkpoint`, and `manual` Sync button triggers.
     * Uses deterministic bridge node JSON + anti-echo provenance tags (`icynigma_sync` vs `ControlRoom Sync`, `controlroom_graph_digest`, `controlroom_latest_activity`) so repeated sync cycles produce 0 duplicate writes and zero echo loops.
     * Injects top ranked Vault + synced Graphify context into Chat & Live prompts via `getTopRelevantVaultMemories()`.

3. Hybrid Browser AI Router, Slash Commands & Live Duplex (`web-app/src/services/aiRouter.ts`, `webSpeechAndCam.ts`, `Living3DPortrait.tsx`):
   - Preserve 5-Mind R.I Crew routing (`/oracle`, `/rogue`, `/forge`, `/eye`, `/pulse`, `/auto`), `/bpm`, `/key`, `/remember`, `/memories`, `/control`, `/controlroom`, `/codereddit`, `/help`.
   - Routing cascade: Local/LAN Ollama (`http://127.0.0.1:11434` or custom host) -> OpenRouter `:free` (optional user key) -> Pollinations zero-key gateway -> Deterministic Loci Offline Web Agent (guaranteed non-failing fallback).
   - Live Tab (`NIGMA-01` & `FLOW DUPLX`): Interactive SVG 3D `Living3DPortrait`, 8 Cyber Avatars, Web `SpeechRecognition` + typed turn fallback, Web `SpeechSynthesis` + Barge-In stop, and WebRTC `getUserMedia` webcam brightness/snapshot capture.

4. ControlRoom Side Module (`web-app/src/services/controlRoomEngine.ts` & `SideModules.tsx`):
   - Interactive `WebControlRoomSimulator` (`Android Home` -> `System Settings` -> `Network & Wi-Fi` / `Connected Devices`), deterministic action planner, `"Checkpoint"` persistence, Graphify Inspector, and manual `"Sync"` trigger.

5. CodeReddit Side IDE + Module Health & Sync Audit (`web-app/src/services/codeRedditClient.ts` & `SideModules.tsx`):
   - Fetch live Reddit hot JSON + comment trees, cache per-subreddit payloads in `localStorage`, seamlessly fall back to cached or built-in offline threads if browser CORS/network blocks live Reddit, format discussions as syntax-highlighted Rust-like code buffers, and run `runCodeHealthAudit()` to verify all 4 themes, 5-tab parity, and Graphify Sync health continuously.

VERIFICATION GATES BEFORE FINISHING DEPLOYMENT
1. `npm --prefix web-app run lint` -> Must pass with 0 TypeScript errors.
2. `npm --prefix web-app test` -> All Vitest + `fake-indexeddb` specs must pass.
3. `npm --prefix web-app run build` -> Clean `web-app/dist/` bundle for static/SPA hosting.
4. Confirm HTTPS hosting for WebRTC webcam + Web Speech APIs and configure SPA fallback to `index.html`.
```

---

## 2. Web Edition Architecture & File Map (`web-app/`)

The Web Edition mirrors the Android Jetpack Compose app in pure TypeScript + React 19 + Vite 6 + Tailwind CSS v4 so Manus can deploy, customize, and serve it directly on the web with zero native dependencies.

| Directory / File | Responsibility | Key Exports & Symbols |
| :--- | :--- | :--- |
| `web-app/package.json` | Web dependencies & scripts (`dev`, `build`, `preview`, `test`, `lint`) | React 19, Lucide React, Tailwind v4, Vite 6, Vitest 3, `fake-indexeddb` |
| `web-app/vite.config.ts` | Vite + Vitest + `@tailwindcss/vite` config (`jsdom` environment) | `defineConfig` |
| `web-app/index.html` | Root SPA HTML shell & Google Fonts / viewport metadata | `<div id="root">` |
| `web-app/src/index.css` | Universal CSS variable palettes for all 4 Liquid Glass 3D themes | `[data-theme="void_obsidian"]`, `cryo_frost_glass`, `solar_amber_forge`, `alabaster_jade_prism` |
| `web-app/src/types/models.ts` | Complete TypeScript domain types for Crew, Themes, Core & Graphify | `CREW_MINDS`, `THEME_PRESETS`, `CYBER_AVATARS`, `ThemeId`, `CrewId` |
| `web-app/src/storage/indexedDbStores.ts` | Dual browser IndexedDB stores matching Android Room databases | `IcynigmaCoreStore`, `ControlRoomGraphStore` |
| `web-app/src/sync/graphifyDataSynchronizer.ts` | Idempotent bidirectional Core <-> Graphify sync + scheduler | `GraphifyDataSynchronizer`, `WebDataSyncWorker`, `SYNC_CONSTANTS` |
| `web-app/src/services/aiRouter.ts` | 5-Mind R.I routing, Studio music math & Ollama/Cloud/Offline cascade | `routeChatPrompt`, `probeOllama`, `parseStudioCommand` |
| `web-app/src/services/controlRoomEngine.ts` | Interactive browser Android simulator + deterministic task engine | `WebControlRoomSimulator`, `executeControlRoomTask` |
| `web-app/src/services/codeRedditClient.ts` | Live Reddit JSON parser, `localStorage` cache, offline archive & health audit | `fetchSubredditThreads`, `fetchThreadComments`, `formatThreadAsRustCode`, `runCodeHealthAudit` |
| `web-app/src/services/webSpeechAndCam.ts` | Web `SpeechRecognition`, `SpeechSynthesis` & WebRTC camera telemetry | `createSpeechRecognizer`, `speakText`, `stopSpeaking`, `sampleWebcamLuma` |
| `web-app/src/components/Living3DPortrait.tsx` | Procedural SVG 3D glassmorphic avatar reacting to voice & mood | `Living3DPortrait` |
| `web-app/src/components/ChatAndLiveViews.tsx` | Primary Chat Switchboard + Live Voice/CameraX-WebRTC workspace | `ChatView`, `LiveView` |
| `web-app/src/components/ModelsMemorySettingsViews.tsx` | Models cascade UI, Vault/Session Memory + Rogue files, Themes & Connectors | `ModelsView`, `MemoryView`, `SettingsView` |
| `web-app/src/components/SideModules.tsx` | ControlRoom simulator/Graphify view + CodeReddit IDE & Health Audit view | `ControlRoomView`, `CodeRedditView` |
| `web-app/src/App.tsx` | Responsive 5-tab Rail/Bottom Bar, theme binder & `WebDataSyncWorker` lifecycle | `App` |
| `web-app/src/__tests__/icynigmaWeb.test.ts` | Automated Vitest suite verifying sync, simulator, CodeReddit & routing | 4 Vitest verification suites |

---

## 3. Universal 4-Theme Liquid Glass 3D Design System

Theme tokens are bound dynamically to `document.documentElement.setAttribute("data-theme", activeTheme)` in `App.tsx` so **every** surface—Chat bubbles, Switchboard pills, Live face backdrop, Models cards, Memory Vault, Settings, ControlRoom simulator, CodeReddit syntax buffer, and modals—updates instantaneously with consistent contrast.

| Preset ID | Display Name | Polarity | Primary Accent | Secondary / Tertiary | Specular Glass Border |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `void_obsidian` | Void Obsidian Slate | Dark (Default) | CryoCyan `#00F0FF` | Ultraviolet `#6E56CF` | Translucent cyan-slate rim |
| `cryo_frost_glass` | Cryo Frost Glass | Light 3D | FrostCyan `#0077CC` | FrostCrimson `#D61F4D` | Crisp ice specular highlight |
| `solar_amber_forge` | Solar Amber Forge | Dark Basalt | SolarAmber `#FF9900` | PatinaTeal `#2DD4BF` / Copper `#E25515` | Warm forge amber rim |
| `alabaster_jade_prism` | Alabaster Jade Prism | Light Mineral 3D | ImperialJade `#006E46` | Champagne `#9E7B12` | Mineral jade bevel |

---

## 4. Bidirectional Graphify Memory Sync (`DataSyncWorker` & `WebDataSyncWorker`)

Both Android (`com.example.sync`) and Web (`web-app/src/sync/graphifyDataSynchronizer.ts`) run identical anti-echo synchronization contracts between Core AI Memory and ControlRoom's Graphify Memory:

| Sync Direction | Source Store | Destination Store | Record Mapping & Provenance | Idempotency Guard |
| :--- | :--- | :--- | :--- | :--- |
| **Core -> Graphify** | `IcynigmaCoreStore` / `IcynigmaDatabase` | `ControlRoomGraphStore` / `ControlRoomGraphDatabase` | Creates `"Icynigma.ai Core Bridge"` (`SYSTEM`, tag `"icynigma_sync"`). Maps Vault facts (`category != "ControlRoom Sync"`) -> `ICYNIGMA_VAULT`, AI Sessions (`!key.startsWith("controlroom_")`) -> `ICYNIGMA_SESSION`, top 5 threads -> `ICYNIGMA_THREAD`. | Lookup by `(label, category)` and deterministic JSON comparison (volatile timestamps/reasons omitted) -> **0 duplicate writes** on repeat runs. |
| **Graphify -> Core** | `ControlRoomGraphStore` / `ControlRoomGraphDatabase` | `IcynigmaCoreStore` / `IcynigmaDatabase` | Filters out `"icynigma_sync"` nodes so Core facts never echo back. Mirrors native `FACT`, `INTENT`, `APP`, `CHECKPOINT`, `TASK`, `SCREEN` nodes into `memory_facts` (`category = "ControlRoom Sync"`). Upserts `controlroom_graph_digest` and `controlroom_latest_activity`. | Upserts by `(category, title)` and `memoryKey`; skips identical updates so repeated sync cycles stay silent. |

**Scheduling & Triggers:**
- **Periodic:** Every **15 minutes** (Android WorkManager `ExistingPeriodicWorkPolicy.KEEP` with 5-min flex; Web `WebDataSyncWorker` `setInterval` timer).
- **Reactive Events:** Immediately triggered after ControlRoom task completion (`task_complete`), ControlRoom checkpoint creation or manual Sync button press (`manual`), and Core Vault/Session edits (`core_memory_updated`).

---

## 5. ControlRoom, CodeReddit & Hybrid AI Capabilities

### 5.1 Hybrid 5-Mind [R.I] Crew & Routing Cascade
- **Minds:** **THE ORACLE** (`inomokgoko/icynigma.ai`), **THE ROGUE** (`inomokgoko/icynigma-ri`), **THE FORGE** (`inomokgoko/icynigma-ri-coder`), **THE EYE** (`inomokgoko/icynigma-ri-vision`), **THE PULSE** (`inomokgoko/icynigma-ri-pulse`).
- **Slash Commands:** `/oracle`, `/rogue`, `/forge`, `/eye`, `/pulse`, `/auto`, `/council <prompt>`, `/control <task>`, `/controlroom`, `/codereddit`, `/bpm <n>`, `/key <note>`, `/remember <fact>`, `/memories`, `/help`.
- **Web AI Cascade:** Local/LAN Ollama (`127.0.0.1:11434` or custom host) -> OpenRouter `:free` -> Pollinations zero-key endpoint -> Deterministic Loci Offline Agent.
- **Android AI Cascade:** Local/LAN/Cloud Ollama -> Firebase AI Logic Gemini (`gemini-3.8-flash` / `gemini-3.5-flash-lite` via App Check) / Pollinations / OpenRouter / Groq -> Local `.gguf` Loci Offline Agent.

### 5.2 ControlRoom Side Module
- **Android Native:** `ControlRoomAccessibilityService` (`BIND_ACCESSIBILITY_SERVICE`) captures up to 60 live UI nodes and performs real clicks, scrolls, taps, and Back/Home navigation; automatically engages `ControlRoomSimulator` when Accessibility permission is off.
- **Web Interactive Simulator:** `WebControlRoomSimulator` emulates `Android Home` -> `System Settings` -> `Network & Wi-Fi` / `Connected Devices` with clickable virtual UI rows, Wi-Fi/Bluetooth toggles, persistent checkpoints, Graphify Node creation (`FACT`, `INTENT`, `APP`), and immediate `"Sync"` integration.

### 5.3 CodeReddit Side IDE & Module Health Audit
- **IDE Workspace:** Fetches hot Reddit JSON listings + comment trees, caches payloads offline (`localStorage` on Web; `filesDir/codereddit_cache/` on Android), falls back cleanly to archived developer threads if CORS/offline interrupts live fetches, and formats every thread as structured `thread_<id>.rs` Rust-style code buffers.
- **Web Module Health Audit (`runCodeHealthAudit`):** Verifies live alignment of all 4 Liquid Glass CSS themes, 5-tab navigation shell, IndexedDB stores, ControlRoom simulator readiness, and bidirectional `WebDataSyncWorker` state directly inside the CodeReddit panel.

---

## 6. Manus Web App Deployment & Optimization Checklist

1. **Build & Static Hosting Config:**
   - Run `npm --prefix web-app install` and `npm --prefix web-app run build`.
   - Publish `web-app/dist/` as the static root for Manus Web App hosting.
   - Configure SPA rewrite/fallback (`/* -> /index.html` HTTP 200) if serving under sub-routes; `vite.config.ts` supports relative or root deployments cleanly.
2. **Browser API Requirements (HTTPS):**
   - WebRTC Webcam (`navigator.mediaDevices.getUserMedia`) and Web Speech Recognition require a secure origin (`https://` or `localhost`). Always deploy Manus behind HTTPS and degrade gracefully to typed/manual turns when mic/camera permissions are unavailable.
3. **CORS & Optional Proxies for External APIs:**
   - Reddit `.json` requests from browser origins may encounter rate limits or CORS depending on browser extensions; `codeRedditClient.ts` automatically caches successful fetches in `localStorage` and falls back seamlessly to built-in offline threads without throwing UI errors.
   - If connecting to a local Ollama daemon (`http://127.0.0.1:11434`) from an HTTPS Manus deployment, set `OLLAMA_ORIGINS="*"` on the local Ollama host or point Models settings to an HTTPS-tunneled Ollama endpoint.
4. **Keep Android & Git Repository Intact:**
   - Do not delete `app/`, `gradle/`, `metadata.json`, `GEMINI.md`, or `scripts/push_to_github.sh`.
   - Keep `web-app/node_modules/`, `web-app/dist/`, `.gradle/`, `**/build/`, `.env`, `debug.keystore`, and `*.zip` ignored in `.gitignore`.

---

## 7. Mandatory Verification Gates & GitHub Push Commands

| Target | Command | Expected Passing Result |
| :--- | :--- | :--- |
| **Web Typecheck** | `npm --prefix web-app run lint` | `tsc --noEmit` exits `0` (0 errors) |
| **Web Test Suite** | `npm --prefix web-app test` | `4/4` Vitest + `fake-indexeddb` tests pass |
| **Web Prod Bundle** | `npm --prefix web-app run build` | Clean `web-app/dist/` bundle built |
| **Android Unit/UI Tests** | `gradle :app:testDebugUnitTest` | `30/30` JUnit + Robolectric + WorkManager tests pass |
| **Android Debug APK** | `gradle assembleDebug` | `BUILD SUCCESSFUL` |

**Push to Public GitHub Repo (`Icynigma.ai-LABS`):**
```bash
# Using GitHub CLI:
gh repo create Icynigma.ai-LABS --public --source=. --remote=origin --push

# Or using the included helper script:
bash scripts/push_to_github.sh https://github.com/inomokgoko/Icynigma.ai-LABS.git
```
