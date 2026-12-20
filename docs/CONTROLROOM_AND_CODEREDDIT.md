# Legacy ControlRoom & CodeReddit Archive Notice

> **Status: Removed from Active Codebase (`v1.1.0+`)**  
> The experimental `com.example.controlroom`, `com.example.codereddit`, and `com.example.sync` (`DataSyncWorker`) packages and their companion Web components were intentionally removed during the `v1.1.0` streamline.

## Current Replacements in Active Code

- **Developer Automation & Local Daemons**: Replaced by **Linux Terminal (`com.example.terminal` / `web-app/src/components/TerminalView.tsx`)**, reachable via `/terminal`, `/sh`, `!cmd`, and Settings.
- **Persistent Synchronization**: Replaced on Android by **`com.example.firebase.FirestoreCloudRepository`** (`v1.1.1+` bounded pagination, chunked `WriteBatch` commits, and `v1.2.0` automatic cloud restore on Google Sign-In) with Firestore security rules in `firestore.rules`.
- **Browser Storage**: Web app (`web-app/`) persists threads, messages, memory facts, session memories, and MCP connectors locally in **`IcynigmaCoreStore`** (`icynigma_core_web` IndexedDB) without requiring a secondary Graphify database.

Refer to **[ARCHITECTURE_AND_FEATURES.md](ARCHITECTURE_AND_FEATURES.md)** and **[README.md](../README.md)** for the active module map and test suites.
