#!/usr/bin/env bash
set -euo pipefail

profile="$1"
size="$2"

adb shell wm size "$size"
adb shell wm density 160

status=0
(cd apps/android && ./gradlew :app:connectedDebugAndroidTest --no-daemon \
  -Pandroid.testInstrumentationRunnerArguments.class=com.cibi.task.ui.UiMeasurementsTest \
  -Pandroid.testInstrumentationRunnerArguments.uiAudit=true \
  -Pandroid.testInstrumentationRunnerArguments.uiAuditDevice="$profile") || status=$?

mkdir -p "$RUNNER_TEMP/ui-audit"
adb pull "/sdcard/Android/data/com.cibi.task/files/ui-audit/$profile" "$RUNNER_TEMP/ui-audit/" || true
exit "$status"
