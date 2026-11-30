#!/usr/bin/env bash
set -euo pipefail

profile="$1"
size="$2"
font_scale="$3"

adb shell wm size "$size"
adb shell wm density 160
adb shell settings put system font_scale "$font_scale"

status=0
(cd apps/android && ./gradlew :app:connectedDebugAndroidTest --no-daemon \
  -Pandroid.testInstrumentationRunnerArguments.class=com.cibi.task.ui.UiMeasurementsTest \
  -Pandroid.testInstrumentationRunnerArguments.uiAudit=true \
  -Pandroid.testInstrumentationRunnerArguments.uiAuditDevice="$profile") || status=$?

if [[ "$status" -eq 0 ]]; then
  find apps/android/app/build/outputs/connected_android_test_additional_output -name today.png -print -quit | grep -q .
fi
exit "$status"
