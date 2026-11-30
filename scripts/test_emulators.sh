#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

export JAVA_HOME="${JAVA_HOME:-/Applications/Android Studio.app/Contents/jbr/Contents/Home}"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
export PATH="$ANDROID_HOME/platform-tools:$PATH"

ANDROID_APP_ID="com.pitchx.android.debug"
ANDROID_MAIN_ACTIVITY="com.pitchx.android.MainActivity"
ARTIFACTS_DIR="$ROOT_DIR/build/test-artifacts"
mkdir -p "$ARTIFACTS_DIR"

RUN_ANDROID=false
RUN_IOS=false

if [ "$#" -eq 0 ]; then
  RUN_ANDROID=true
  RUN_IOS=true
else
  for arg in "$@"; do
    case "$arg" in
      --android) RUN_ANDROID=true ;;
      --ios) RUN_IOS=true ;;
      *)
        echo "Usage: $0 [--android] [--ios]" >&2
        exit 1
        ;;
    esac
  done
fi

echo "==> Running shared SQLDelight & KMP host tests..."
./gradlew generateSqlDelightInterface verifySqlDelightMigration :shared:domain:testAndroidHostTest :shared:data:testAndroidHostTest

if [ "$RUN_ANDROID" = true ]; then
  echo "==> Running Android unit tests and release compilation..."
  ./gradlew :androidApp:testDebugUnitTest :androidApp:compileReleaseKotlin

  echo "==> Checking booted Android emulator/device via adb..."
  BOOTED_DEVICE=$(adb devices | awk 'NR>1 && $2=="device" {print $1; exit}')
  if [ -z "$BOOTED_DEVICE" ]; then
    echo "ERROR: No booted Android emulator or device detected via 'adb devices'." >&2
    exit 1
  fi
  echo "Detected Android device: $BOOTED_DEVICE"

  echo "==> Installing debug APK..."
  ./gradlew :androidApp:installDebug

  echo "==> Launching $ANDROID_APP_ID/$ANDROID_MAIN_ACTIVITY..."
  adb -s "$BOOTED_DEVICE" logcat -c
  adb -s "$BOOTED_DEVICE" shell am force-stop "$ANDROID_APP_ID"
  adb -s "$BOOTED_DEVICE" shell am start -n "$ANDROID_APP_ID/$ANDROID_MAIN_ACTIVITY"
  sleep 4

  if adb -s "$BOOTED_DEVICE" logcat -d | grep -q "FATAL EXCEPTION"; then
    echo "ERROR: FATAL EXCEPTION detected in Android logcat!" >&2
    adb -s "$BOOTED_DEVICE" logcat -d | grep -A 20 "FATAL EXCEPTION" >&2
    exit 1
  fi

  echo "==> Capturing Android launch screenshot..."
  adb -s "$BOOTED_DEVICE" exec-out screencap -p > "$ARTIFACTS_DIR/android_launch.png"
  echo "Saved: $ARTIFACTS_DIR/android_launch.png"

  if [ -d "$ROOT_DIR/androidApp/src/androidTest" ]; then
    echo "==> Running connectedDebugAndroidTest..."
    ./gradlew :androidApp:connectedDebugAndroidTest
  fi
fi

if [ "$RUN_IOS" = true ]; then
  if [ ! -d "$ROOT_DIR/iosApp" ]; then
    echo "INFO: iosApp/ directory not present in repository; skipping iOS simulator smoke test."
  else
    BOOTED_SIM=$(xcrun simctl list devices booted | grep -Eo '[0-9A-F]{8}-([0-9A-F]{4}-){3}[0-9A-F]{12}' | head -n 1 || true)
    if [ -z "$BOOTED_SIM" ]; then
      echo "ERROR: No booted iOS simulator detected." >&2
      exit 1
    fi
    XCODEPROJ=$(find "$ROOT_DIR/iosApp" -maxdepth 2 -name "*.xcodeproj" | head -n 1)
    SCHEME=$(xcodebuild -list -project "$XCODEPROJ" 2>/dev/null | awk '/Schemes:/{flag=1;next} flag && NF{print $1; exit}')
    DERIVED_DATA="$ROOT_DIR/build/ios-derived"
    echo "==> Building iOS scheme '$SCHEME' for simulator $BOOTED_SIM..."
    xcodebuild -project "$XCODEPROJ" -scheme "$SCHEME" -destination "id=$BOOTED_SIM" -derivedDataPath "$DERIVED_DATA" CODE_SIGNING_ALLOWED=NO build
    APP_PATH=$(find "$DERIVED_DATA/Build/Products" -name "*.app" | head -n 1)
    BUNDLE_ID=$(/usr/libexec/PlistBuddy -c "Print :CFBundleIdentifier" "$APP_PATH/Info.plist")
    xcrun simctl install "$BOOTED_SIM" "$APP_PATH"
    xcrun simctl launch "$BOOTED_SIM" "$BUNDLE_ID"
    sleep 4
    xcrun simctl io "$BOOTED_SIM" screenshot "$ARTIFACTS_DIR/ios_launch.png"
    echo "Saved: $ARTIFACTS_DIR/ios_launch.png"
  fi
fi

echo "==> Smoke test harness completed."
