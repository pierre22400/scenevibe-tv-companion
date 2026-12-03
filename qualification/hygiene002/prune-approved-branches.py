#!/usr/bin/env python3
import csv
import io
import json
import os
import re
import subprocess
import sys
import tempfile
from datetime import datetime, timezone
from pathlib import Path
from urllib.request import Request, urlopen

"""Exécute le lot HYGIENE 002 depuis le plan versionné approuvé par le propriétaire.

GitHub fournit les références et les PR ouvertes. Le hook pre-push confirme
les SHA distants au moment de la suppression, puis une lecture indépendante
des références valide le résultat et l'intégrité des archives.
"""

ARCHIVE_REF = "refs/heads/work/scenevibe-github-hygiene-002-archives"
PLAN_PATH = "docs/github-hygiene-002/branches-proposees.csv"
ZERO_SHA = "0" * 40


def git(*args, check=True, env=None):
    """Exécute Git avec des arguments littéraux et renvoie la sortie contrôlable."""
    return subprocess.run(
        ["git", *args], check=check, capture_output=True, text=True, env=env, timeout=100
    )


def remote_refs():
    """Lit les têtes et les tags, y compris les commits visés par les tags annotés."""
    lines = git("ls-remote", "--heads", "--tags", "origin").stdout.splitlines()
    return {ref: sha for sha, ref in (line.split("\t", 1) for line in lines)}


def github_pages(repo, resource, filters):
    """Parcourt l'API GitHub sans sortir ni conserver le jeton du job."""
    page = 1
    while True:
        request = Request(
            f"https://api.github.com/repos/{repo}/{resource}?{filters}&per_page=100&page={page}",
            headers={
                "Authorization": "Bearer " + os.environ["GH_TOKEN"],
                "Accept": "application/vnd.github+json",
                "X-GitHub-Api-Version": "2022-11-28",
            },
        )
        with urlopen(request, timeout=20) as response:
            rows = json.load(response)
        if not isinstance(rows, list):
            raise RuntimeError(f"Réponse GitHub inattendue pour {resource}")
        yield from rows
        if len(rows) < 100:
            break
        page += 1


def load_approved(settings):
    """Relit le CSV au commit approuvé et contrôle la provenance des tags."""
    plan_path = settings.get("plan_path", PLAN_PATH)
    content = git("show", f"{settings['approval']}:{plan_path}").stdout
    reader = csv.DictReader(io.StringIO(content))
    targets = {}
    for row in reader:
        name, sha = row["branche"], row["sha_attendu"]
        ref = f"refs/heads/{name}"
        category, tag = row["catégorie"], row["archive_vérifiée"]
        if ref in targets or not re.fullmatch(r"[0-9a-f]{40}", sha):
            raise RuntimeError(f"Ligne invalide dans le plan approuvé : {name}")
        git("check-ref-format", ref)
        archive = settings["archives"][tag]
        if category == "A" and tag == settings["integration_tag"]:
            git("merge-base", "--is-ancestor", sha, archive["commit"])
        elif category != "C" or tag != f"archive/hygiene002/{name}" or archive["commit"] != sha:
            raise RuntimeError(f"Le tag ne justifie pas la suppression de {name}")
        targets[ref] = {"branch": name, "sha": sha, "tag": tag, "category": category}
    if len(targets) != settings["count"] or any(ref in targets for ref in settings["retained"]):
        raise RuntimeError("Le nombre de branches ou le périmètre du plan a changé")
    return targets


def check_archives(settings, refs):
    """Confirme l'objet du tag et le commit archivé sans modifier de référence."""
    invalid = set()
    for tag, archive in settings["archives"].items():
        ref = f"refs/tags/{tag}"
        if refs.get(ref) != archive["object"] or refs.get(ref + "^{}") != archive["commit"]:
            invalid.add(tag)
    return invalid


def verify_push(plan, remote_name):
    """Refuse une mise à jour qui n'est pas la suppression du SHA exact approuvé."""
    expected = json.loads(plan.read_text(encoding="utf-8"))
    seen = {}
    if remote_name != "origin" or not expected:
        raise RuntimeError("Périmètre du push refusé")
    for line in sys.stdin:
        local_ref, local_sha, remote_ref, remote_sha = line.split()
        if (
            local_ref != "(delete)"
            or local_sha != ZERO_SHA
            or remote_ref in seen
            or remote_sha != expected.get(remote_ref)
        ):
            raise RuntimeError(f"Le serveur annonce un SHA ou une opération inattendue pour {remote_ref}")
        seen[remote_ref] = remote_sha
    if seen != expected:
        raise RuntimeError("Les références du push diffèrent de la liste relue")


def delete_refs(eligible, hooks_dir):
    """Envoie un seul lot atomique de suppressions, avec contrôle du SHA par Git."""
    guard_file = hooks_dir / "approved-heads.json"
    guard_file.write_text(json.dumps(eligible), encoding="utf-8")
    hook = hooks_dir / "pre-push"
    hook.write_text(
        '#!/bin/sh\nexec "$HYGIENE_PYTHON" "$HYGIENE_SCRIPT" --verify-push "$HYGIENE_HEADS" "$1"\n',
        encoding="utf-8",
    )
    hook.chmod(0o700)
    env = {
        **os.environ,
        "HYGIENE_PYTHON": sys.executable,
        "HYGIENE_SCRIPT": str(Path(__file__).resolve()),
        "HYGIENE_HEADS": str(guard_file),
        "GIT_TERMINAL_PROMPT": "0",
    }
    return git(
        "-c", f"core.hooksPath={hooks_dir}", "push", "--atomic", "--porcelain",
        "--delete", "origin", *eligible, check=False, env=env,
    )


def run(settings, output):
    """Vérifie les dépendances, applique le plan et produit le journal des résultats."""
    repo = settings["repository"]
    if (
        os.environ.get("GITHUB_REPOSITORY") != repo
        or os.environ.get("GITHUB_REF") != ARCHIVE_REF
        or os.environ.get("GITHUB_EVENT_NAME") != "push"
        or os.environ.get("GITHUB_RUN_ATTEMPT") != "1"
        or git("rev-parse", "HEAD^").stdout.strip() != settings["archive_parent"]
        or git("remote", "get-url", "origin").stdout.strip().removesuffix(".git") != f"https://github.com/{repo}"
    ):
        raise RuntimeError("Dépôt, branche ou exécution hors mandat")

    targets = load_approved(settings)
    prs = list(github_pages(repo, "pulls", "state=open"))
    blocked_by_pr = {f"refs/heads/{p[side]['ref']}" for p in prs for side in ("head", "base")}
    protected = {
        f"refs/heads/{branch['name']}"
        for branch in github_pages(repo, "branches", "protected=true")
        if branch["protected"]
    }
    before = remote_refs()
    retained = {ref: sha for ref, sha in settings["retained"].items() if ref != ARCHIVE_REF}
    retained[ARCHIVE_REF] = os.environ["GITHUB_SHA"]
    reference_changes = {
        ref for ref, sha in before.items()
        if ref.startswith("refs/heads/") and ref not in targets and retained.get(ref) != sha
    }
    reference_changes.update(ref for ref in retained if ref not in before)
    if reference_changes:
        raise RuntimeError("Les références conservées ont évolué : " + ", ".join(sorted(reference_changes)))

    invalid = check_archives(settings, before)
    eligible = {}
    for ref, row in targets.items():
        observed = before.get(ref)
        row["before"] = observed
        if observed is None:
            row["status"] = "déjà absente"
        elif observed != row["sha"]:
            row["status"] = "exclue, SHA différent"
        elif ref in blocked_by_pr or ref in protected or row["branch"] in settings["excluded"]:
            row["status"] = "exclue, dépendance ou protection"
        elif row["tag"] in invalid:
            row["status"] = "exclue, archive différente"
        else:
            eligible[ref] = row["sha"]

    push_ok = True
    with tempfile.TemporaryDirectory(prefix="hygiene002-hooks-") as temp_dir:
        if eligible:
            result = delete_refs(eligible, Path(temp_dir))
            push_ok = result.returncode == 0
            if not push_ok:
                print("Git a refusé le lot atomique : " + result.stderr.strip(), file=sys.stderr)

    after = remote_refs()
    for ref, row in targets.items():
        row["after"] = after.get(ref)
        if ref in eligible:
            if after.get(ref) is None:
                row["status"] = "supprimée" if push_ok else "absente après lot au résultat incertain"
            elif after.get(ref) != row["sha"]:
                row["status"] = "exclue, SHA différent pendant le push"
            else:
                row["status"] = "suppression non confirmée"

    archives_intact = not check_archives(settings, after)
    retained_intact = all(after.get(ref) == sha for ref, sha in retained.items())
    report = {
        "repository": repo,
        "approval": settings["approval"],
        "run": os.environ["GITHUB_RUN_ID"],
        "checked_at": datetime.now(timezone.utc).isoformat(),
        "push_success": push_ok,
        "archives_intact": archives_intact,
        "retained_intact": retained_intact,
        "branches": list(targets.values()),
    }
    output.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    if not push_ok or not archives_intact or not retained_intact or any(ref in after for ref in eligible):
        return 1
    return 0


if __name__ == "__main__":
    if sys.argv[1] == "--verify-push":
        verify_push(Path(sys.argv[2]), sys.argv[3])
    else:
        settings = json.loads(Path(sys.argv[1]).read_text(encoding="utf-8"))
        sys.exit(run(settings, Path(sys.argv[2])))
