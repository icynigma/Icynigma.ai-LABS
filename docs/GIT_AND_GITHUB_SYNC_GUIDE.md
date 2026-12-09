# Git, GitHub Push & Release ZIP Guide

## 1. Local Git Repository & Safety Rules

This repository is tracked on branch `main` and excludes volatile local files via `.gitignore`:
- Excluded from Git: `.gradle/`, `.kotlin/`, `**/build/`, `.build-outputs/`, `local.properties`, `.env`, `debug.keystore`, and generated release `.zip` archives (`*.zip`).
- Preserved in Git: full Android/Kotlin source, Gradle build scripts, KSP/Room configs, Robolectric tests, `metadata.json`, `GEMINI.md`, `README.md`, `docs/`, `scripts/`, and `.env.example`.

---

## 2. Pushing to GitHub

Because cloud build sandboxes do not store your personal GitHub Personal Access Token (PAT) inside the runtime container, you can either use AI Studio's **Settings -> Push to GitHub** button directly or run the included helper script / `gh` CLI locally:

```bash
# Option A: Create public repo 'Icynigma.ai-LABS' via GitHub CLI and push immediately
gh repo create Icynigma.ai-LABS --public --source=. --remote=origin --push

# Option B: Pass your created GitHub repository URL to the helper script
bash scripts/push_to_github.sh https://github.com/inomokgoko/Icynigma.ai-LABS.git

# Option C: Use SSH
bash scripts/push_to_github.sh git@github.com:inomokgoko/Icynigma.ai-LABS.git

# Option D: Push using an already-configured 'origin' remote
bash scripts/push_to_github.sh
```

Or run the standard Git commands manually:

```bash
git remote add origin https://github.com/<your-username>/<your-repo>.git
git branch -M main
git push -u origin main
```

If using HTTPS with a GitHub Personal Access Token (PAT) in a headless environment:

```bash
git remote set-url origin https://<username>:<YOUR_GITHUB_PAT>@github.com/<your-username>/<your-repo>.git
git push -u origin main
```

*(Never commit a PAT into files or shell history you intend to archive.)*

---

## 3. Contents of the Full Release ZIP (`icynigma-controlroom-full-release.zip`)

The generated archive at the project root contains:
- Complete Android Kotlin/Compose source (`app/`, `gradle/`, `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `metadata.json`, `.env.example`)
- Complete React 19 + Vite 6 + Tailwind v4 Web Edition source (`web-app/src/`, `web-app/package.json`, `web-app/vite.config.ts`, `web-app/index.html`, Vitest suite)
- Complete `.git/` history & commits (`main` branch including checkpoints and latest verified release commit)
- Complete documentation suite (`README.md`, `GEMINI.md`, `docs/MANUS_WEB_APP_MASTER_GUIDE.md`, `docs/ICYNIGMA_MANUS_WEB_APP_MASTER_GUIDE.pdf`, `docs/ARCHITECTURE_AND_FEATURES.md`, `docs/CONTROLROOM_AND_CODEREDDIT.md`, `docs/MANUS_UPGRADE_PROMPT.md`, `docs/GIT_AND_GITHUB_SYNC_GUIDE.md`)
- Ready-to-run helpers (`scripts/push_to_github.sh`, `scripts/generate_docs_pdf.py`)
- Excluded for safety and portability: `web-app/node_modules/`, `web-app/dist/`, `.gradle/`, `**/build/`, `.kotlin/`, `.env`, `debug.keystore`, and prior `.zip` files
