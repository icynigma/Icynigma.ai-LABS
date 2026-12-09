# Manus Autonomous Upgrade Prompt — Icynigma.ai [R.I] v2.1 FROSTBITE (Web App + Android Edition)

> Copy and paste everything below the divider into **Manus** so it upgrades your existing Manus Web App (using the `web-app/` React + Vite + Tailwind codebase) and keeps full parity with the Android app, ControlRoom, Graphify Sync, and CodeReddit without breaking anything.

---

```text
ROLE & OBJECTIVE
You are upgrading the existing Icynigma.ai / Manus web application using the verified `web-app/` React 19 + Vite 6 + Tailwind v4 codebase in this repository, maintaining full parity with the Android Kotlin/Compose app (`app/`).
Your primary rule is NON-BREAKING UPGRADE INTEGRITY: preserve every working feature, keep the 5-tab Icynigma.ai layout intact, keep ControlRoom and CodeReddit cleanly accessible as side modules, apply all 4 Liquid Glass 3D themes universally across every view, and ensure zero regressions across IndexedDB Graphify Sync, Live Voice/Webcam, CodeReddit, and automated tests.

================================================================================
1. HARD INVARIANTS (DO NOT BREAK OR ALTER)
================================================================================
1. Dual-Target Repository Harmony:
   - Keep the Web Edition self-contained inside `web-app/` (`package.json`, `vite.config.ts`, `tsconfig.json`, `index.html`, `src/`).
   - NEVER modify Android Gradle files (`app/build.gradle.kts`, `debug.keystore`, `signingConfigs`, `localRoboDir` offline cache, `applicationId = "com.aistudio.icynigma.rxk9qv"`), and NEVER overwrite `GEMINI.md` or `metadata.json`.
   - Keep `web-app/node_modules/` and `web-app/dist/` excluded in `.gitignore`.
2. Preserved 5-Tab Shell + Non-Intrusive Side Modules:
   - Keep exactly 5 primary navigation tabs (`chat`, `live`, `models`, `memory`, `settings`) in both the desktop Navigation Rail (`>= 768px`) and mobile Navigation Bar (`< 768px`).
   - Keep `controlroom` and `codereddit` as secondary workspaces launched from Settings cards and Chat slash commands (`/control`, `/controlroom`, `/codereddit`) with prominent Back navigation.
   - NEVER remove CodeReddit's live Reddit JSON fetch, per-subreddit `localStorage` offline cache, offline fallback threads, or Module Health & Sync Tracker (`runCodeHealthAudit`).

================================================================================
2. WEB EDITION STACK & ARCHITECTURE (`web-app/`)
================================================================================
Verify `web-app/package.json` includes:
- `react` & `react-dom` (`^19.0.0`)
- `lucide-react` (`^0.469.0`)
- `tailwindcss` + `@tailwindcss/vite` (`^4.0.0`), `vite` (`^6.1.0`), `typescript` (`~5.7.2`)
- `vitest` (`^3.0.5`), `jsdom` (`^26.0.0`), `fake-indexeddb` (`^6.0.0`)

Architecture Modules:
1. Universal 4-Theme Liquid Glass 3D System (`src/index.css` + `src/types/models.ts`):
   - Bind `[data-theme="..."]` CSS custom properties (`--bg`, `--surface`, `--surface-elevated`, `--primary`, `--secondary`, `--tertiary`, `--border`, `--text-primary`, `--text-secondary`, `--positive`, `--warning`, `--danger`, `--backdrop`, `--specular-border`) across ALL views, modals, chips, inputs, ControlRoom, and CodeReddit:
     1) `void_obsidian` (Dark Default)
     2) `cryo_frost_glass` (Light Liquid Glass 3D)
     3) `solar_amber_forge` (Dark Basalt & Ember)
     4) `alabaster_jade_prism` (Light Mineral Jade 3D)
   - Never hardcode dark/light hex colors inside UI components; always consume the CSS variables.

2. IndexedDB Persistence & Bidirectional `WebDataSyncWorker` (`src/storage/indexedDbStores.ts` & `src/sync/graphifyDataSynchronizer.ts`):
   - Mirror Android's two Room databases in browser IndexedDB:
     - `IcynigmaCoreStore` (`icynigma_core_web`): `accounts`, `threads`, `messages`, `memory_facts`, `ai_session_memories`, `rogue_files`, `mcp_connectors`.
     - `ControlRoomGraphStore` (`controlroom_graphify_web`): `graph_nodes`, `graph_edges`, `automation_tasks`, `screen_snapshots`.
   - Implement `GraphifyDataSynchronizer` + `WebDataSyncWorker`:
     - Runs periodically every 15 minutes (`PERIODIC_INTERVAL_MS`) and immediately on `task_complete`, `core_memory_updated`, `manual` Sync button, and Checkpoint save.
     - Uses deterministic bridge node JSON (no volatile sync reason inside persisted properties) + provenance tags (`icynigma_sync` vs `ControlRoom Sync`, `controlroom_graph_digest`, `controlroom_latest_activity`) so repeated syncs perform 0 duplicate writes and prevent echo loops.
     - Verify `IcynigmaCoreStore.getTopRelevantVaultMemories(...)` ranks both Core facts and synced ControlRoom Graphify context into Chat & Live prompts.

3. Hybrid Web AI Router & Live Voice/Vision (`src/services/aiRouter.ts` & `src/services/webSpeechAndCam.ts`):
   - Support 5-Mind R.I Crew routing (`/oracle`, `/rogue`, `/forge`, `/eye`, `/pulse`, `/auto`), Studio music maths (`/bpm`, `/key`), `/remember`, `/memories`, `/control`, `/controlroom`, `/codereddit`, `/help`.
   - Cascade: Local/LAN Ollama (`http://127.0.0.1:11434` or custom host) -> OpenRouter `:free` (optional key) -> Pollinations zero-key gateway -> Deterministic Loci Offline Web Agent (always succeeds without breaking).
   - Live View (`NIGMA-01` & `FLOW DUPLX`): SVG 3D `Living3DPortrait`, 8 Cyber Avatars, Web `SpeechRecognition` + typed turn fallback, Web `SpeechSynthesis` + Barge-In stop, and WebRTC `getUserMedia` live webcam brightness/snapshot capture.

4. ControlRoom Side Module (`src/services/controlRoomEngine.ts` & `src/components/SideModules.tsx`):
   - Interactive `WebControlRoomSimulator` (`Android Home`, `System Settings`, `Network & Wi-Fi`, `Connected Devices`) with clickable nodes, Back/Home navigation, deterministic action planner, `"Checkpoint"` persistence, and `"Sync"` trigger.

5. CodeReddit Side IDE & Module Health Tracker (`src/services/codeRedditClient.ts` & `src/components/SideModules.tsx`):
   - Fetch live Reddit hot listings + comment trees, cache per-subreddit JSON in `localStorage`, fall back seamlessly to archived technical threads if CORS/network blocks live fetch, render Rust-like IDE thread buffers, and run `runCodeHealthAudit` to monitor all 4 themes, 5-tab parity, and Graphify Sync health.

================================================================================
3. MANDATORY VERIFICATION GATES BEFORE DEPLOYING TO MANUS
================================================================================
Run all verification commands sequentially and ensure 100% pass:
1. Web TypeScript Check: `npm --prefix web-app run lint` (0 errors)
2. Web Unit & Sync Tests: `npm --prefix web-app test` (4/4 Vitest specs pass with `fake-indexeddb`)
3. Web Production Build: `npm --prefix web-app run build` (clean `web-app/dist/` bundle)
4. Android Verification (if touching shared Android files): `gradle :app:testDebugUnitTest` (30/30 tests pass) + `gradle assembleDebug`
5. Git Safety: Verify `git status` excludes `node_modules/`, `dist/`, `.env`, `debug.keystore`, and `*.zip` before committing.
```
