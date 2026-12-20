# Icynigma.ai v1.2.1 Release Notes

**Release Date:** December 20, 2026  
**Live Domain:** [https://icynigma.co.za/](https://icynigma.co.za/) *(GitHub Pages custom domain; `www.icynigma.co.za` and `icynigma.github.io/Icynigma.ai-LABS/` redirect here)*  
**Platforms:** Android (`versionName = 1.2.0`, `versionCode 4`, `minSdk 24`) & Web Workspace (`web-app/` `2.1.0`)

---

## What's New in v1.2.1

- **Web Dependency & Security Upgrades:** Updated `vitest` (`5.1.2`), `vite` (`6.4.6`), `@vitejs/plugin-react` (`4.7.0`), `tailwindcss` / `@tailwindcss/vite` (`4.3.5`), `lucide-react` (`1.94.0`), and `@types/react` (`19.3.4`). `npm audit` reports **0 vulnerabilities**.
- **CI/CD & Custom Domain:** Upgraded `.github/workflows/deploy-pages.yml` and `.github/workflows/release.yml` to **Node 22 LTS**, added manual `workflow_dispatch` to GitHub Pages deploys, added root `CNAME` (`icynigma.co.za`), and aligned GitHub repository URLs across docs.
- **Privacy & Hygiene:** Kept the local `icynigma-agentic-clone/` workspace strictly private and excluded from Git history, `.gitignore`, GitHub Pages, and release artifacts. Ignored temporary `public/assets/aistudio/` uploads.

---

## Earlier v1.2.0 Highlights (Included)

- **Cross-Platform Speech Synthesis & Voice Picker (Android + Web):** Speech Rate (`0.60x–2.00x`), Pitch (`0.70x–1.40x`), voice picker, `Reset 1.0x`, and `Test Voice / Stop` synced through DataStore and Firestore `UserProfile`.
- **Voice Input Reliability (Android + Web):** Session guards, permission/error surfacing, partial transcript recovery, and clean stop/reset lifecycle.
- **Automatic Firestore Cloud Restore on Sign-In:** Cursor-fetches profile, custom Saved Prompt Templates, and Vault facts and merges idempotently into Room & DataStore before batch-syncing local additions.
- **Adaptive Multi-Column Layouts & Doc Cleanup:** 2-column tablet/desktop grids across Android and Web, mobile safe-area/anti-zoom refinements, and updated architecture docs.

---

## Verified Release Artifacts (Local Build)

| Artifact | Path | Size | SHA-256 |
| --- | --- | --- | --- |
| **Android Mobile APK (debug-signed universal)** | `.build-outputs/Icynigma.ai-v1.2.0-mobile.apk` *(from `app/build/outputs/apk/debug/app-debug.apk`)* | `32,802,579` bytes (~31.3 MiB) | `6b75802f5684278c8a44ad85d02aa6dea0ebd19739fbffd6e438a6695486d26a` |
| **Webspacebar Standalone Single-File HTML** | `.build-outputs/icynigma-standalone-index.html` | `620,925` bytes (~606 KB) | `12300642d2662ed5de8f10f84ae318d56a9d577745263b1144a78f524bfeb04c` |
| **Webspacebar `public_html` Bundle** | `.build-outputs/icynigma-web-public_html-v1.2.2.zip` | `169,929` bytes (~166 KB) | `a1e1fbb1caba780d4d195b4844cbc2b688e0490d1616f6cde24a037ad7427da9` |

- **v1.2.2 Additions:** Adaptive typewriter streaming animation (blinking cursor, Skip button, reduced-motion support) across Android and Web; exact chunked `FieldPath.documentId()` `whereIn` existence lookups replacing the 200-doc server scan; strict `resource != null` ownership checks deployed via `firestore.rules`; 3 unused composite indexes pruned and `memories(category, isPinned ASC, updatedAt DESC)` added; standalone self-contained single-file HTML export for Webspacebar.

- **APK Details:** `applicationId = com.aistudio.icynigma.rxk9qv` · `versionName = 1.2.0` (`versionCode 4`) · ABIs: `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64` · **Verified** with `apksigner` (APK Signature Scheme v2, 1 signer, RSA-2048, debug keystore cert SHA-256 `fcf7811b6050d375d1cdc93c41ceb788cd61755c4946dd8febe45991e9a95269`).
- **Play Store Note:** No upload keystore (`my-upload-key.jks` / `KEYSTORE_PATH`) is stored in this repo/environment. Generate an upload-signed Play Store release APK/AAB from the **AI Studio settings menu** when ready to publish to Google Play.

---

## Install, Share & Publish Instructions

### 1. Sideload & Verify the Android APK
- Transfer `.build-outputs/Icynigma.ai-v1.2.0-mobile.apk` (or download from GitHub Releases) to your Android 7.0+ device.
- Optional integrity check before sharing:
  ```bash
  sha256sum Icynigma.ai-v1.2.0-mobile.apk
  # Expected: 6b75802f5684278c8a44ad85d02aa6dea0ebd19739fbffd6e438a6695486d26a
  ```
- Tap the APK on your device and allow **Install unknown apps** for your browser/file manager if prompted.

### 2. Optional: Upload the Exact Site to Webspacebar (`public_html`)
- Open **Webspacebar → DirectAdmin / Control Panel → File Manager → `public_html`**.
- Delete or back up the default Webspacebar welcome `index.html`.
- Upload and extract `.build-outputs/icynigma-web-public_html-v1.2.1.zip` directly into `public_html/` so `index.html`, `.htaccess`, and `assets/` sit at the root of `public_html/`.
- Enable **AutoSSL / Let's Encrypt** for `icynigma.co.za` inside DirectAdmin if hosting directly on Webspacebar. *(Note: keeping DNS pointed to GitHub Pages automatically updates `https://icynigma.co.za/` on every push to `main`.)*

### 3. Publish to GitHub Pages, GitHub Releases & Gitea
```bash
# Push main + v1.2.1 tag to GitHub (triggers Pages deploy + APK/Web Release workflow)
bash scripts/push_to_github.sh https://github.com/Icynigma/Icynigma.ai-LABS.git

# Mirror all branches & tags to Gitea
bash scripts/mirror_to_gitea.sh https://<your-gitea-host>/<your-username>/Icynigma.ai-LABS.git
```
