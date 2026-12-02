#!/usr/bin/env bash
set -euo pipefail

# SceneVibe Hygiene 002
# Vérifie les archives Actions originales puis les publie sur leurs commits
# de compilation. Cette procédure ne construit ni ne signe aucun APK.
umask 077
test "$GITHUB_REPOSITORY" = pierre22400/scenevibe-tv-companion
test "$GITHUB_REF" = refs/heads/work/scenevibe-github-hygiene-002-archives
workspace="$(mktemp -d)"
trap 'rm -rf -- "$workspace"' EXIT

# Lit uniquement les métadonnées des quatre artefacts épinglés au mandat.
download_verified() {
  local id="$1" artifact="$2" run="$3" workflow="$4" source="$5" zip_hash="$6" apk_hash="$7"
  local directory="$workspace/$artifact" zip="$workspace/$artifact/$artifact.zip" apk="$artifact.apk"
  mkdir -p "$directory"
  gh api "repos/$GITHUB_REPOSITORY/actions/artifacts/$id" |
    jq -e --arg label "$artifact" --arg digest "sha256:$zip_hash" --arg sha "$workflow" --argjson run "$run" \
      '.name == $label and .expired == false and .digest == $digest and .workflow_run.id == $run and .workflow_run.head_sha == $sha' >/dev/null
  gh api "repos/$GITHUB_REPOSITORY/actions/artifacts/$id/zip" > "$zip"
  printf '%s  %s\n' "$zip_hash" "$zip" | sha256sum --check
  test "$(unzip -Z1 "$zip" | grep -Fxc "$apk")" = 1
  unzip -p "$zip" "$apk" > "$directory/$apk"
  unzip -p "$zip" SHA256SUMS > "$directory/SHA256SUMS"
  unzip -p "$zip" provenance.txt > "$directory/provenance.txt"
  printf '%s  %s\n' "$apk_hash" "$directory/$apk" | sha256sum --check
  grep -Fxq "android=$source" "$directory/provenance.txt"
  grep -Fxq "run=$run" "$directory/provenance.txt"
  (cd "$directory" && sha256sum --check SHA256SUMS)
}

# Conserve la cible exacte et ne remplace jamais un tag existant.
archive_tag() {
  local tag="$1" target="$2" message="$3"
  git cat-file -e "$target^{commit}"
  if git show-ref --verify --quiet "refs/tags/$tag"; then
    test "$(git cat-file -t "refs/tags/$tag")" = tag
    test "$(git rev-parse "refs/tags/$tag^{commit}")" = "$target"
  else
    git -c user.name='SceneVibe Repository Archive' -c user.email='archive@scenevibe.invalid' \
      tag -a "$tag" "$target" -m "$message"
    git push origin "refs/tags/$tag"
  fi
  test "$(git ls-remote origin "refs/tags/$tag^{}" | cut -f1)" = "$target"
}

# Utilise un brouillon jusqu'à ce que tous les fichiers soient attachés.
publish_verified() {
  local tag="$1" artifact="$2" title="$3" description="$4" run="$5" id="$6" source="$7" status="$8"
  local directory="$workspace/$artifact" notes="$workspace/$tag.md"
  printf '%s\n\nSources compilées `%s`. APK originale, empreinte et provenance dans les fichiers associés.\n\n[Qualification et artefact Actions](https://github.com/%s/actions/runs/%s/artifacts/%s)\n' \
    "$description" "$source" "$GITHUB_REPOSITORY" "$run" "$id" > "$notes"
  local flags=()
  if [[ "$status" == prerelease ]]; then flags+=(--prerelease); fi
  gh release create "$tag" --verify-tag --draft --title "$title" --notes-file "$notes" --latest=false \
    "$directory/$artifact.apk" "$directory/SHA256SUMS" "$directory/provenance.txt" "$directory/$artifact.zip" "${flags[@]}"
  gh release view "$tag" --json isDraft,assets |
    jq -e --arg apk "$artifact.apk" --arg zip "$artifact.zip" \
      '.isDraft and ([.assets[].name]|sort) == ([$apk,$zip,"SHA256SUMS","provenance.txt"]|sort)' >/dev/null
  gh release edit "$tag" --draft=false --latest=false
  gh release view "$tag" --json tagName,isDraft,isPrerelease,assets,url |
    jq -e --arg tag "$tag" --argjson prerelease "$([[ "$status" == prerelease ]] && echo true || echo false)" \
      'select(.tagName == $tag and (.isDraft|not) and .isPrerelease == $prerelease and (.assets|length) == 4) | {tagName,isPrerelease,url}'
}

origin_source=51bd1a7ae1b06ac05dce14310ee3b82f2729217c
origin_run_commit=b8900c427bc3818a286bdeed0437c3fb7ffed8c8
signed_source=41d3f54a7f5a8340afe8ae6310f5d31edcab2828
download_verified 15480162329 scenevibe-companion-v44-m5 46633936811 "$origin_run_commit" "$origin_source" \
  b9e9dbd2b17569306b828749c59e0e81e0e3ab099e7fa4a647120280351508f9 57cf5c08870c90ad05be740ad90aa76df474950ba92c046eadaf11df06bfdc01
download_verified 15479882701 scenevibe-companion-repli-v45-m5 46633936811 "$origin_run_commit" "$origin_source" \
  0ec74d91a8fd33d1606e5d6f14ab195fe933986b2a56294c008a1833fd6c6421 2ddd1d1c45b3ab4734c42b2dfeb3cca61b8d2ccd65aefe1534d616a1d116f8a7
download_verified 15620063401 scenevibe-companion-v46-m5 46910046079 "$signed_source" "$signed_source" \
  45a94f7f9485b8d3c5fc3aa5d3437522d833207eea2cb38c1fb1d8c13ac32e0d ca2ef54f1ebc0ad2758ff1153df3f32147be26c10d7718a5a5d584a5f0cd260f
download_verified 15619313951 scenevibe-companion-repli-v47-m5 46910046079 "$signed_source" "$signed_source" \
  0cbb8594b819b6c5be78d17f06e311898d29f64433919b8b672ee4386f453cd8 820cc73a6e65db02d9311d50fb56d99bbb665535de1b5cb2aebb6818b6df75b0

archive_tag archive/main-before-hygiene002-20261202 c8778c8789523920358397c980a2b5b0eab995de \
  'État de main avant GitHub Hygiene 002'
archive_tag archive/consolidation005-before-hygiene002-20261202 483aca81cc8ec8b9e2f3d88eb2ab197658485342 \
  'État du pilote Android 005 avant GitHub Hygiene 002'
archive_tag archive/consolidation005a-before-hygiene002-20261202 e6ae7f08949e9c67aee8551ba14a9548a8d9649f \
  'État du socle Android 005-A-R et des preuves avant GitHub Hygiene 002'
archive_tag v44-m5 "$origin_source" 'Version de référence historique du pilote 005, APK v44 M5'
archive_tag v45-m5-rollback "$origin_source" 'Repli historique au profil v43, APK v45 M5'
archive_tag v46-m5 "$signed_source" 'Candidate Android stabilisée 005-A-R, APK v46 M5'
archive_tag v47-m5-rollback "$signed_source" 'Repli 005-A-R au profil v44, APK v47 M5'

publish_verified v44-m5 scenevibe-companion-v44-m5 'SceneVibe v44 M5 · Référence historique 005' \
  'Référence du pilote 005 avant la candidate 005-A-R.' 46633936811 15480162329 "$origin_source" archive
publish_verified v45-m5-rollback scenevibe-companion-repli-v45-m5 'SceneVibe v45 M5 · Repli historique v43' \
  'Le profil fonctionnel correspond à la v43. Cette archive conserve l’ancien repli du pilote 005.' 46633936811 15479882701 "$origin_source" prerelease
publish_verified v46-m5 scenevibe-companion-v46-m5 'SceneVibe v46 M5 · Candidate 005-A-R' \
  'Candidate v46 pour la Preview 005 et Prime Video. La qualification native et hébergée a réussi. Installation en place sur Sony déclarée réussie. La recette physique complète reste ouverte.' 46910046079 15620063401 "$signed_source" prerelease
publish_verified v47-m5-rollback scenevibe-companion-repli-v47-m5 'SceneVibe v47 M5 · Repli vers v44' \
  'Le profil fonctionnel correspond à la v44. Le code de version 47 permet uniquement un repli en place par-dessus la candidate v46.' 46910046079 15619313951 "$signed_source" prerelease
