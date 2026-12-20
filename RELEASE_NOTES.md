# Icynigma.ai v1.2.3 Release Notes

**Release Date:** December 20, 2026  
**Live Domain:** [https://icynigma.co.za/](https://icynigma.co.za/) *(GitHub Pages custom domain; `www.icynigma.co.za` and `icynigma.github.io/Icynigma.ai-LABS/` redirect here)*  
**Platforms:** Android (`versionName = "1.2.0"`, `versionCode 4`, `minSdk 24`; export schema `appVersion = "1.2.3"`) & Web Workspace (`web-app/` `2.1.0`; export schema `appVersion = "1.2.3"`)

---

## What's New in v1.2.3

- **Workspace JSON Export with Secret Redaction (Android + Web):** Added full workspace export (`WorkspaceExport.kt` and `workspaceExport.ts`) covering workspace state, saved prompt templates, and custom personas with API keys automatically redacted to `[REDACTED]`.
- **Custom Crew Persona Builder (Android + Web):** Added `CustomCrewPersona` creation, persistence (Android `SettingsStore` JSON, Web local storage), and routing integration via `HybridAiRouter.kt` and `aiRouter.ts`, with dedicated UI panels (`WorkspaceEnhancementPanels.kt` and `WorkspacePanels.tsx`).
- **Granular Audio, SFX & TTS Volume Controls (Android + Web):** Expanded `SoundEffectsEngine.kt`, `AndroidTtsService.kt`, `webSoundEffects.ts`, and `webSpeechAndCam.ts` with per-channel audio controls and TTS volume adjustment.
- **Compile & Integration Fixes:** Fixed `PromptTemplateEntity.isPreset` mapping in `WorkspaceExport.kt` and replaced `borderSubtle` with `glassTokens.panelBorderColor` in `WorkspaceEnhancementPanels.kt`.
- **Firebase AI Logic & App Check Verification:** Confirmed `MainActivity.kt` calls `configureAppCheck(this, intent)`, `GeminiFallbackClient.kt` uses `Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(...)` with 3-tier streaming/unary fallback, and `0` forbidden auth or hardcoded `BuildConfig.GEMINI_API_KEY` patterns exist in `app/src/main/`.

---

## Earlier v1.2.2 & v1.2.1 Highlights (Included)

- **v1.2.2 — Typewriter Streaming & Firestore Optimizations:** Adaptive typewriter streaming animation (blinking cursor, Skip button, reduced-motion support) across Android and Web; exact chunked `FieldPath.documentId()` `whereIn` lookups replacing the 200-doc server scan; strict `resource != null` ownership checks deployed via `firestore.rules`; 3 unused composite indexes pruned and `memories(category, isPinned ASC, updatedAt DESC)` added.
- **v1.2.1 — Upgrades, CI/CD & Custom Domain:** Upgraded `web-app/` dependencies (`vitest 5.1.2`, `vite 6.4.6`, `@vitejs/plugin-react 4.7.0`, `tailwindcss 4.3.5`, `lucide-react 1.94.0`, `@types/react 19.3.4`; 0 npm audit vulnerabilities), Node 22 LTS workflows with `workflow_dispatch`, root `CNAME` (`icynigma.co.za`), and strict exclusion of the local `icynigma-agentic-clone/` workspace and `public/assets/aistudio/` uploads.
- **v1.2.0 — Voice, Cloud Restore & Adaptive UI:** Cross-platform Speech Rate/Pitch/Voice picker synced via DataStore and Firestore, voice input lifecycle guards, idempotent Firestore cloud restore on sign-in, and responsive 2-column layouts.

---

## Verified Release Artifacts (Local Build)

| Artifact | Path | Size | SHA-256 |
| --- | --- | --- | --- |
| **Android Mobile APK (debug-signed universal)** | `.build-outputs/Icynigma.ai-v1.2.3-mobile.apk` *(from `app/build/outputs/apk/debug/app-debug.apk`)* | `32,820,285` bytes (~31.3 MiB) | `9dcd3afc27dad5e147663a20fce69d02918c6c39ce5af553af5fd03007b8e900` |
| **Webspacebar Standalone Single-File HTML** | `.build-outputs/icynigma-standalone-index.html` | `655,202` bytes (~640 KB) | `b51efb7d4ee266f4946f7b557b4b7afcdf37627acfd770454deee8a65d20e55c` |
| **Webspacebar `public_html` Bundle** | `.build-outputs/icynigma-web-public_html-v1.2.3.zip` | `175,756` bytes (~172 KB) | `c8477d3bd5688fb90e6ea191032c8ff5c7b4a263b34b19514e81dee5c95a8506` |

- **Verification Summary:**
  - Android: `gradle :app:testDebugUnitTest :app:assembleDebug` passed.
  - Web: `tsc --noEmit`, Vitest (`7/7` tests), and Vite production build (`index-D2RD_7uK.js` / `index-Di_pjDBK.css`) passed.
  - APK Signature: **Verified** with `apksigner` (APK Signature Scheme v2, 1 signer, RSA-2048, debug keystore cert SHA-256 `fcf7811b6050d375d1cdc93c41ceb788cd61755c4946dd8febe45991e9a95269`).
  - Note: `app/build.gradle.kts` `versionName` remains `"1.2.0"` (`versionCode = 4`).
- **Play Store Note:** No upload keystore (`my-upload-key.jks` / `KEYSTORE_PATH`) is stored in this repo/environment. Generate an upload-signed Play Store release APK/AAB from the **AI Studio settings menu** when ready to publish to Google Play.

---

## Install, Share & Publish Instructions

### 1. Sideload & Verify the Android APK
- Transfer `.build-outputs/Icynigma.ai-v1.2.3-mobile.apk` (or download from GitHub Releases) to your Android 7.0+ device.
- Optional integrity check before sharing:
  ```bash
  sha256sum Icynigma.ai-v1.2.3-mobile.apk
  # Expected: 9dcd3afc27dad5e147663a20fce69d02918c6c39ce5af553af5fd03007b8e900
  ```
- Tap the APK on your device and allow **Install unknown apps** for your browser/file manager if prompted.

### 2. Optional: Upload the Exact Site to Webspacebar (`public_html`)
- Open **Webspacebar → DirectAdmin / Control Panel → File Manager → `public_html`**.
- Delete or back up the default Webspacebar welcome `index.html`.
- Upload either `.build-outputs/icynigma-standalone-index.html` (renamed to `index.html`) **or** extract `.build-outputs/icynigma-web-public_html-v1.2.3.zip` directly into `public_html/` so `index.html`, `.htaccess` (HTTPS redirect + SPA fallback), and `assets/` sit at the root of `public_html/`.
- Enable **AutoSSL / Let's Encrypt** for `icynigma.co.za` inside DirectAdmin if hosting directly on Webspacebar. *(Keeping DNS pointed to GitHub Pages automatically updates `https://icynigma.co.za/` on every push to `main`.)*

### 3. Publish to GitHub Pages, GitHub Releases & Gitea
```bash
# Push main + v1.2.3 tag to GitHub (triggers Pages deploy + APK/Web Release workflow)
bash scripts/push_to_github.sh https://github.com/Icynigma/Icynigma.ai-LABS.git

# Mirror all branches & tags to Gitea
bash scripts/mirror_to_gitea.sh https://<your-gitea-host>/<your-username>/Icynigma.ai-LABS.git
```
