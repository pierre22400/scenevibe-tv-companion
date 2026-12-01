#!/usr/bin/env bash
# Exerce le repli local en conservant les données et le Keystore sur un émulateur exclusivement.
set -euo pipefail
serial="$(adb get-serialno)"
[[ "$serial" == emulator-* && "$(adb -s "$serial" shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]]
app=com.scenevibe.tvcompanionpoc
result=qualification/prototype005/results
mkdir -p "$result"
adb -s "$serial" shell cmd connectivity airplane-mode enable
adb -s "$serial" shell svc wifi disable
for version in 43 44 45; do
  adb -s "$serial" install -r "$RUNNER_TEMP/sv005-rollback/v$version.apk"
  if [[ "$version" = 43 ]]; then
    adb -s "$serial" install "$RUNNER_TEMP/sv005-rollback/tests.apk"
  fi
  adb -s "$serial" shell am instrument -w -r -e class "$app.Prototype005RollbackAndroidTest" -e phase "$version" \
      "$app.test/androidx.test.runner.AndroidJUnitRunner" | tr -d '\r' | tee "$result/rollback-$version.log"
  grep -Fqx 'OK (1 test)' "$result/rollback-$version.log"
  grep -Fq "SV005_ROLLBACK_LOCAL_PASS $version" "$result/rollback-$version.log"
  adb -s "$serial" shell am force-stop "$app"
  if [[ "$version" = 44 ]]; then
    # Redémarre Android sans réseau après la réception de la fixture contrôlée.
    adb -s "$serial" install -r "$RUNNER_TEMP/sv005-rollback/tests-v44.apk"
    adb -s "$serial" shell appops set "$app" SYSTEM_ALERT_WINDOW allow
    adb -s "$serial" shell cmd notification allow_listener "$app/.MediaSessionAccessService"
    adb -s "$serial" reboot
    timeout 110 adb -s "$serial" wait-for-device
    timeout 110 bash -c 'until [[ "$(adb -s "$1" shell getprop sys.boot_completed | tr -d "\r")" == 1 ]]; do sleep 2; done' _ "$serial"
    adb -s "$serial" shell input keyevent 82
    adb -s "$serial" shell am instrument -w -r -e class "$app.Prototype005HostedAndroidTest#offlinePublicPlayback" \
      "$app.test/androidx.test.runner.AndroidJUnitRunner" | tr -d '\r' | tee "$result/rollback-offline.log"
    grep -Fqx 'OK (1 test)' "$result/rollback-offline.log"
    grep -Fq 'SV005_HOSTED_OFFLINE_RESTART uid_tx_delta=0' "$result/rollback-offline.log"
    adb -s "$serial" shell am force-stop "$app"
  fi
done
