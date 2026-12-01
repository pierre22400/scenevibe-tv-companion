#!/usr/bin/env bash
# Qualifie exclusivement un AVD. Les codes en clair restent dans le processus du banc.
set -euo pipefail
umask 077
app=com.scenevibe.tvcompanionpoc
component="$app.test/androidx.test.runner.AndroidJUnitRunner"
suite="$app.Prototype005HostedAndroidTest"
proof="$RUNNER_TEMP/sv005-hosted"
mkdir -p "$proof"

# Contrôle les résultats natifs sans afficher les données de l'application.
check_test() {
  local name="$1"
  grep -Fqx 'OK (1 test)' "$proof/$name.log"
}

# Utilise la véritable instrumentation du Companion et conserve uniquement des traces de qualification.
native_test() {
  local method="$1"
  local result="$2"
  local scope="${3:-VIEWER}"
  adb shell am instrument -w -r -e class "$suite#$method" -e scope "$scope" "$component" |
    tr -d '\r' > "$proof/$result.log"
  check_test "$result"
}

# Chiffre directement un code de l'AVD avec la seule clé publique de la session de qualification.
seal_code() {
  local phase="$1" code=''
  for _ in {1..70}; do
    code="$(adb exec-out run-as "$app" cat files/sv005-"$phase"-code 2>/dev/null || true)"
    if [[ "$code" =~ ^[0-9]{6}$ ]]; then
      printf '%s' "$code" | openssl pkeyutl -encrypt \
        -pubin -inkey qualification/prototype005/hosted-handoff-public.pem \
        -pkeyopt rsa_padding_mode:oaep -pkeyopt rsa_oaep_md:sha256 > "$proof/$phase.enc"
      adb shell run-as "$app" rm "files/sv005-$phase-code"
      return
    fi
    sleep 1
  done
  return 1
}

# Réutilise l'action officielle épinglée, dans le processus du banc AVD qui possède l'accès Actions.
publish_code() {
  local phase="$1" upload
  upload="$(dirname "$RUNNER_WORKSPACE")/_actions/actions/upload-artifact/ea165f8d65b6e75b540449e92b4886f43607fa02/dist/upload/index.js"
  test -r "$upload"
  env "INPUT_NAME=sv005-$phase-pairing-$GITHUB_RUN_ATTEMPT" "INPUT_PATH=$proof/$phase.enc" \
      'INPUT_RETENTION-DAYS=1' 'INPUT_IF-NO-FILES-FOUND=error' 'INPUT_OVERWRITE=false' \
      'INPUT_INCLUDE-HIDDEN-FILES=false' 'INPUT_COMPRESSION-LEVEL=6' node "$upload"
}

serial="$(adb get-serialno)"
[[ "$serial" == emulator-* && "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]]
adb install app/build/outputs/apk/tvux002/app-tvux002.apk
adb install app/build/outputs/apk/androidTest/tvux002/app-tvux002-androidTest.apk
adb shell appops set "$app" SYSTEM_ALERT_WINDOW allow
adb shell cmd notification allow_listener "$app/.MediaSessionAccessService"

native_test studioAssociation studio &
studio_pid=$!
seal_code studio
publish_code studio
wait "$studio_pid"
grep -Fq 'SV005_HOSTED_STUDIO_ASSOCIATION' "$proof/studio.log"

native_test viewerCode viewer
seal_code viewer
publish_code viewer

wake=0
native_test silentWake wake || wake=1
public=0
native_test authenticatedReceipt public VIEWER || public=1
private=0
native_test authenticatedReceipt private STUDIO || private=1
offline=0
if (( public == 0 )); then
  adb shell cmd connectivity airplane-mode enable
  adb shell svc wifi disable
  adb shell svc data disable
  adb reboot
  timeout 110 adb wait-for-device
  timeout 110 bash -c 'until [[ "$(adb shell getprop sys.boot_completed | tr -d "\r")" == 1 ]]; do sleep 2; done'
  adb shell input keyevent 82
  native_test offlinePublicPlayback offline || offline=1
else
  offline=1
fi
grep -F 'SV005_HOSTED_' "$proof/"*.log || true
(( wake == 0 && public == 0 && private == 0 && offline == 0 ))
