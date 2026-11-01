#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
device_serial="${1:?Usage: scripts/check-emulator.sh EMULATOR_SERIAL}"
if [[ "$(adb -s "$device_serial" shell getprop ro.kernel.qemu | tr -d '\r')" != "1" ]]; then
    echo "Select an Android emulator. This script does not install on physical phones." >&2
    exit 1
fi
./gradlew testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest
adb -s "$device_serial" install -r -g app/build/outputs/apk/debug/app-debug.apk
adb -s "$device_serial" install -r -g app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s "$device_serial" shell input keyevent KEYCODE_WAKEUP
adb -s "$device_serial" shell wm dismiss-keyguard
mkdir -p artifacts
adb -s "$device_serial" shell am instrument -w -r io.github.sharadritu.flashstrip.test/androidx.test.runner.AndroidJUnitRunner | tee artifacts/android-instrumentation.txt
if ! grep -Eq '^OK \([0-9]+ tests?\)' artifacts/android-instrumentation.txt; then
    echo "Android instrumentation did not pass. Read artifacts/android-instrumentation.txt." >&2
    exit 1
fi
