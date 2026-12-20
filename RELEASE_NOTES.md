# Icynigma.ai v1.1.1 Release Notes

**Release Date:** December 20, 2026  
**Domain:** [icynigma.co.za](https://icynigma.co.za)  
**Platforms:** Android (`v1.1.1`, `versionCode 3`) & Web Workspace

---

## Highlights

### 1. Firestore Data Model, Query, Batch & Index Optimizations
- **Bounded & Paginated Reads**: All cloud listeners and page fetchers (`observePromptTemplates`, `observeMemories`, `observeRecentThreads`, `observeLatestThreadMessages`, `fetchPromptTemplatesPage`, `fetchMemoriesPage`, `fetchThreadsPage`, `fetchThreadMessagesPage`) enforce `.limit(...)` bounds (`25` default, `50` max; `30` latest messages) and cursor-based `.startAfter(lastDocument)` pagination with `+1` lookahead (`FirestorePage<T>`).
- **Zero-Redundancy Writes & Cache-First Checks**: `FirestoreCloudRepository` uses in-memory existence tracking + `Source.CACHE` checks before falling back to `Source.SERVER`, skips static starter presets (`isPreset == true`) during sync, and deduplicates unchanged startup syncs with `computeSyncDigest`.
- **Atomic Chunked WriteBatches**: `syncAllFromLocal`, `upsertPromptTemplatesBatch`, `deletePresetTemplatesBatch`, `saveThreadWithMessagesBatch`, and `deleteThreadWithMessagesBatch` group writes cleanly into `450`-operation batches.
- **Composite Indexes**: Added `firestore.indexes.json` and registered it in `firebase.json` for all multi-field filtered/sorted queries across `prompt_templates`, `memories`, `threads`, and `messages`.
- **Serialization & Error Diagnostics**: Added `@get:PropertyName`/`@PropertyName` on `isPreset`/`isPinned`, added `ChatThread` summary metadata (`messageCount`, `lastMessagePreview`), and formatted `handleFirestoreError` logs as structured JSON.

### 2. Hardened Zero-Trust Firestore Security Rules (Verified)
- Enforced strict per-user ownership (`/users/{userId}/...`), `isExistingDocOwner` checks on `get`/`delete`, non-blank trimmed string validation (`isValidNonBlankString`), monotonic `updatedAt >= existing().updatedAt` guards, `ChatThread` summary bounds, and `existsAfter` parent-thread verification on `ChatMessage` creation.
- Verified **5/5** rule & pagination tests against the local Firestore emulator and deployed rules via `DeployRules`.

### 3. Git, GitHub Release & Gitea Mirroring
- Added `scripts/mirror_to_gitea.sh` and updated `scripts/push_to_github.sh` + `docs/GIT_AND_GITHUB_SYNC_GUIDE.md` so all branches and release tags can be mirrored to both GitHub and Gitea.
- Verified **CodeReddit** module status: not present in this repository (removed from `GEMINI.md` and `scripts/push_to_github.sh`; stale docs noted).

---

## Publishing & Mirroring v1.1.1

```bash
# Push to GitHub (triggers .github/workflows/release.yml)
bash scripts/push_to_github.sh https://github.com/<your-username>/Icynigma.ai-LABS.git

# Mirror all branches & tags to Gitea
bash scripts/mirror_to_gitea.sh https://<your-gitea-host>/<your-username>/Icynigma.ai-LABS.git
```
