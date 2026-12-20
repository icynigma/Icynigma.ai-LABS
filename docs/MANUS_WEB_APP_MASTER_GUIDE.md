# Icynigma.ai — Web App Master Guide & Deployment Specification

**Target Platforms:** Web App (`web-app/` — React 19 + Vite 6 + Tailwind CSS v4) & Android Companion (`app/` — Kotlin + Jetpack Compose, `com.aistudio.icynigma.rxk9qv`)  
**Repository / Branch:** `Icynigma.ai-LABS` (`main`)  
**Document Purpose:** Architecture manual and non-breaking upgrade prompt for deploying and maintaining `web-app/`.

---

## 1. Ready-to-Paste Upgrade Prompt for Web Deployments

```text
ROLE & OBJECTIVE
You are upgrading the Icynigma.ai Web App inside `web-app/` (React 19 + Vite 6 + Tailwind CSS v4) while maintaining feature and theme parity with the Android Kotlin/Compose companion (`app/`).

PRIMARY DIRECTIVE — NON-BREAKING UPGRADE INTEGRITY
1. Serve the Web App from `web-app/` (`npm --prefix web-app install && npm --prefix web-app run build` -> `web-app/dist/`).
2. Preserve all 5 primary navigation tabs (`chat`, `live`, `models`, `memory`, `settings`) in both the Desktop Navigation Rail (>= 768px) and Mobile Bottom Navigation Bar (< 768px) plus the secondary `terminal` route.
3. Preserve mobile-first safe-area insets (`100dvh`, `viewport-fit=cover`, `16px` mobile inputs to avoid iOS zoom, >= 44px touch targets) and adaptive multi-column desktop/tablet grids (`lg:grid-cols-2`, `lg:grid-cols-3`, `max-w-6xl`).
4. NEVER modify Android build/signing/config files (`app/build.gradle.kts`, `debug.keystore`, `signingConfigs`, `localRoboDir`, `applicationId = "com.aistudio.icynigma.rxk9qv"`), `GEMINI.md`, or `metadata.json`.

CORE WEB CAPABILITIES TO PRESERVE
1. Universal 4-Theme Liquid Glass 3D System (`web-app/src/index.css` & `web-app/src/types/models.ts`):
   - Bind `[data-theme="..."]` CSS custom properties across all views: `void_obsidian`, `cryo_frost_glass`, `solar_amber_forge`, `alabaster_jade_prism`.
   - Zero hardcoded dark/light hex colors inside JSX components.

2. Clean-Slate IndexedDB Storage (`web-app/src/storage/indexedDbStores.ts`):
   - `IcynigmaCoreStore` stores `accounts`, `threads`, `messages`, `memory_facts`, `ai_session_memories`, `mcp_connectors` isolated per `activeAccountHandle`.

3. Hybrid Browser AI Router, Live Stage & Speech Synthesis (`web-app/src/services/`):
   - Preserve 5-Mind R.I Crew routing (`/oracle`, `/rogue`, `/forge`, `/eye`, `/pulse`, `/auto`), `/bpm`, `/key`, `/remember`, `/memories`, `/terminal`, `/sh`, `/help`.
   - Settings Speech Synthesis panel supports Speech Rate (`0.6x–2.0x`), Voice Pitch (`0.7x–1.4x`), system Browser Voice Picker, Reset `1.0x`, and Test Voice / Stop controls wired to Chat & Live speech output.
   - Strip plaintext API keys before persisting preferences to `localStorage`.

VERIFICATION GATES
1. `npm --prefix web-app run lint` -> `tsc --noEmit` exits 0
2. `npm --prefix web-app test` -> All Vitest tests pass
3. `npm --prefix web-app run build` -> Clean `web-app/dist/` bundle
```

---

## 2. Web Edition Architecture & File Map (`web-app/`)

| File | Responsibility | Key Exports & Symbols |
| :--- | :--- | :--- |
| `web-app/package.json` | Web dependencies & scripts (`dev`, `build`, `preview`, `test`, `lint`) | React 19, Lucide React, Tailwind v4, Vite 6, Vitest 3, `fake-indexeddb` |
| `web-app/index.html` | Root SPA HTML shell with `viewport-fit=cover` & mobile web-app tags | `<div id="root">` |
| `web-app/src/index.css` | 4 Liquid Glass 3D palettes, `100dvh`, safe-area padding & mobile `16px` input guard | `[data-theme="void_obsidian"]`, `.safe-top`, `.safe-bottom` |
| `web-app/src/types/models.ts` | TypeScript domain models & defaults including `ttsSpeechRate`, `ttsPitch`, `ttsVoiceURI` | `COMPANION_MIND_MODES`, `THEME_PRESETS`, `UNIVERSAL_API_PROVIDERS`, `DEFAULT_PREFERENCES` |
| `web-app/src/storage/indexedDbStores.ts` | Browser IndexedDB store isolated per user handle | `IcynigmaCoreStore` |
| `web-app/src/services/aiRouter.ts` | 5-Mind R.I routing, Studio music math, Universal API cascade & Ollama probe | `routeWebChatPrompt`, `probeOllamaModels`, `extractOrganicPreferences` |
| `web-app/src/services/webSpeechAndCam.ts` | Web `SpeechRecognition`, configurable `SpeechSynthesis` + voice list & WebRTC telemetry | `startBrowserSpeechRecognition`, `speakBrowserText`, `stopBrowserSpeech`, `getBrowserVoices`, `subscribeBrowserVoices` |
| `web-app/src/components/Living3DPortrait.tsx` | Procedural SVG 3D glassmorphic avatar | `Living3DPortrait` |
| `web-app/src/components/ChatAndLiveViews.tsx` | Adaptive Chat Switchboard + side-by-side Live Voice/Webcam workspace | `ChatView`, `LiveView` |
| `web-app/src/components/ModelsMemorySettingsViews.tsx` | Multi-column Models cascade, Memory Vault/Sessions, Speech Synthesis & Connectors | `ModelsView`, `MemoryView`, `SettingsView` |
| `web-app/src/components/TerminalView.tsx` | Linux Terminal & Local Server Bridge (`ollama`, `llama-server`, `tor`) | `TerminalView` |
| `web-app/src/App.tsx` | Responsive 5-tab Rail/Bottom Bar, browser voice subscription & safe-area shell | `App` |
| `web-app/src/__tests__/icynigmaWeb.test.ts` | Automated Vitest suite verifying memory isolation, routing & TTS defaults/bounds | 5 Vitest specs |

---

## 3. Verification & Release Commands

```bash
npm --prefix web-app run lint
npm --prefix web-app test
npm --prefix web-app run build
```
