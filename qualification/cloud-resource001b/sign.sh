#!/usr/bin/env bash
# Signs only the recovery build from Actions and reuses the historical M5 routines.
set -euo pipefail
test "${GITHUB_ACTIONS:-}" = true
test "${GITHUB_REPOSITORY:-}" = pierre22400/scenevibe-tv-companion
test "${GITHUB_REF_NAME:-}" = work/scenevibe-cloud-resource-optimization-001b-recovery
test "$(git rev-parse HEAD)" = "${GITHUB_SHA:?}"
umask 077
tools="${ANDROID_HOME:?}/build-tools/34.0.0"
output=m5-proof
baseline=signed-input/scenevibe-companion-qr-browser-v42-m5.apk
unsigned=app/build/outputs/apk/tvux002/app-tvux002-unsigned.apk
candidate="$output/scenevibe-companion-v43-001c-recovery-qualification.apk"
certificate=f908bf564ed97ba67e02b1ebc89eb0239cf980752587f55eb9ec0419791a2e9c
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
mkdir -p "$output"
printf '%s  %s\n' 14646e7b4bd1939e89bb8d0416936e7b0ea9bbb6296fc3a434f0291d3b070010 "$baseline" | sha256sum -c -
sed -n '/^verify()/,/^}/p; /^sign()/,/^}/p' qualification/viewer001c/sign.sh > "$tmp/m5-functions.sh"
source "$tmp/m5-functions.sh"
verify "$baseline" 42
printf '%s' "${SCENEVIBE_ANDROID_KEYSTORE_BASE64:?}" | base64 -d > "$tmp/m5.jks"
sign "$unsigned" "$candidate"
verify "$candidate" 43
for code in 42 43; do
    awk -F "'" '/^uses-permission/ {print $2}' "$output/v$code-badging.txt" | sort -u > "$output/v$code-permissions.txt"
done
diff "$output/v42-permissions.txt" "$output/v43-permissions.txt"
grep -Fq "versionName='0.8.2-tv-release-hardening-v43-resource001b'" "$output/v43-badging.txt"
sha256sum "$unsigned" > "$output/unsigned-sha256.txt"
(cd "$output" && sha256sum -- ./*.apk > SHA256SUMS)
printf 'commit=%s\nrun=%s\nbaseline=44272393247\nqualification=private-sony\n' "$GITHUB_SHA" "$GITHUB_RUN_ID" > "$output/provenance.txt"
cat "$output/SHA256SUMS"
