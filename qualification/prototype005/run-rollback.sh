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
done
