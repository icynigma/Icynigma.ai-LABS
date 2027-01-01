#!/usr/bin/env bash
set -euo pipefail

# Install and launch Icynigma.ai debug APK on a connected Android device or local AOSP 17 emulator.
# Usage:
#   bash scripts/install_debug_apk.sh [path/to/app-debug.apk] [device_serial]

PACKAGE_ID="com.aistudio.icynigma.rxk9qv"
DEFAULT_APK="app/build/outputs/apk/debug/app-debug.apk"
APK_PATH="${1:-$DEFAULT_APK}"
SERIAL="${2:-}"

if ! command -v adb >/dev/null 2>&1; then
  echo "ERROR: 'adb' not found on PATH. Run: source scripts/setup_android_env.sh" >&2
  exit 1
fi

if [ ! -f "$APK_PATH" ]; then
  echo "ERROR: APK not found at '$APK_PATH'. Build it first with: gradle :app:assembleDebug" >&2
  exit 1
fi

echo "=== ADB Devices ==="
adb devices -l

DEVICES="$(adb devices | awk 'NR>1 && $2=="device" {print $1}')"
DEVICE_COUNT="$(printf '%s\n' "$DEVICES" | sed '/^$/d' | wc -l | tr -d ' ')"

if [ -n "$SERIAL" ]; then
  if ! printf '%s\n' "$DEVICES" | grep -qx "$SERIAL"; then
    echo "ERROR: Requested device '$SERIAL' is not online/authorized in ADB." >&2
    exit 1
  fi
elif [ "$DEVICE_COUNT" -eq 0 ]; then
  echo "ERROR: No authorized Android device or emulator found in 'adb devices -l'." >&2
  echo "Connect via USB (enable USB Debugging), start a local AOSP 17 emulator, or pair via 'adb connect <ip>:<port>'." >&2
  exit 1
elif [ "$DEVICE_COUNT" -gt 1 ]; then
  echo "ERROR: Multiple devices connected. Re-run with an explicit serial:" >&2
  printf '  %s\n' $DEVICES >&2
  exit 1
else
  SERIAL="$(printf '%s\n' "$DEVICES" | head -n 1)"
fi

echo "Installing '$APK_PATH' onto '$SERIAL'..."
adb -s "$SERIAL" install -r "$APK_PATH"

echo "Launching '$PACKAGE_ID' on '$SERIAL'..."
adb -s "$SERIAL" shell monkey -p "$PACKAGE_ID" -c android.intent.category.LAUNCHER 1 >/dev/null

echo "=== RESULT ==="
echo "Device ID : $SERIAL"
echo "APK Path  : $APK_PATH"
echo "Install   : SUCCESS"
echo "Launch    : SUCCESS ($PACKAGE_ID)"
