# FULL MASTER EXECUTION PROMPT FOR MANUS

> **How to Start:** Upload `icynigma-ai.zip`, `Icynigma_Official_Site_Update_Pack.zip`, `rogue-core-crud-files.zip`, and your `icynigma-platform` workspace into Manus, then copy and paste the entire prompt block below directly into Manus.

```text
@Manus — EXECUTE COMPLETE PLATFORM & ANDROID APK EVOLUTION, MODEL ROUTING OVERHAUL, UNIFIED KNOWLEDGE/TOOLS/MCP INTEGRATION, AND FULL END-TO-END TEST & RETEST CYCLE.

Take full autonomous Admin control of all uploaded project packages in this workspace:
1. `icynigma-platform` (Main Web Platform)
2. `icynigma-ai.zip` (Android Kotlin/Compose APK + Node/Web Server + Offline GGUF Engine)
3. `Icynigma_Official_Site_Update_Pack.zip` (Memory Profile, Knowledge Base Spec, Skills Catalog, Tools Registry, QA Checklist)
4. `rogue-core-crud-files.zip` (`rogue-files*.sh` CRUD automation scripts)

Unpack, audit, upgrade, test, and **retest** every single file across both the **Web Platform** and the **Android APK** until every button, window, setting, theme, UI/UX animation, TTS voice pipeline, logo, 3D Mascot/AI Avatar, Live mode, Vision mode, Offline GGUF runtime, Automation, Connector, MCP, and API works with **zero bugs**.

---

### 1. DEFAULT AI BRAIN, OLLAMA PROFILE (`inomokgoko`) & FALLBACK ROUTING
Configure the exact model hierarchy across BOTH the Android APK (`android/app/src/main/kotlin/ai/icynigma/agent/AppVm.kt`, `net/LlmClient.kt`, `ui/ModelsScreen.kt`, `gguf/Gguf.kt`, `gguf/GgufStore.kt`) and the Server/Web backends (`server/lib/providers.js`, `server/lib/engine.js`, `server/lib/gguf.js`, `server/_core/llm.ts`, `server/_core/ollama-client.ts`, `client/src/components/AIModelSelector.tsx`):
- **[Default AI Brain]:**
  - **Model:** `inomokgoko/icynigma.ai`
  - **Platform:** `Ollama` (connecting to local `http://127.0.0.1:11434` or user-configured remote Ollama endpoint)
  - Set `inomokgoko/icynigma.ai` as the primary boot default on initial launch across Web and Android APK.
- **Local Model Selector (Existing `inomokgoko` Ollama Models + Standalone Offline GGUF):**
  - Query `/api/tags` on Ollama and populate the **Local Models** selector with the user's existing `inomokgoko` Ollama models (`inomokgoko/icynigma.ai`, `inomokgoko/icynigma-ri:beta`, `inomokgoko/icynigma-ri-vision:beta`, `inomokgoko/icynigma-ri-coder:beta`, plus any additional `inomokgoko/*` tags detected).
  - Also support **100% Standalone Offline Mode (No Ollama Server Required)** using the embedded local GGUF engine (`server/lib/gguf.js`, `server/_core/gguf-manager.ts`, and Android native `Gguf.kt` / `GgufStore.kt`) so the app runs air-gapped on device even when Ollama is offline.
- **Automatic Fallback Model:**
  - **Fallback:** `qwen2.5` (latest free Apache 2.0 Qwen 2.5 series — `qwen2.5:latest` / `qwen2.5:7b` on Ollama, and `Qwen2.5-7B-Instruct-Q4_K_M.gguf` for standalone offline GGUF).
  - If `inomokgoko/icynigma.ai` is unreachable or unpulled, automatically fail over to `qwen2.5` (or loaded offline GGUF) with a clean status badge in the UI—never crash or hang.

---

### 2. DEEP AUDIT, BUG FIX, TEST & RETEST OF `icynigma-ai.zip` (ANDROID APK + SERVER + WEB)
Inspect every single file inside `icynigma-ai.zip` (`server/*`, `web/*`, `android/*`, `scripts/*`, `test/*`, `.github/workflows/build-apk.yml`) and verify/fix the following:
1. **Android APK Build & Gradle Integrity (`android/`):**
   - Verify `settings.gradle.kts`, `build.gradle.kts`, `app/build.gradle.kts`, `AndroidManifest.xml`, and `proguard-rules.pro`.
   - Check if `./gradlew` wrapper files exist; if missing, generate the Gradle wrapper (`gradle wrapper`) and update `scripts/build-apk.sh` and `.github/workflows/build-apk.yml` so the APK compiles cleanly (`assembleDebug` / `assembleRelease`) without missing wrapper errors.
   - Audit every Kotlin source file (`MainActivity.kt`, `AppVm.kt`, `Brand.kt`, `Http.kt`, `CoreClient.kt`, `LlmClient.kt`, `Gguf.kt`, `GgufStore.kt`, `Actions.kt`, `App.kt`, `Theme.kt`, `Common.kt`, `ChatScreen.kt`, `ModelsScreen.kt`, `MemoryScreen.kt`, `SettingsScreen.kt`) for null-safety, coroutine exception handling, network timeouts, cleartext HTTP localhost permissions (for `127.0.0.1:11434` Termux/Ollama), and runtime permissions (Microphone, Camera/Vision, Storage).
2. **Server & PWA Web UI (`server/` & `web/`):**
   - Audit `server/server.js`, `server/brand.js`, `server/lib/providers.js`, `server/lib/engine.js`, `server/lib/gguf.js`, and `web/app.js`, `web/index.html`, `web/app.css`, `web/sw.js`.
   - Fix any dead routes, broken event listeners, service-worker caching bugs, or unimplemented UI buttons.
3. **Automated Test & Retest Loop:**
   - Run `node --test test/server.test.js` and `python3 test/e2e_ui.py` (using `test/fake-llama-server.js` and a mock Ollama responder for `inomokgoko/icynigma.ai` and `qwen2.5`).
   - Fix every failing assertion or edge case, then **retest a second time** to confirm 100% pass rate.

---

### 3. UNIFY OFFICIAL SITE PACK, CRUD SCRIPTS, 2026 KNOWLEDGE & PERSISTENT MEMORY
- **Ingest `Icynigma_Official_Site_Update_Pack.zip`:**
  - Apply `01_MASTER_MEMORY_PROFILE.md`, `02_KNOWLEDGE_BASE_SPEC.md`, `03_SKILLS_CATALOG.md`, `04_TOOLS_REGISTRY.md`, and `05_IMPLEMENTATION_AND_QA_CHECKLIST.md` into the core system prompts, knowledge base, and database memory engine across both Web and Android (`MemoryScreen.kt` + `drizzle/schema.ts`).
  - Ground the AI in **November 2026** (`new Date().toUTCString()`), full awareness of **Iconic Media Entertainment (IME)**, and its evolution toward the **[R.I] (Rogue Intelligence) System**.
- **Integrate `rogue-core-crud-files.zip` & Automations (`Actions.kt`):**
  - Wire `rogue-files.sh`, `rogue-files-create.sh`, `rogue-files-read.sh`, `rogue-files-update.sh`, `rogue-files-delete.sh`, and `rogue-files-list.sh` into the local workspace/Termux automation bridge and Android `Actions.kt` so the agent can safely perform file CRUD automations when authorized.

---

### 4. CONNECTORS, MCPs (MODEL CONTEXT PROTOCOL), APIS & FREE CLOUD/BROWSER ACCESS
- **MCP (Model Context Protocol) & Connectors Hub:**
  - Implement a standardized **MCP Client & Connectors Registry** (`server/_core/mcp-client.ts` + Android `CoreClient.kt` bridge) supporting stdio and SSE/HTTP MCP servers, webhooks, GitHub, and custom REST connectors, with a clean UI status panel in Settings so users can connect/toggle external MCP tools seamlessly.
- **Zero-Cost Cloud Compute & Headless Browser Access:**
  - Equip Icynigma.ai with free real-time internet & browser access (`live_browser_search` & `read_webpage` via headless Chromium/Playwright + DuckDuckGo/SearXNG + Jina Reader `https://r.jina.ai/`) plus an isolated code execution sandbox (`RISandboxPanel.tsx`) so it can research live 2026 current affairs, financial/crypto/forex data, and execute code at $0 API cost.

---

### 5. STRICT IME ACCOUNT GATING & GUEST LIMITS
Enforce on both Frontend UI and Backend Middleware (and sync account state in the Android APK):
- **Unauthenticated Guests:**
  - **NO ElevenLabs Voice & NO 3D Live Avatar:** Lock ElevenLabs TTS playback and 3D Live Mode; prompt guests to sign in with their **IME Account**.
  - **NO File or Image Uploads:** Disable attachment/camera upload triggers for guests and reject upload payloads on the backend.
  - **Strict 7,000-Character Question Limit:** Show a live character counter (`X / 7,000`) and hard-block messages exceeding 7,000 characters with an IME Sign-Up prompt.
- **Signed-In IME Account Holders:**
  - Full **ElevenLabs Neural Voice**, interactive **3D Live Avatar (`NIGMA-01`)**, unlimited prompt length, full multimodal Vision/File uploads, persistent cross-session memory, MCP connectors, and Cloud Sandbox tools.

---

### 6. OBSIDIAN CYBER-MINIMALISM THEME, LOGO, 8 USER AVATARS & 3D MASCOT (`NIGMA-01`)
- **Visual Identity & Dead-Button Purge:**
  - Audit every window, modal, and screen on Web and Android (`ChatScreen.kt`, `ModelsScreen.kt`, `MemoryScreen.kt`, `SettingsScreen.kt`). **Remove every non-working button or placeholder toggle.**
  - Apply the **Obsidian Cyber-Minimalism** palette (`#07080B` Abyssal Obsidian canvas, `#11131A` Graphite Alloy surfaces, `#00F0FF` Cryo-Ice Cyan primary accent, `#FF2A6D` → `#7000FF` Rogue gradient) and the fractured-hexagon **Icynigma.ai** logo across Web, PWA icons, and Android launcher resources.
- **8 Custom User Avatars (4 Male & 4 Female):**
  - Add 8 bespoke cyber-illustrated avatars across **Alien, Mythology, Sci-Fi, Esoteric, and Saga Anime / Susanoo** themes:
    - *Male (4):* Astral Susanoo, Xenon Sovereign, Chronos Arcanist, Valkyrie-09 Commander
    - *Female (4):* Amaterasu Nova, Nebula Empress, Seraphim Susanoo, Aether Oracle
- **Interactive 3D Mascot / AI Avatar (`NIGMA-01`) in Live Mode:**
  - Replace flat Gemini/GPT-style voice orbs with an interactive **3D Live Avatar (`NIGMA-01`)** (Three.js/WebGL on Web + animated Compose/Canvas/3D view on Android) featuring a floating obsidian-ceramic bust, smoked-glass visor, expressive animated LED eyes, three orbiting fractured-hexagon crown shards, and real-time audio-reactive waveform sync during ElevenLabs speech (`Idle`, `Listening`, `Thinking`, `Speaking`).

---

### 7. FINAL VERIFICATION REPORT
Run full build and test suites across all targets (`pnpm check`, `pnpm test`, `pnpm build`, `node --test test/server.test.js`, `python3 test/e2e_ui.py`, and Android Gradle build/lint). Provide a complete, itemized QA verification report proving every component passed testing and retesting.
```