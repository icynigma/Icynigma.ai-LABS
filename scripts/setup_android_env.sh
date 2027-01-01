#!/usr/bin/env bash
set -euo pipefail

# Reusable Android 17 (API 37) environment setup script.
# Usage:
#   source scripts/setup_android_env.sh          # Export into current shell
#   bash scripts/setup_android_env.sh --persist  # Persist into ~/.bashrc and ~/.profile

MARKER_START="# >>> icynigma-android-env >>>"
MARKER_END="# <<< icynigma-android-env <<<"

detect_sdk_root() {
  if [ -n "${ANDROID_SDK_ROOT:-}" ] && [ -d "${ANDROID_SDK_ROOT}" ]; then
    printf '%s\n' "$ANDROID_SDK_ROOT"
  elif [ -n "${ANDROID_HOME:-}" ] && [ -d "${ANDROID_HOME}" ]; then
    printf '%s\n' "$ANDROID_HOME"
  elif [ -d "/opt/android/sdk" ]; then
    printf '%s\n' "/opt/android/sdk"
  elif [ -d "${HOME}/Android/Sdk" ]; then
    printf '%s\n' "${HOME}/Android/Sdk"
  elif [ -d "${HOME}/Library/Android/sdk" ]; then
    printf '%s\n' "${HOME}/Library/Android/sdk"
  else
    printf '%s\n' "/opt/android/sdk"
  fi
}

SDK_ROOT="$(detect_sdk_root)"
export ANDROID_SDK_ROOT="$SDK_ROOT"
export ANDROID_HOME="$SDK_ROOT"

add_path_if_dir() {
  local dir="$1"
  if [ -d "$dir" ] && [[ ":${PATH}:" != *":${dir}:"* ]]; then
    export PATH="${dir}:${PATH}"
  fi
}

add_path_if_dir "${SDK_ROOT}/cmdline-tools/latest/bin"
add_path_if_dir "${SDK_ROOT}/platform-tools"
add_path_if_dir "${SDK_ROOT}/build-tools/37.0.0"
add_path_if_dir "/opt/gradle/gradle-9.3.1/bin"

write_profile_block() {
  local profile="$1"
  touch "$profile"
  if grep -qF "$MARKER_START" "$profile"; then
    python3 - "$profile" "$MARKER_START" "$MARKER_END" "$SDK_ROOT" <<'PY'
import sys
path, start, end, sdk = sys.argv[1:5]
with open(path, "r", encoding="utf-8") as f:
    text = f.read()
s = text.index(start)
e = text.index(end) + len(end)
block = f"""{start}
export ANDROID_SDK_ROOT="{sdk}"
export ANDROID_HOME="{sdk}"
export PATH="{sdk}/cmdline-tools/latest/bin:{sdk}/platform-tools:{sdk}/build-tools/37.0.0:/opt/gradle/gradle-9.3.1/bin:$PATH"
{end}"""
with open(path, "w", encoding="utf-8") as f:
    f.write(text[:s] + block + text[e:])
PY
  else
    cat >> "$profile" <<EOF

${MARKER_START}
export ANDROID_SDK_ROOT="${SDK_ROOT}"
export ANDROID_HOME="${SDK_ROOT}"
export PATH="${SDK_ROOT}/cmdline-tools/latest/bin:${SDK_ROOT}/platform-tools:${SDK_ROOT}/build-tools/37.0.0:/opt/gradle/gradle-9.3.1/bin:\$PATH"
${MARKER_END}
EOF
  fi
}

if [ "${1:-}" = "--persist" ]; then
  write_profile_block "${HOME}/.bashrc"
  write_profile_block "${HOME}/.profile"
  echo "Persisted ANDROID_HOME and ANDROID_SDK_ROOT in ${HOME}/.bashrc and ${HOME}/.profile"
fi

echo "ANDROID_HOME=${ANDROID_HOME}"
echo "ANDROID_SDK_ROOT=${ANDROID_SDK_ROOT}"
echo "Java: $(java -version 2>&1 | head -n 1 || echo 'missing')"
echo "Gradle: $(gradle -v 2>&1 | grep -m1 '^Gradle ' || echo 'missing')"
echo "ADB: $(command -v adb || echo 'missing')"
echo "Platform 37: $([ -d "${SDK_ROOT}/platforms/android-37.0" ] && echo 'installed' || echo 'missing')"
echo "Build-Tools 37.0.0: $([ -d "${SDK_ROOT}/build-tools/37.0.0" ] && echo 'installed' || echo 'missing')"
