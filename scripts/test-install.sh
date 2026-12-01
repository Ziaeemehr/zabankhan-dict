#!/usr/bin/env bash
set -euo pipefail
ROOT=$(cd "$(dirname "$0")/.." && pwd)
TEMP=$(mktemp -d)
trap 'rm -rf "$TEMP"' EXIT
mkdir -p "$TEMP/scripts" "$TEMP/android" "$TEMP/bin"
cp "$ROOT/scripts/install.sh" "$TEMP/scripts/"
cat > "$TEMP/bin/adb" <<'ADB'
#!/usr/bin/env bash
printf '%s\n' "$*" >> "$INSTALL_LOG"
case "$*" in
  'connect '*) echo connected ;;
  *get-state) echo "${DEVICE_STATE:-device}" ;;
esac
ADB
cat > "$TEMP/android/gradlew" <<'GRADLE'
#!/usr/bin/env bash
printf '%s %s\n' "$ANDROID_SERIAL" "$*" >> "$INSTALL_LOG"
GRADLE
chmod +x "$TEMP/bin/adb" "$TEMP/android/gradlew"
export PATH="$TEMP/bin:$PATH" INSTALL_LOG="$TEMP/log"
unset ANDROID_SERIAL ANDROID_KEYSTORE_PATH
PHONE_IP=192.0.2.1 bash "$TEMP/scripts/install.sh" debug
grep -qx '192.0.2.1:5555 :app:installDebug' "$INSTALL_LOG"
export ANDROID_KEYSTORE_PATH=/fake/key ANDROID_KEYSTORE_PASSWORD=test ANDROID_KEY_ALIAS=test ANDROID_KEY_PASSWORD=test
ANDROID_SERIAL=192.0.2.2:45678 bash "$TEMP/scripts/install.sh" release
grep -qx '192.0.2.2:45678 :app:installRelease' "$INSTALL_LOG"
if bash "$TEMP/scripts/install.sh" invalid >/dev/null 2>&1; then exit 1; fi
unset ANDROID_KEYSTORE_PATH
if bash "$TEMP/scripts/install.sh" release >/dev/null 2>&1; then exit 1; fi
if DEVICE_STATE=offline PHONE_IP=192.0.2.1 bash "$TEMP/scripts/install.sh" debug >/dev/null 2>&1; then exit 1; fi
echo 'Installer checks passed.'
