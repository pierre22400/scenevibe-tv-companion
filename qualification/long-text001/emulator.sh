#!/usr/bin/env bash
# Observe seulement les publications synthétiques et la MediaSession du banc local.
set -euo pipefail
adb shell getprop ro.kernel.qemu | tr -d '\r' | grep -Fxq 1
adb install -r app/build/outputs/apk/tvux002/app-tvux002.apk
adb install -r app/build/outputs/apk/androidTest/tvux002/app-tvux002-androidTest.apk
app=com.scenevibe.tvcompanionpoc
proof="$RUNNER_TEMP/long-text-proof"
adb shell appops set "$app" SYSTEM_ALERT_WINDOW allow
adb shell cmd connectivity airplane-mode enable
adb shell svc wifi disable
adb shell cmd notification allow_listener "$app/.MediaSessionAccessService"
adb logcat -c
trap 'adb logcat -d -v threadtime -s SceneVibePublic:I SceneVibeRuntime:I > "$proof/public-admission-logcat.txt"' EXIT
adb shell am instrument -w -r -e class "$app.PublicTextOnlyAdmissionAndroidTest" "$app.test/androidx.test.runner.AndroidJUnitRunner" |
  tr -d '\r' | tee "$proof/public-long-text-emulator.log"
grep -Fqx 'OK (3 tests)' "$proof/public-long-text-emulator.log"
for phase in 4 6; do
  grep -Fq "SV51 cues=1 phase=${phase}_SCENE_RENDERER_WINDOW_ATTACHED ordinal=1" "$proof/public-long-text-emulator.log"
  grep -Fq "SV51 cues=1 phase=${phase}_LONG_WINDOW_PRESENT_NEAR_END" "$proof/public-long-text-emulator.log"
  grep -Fq "SV51 cues=1 phase=${phase}_WINDOW_EXPIRED endMs=3600000" "$proof/public-long-text-emulator.log"
done
grep -Fq 'SV51 cues=1 phase=7_OFFLINE_REPLAY_COMPLETE cloudDelta=0 audioPreparations=0 audioStarts=0' "$proof/public-long-text-emulator.log"
