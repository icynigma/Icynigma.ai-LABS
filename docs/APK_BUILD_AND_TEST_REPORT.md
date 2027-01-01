# Android 17 (API 37.0) APK Build & Test Report

## Branch & Source State
- **Branch**: `feat/android17-apk-build-and-tests` (branched from `feat/native-offline-first` @ `89ce53b`)
- **Application ID**: `com.aistudio.icynigma.rxk9qv`
- **Version**: `1.2.0` (`versionCode = 4`)
- **Target / Compile SDK**: Android 17 (`compileSdkVersion = 37`, `targetSdkVersion = 37`, `buildToolsVersion = 37.0.0`, `minSdkVersion = 24`)
- **Toolchain**: OpenJDK `21.0.13.1` LTS, Gradle `9.3.1` (`gradle/wrapper/gradle-wrapper.properties` aligned to `9.3.1`)

## Verified Debug APK Artifact
- **Path** (gitignored build output): `app/build/outputs/apk/debug/app-debug.apk`
- **Size**: `91M` (bundles `arm64-v8a`, `armeabi-v7a`, `x86`, and `x86_64` native libraries)
- **SHA-256**: `a106e0435fd77a4ad9c4aa72fd26566bb935b7d2497e767375ddb91822f2fdca` (machine-checkable copy in `docs/APK_SHA256SUMS.txt`)
- **Embedded ARM64 Native Libraries (`lib/arm64-v8a/`)**:
  - `librnllama.so` (5,561,224 bytes)
  - `librnllama_v8.so` (5,562,856 bytes)
  - `librnllama_v8_2.so` (5,570,824 bytes)
  - `librnllama_v8_2_dotprod.so` (5,643,448 bytes)
  - `librnllama_v8_2_dotprod_i8mm.so` (5,651,192 bytes)
  - `librnllama_v8_2_i8mm.so` (5,636,792 bytes)

## Verified Test Results

### Android Unit & Robolectric Tests (API 37 Build, Robolectric `sdk = [36]`)
`gradle :app:testDebugUnitTest --no-daemon` — **73 tests | 0 failed | 0 errors | 0 skipped**

| Test Class | Passed | Failed | Skipped | Time |
| :--- | ---: | ---: | ---: | ---: |
| `com.example.CloudRestoreAndVoiceUiTest` | 2 | 0 | 0 | 15.009s |
| `com.example.CustomApiFallbackVerificationTest` | 3 | 0 | 0 | 0.795s |
| `com.example.ExampleUnitTest` | 9 | 0 | 0 | 0.066s |
| `com.example.FirestoreCloudSchemaTest` | 7 | 0 | 0 | 0.031s |
| `com.example.FullAppVerification10xTest` | 12 | 0 | 0 | 5.598s |
| `com.example.HereticDefaultModelVerificationTest` | 4 | 0 | 0 | 0.430s |
| `com.example.NativeOfflineIndependenceTest` | 13 | 0 | 0 | 1.246s |
| `com.example.NoOllamaFallbackVerificationTest` | 7 | 0 | 0 | 0.505s |
| `com.example.PromptTemplatesSheetTest` | 3 | 0 | 0 | 1.428s |
| `com.example.TailscaleAndNeonGlowTest` | 7 | 0 | 0 | 1.038s |
| `com.example.WorkflowEngineTest` | 6 | 0 | 0 | 0.220s |

### Prior Companion Checks (Unchanged Code Since `409f7f4`)
- **Android Lint (`:app:lintDebug`)**: Passed with **0 errors** (run at `409f7f4`).
- **Web App (`web-app/`)**: `tsc --noEmit` passed, Vitest **8/8 passed**, `vite build` succeeded, `npm audit --omit=dev` **0 vulnerabilities**.
- **Firestore Security Rules (`firestore.test.js`)**: **5/5 passed** against the Firestore Emulator.

## Verification & Local Install Commands
```bash
# Verify APK metadata, SHA-256, and packaged ARM64 native libraries
bash scripts/verify_apk.sh

# Install and launch on a USB/Wi-Fi phone or local Android 17 emulator
bash scripts/install_debug_apk.sh           # Linux / macOS / WSL / Termux
.\scripts\install_debug_apk.ps1             # Windows PowerShell
```

## Not Executed in Cloud Container
- **Physical device / emulator install & launch (`adb install -r`)**: No `/dev/bus/usb`, `/dev/kvm`, emulator binary, or system images exist in this headless cloud build container.
- **On-device ARM64 GGUF token generation & tok/s benchmarking**: Pending real-device test on Galaxy A56 5G.
