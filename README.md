# Icynigma.ai — Android & Web AI Platform

**Icynigma.ai** (`applicationId = com.aistudio.icynigma.rxk9qv`, `namespace = com.example`) is a Kotlin + Jetpack Compose (Material 3) Android AI platform paired with a cross-device React 19 + Vite 6 + Tailwind CSS v4 Web Edition (`web-app/`). Live web app: **[https://icynigma.github.io/Icynigma.ai-LABS/](https://icynigma.github.io/Icynigma.ai-LABS/)** (GitHub Pages). It combines a 5-tab adaptive workspace, hybrid local/cloud/offline AI routing, full-duplex voice & CameraX vision, saved Room prompt templates, Firebase Firestore cloud restore & batched sync, speech synthesis tuning, and an integrated Linux Terminal workspace (`terminal`).

---

## Key Capabilities

1. **Adaptive 5-Tab Workspace (Mobile & Tablet/Desktop Multi-Column)**
   - **Chat**: Multi-thread conversations, 5-Mind R.I Crew Switchboard (`/oracle`, `/rogue`, `/forge`, `/eye`, `/pulse`, `/auto`, `/council`), swipeable **Saved Prompt Templates** bottom sheet (presets + custom create/edit/delete backed offline in Room), in-bar adaptive idle animations, Studio math (`/bpm`, `/key`, `/tap`), attachments, and CameraX snapshot analysis.
   - **Live**: `NIGMA-01` turn-based voice loop and `FLOW DUPLX` full-duplex mode with hands-free barge-in, 32-band RMS audio frequency visualizer, CameraX vision luma telemetry, and `FaceEvolutionEngine` custom AI portrait generation.
   - **Models**: **3-Layer System Readiness Dashboard** (Layer A Core App / Layer B Embedded ARM64 `llama.cpp` + local `.gguf` / Layer C Optional Online & Remote Bridges), real RAM/storage/ABI/thermal telemetry, 3 preserved R.I Identities (`Icynigma.ai [R.I]`, `Icynigma.ai [R.I]: Coder`, `Icynigma.ai [R.I]: Vision`), SAF `.gguf` import with SHA-256 verification, optional remote Ollama discovery, and Free Cloud LLMs (Firebase AI Logic Gemini via App Check, Pollinations, OpenRouter `:free`, Groq Free). Responsive 2-column grid on tablets and wide displays.
   - **Memory**: Account-isolated **Vault** pinned facts (`memory_facts`) and thread-scoped **AI Session Memories** (`ai_session_memories`), starting clean-slate per profile with organic preference extraction.
   - **Settings**: 4 **Liquid Glass 3D** theme presets + **Icynigma Hacker** CLI mode (5-tap unlock), **Speech Synthesis** controls (rate `0.6x–2.0x`, pitch `0.7x–1.4x`, system voice picker, `Reset 1.0x`, `Test Voice / Stop`), **Firebase Cloud & AI Logic** (Google Sign-In, automatic restore-on-sign-in, manual `Restore` & `Sync` buttons), Universal Drop-In API Hub, optional Tailscale/Ollama remote bridge controls, Tor SOCKS5 routing toggle, and MCP/REST tool connectors.

2. **Firebase AI Logic, Firestore Cloud Restore & Zero-Trust Rules**
   - Uses bounded queries, cursor pagination (`FirestorePage<T>`), chunked `WriteBatch` commits, and session sync digests (`FirestoreCloudRepository`).
   - Restores cloud `UserProfile` preferences, custom `PromptTemplate`s, and `MemoryFact`s on sign-in with idempotent case-insensitive deduplication into Room & DataStore.
   - Verified zero-trust `/users/{userId}/...` security rules (`firestore.rules`, `firestore.indexes.json`, `firestore.test.js`).

3. **Optional Linux Terminal Workspace (`com.example.terminal` / `TerminalView`)**
   - Accessible optionally from Settings or Chat (`/terminal`, `/sh`, `!cmd`) for power users and developers. Neither Termux nor Ollama is required to install, launch, or run local ARM64 GGUF inference.

4. **4 Universal Liquid Glass 3D Themes**
   - `void_obsidian` (Dark default), `cryo_frost_glass` (Light), `solar_amber_forge` (Dark), `alabaster_jade_prism` (Light) — applied across Android Composables and Web CSS custom properties.

---

## Web App Edition (`web-app/`)

A React 19 + Vite 6 + Tailwind CSS v4 counterpart designed for mobile Safari/Chrome, tablets, and desktop browsers (`100dvh`, `viewport-fit=cover`, safe-area insets, anti-zoom `16px` mobile inputs, adaptive multi-column grids, IndexedDB persistence, Web Speech rate/pitch/voice picker & test playback, and WebRTC webcam telemetry).

```bash
# Verify & build Web App Edition
npm --prefix web-app install
npm --prefix web-app run lint
npm --prefix web-app test
npm --prefix web-app run build
```

---

## Documentation Index

- **[docs/ARCHITECTURE_AND_FEATURES.md](docs/ARCHITECTURE_AND_FEATURES.md)** — Live Android & Web architecture, schemas, AI routing, speech synthesis, theming, and test guide.
- **[docs/GIT_AND_GITHUB_SYNC_GUIDE.md](docs/GIT_AND_GITHUB_SYNC_GUIDE.md)** — Git workflow, GitHub release publishing (`scripts/push_to_github.sh`), and Gitea mirroring (`scripts/mirror_to_gitea.sh`).
- **[docs/MANUS_WEB_APP_MASTER_GUIDE.md](docs/MANUS_WEB_APP_MASTER_GUIDE.md)** & **[docs/MANUS_UPGRADE_PROMPT.md](docs/MANUS_UPGRADE_PROMPT.md)** — Reference deployment specification and upgrade prompt for `web-app/`.
- **[docs/CONTROLROOM_AND_CODEREDDIT.md](docs/CONTROLROOM_AND_CODEREDDIT.md)** — Archival notice for removed legacy side modules (`controlroom` / `codereddit`).
- **[GEMINI.md](GEMINI.md)** — AI coding assistant workspace guide & build invariants.

---

## Quick Build & Verification (Android & Firebase)

> Always invoke `gradle` directly (not `./gradlew`). Never run `compile_applet` and `gradle` concurrently.

```bash
# Run Android unit & Robolectric Compose UI tests
gradle :app:testDebugUnitTest

# Build Android debug APK
gradle assembleDebug

# Run Firestore security rules emulator tests
firebase emulators:exec --only firestore --project demo-no-project "node --test firestore.test.js"

# Push main + tags to GitHub or mirror to Gitea
bash scripts/push_to_github.sh https://github.com/Icynigma/Icynigma.ai-LABS.git
bash scripts/mirror_to_gitea.sh https://<gitea-host>/<owner>/Icynigma.ai-LABS.git
```
