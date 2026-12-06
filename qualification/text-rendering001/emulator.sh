#!/usr/bin/env bash
# Installe uniquement la paire de recette dans l'émulateur jetable du runner.
set -euo pipefail
adb shell getprop ro.kernel.qemu | tr -d '\r' | grep -Fxq 1
adb install -r "$RUNNER_TEMP/text001-debug.apk"
adb install -r "$RUNNER_TEMP/text001-tests.apk"
adb shell appops set com.scenevibe.tvcompanionpoc SYSTEM_ALERT_WINDOW allow
adb shell am instrument -w -r -e class com.scenevibe.tvcompanionpoc.SubtitleStyleAndroidTest   com.scenevibe.tvcompanionpoc.test/androidx.test.runner.AndroidJUnitRunner |
  tee "$RUNNER_TEMP/text001-proof/emulator.log"
grep -Eq '^OK \(4 tests\)' "$RUNNER_TEMP/text001-proof/emulator.log"
