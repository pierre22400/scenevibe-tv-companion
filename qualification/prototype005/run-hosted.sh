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

case "$1" in
  start)
    echo 'KERNEL=="kvm", GROUP="kvm", MODE="0666", OPTIONS+="static_node=kvm"' | sudo tee /etc/udev/rules.d/99-kvm4all.rules >/dev/null
    sudo udevadm control --reload-rules
    sudo udevadm trigger --name-match=kvm
    test -r /dev/kvm && test -w /dev/kvm
    echo no | avdmanager create avd --force --name sv005 --package 'system-images;android-31;android-tv;x86' --device tv_1080p >/dev/null
    nohup "$ANDROID_HOME/emulator/emulator" -avd sv005 -port 5554 -no-window -gpu swiftshader_indirect \
      -noaudio -no-boot-anim -no-snapshot -memory 2048 -cores 2 >/dev/null 2>&1 </dev/null &
    export ANDROID_SERIAL=emulator-5554
    timeout 90 adb wait-for-device
    timeout 120 bash -c 'until [[ "$(adb shell getprop sys.boot_completed | tr -d "\r")" == 1 ]]; do sleep 2; done'
    [[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]]
    adb install app/build/outputs/apk/tvux002/app-tvux002.apk
    adb install app/build/outputs/apk/androidTest/tvux002/app-tvux002-androidTest.apk
    adb shell appops set "$app" SYSTEM_ALERT_WINDOW allow
    adb shell cmd notification allow_listener "$app/.MediaSessionAccessService"
    ( native_test studioAssociation studio ) </dev/null >/dev/null 2>&1 &
    seal_code studio
    ;;
  viewer)
    export ANDROID_SERIAL=emulator-5554
    for _ in {1..150}; do
      if grep -Fq 'SV005_HOSTED_STUDIO_ASSOCIATION' "$proof/studio.log"; then break; fi
      sleep 1
    done
    grep -Fq 'SV005_HOSTED_STUDIO_ASSOCIATION' "$proof/studio.log"
    for _ in {1..10}; do
      if check_test studio; then break; fi
      sleep 1
    done
    check_test studio
    native_test viewerCode viewer
    seal_code viewer
    ;;
  prove)
    export ANDROID_SERIAL=emulator-5554
    wake=0
    native_test silentWake wake || wake=1
    public=0
    native_test authenticatedReceipt public VIEWER || public=1
    private=0
    native_test authenticatedReceipt private STUDIO || private=1
    grep -F 'SV005_HOSTED_' "$proof/"*.log || true
    (( wake == 0 && public == 0 && private == 0 ))
    ;;
  *) exit 2 ;;
esac
