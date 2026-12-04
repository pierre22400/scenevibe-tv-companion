#!/usr/bin/env bash
# Vérifie le cache et les mises à jour uniquement sur un émulateur TV de qualification.
set -euo pipefail

app=com.scenevibe.tvcompanionpoc
work="$RUNNER_TEMP/sv48"
proof="$work/release"
runner="$app.test/androidx.test.runner.AndroidJUnitRunner"
serial="$(adb get-serialno)"
[[ "$serial" == emulator-* && "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]]
adb shell cmd connectivity airplane-mode enable
adb shell svc wifi disable

# Exécute une méthode et exige son marqueur ainsi que le résultat JUnit.
instrument() {
    local method="$1" log="$2" marker="$3"
    shift 3
    adb shell am instrument -w -r -e class "$app.$method" "$@" "$runner" |
        tr -d '\r' | tee "$log"
    grep -Fqx 'OK (1 test)' "$log"
    grep -Fq "$marker" "$log"
}

for version in 46 47; do
    adb install "$work/debug-v$version.apk"
    adb install "$work/tests.apk"
    instrument Prototype005aAndroidTest "$proof/debug-v$version-seed.log" "SV005A_UPGRADE_PASS $version" \
        -e phase "$version" -e seed true
    adb shell am force-stop "$app"
    adb install -r "$work/debug-v48.apk"
    instrument Prototype005aAndroidTest "$proof/debug-v$version-to-v48.log" 'SV005A_UPGRADE_PASS 48' -e phase 48
    if [[ "$version" == 47 ]]; then
        instrument 'MultimediaCacheLifecycleAndroidTest#privateResendReusesOnlyVerifiedMedia' \
            "$proof/private-transfer-v48.log" 'SV48_PRIVATE_PASS'
    fi
    adb uninstall "$app.test"
    adb uninstall "$app"
done

for version in 46 47; do
    {
        adb install "$work/m5-v$version.apk"
        adb install -r "$proof/scenevibe-companion-v48-m5.apk"
        adb shell dumpsys package "$app" | tr -d '\r' > "$work/installed-package.txt"
        grep -m1 'versionCode=48 ' "$work/installed-package.txt"
        adb uninstall "$app"
    } | tee "$proof/m5-v$version-to-v48.log"
done
