# ICYNIGMA.AI — APK & UNIFIED PLATFORM TECHNICAL AUDIT & QA MATRIX
**Packages Audited:**
1. `icynigma-ai.zip` (75 files — Android Kotlin APK, Node.js Server, Web PWA, Test Suite)
2. `Icynigma_Official_Site_Update_Pack.zip` (7 files — Memory, Knowledge Base, Skills, Tools, QA Specs)
3. `rogue-core-crud-files.zip` (7 files — Termux/Linux Shell CRUD Automation Suite)
4. `icynigma-platform` (`Icynigma (2).zip` — Full-Stack Web App)

---

## 1. ARCHITECTURAL AUDIT OF `icynigma-ai.zip` (APK + SERVER + WEB)

Based on the full file manifest of `icynigma-ai.zip`, the project is cleanly structured into a **3-tier hybrid architecture** (Native Android Jetpack Compose APK + Local Node.js Server + Offline-capable PWA), with several critical integration points that Manus must verify and harden during its test-and-retest pass:

### A. Model Routing & Fallback (`providers.js`, `engine.js`, `LlmClient.kt`, `AppVm.kt`, `ModelsScreen.kt`)
* **Required Default Configuration:**
  * **Default AI Brain:** `inomokgoko/icynigma.ai` via **Ollama** (`http://127.0.0.1:11434`).
  * **Local Model Picker:** Must dynamically list the user's existing `inomokgoko` Ollama models (`inomokgoko/icynigma.ai`, `inomokgoko/icynigma-ri:beta`, `inomokgoko/icynigma-ri-vision:beta`, `inomokgoko/icynigma-ri-coder:beta`) alongside local `.gguf` files stored in `GgufStore.kt` / `gguf.js`.
  * **Fallback Engine:** Must normalize the fallback model tag to **`qwen2.5:latest` / `qwen2.5:7b`** (Ollama) and **`Qwen2.5-7B-Instruct-Q4_K_M.gguf`** (standalone offline GGUF). *(Note: Ensure the tag is `qwen2.5` rather than `qwen2.5b`, as Ollama and Hugging Face publish the 2.5 series under `qwen2.5`.)*
* **Offline Without Ollama (`gguf.js` & `Gguf.kt`):**
  * Verify that `Gguf.kt` / `GgufStore.kt` on Android and `server/lib/gguf.js` on Node can load local `.gguf` weights directly without requiring the Ollama daemon to be active.

### B. Android APK Build & Runtime Checklist (`android/`)
* **Gradle Wrapper Verification:** `icynigma-ai/android/` contains `build.gradle.kts`, `settings.gradle.kts`, and `app/build.gradle.kts`, while `gradlew` is omitted from the root listing. Manus must verify/generate the Gradle wrapper (`gradle wrapper`) inside `icynigma-ai/android/` so both `scripts/build-apk.sh` and `.github/workflows/build-apk.yml` compile the APK reliably.
* **Localhost Cleartext Traffic (`AndroidManifest.xml`):** Because the Android APK communicates with local Termux/Ollama (`http://127.0.0.1:11434`) and the local Node server (`server.js`), Manus must verify `android:usesCleartextTraffic="true"` (or a `network_security_config.xml` permitting `127.0.0.1` / `localhost`) is enabled in `AndroidManifest.xml` so Android 9+ does not block local Ollama requests.
* **Permissions & Hardware Bridges:** Verify runtime permission prompts in `MainActivity.kt` / `AppVm.kt` for:
  * `RECORD_AUDIO` (Live Voice & Speech-to-Text)
  * `CAMERA` & `READ_MEDIA_IMAGES` (Vision multimodal input)
  * `INTERNET` & `ACCESS_NETWORK_STATE` (Cloud/Ollama/MCP connectivity)

### C. Unifying the Official Site Pack & CRUD Scripts
* **Knowledge & Memory Sync (`Icynigma_Official_Site_Update_Pack.zip`):** Merge `01_MASTER_MEMORY_PROFILE.md` and `02_KNOWLEDGE_BASE_SPEC.md` into both `MemoryScreen.kt` (Android) and `drizzle/schema.ts` (Web) so the AI retains persistent cross-session context and November 2026 awareness.
* **Tools, Skills & CRUD Automations (`03_SKILLS_CATALOG.md`, `04_TOOLS_REGISTRY.md`, `rogue-core-crud-files.zip`):** Register `rogue-files.sh` (`create`, `read`, `update`, `delete`, `list`) inside `server/server.js` and `android/.../agent/Actions.kt` with strict path-traversal sandboxing.

---

## 2. MANDATORY END-TO-END TEST & RETEST CHECKLIST FOR MANUS

Manus must execute and verify every row below in two full passes (**Pass 1: Initial Test & Fix** → **Pass 2: Clean Retest**):

| Subsystem | Target Files | Verification & Retest Criteria |
| :--- | :--- | :--- |
| **Default AI Brain & Fallback** | `providers.js`, `engine.js`, `AppVm.kt`, `LlmClient.kt`, `ModelsScreen.kt` | Boots with `inomokgoko/icynigma.ai` (Ollama); lists all `inomokgoko` R.I models; falls back cleanly to `qwen2.5` when primary is unavailable. |
| **Offline Mode (No Ollama)** | `gguf.js`, `Gguf.kt`, `GgufStore.kt`, `gguf-manager.ts` | Generates responses from local `.gguf` file with Ollama process completely stopped. |
| **Android APK Compilation** | `android/build.gradle.kts`, `app/build.gradle.kts`, `build-apk.sh` | `./gradlew assembleDebug` (or `gradle assembleDebug`) succeeds with zero Kotlin compilation or resource errors. |
| **UI, Windows & Settings** | `ChatScreen.kt`, `SettingsScreen.kt`, `MemoryScreen.kt`, `web/app.js` | Every button, tab, modal, and theme switch works; zero dead buttons or unhandled exceptions. |
| **TTS & 3D Live Avatar** | `LiveAvatar.tsx`, `TTSPlayer.tsx`, `elevenlabs.ts`, `AppVm.kt` | ElevenLabs voice + 3D `NIGMA-01` Live Avatar activate for signed-in IME accounts; locked for guests. |
| **Guest vs. IME Auth Gating** | `routers-ai.ts`, `routers-tts.ts`, `AIChatBox.tsx` | Guests are strictly capped at **7,000 characters**, blocked from file/image uploads, and blocked from voice. |
| **Vision & Multimodal** | `ChatScreen.kt`, `LlmClient.kt`, `web/app.js` | Image attachment & camera capture encode properly and route to vision-capable model (`inomokgoko/icynigma-ri-vision:beta` / `Qwen2.5-Omni`). |
| **MCPs, Connectors & APIs** | `server.js`, `CoreClient.kt`, `Http.kt`, `dataApi.ts` | Health checks, live web/browser search (`2026` current affairs), MCP tool discovery, and `rogue-files*.sh` CRUD actions execute cleanly. |
| **Automated Test Suites** | `test/server.test.js`, `test/e2e_ui.py`, Vitest (`pnpm test`) | All unit, API, and headless browser E2E tests pass on both Test Pass 1 and Retest Pass 2. |