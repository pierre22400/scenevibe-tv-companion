#!/usr/bin/env bash
# Archive les têtes inventoriées sous des tags annotés et vérifie leur restauration.
# Le plan associe un nom de branche et un SHA attendu à chaque tag.
set -euo pipefail

readonly expected_repository=$1
readonly plan=$2
readonly expected_ref=refs/heads/work/scenevibe-github-hygiene-002-archives
if [[ ${GITHUB_REPOSITORY:-} != "$expected_repository" || ${GITHUB_REF:-} != "$expected_ref" ]]; then
  echo 'Ce script doit être exécuté par le workflow de la branche d’archive.' >&2
  exit 1
fi

readonly snapshot=$(mktemp)
trap 'rm -f -- "$snapshot"' EXIT
git ls-remote --heads --tags origin > "$snapshot"
declare -a pending=()
declare -A expected_targets=()

# Récupère le SHA d’une référence exacte dans l’instantané distant.
remote_sha() {
  awk -F '\t' -v ref="$1" '$2 == ref { print $1 }' "$snapshot"
}

while IFS=$'\t' read -r branch expected category committed_at subject; do
  [[ "$expected" =~ ^[0-9a-f]{40}$ && "$category" =~ ^[BCF]$ ]]
  git check-ref-format "refs/heads/$branch"
  tag="archive/hygiene002/$branch"
  git check-ref-format "refs/tags/$tag"
  if [[ $(remote_sha "refs/heads/$branch") != "$expected" ]]; then
    echo "La tête de $branch a changé depuis l’inventaire." >&2
    exit 1
  fi
  git cat-file -e "$expected^{commit}"
  if [[ -v expected_targets[$tag] ]]; then
    echo "Tag dupliqué dans le plan : $tag" >&2
    exit 1
  fi
  expected_targets["$tag"]=$expected

  if [[ -n $(remote_sha "refs/tags/$tag") ]]; then
    if [[ $(remote_sha "refs/tags/$tag^{}") != "$expected" ]]; then
      echo "Le tag existant $tag est incompatible avec le plan." >&2
      exit 1
    fi
    continue
  fi

  annotation=$(printf 'Branche originale %s\nCommit %s\nDate %s\nCatégorie %s\nChantier %s\nÉtat et justification dans docs/GITHUB-HYGIENE-002.md\n' \
    "$branch" "$expected" "$committed_at" "$category" "$subject")
  git -c user.name='SceneVibe Repository Archive' -c user.email='archive@scenevibe.invalid' \
    tag --annotate "$tag" "$expected" --message "$annotation"
  pending+=("refs/tags/$tag:refs/tags/$tag")
done < "$plan"

if (( ${#expected_targets[@]} == 0 )); then
  echo 'Le plan d’archivage est vide.' >&2
  exit 1
fi

if (( ${#pending[@]} > 0 )); then
  git push --atomic origin "${pending[@]}"
fi

git ls-remote --tags origin > "$snapshot"
for tag in "${!expected_targets[@]}"; do
  expected=${expected_targets[$tag]}
  [[ -n $(remote_sha "refs/tags/$tag") ]]
  [[ $(remote_sha "refs/tags/$tag^{}") == "$expected" ]]
  printf '%s\t%s\n' "$tag" "$expected"
done | sort

printf 'Tags annotés vérifiés : %d\n' "${#expected_targets[@]}"
