#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
gradle :demo:assembleDebug :demo:assembleDebugAndroidTest
adb install -r demo/build/outputs/apk/debug/demo-debug.apk
adb install -r -t demo/build/outputs/apk/androidTest/debug/demo-debug-androidTest.apk
demo_test_output=$(adb shell am instrument -w com.smartian.asrclock.demo.test/com.smartian.asrclock.demo.DemoSmokeInstrumentation)
printf '%s\n' "$demo_test_output"
case "$demo_test_output" in
    *"INSTRUMENTATION_CODE: -1"*) ;;
    *) exit 1 ;;
esac
