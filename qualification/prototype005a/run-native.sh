#!/usr/bin/env bash
# Qualifie la mise à jour et le retour 005-A sous clé de test, uniquement sur l'AVD.
set -euo pipefail
serial="$(adb get-serialno)"
[[ "$serial" == emulator-* && "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]]
app=com.scenevibe.tvcompanionpoc
runner="$app.test/androidx.test.runner.AndroidJUnitRunner"
work="$RUNNER_TEMP/sv005a"
proof="$work/native"
mkdir -p "$proof"
adb shell cmd connectivity airplane-mode enable
adb shell svc wifi disable
for v in 44 46 47; do
  adb install -r "$work/v$v.apk"
  if [[ "$v" == 44 ]]; then
    adb install "$work/tests.apk"
    adb shell appops set "$app" SYSTEM_ALERT_WINDOW allow
    adb shell cmd notification allow_listener "$app/.MediaSessionAccessService"
  fi
  adb shell am instrument -w -r -e class "$app.Prototype005aAndroidTest" -e phase "$v" "$runner" |
    tr -d '\r' | tee "$proof/android-$v.log"
  grep -Fqx 'OK (1 test)' "$proof/android-$v.log"
  grep -Fq "SV005A_UPGRADE_PASS $v" "$proof/android-$v.log"
  if [[ "$v" == 46 ]]; then
    grep -Fq 'SV005A_RESELECT_PASS fixture=owned nativeService=true uidTxDelta=0' "$proof/android-$v.log"
    adb exec-out run-as "$app" cat files/sv005a-android-fixture.png > "$proof/android-tv-bibliotheque-progression-fixture.png"
    test -s "$proof/android-tv-bibliotheque-progression-fixture.png"
  fi
  adb shell am force-stop "$app"
done
