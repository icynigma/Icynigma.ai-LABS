# Security Policy

## Supported Versions

| Version | Supported |
| --- | --- |
| `1.0.x` | Yes |

## Reporting a Vulnerability

If you discover a security issue in **Icynigma.ai**, please report it privately to **abuse@webspacebar.co.za** or open a private GitHub Security Advisory on the repository rather than filing a public issue containing exploit details or credentials.

## Safeguards Built Into Icynigma.ai

- **No Hardcoded Private API Keys**: User-supplied API keys for OpenAI, Anthropic, OpenRouter, Groq, ElevenLabs, or custom endpoints are never bundled in source code. Placeholder `.env` values are ignored automatically at runtime.
- **Standard Firebase Client Identifier**: `app/google-services.json` contains a public Android Firebase client identifier. For production deployments, restrict this key in Google Cloud Console to Android package `com.aistudio.icynigma.rxk9qv` with your release SHA-1 fingerprint and authorize `icynigma.co.za` in Firebase Authentication.
- **Transport Security (Android)**: `AndroidManifest.xml` and `network_security_config.xml` enforce HTTPS globally while limiting cleartext HTTP strictly to local loopback addresses (`127.0.0.1`, `localhost`, `10.0.2.2`) so local Ollama / `llama-server` setups remain usable.
- **Device Backup Protection (Android)**: `backup_rules.xml` and `data_extraction_rules.xml` exclude DataStore preference files (`icynigma_prefs.preferences_pb`), Firebase App Check debug preferences (`com.google.firebase.appcheck.debug.store.xml`), and large local model weight directories (`loci_models/`, `linux_home/models/`) from both cloud backup and device transfer.
- **Local Model Integrity & Play Policy Compliance**: `.gguf` weights imported via Android's zero-permission Storage Access Framework (`OpenDocument`) are treated strictly as passive binary data—never executed as code (no DCL). Headers are checked for valid `GGUF` magic bytes and SHA-256 checksums are stored in Room (`gguf_models`).
- **Web Storage Hygiene**: Plaintext API keys are stripped before writing web preferences to `localStorage`, keeping credentials in browser memory only for the active session.
- **Firebase Hosting Headers & Rules**: `firebase.json` configures `Content-Security-Policy`, `Strict-Transport-Security`, `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy`, `Permissions-Policy`, and `Cross-Origin-Opener-Policy`. Default-deny `firestore.rules` and `storage.rules` block unauthenticated reads and writes.
- **Firebase App Check**: Debug and reCAPTCHA App Check providers guard Firebase AI Logic calls on Android.

## Recommended Post-Deploy Checklist

1. Restrict the Firebase Android API key by package name + SHA-1 fingerprint in Google Cloud Console.
2. Add `icynigma.co.za` to Firebase Hosting custom domains and Firebase Authentication authorized domains.
3. Update `vitest` (dev-only test runner dependency in `web-app/package.json`) in a dedicated maintenance PR; zero production runtime dependencies currently report advisories.
