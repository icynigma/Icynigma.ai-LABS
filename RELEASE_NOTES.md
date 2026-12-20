# Icynigma.ai v1.1.0 Release Notes

**Release Date:** December 20, 2026  
**Domain:** [icynigma.co.za](https://icynigma.co.za)  
**Platforms:** Android (`v1.1.0`, `versionCode 2`) & Web Workspace

---

## Highlights

### 1. Swipeable Saved Prompt Templates Bottom Sheet (Offline Room)
- Open **Templates** directly from the Chat composer chip bar to swipe through built-in starter presets and your own saved prompt templates stored offline in Room (`prompt_templates` table, schema v5 with non-destructive `MIGRATION_4_5`).
- **Tap to Fill**: Selecting any template loads its text straight into the Chat prompt bar (dismissing the embedded idle animation automatically) so you can customize `[placeholders]` before sending.
- **Full CRUD & Filtering**: Search by keyword, filter by category (`All`, `Coding`, `Writing`, `Strategy`, `Creative`, `Custom`), create new templates, edit existing ones with inline validation, delete with confirmation dialog, and restore starter presets anytime.

### 2. Firebase Cloud Database, Google Sign-In Sync & AI Logic (Free Tier)
- Created `firebase-blueprint.json` and deployed hardened zero-trust `firestore.rules` (strict `/users/{userId}/...` ownership isolation, schema/enum/size bounds, immutable `userId`/`createdAt`, `<= request.time` timestamp validation, and default-deny fallback) targeting the named database `ai-studio-android-icynigma-5fa2f3de-bb13-449b-b5d8-78eb7a6c07a1`.
- Added **Google Sign-In via Jetpack Credential Manager** (`GetSignInWithGoogleOption` + silent `GetGoogleIdOption`) and `FirestoreCloudRepository` to sync user profiles, prompt templates, and vault memories in the background while keeping Room 100% offline-first for guests.
- Confirmed **Firebase AI Logic** (`Firebase.ai` + App Check) is active with zero API keys required on the free Spark tier, hardened with explicit `thinkingConfig` (`ThinkingLevel.LOW` for `gemini-3.8-flash`, `ThinkingLevel.MINIMAL` for `gemini-3.5-flash-lite`).
- Verified `configureAppCheck(this, intent)` runs before `setContent` in `MainActivity.onCreate()`, matching `google-services.json` SHA-1 fingerprint and strict Hosting headers in `firebase.json`.
- Added `firestore.test.js` security rule unit tests covering unauthenticated denial, cross-user isolation, ghost fields, ID poisoning, and timestamp guards.

### 3. Documentation Cleanup
- Confirmed the previously referenced **CodeReddit** module is not present in the codebase and removed stale references from `GEMINI.md`.

### 4. Carried Over from v1.0.0
- 5 rotating adaptive idle prompt animations embedded directly inside the empty Chat prompt bar (disappear as soon as you type).
- Always-on default **iEnigma AI** with unified system prompt and verified HTTP 502/503 + `ConnectException` failover across custom APIs.
- Real-time reactive audio frequency wave visualizer in LiveView.
- **Icynigma Hacker** green-on-black `JetBrains Mono` terminal theme with Settings toggle.

---

## Publishing v1.1.0 on GitHub

```bash
git add .
git commit -m "feat(v1.1.0): add offline prompt templates sheet, harden Firebase thinkingConfig, clean up docs"
git tag -a v1.1.0 -m "Icynigma.ai v1.1.0"
git push origin main --tags
```

Pushing the `v1.1.0` tag triggers `.github/workflows/release.yml`, which verifies both Android and Web builds and publishes the GitHub Release with attached artifacts.
