#!/usr/bin/env bash
# Vérifie le cache acquis sur un émulateur jetable et conserve les sorties Android.
set -euo pipefail

result=qualification/event-driven004/results
mkdir -p "$result"
serial=$(adb get-serialno)
[[ "$serial" == emulator-* && "$(adb -s "$serial" shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]]
app=com.scenevibe.tvcompanionpoc
runner="$app.test/androidx.test.runner.AndroidJUnitRunner"
test_class="$app.PublicAcquisitionRestartAndroidTest"

# Chaque phase exige un succès ART ainsi qu'une observation explicite des vrais effets.
phase() {
  local name=$1
  adb -s "$serial" shell am instrument -w -r -e class "$test_class" -e acquisitionPhase "$name" "$runner" \
    | tr -d '\r' | tee "$result/$name.log"
  grep -Fqx 'OK (1 test)' "$result/$name.log"
  grep -Fq "INSTRUMENTATION_STATUS: scenevibeProof=SV004_NATIVE $name text_window=true audio_playback=true cloud_calls=0" "$result/$name.log"
}

adb -s "$serial" install -r app/build/outputs/apk/tvux002/app-tvux002.apk
adb -s "$serial" install -r app/build/outputs/apk/androidTest/tvux002/app-tvux002-androidTest.apk
adb -s "$serial" shell appops set "$app" SYSTEM_ALERT_WINDOW allow
adb -s "$serial" shell cmd notification allow_listener "$app/$app.MediaSessionAccessService"
phase seed
adb -s "$serial" shell cmd connectivity airplane-mode enable
adb -s "$serial" shell svc wifi disable
# Android TV sans service téléphonie ne possède aucune interface mobile à fermer.
if adb -s "$serial" shell service check phone | grep -Fq 'Service phone: found'; then
  adb -s "$serial" shell svc data disable
fi
adb -s "$serial" shell am force-stop "$app"
phase process
adb -s "$serial" reboot
adb -s "$serial" wait-for-device
timeout 180 bash -c 'until [[ "$(adb -s "$1" shell getprop sys.boot_completed | tr -d "\r")" == 1 ]]; do sleep 2; done' _ "$serial"
adb -s "$serial" shell input keyevent 82
phase reboot
grep -q 'mute_and_recalage=true$' "$result/reboot.log"
adb -s "$serial" logcat -d -v brief -s SceneVibeRuntime:I SceneVibeMedia:I SceneVibeText009:I AndroidRuntime:E > "$result/diagnostics.log"
