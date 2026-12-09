# ControlRoom & CodeReddit Side Modules Reference

Both **ControlRoom** (`com.example.controlroom`) and **CodeReddit** (`com.example.codereddit`) are integrated as **non-intrusive side modules** reachable from Settings or Chat slash commands (`/control`, `/controlroom`, `/codereddit`), keeping Icynigma.ai's primary 5-tab shell (`Chat`, `Live`, `Models`, `Memory`, `Settings`) clean and intact.

---

## 1. ControlRoom (`com.example.controlroom`) — Open-Jarvis Device Automation

### 1.1 Architecture & Components
- **Guided Accessibility Driver (`ControlRoomAccessibilityService`)**:
  - Reads the active window accessibility node tree (`AccessibilityNodeSummary` up to 60 nodes) and exposes `isServiceActive`, `activePackageName`, and `activeNodeTree` as `StateFlow`s.
  - Supports real Android gestures and actions: `clickNodeByText`, `setTextOnFocusedOrMatching`, `simulateTap(x, y)` (API 24 `dispatchGesture`), `scrollScreen`, `navigateBack`, and `navigateHome`.
  - When Accessibility permission is not yet granted, `ControlRoomScreen` displays a **Guided Accessibility Setup** card with an `"Open Android Accessibility Settings"` button (`Settings.ACTION_ACCESSIBILITY_SETTINGS`) while keeping the **Interactive Fallback Simulator** active automatically.
- **Interactive Fallback Simulator (`ControlRoomSimulator`)**:
  - Stateful virtual Android screen graph (`Android Home` → `System Settings` → `Network & Wi-Fi` / `Connected Devices`) supporting virtual taps, coordinate hits, scrolling, back/home navigation, Wi-Fi/Bluetooth toggle state, and simulated UI nodes (`accessibility` inspection without real OS permission).
- **Autonomous Action Planner (`AgentActionEngine`)**:
  - 3-tier execution cascade:
    1. **Local / LAN / Cloud Ollama** (`inomokgoko/*` prioritized)
    2. **Firebase AI Logic Gemini** (`gemini-3.5-flash-lite` fast JSON planner)
    3. **Loci Offline Deterministic Planner** (always succeeds locally without network)
  - Supports 11 `PlannedActionType` primitives: `OPEN_APP`, `OPEN_SETTINGS`, `CLICK_TEXT`, `TAP_COORDS`, `TYPE_TEXT`, `SCROLL_DOWN`, `SCROLL_UP`, `PRESS_BACK`, `PRESS_HOME`, `GRAPH_REMEMBER`, `READ_SCREEN`.
  - Automatically enriches LLM prompts with `GraphifyRepository.buildGraphContextSummary(query)` (including synced `"icynigma_sync"` facts from Icynigma.ai Core!).
- **Room Graphify Database (`ControlRoomGraphDatabase`, `controlroom_graphify.db`)**:
  - Tables: `graph_nodes`, `graph_edges`, `automation_tasks`, `screen_snapshots`.
  - Pre-seeded with `ControlRoom Core (open-jarvis)`, `Accessibility & Gesture Driver`, and `Icynigma.ai /control Device Bridge`.
  - Supports tagging persistent checkpoints (`"Checkpoint: controlroom"`), manual node creation/deletion, and live sync telemetry.
- **Shared Bridge (`ControlRoomCoordinator`)**:
  - Single coordinator shared by `ControlRoomViewModel` and `AppViewModel`.
  - Running `/control <task>` in Icynigma Chat executes `ControlRoomCoordinator.executeCommand(...)`, streams step logs back into Chat, persists the task + screen snapshot to Room Graphify, and triggers `DataSyncWorker.triggerImmediateSync(...)`.

### 1.2 UI Controls (`ControlRoomScreen`)
- Back button (`controlroom_back_button`) + `BackHandler`
- `"Checkpoint"` button (`controlroom_checkpoint_button`)
- Interactive Fallback Simulator switch (`controlroom_simulator_switch`) + `"Open Android Accessibility Settings"` (`enable_accessibility_button`)
- Quick command filter chips + prompt input (`controlroom_prompt_input`) + `"Run Autonomous Task"` (`controlroom_execute_button`)
- Live/Simulator node inspector with Back (`simulator_back_btn`), Home (`simulator_home_btn`), and clickable virtual UI rows
- **Room Graphify Panel**:
  - `"Sync"` button (`controlroom_sync_button`) triggering immediate bidirectional `DataSyncWorker` / `GraphifyDataSynchronizer` sync
  - Live `lastSyncStatus` summary line
  - `"+ Node"` button (`controlroom_add_node_button`) opening theme-aware node dialog (`FACT`, `INTENT`, `APP`)

---

## 2. CodeReddit (`com.example.codereddit`) — IDE-Style Developer Browser

### 2.1 Why It Lives as a Side Module
CodeReddit brings developer discussions (`r/programming`, `r/androiddev`, `r/LocalLLaMA`, `r/Kotlin`, `r/rust`, `r/MachineLearning`, `r/ComposeMultiplatform`, etc.) directly inside Icynigma.ai formatted like an IDE workspace so developers can browse technical posts without breaking the 5-tab AI workflow.

### 2.2 Features & Offline Resilience (`CodeRedditViewModel`, `CodeRedditScreen`)
- **Live Reddit JSON Client**:
  - Fetches hot listings (`https://www.reddit.com/r/<sub >/hot.json?limit=20&raw_json=1`) and post comment trees (`https://www.reddit.com<permalink>.json?limit=20&raw_json=1`) using OkHttp with an explicit compliant `User-Agent`.
- **Automatic Per-Subreddit Offline Cache**:
  - Stores fetched JSON payloads in `context.filesDir/codereddit_cache/<subreddit>.json`.
  - If the device is offline or Reddit returns an HTTP/network error, automatically falls back to the cached subreddit JSON and surfaces a clear non-fatal notice banner rather than crashing or blanking the workspace.
- **Rust/IDE Buffer Formatter**:
  - Converts each Reddit post into `thread_<id>.rs` with structured comments, upvotes (`▲score`), and comment modules (`mod comment_0_u_<author>`) displayed in monospace typography inside a frosted glass buffer pane.
- **Adaptive Layout & Theme Integration**:
  - Uses `BoxWithConstraints`: renders a side-by-side Explorer + Code Editor split on wide/tablet displays (`>= 600.dp`) and a stacked compact Explorer + Editor view on phones.
  - Strictly uses `MaterialTheme.colorScheme` and `LocalIcynigmaGlassTokens.current` so all 4 Liquid Glass 3D themes (`void_obsidian`, `cryo_frost_glass`, `solar_amber_forge`, `alabaster_jade_prism`) render cleanly with proper contrast.
  - Preserves `BackHandler` + `codereddit_back_button` so back navigation cleanly returns to Settings or Chat.

### 2.3 Non-Breaking Upgrade Checklist for CodeReddit
When upgrading an existing build via Manus or Git:
1. Keep `NavRoutes.CODEREDDIT = "codereddit"` registered in `MainActivity` `NavHost`.
2. Keep the Settings launcher card and Chat `/codereddit` slash command wired.
3. Preserve `filesDir/codereddit_cache` offline fallback logic in `CodeRedditViewModel` and never substitute static mock posts when network fails if a cached JSON exists.
4. Keep `codereddit_back_button` and `BackHandler` intact (verified by `ControlRoomAndCodeRedditTest`).
