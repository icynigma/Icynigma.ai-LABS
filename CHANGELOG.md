# Changelog

All notable changes to **Icynigma.ai** are documented in this file.
Format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and [Semantic Versioning](https://semver.org/).

## [1.2.0] - 2026-12-20

### Added & Upgraded
- **Speech Synthesis Controls & Voice Picker (Android + Web)**:
  - **Android**: Added `Voice Picker` dropdown (`TextToSpeech.voices`), expanded Speech Rate (`0.6x–2.0x`), Pitch (`0.7x–1.4x`), and `Reset 1.0x` button in `SettingsScreen`, persisted via DataStore (`tts_voice_name`) and synced cleanly to Firestore `UserProfile` (`ttsSpeechRate`, `ttsPitch`, `ttsVoiceName`).
  - **Web (`web-app/`)**: Added Web Speech API rate, pitch, browser voice selector, `Reset 1.0x`, and `Test Voice / Stop` playback controls wired into Chat & Live turns.
- **Automatic Cloud Restore on Sign-In (`FirestoreCloudRepository` + `IcynigmaRepository`)**:
  - Google Sign-In and the explicit `Restore` button in Settings now fetch `UserProfile`, cursor-paginated custom `PromptTemplate`s, and `MemoryFact`s from Firestore and idempotently merge them into local DataStore & Room (case-insensitive deduplication) before syncing local-only additions back in `WriteBatch` commits.
- **Cross-Device Responsive Layouts**:
  - **Android**: Added `adaptiveItemPair` and `adaptiveGridItems` in `ObsidianScaffold.kt`, upgrading `SettingsScreen`, `ModelsScreen`, and `MemoryScreen` to 2-column tablet/desktop layouts (`>= 760.dp`) while preserving compact phone ergonomics.
  - **Web**: Upgraded `index.html` (`viewport-fit=cover`), `index.css` (`100dvh`, safe-area insets, `16px` mobile inputs to prevent iOS Safari zoom), and multi-column desktop/tablet grids across Chat, Live, Models, Memory, Settings, and Terminal.
- **Security Rules, Verification & Documentation Cleanup**:
  - Validated `ttsSpeechRate` (`0.6..2.0`), `ttsPitch` (`0.7..1.4`), and `ttsVoiceName` (`<= 128`) in `firestore.rules`, expanded `firestore.test.js`, deployed live rules via `DeployRules`, added `CloudRestoreAndVoiceUiTest.kt`, bumped release to `v1.2.0` (`versionCode = 4`), and removed stale `ControlRoom` / `CodeReddit` / `DataSyncWorker` doc references.

## [1.1.1] - 2026-12-20

### Changed & Optimized (Firestore, Security Rules & Git/Gitea)
- **Firestore Query & Read Optimization**: Added bounded `.limit()` observers, cursor-based pagination (`FirestorePage<T>` with `.startAfter()` + lookahead), cache-first (`Source.CACHE`) existence checks, and session sync-digest deduplication in `FirestoreCloudRepository` so startup auth and UI reads avoid scanning full collections or rewriting unchanged items.
- **Batched Atomic Writes**: Converted `syncAllFromLocal` to chunked `WriteBatch` commits (450 ops/batch), excluded static starter presets from redundant cloud duplication by default, and added `upsertPromptTemplatesBatch`, `deletePresetTemplatesBatch`, `saveThreadWithMessagesBatch`, and `deleteThreadWithMessagesBatch`.
- **Composite Indexes**: Created `firestore.indexes.json` and wired it in `firebase.json` for `prompt_templates`, `memories`, `threads`, and `messages` filtered/sorted queries.
- **Model & Error Hardening**: Added `@get:PropertyName`/`@PropertyName` on `CloudPromptTemplate.isPreset` and `CloudMemoryFact.isPinned`, added `ChatThread` summary fields (`messageCount`, `lastMessagePreview`) to avoid subcollection reads in thread lists, rejected whitespace-only writes pre-flight, and upgraded `handleFirestoreError` to structured JSON diagnostics.
- **Zero-Trust Security Rules Hardening**: Added `isExistingDocOwner` on `get`/`delete`, non-blank string trimming validation, monotonic `updatedAt >= existing().updatedAt` guards, `ChatThread` summary validation, and `existsAfter` parent-thread integrity on `ChatMessage` creation.
- **Git & Gitea Mirroring**: Updated `scripts/push_to_github.sh` (pushes `main` + tags) and added `scripts/mirror_to_gitea.sh` + Gitea mirroring instructions in `docs/GIT_AND_GITHUB_SYNC_GUIDE.md`.

## [1.1.0] - 2026-12-20

### Added
- **Swipeable Saved Prompt Templates Sheet**: Added a Material 3 `ModalBottomSheet` in Chat featuring built-in starter presets, live search, category filter chips (`All`, `Coding`, `Writing`, `Strategy`, `Creative`, `Custom`), tap-to-fill into the prompt bar, inline create/edit form with validation, delete confirmation, and preset reset.
- **Room Schema v5 & Non-Destructive Migration**: Added `prompt_templates` table, reactive `Flow` DAO, repository CRUD/seeding helpers, and `MIGRATION_4_5` so existing local user data is preserved.
- **Firestore Cloud Schema & Google Sign-In Sync**: Added `firebase-blueprint.json`, `GoogleAuthManager` (`CredentialManager` `GetSignInWithGoogleOption` + silent `GetGoogleIdOption`), `FirestoreCloudRepository` bound to `R.string.firestore_database_id`, and a **Firebase Cloud & AI Logic** panel in Settings.
- **Security Rules Test Suite**: Added `firestore.test.js` mirroring Kotlin payloads and negative security bounds.

### Changed
- Added explicit `thinkingConfig` (`ThinkingLevel.LOW` for `gemini-3.8-flash`, `ThinkingLevel.MINIMAL` for `gemini-3.5-flash-lite`) inside `GeminiFallbackClient`.
- Bumped Android `versionCode` to `2` and `versionName` to `"1.1.0"`.
- Removed stale `CodeReddit` module references from `GEMINI.md` to match the live repository.

### Security & Verification
- Replaced default-deny `firestore.rules` with hardened zero-trust per-user rules (`/users/{userId}/...`) and deployed via Firebase RPC (`DeployRules`).
- Verified `configureAppCheck(this, intent)` initialization order, `google-services.json` package/SHA-1 alignment, `recaptcha_site_key` presence, `storage.rules`, and strict `firebase.json` Hosting headers.

## [1.0.0] - 2026-12-20

### Added
- **Adaptive 5-Scene In-Bar Prompt Animations**: Cycles through Alien Abduction & Laser Dogfight, Orbital Signal Relay, Quantum Core Reactor, Cyber Asteroid Runner, and Deep-Space Sonar Radar directly inside the empty chat prompt bar (disappears as soon as the user types), rotating every 5th user prompt.
- **Live Connectivity & Model Mood Engine**: Uses Android `ConnectivityManager.NetworkCallback` and active route state to shift prompt animation colors, pace, and badges across Offline, Original iEnigma AI, Cloud LLM, Local Engine, and Hacker Mode.
- **Real-Time Audio Frequency Wave Visualizer**: Layered harmonic waves and 32-band symmetrical spectrum bars in LiveView plus compact inline voice recording waveform strip.
- **Icynigma Hacker Mode UI**: Full green-on-black `JetBrains Mono` terminal theme with sharp corners, automatically activated on 5-tap unlock with a toggle switch in Settings.
- **Always-On Default iEnigma AI & Verified Fail-Safe**: New and signed-in users start immediately on free **iEnigma AI** (`ienigma-ai/default`) with a unified system prompt across every backend and verified HTTP 502/503 + `ConnectException` failover to `iEnigma AI` cloud safety nets.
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
