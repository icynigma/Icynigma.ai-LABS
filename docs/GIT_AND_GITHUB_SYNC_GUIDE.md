# Git, GitHub Push & Release ZIP Guide

## 1. Local Git Repository & Safety Rules

This repository is tracked on branch `main` and excludes volatile local files via `.gitignore`:
- Excluded from Git: `.gradle/`, `.kotlin/`, `**/build/`, `.build-outputs/`, `local.properties`, `.env`, `debug.keystore`, and generated release `.zip` archives (`*.zip`).
- Preserved in Git: full Android/Kotlin source, Gradle build scripts, KSP/Room configs, Robolectric tests, `metadata.json`, `GEMINI.md`, `README.md`, `docs/`, `scripts/`, and `.env.example`.

---

## 2. Pushing to GitHub & Configuring GitHub Pages

Because cloud build sandboxes do not store your personal GitHub Personal Access Token (PAT) inside the runtime container, you can either use AI Studio's **Settings -> Push to GitHub** button directly or run the following **GitHub CLI (`gh`)** commands locally:

```bash
# 1. Authenticate with GitHub CLI
gh auth login

# 2. Create the public repository 'Icynigma.ai-LABS' and push all commits & workflows
gh repo create Icynigma.ai-LABS --public --source=. --remote=origin --push

# 3. Configure GitHub Pages to build and deploy automatically via GitHub Actions
gh api repos/:owner/Icynigma.ai-LABS/pages -f source='{"branch":"main","path":"/"}'
# Or via GitHub CLI extension / repo settings:
# Enable GitHub Pages with GitHub Actions source in your repository Settings > Pages.
```

Alternatively, use the included helper script:
```bash
bash scripts/push_to_github.sh https://github.com/<your-username>/Icynigma.ai-LABS.git
```

---

## 3. Contents of the Full Release ZIP (`icynigma-controlroom-full-release.zip`)

The generated archive at the project root contains:
- Complete Android Kotlin/Compose source (`app/`, `gradle/`, `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `metadata.json`, `.env.example`)
- Complete React 19 + Vite 6 + Tailwind v4 Web Edition source (`web-app/src/`, `web-app/package.json`, `web-app/vite.config.ts`, `web-app/index.html`, Vitest suite)
- Complete `.git/` history & commits (`main` branch including checkpoints and latest verified release commit)
- Complete documentation suite (`README.md`, `GEMINI.md`, `docs/MANUS_WEB_APP_MASTER_GUIDE.md`, `docs/ICYNIGMA_MANUS_WEB_APP_MASTER_GUIDE.pdf`, `docs/ARCHITECTURE_AND_FEATURES.md`, `docs/CONTROLROOM_AND_CODEREDDIT.md`, `docs/MANUS_UPGRADE_PROMPT.md`, `docs/GIT_AND_GITHUB_SYNC_GUIDE.md`)
- Ready-to-run helpers (`scripts/push_to_github.sh`, `scripts/generate_docs_pdf.py`)
- Excluded for safety and portability: `web-app/node_modules/`, `web-app/dist/`, `.gradle/`, `**/build/`, `.kotlin/`, `.env`, `debug.keystore`, and prior `.zip` files
