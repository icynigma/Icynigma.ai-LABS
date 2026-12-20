# Changelog

All notable changes to **Icynigma.ai** are documented in this file.
Format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and [Semantic Versioning](https://semver.org/).

## [1.0.0] - 2026-12-20

### Added
- **Adaptive 5-Scene Idle Prompt Stage**: Cycles through Alien Abduction & Laser Dogfight, Orbital Signal Relay, Quantum Core Reactor, Cyber Asteroid Runner, and Deep-Space Sonar Radar every 5th user prompt.
- **Live Connectivity & Model Mood Engine**: Uses Android `ConnectivityManager.NetworkCallback` and active route state to shift prompt animation colors, pace, and badges across Offline, Original AI, Cloud LLM, Local Engine, and Hacker Mode.
- **Real-Time Audio Frequency Wave Visualizer**: Layered harmonic waves and 32-band symmetrical spectrum bars in LiveView plus compact inline voice recording waveform strip.
- **Icynigma Hacker Mode UI**: Full green-on-black `JetBrains Mono` terminal theme with sharp corners, automatically activated on 5-tap unlock with a toggle switch in Settings.
- **First-Run Starter Model Picker**: Prompts new users to pick from the top 5 public Apache 2.0 models before chatting.
- **Firebase Hosting Hardening & Default-Deny Rules**: Security headers in `firebase.json`, plus `firestore.rules` and `storage.rules`.
- **GitHub Release Kit**: Tag-triggered `.github/workflows/release.yml`, `RELEASE_NOTES.md`, `CHANGELOG.md`, and `SECURITY.md`.

### Changed
- Renamed **Icynigma Developer** mode to **Icynigma Hacker** across UI labels, hints, and status banners.
- Replaced MCP recommendation cards with a clean `ExposedDropdownMenu` quick-fill API hub for OpenAI, Anthropic, OpenRouter, and custom endpoints.
- Saved newly added and learned memories unpinned by default while keeping pinned memories hidden unless Hacker Mode is unlocked.

### Security
- Disabled global cleartext HTTP in `AndroidManifest.xml` and `network_security_config.xml` (loopback-only exception retained for local model servers).
- Excluded `datastore/icynigma_prefs.preferences_pb` from Android Auto Backup and Android 12+ cloud backups/device transfers.
- Stripped plaintext API keys before persisting web app preferences to `localStorage` (session memory only).
- Verified placeholder `.env` values are ignored cleanly and never sent to external APIs.
