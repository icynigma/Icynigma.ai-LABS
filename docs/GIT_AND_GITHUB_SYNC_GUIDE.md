# Git, GitHub Push, Gitea Mirror & Release Guide

## 1. Local Git Repository & Safety Rules

This repository is tracked on branch `main` and excludes volatile local files via `.gitignore`:
- Excluded from Git: `.gradle/`, `.kotlin/`, `**/build/`, `.build-outputs/`, `local.properties`, `.env`, `debug.keystore`, `*-debug.log`, `.aistudio/`, `web-app/node_modules/`, `web-app/dist/`, and generated release `.zip` archives (`*.zip`).
- Preserved in Git: full Android/Kotlin source, Jetpack Compose UI, Room + Firestore schema/rules/indexes (`firebase-blueprint.json`, `firestore.rules`, `firestore.indexes.json`, `firestore.test.js`), Robolectric & JUnit tests, React/Vite Web App (`web-app/`), `metadata.json`, `GEMINI.md`, `README.md`, `docs/`, `scripts/`, and `.env.example`.

---

## 2. Pushing to GitHub & Configuring GitHub Pages

Because cloud build sandboxes do not store your personal GitHub or Gitea credentials inside the runtime container, push from your authenticated workstation or configure a PAT/SSH remote locally:

```bash
# 1. Authenticate with GitHub CLI
gh auth login

# 2. Create the public repository 'Icynigma.ai-LABS' and push all commits, tags & workflows
gh repo create Icynigma.ai-LABS --public --source=. --remote=origin --push
git push origin --tags

# 3. Configure GitHub Pages to build and deploy automatically via GitHub Actions
gh api -X PUT repos/:owner/Icynigma.ai-LABS/pages -f build_type=workflow -f cname=icynigma.co.za
```

Alternatively, use the included helper script:
```bash
bash scripts/push_to_github.sh https://github.com/<your-username>/Icynigma.ai-LABS.git
```

---

## 3. Mirroring Everything to Gitea

To mirror every branch, commit, and release tag to your Gitea instance alongside GitHub:

```bash
bash scripts/mirror_to_gitea.sh https://<your-gitea-host>/<your-username>/Icynigma.ai-LABS.git
```

Or add the remote once and push manually:
```bash
git remote add gitea https://<your-gitea-host>/<your-username>/Icynigma.ai-LABS.git
git push gitea --all && git push gitea --tags
```

To push to both GitHub and Gitea simultaneously from a single `git push all`:
```bash
git remote add all https://github.com/<your-username>/Icynigma.ai-LABS.git
git remote set-url --add --push all https://github.com/<your-username>/Icynigma.ai-LABS.git
git remote set-url --add --push all https://<your-gitea-host>/<your-username>/Icynigma.ai-LABS.git
git push all main --tags
```
