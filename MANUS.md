# MANUS.md — Icynigma.ai Self-Contained Execution & Recreation Spec

## Overview
**Icynigma.ai** is an advanced Kotlin + Jetpack Compose (Material 3) Android & Web AI platform featuring:
- **5-Tab Workspace**: Chat, Live (MIAI 3D anime companion with direct camera eye contact, dual specular catchlights, natural blinking, RMS lip-sync, and toggleable Spoken Voice Priority subtitles), Models (Zero-URL Ollama + Free Cloud Tier + Loci `.gguf`), Memory (Vault facts, Session Memories), and Settings (Apple Duo-style Frosted Translucent Quartz 3D Liquid Glass themes).
- **Universal Drop-In API Hub**: Supports Google AI Studio (Gemini), ChatGPT, Claude / Claude Code, Open Code, Mistral, DeepSeek, Hugging Face, OpenRouter, Groq, and custom/llama-server URLs.
- **Interactive Linux Terminal**: Managed daemons (`ollama serve`, `llama-server`, `tor`) with SOCKS5 proxy routing (`AppNetworkProxy`).
- **Cloud Persistence & AI Logic**: Firebase Firestore, Google Sign-In via Credential Manager, and Firebase AI Logic (`Firebase.ai`) with App Check.

---

## Quickstart & Build Instructions

### Prerequisites
- Android SDK 36 (compileSdk = 36, targetSdk = 36, minSdk = 24)
- Java 11 / Gradle (Kotlin DSL)
- Node.js & Vitest (for Web edition)

### Key Build & Test Commands
- **Run Android JVM Unit & Robolectric Tests**:
  ```bash
  gradle :app:testDebugUnitTest
  ```
- **Compile Android App**:
  ```bash
  compile_applet
  ```
- **Run Web Tests**:
  ```bash
  npm test
  ```
- **Build Web Edition**:
  ```bash
  npm run build
  ```

---

## Architecture & Project Structure
- `app/src/main/java/com/example/`
  - `MainActivity.kt` — Edge-to-edge host, theme-aware system bars, navigation graph.
  - `ui/AppViewModel.kt` — Central MVVM state orchestrator.
  - `ui/base/ObsidianScaffold.kt` — Adaptive Navigation Bar / Rail & 3D Glass panels.
  - `ui/theme/` — Theme presets (`Void Obsidian`, `Cryo Frost Glass / Frosted Quartz`, `Solar Amber Forge`, `Alabaster Jade Prism`).
  - `ui/screens/` — Chat, Live, Models, Memory, Settings, Terminal.
  - `ui/components/BrandArtwork.kt` — 3D Anime Living Companion portrait with Holographic Matrix Particle Burst Easter egg (`tap-to-trigger`).
  - `domain/` — Universal AI Router, Drop-In API Client, Local Offline Agent Engine.
  - `data/` — Room DB (`IcynigmaDatabase`), Daos, Repositories, SettingsStore, Ollama/Gemini clients.
  - `firebase/` — Firebase App Check config.
- `web-app/` — Full responsive React + TypeScript companion web edition mirroring all mobile features.

---

## Environment & Secrets
- Managed via `.env` / `.env.example` and Secrets Gradle Plugin (`BuildConfig`).
- Firebase configured via `google-services.json` and `firebase_applet_config.xml`.
