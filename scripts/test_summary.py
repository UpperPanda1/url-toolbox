"""Sum JUnit results across every module, so a hidden failure can't pass for a green build.

Usage: test_summary.py [ROOT]

Reads every TEST-*.xml under a build/test-results folder below ROOT (default: the current folder),
prints `tests=N failures=F errors=E skipped=S`, and exits 1 when anything failed or nothing ran.
"""
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

FIELDS = ("tests", "failures", "errors", "skipped")


def summarize(root: Path) -> dict[str, int]:
    totals = dict.fromkeys(FIELDS, 0)
    for path in sorted(root.rglob("TEST-*.xml")):
        if "test-results" not in path.parts or "build" not in path.parts:
            continue
        suite = ET.parse(path).getroot()
        for field in FIELDS:
            totals[field] += int(suite.get(field, "0"))
    return totals


def main(argv: list[str]) -> int:
    root = Path(argv[0]) if argv else Path(".")
    totals = summarize(root)
    print(" ".join(f"{field}={totals[field]}" for field in FIELDS))
    failed = totals["failures"] + totals["errors"] > 0
    return 1 if failed or totals["tests"] == 0 else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
