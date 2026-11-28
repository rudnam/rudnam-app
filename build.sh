#!/usr/bin/env bash
# Builds the signed Android App Bundle (.aab for Play Store) and APK (.apk for direct install).
#
#   ./build.sh            -> rudnam.aab and rudnam.apk
#   ./build.sh install    -> also installs rudnam.apk on a connected device via adb
set -euo pipefail
cd "$(dirname "$0")"

if [[ -z "${JAVA_HOME:-}" && -d /home/francis/.jdks/temurin-21.0.13 ]]; then
  export JAVA_HOME=/home/francis/.jdks/temurin-21.0.13
fi
: "${ANDROID_HOME:=$([[ -d ~/Android/Sdk ]] && echo ~/Android/Sdk)}"
: "${JAVA_HOME:?set JAVA_HOME to a JDK 21}" "${ANDROID_HOME:?set ANDROID_HOME to the Android SDK}"
export JAVA_HOME ANDROID_HOME PATH="$JAVA_HOME/bin:$PATH"

[[ -f keystore/rudnam.jks && -f keystore/keystore.properties ]] || {
  echo "keystore/rudnam.jks and keystore/keystore.properties must exist" >&2
  exit 1
}

RUDNAM_KEYSTORE_PASSWORD=$(sed -n 's/^storePassword=//p' keystore/keystore.properties)
RUDNAM_KEY_PASSWORD=$(sed -n 's/^keyPassword=//p' keystore/keystore.properties)
: "${RUDNAM_VERSION_CODE:=1}"
: "${RUDNAM_VERSION_NAME:=1.0.0}"
export RUDNAM_KEYSTORE_PASSWORD RUDNAM_KEY_PASSWORD RUDNAM_VERSION_CODE RUDNAM_VERSION_NAME

./gradlew --quiet testDebugUnitTest bundleRelease assembleRelease
cp app/build/outputs/bundle/release/app-release.aab rudnam.aab
cp app/build/outputs/apk/release/app-release.apk rudnam.apk

fingerprint=$(keytool -list -v -keystore keystore/rudnam.jks -storepass "$RUDNAM_KEYSTORE_PASSWORD" | sed -n 's/^.*SHA256: //p' | head -n 1)
echo "Built rudnam.aab (Play Store) and rudnam.apk: version $RUDNAM_VERSION_NAME (versionCode $RUDNAM_VERSION_CODE), key SHA-256: $fingerprint"

if [[ ${1:-} == install ]]; then
  "$ANDROID_HOME/platform-tools/adb" install -r rudnam.apk
fi
