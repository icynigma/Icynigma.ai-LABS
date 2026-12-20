# Icynigma.ai Architecture & Complete Feature Reference

## 1. System Overview & Module Map

```
┌────────────────────────────────────────────────────────────────────────────┐
│                        MainActivity (Edge-to-Edge)                         │
│   IcynigmaTheme (4 Liquid Glass 3D Presets + LocalIcynigmaGlassTokens)     │
│   AppCheckConfig + CredentialManager Google Auth + AppViewModel            │
└───────────────────────────────────┬────────────────────────────────────────┘
                                    │ NavHost (6 Destinations)
        ┌───────────────────────────┴───────────────────────────┐
        ▼                                                       ▼
┌───────────────────────────────┐               ┌────────────────────────────┐
│     5 Primary Main Tabs       │               │   Secondary Workspace      │
├───────────────────────────────┤               ├────────────────────────────┤
│ 1. Chat (+ Prompt Templates)  │◄── /terminal ─┤ TerminalScreen             │
│ 2. Live (NIGMA-01 & Duplex)   │               │  - LinuxTerminalEngine     │
│ 3. Models (Ollama/Cloud/Loci) │               │  - Ollama / llama / Tor    │
│ 4. Memory (Vault & Sessions)  │               │    daemon bindings         │
│ 5. Settings (Themes/TTS/Cloud)│               │                            │
└───────────────┬───────────────┘               └────────────────────────────┘
                │
                ▼
┌───────────────────────────────────────────┐     ┌──────────────────────────────────┐
│  IcynigmaDatabase (Room v5) + DataStore   │◄───►│ Firestore Cloud Database         │
│  - memory_facts, ai_session_memories      │Batch│ users/{uid}/memories             │
│  - chat_threads, chat_messages            │Sync │ users/{uid}/prompt_templates     │
│  - prompt_templates, gguf_models, mcp     │&    │ users/{uid}/threads/{id}/messages│
│  - ime_accounts, app_preferences (TTS)    │Pull │ users/{uid} (Profile + TTS Prefs)│
└───────────────────────────────────────────┘     └──────────────────────────────────┘
```

---

## 2. Build Stack & Dependencies

- **AGP**: `9.1.1` | **Kotlin**: `2.4.21` | **KSP**: `2.3.5`
- **SDK**: `minSdk = 24`, `compileSdk = 36`, `targetSdk = 36`, Java `11`
- **UI**: Jetpack Compose BOM `2024.09.00`, Material 3, Navigation Compose `2.8.9`, Coil `2.7.0`
- **Persistence & Cloud**:
  - `androidx.room` `2.7.0` (`room-runtime`, `room-ktx`, KSP `room-compiler`, schema v5 with `MIGRATION_4_5`)
  - `androidx.datastore:datastore-preferences:1.1.7`
  - Firebase BoM `35.1.0` (`firebase-ai`, `firebase-firestore`, `firebase-auth`, `firebase-appcheck-debug`, `firebase-appcheck-recaptcha`)
  - AndroidX Credentials + Google ID (`androidx-credentials`, `googleid`)
- **Networking & Media**:
  - OkHttp `4.10.0` (with `AppNetworkProxy` loopback-safe Tor SOCKS5 routing support)
  - CameraX `1.5.0` (`camera-core`, `camera-camera2`, `camera-lifecycle`, `camera-view`)
  - Android `SpeechRecognizer` & `TextToSpeech` (rate, pitch, voice picker) + optional ElevenLabs HTTP synthesis
- **Testing**: JUnit `4.13.2`, Robolectric `4.16.1` (`sdk = [36]`), Compose UI Test (`androidx-compose-ui-test-junit4`), `kotlinx-coroutines-test` `1.10.2`.

---

## 3. Core 5-Tab Adaptive Workspace (`com.example.ui`)

### 3.1 Chat Tab & Saved Prompt Templates (`ChatScreen`, `SavedPromptTemplatesSheet`, `HybridAiRouter`)
- **Guest & IME Accounts**: Unlimited signed-in threads via local `ImeAccountEntity` profiles + Cyber Avatars; guest session enforces `IcynigmaDefaults.MAX_GUEST_CHARS` (`7000`).
- **Swipeable Saved Prompt Templates**: Room-backed (`prompt_templates`) bottom sheet with 6 starter presets, search filter, category chips (`All`, `Coding`, `Writing`, `Strategy`, `Creative`, `Custom`), tap-to-fill into the composer, inline create/edit form, delete confirmation, and preset restoration.
- **5-Mind [R.I] Crew (`FrostbiteCrew.kt`)**: **THE ORACLE**, **THE ROGUE**, **THE FORGE**, **THE EYE**, **THE PULSE**, toggled manually or via `/oracle`, `/rogue`, `/forge`, `/eye`, `/pulse`, `/auto`, `/council`.
- **Slash Commands**: `/terminal` or `/sh` (Linux Terminal), `/bpm`, `/key`, `/tap` (`FrostbiteStudio`), `/remember`, `/memories`, `/forget`, `/read <url>`, `/mcp <query>`, `/new`, `/doctor`, `/help`.
- **In-Bar Idle Animations**: Adaptive 5-scene animations cycling inside empty prompt input bars until typing begins.

### 3.2 Live Tab (`LiveScreen`, `VoiceAndTtsEngine`, `CameraXVisionDialog`, `FaceEvolutionEngine`)
- **Two Modes**: `NIGMA-01` (turn-based voice + animated 3D face) and `FLOW DUPLX` (continuous full-duplex call mode with hands-free barge-in and live expression badges).
- **CameraX Vision**: `CameraXVisionManager` + `IcynigmaCameraSnapshotBridge` stream frame luma and capture frames for multimodal analysis with Gemini / Vision models.
- **Face Evolution**: Generates custom AI avatar visuals dynamically (`FaceEvolutionSheet`) or reverts to the built-in procedural 3D `Living3DIcynigmaPortrait`.

### 3.3 Models Tab (`ModelsScreen`, `OllamaClient`, `FreeCloudLlmClient`, `LociLocalModelManager`)
- **Routing Cascade**:
  1. **Zero-URL Ollama Auto-Connect**: Override URL -> `BuildConfig.OLLAMA_SHARED_HOST` -> local LAN / `127.0.0.1:11434` / emulator `10.0.2.2:11434` -> Ollama Cloud.
  2. **Free Cloud Tier & Universal Drop-In Hub**: Firebase AI Logic Gemini (`gemini-3.8-flash` / `gemini-3.5-flash-lite` via App Check, no client API key), Pollinations zero-key gateway, OpenRouter `:free`, Groq free LPU tier, plus OpenAI, Claude, Mistral, DeepSeek, Hugging Face, and custom OpenAI-compatible endpoints.
  3. **Loci Offline Agent**: On-device `.gguf` header validator, hardware RAM/CPU profiler, and `LocalOfflineAgentEngine` deterministic offline execution.
- **Responsive Tablet/Desktop Layout**: Switches cleanly to a 2-column card layout at `>= 760.dp`.

### 3.4 Memory Tab (`MemoryScreen`, `IcynigmaRepository`)
- **Personal Vault (`memory_facts`)**: Account-isolated pinned facts ranked alongside **AI Session Memories (`ai_session_memories`)** via `getTopRelevantVaultMemories(...)` and injected into AI prompts. Starts clean-slate per account.
- **Adaptive Grid**: 2-column cards on wide screens (`>= 760.dp`).

### 3.5 Settings Tab (`SettingsScreen`, `SettingsStore`, `AndroidTtsService`, `FirestoreCloudRepository`)
- **Speech Synthesis Controls**: Speech rate slider (`0.60x–2.00x`), pitch slider (`0.70x–1.40x`), Android system **Voice Picker** (`ExposedDropdownMenuBox` populated from `TextToSpeech.voices`), **Test Voice / Stop** button, **Reset 1.0x** button, Auto-Speak toggles, and optional ElevenLabs settings.
- **Firebase Cloud Restore & Sync**: Google Sign-In via `CredentialManager` triggers `restoreFromFirebaseCloudInternal` (cursor-paginated `UserProfile`, custom `PromptTemplate`s, and `MemoryFact`s merged idempotently into DataStore & Room before syncing local additions back in chunked `WriteBatch`es), alongside explicit **Sync** and **Restore** actions.
- **5-Tap Hacker Mode & Terminal**: Reveals developer CLI styling (`JetBrains Mono`) and launcher cards for `TerminalScreen`.

---

## 4. 4 Liquid Glass 3D Themes (`com.example.ui.theme`)

| Preset ID | Display Name | Mode | Key Accents |
| :--- | :--- | :--- | :--- |
| `void_obsidian` | Void Obsidian Slate | Dark (Default) | CryoCyan `#00F0FF`, Ultraviolet `#6E56CF`, Obsidian Glass |
| `cryo_frost_glass` | Cryo Frost Glass | Light 3D | FrostCyan `#0077CC`, FrostCrimson `#D61F4D`, Ice Specular Border |
| `solar_amber_forge` | Solar Amber Forge | Dark | SolarAmber `#FF9900`, EmberCopper `#E25515`, PatinaTeal `#2DD4BF` |
| `alabaster_jade_prism` | Alabaster Jade Prism | Light 3D | ImperialJade `#006E46`, Champagne `#9E7B12`, Alabaster Glass |

Every screen, panel (`ObsidianPanel`), bottom sheet, and dialog reads colors from `MaterialTheme.colorScheme` and `LocalIcynigmaGlassTokens.current`.

---

## 5. Permissions, Secrets & Security

- **Manifest Permissions (`AndroidManifest.xml`)**: `INTERNET`, `ACCESS_NETWORK_STATE`, `RECORD_AUDIO`, `CAMERA` (`camera` & `microphone` marked `required="false"`). Cleartext traffic is disabled globally with loopback-only allowance.
- **Secrets Management**: Never hardcode API keys or commit `.env` or `debug.keystore`. Manage `OLLAMA_API_KEY` and `OLLAMA_SHARED_HOST` via AI Studio Secrets / `.env` (`.env.example` provides safe placeholder keys) and Firebase App Check via `app/google-services.json`.

---

## 6. Test Suite & Verification Commands

| Test Class | Scope |
| :--- | :--- |
| `ExampleUnitTest` | Baseline sanity tests |
| `FirestoreCloudSchemaTest` | `CloudUserProfile` (including TTS rate/pitch/voice), `CloudPromptTemplate`, `CloudMemoryFact`, `CloudChatThread`, `CloudChatMessage` schema sanitation and digest checks |
| `PromptTemplatesSheetTest` | Room `PromptTemplateEntity` CRUD, preset restore, search/category filtering, inline validation, and prompt bar insertion |
| `CustomApiFallbackVerificationTest` | Universal API hub routing and fallback integrity |
| `FullAppVerification10xTest` | All 4 themes across Chat, Live, Models, Memory, Settings, Terminal, sheets, dialogs, and animation stability |
| `CloudRestoreAndVoiceUiTest` | Case-insensitive idempotent Room cloud merge + wide `1024dp` 2-column Settings/Models UI & TTS voice picker / reset / restore controls |

```bash
gradle :app:testDebugUnitTest
gradle assembleDebug
npm --prefix web-app run lint && npm --prefix web-app test && npm --prefix web-app run build
firebase emulators:exec --only firestore --project demo-no-project "node --test firestore.test.js"
```
