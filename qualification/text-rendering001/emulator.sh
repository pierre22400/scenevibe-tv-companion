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

# Uniquement les transports et le lecteur synthétiques du banc de bout en bout.
app=com.scenevibe.tvcompanionpoc
proof="$RUNNER_TEMP/text001-proof"
adb shell cmd connectivity airplane-mode enable
adb shell svc wifi disable
adb shell cmd notification allow_listener "$app/.MediaSessionAccessService"
adb logcat -c
trap 'adb logcat -d -v threadtime -s SceneVibePublic:I SceneVibeRuntime:I > "$proof/public-admission-logcat.txt"' EXIT
adb shell am instrument -w -r -e class "$app.PublicTextOnlyAdmissionAndroidTest#showsThreeConsecutiveStyledCues,$app.PublicTextOnlyAdmissionAndroidTest#showsTwoConsecutiveStyledCues" "$app.test/androidx.test.runner.AndroidJUnitRunner" |
  tr -d '\r' | tee "$proof/public-admission-emulator.log"
grep -Fqx 'OK (2 tests)' "$proof/public-admission-emulator.log"
for n in 2 3; do
  for stage in '1_OFFER_VISIBLE_NO_AUTO_ACTIVATION' '2_VERIFIED_AND_RECEIPT audioRequests=0' \
      '3_PUBLIC_OVERLAY_SERVICE_WAITING_MEDIA' '4_MEDIA_COMPATIBLE_AT_ZERO' '4_WINDOW_EXPIRED endMs=' \
      '5_LOCAL_SERVICE_WAITING_MEDIA' '6_MEDIA_COMPATIBLE_AT_ZERO' '6_WINDOW_EXPIRED endMs=' \
      '7_OFFLINE_REPLAY_COMPLETE cloudDelta=0 audioPreparations=0 audioStarts=0'; do
    grep -Fq "SV51 cues=$n phase=$stage" "$proof/public-admission-emulator.log"
  done
  for (( ordinal=1; ordinal<=n; ordinal++ )); do
    grep -Fq "SV51 cues=$n phase=4_SCENE_RENDERER_WINDOW_ATTACHED ordinal=$ordinal" "$proof/public-admission-emulator.log"
    grep -Fq "SV51 cues=$n phase=6_SCENE_RENDERER_WINDOW_ATTACHED ordinal=$ordinal" "$proof/public-admission-emulator.log"
  done
done
