"""Sum JUnit results across every module, so a hidden failure can't pass for a green build.

Usage: test_summary.py [ROOT]

Reads every TEST-*.xml under a build/test-results folder below ROOT (default: the current folder),
prints `tests=N failures=F errors=E skipped=S`, then each failed test with its reason (CI's log otherwise only
has its name), and exits 1 when anything failed or nothing ran.
"""
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

FIELDS = ("tests", "failures", "errors", "skipped")


REASON_LENGTH = 500


def suites(root: Path) -> list[ET.Element]:
    return [
        ET.parse(path).getroot()
        for path in sorted(root.rglob("TEST-*.xml"))
        if "test-results" in path.parts and "build" in path.parts
    ]


def summarize(results: list[ET.Element]) -> dict[str, int]:
    return {field: sum(int(suite.get(field, "0")) for suite in results) for field in FIELDS}


def failures(results: list[ET.Element]) -> list[str]:
    return [
        f"FAILED {case.get('classname')}.{case.get('name')}: {' '.join(problem.get('message', '').split())[:REASON_LENGTH]}"
        for suite in results
        for case in suite.iter("testcase")
        for problem in case
        if problem.tag in ("failure", "error")
    ]


def main(argv: list[str]) -> int:
    root = Path(argv[0]) if argv else Path(".")
    results = suites(root)
    totals = summarize(results)
    print(" ".join(f"{field}={totals[field]}" for field in FIELDS))
    for line in failures(results):
        print(line)
    failed = totals["failures"] + totals["errors"] > 0
    return 1 if failed or totals["tests"] == 0 else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
