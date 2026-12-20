# Icynigma.ai — Project Guide (`GEMINI.md`)

## Overview
**Icynigma.ai** (`applicationId = "com.aistudio.icynigma.rxk9qv"`, `namespace = "com.example"`) is a Kotlin + Jetpack Compose (Material 3) Android AI platform + `web-app/` React 19 companion combining:
- **Main 5-Tab Workspace**: `Chat`, `Live` (`NIGMA-01` turn-based & `FLOW DUPLX` full-duplex voice/vision), `Models` (Zero-URL Ollama + Free Cloud Tier + Loci `.gguf`), `Memory` (Vault facts & AI Session Memories), and `Settings` (Themes, Universal API Hub, Speech Synthesis controls, Firebase Cloud Sync/Restore, and MCP connectors).
- **Linux Terminal Bridge (`com.example.terminal`)**: Non-intrusive developer terminal workspace unlocked via Icynigma Hacker mode or `/terminal`, `/sh`, `!cmd`, supporting local service daemons (`ollama`, `llama-server`, `tor`), port probing, and direct app endpoint bindings.
- **Firebase Cloud Restore & AI Logic (`com.example.firebase`)**: Google Sign-In (`CredentialManager`) + App Check + Firestore (`R.string.firestore_database_id`) bounded pagination, batched sync, and automatic restore-on-sign-in.

---

## Tech Stack & Build Configuration
- **Language / UI**: Kotlin (`2.4.21`), Jetpack Compose (BOM `2024.09.00`), Material 3, Navigation Compose (`2.8.9`)
- **AGP / SDK**: AGP `9.1.1`, `minSdk = 24`, `compileSdk = 36`, `targetSdk = 36`, Java `11`
- **Persistence & Cloud**: Room (`2.7.0` with KSP `2.3.5`), Jetpack DataStore Preferences (`1.1.7`), Firebase Firestore (`35.1.0` BoM), Firebase Auth + Credential Manager
- **AI / Networking / Media**: Firebase AI Logic (`firebase-ai`, App Check debug/reCAPTCHA), OkHttp (`4.10.0`), Coil (`2.7.0`), CameraX (`1.5.0`), Android `TextToSpeech` (rate, pitch, voice picker) & `SpeechRecognizer`
- **Testing**: JUnit4 (`4.13.2`), Robolectric (`4.16.1`, offline cache configured in `app/build.gradle.kts` under `sdk = [36]`), Compose UI Test, plus Firestore Emulator suite (`firestore.test.js`) and Web Vitest (`web-app/`).

### Build & Test Commands
> **Important**: Always invoke `gradle` directly — **never** `./gradlew` or `gradlew`. Do **not** run `compile_applet` and `gradle` concurrently.

- **Run all JVM unit & Robolectric UI tests**:
  ```bash
  gradle :app:testDebugUnitTest
  ```
- **Verify APK build**:
  Use `compile_applet` (or `gradle assembleDebug` when running Gradle directly). Avoid `gradle clean` unless strictly required.

---

## Package Structure (`app/src/main/java/com/example/`)
- `MainActivity.kt` — Edge-to-edge host, theme-aware system bar styling, `IcynigmaNavGraph` routing (`chat`, `live`, `models`, `memory`, `settings`, `terminal`), global sheets (`ImeAuthSheet`, `FaceEvolutionSheet`).
- `ui/`
  - `AppViewModel.kt` — Central MVVM state orchestrator (`AppUiState`, Room prompt template CRUD, Firebase cloud restore & batched sync, TTS voice/rate/pitch controls, slash commands `/oracle`, `/rogue`, `/forge`, `/eye`, `/pulse`, `/auto`, `/council`, `/terminal`, `/sh`, `/bpm`, `/key`, `/tap`, `/remember`, `/memories`, `/forget`, `/read`, `/mcp`, `/new`, `/doctor`, `/help`).
  - `base/ObsidianScaffold.kt` — Adaptive `NavigationBar` / `NavigationRail`, `ObsidianPanel` (3D specular glass border), `adaptiveItemPair` / `adaptiveGridItems` responsive 2-column helpers, and `ObsidianSectionHeader`.
  - `theme/` (`Color.kt`, `Theme.kt`, `Type.kt`) — 4 Liquid Glass themes + Hacker terminal theme + `LocalIcynigmaGlassTokens`.
  - `screens/` — `ChatScreen.kt`, `LiveScreen.kt`, `ModelsScreen.kt`, `MemoryScreen.kt`, `SettingsScreen.kt`, `TerminalScreen.kt`.
  - `components/` — `BrandArtwork.kt`, `IcynigmaFlowStage.kt`, `AvatarStateContainer.kt`, `CameraXVisionDialog.kt`, `ImeAuthSheet.kt`, `FaceEvolutionSheet.kt`, `SavedPromptTemplatesSheet.kt`, `AdaptiveIdlePromptStage.kt`, `IdlePromptAlienAnimation.kt`, `IdlePromptMiniScenes.kt`, `AudioFrequencyWaveVisualizer.kt`.
- `domain/` — `HybridAiRouter.kt`, `FrostbiteCrew.kt`, `FrostbiteStudio.kt`, `FaceEvolutionEngine.kt`, `LocalOfflineAgentEngine.kt`, `Models.kt`.
- `data/`
  - `local/` — `IcynigmaDatabase.kt` (v5 with `MIGRATION_4_5`), `Entities.kt`, `Daos.kt`, `IcynigmaRepository.kt`, `SettingsStore.kt`, `LociLocalModelManager.kt`.
  - `remote/` — `OllamaClient.kt`, `GeminiFallbackClient.kt`, `FreeCloudLlmClient.kt`, `WebSearchAndMcpClient.kt`.
- `terminal/` — `LinuxTerminalEngine.kt` (built-in commands, daemon controllers, loopbacks for Ollama & llama-server, Tor SOCKS5 status).
- `audio/`, `camera/`, `voice/`, `firebase/` — Sound feedback, CameraX telemetry/capture (`CameraXVisionManager.kt`), duplex voice/TTS (`VoiceAndTtsEngine.kt`, `AndroidTtsService.kt`), App Check (`AppCheckConfig.kt`), Google Auth (`GoogleAuthManager.kt`), and `FirestoreCloudRepository.kt`.

---

## Key Conventions & Constraints
1. **4 Liquid Glass 3D Themes**:
   - `void_obsidian` (Void Obsidian Slate — dark default)
   - `cryo_frost_glass` (Cryo Frost Glass — light Liquid Glass 3D)
   - `solar_amber_forge` (Solar Amber Forge — dark basalt & amber)
   - `alabaster_jade_prism` (Alabaster Jade Prism — light mineral jade 3D)
   - Always source panel backgrounds, borders, status colors, chips, text fields, dialogs, and sheets from `MaterialTheme.colorScheme` + `LocalIcynigmaGlassTokens.current` rather than hardcoding dark/light colors.
2. **Build & Signing Integrity**: Never modify `debug.keystore`, `debug.keystore.base64`, `signingConfigs`, `buildTypes.*.signingConfig`, or the offline Robolectric hook in `app/build.gradle.kts`. Never create `local.properties`; manage API secrets via `.env` / `.env.example` and the Secrets Gradle Plugin (`BuildConfig`).
3. **Platform Metadata Sync**: Keep `app_name` in `app/src/main/res/values/strings.xml` aligned with `name` in `metadata.json`, and preserve `MAJOR_CAPABILITY_SERVER_SIDE_GEMINI_API` in `metadata.json`.
4. **Testing Standards**: Keep Robolectric tests annotated with `@Config(sdk = [36])`, avoid multiple `composeRule.setContent` calls per `@Test`, and use `performScrollToNode` for `LazyColumn` targets.
