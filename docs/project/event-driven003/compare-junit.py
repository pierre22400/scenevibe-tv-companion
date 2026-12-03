import argparse
import json
from pathlib import Path
from xml.etree import ElementTree
from zipfile import ZipFile

"""
Compare les identifiants JUnit des campagnes sans confondre tests exécutés,
tests ignorés et couverture propre aux variantes Android.
"""


def read_tests(path):
    """Lit tous les résultats d'un dossier ou d'une archive JUnit."""
    if path.is_dir():
        documents = [ElementTree.parse(item).getroot() for item in sorted(path.glob("TEST-*.xml"))]
    else:
        with ZipFile(path) as archive:
            documents = [
                ElementTree.fromstring(archive.read(name))
                for name in archive.namelist()
                if Path(name).name.startswith("TEST-") and name.endswith(".xml")
            ]

    status = {}
    for suite in documents:
        for test in suite.findall("testcase"):
            key = (test.attrib["classname"], test.attrib["name"])
            if key in status:
                raise ValueError("Identifiant JUnit dupliqué " + ".".join(key))
            status[key] = next(
                (outcome for outcome in ("failure", "error", "skipped") if test.find(outcome) is not None),
                "passed",
            )
    return len(documents), status


def counts(suites, tests):
    """Compte les cas individuels avec leur statut réel."""
    result = {"suites": suites, "cases": len(tests)}
    result.update((outcome, list(tests.values()).count(outcome))
                  for outcome in ("passed", "skipped", "failure", "error"))
    result["skipped_cases"] = [".".join(key) for key, value in tests.items() if value == "skipped"]
    return result


def main():
    """Écrit les ajouts, absences et changements de statut entre deux inventaires."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("previous", type=Path)
    parser.add_argument("current", type=Path)
    args = parser.parse_args()
    baseline_count, baseline = read_tests(args.previous)
    current_count, current = read_tests(args.current)
    report = {
        "previous": counts(baseline_count, baseline),
        "current": counts(current_count, current),
        "added": [".".join(key) for key in sorted(current.keys() - baseline.keys())],
        "missing": [".".join(key) for key in sorted(baseline.keys() - current.keys())],
        "changed": [{"test": ".".join(key), "previous": baseline[key], "current": current[key]}
                    for key in sorted(baseline.keys() & current.keys()) if baseline[key] != current[key]],
    }
    print(json.dumps(report, indent=2, ensure_ascii=False))


if __name__ == "__main__":
    main()
