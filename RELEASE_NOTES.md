# Icynigma.ai v1.0.0 Release Notes

**Release Date:** December 20, 2026  
**Domain:** [icynigma.co.za](https://icynigma.co.za)  
**Platforms:** Android (Kotlin + Jetpack Compose) & Web (React + TypeScript + Vite)

---

## Highlights

### 1. Adaptive 5-Scene Animations Inside the Prompt Bar
- The 5 rotating interactive mini-scenes now live directly **inside** the empty chat prompt bar, clipped cleanly to the input border, and disappear immediately as soon as you start typing.
- Rotates cleanly to a fresh mini-scene **after every 5th user prompt**:
  1. **Alien Abduction & Laser Dogfight** — Patrolling mothership with rising tractor-beam rings, levitating targets, figure-8 interceptor saucer, laser exchange, and tap-to-shoot blasts.
  2. **Orbital Signal Relay** — Rotating dish transmitting live telemetry packets to orbiting satellites.
  3. **Quantum Core Reactor** — Spinning orbital lattice rings with reactive shockwave pulses.
  4. **Cyber Asteroid Runner** — Dodging cyber ship firing forward bolts through drifting wireframe asteroids.
  5. **Deep-Space Sonar Radar** — Sweeping radar beam lighting up tactical blips with tap-to-ping rings.
- **Live Mood & Theme Adaptation**: Colors, speed, and compact top-right status pills adapt automatically to Offline, Original iEnigma AI, External Cloud LLMs, Local Engines, and Hacker Mode.

### 2. Real-Time Reactive Audio Frequency Wave Visualizer
- Added a layered harmonic sine wave + 32-band symmetrical frequency spectrum canvas in **LiveView** across both Voice Stage and Face-to-Face Live modes.
- Includes live dB/level telemetry, theme-matched glow, and a compact inline recording wave strip above active mic and call controls.

### 3. Icynigma Hacker Mode (Renamed from Developer Mode)
- Tapping the app title 5 times in Settings unlocks **Icynigma Hacker**, revealing the Termux-style Linux CLI and private pinned memories.
- Unlocking automatically switches the **entire app UI** into a cohesive green-on-black **JetBrains Mono** terminal theme with sharper corner geometry.
- Added a **Hacker UI Theme** switch inside Settings so unlocked users can toggle freely between Hacker Mode UI and any of the 4 Liquid Glass 3D presets.

### 4. Always-On Default iEnigma AI & Seamless Fail-Safe Fallback
- New guests and signed-in users start immediately on working free **iEnigma AI** (`ienigma-ai/default`) with no blocking setup dialog and a one-tap return card in Models.
- Unified **iEnigma AI** system prompt is applied across every provider (DeepSeek, Gemini, OpenAI, Anthropic, OpenRouter, custom APIs, local Ollama, and zero-key free cloud).
- Placeholder `.env` values are ignored so unconfigured cloud providers fail fast.
- Verified with live connection-failure simulations: HTTP 502/503 errors and refused TCP sockets on custom API endpoints cascade seamlessly into **iEnigma AI** cloud fallback (Firebase AI Logic → zero-key Pollinations) with full conversation history intact.
- Settings includes an `ExposedDropdownMenu` quick-fill hub for OpenAI, Anthropic, OpenRouter, and custom API endpoints.

### 5. Security & Firebase Hosting Hardening
- **Firebase Hosting (`firebase.json`)**: Added strict `Content-Security-Policy`, `Strict-Transport-Security`, `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy`, `Permissions-Policy`, and `Cross-Origin-Opener-Policy` headers.
- **Default-Deny Firebase Rules**: Added `firestore.rules` and `storage.rules` blocking unauthenticated access by default.
- **Android Security**: Enforced HTTPS globally in `network_security_config.xml` and `AndroidManifest.xml` (loopback-only HTTP permitted for local Ollama / `llama-server`), and excluded DataStore preference files holding user API keys from Android cloud backups and device transfers.
- **Web Storage Hygiene**: Stripped plaintext API keys before saving web preferences to `localStorage` so secrets stay in memory only for the active browser session.

---

## Publishing This Release on GitHub

```bash
git add .
git commit -m "chore(release): prepare Icynigma.ai v1.0.0"
git tag -a v1.0.0 -m "Icynigma.ai v1.0.0"
git push origin main --tags
```

Pushing the `v1.0.0` tag triggers `.github/workflows/release.yml`, which verifies both Android and Web builds and publishes the GitHub Release with attached artifacts.
