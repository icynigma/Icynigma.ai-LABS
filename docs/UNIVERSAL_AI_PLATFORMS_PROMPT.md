# Universal AI Platforms Prompt & Deployment Guide (Replit, Lovable AI, AI Edge Gallery, Manus & Bolt)

> **Export Archives Available:**
> - `icynigma-manus-web-export.zip` — Standalone Web Edition with full `.git/` commit history on branch `main`.
> - `icynigma-controlroom-full-release.zip` — Full monorepo (Android Kotlin/Compose + React Vite Tailwind Web Edition + `.git/` history + documentation).

---

## 1. Universal AI Prompt (Copy-Paste into Replit, Lovable AI, AI Edge Gallery, Manus, Bolt.new, v0)

Copy and paste this universal prompt into any AI coding platform to build, run, test, and deploy **Icynigma.ai [R.I] v2.1 FROSTBITE**:

```text
ROLE & OBJECTIVE
You are building, upgrading, and deploying Icynigma.ai [R.I] v2.1 FROSTBITE using the provided repository or `icynigma-manus-web-export.zip` archive containing the complete React 19 + Vite 6 + Tailwind CSS v4 Single Page Application and its Git commit history on branch 'main'.

CORE INVARIANTS & PLATFORM PARITY
1. Five-Primary-Tab Layout: Maintain exactly 5 navigation tabs (`chat`, `live`, `models`, `memory`, `settings`) in both the Desktop Navigation Rail (>= 768px) and Mobile Bottom Bar (< 768px).
2. Side Workspaces: Keep ControlRoom (Open-Jarvis simulator & Graphify Inspector) and CodeReddit (IDE community browser & Module Health Audit) accessible as non-breaking pop-in side modules launched from Settings cards and Chat slash commands (`/control`, `/controlroom`, `/codereddit`).
3. Universal 4 Liquid Glass 3D Themes: Ensure all UI components dynamically consume CSS variables from `[data-theme="..."]` (`void_obsidian`, `cryo_frost_glass`, `solar_amber_forge`, `alabaster_jade_prism`) with smooth CSS transitions (`0.35s ease`) on theme switches.
4. Persistence & Sync: Maintain dual IndexedDB stores (`IcynigmaCoreStore` and `ControlRoomGraphStore`) and the idempotent bidirectional `WebDataSyncWorker` (15-min periodic + event-driven sync with anti-echo provenance tags).
5. Voice & Camera: Support Web Speech API speech-to-text voice input in ChatView composer, Web Speech synthesis with barge-in stop, and WebRTC webcam luma telemetry / snapshots in LiveView.

EXECUTION & VERIFICATION
1. Run `npm install` to install dependencies.
2. Run `npm run lint` (`tsc --noEmit`) to verify 0 TypeScript errors.
3. Run `npm test` (`vitest run`) to verify all Vitest specs pass with `fake-indexeddb`.
4. Run `npm run build` (`tsc -b && vite build`) to produce a clean production bundle in `dist/` with SPA fallback rules (`_redirects`, `vercel.json`).
```

---

## 2. Replit Deployment Guide

1. **Import Project**:
   - Create a new project in Replit (Node.js / React template).
   - Upload and extract `icynigma-manus-web-export.zip` (or import via GitHub repo `Icynigma.ai-LABS`).
2. **Configure Run & Build Commands**:
   - In `.replit` (or Shell):
     ```toml
     run = "npm run dev -- --host 0.0.0.0 --port 5173"
     build = "npm run build"
     ```
3. **Run & Test**:
   - Run `npm install && npm run dev` in the Replit Shell. Replit will open the live web app preview instantly.
   - Run `npm run lint && npm test && npm run build` to verify production builds.

---

## 3. Lovable AI & Bolt.new / v0 Import Guide

1. **Upload Archive**:
   - Drag and drop `icynigma-manus-web-export.zip` into the Lovable / Bolt chat workspace or connect your GitHub repo `Icynigma.ai-LABS`.
2. **Prompt the AI**:
   - Paste the **Universal AI Prompt** from Section 1 above.
   - Lovable / Bolt will parse the React + Vite + Tailwind structure, recognize the 5-tab glass UI, IndexedDB Graphify stores, and Web Speech voice input, and render the live app preview.

---

## 4. AI Edge Gallery & Standalone APK Build (Android Companion)

If building the native Android companion (`app/`) in an environment supporting Android SDK / Gradle:
```bash
# Run JVM unit, Robolectric UI, and WorkManager sync tests
gradle :app:testDebugUnitTest

# Build standalone signed debug APK
gradle assembleDebug
```
The resulting APK can be uploaded to **AI Edge Gallery** or distributed as a standalone Android application.
