#!/usr/bin/env bash
set -euo pipefail

# Verify built Android APK metadata, SHA-256 checksum, and embedded ARM64 llama.cpp libraries.
# Usage:
#   bash scripts/verify_apk.sh [path/to/app-debug.apk]

APK_PATH="${1:-app/build/outputs/apk/debug/app-debug.apk}"
SDK_ROOT="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-/opt/android/sdk}}"
AAPT2="${SDK_ROOT}/build-tools/37.0.0/aapt2"

if [ ! -f "$APK_PATH" ]; then
  echo "ERROR: APK not found at '$APK_PATH'. Run: gradle :app:assembleDebug" >&2
  exit 1
fi

echo "=== APK SIZE & CHECKSUM ==="
ls -lh "$APK_PATH"
sha256sum "$APK_PATH"

if [ -x "$AAPT2" ]; then
  echo "=== APK BADGING ==="
  BADGING="$("$AAPT2" dump badging "$APK_PATH")"
  printf '%s\n' "$BADGING" | head -n 5
else
  echo "NOTE: aapt2 not found at '$AAPT2'; skipping badging check."
fi

echo "=== EMBEDDED ARM64 NATIVE LIBRARIES ==="
ARM64_LIBS="$(unzip -l "$APK_PATH" | grep -E "lib/arm64-v8a/librnllama.*\.so$" || true)"
if [ -z "$ARM64_LIBS" ]; then
  echo "ERROR: Missing lib/arm64-v8a/librnllama*.so inside APK!" >&2
  exit 1
fi
printf '%s\n' "$ARM64_LIBS"

echo "=== VERIFY PASSED ==="
