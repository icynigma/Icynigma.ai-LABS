# Autonomous Web Upgrade Prompt — Icynigma.ai (`web-app/` + Android Parity)

> Copy and paste the prompt block below when upgrading or deploying the `web-app/` React + Vite + Tailwind v4 SPA so all features stay aligned with the Android companion.

---

```text
ROLE & OBJECTIVE
You are maintaining and upgrading the Icynigma.ai Web App inside `web-app/` (React 19 + Vite 6 + Tailwind v4), maintaining parity with the Android Kotlin/Compose app (`app/`).
Preserve every working feature, keep the 5-tab shell + `terminal` route intact, apply all 4 Liquid Glass 3D themes universally, preserve mobile safe-area responsiveness and tablet/desktop multi-column grids, and keep Speech Synthesis controls wired to Chat and Live playback.

================================================================================
1. HARD INVARIANTS
================================================================================
1. Keep the Web Edition self-contained inside `web-app/` (`package.json`, `vite.config.ts`, `tsconfig.json`, `index.html`, `src/`).
2. NEVER modify Android Gradle files (`app/build.gradle.kts`, `debug.keystore`, `signingConfigs`, `localRoboDir`), `GEMINI.md`, or `metadata.json`.
3. Keep `web-app/node_modules/` and `web-app/dist/` excluded in `.gitignore`.
4. Keep 5 primary navigation tabs (`chat`, `live`, `models`, `memory`, `settings`) in both the Desktop Navigation Rail (>= 768px) and Mobile Bottom Navigation Bar (< 768px), plus `terminal` as a secondary route.
5. Never persist plaintext API keys in `localStorage`.

================================================================================
2. MANDATORY FEATURES TO PRESERVE
================================================================================
1. Universal 4-Theme Liquid Glass 3D CSS (`src/index.css`, `src/types/models.ts`):
   - `void_obsidian`, `cryo_frost_glass`, `solar_amber_forge`, `alabaster_jade_prism`.
2. Clean-Slate IndexedDB (`src/storage/indexedDbStores.ts`):
   - `IcynigmaCoreStore` isolating `threads`, `messages`, `memory_facts`, `ai_session_memories`, and `mcp_connectors`.
3. Speech Synthesis & Cross-Device UI (`src/services/webSpeechAndCam.ts`, `src/components/`):
   - Rate (`0.6x–2.0x`), Pitch (`0.7x–1.4x`), system Browser Voice Picker, Reset `1.0x`, and Test Voice / Stop controls.
   - `100dvh`, `viewport-fit=cover`, safe-area padding, >= 44px touch targets, `16px` mobile inputs, and `lg:grid-cols-2` / `lg:grid-cols-3` wide viewports.

================================================================================
3. VERIFICATION GATES
================================================================================
1. `npm --prefix web-app run lint` (0 errors)
2. `npm --prefix web-app test` (all Vitest specs pass)
3. `npm --prefix web-app run build` (clean `web-app/dist/`)
```
