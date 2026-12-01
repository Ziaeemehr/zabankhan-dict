#!/usr/bin/env bash
# Build and install over adb without removing existing app data.
set -euo pipefail

usage() {
  cat <<'HELP'
Usage: scripts/install.sh <debug|release>

ANDROID_SERIAL  Use an already connected adb device (including paired Wi-Fi).
PHONE_IP        Wi-Fi IP or IP:port (default: reader's saved IP, then 192.168.1.71).
JAVA_HOME       JDK 17; defaults to Homebrew's JDK 17 when installed.

For port 5555, connect USB once and run adb tcpip 5555 before disconnecting.
For Android Wireless debugging, pair with adb pair first and set PHONE_IP
 to the connection IP:port shown on the phone (not the pairing port).
Release requires ANDROID_KEYSTORE_PATH, ANDROID_KEYSTORE_PASSWORD,
ANDROID_KEY_ALIAS and ANDROID_KEY_PASSWORD, as for local release builds.
Debug and release share a package name but use different signing keys.
This script never uninstalls an app to resolve a signing conflict.
HELP
}
if [[ ${1:-} == -h || ${1:-} == --help ]]; then usage; exit 0; fi
[[ $# == 1 ]] || { usage >&2; exit 1; }
case $1 in
  debug) TASK=installDebug ;;
  release)
    TASK=installRelease
    : "${ANDROID_KEYSTORE_PATH:?Set ANDROID_KEYSTORE_PATH for a signed release}"
    : "${ANDROID_KEYSTORE_PASSWORD:?Set ANDROID_KEYSTORE_PASSWORD}"
    : "${ANDROID_KEY_ALIAS:?Set ANDROID_KEY_ALIAS}"
    : "${ANDROID_KEY_PASSWORD:?Set ANDROID_KEY_PASSWORD}"
    ;;
  *) usage >&2; exit 1 ;;
esac

ROOT=$(cd "$(dirname "$0")/.." && pwd)
if [[ -z ${JAVA_HOME:-} && -d /opt/homebrew/opt/openjdk@17 ]]; then
  export JAVA_HOME=/opt/homebrew/opt/openjdk@17
fi
command -v adb >/dev/null || { echo 'adb is required (Android SDK platform-tools).' >&2; exit 1; }
if [[ -z ${ANDROID_SERIAL:-} ]]; then
  PHONE=${PHONE_IP:-$(cat "$HOME/.android/zabankhan-phone-ip" 2>/dev/null || echo 192.168.1.71)}
  [[ $PHONE == *:* ]] || PHONE="$PHONE:5555"
  adb connect "$PHONE"
  export ANDROID_SERIAL=$PHONE
fi
[[ $(adb -s "$ANDROID_SERIAL" get-state) == device ]] || {
  echo "Cannot reach $ANDROID_SERIAL. Enable/authorize adb over Wi-Fi and check PHONE_IP." >&2
  exit 1
}
cd "$ROOT/android"
./gradlew ":app:$TASK"
