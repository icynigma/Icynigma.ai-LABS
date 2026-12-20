# Icynigma.ai v1.2.0 Release Notes

**Release Date:** December 20, 2026  
**Domain:** [icynigma.co.za](https://icynigma.co.za)  
**Platforms:** Android (`v1.2.0`, `versionCode 4`) & Web Workspace (`web-app/`)

---

## Highlights

### 1. Cross-Platform Speech Synthesis & Voice Picker (Android + Web)
- Added Speech Rate (`0.60x–2.00x`), Voice Pitch (`0.70x–1.40x`), **Voice Picker** (`TextToSpeech.voices` on Android; `speechSynthesis.getVoices()` on Web), **Reset 1.0x**, and **Test Voice / Stop** controls in **Settings**.
- Synced `ttsSpeechRate`, `ttsPitch`, and `ttsVoiceName` through Android DataStore and Firestore `UserProfile`.

### 2. Automatic Firestore Cloud Restore on Sign-In
- Signing in with Google (or tapping **Restore** in Settings) now cursor-fetches the user's cloud profile, custom Saved Prompt Templates, and Vault facts and merges them idempotently into Room & DataStore (without duplicating presets or existing rows) before pushing local-only additions back in `WriteBatch` commits.
- Updated `firestore.rules`, `firebase-blueprint.json`, and `firestore.test.js` with bounded validation for TTS preferences and deployed rules to the live project.

### 3. Mobile-First & Tablet/Desktop Multi-Column Optimization
- **Android (`ObsidianScaffold.kt`)**: Added `adaptiveItemPair` and `adaptiveGridItems` so `SettingsScreen`, `ModelsScreen`, and `MemoryScreen` automatically arrange into spacious 2-column layouts at `>= 760.dp` while preserving compact phone layouts.
- **Web (`web-app/`)**: Added `100dvh`, `viewport-fit=cover`, safe-area padding, anti-zoom mobile `16px` inputs, `>= 44px` touch targets, and multi-column desktop/tablet grids across Chat, Live, Models, Memory, Settings, and Terminal.

### 4. Documentation Accuracy Cleanup
- Cleaned stale references to removed legacy side modules across `README.md`, `GEMINI.md`, `docs/ARCHITECTURE_AND_FEATURES.md`, `docs/CONTROLROOM_AND_CODEREDDIT.md`, `docs/MANUS_WEB_APP_MASTER_GUIDE.md`, and `docs/MANUS_UPGRADE_PROMPT.md`.

---

## Publishing & Mirroring v1.2.0

```bash
# Push to GitHub (triggers .github/workflows/release.yml)
bash scripts/push_to_github.sh https://github.com/inomokgoko/Icynigma.ai-LABS.git

# Mirror all branches & tags to Gitea
bash scripts/mirror_to_gitea.sh https://<your-gitea-host>/<your-username>/Icynigma.ai-LABS.git
```
